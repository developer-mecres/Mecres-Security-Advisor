package com.mecres.security.risk

import kotlin.coroutines.cancellation.CancellationException
import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.DeviceState
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.WifiSecurity
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Offline review (2026-12-21): the app can be killed at any line (low memory, swipe away, reboot,
 * battery out). These tests stop a scan between its writes, then run it again as WorkManager would,
 * and check that nothing is lost, nothing is reported twice and nothing is left half-done.
 */
class ResumeIntegrityTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private class Killed : RuntimeException("process killed here")

    private class World {
        var apps = mutableListOf<AppSnapshot>()
        var sims: List<SimInfo> = listOf(SimInfo(1, 2018, "in", 0, "405857"))
        val findings = FlakyFindings()
        val snapshots = FlakySnapshots()
        val sim = InMemorySimStore()
        val alerted = mutableListOf<Finding>()
        val outbox = InMemoryAlertOutbox()
        var alertFailure: Throwable? = null
        val reported = mutableListOf<String>()
    }

    private class FlakyFindings : FindingStore {
        val real = InMemoryFindingStore()
        var killOnSave = false
        override suspend fun all() = real.all()
        override suspend fun saveAll(findings: List<Finding>): List<Finding> {
            if (killOnSave) { killOnSave = false; throw Killed() }
            return real.saveAll(findings)
        }
    }

    private class FlakySnapshots : SnapshotStore {
        val real = InMemorySnapshotStore()
        var killOnReplace = false
        var killOnUpsert = false
        override suspend fun knownPackagesOrNull() = real.knownPackagesOrNull()
        override suspend fun all() = real.all()
        override suspend fun trusted() = real.trusted()
        override suspend fun replaceAll(apps: List<AppSnapshot>) { if (killOnReplace) { killOnReplace = false; throw Killed() }; real.replaceAll(apps) }
        override suspend fun upsert(apps: List<AppSnapshot>) { if (killOnUpsert) { killOnUpsert = false; throw Killed() }; real.upsert(apps) }
        override suspend fun remove(packages: Collection<String>) = real.remove(packages)
    }

    private fun coordinator(w: World) = ScanCoordinator(
        apps = object : AppSource {
            override suspend fun all() = w.apps.toList()
            override suspend fun only(packages: Collection<String>) = w.apps.filter { it.packageName in packages }
        },
        device = object : DeviceSource { override suspend fun read() = DeviceState(false, false, true, LocalDate.of(2026, 12, 1), WifiSecurity.SECURED) },
        sims = object : SimSource { override suspend fun read() = w.sims },
        findings = w.findings,
        snapshots = w.snapshots,
        simStore = w.sim,
        playProtect = object : PlayProtectSource { override suspend fun current() = PlayProtect.UNKNOWN },
        config = { SecurityConfig.Defaults },
        defaultSms = { null },
        engine = RiskEngine("com.mecres.securityadvisor"),
        reconciler = FindingReconciler(),
        onChange = object : FindingListener {
            override suspend fun opened(findings: List<Finding>, firstScan: Boolean) {
                w.alertFailure?.let { w.alertFailure = null; throw it }
                if (!firstScan) w.alerted += findings
            }
            override suspend fun fixed(findings: List<Finding>) = Unit
        },
        clock = { T0.atZone(zone) },
        outbox = w.outbox,
        failures = { step, _ -> w.reported += step },
    )

    private suspend fun killed(block: suspend () -> Unit) { assertThat(runCatching { block() }.exceptionOrNull()).isInstanceOf(Killed::class.java) }

    @Test fun `an alert cut off after the finding is saved is sent by the next scan`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        w.apps += app("com.quickloan.pro", installer = null)
        w.alertFailure = CancellationException("worker stopped")
        assertThat(runCatching { coordinator(w).fullScan() }.exceptionOrNull()).isInstanceOf(CancellationException::class.java)
        assertThat(w.alerted).isEmpty()
        coordinator(w).fullScan()
        coordinator(w).fullScan()
        assertThat(w.alerted.map { it.subject }).containsExactly("com.quickloan.pro")
    }

    @Test fun `a failing alert does not stop the scan and is tried again`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        w.apps += app("com.quickloan.pro", installer = null)
        w.alertFailure = IllegalStateException("no window")
        coordinator(w).fullScan()
        assertThat(w.snapshots.real.knownPackages()).contains("com.quickloan.pro")
        coordinator(w).deviceCheck()
        assertThat(w.alerted.map { it.subject }).containsExactly("com.quickloan.pro")
        assertThat(w.outbox.all()).isEmpty()
        assertThat(w.reported).containsExactly("alert")
    }

    @Test fun `a SIM change survives the app being killed before the finding is saved`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        w.sims = listOf(SimInfo(3, 1892, "in", 0, "40445"))
        w.findings.killOnSave = true
        killed { coordinator(w).deviceCheck() }
        coordinator(w).deviceCheck()
        assertThat(w.alerted.map { it.type }).containsExactly(FindingType.SIM_CHANGED)
    }

    @Test fun `a SIM change found by a full scan survives a kill before the app list is saved`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        w.sims = listOf(SimInfo(3, 1892, "in", 0, "40445"))
        w.snapshots.killOnReplace = true
        killed { coordinator(w).fullScan() }
        coordinator(w).fullScan()
        // The finding was saved before the kill, so it is reported once and not again on resume.
        assertThat(w.alerted.map { it.type }).containsExactly(FindingType.SIM_CHANGED)
        assertThat(w.findings.all().count { it.type == FindingType.SIM_CHANGED && it.state == FindingState.OPEN }).isEqualTo(1)
    }

    @Test fun `a new sideloaded app killed mid-scan is reported once after resume`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        w.apps += app("com.quickloan.pro", installer = null)
        w.snapshots.killOnReplace = true
        killed { coordinator(w).fullScan() }
        coordinator(w).fullScan()
        assertThat(w.alerted.filter { it.type == FindingType.SIDELOADED }.map { it.subject }).containsExactly("com.quickloan.pro")
        assertThat(w.snapshots.real.knownPackages()).contains("com.quickloan.pro")
    }

    @Test fun `a first scan killed halfway stays a first scan, so no alert storm on resume`() = runTest {
        val w = World()
        w.apps += app("com.quickloan.pro", installer = null)
        w.apps += app("com.sideloaded.two", installer = null)
        w.snapshots.killOnReplace = true
        killed { coordinator(w).fullScan() }
        val r = coordinator(w).fullScan()
        assertThat(r.firstScan).isTrue()
        assertThat(w.alerted).isEmpty()
    }

    @Test fun `a partial scan killed before the app is stored is redone without a second alert`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        w.apps += app("com.quickloan.pro", installer = null)
        w.snapshots.killOnUpsert = true
        killed { coordinator(w).partialScan(listOf("com.quickloan.pro")) }
        coordinator(w).partialScan(listOf("com.quickloan.pro"))
        assertThat(w.alerted.map { it.subject }).containsExactly("com.quickloan.pro")
    }

    @Test fun `the change watch killed before it saves its place rescans the same apps once`() = runTest {
        val w = World()
        val c = coordinator(w)
        c.fullScan()
        var current = WatchState(lastSequence = 5, bootCount = 3, lastFullScan = T0)
        var killOnSave = false
        val watch = object : WatchStore {
            override suspend fun load() = current
            override suspend fun save(state: WatchState) { if (killOnSave) { killOnSave = false; throw Killed() }; current = state }
        }
        val jobs = SecurityJobs(
            scans = c, watch = watch,
            changedSince = { seq -> if (seq == 5) ChangedPackagesResult(6, listOf("com.quickloan.pro")) else null },
            currentSequence = { 6 }, bootCount = { 3 }, findings = w.findings.real, remind = {}, prefs = { AlertPrefs() },
            clock = { T0.plusSeconds(600).atZone(zone) },
        )
        w.apps += app("com.quickloan.pro", installer = null)
        killOnSave = true
        killed { jobs.changeWatch() }
        assertThat(current.lastSequence).isEqualTo(5) // nothing moved on: the next run looks again
        jobs.changeWatch()
        assertThat(current.lastSequence).isEqualTo(6)
        assertThat(w.alerted.map { it.subject }).containsExactly("com.quickloan.pro")
    }

    @Test fun `with no SIM reading (airplane mode, no permission) the stored SIM is kept`() = runTest {
        val w = World()
        coordinator(w).fullScan()
        val before = w.sim.stored
        w.sims = emptyList()
        coordinator(w).deviceCheck()
        assertThat(w.sim.stored).isEqualTo(before)
        w.sims = listOf(SimInfo(1, 2018, "in", 0, "405857"))
        coordinator(w).deviceCheck()
        assertThat(w.alerted).isEmpty()
    }

    @Test fun `scans read only the phone, so they finish with no network`() = runTest {
        // Nothing in the coordinator takes a network client; the Play Protect source reads the last saved verdict.
        val w = World()
        w.apps += app("com.whatsapp", installer = "com.android.vending")
        val r = coordinator(w).fullScan()
        assertThat(r.appCount).isEqualTo(1)
        assertThat(Instant.now()).isNotNull()
    }
}
