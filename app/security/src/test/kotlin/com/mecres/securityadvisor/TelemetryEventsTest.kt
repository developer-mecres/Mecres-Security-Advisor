package com.mecres.securityadvisor

import com.google.common.truth.Truth.assertThat
import com.mecres.core.telemetry.Consent
import com.mecres.core.telemetry.ErrorReports
import com.mecres.core.telemetry.TelemetryGate
import com.mecres.core.telemetry.TelemetrySink
import com.mecres.security.model.SecurityEvents
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test

/** A fake sink: nothing reaches Sentry or PostHog. */
class TelemetryEventsTest {
    private val events = mutableListOf<Pair<String, Map<String, Any>>>()
    private val sink = object : TelemetrySink {
        override fun start() = Unit
        override fun stop() = Unit
        override fun capture(name: String, props: Map<String, Any>) { events += name to props }
    }
    private val gate = TelemetryGate(SecurityEvents.catalogue, listOf(sink))

    @After fun tidy() = ErrorReports.reset()

    @Test fun aScanSendsOnlyACountBucket() = runBlocking<Unit> {
        gate.setConsent(Consent.Granted)
        assertThat(gate.trackScan(5)).isTrue()
        assertThat(events).containsExactly("scan_completed" to mapOf("finding_count_bucket" to "4-10"))
    }

    @Test fun nothingIsSentWithoutConsent() = runBlocking<Unit> {
        assertThat(gate.awaitSendable(tries = 2, gapMillis = 1)).isFalse()
        assertThat(events).isEmpty()
    }
}
