package com.mecres.securityadvisor

import com.mecres.core.telemetry.PiiScrubber
import io.sentry.SentryLogEvent
import io.sentry.SentryLogEventAttributeValue

/** Last step before a Sentry log leaves the device: scrub the text, keep only allow-listed attributes. */
object LogScrub {
    private val scrubber = PiiScrubber()
    private val allowedAttributes = setOf(
        "sentry.sdk.name", "sentry.sdk.version", "sentry.environment", "sentry.release",
        "sentry.trace.parent_span_id", "sentry.message.template", "os.name", "os.version",
    )

    fun clean(log: SentryLogEvent, internal: Boolean = false): SentryLogEvent {
        log.body = scrubber.scrub(log.body)
        val attributes = log.attributes?.filterKeys { it in allowedAttributes }.orEmpty().toMutableMap()
        attributes["sentry.environment"] = SentryLogEventAttributeValue("string", TelemetryMarks.environment(internal))
        log.attributes = attributes
        return log
    }
}
