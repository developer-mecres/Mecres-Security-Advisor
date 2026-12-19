package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.Severity
import java.time.ZonedDateTime

enum class Priority { HIGH, NORMAL }

sealed interface AlertDecision {
    val makesSound: Boolean

    /** Overlay pop-up now (phone in use and unlocked). */
    data class Overlay(val silent: Boolean) : AlertDecision {
        override val makesSound get() = !silent
    }

    /** A notification; with overlayAtUnlock the pop-up follows at the next unlock. */
    data class Notify(val priority: Priority, val silent: Boolean, val overlayAtUnlock: Boolean) : AlertDecision {
        override val makesSound get() = !silent
    }

    /** Waits for the one summary when quiet hours end. */
    data object Held : AlertDecision {
        override val makesSound get() = false
    }

    /** No notification; shows in the safety score list. */
    data object ScoreOnly : AlertDecision {
        override val makesSound get() = false
    }
}

data class AlertContext(
    val now: ZonedDateTime,
    val overlayAllowed: Boolean,
    /** PowerManager.isInteractive() */
    val interactive: Boolean,
    /** KeyguardManager.isKeyguardLocked() */
    val keyguardLocked: Boolean,
    val p2NotificationsToday: Int,
    val quietHours: QuietHours,
    val firstScan: Boolean,
)

/**
 * Alert ranking (Arif, 2026-12-19). P1 pops up (or high-priority notification), P2 normal
 * notification at most 2 a day, P3 score only. Quiet hours: P1 still comes through at once,
 * silently ("If the phone is in active use, then it should alert. Immediately."); P2/P3 wait.
 * Nothing makes a sound during quiet hours.
 */
class AlertRanker(private val maxP2PerDay: Int = 2) {
    fun decide(f: Finding, ctx: AlertContext): AlertDecision {
        if (ctx.firstScan) return AlertDecision.ScoreOnly
        val quiet = ctx.quietHours.isQuiet(ctx.now)
        return when (f.severity) {
            Severity.P1 -> {
                val inUse = ctx.interactive && !ctx.keyguardLocked
                when {
                    inUse && ctx.overlayAllowed -> AlertDecision.Overlay(silent = quiet)
                    inUse -> AlertDecision.Notify(Priority.HIGH, silent = quiet, overlayAtUnlock = false)
                    else -> AlertDecision.Notify(Priority.HIGH, silent = quiet, overlayAtUnlock = ctx.overlayAllowed)
                }
            }
            Severity.P2 -> when {
                quiet -> AlertDecision.Held
                ctx.p2NotificationsToday >= maxP2PerDay -> AlertDecision.ScoreOnly
                else -> AlertDecision.Notify(Priority.NORMAL, silent = false, overlayAtUnlock = false)
            }
            Severity.P3 -> AlertDecision.ScoreOnly
        }
    }
}

/** Findings held during quiet hours; released as one summary count when the window ends. */
class HeldSummary private constructor(private val ids: LinkedHashSet<Long>) {
    constructor() : this(LinkedHashSet())

    fun hold(findingId: Long) { ids += findingId }
    fun forget(findingId: Long) { ids -= findingId }

    fun release(): Int = ids.size.also { ids.clear() }

    fun save(): String = ids.joinToString(",")

    companion object {
        fun restore(saved: String): HeldSummary =
            HeldSummary(saved.split(',').mapNotNull { it.trim().toLongOrNull() }.toCollection(LinkedHashSet()))
    }
}
