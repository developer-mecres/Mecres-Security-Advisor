package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime

/** What the background jobs need from a scanner; ScanCoordinator is the real one. */
interface Scans {
    suspend fun fullScan(): ScanResult
    suspend fun partialScan(packages: List<String>): ScanResult
    suspend fun deviceCheck(): ScanResult
}

interface WatchStore {
    suspend fun load(): WatchState
    suspend fun save(state: WatchState)
}

/** The background jobs' logic (section 5 and 13), kept off Android so it is tested here. */
class SecurityJobs(
    private val scans: Scans,
    private val watch: WatchStore,
    private val changedSince: (Int?) -> ChangedPackagesResult?,
    private val currentSequence: () -> Int,
    private val bootCount: () -> Int?,
    private val findings: FindingStore,
    private val remind: (Finding) -> Unit,
    private val prefs: suspend () -> AlertPrefs,
    private val clock: () -> ZonedDateTime,
    /** Apps whose accessibility or notification access changed (see [AccessWatch]). */
    private val accessChanged: suspend () -> Set<String> = { emptySet() },
    private val failures: FailureReporter = FailureReporter.None,
    private val housekeeping: Housekeeping = Housekeeping.None,
) {
    /** The watch state (sequence, boot count, last full scan) is read and written by several jobs. */
    private val lock = Mutex()

    /** Every 15 minutes: rescans apps that were installed, updated or removed, or whose access changed. */
    suspend fun changeWatch(): Unit = lock.withLock {
        val state = watch.load()
        val now = clock().toInstant()
        val action = ChangeWatchPolicy.decide(state, bootCount(), changedSince(state.lastSequence), now)
        if (action == WatchAction.FullScan) {
            fullScanLocked()
            return@withLock
        }
        val changed = action as? WatchAction.Partial
        val packages = (changed?.packages.orEmpty() + orReport("access-watch", emptySet()) { accessChanged() }).distinct()
        if (packages.isNotEmpty()) scans.partialScan(packages)
        if (changed != null) watch.save(state.copy(lastSequence = changed.newSequence))
    }

    /** For side steps: a failure is reported and the main job carries on with [fallback]. */
    private suspend fun <T> orReport(step: String, fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        failures.reportSafely(step, e)
        fallback
    }

    suspend fun fullScan(): ScanResult = lock.withLock { fullScanLocked() }

    private suspend fun fullScanLocked(): ScanResult {
        val seq = currentSequence()
        val r = scans.fullScan()
        watch.save(watch.load().copy(lastSequence = seq, bootCount = bootCount(), lastFullScan = clock().toInstant()))
        // The scan is done and saved; failing to tidy up must not make it run again.
        orReport("housekeeping", Unit) { housekeeping.prune(clock().toInstant()) }
        return r
    }

    suspend fun deviceCheck(): ScanResult = scans.deviceCheck()

    /** True when it ran a scan. */
    suspend fun onAppOpen(): Boolean = lock.withLock {
        if (!ChangeWatchPolicy.onAppOpen(watch.load(), clock().toInstant())) return@withLock false
        fullScanLocked()
        true
    }

    /** Daily at 10:00 (Schedules): one reminder per sideloaded app still on the phone. */
    suspend fun sideloadReminder() {
        val p = prefs()
        if (!p.newAppWarnings || p.quietHours.isQuiet(clock())) return
        findings.all().filter { it.type == FindingType.SIDELOADED && it.state == FindingState.OPEN && it.severity != Severity.P3 }.forEach(remind)
    }
}
