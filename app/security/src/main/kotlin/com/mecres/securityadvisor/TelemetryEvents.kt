package com.mecres.securityadvisor

import android.content.Context
import com.mecres.core.telemetry.Consent
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.security.data.RoomFindingStore
import com.mecres.security.data.SettingsRepository
import com.mecres.security.feature.settings.ConsentSwitch
import com.mecres.security.model.FindingState
import com.mecres.security.model.SecurityEvents
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Sends the analytics events the app shell can see. Counts only, never app names, and only
 * through [TelemetryGate], so nothing goes without consent. A finished scan is recognised by the
 * saved "last full scan" time, so scans run in the background are counted at the next app open
 * (only the latest one). Failed scans go to Sentry from the job that ran them.
 */
@Singleton
class TelemetryEvents @Inject constructor(
    @ApplicationContext context: Context,
    private val gate: TelemetryGate,
    private val settings: SettingsRepository,
    private val findings: RoomFindingStore,
    private val scope: CoroutineScope,
) {
    private val watching = AtomicBoolean(false)
    private val prefs by lazy { context.getSharedPreferences("mecres_events", Context.MODE_PRIVATE) }

    fun appOpened() {
        scope.launch { if (gate.awaitSendable()) gate.track("app_opened") }
    }

    /** Starts once per process; later calls do nothing. */
    fun watchScans() {
        if (!watching.compareAndSet(false, true)) return
        scope.launch {
            settings.settings
                .map { (ConsentSwitch.toConsent(it.consent) == Consent.Granted) to it.lastFullScanMillis }
                .distinctUntilChanged()
                .collect { (granted, at) ->
                    if (!granted || at == null || at == prefs.getLong(KEY_SCAN, 0L)) return@collect
                    val open = findings.all().count { it.state == FindingState.OPEN }
                    if (gate.trackScan(open)) prefs.edit().putLong(KEY_SCAN, at).apply()
                }
        }
    }

    private companion object {
        const val KEY_SCAN = "last_reported_scan"
    }
}

/** The saved consent reaches the gate a moment after start-up: wait briefly for it, without blocking a thread. */
suspend fun TelemetryGate.awaitSendable(tries: Int = 10, gapMillis: Long = 200): Boolean {
    repeat(tries) {
        if (canSend()) return true
        delay(gapMillis)
    }
    return canSend()
}

/** True when the event was handed to the gate with consent. */
suspend fun TelemetryGate.trackScan(openFindings: Int): Boolean {
    if (!awaitSendable()) return false
    track("scan_completed", mapOf("finding_count_bucket" to SecurityEvents.countBucket(openFindings)))
    return true
}
