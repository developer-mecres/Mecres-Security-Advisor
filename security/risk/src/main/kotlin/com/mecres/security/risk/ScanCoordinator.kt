package com.mecres.security.risk

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.FindingState
import com.mecres.security.model.PermFlags
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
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
// Each parameter is one port of the pipeline, named at the single place it is wired (AppModule).
@Suppress("LongParameterList")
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
    private val outbox: AlertOutbox = InMemoryAlertOutbox(),
    private val guard: OperationGuard = OperationGuard(),
    private val failures: FailureReporter = FailureReporter.None,
) : Scans {
    /** Workers, the live install receiver, app open and Check now can all start scans: one at a time. */
    private val lock = Mutex()
    override suspend fun fullScan(): ScanResult = lock.withLock { fullLocked() }

    private suspend fun fullLocked(): ScanResult {
        deliverPending()
        val known = snapshots.knownPackagesOrNull()
        val installed = withTrust(guard.run("read-apps", FULL_READ) { apps.all() })
        if (installed.isEmpty() && !known.isNullOrEmpty()) throw AppListUnavailable()
        val sim = readSim()
        val candidates = engine.evaluate(input(installed, known, sim.changed, if (known == null) emptyMap() else snapshots.flags()))
        val result = apply(candidates, ReconcileScope.Full, firstScan = known == null)
        snapshots.replaceAll(installed)
        sim.commit()
        return result.copy(appCount = installed.size)
    }

    override suspend fun partialScan(packages: List<String>): ScanResult {
        if (packages.isEmpty()) return ScanResult(false, emptyList(), emptyList(), 0)
        // Checked inside the lock: several first-run jobs must not each do their own full scan.
        return lock.withLock { if (snapshots.knownPackagesOrNull() == null) fullLocked() else partialLocked(packages.distinct()) }
    }

    private suspend fun partialLocked(packages: List<String>): ScanResult {
        deliverPending()
        val known = snapshots.knownPackagesOrNull() ?: emptySet()
        val present = withTrust(guard.run("read-some-apps", PART_READ) { apps.only(packages) })
        val scope = ReconcileScope.Packages(packages.toSet())
        val candidates = engine.evaluate(input(present, known, simChanged = false, previous = snapshots.flags()))
            .filter { it.type.isAppFinding && it.subject in scope.packages }
        val result = apply(candidates, scope, firstScan = false)
        snapshots.upsert(present)
        snapshots.remove(packages - present.map { it.packageName }.toSet())
        return result.copy(appCount = present.size)
    }

    /** Device settings, SIM and Play Protect, without re-reading apps (hourly). */
    override suspend fun deviceCheck(): ScanResult = lock.withLock {
        val known = snapshots.knownPackagesOrNull()
        if (known == null) {
            fullLocked()
        } else {
            deliverPending()
            val sim = readSim()
            // Only the package names are needed (is an antivirus app installed), not every app's row.
            val candidates = engine.evaluate(input(emptyList(), known, sim.changed)).filter { !it.type.isAppFinding }
            apply(candidates, ReconcileScope.Device, firstScan = false).also { sim.commit() }
        }
    }

    private suspend fun withTrust(list: List<AppSnapshot>): List<AppSnapshot> {
        val trusted = snapshots.trusted()
        return list.map { if (it.packageName in trusted) it.copy(userTrusted = true) else it }
    }

    private suspend fun input(
        list: List<AppSnapshot>, known: Set<String>?, simChanged: Boolean, previous: Map<String, PermFlags> = emptyMap(),
    ) = ScanInput(
        apps = list,
        knownPackages = known,
        device = guard.run("read-device", SHORT_READ) { device.read() },
        config = config(),
        simChanged = simChanged,
        playProtect = playProtect.current(),
        today = clock().toLocalDate(),
        defaultSmsPackage = defaultSms(),
        previousFlags = previous,
        now = clock().toInstant(),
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
        val current = SimFingerprint.hash(guard.run("read-sim", SHORT_READ) { sims.read() })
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
        // Noted before saving: once a finding is saved as open it is never "new" again.
        outbox.add(r.newlyOpened.map { PendingAlert(it.type, it.subject, firstScan) })
        val saved = (if (r.changed.isEmpty()) emptyList() else findings.saveAll(r.changed)).associateBy { it.type to it.subject }
        val opened = r.newlyOpened.mapNotNull { saved[it.type to it.subject] }
        val fixed = r.newlyFixed.mapNotNull { saved[it.type to it.subject] }
        deliverPending()
        if (fixed.isNotEmpty()) onChange.fixed(fixed)
        return ScanResult(firstScan, opened, fixed, 0)
    }

    /**
     * Sends every alert still owed, most serious first. A failed or stuck alert stays queued and
     * is tried again by the next scan; it never stops the scan itself.
     */
    private suspend fun deliverPending() {
        val pending = outbox.all()
        if (pending.isEmpty()) return
        val open = findings.all().filter { it.state == FindingState.OPEN }.associateBy { it.type to it.subject }
        pending.sortedBy { open[it.type to it.subject]?.severity }.forEach { alert ->
            val finding = open[alert.type to alert.subject]
            if (finding == null || send(finding, alert.firstScan)) outbox.remove(alert)
        }
    }

    private suspend fun send(finding: Finding, firstScan: Boolean): Boolean = try {
        guard.run("alert", SHORT_READ) { onChange.opened(listOf(finding), firstScan) }
        true
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        failures.reportSafely("alert", e)
        false
    }

    private companion object {
        val FULL_READ = 2.minutes
        val PART_READ = 30.seconds
        val SHORT_READ = 15.seconds
    }
}
