package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlertPipelineTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val noon = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, zone)
    private val night = ZonedDateTime.of(2026, 12, 19, 23, 0, 0, 0, zone)

    private class Recorder : AlertPresenter, SummaryScheduler {
        val shown = mutableListOf<Pair<Finding, AlertDecision>>()
        val summaries = mutableListOf<Int>()
        var scheduledAt: ZonedDateTime? = null
        var pendingOverlay = mutableListOf<Long>()
        override suspend fun present(finding: Finding, decision: AlertDecision) { shown += finding to decision }
        override suspend fun showSummary(count: Int) { summaries += count }
        override fun scheduleSummary(at: ZonedDateTime) { scheduledAt = at }
        override fun overlayAtUnlock(findingId: Long) { pendingOverlay += findingId }
    }

    private fun f(id: Long, sev: Severity, type: FindingType = FindingType.SIDELOADED) =
        Finding(type, "s$id", sev, FindingState.OPEN, T0, T0, id = id)

    private fun pipeline(
        r: Recorder,
        now: ZonedDateTime,
        prefs: AlertPrefs = AlertPrefs(),
        phone: PhoneState = PhoneState(overlayAllowed = true, interactive = true, keyguardLocked = false),
        log: InMemoryAlertLog = InMemoryAlertLog(),
        held: InMemoryHeldStore = InMemoryHeldStore(),
    ) = AlertPipeline(AlertRanker(), { prefs }, { phone }, log, held, r, r, { now })

    @Test fun `P1 during the day pops up`() = runTest {
        val r = Recorder()
        pipeline(r, noon).opened(listOf(f(1, Severity.P1)), firstScan = false)
        assertThat(r.shown.single().second).isEqualTo(AlertDecision.Overlay(silent = false))
    }

    @Test fun `P2 at night is held and a summary is scheduled for 7 AM`() = runTest {
        val r = Recorder()
        val held = InMemoryHeldStore()
        pipeline(r, night, held = held).opened(listOf(f(1, Severity.P2), f(2, Severity.P2)), firstScan = false)
        assertThat(r.shown).isEmpty()
        assertThat(r.scheduledAt).isEqualTo(ZonedDateTime.of(2026, 12, 20, 7, 0, 0, 0, zone))
        pipeline(r, noon, held = held).releaseHeld()
        assertThat(r.summaries).containsExactly(2)
    }

    @Test fun `no summary when nothing was held`() = runTest {
        val r = Recorder()
        pipeline(r, noon).releaseHeld()
        assertThat(r.summaries).isEmpty()
    }

    @Test fun `a fixed finding is taken out of the summary`() = runTest {
        val r = Recorder()
        val held = InMemoryHeldStore()
        val p = pipeline(r, night, held = held)
        p.opened(listOf(f(1, Severity.P2), f(2, Severity.P2)), firstScan = false)
        p.fixed(listOf(f(1, Severity.P2)))
        pipeline(r, noon, held = held).releaseHeld()
        assertThat(r.summaries).containsExactly(1)
    }

    @Test fun `third P2 of the day goes to the score only`() = runTest {
        val r = Recorder()
        val log = InMemoryAlertLog()
        val p = pipeline(r, noon, log = log)
        p.opened(listOf(f(1, Severity.P2), f(2, Severity.P2), f(3, Severity.P2)), firstScan = false)
        assertThat(r.shown.map { it.second }.filterIsInstance<AlertDecision.Notify>()).hasSize(2)
    }

    @Test fun `switched-off alert types never alert`() = runTest {
        val r = Recorder()
        val prefs = AlertPrefs(newAppWarnings = false, simAlerts = false, wifiWarnings = false)
        pipeline(r, noon, prefs).opened(
            listOf(f(1, Severity.P1), f(2, Severity.P1, FindingType.SIM_CHANGED), f(3, Severity.P2, FindingType.OPEN_WIFI)),
            firstScan = false,
        )
        assertThat(r.shown).isEmpty()
    }

    @Test fun `locked phone at night gets a silent lock screen alert and the pop-up at unlock`() = runTest {
        val r = Recorder()
        pipeline(r, night, phone = PhoneState(true, interactive = false, keyguardLocked = true))
            .opened(listOf(f(9, Severity.P1, FindingType.SIM_CHANGED)), firstScan = false)
        assertThat(r.shown.single().second).isEqualTo(AlertDecision.Notify(Priority.HIGH, silent = true, overlayAtUnlock = true))
        assertThat(r.pendingOverlay).containsExactly(9L)
    }

    @Test fun `first scan is quiet`() = runTest {
        val r = Recorder()
        pipeline(r, noon).opened(listOf(f(1, Severity.P1)), firstScan = true)
        assertThat(r.shown).isEmpty()
    }

    private class SlowHeldStore : HeldStore {
        private var saved = ""
        override suspend fun load(): HeldSummary { val v = saved; kotlinx.coroutines.delay(20); return HeldSummary.restore(v) }
        override suspend fun save(summary: HeldSummary) { kotlinx.coroutines.delay(20); saved = summary.save() }
    }

    @Test fun `two scans at night holding alerts at the same time lose neither`() = runTest {
        val r = Recorder()
        val held = SlowHeldStore()
        val p = AlertPipeline(AlertRanker(), { AlertPrefs() }, { PhoneState(true, false, true) }, InMemoryAlertLog(), held, r, r, { night })
        kotlinx.coroutines.coroutineScope {
            launch { p.opened(listOf(f(1, Severity.P2)), false) }
            launch { p.opened(listOf(f(2, Severity.P2, FindingType.USB_DEBUGGING)), false) }
        }
        p.releaseHeld()
        assertThat(r.summaries).containsExactly(2)
    }

    @Test fun `a finding fixed while the summary is released is not counted twice`() = runTest {
        val r = Recorder()
        val held = SlowHeldStore()
        val p = AlertPipeline(AlertRanker(), { AlertPrefs() }, { PhoneState(true, false, true) }, InMemoryAlertLog(), held, r, r, { night })
        p.opened(listOf(f(1, Severity.P2), f(2, Severity.P2, FindingType.USB_DEBUGGING)), false)
        kotlinx.coroutines.coroutineScope {
            launch { p.fixed(listOf(f(1, Severity.P2))) }
            launch { p.releaseHeld() }
        }
        p.releaseHeld()
        assertThat(r.summaries.sum()).isAtMost(2)
        assertThat(r.summaries.last()).isAtMost(1)
    }

    @Test fun `nothing held means no summary at the end of quiet hours`() = runTest {
        val r = Recorder()
        pipeline(r, night).releaseHeld()
        assertThat(r.summaries).isEmpty()
    }
}
