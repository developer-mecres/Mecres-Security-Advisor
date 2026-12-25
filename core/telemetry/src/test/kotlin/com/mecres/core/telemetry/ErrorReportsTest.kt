package com.mecres.core.telemetry

import com.google.common.truth.Truth.assertThat
import java.util.concurrent.CancellationException
import org.junit.After
import org.junit.Before
import org.junit.Test

class ErrorReportsTest {
    private class FakeSink : TelemetrySink {
        val errors = mutableListOf<String>()
        override fun start() = Unit
        override fun stop() = Unit
        override fun capture(name: String, props: Map<String, Any>) = Unit
        override fun captureError(error: Throwable, where: String) { errors += where }
    }

    private val sink = FakeSink()
    private val gate = TelemetryGate(EventCatalogue(emptyList()), listOf(sink))

    @Before fun clean() = ErrorReports.reset()
    @After fun tidy() = ErrorReports.reset()

    @Test fun nothingIsSentBeforeConsentOrAfterItEnds() {
        ErrorReports.report(IllegalStateException(), "a")
        gate.setConsent(Consent.Granted)
        gate.setConsent(Consent.Denied)
        ErrorReports.report(IllegalStateException(), "b")
        gate.report(IllegalStateException(), "c")
        assertThat(sink.errors).isEmpty()
    }

    @Test fun caughtExceptionsReachTheSinkWithConsent() {
        gate.setConsent(Consent.Granted)
        ErrorReports.report(IllegalStateException(), "job")
        assertThat(sink.errors).containsExactly("job")
    }

    @Test fun cancellationIsNotAnError() {
        gate.setConsent(Consent.Granted)
        ErrorReports.report(CancellationException(), "job")
        assertThat(sink.errors).isEmpty()
    }

    @Test fun aRepeatingFailureIsCapped() {
        gate.setConsent(Consent.Granted)
        repeat(50) { ErrorReports.report(IllegalStateException(), "loop") }
        assertThat(sink.errors).hasSize(ErrorReports.MAX_PER_SITE)
    }

    @Test fun aBrokenSinkNeverThrowsAtTheCaller() {
        val bad = object : TelemetrySink by sink {
            override fun captureError(error: Throwable, where: String): Unit = error("sdk broke")
        }
        TelemetryGate(EventCatalogue(emptyList()), listOf(bad)).setConsent(Consent.Granted)
        ErrorReports.report(IllegalStateException(), "x")
    }
}
