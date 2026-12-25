package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import java.time.Duration
import java.time.Instant

sealed interface ReconcileScope {
    /** A full scan: anything not seen again is fixed. */
    data object Full : ReconcileScope
    /** A partial scan of changed packages: only their app findings can be fixed. */
    data class Packages(val packages: Set<String>) : ReconcileScope
    /** A device check: only device findings can be fixed. */
    data object Device : ReconcileScope
}

data class ReconcileResult(
    val findings: List<Finding>,
    val newlyOpened: List<Finding>,
    val newlyFixed: List<Finding>,
    /** What has to be written: everything new or different. Being seen again is saved once a day. */
    val changed: List<Finding>,
)

/**
 * Merges a scan's candidates into stored findings.
 * A finding that started serious (P1) stays serious while open, unless the user's own
 * choice lowers it. Event findings (SIM change) stay open for 7 days unless dismissed.
 */
class FindingReconciler(private val eventLifetime: Duration = Duration.ofDays(7)) {
    fun reconcile(
        existing: List<Finding>,
        candidates: List<Candidate>,
        now: Instant,
        scope: ReconcileScope = ReconcileScope.Full,
    ): ReconcileResult {
        val byKey = existing.associateBy { it.type to it.subject }.toMutableMap()
        val seen = HashSet<Pair<FindingType, String>>()
        val opened = mutableListOf<Finding>()
        val fixed = mutableListOf<Finding>()

        for (c in candidates) {
            val key = c.type to c.subject
            seen += key
            val old = byKey[key]
            byKey[key] = when {
                old == null -> Finding(c.type, c.subject, c.severity, FindingState.OPEN, now, now).also { opened += it }
                old.state == FindingState.OPEN -> old.copy(lastSeen = now, severity = merged(old.severity, c))
                old.state == FindingState.DISMISSED && old.dismissedUntil?.isAfter(now) == true ->
                    old.copy(lastSeen = now)
                else -> old.copy(
                    state = FindingState.OPEN, severity = c.severity, firstSeen = now, lastSeen = now, dismissedUntil = null,
                ).also { opened += it }
            }
        }

        for ((key, f) in byKey.toMap()) {
            if (f.state != FindingState.OPEN || key in seen || !inScope(f, scope)) continue
            val stillLive = f.type.isEvent && Duration.between(f.firstSeen, now) <= eventLifetime
            if (!stillLive) byKey[key] = f.copy(state = FindingState.FIXED, lastSeen = now).also { fixed += it }
        }
        val before = existing.associateBy { it.type to it.subject }
        val changed = byKey.filter { (key, f) -> needsSaving(before[key], f) }.values.toList()
        return ReconcileResult(byKey.values.toList(), opened, fixed, changed)
    }

    private fun needsSaving(old: Finding?, new: Finding): Boolean = when {
        old == null || old.copy(lastSeen = new.lastSeen) != new -> true
        // abs: a clock that was moved back still gets a fresh time.
        else -> Duration.between(old.lastSeen, new.lastSeen).abs() >= SEEN_AGAIN_EVERY
    }

    private fun merged(old: Severity, c: Candidate): Severity =
        if (old == Severity.P1 && c.severity == Severity.P2 && !c.lowersExisting) Severity.P1 else c.severity

    private fun inScope(f: Finding, scope: ReconcileScope) = when (scope) {
        ReconcileScope.Full -> true
        is ReconcileScope.Packages -> f.type.isAppFinding && f.subject in scope.packages
        ReconcileScope.Device -> !f.type.isAppFinding
    }

    private companion object { val SEEN_AGAIN_EVERY: Duration = Duration.ofDays(1) }
}
