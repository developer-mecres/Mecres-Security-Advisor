package com.mecres.security.risk

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.DeviceState
import com.mecres.security.model.Finding
import com.mecres.security.model.PermFlags
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.Severity
import java.time.Instant
import java.time.ZonedDateTime

/*
 * Ports between the pure pipeline and Android. Android modules implement them
 * (PackageManager, Settings, SubscriptionManager, Room, NotificationManager);
 * tests use the in-memory versions below.
 */

interface AppSource {
    suspend fun all(): List<AppSnapshot>
    suspend fun only(packages: Collection<String>): List<AppSnapshot>
}

interface DeviceSource { suspend fun read(): DeviceState }

interface SimSource { suspend fun read(): List<SimInfo> }

interface PlayProtectSource { suspend fun current(): PlayProtect }

interface FindingStore {
    suspend fun all(): List<Finding>
    suspend fun saveAll(findings: List<Finding>): List<Finding>
}

interface SnapshotStore {
    /** Null until the first full scan has finished. */
    suspend fun knownPackagesOrNull(): Set<String>?
    suspend fun all(): List<AppSnapshot>
    suspend fun trusted(): Set<String>
    /** The access each known app held at the last scan, by package name. */
    suspend fun flags(): Map<String, PermFlags> = all().associate { it.packageName to it.flags }
    suspend fun replaceAll(apps: List<AppSnapshot>)
    suspend fun upsert(apps: List<AppSnapshot>)
    suspend fun remove(packages: Collection<String>)
}

interface SimStore {
    suspend fun stored(): String?
    suspend fun store(hash: String)
}

/** The current remote config (last good signed copy, else the bundled one). */
fun interface SecurityConfigProvider {
    fun current(): com.mecres.security.model.SecurityConfig
}

/** "Check now" from the menu, Home and onboarding's first check. */
fun interface CheckNow {
    suspend fun run(): ScanResult
}

interface FindingListener {
    suspend fun opened(findings: List<Finding>, firstScan: Boolean)
    suspend fun fixed(findings: List<Finding>)
}

data class PhoneState(val overlayAllowed: Boolean, val interactive: Boolean, val keyguardLocked: Boolean)

data class AlertPrefs(
    val newAppWarnings: Boolean = true,
    val simAlerts: Boolean = true,
    val wifiWarnings: Boolean = true,
    val quietHours: QuietHours = QuietHours.Default,
)

interface AlertLog {
    suspend fun countNotified(severity: Severity, since: Instant): Int
    suspend fun record(findingId: Long, severity: Severity, at: Instant, channel: String)
}

interface HeldStore {
    suspend fun load(): HeldSummary
    suspend fun save(summary: HeldSummary)
}

interface AlertPresenter {
    suspend fun present(finding: Finding, decision: AlertDecision)
    suspend fun showSummary(count: Int)
}

interface SummaryScheduler {
    fun scheduleSummary(at: ZonedDateTime)
    fun overlayAtUnlock(findingId: Long)
}

// ---- In-memory versions, used by tests and previews ----

class InMemoryFindingStore : FindingStore {
    private val items = LinkedHashMap<Pair<Any, String>, Finding>()
    private var nextId = 1L
    override suspend fun all() = items.values.toList()
    override suspend fun saveAll(findings: List<Finding>): List<Finding> = findings.map { f ->
        val key = f.type to f.subject
        val id = items[key]?.id?.takeIf { it != 0L } ?: if (f.id != 0L) f.id else nextId++
        f.copy(id = id).also { items[key] = it }
    }
}

class InMemorySnapshotStore : SnapshotStore {
    private val apps = LinkedHashMap<String, AppSnapshot>()
    private val trustedPkgs = mutableSetOf<String>()
    private var scanned = false
    override suspend fun knownPackagesOrNull() = if (scanned) apps.keys.toSet() else null
    suspend fun knownPackages() = apps.keys.toSet()
    override suspend fun all() = apps.values.toList()
    override suspend fun trusted() = trustedPkgs.toSet()
    fun setUserTrusted(pkg: String, value: Boolean) { if (value) trustedPkgs += pkg else trustedPkgs -= pkg }
    override suspend fun replaceAll(apps: List<AppSnapshot>) { this.apps.clear(); upsert(apps); scanned = true }
    override suspend fun upsert(apps: List<AppSnapshot>) { apps.forEach { this.apps[it.packageName] = it } }
    override suspend fun remove(packages: Collection<String>) { packages.forEach { apps.remove(it) } }
}

class InMemorySimStore : SimStore {
    var stored: String? = null
    override suspend fun stored() = stored
    override suspend fun store(hash: String) { stored = hash }
}

class InMemoryAlertLog : AlertLog {
    private val entries = mutableListOf<Triple<Long, Severity, Instant>>()
    override suspend fun countNotified(severity: Severity, since: Instant) =
        entries.count { it.second == severity && !it.third.isBefore(since) }
    override suspend fun record(findingId: Long, severity: Severity, at: Instant, channel: String) {
        entries += Triple(findingId, severity, at)
    }
}

class InMemoryHeldStore : HeldStore {
    private var saved = ""
    override suspend fun load() = HeldSummary.restore(saved)
    override suspend fun save(summary: HeldSummary) { saved = summary.save() }
}
