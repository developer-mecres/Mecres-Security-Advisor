package com.mecres.securityadvisor

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.security.alerts.OverlayController
import com.mecres.security.data.RoomFindingStore
import com.mecres.security.data.SettingsRepository
import com.mecres.security.data.SettingsSerializer
import com.mecres.security.feature.settings.ConsentSwitch
import com.mecres.security.risk.AppOpenRoutine
import com.mecres.security.risk.FailureReporter
import com.mecres.security.risk.ScanCoordinator
import com.mecres.security.watch.LivePackageReceiver
import com.mecres.security.watch.PackageBatcher
import com.mecres.security.watch.WorkScheduler
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.ZonedDateTime
import javax.inject.Inject

@HiltAndroidApp
class SecurityAdvisorApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var scheduler: WorkScheduler
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var telemetry: TelemetryGate
    @Inject lateinit var scope: CoroutineScope
    @Inject lateinit var failures: FailureReporter

    // Built on first use, off the main thread: a background start for one small job needs none of them.
    @Inject lateinit var coordinator: Lazy<ScanCoordinator>
    @Inject lateinit var findings: Lazy<RoomFindingStore>
    @Inject lateinit var overlay: Lazy<OverlayController>
    @Inject lateinit var appOpen: Lazy<AppOpenRoutine>

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        SettingsSerializer.failures = failures
        scope.launch {
            settings.settings.map { it.consent }.distinctUntilChanged().collect { telemetry.setConsent(ConsentSwitch.toConsent(it)) }
        }
        scope.launch {
            if (settings.current().onboardingDone) scheduler.scheduleAll(ZonedDateTime.now())
        }
        registerLiveReceivers()
    }

    /**
     * Called when the app comes to the front. Runs off the main thread and needs no network; any
     * failure is kept inside [AppOpenRoutine], so opening the app offline never waits or crashes.
     */
    fun onAppOpened() {
        scope.launch { appOpen.get().run() }
    }

    /**
     * While the process lives: a partial scan within seconds of an install, one per burst of updates
     * (Android 8+ gives manifest receivers no PACKAGE_ADDED), and serious alerts held for unlock shown on USER_PRESENT.
     */
    private fun registerLiveReceivers() {
        val pkg = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED); addAction(Intent.ACTION_PACKAGE_REPLACED); addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        val changes = PackageBatcher(scope, failures = failures) { coordinator.get().partialScan(it) }
        ContextCompat.registerReceiver(this, LivePackageReceiver(changes::add), pkg, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                scope.launch {
                    val ids = settings.current().pendingOverlayIds
                    if (ids.isEmpty()) return@launch
                    settings.update { it.copy(pendingOverlayIds = emptyList()) }
                    ids.mapNotNull { findings.get().byId(it) }.lastOrNull()?.let { overlay.get().show(it) }
                }
            }
        }, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
