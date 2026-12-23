package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.SecurityConfig
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime

/** Android returned no apps at all after a good scan: treat as a failed read, not a mass uninstall. */
class AppListUnavailable : IllegalStateException("App list came back empty")

data class ScanResult(val firstScan: Boolean, val opened: List<Finding>, val fixed: List<Finding>, val appCount: Int)

/**
 * Runs a scan end to end (section 5): read, evaluate, reconcile, store, notify listeners.
 * Called by the background workers and on app open. Pure Kotlin so it is tested without a phone.
 */
class ScanCoordinator(
    private val apps: AppSource,
    private val device: DeviceSource,
    private val sims: SimSource,
    private val findings: FindingStore,
    private val snapshots: SnapshotStore,
    private val simStore: SimStore,
    private val playProtect: PlayProtectSource,
    private val config: () -> SecurityConfig,
    private val defaultSms: () -> String?,
    private val engine: RiskEngine,
    private val reconciler: FindingReconciler,
    private val onChange: FindingListener,
    private val clock: () -> ZonedDateTime,
) : Scans {
    /** Workers, the live install receiver, app open and Check now can all start scans: one at a time. */
    private val lock = Mutex()
    override suspend fun fullScan(): ScanResult = lock.withLock {
        val known = snapshots.knownPackagesOrNull()
        val installed = withTrust(apps.all())
        if (installed.isEmpty() && !known.isNullOrEmpty()) throw AppListUnavailable()
        val sim = readSim()
        val candidates = engine.evaluate(input(installed, known, sim.changed))
        val result = apply(candidates, ReconcileScope.Full, firstScan = known == null)
        snapshots.replaceAll(installed)
        sim.commit()
        result.copy(appCount = installed.size)
    }

    override suspend fun partialScan(packages: List<String>): ScanResult {
        if (packages.isEmpty()) return ScanResult(false, emptyList(), emptyList(), 0)
        if (snapshots.knownPackagesOrNull() == null) return fullScan()
        return lock.withLock { partialLocked(packages.distinct()) }
    }

    private suspend fun partialLocked(packages: List<String>): ScanResult {
        val known = snapshots.knownPackagesOrNull() ?: emptySet()
        val present = withTrust(apps.only(packages))
        val scope = ReconcileScope.Packages(packages.toSet())
        val candidates = engine.evaluate(input(present, known, simChanged = false))
            .filter { it.type.isAppFinding && it.subject in scope.packages }
        val result = apply(candidates, scope, firstScan = false)
        snapshots.upsert(present)
        snapshots.remove(packages - present.map { it.packageName }.toSet())
        return result.copy(appCount = present.size)
    }

    /** Device settings, SIM and Play Protect, without re-reading apps (every 6 h / 1 h). */
    override suspend fun deviceCheck(): ScanResult {
        if (snapshots.knownPackagesOrNull() == null) return fullScan()
        return lock.withLock {
            val known = snapshots.knownPackagesOrNull() ?: emptySet()
            val stored = snapshots.all()
            val sim = readSim()
            val candidates = engine.evaluate(input(stored, known, sim.changed)).filter { !it.type.isAppFinding }
            apply(candidates, ReconcileScope.Device, firstScan = false).also { sim.commit() }
        }
    }

    private suspend fun withTrust(list: List<com.mecres.security.model.AppSnapshot>): List<com.mecres.security.model.AppSnapshot> {
        val trusted = snapshots.trusted()
        return list.map { if (it.packageName in trusted) it.copy(userTrusted = true) else it }
    }

    private suspend fun input(list: List<com.mecres.security.model.AppSnapshot>, known: Set<String>?, simChanged: Boolean) = ScanInput(
        apps = list,
        knownPackages = known,
        device = device.read(),
        config = config(),
        simChanged = simChanged,
        playProtect = playProtect.current(),
        today = clock().toLocalDate(),
        defaultSmsPackage = defaultSms(),
    )

    /**
     * The new SIM hash is stored only after the finding is saved (offline review, 2026-12-21).
     * Before, it was stored first: if the app was killed in between (low memory, reboot), the next
     * check saw the same SIM and the possible SIM swap was never reported.
     */
    private inner class SimReading(val changed: Boolean, private val toStore: String?) {
        suspend fun commit() { toStore?.let { simStore.store(it) } }
    }

    private suspend fun readSim(): SimReading {
        val current = SimFingerprint.hash(sims.read())
        val stored = simStore.stored()
        return when (SimChange.check(stored, current)) {
            SimChange.Result.FirstSeen -> SimReading(false, current)
            SimChange.Result.Changed -> SimReading(true, SimChange.remember(stored!!, current!!))
            SimChange.Result.Same, SimChange.Result.NoReading -> SimReading(false, null)
        }
    }

    private suspend fun apply(candidates: List<Candidate>, scope: ReconcileScope, firstScan: Boolean): ScanResult {
        val now = clock().toInstant()
        val r = reconciler.reconcile(findings.all(), candidates, now, scope)
        val saved = findings.saveAll(r.findings).associateBy { it.type to it.subject }
        val opened = r.newlyOpened.mapNotNull { saved[it.type to it.subject] }
        val fixed = r.newlyFixed.mapNotNull { saved[it.type to it.subject] }
        if (opened.isNotEmpty()) onChange.opened(opened, firstScan)
        if (fixed.isNotEmpty()) onChange.fixed(fixed)
        return ScanResult(firstScan, opened, fixed, 0)
    }
}
