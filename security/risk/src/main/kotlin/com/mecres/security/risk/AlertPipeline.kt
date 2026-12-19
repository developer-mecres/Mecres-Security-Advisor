package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZonedDateTime

/**
 * Turns newly opened findings into alerts (section 6): applies the user's alert switches,
 * ranking, the 2-a-day cap and quiet hours. Held alerts become one summary at the window end.
 */
class AlertPipeline(
    private val ranker: AlertRanker,
    private val prefs: suspend () -> AlertPrefs,
    private val phone: () -> PhoneState,
    private val log: AlertLog,
    private val held: HeldStore,
    private val presenter: AlertPresenter,
    private val scheduler: SummaryScheduler,
    private val clock: () -> ZonedDateTime,
) : FindingListener {
    /** The held summary and the daily P2 count are read, changed and saved: one caller at a time. */
    private val lock = Mutex()

    override suspend fun opened(findings: List<Finding>, firstScan: Boolean) = lock.withLock {
        val p = prefs()
        val summary = held.load()
        var heldAny = false
        for (f in findings.sortedBy { it.severity.ordinal }) {
            if (switchedOff(f.type, p)) continue
            val now = clock()
            val startOfDay = now.toLocalDate().atStartOfDay(now.zone).toInstant()
            val ph = phone()
            val ctx = AlertContext(
                now = now,
                overlayAllowed = ph.overlayAllowed,
                interactive = ph.interactive,
                keyguardLocked = ph.keyguardLocked,
                p2NotificationsToday = log.countNotified(Severity.P2, startOfDay),
                quietHours = p.quietHours,
                firstScan = firstScan,
            )
            when (val d = ranker.decide(f, ctx)) {
                is AlertDecision.Overlay -> {
                    presenter.present(f, d)
                    log.record(f.id, f.severity, now.toInstant(), "overlay")
                }
                is AlertDecision.Notify -> {
                    presenter.present(f, d)
                    log.record(f.id, f.severity, now.toInstant(), "notif")
                    if (d.overlayAtUnlock) scheduler.overlayAtUnlock(f.id)
                }
                AlertDecision.Held -> {
                    summary.hold(f.id)
                    heldAny = true
                    p.quietHours.windowEnd(now)?.let { scheduler.scheduleSummary(it) }
                }
                AlertDecision.ScoreOnly -> Unit
            }
        }
        if (heldAny) held.save(summary)
    }

    override suspend fun fixed(findings: List<Finding>) = lock.withLock {
        val summary = held.load()
        findings.forEach { summary.forget(it.id) }
        held.save(summary)
    }

    /** Called by the one-time job at the end of quiet hours. */
    suspend fun releaseHeld() {
        val count = lock.withLock {
            val summary = held.load()
            summary.release().also { held.save(summary) }
        }
        if (count > 0) presenter.showSummary(count)
    }

    private fun switchedOff(type: FindingType, p: AlertPrefs): Boolean = when (type) {
        FindingType.SIDELOADED, FindingType.ACCESSIBILITY, FindingType.NOTIFICATION_ACCESS, FindingType.SMS_READ -> !p.newAppWarnings
        FindingType.SIM_CHANGED -> !p.simAlerts
        FindingType.OPEN_WIFI -> !p.wifiWarnings
        else -> false
    }
}
