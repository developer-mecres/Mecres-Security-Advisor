package com.mecres.security.feature.home

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import org.junit.Test
import java.time.Instant

class HomePresenterTest {
    private val t0 = Instant.parse("2026-12-19T09:40:00Z")
    private fun f(type: FindingType, subject: String, sev: Severity, state: FindingState = FindingState.OPEN) = Finding(type, subject, sev, state, t0, t0)

    private fun build(findings: List<Finding>, fmd: Boolean = true, pm: Boolean = true, ticked: Int = 0, total: Int = 8) =
        HomePresenter.build(findings, appCount = 84, ticked = ticked, total = total, findMyDeviceDone = fmd, passwordManagerFound = pm, lastCheck = "9:40 AM")

    @Test fun `all good shows 10, looking good and no next fix`() {
        val s = build(emptyList())
        assertThat(s.score).isEqualTo(10)
        assertThat(s.fixes).isEmpty()
        assertThat(s.appsChecked).isEqualTo(84)
        assertThat(s.needALook).isEqualTo(0)
    }

    @Test fun `prototype example - sideloaded app, odd flashlight, no Find My Device, no password manager`() {
        val s = build(
            listOf(f(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P1), f(FindingType.ODD_SENSOR_ACCESS, "com.bright.torch", Severity.P3)),
            fmd = false, pm = false,
        )
        assertThat(s.score).isEqualTo(7)
        assertThat(s.fixes.first()).isEqualTo(FixItem.FromFinding(s.fixes.first().let { (it as FixItem.FromFinding).finding }))
        assertThat((s.fixes.first() as FixItem.FromFinding).finding.subject).isEqualTo("com.quickloan.pro")
        assertThat(s.fixes).contains(FixItem.FindMyDevice)
        assertThat(s.fixes).contains(FixItem.PasswordManager)
        assertThat(s.needALook).isEqualTo(2)
    }

    @Test fun `findings come before self-tick items, most serious first`() {
        val s = build(listOf(f(FindingType.USB_DEBUGGING, "device:usb_debugging", Severity.P2), f(FindingType.NO_SCREEN_LOCK, "device:screen_lock", Severity.P1)), fmd = false)
        assertThat((s.fixes[0] as FixItem.FromFinding).finding.type).isEqualTo(FindingType.NO_SCREEN_LOCK)
        assertThat((s.fixes[1] as FixItem.FromFinding).finding.type).isEqualTo(FindingType.USB_DEBUGGING)
        assertThat(s.fixes[2]).isEqualTo(FixItem.FindMyDevice)
    }

    @Test fun `fixed findings are not shown`() {
        val s = build(listOf(f(FindingType.SIDELOADED, "q", Severity.P1, FindingState.FIXED)))
        assertThat(s.fixes).isEmpty()
        assertThat(s.score).isEqualTo(10)
    }

    @Test fun `need a look counts apps once even with several findings`() {
        val s = build(listOf(f(FindingType.SIDELOADED, "q", Severity.P1), f(FindingType.SMS_READ, "q", Severity.P1), f(FindingType.USB_DEBUGGING, "device:usb_debugging", Severity.P2)))
        assertThat(s.needALook).isEqualTo(1)
    }

    @Test fun `ring progress follows the score`() {
        assertThat(build(emptyList()).ringProgress).isEqualTo(1f)
        assertThat(build(listOf(f(FindingType.SIDELOADED, "q", Severity.P1))).ringProgress).isWithin(0.001f).of(0.7f)
    }
}
