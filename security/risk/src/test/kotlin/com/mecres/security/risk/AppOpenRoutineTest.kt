package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.Instant

class AppOpenRoutineTest {
    private class F {
        var onboarded = true
        var stale = false
        val calls = mutableListOf<String>()
        var failOn: String? = null
        var now: Instant = Instant.parse("2026-12-21T10:00:00Z")
        private fun call(n: String) { calls += n; if (failOn == n) error("boom") }
        fun routine() = AppOpenRoutine(
            onboardingDone = { onboarded },
            scanIfStale = { call("scanIfStale"); stale },
            changeWatch = { call("changeWatch") },
            deviceCheck = { call("deviceCheck") },
            requestIntegrityCheck = { call("integrity") },
            now = { now },
        )
    }

    @Test fun `on open it asks for the Play Protect check, catches up on installs and checks the device`() = runTest {
        val f = F()
        val r = f.routine().run()
        assertThat(f.calls).containsExactly("integrity", "scanIfStale", "changeWatch", "deviceCheck").inOrder()
        assertThat(r.failed).isEmpty()
    }

    @Test fun `a stale scan is a full scan instead of the change watch`() = runTest {
        val f = F().apply { stale = true }
        f.routine().run()
        assertThat(f.calls).containsExactly("integrity", "scanIfStale", "deviceCheck").inOrder()
    }

    @Test fun `nothing runs before onboarding is done`() = runTest {
        val f = F().apply { onboarded = false }
        assertThat(f.routine().run().skipped).isTrue()
        assertThat(f.calls).isEmpty()
    }

    @Test fun `offline, asking for the Play Protect check fails, and the on-device checks still run`() = runTest {
        val f = F().apply { failOn = "integrity" }
        val r = f.routine().run()
        assertThat(r.failed).containsExactly("integrity")
        assertThat(r.ran).containsExactly("scan", "device").inOrder()
    }

    @Test fun `a failed scan doesn't stop the device check and doesn't throw`() = runTest {
        val f = F().apply { failOn = "scanIfStale" }
        val r = f.routine().run()
        assertThat(r.failed).containsExactly("scan")
        assertThat(r.ran).contains("device")
    }

    @Test fun `rotating the phone doesn't run it twice in a minute`() = runTest {
        val f = F()
        val routine = f.routine()
        routine.run()
        f.now = f.now.plusSeconds(20)
        assertThat(routine.run().skipped).isTrue()
        f.now = f.now.plus(Duration.ofMinutes(2))
        assertThat(routine.run().skipped).isFalse()
        assertThat(f.calls.count { it == "deviceCheck" }).isEqualTo(2)
    }

    @Test fun `two opens at the same moment run once`() = runTest {
        val f = F()
        val routine = f.routine()
        val runs = List(5) { async { routine.run() } }.awaitAll()
        assertThat(runs.count { !it.skipped }).isEqualTo(1)
        assertThat(f.calls.count { it == "deviceCheck" }).isEqualTo(1)
    }

    @Test fun `a cancelled open (app closed) stops instead of being counted as a failure`() = runTest {
        val routine = AppOpenRoutine({ true }, { throw CancellationException("closed") }, {}, {}, {}, { Instant.EPOCH })
        val e = runCatching { routine.run() }.exceptionOrNull()
        assertThat(e).isInstanceOf(CancellationException::class.java)
    }

    @Test fun `after the clock is moved back, opening the app still checks`() = runTest {
        val f = F()
        val r = f.routine()
        r.run()
        f.now = f.now.minus(Duration.ofDays(30))
        assertThat(r.run().skipped).isFalse()
        assertThat(r.run().skipped).isTrue()
    }

    @Test fun `a failed step is reported, and a broken reporter changes nothing`() = runTest {
        val reported = mutableListOf<String>()
        fun routine(reporter: FailureReporter) = AppOpenRoutine(
            onboardingDone = { true }, scanIfStale = { error("boom") }, changeWatch = {}, deviceCheck = {},
            requestIntegrityCheck = {}, now = { T0 }, failures = reporter,
        )
        routine { step, _ -> reported += step }.run()
        assertThat(reported).containsExactly("app-open-scan")
        val r = routine { _, _ -> error("reporter broke") }.run()
        assertThat(r.failed).containsExactly("scan")
        assertThat(r.ran).containsExactly("integrity", "device")
    }
}
