package com.mecres.security.risk

import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import kotlin.time.Duration.Companion.seconds

/** Which packages hold accessibility or notification access right now. */
data class SpecialAccess(val accessibility: Set<String>, val notificationListeners: Set<String>)

/** Two small settings reads: cheap enough for every change watch. */
fun interface SpecialAccessSource {
    suspend fun specialAccess(): SpecialAccess
}

/**
 * Finds apps whose accessibility or notification access was switched on or off since the last
 * scan. Android's changed-packages list only covers installs and updates, so without this a grant
 * waited for the next full scan.
 *
 * Keeps no state of its own: it compares with the saved snapshots, which the rescan it causes
 * brings up to date. Apps not in the snapshots yet are left to the changed-packages list.
 */
class AccessWatch(
    private val source: SpecialAccessSource,
    private val snapshots: SnapshotStore,
    private val guard: OperationGuard = OperationGuard(),
) {
    suspend fun changedPackages(): Set<String> {
        val before = snapshots.flags()
        if (before.isEmpty()) return emptySet()
        val now = guard.run("read-access", READ_BUDGET) { source.specialAccess() }
        return before.filter { (pkg, flags) -> differs(pkg, flags, now) }.keys
    }

    private fun differs(pkg: String, flags: PermFlags, now: SpecialAccess): Boolean =
        (PermFlag.A11Y in flags) != (pkg in now.accessibility) || (PermFlag.NOTIF in flags) != (pkg in now.notificationListeners)

    private companion object { val READ_BUDGET = 15.seconds }
}
