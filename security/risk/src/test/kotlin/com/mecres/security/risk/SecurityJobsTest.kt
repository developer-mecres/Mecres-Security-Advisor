package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class SecurityJobsTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = Instant.parse("2026-12-19T04:30:00Z") // 10:00 in India

    private class FakeScans : Scans {
        val calls = mutableListOf<String>()
        override suspend fun fullScan() = ScanResult(false, emptyList(), emptyList(), 10).also { calls += "full" }
        override suspend fun partialScan(packages: List<String>) = ScanResult(false, emptyList(), emptyList(), packages.size).also { calls += "partial:$packages" }
        override suspend fun deviceCheck() = ScanResult(false, emptyList(), emptyList(), 0).also { calls += "device" }
    }

    private class Fixture {
        val scans = FakeScans()
        var state = WatchState(lastSequence = 5, bootCount = 3, lastFullScan = Instant.parse("2026-12-19T01:00:00Z"))
        var changed: ChangedPackagesResult? = null
        var boot: Int? = 3
        val findings = InMemoryFindingStore()
        val reminded = mutableListOf<String>()
        var prefs = AlertPrefs()
        var access: suspend () -> Set<String> = { emptySet() }
        val reported = mutableListOf<String>()
        var prune: suspend () -> Unit = {}
    }

    private fun jobs(f: Fixture, at: Instant = now) = SecurityJobs(
        scans = f.scans,
        watch = object : WatchStore {
            override suspend fun load() = f.state
            override suspend fun save(state: WatchState) { f.state = state }
        },
        changedSince = { f.changed },
        currentSequence = { 9 },
        bootCount = { f.boot },
        findings = f.findings,
        remind = { f.reminded += it.subject },
        prefs = { f.prefs },
        clock = { at.atZone(zone) },
        accessChanged = { f.access() },
        failures = { step, _ -> f.reported += step },
        housekeeping = { f.prune() },
    )

    @Test fun `no change since last look does nothing`() = runTest {
        val f = Fixture()
        jobs(f).changeWatch()
        assertThat(f.scans.calls).isEmpty()
    }

    @Test fun `new packages get a partial scan and the sequence moves on`() = runTest {
        val f = Fixture()
        f.changed = ChangedPackagesResult(7, listOf("com.quickloan.pro"))
        jobs(f).changeWatch()
        assertThat(f.scans.calls).containsExactly("partial:[com.quickloan.pro]")
        assertThat(f.state.lastSequence).isEqualTo(7)
    }

    @Test fun `an app whose access changed is rescanned even when no package changed`() = runTest {
        val f = Fixture()
        f.access = { setOf("com.quickloan.pro") }
        jobs(f).changeWatch()
        assertThat(f.scans.calls).containsExactly("partial:[com.quickloan.pro]")
        assertThat(f.state.lastSequence).isEqualTo(5)
    }

    @Test fun `an app both updated and given access is rescanned once`() = runTest {
        val f = Fixture()
        f.changed = ChangedPackagesResult(7, listOf("com.a", "com.b"))
        f.access = { setOf("com.b", "com.c") }
        jobs(f).changeWatch()
        assertThat(f.scans.calls).containsExactly("partial:[com.a, com.b, com.c]")
        assertThat(f.state.lastSequence).isEqualTo(7)
    }

    @Test fun `a failed access read is reported and installs are still scanned`() = runTest {
        val f = Fixture()
        f.changed = ChangedPackagesResult(7, listOf("com.a"))
        f.access = { error("settings unavailable") }
        jobs(f).changeWatch()
        assertThat(f.scans.calls).containsExactly("partial:[com.a]")
        assertThat(f.reported).containsExactly("access-watch")
    }

    @Test fun `old rows are tidied after a full scan, and failing to is reported, not fatal`() = runTest {
        val f = Fixture()
        var pruned = 0
        f.prune = { pruned++ }
        jobs(f).fullScan()
        assertThat(pruned).isEqualTo(1)
        f.prune = { error("disk full") }
        jobs(f).fullScan()
        assertThat(f.reported).containsExactly("housekeeping")
        assertThat(f.state.lastFullScan).isEqualTo(now)
    }

    @Test fun `a reboot means a full scan, then the sequence and boot count are saved`() = runTest {
        val f = Fixture()
        f.boot = 4
        jobs(f).changeWatch()
        assertThat(f.scans.calls).containsExactly("full")
        assertThat(f.state.lastSequence).isEqualTo(9)
        assertThat(f.state.bootCount).isEqualTo(4)
        assertThat(f.state.lastFullScan).isEqualTo(now)
    }

    @Test fun `app open runs a full scan only when the last is older than 6 hours`() = runTest {
        val f = Fixture()
        assertThat(jobs(f, Instant.parse("2026-12-19T05:00:00Z")).onAppOpen()).isFalse()
        assertThat(jobs(f, Instant.parse("2026-12-19T08:00:00Z")).onAppOpen()).isTrue()
        assertThat(f.scans.calls).containsExactly("full")
    }

    @Test fun `sideload reminder goes for each open sideloaded app, not for fixed or dismissed ones`() = runTest {
        val f = Fixture()
        fun fd(subject: String, state: FindingState) = Finding(FindingType.SIDELOADED, subject, Severity.P1, state, now, now)
        f.findings.saveAll(listOf(fd("com.a", FindingState.OPEN), fd("com.b", FindingState.FIXED), fd("com.c", FindingState.DISMISSED)))
        jobs(f).sideloadReminder()
        assertThat(f.reminded).containsExactly("com.a")
    }

    @Test fun `trusted and copied-over apps are not reminded about`() = runTest {
        val f = Fixture()
        f.findings.saveAll(listOf(Finding(FindingType.SIDELOADED, "com.a", Severity.P3, FindingState.OPEN, now, now)))
        jobs(f).sideloadReminder()
        assertThat(f.reminded).isEmpty()
    }

    @Test fun `no sideload reminders when new app warnings are off or during quiet hours`() = runTest {
        val f = Fixture()
        f.findings.saveAll(listOf(Finding(FindingType.SIDELOADED, "com.a", Severity.P1, FindingState.OPEN, now, now)))
        f.prefs = AlertPrefs(newAppWarnings = false)
        jobs(f).sideloadReminder()
        assertThat(f.reminded).isEmpty()
        f.prefs = AlertPrefs()
        jobs(f, Instant.parse("2026-12-19T18:00:00Z")).sideloadReminder() // 23:30 in India
        assertThat(f.reminded).isEmpty()
    }

    @Test fun `a watch and a full scan at the same time never move the sequence backwards`() = runTest {
        val f = Fixture()
        f.changed = ChangedPackagesResult(12, listOf("com.a"))
        val slowWatch = object : WatchStore {
            override suspend fun load(): WatchState { val s = f.state; kotlinx.coroutines.delay(10); return s }
            override suspend fun save(state: WatchState) { kotlinx.coroutines.delay(10); f.state = state }
        }
        val j = SecurityJobs(f.scans, slowWatch, { f.changed }, { 9 }, { f.boot }, f.findings, { }, { f.prefs }, { now.atZone(zone) })
        kotlinx.coroutines.coroutineScope {
            launch { j.fullScan() }
            launch { j.changeWatch() }
        }
        // fullScan saved 9 first, then the watch moved it on to 12; never 12 then back to 9.
        assertThat(f.state.lastSequence).isEqualTo(12)
    }

    @Test fun `a full scan runs on open when none has finished yet`() = runTest {
        val f = Fixture()
        f.state = f.state.copy(lastFullScan = null)
        assertThat(jobs(f).onAppOpen()).isTrue()
        assertThat(f.scans.calls).containsExactly("full")
    }
}
