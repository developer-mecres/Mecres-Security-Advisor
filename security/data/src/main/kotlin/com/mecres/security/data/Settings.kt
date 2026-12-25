package com.mecres.security.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import com.mecres.security.risk.AlertOutbox
import com.mecres.security.risk.AlertPrefs
import com.mecres.security.risk.FailureReporter
import com.mecres.security.risk.PendingAlert
import com.mecres.security.risk.HeldStore
import com.mecres.security.risk.HeldSummary
import com.mecres.security.risk.QuietHours
import com.mecres.security.risk.reportSafely
import kotlinx.coroutines.flow.first
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/**
 * App settings (section 12: theme, density, language, countries, quiet hours, alert options,
 * consent, call screening) plus small bits of worker state. Typed DataStore with a JSON
 * serializer; see docs/decisions.md for why not protobuf.
 */
@Serializable
data class AppSettings(
    val theme: String = "follow",
    val density: String = "comfortable",
    val language: String = "follow",
    val countries: List<String> = emptyList(),
    val quietHoursEnabled: Boolean = true,
    val quietStart: Int = 22 * 60,
    val quietEnd: Int = 7 * 60,
    val newAppWarnings: Boolean = true,
    val simAlerts: Boolean = true,
    val wifiWarnings: Boolean = true,
    val warnScamCalls: Boolean = true,
    val silenceScamCalls: Boolean = false,
    val callBlocklist: List<String> = emptyList(),
    val dailyCheckMinute: Int = 2 * 60,
    val consent: String = "unknown",
    val onboardingDone: Boolean = false,
    val xiaomiAutostartConfirmed: Boolean = false,
    val xiaomiShortcutsConfirmed: Boolean = false,
    val heldSummary: String = "",
    val pendingAlerts: List<String> = emptyList(),
    val pendingOverlayIds: List<Long> = emptyList(),
    val lastSequence: Int? = null,
    val bootCount: Int? = null,
    val lastFullScanMillis: Long? = null,
    val lastCheckMillis: Long? = null,
    val lastIntegrityCheckMillis: Long? = null,
    val reportedOverflowKeys: List<String> = emptyList(),
) {
    fun alertPrefs(): AlertPrefs {
        val quiet = if (QuietHours.validate(quietStart, quietEnd) == null && quietStart in 0..1439 && quietEnd in 0..1439) {
            QuietHours(quietHoursEnabled, quietStart, quietEnd)
        } else {
            QuietHours.Default.copy(enabled = quietHoursEnabled)
        }
        return AlertPrefs(newAppWarnings, simAlerts, wifiWarnings, quiet)
    }
}

object SettingsSerializer : Serializer<AppSettings> {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Set once at app start, before the first read. */
    @Volatile var failures: FailureReporter = FailureReporter.None

    override val defaultValue = AppSettings()

    /** A damaged settings file falls back to defaults rather than crashing on every start. */
    override suspend fun readFrom(input: InputStream): AppSettings {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) return defaultValue
        return try {
            json.decodeFromString(AppSettings.serializer(), bytes.decodeToString())
        } catch (e: IllegalArgumentException) { // SerializationException is one too
            failures.reportSafely("read-settings", e)
            defaultValue
        }
    }

    override suspend fun writeTo(t: AppSettings, output: OutputStream) {
        output.write(json.encodeToString(AppSettings.serializer(), t).toByteArray())
    }

}

class SettingsRepository(private val store: DataStore<AppSettings>) {
    val settings = store.data

    suspend fun current(): AppSettings = store.data.first()

    suspend fun update(change: (AppSettings) -> AppSettings) { store.updateData(change) }
}

/** Alerts still owed to the user, kept across restarts. */
class SettingsAlertOutbox(private val repo: SettingsRepository) : AlertOutbox {
    override suspend fun add(alerts: List<PendingAlert>) {
        if (alerts.isNotEmpty()) repo.update { s -> s.copy(pendingAlerts = (s.pendingAlerts + alerts.map { it.encode() }).distinct()) }
    }

    override suspend fun all(): List<PendingAlert> = repo.current().pendingAlerts.mapNotNull(PendingAlert::decode)

    override suspend fun remove(alert: PendingAlert) = repo.update { it.copy(pendingAlerts = it.pendingAlerts - alert.encode()) }
}

/** Held quiet-hours alerts live in settings so they survive a restart. */
class SettingsHeldStore(private val repo: SettingsRepository) : HeldStore {
    override suspend fun load(): HeldSummary = HeldSummary.restore(repo.current().heldSummary)
    override suspend fun save(summary: HeldSummary) = repo.update { it.copy(heldSummary = summary.save()) }
}
