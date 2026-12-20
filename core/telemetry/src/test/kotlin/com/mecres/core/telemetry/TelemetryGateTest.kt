package com.mecres.core.telemetry

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TelemetryGateTest {
    private class RecordingSink : TelemetrySink {
        val started = mutableListOf<Boolean>()
        val events = mutableListOf<Pair<String, Map<String, Any>>>()
        var stopped = 0
        override fun start() { started += true }
        override fun stop() { stopped++ }
        override fun capture(name: String, props: Map<String, Any>) { events += name to props }
    }

    private val catalogue = EventCatalogue(
        listOf(
            EventSpec("app_opened"),
            EventSpec("scan_completed", mapOf("finding_count_bucket" to PropType.STRING)),
            EventSpec("countries_selected", mapOf("count" to PropType.INT)),
        ),
    )

    @Test fun `nothing starts or sends while consent is unknown`() {
        val sink = RecordingSink()
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.track("app_opened")
        assertThat(sink.started).isEmpty()
        assertThat(sink.events).isEmpty()
    }

    @Test fun `granted consent starts the sinks once and sends events`() {
        val sink = RecordingSink()
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.setConsent(Consent.Granted)
        gate.track("app_opened")
        assertThat(sink.started).hasSize(1)
        assertThat(sink.events.map { it.first }).containsExactly("app_opened")
    }

    @Test fun `turning the switch off stops the sinks immediately`() {
        val sink = RecordingSink()
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.setConsent(Consent.Denied)
        gate.track("app_opened")
        assertThat(sink.stopped).isEqualTo(1)
        assertThat(sink.events).isEmpty()
    }

    @Test fun `events outside the catalogue are dropped`() {
        val sink = RecordingSink()
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.track("package_seen", mapOf("package" to "com.bank.app"))
        assertThat(sink.events).isEmpty()
    }

    @Test fun `unknown properties are dropped and wrong types drop the event`() {
        val sink = RecordingSink()
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.track("countries_selected", mapOf("count" to 2, "names" to "India"))
        gate.track("countries_selected", mapOf("count" to "two"))
        assertThat(sink.events).containsExactly("countries_selected" to mapOf<String, Any>("count" to 2))
    }

    @Test fun `string properties are scrubbed before sending`() {
        val sink = RecordingSink()
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.track("scan_completed", mapOf("finding_count_bucket" to "call +91 98765 43210"))
        assertThat(sink.events.single().second["finding_count_bucket"] as String).doesNotContain("98765")
    }
}
