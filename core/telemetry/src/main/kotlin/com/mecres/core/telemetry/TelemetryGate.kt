package com.mecres.core.telemetry

/** A telemetry SDK wrapper (Sentry, PostHog). Started only after consent, stopped when it ends. */
interface TelemetrySink {
    fun start()
    fun stop()
    fun capture(name: String, props: Map<String, Any>)
}

/** The one place that decides whether anything may be sent (S9). */
class TelemetryGate(
    private val catalogue: EventCatalogue,
    private val sinks: List<TelemetrySink>,
    private val scrubber: PiiScrubber = PiiScrubber(),
) {
    @Volatile var consent: Consent = Consent.Unknown
        private set
    private var started = false

    @Synchronized
    fun setConsent(value: Consent) {
        consent = value
        if (value == Consent.Granted && !started) {
            sinks.forEach { it.start() }
            started = true
        } else if (value != Consent.Granted && started) {
            sinks.forEach { it.stop() }
            started = false
        }
    }

    fun canSend(): Boolean = consent == Consent.Granted

    fun track(name: String, props: Map<String, Any> = emptyMap()) {
        if (!canSend()) return
        val allowed = catalogue.filter(name, props) ?: return
        val clean = allowed.mapValues { (_, v) -> if (v is String) scrubber.scrub(v) else v }
        sinks.forEach { it.capture(name, clean) }
    }
}
