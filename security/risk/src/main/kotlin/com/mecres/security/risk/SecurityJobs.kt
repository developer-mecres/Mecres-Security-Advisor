package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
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
    private val prefs: () -> AlertPrefs,
    private val clock: () -> ZonedDateTime,
) {
    suspend fun changeWatch() {
        val state = watch.load()
        val now = clock().toInstant()
        when (val a = ChangeWatchPolicy.decide(state, bootCount(), changedSince(state.lastSequence), now)) {
            WatchAction.FullScan -> fullScan()
            WatchAction.Nothing -> Unit
            is WatchAction.Partial -> {
                scans.partialScan(a.packages)
                watch.save(state.copy(lastSequence = a.newSequence))
            }
        }
    }

    suspend fun fullScan(): ScanResult {
        val seq = currentSequence()
        val r = scans.fullScan()
        watch.save(watch.load().copy(lastSequence = seq, bootCount = bootCount(), lastFullScan = clock().toInstant()))
        return r
    }

    suspend fun deviceCheck(): ScanResult = scans.deviceCheck()

    /** True when it ran a scan. */
    suspend fun onAppOpen(): Boolean {
        if (!ChangeWatchPolicy.onAppOpen(watch.load(), clock().toInstant())) return false
        fullScan()
        return true
    }

    /** Daily at 10:00 (Schedules): one reminder per sideloaded app still on the phone. */
    suspend fun sideloadReminder() {
        val p = prefs()
        if (!p.newAppWarnings || p.quietHours.isQuiet(clock())) return
        findings.all().filter { it.type == FindingType.SIDELOADED && it.state == FindingState.OPEN }.forEach(remind)
    }
}
