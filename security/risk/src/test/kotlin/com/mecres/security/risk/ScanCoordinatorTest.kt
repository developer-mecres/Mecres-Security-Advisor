package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.DeviceState
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.Severity
import com.mecres.security.model.WifiSecurity
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ScanCoordinatorTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    private class Fakes {
        var apps = mutableListOf<AppSnapshot>()
        var device = DeviceState(false, false, true, LocalDate.of(2026, 12, 1), WifiSecurity.SECURED)
        var sims: List<SimInfo> = listOf(SimInfo(1, 2018, "in", 0, "405857"))
        var playProtect = PlayProtect.ON
        val findings = CountingFindings()
        val snapshots = InMemorySnapshotStore()
        val sim = InMemorySimStore()
        val alerted = mutableListOf<Finding>()
        val fixed = mutableListOf<Finding>()
    }

    private class CountingFindings(private val real: InMemoryFindingStore = InMemoryFindingStore()) : FindingStore by real {
        var saves = 0
        override suspend fun saveAll(findings: List<Finding>): List<Finding> { saves++; return real.saveAll(findings) }
    }

    private fun coordinator(f: Fakes, now: java.time.Instant = T0) = ScanCoordinator(
        apps = object : AppSource {
            override suspend fun all() = f.apps.toList()
            override suspend fun only(packages: Collection<String>) = f.apps.filter { it.packageName in packages }
        },
        device = object : DeviceSource { override suspend fun read() = f.device },
        sims = object : SimSource { override suspend fun read() = f.sims },
        findings = f.findings,
        snapshots = f.snapshots,
        simStore = f.sim,
        playProtect = object : PlayProtectSource { override suspend fun current() = f.playProtect },
        config = { SecurityConfig.Defaults },
        defaultSms = { null },
        engine = RiskEngine("com.mecres.securityadvisor"),
        reconciler = FindingReconciler(),
        onChange = object : FindingListener {
            override suspend fun opened(findings: List<Finding>, firstScan: Boolean) { if (!firstScan) f.alerted += findings }
            override suspend fun fixed(findings: List<Finding>) { f.fixed += findings }
        },
        clock = { now.atZone(zone) },
    )

    @Test fun `the first full scan stores apps and findings but alerts nothing`() = runTest {
        val f = Fakes()
        f.apps += app("com.quickloan.pro", installer = null)
        val r = coordinator(f).fullScan()
        assertThat(r.firstScan).isTrue()
        assertThat(f.snapshots.knownPackages()).containsExactly("com.quickloan.pro")
        assertThat(f.findings.all().single { it.type == FindingType.SIDELOADED }.severity).isEqualTo(Severity.P2)
        assertThat(f.alerted).isEmpty()
    }

    @Test fun `a new sideloaded app after the first scan alerts as P1`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        assertThat(f.alerted.single().severity).isEqualTo(Severity.P1)
        assertThat(f.alerted.single().subject).isEqualTo("com.quickloan.pro")
    }

    @Test fun `accessibility switched on later for a sideloaded app alerts once as P1`() = runTest {
        val f = Fakes()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).fullScan()
        f.apps[0] = f.apps[0].copy(flags = com.mecres.security.model.PermFlags.of(com.mecres.security.model.PermFlag.A11Y))
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        assertThat(f.alerted.map { it.type to it.severity }).containsExactly(FindingType.ACCESSIBILITY to Severity.P1)
    }

    @Test fun `a second identical scan writes no findings`() = runTest {
        val f = Fakes()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).fullScan()
        val before = f.findings.saves
        coordinator(f).fullScan()
        coordinator(f).deviceCheck()
        assertThat(f.findings.saves).isEqualTo(before)
    }

    @Test fun `a device check still sees an installed antivirus app`() = runTest {
        val f = Fakes()
        f.playProtect = PlayProtect.OFF
        f.apps += app("com.bitdefender.security")
        coordinator(f).fullScan()
        coordinator(f).deviceCheck()
        assertThat(f.findings.all().filter { it.type == FindingType.NO_ANTIVIRUS }).isEmpty()
    }

    @Test fun `removing the app fixes its finding`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        f.apps.clear()
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        assertThat(f.findings.all().single().state).isEqualTo(FindingState.FIXED)
        assertThat(f.fixed.map { it.subject }).containsExactly("com.quickloan.pro")
        assertThat(f.snapshots.knownPackages()).isEmpty()
    }

    @Test fun `a partial scan does not touch device findings`() = runTest {
        val f = Fakes()
        f.device = f.device.copy(usbDebugging = true)
        coordinator(f).fullScan()
        f.device = f.device.copy(usbDebugging = false)
        coordinator(f).partialScan(listOf("com.x"))
        assertThat(f.findings.all().single { it.type == FindingType.USB_DEBUGGING }.state).isEqualTo(FindingState.OPEN)
    }

    @Test fun `a changed SIM after the first reading alerts`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.sims = listOf(SimInfo(3, 1892, "in", 0, "40445"))
        coordinator(f).deviceCheck()
        assertThat(f.alerted.map { it.type }).containsExactly(FindingType.SIM_CHANGED)
    }

    @Test fun `no SIM reading keeps the stored SIM and alerts nothing`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        val stored = f.sim.stored
        f.sims = emptyList()
        coordinator(f).deviceCheck()
        assertThat(f.sim.stored).isEqualTo(stored)
        assertThat(f.alerted).isEmpty()
    }

    @Test fun `device check finds a turned-off screen lock`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.device = f.device.copy(screenLockSecure = false)
        coordinator(f).deviceCheck()
        assertThat(f.alerted.map { it.type }).containsExactly(FindingType.NO_SCREEN_LOCK)
    }

    @Test fun `user trusting an app lowers it to P3`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        f.snapshots.setUserTrusted("com.quickloan.pro", true)
        f.apps[0] = f.apps[0].copy(userTrusted = true)
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        assertThat(f.findings.all().single().severity).isEqualTo(Severity.P3)
    }

    // ---- Edge cases and races (review, 2026-12-19) ----

    @Test fun `an empty app list after a good scan is a read failure, not every app uninstalled`() = runTest {
        val f = Fakes()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).fullScan()
        f.apps.clear()
        val e = runCatching { coordinator(f).fullScan() }.exceptionOrNull()
        assertThat(e).isInstanceOf(AppListUnavailable::class.java)
        assertThat(f.findings.all().single { it.type == FindingType.SIDELOADED }.state).isEqualTo(FindingState.OPEN)
        assertThat(f.snapshots.knownPackages()).containsExactly("com.quickloan.pro")
        assertThat(f.fixed).isEmpty()
    }

    @Test fun `a partial scan with no packages changes nothing`() = runTest {
        val f = Fakes()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).fullScan()
        val before = f.findings.all()
        val r = coordinator(f).partialScan(emptyList())
        assertThat(r.opened).isEmpty()
        assertThat(f.findings.all()).isEqualTo(before)
    }

    @Test fun `our own app is never flagged`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.apps += app("com.mecres.securityadvisor", installer = null, flags = setOf(com.mecres.security.model.PermFlag.SMS))
        coordinator(f).partialScan(listOf("com.mecres.securityadvisor"))
        assertThat(f.alerted).isEmpty()
    }

    @Test fun `an app update doesn't create a second finding or alert again`() = runTest {
        val f = Fakes()
        coordinator(f).fullScan()
        f.apps += app("com.quickloan.pro", installer = null)
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        f.apps[0] = f.apps[0].copy(versionCode = 2)
        coordinator(f).partialScan(listOf("com.quickloan.pro"))
        assertThat(f.findings.all().filter { it.subject == "com.quickloan.pro" }).hasSize(1)
        assertThat(f.alerted).hasSize(1)
    }

    @Test fun `scans never overlap, even when started together`() = runTest {
        val f = Fakes()
        var running = 0
        var maxRunning = 0
        val slowApps = object : AppSource {
            override suspend fun all(): List<AppSnapshot> { running++; maxRunning = maxOf(maxRunning, running); kotlinx.coroutines.delay(50); running--; return f.apps.toList() }
            override suspend fun only(packages: Collection<String>): List<AppSnapshot> { running++; maxRunning = maxOf(maxRunning, running); kotlinx.coroutines.delay(50); running--; return f.apps.filter { it.packageName in packages } }
        }
        val c = ScanCoordinator(
            apps = slowApps, device = object : DeviceSource { override suspend fun read() = f.device },
            sims = object : SimSource { override suspend fun read() = f.sims }, findings = f.findings, snapshots = f.snapshots,
            simStore = f.sim, playProtect = object : PlayProtectSource { override suspend fun current() = PlayProtect.ON },
            config = { SecurityConfig.Defaults }, defaultSms = { null }, engine = RiskEngine("com.mecres.securityadvisor"),
            reconciler = FindingReconciler(),
            onChange = object : FindingListener {
                override suspend fun opened(findings: List<Finding>, firstScan: Boolean) { if (!firstScan) f.alerted += findings }
                override suspend fun fixed(findings: List<Finding>) { f.fixed += findings }
            },
            clock = { T0.atZone(zone) },
        )
        c.fullScan()
        f.apps += app("com.quickloan.pro", installer = null)
        kotlinx.coroutines.coroutineScope {
            repeat(5) { launch { c.partialScan(listOf("com.quickloan.pro")) } }
            launch { c.fullScan() }
        }
        assertThat(maxRunning).isEqualTo(1)
        assertThat(f.findings.all().filter { it.subject == "com.quickloan.pro" }).hasSize(1)
        assertThat(f.alerted).hasSize(1)
    }
}
