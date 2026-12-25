package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Test

class FailureReporterTest {
    private val steps = mutableListOf<String>()
    private val reporter = FailureReporter { step, _ -> steps += step }

    @Test fun `a failure is reported and still reaches the caller`() = runTest {
        val e = runCatching { reporter.watching("scan") { error("boom") } }.exceptionOrNull()
        assertThat(e).isInstanceOf(IllegalStateException::class.java)
        assertThat(steps).containsExactly("scan")
    }

    @Test fun `success and cancellation are not reported`() = runTest {
        assertThat(reporter.watching("scan") { 5 }).isEqualTo(5)
        val e = runCatching { reporter.watching("scan") { throw CancellationException("closed") } }.exceptionOrNull()
        assertThat(e).isInstanceOf(CancellationException::class.java)
        assertThat(steps).isEmpty()
    }

    @Test fun `a reporter that fails causes no second failure`() {
        FailureReporter { _, _ -> error("reporter broke") }.reportSafely("scan", IllegalStateException())
    }
}
