package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlertRankerTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val day = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, zone)
    private val night = ZonedDateTime.of(2026, 12, 19, 23, 30, 0, 0, zone)
    private val ranker = AlertRanker()

    private fun finding(sev: Severity, type: FindingType = FindingType.SIDELOADED) =
        Finding(type, "x", sev, FindingState.OPEN, T0, T0)

    private fun ctx(
        now: ZonedDateTime = day,
        overlay: Boolean = true,
        interactive: Boolean = true,
        locked: Boolean = false,
        p2Today: Int = 0,
        quiet: QuietHours = QuietHours.Default,
        firstScan: Boolean = false,
    ) = AlertContext(now, overlay, interactive, locked, p2Today, quiet, firstScan)

    @Test fun `P1 in use pops up with sound outside quiet hours`() {
        assertThat(ranker.decide(finding(Severity.P1), ctx())).isEqualTo(AlertDecision.Overlay(silent = false))
    }

    @Test fun `P1 without overlay permission is a high priority notification`() {
        assertThat(ranker.decide(finding(Severity.P1), ctx(overlay = false)))
            .isEqualTo(AlertDecision.Notify(Priority.HIGH, silent = false, overlayAtUnlock = false))
    }

    @Test fun `P1 with the screen off or locked goes to the lock screen and pops up at unlock`() {
        assertThat(ranker.decide(finding(Severity.P1), ctx(interactive = false)))
            .isEqualTo(AlertDecision.Notify(Priority.HIGH, silent = false, overlayAtUnlock = true))
        assertThat(ranker.decide(finding(Severity.P1), ctx(locked = true)))
            .isEqualTo(AlertDecision.Notify(Priority.HIGH, silent = false, overlayAtUnlock = true))
    }

    @Test fun `P1 in quiet hours with the phone in use pops up at once, silently`() {
        assertThat(ranker.decide(finding(Severity.P1), ctx(now = night))).isEqualTo(AlertDecision.Overlay(silent = true))
    }

    @Test fun `P1 in quiet hours with the phone locked is a silent lock screen notification`() {
        assertThat(ranker.decide(finding(Severity.P1, FindingType.SIM_CHANGED), ctx(now = night, locked = true)))
            .isEqualTo(AlertDecision.Notify(Priority.HIGH, silent = true, overlayAtUnlock = true))
    }

    @Test fun `P2 is a normal notification, at most 2 a day`() {
        assertThat(ranker.decide(finding(Severity.P2), ctx(p2Today = 0)))
            .isEqualTo(AlertDecision.Notify(Priority.NORMAL, silent = false, overlayAtUnlock = false))
        assertThat(ranker.decide(finding(Severity.P2), ctx(p2Today = 1)))
            .isEqualTo(AlertDecision.Notify(Priority.NORMAL, silent = false, overlayAtUnlock = false))
        assertThat(ranker.decide(finding(Severity.P2), ctx(p2Today = 2))).isEqualTo(AlertDecision.ScoreOnly)
    }

    @Test fun `P2 in quiet hours is held for the summary`() {
        assertThat(ranker.decide(finding(Severity.P2), ctx(now = night))).isEqualTo(AlertDecision.Held)
    }

    @Test fun `P3 only shows in the safety score`() {
        assertThat(ranker.decide(finding(Severity.P3), ctx())).isEqualTo(AlertDecision.ScoreOnly)
        assertThat(ranker.decide(finding(Severity.P3), ctx(now = night))).isEqualTo(AlertDecision.ScoreOnly)
    }

    @Test fun `the first scan never alerts, its findings are on the home screen`() {
        assertThat(ranker.decide(finding(Severity.P1), ctx(firstScan = true))).isEqualTo(AlertDecision.ScoreOnly)
    }

    @Test fun `nothing makes a sound in quiet hours, ever`() {
        val decisions = Severity.entries.flatMap { sev ->
            listOf(true, false).flatMap { interactive ->
                listOf(true, false).map { overlay ->
                    ranker.decide(finding(sev), ctx(now = night, interactive = interactive, overlay = overlay))
                }
            }
        }
        decisions.forEach { assertThat(it.makesSound).isFalse() }
    }

    @Test fun `quiet hours switched off behaves like daytime`() {
        assertThat(ranker.decide(finding(Severity.P2), ctx(now = night, quiet = QuietHours.Default.copy(enabled = false))))
            .isEqualTo(AlertDecision.Notify(Priority.NORMAL, silent = false, overlayAtUnlock = false))
    }
}
