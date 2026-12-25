package com.mecres.core.telemetry

import java.io.File
import java.util.concurrent.CancellationException
import java.util.concurrent.Executor

/**
 * A telemetry SDK wrapper (Sentry, PostHog). Started only after consent, stopped when it ends.
 * Offline, both SDKs keep what they would have sent in a small queue in the app's own cache
 * folder and send it when the phone is back online. [stop] must also delete that queue, so
 * nothing captured before the switch went off is sent after it (offline review, 2026-12-21).
 */
interface TelemetrySink {
    fun start()
    fun stop()
    fun capture(name: String, props: Map<String, Any>)

    /** A caught exception. Only error-reporting SDKs need this. [where] is a fixed code label, never user data. */
    fun captureError(error: Throwable, where: String) = Unit
}

/** Deletes an SDK's offline queue folders. Returns how many files went. Never throws. */
object PendingTelemetry {
    fun purge(dirs: List<File>): Int = dirs.sumOf { dir ->
        runCatching {
            if (!dir.exists()) return@runCatching 0
            dir.walkBottomUp().filter { it != dir }.count { f -> val file = f.isFile; f.delete() && file }
        }.getOrDefault(0)
    }
}

/**
 * The one place that decides whether anything may be sent (S9).
 *
 * [sdkThread] runs every SDK call in order. The app gives it one background thread: turning the
 * switch off closes Sentry, which waits up to its shutdown timeout for the network, and that must
 * never happen on the main thread (offline review: the Settings switch could freeze the screen
 * for seconds with no network). [consent] itself changes at once, so nothing new is let through.
 */
class TelemetryGate(
    private val catalogue: EventCatalogue,
    private val sinks: List<TelemetrySink>,
    private val scrubber: PiiScrubber = PiiScrubber(),
    private val sdkThread: Executor = Executor { it.run() },
) {
    @Volatile var consent: Consent = Consent.Unknown
        private set
    private var started = false

    @Synchronized
    fun setConsent(value: Consent) {
        consent = value
        if (value == Consent.Granted && !started) {
            started = true
            sdk { sinks.forEach { safe { it.start() } } }
            ErrorReports.install(this)
        } else if (value != Consent.Granted && started) {
            started = false
            sdk { sinks.forEach { safe { it.stop() } } }
        }
    }

    fun canSend(): Boolean = consent == Consent.Granted

    fun track(name: String, props: Map<String, Any> = emptyMap()) {
        if (!canSend()) return
        val allowed = catalogue.filter(name, props) ?: return
        val clean = allowed.mapValues { (_, v) -> if (v is String) scrubber.scrub(v) else v }
        sdk { if (canSend()) sinks.forEach { safe { it.capture(name, clean) } } }
    }

    /** A caught exception, sent only while consent holds. Cancellation is normal control flow, not an error. */
    fun report(error: Throwable, where: String) {
        if (!canSend() || error is CancellationException) return
        sdk { if (canSend()) sinks.forEach { safe { it.captureError(error, where) } } }
    }

    private fun sdk(block: () -> Unit) = runCatching { sdkThread.execute(block) }

    /** An SDK failing (full disk, no network at start-up) must never crash the app. */
    @Suppress("TooGenericExceptionCaught")
    private inline fun safe(block: () -> Unit) {
        try {
            block()
        } catch (ignored: Exception) {
            // Dropped on purpose: telemetry is never worth a crash.
        }
    }
}
