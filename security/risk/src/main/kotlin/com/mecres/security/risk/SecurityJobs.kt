package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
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
) {
    /** The watch state (sequence, boot count, last full scan) is read and written by several jobs. */
    private val lock = Mutex()

    suspend fun changeWatch() = lock.withLock {
        val state = watch.load()
        val now = clock().toInstant()
        when (val a = ChangeWatchPolicy.decide(state, bootCount(), changedSince(state.lastSequence), now)) {
            WatchAction.FullScan -> { fullScanLocked(); Unit }
            WatchAction.Nothing -> Unit
            is WatchAction.Partial -> {
                scans.partialScan(a.packages)
                watch.save(state.copy(lastSequence = a.newSequence))
            }
        }
    }

    suspend fun fullScan(): ScanResult = lock.withLock { fullScanLocked() }

    private suspend fun fullScanLocked(): ScanResult {
        val seq = currentSequence()
        val r = scans.fullScan()
        watch.save(watch.load().copy(lastSequence = seq, bootCount = bootCount(), lastFullScan = clock().toInstant()))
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
