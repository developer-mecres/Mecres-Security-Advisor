package com.mecres.securityadvisor

import com.mecres.core.telemetry.PiiScrubber
import io.sentry.SentryEvent

/**
 * Last step before a Sentry event leaves the device. The privacy promise is that app lists and
 * messages never leave the phone, so anything free-form is removed rather than pattern-matched:
 * exception messages (they often carry package names or typed text) and breadcrumbs go entirely;
 * exception types and stack traces stay. Also no user, device id, device name, server or request.
 */
object SentryScrub {
    private val scrubber = PiiScrubber()

    fun clean(event: SentryEvent, internal: Boolean): SentryEvent {
        event.user = null
        event.serverName = null
        event.request = null
        event.breadcrumbs = null
        event.exceptions?.forEach { it.value = null }
        event.message?.let { m ->
            m.formatted = m.formatted?.let(scrubber::scrub)
            m.message = m.message?.let(scrubber::scrub)
            m.params = null
        }
        event.contexts.device?.let {
            it.id = null
            it.name = null
        }
        event.environment = TelemetryMarks.environment(internal)
        event.setTag(TelemetryMarks.INTERNAL_TAG, internal.toString())
        return event
    }
}
