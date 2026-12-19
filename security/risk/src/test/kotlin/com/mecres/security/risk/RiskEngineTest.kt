package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.DeviceState
import com.mecres.security.model.FindingType
import com.mecres.security.model.OddPermissionHint
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.Severity
import com.mecres.security.model.WifiSecurity
import org.junit.Test
import java.time.LocalDate

class RiskEngineTest {
    private val today = LocalDate.of(2026, 12, 19)
    private val config = SecurityConfig.Defaults.copy(
        oddPermissionHints = listOf(OddPermissionHint(listOf("torch"), setOf(PermFlag.MIC, PermFlag.LOC))),
        antivirusPackages = setOf("com.bitdefender.security"),
    )
    private val cleanDevice = DeviceState(
        developerOptions = false, usbDebugging = false, screenLockSecure = true,
        securityPatch = today.minusDays(20), wifi = WifiSecurity.SECURED,
    )
    private val engine = RiskEngine(ownPackage = "com.mecres.securityadvisor")

    private fun run(
        apps: List<com.mecres.security.model.AppSnapshot>,
        known: Set<String>? = apps.map { it.packageName }.toSet(),
        device: DeviceState = cleanDevice,
        simChanged: Boolean = false,
        playProtect: PlayProtect = PlayProtect.ON,
        defaultSms: String? = null,
    ) = engine.evaluate(
        ScanInput(apps, known, device, config, simChanged, playProtect, today, defaultSms),
    )

    @Test fun `clean phone has no findings`() {
        assertThat(run(listOf(app("com.chatnow", flags = setOf(PermFlag.MIC))))).isEmpty()
    }

    @Test fun `new sideloaded app is P1`() {
        val qlp = app("com.quickloan.pro", installer = "com.google.android.packageinstaller", initiating = "com.android.chrome")
        val out = run(listOf(qlp), known = emptySet())
        assertThat(out).contains(Candidate(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P1))
    }

    @Test fun `new app with accessibility notification access or sms read is P1 each`() {
        val bad = app("com.bad", flags = setOf(PermFlag.A11Y, PermFlag.NOTIF, PermFlag.SMS))
        val out = run(listOf(bad), known = emptySet())
        assertThat(out).containsAtLeast(
            Candidate(FindingType.ACCESSIBILITY, "com.bad", Severity.P1),
            Candidate(FindingType.NOTIFICATION_ACCESS, "com.bad", Severity.P1),
            Candidate(FindingType.SMS_READ, "com.bad", Severity.P1),
        )
    }

    @Test fun `on the first scan the same apps are P2`() {
        val bad = app("com.bad", installer = null, flags = setOf(PermFlag.A11Y))
        val out = run(listOf(bad), known = null)
        assertThat(out).containsAtLeast(
            Candidate(FindingType.SIDELOADED, "com.bad", Severity.P2),
            Candidate(FindingType.ACCESSIBILITY, "com.bad", Severity.P2),
        )
        assertThat(out.none { it.severity == Severity.P1 && it.type != FindingType.NO_SCREEN_LOCK }).isTrue()
    }

    @Test fun `apps seen before are P2 not P1`() {
        val bad = app("com.bad", flags = setOf(PermFlag.NOTIF))
        val out = run(listOf(bad), known = setOf("com.bad"))
        assertThat(out).containsExactly(Candidate(FindingType.NOTIFICATION_ACCESS, "com.bad", Severity.P2))
    }

    @Test fun `an app the user trusts drops to P3 and lowers an open finding`() {
        val qlp = app("com.quickloan.pro", installer = null, trusted = true)
        val out = run(listOf(qlp), known = emptySet())
        assertThat(out).containsExactly(Candidate(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P3, lowersExisting = true))
    }

    @Test fun `preinstalled apps and the default sms app are not flagged for access`() {
        val messages = app("com.google.android.apps.messaging", installer = null, system = true, flags = setOf(PermFlag.SMS))
        val talkback = app("com.google.android.marvin.talkback", installer = null, system = true, flags = setOf(PermFlag.A11Y))
        val sms = app("com.textra", flags = setOf(PermFlag.SMS))
        assertThat(run(listOf(messages, talkback, sms), known = emptySet(), defaultSms = "com.textra")).isEmpty()
    }

    @Test fun `our own app is never flagged`() {
        val us = app("com.mecres.securityadvisor", installer = null, flags = setOf(PermFlag.NOTIF))
        assertThat(run(listOf(us), known = emptySet())).isEmpty()
    }

    @Test fun `apps allowed to install other apps are P2, preinstalled included`() {
        val chrome = app("com.android.chrome", system = true, updatedSystem = true, flags = setOf(PermFlag.INSTALL_UNKNOWN))
        assertThat(run(listOf(chrome))).containsExactly(Candidate(FindingType.INSTALL_UNKNOWN_APPS, "com.android.chrome", Severity.P2))
    }

    @Test fun `odd sensor access is P3`() {
        val torch = app("com.bright.torch", label = "Bright Torch", flags = setOf(PermFlag.MIC))
        assertThat(run(listOf(torch))).containsExactly(Candidate(FindingType.ODD_SENSOR_ACCESS, "com.bright.torch", Severity.P3))
    }

    @Test fun `device checks`() {
        val dev = cleanDevice.copy(developerOptions = true, usbDebugging = true, screenLockSecure = false)
        val out = run(emptyList(), device = dev)
        assertThat(out).containsExactly(
            Candidate(FindingType.DEVELOPER_OPTIONS, DeviceSubject.DEVELOPER_OPTIONS, Severity.P3),
            Candidate(FindingType.USB_DEBUGGING, DeviceSubject.USB_DEBUGGING, Severity.P2),
            Candidate(FindingType.NO_SCREEN_LOCK, DeviceSubject.SCREEN_LOCK, Severity.P1),
        )
    }

    @Test fun `unknown device values make no finding`() {
        val dev = DeviceState(null, null, null, null, WifiSecurity.UNKNOWN)
        assertThat(run(emptyList(), device = dev)).isEmpty()
    }

    @Test fun `old security patch is P3 after 90 days and P2 after 180`() {
        assertThat(run(emptyList(), device = cleanDevice.copy(securityPatch = today.minusDays(91))))
            .containsExactly(Candidate(FindingType.OLD_SECURITY_PATCH, DeviceSubject.SECURITY_PATCH, Severity.P3))
        assertThat(run(emptyList(), device = cleanDevice.copy(securityPatch = today.minusDays(181))))
            .containsExactly(Candidate(FindingType.OLD_SECURITY_PATCH, DeviceSubject.SECURITY_PATCH, Severity.P2))
    }

    @Test fun `SIM change is P1`() {
        assertThat(run(emptyList(), simChanged = true)).containsExactly(Candidate(FindingType.SIM_CHANGED, DeviceSubject.SIM, Severity.P1))
    }

    @Test fun `open Wi-Fi is P2 and names no network`() {
        val out = run(emptyList(), device = cleanDevice.copy(wifi = WifiSecurity.OPEN))
        assertThat(out).containsExactly(Candidate(FindingType.OPEN_WIFI, DeviceSubject.WIFI, Severity.P2))
    }

    @Test fun `no antivirus with Play Protect off is P2, either one alone is fine`() {
        assertThat(run(emptyList(), playProtect = PlayProtect.OFF))
            .containsExactly(Candidate(FindingType.NO_ANTIVIRUS, DeviceSubject.ANTIVIRUS, Severity.P2))
        assertThat(run(emptyList(), playProtect = PlayProtect.ON)).isEmpty()
        assertThat(run(listOf(app("com.bitdefender.security")), playProtect = PlayProtect.OFF)).isEmpty()
        assertThat(run(emptyList(), playProtect = PlayProtect.UNKNOWN)).isEmpty()
    }
}
