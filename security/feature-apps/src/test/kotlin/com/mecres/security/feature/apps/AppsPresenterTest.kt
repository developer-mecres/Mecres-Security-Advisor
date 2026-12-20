package com.mecres.security.feature.apps

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import com.mecres.security.model.Severity
import org.junit.Test
import java.time.Instant

class AppsPresenterTest {
    private val t0 = Instant.parse("2026-12-19T09:40:00Z")
    private fun app(pkg: String, label: String, vararg f: PermFlag, installer: String? = "com.android.vending") =
        AppSnapshot(pkg, label, 1, installer, installer, false, false, t0, t0, PermFlags.of(*f))

    private val apps = listOf(
        app("com.quickloan.pro", "Quick Loan Pro", PermFlag.SMS, PermFlag.A11Y, installer = null),
        app("com.bright.torch", "Bright Torch", PermFlag.NOTIF, PermFlag.MIC, PermFlag.LOC),
        app("com.chatnow", "ChatNow", PermFlag.NOTIF, PermFlag.MIC, PermFlag.CAM),
        app("com.mybank", "My Bank", PermFlag.SMS),
        app("com.mapgo", "MapGo", PermFlag.LOC),
    )
    private val findings = listOf(
        Finding(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P1, FindingState.OPEN, t0, t0),
        Finding(FindingType.ODD_SENSOR_ACCESS, "com.bright.torch", Severity.P3, FindingState.OPEN, t0, t0),
    )

    @Test fun `All lists apps with SMS, notification or accessibility access, flagged first`() {
        val rows = AppsPresenter.list(apps, findings, AppFilter.ALL)
        assertThat(rows.map { it.label }).containsExactly("Quick Loan Pro", "Bright Torch", "ChatNow", "My Bank").inOrder()
        assertThat(rows.first().flag).isEqualTo(AppFlag.OUTSIDE_STORE)
        assertThat(rows[1].flag).isEqualTo(AppFlag.ODD_ACCESS)
        assertThat(rows[2].flag).isNull()
    }

    @Test fun `tags show only the core accesses`() {
        val torch = AppsPresenter.list(apps, findings, AppFilter.ALL).first { it.label == "Bright Torch" }
        assertThat(torch.tags).containsExactly(PermFlag.NOTIF)
    }

    @Test fun `chips filter`() {
        assertThat(AppsPresenter.list(apps, findings, AppFilter.SMS).map { it.label }).containsExactly("Quick Loan Pro", "My Bank")
        assertThat(AppsPresenter.list(apps, findings, AppFilter.NOTIFICATIONS).map { it.label }).containsExactly("Bright Torch", "ChatNow")
        assertThat(AppsPresenter.list(apps, findings, AppFilter.ACCESSIBILITY).map { it.label }).containsExactly("Quick Loan Pro")
    }

    @Test fun `sensor audit lists apps per sensor and marks odd ones`() {
        val mic = AppsPresenter.sensor(apps, findings, PermFlag.MIC)
        assertThat(mic.map { it.label }).containsExactly("Bright Torch", "ChatNow")
        assertThat(mic.first { it.label == "Bright Torch" }.odd).isTrue()
        assertThat(mic.first { it.label == "ChatNow" }.odd).isFalse()
        assertThat(AppsPresenter.sensor(apps, findings, PermFlag.LOC).map { it.label }).containsExactly("Bright Torch", "MapGo")
    }

    @Test fun `letter avatar uses the first letter of the label`() {
        assertThat(AppsPresenter.letter("quick loan")).isEqualTo("Q")
        assertThat(AppsPresenter.letter("")).isEqualTo("?")
    }
}
