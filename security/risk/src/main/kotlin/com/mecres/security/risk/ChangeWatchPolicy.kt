package com.mecres.security.risk

import java.time.Duration
import java.time.Instant

data class WatchState(val lastSequence: Int?, val bootCount: Int?, val lastFullScan: Instant?)

/** PackageManager.getChangedPackages result; null from Android means nothing changed. */
data class ChangedPackagesResult(val sequenceNumber: Int, val packages: List<String>)

sealed interface WatchAction {
    data object FullScan : WatchAction
    data object Nothing : WatchAction
    data class Partial(val packages: List<String>, val newSequence: Int) : WatchAction
}

/** Section 5: getChangedPackages with the stored sequence; a reboot resets it, so full scan. */
object ChangeWatchPolicy {
    private val fullScanMaxAge: Duration = Duration.ofHours(6)
    private val dailyScanOverdue: Duration = Duration.ofHours(26)

    fun decide(state: WatchState, bootCount: Int?, changed: ChangedPackagesResult?, now: Instant): WatchAction = when {
        state.lastSequence == null || state.lastFullScan == null -> WatchAction.FullScan
        bootCount != null && state.bootCount != null && bootCount != state.bootCount -> WatchAction.FullScan
        // The daily scan can be delayed for days by battery limits; catch up from the change watch.
        Duration.between(state.lastFullScan ?: now, now) > dailyScanOverdue -> WatchAction.FullScan
        changed == null -> WatchAction.Nothing
        else -> WatchAction.Partial(changed.packages, changed.sequenceNumber)
    }

    /** On app open, a full scan if the last one is older than 6 hours. */
    fun onAppOpen(state: WatchState, now: Instant): Boolean {
        val last = state.lastFullScan ?: return true
        return Duration.between(last, now) > fullScanMaxAge
    }
}
