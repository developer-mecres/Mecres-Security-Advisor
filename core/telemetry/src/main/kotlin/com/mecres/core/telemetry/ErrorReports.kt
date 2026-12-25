package com.mecres.core.telemetry

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * The one call for "I caught this and it matters": `ErrorReports.report(e, "where")`.
 *
 * It goes through [TelemetryGate], so nothing leaves without consent. The gate installs itself
 * when consent is first granted; before that, and after consent ends, reports are dropped.
 * A failure that repeats (a job retrying, a loop) is sent at most [MAX_PER_SITE] times per
 * process for each place and exception class, so it can't flood the network or the battery.
 * Thread-safe, never blocks (no locks; the SDK runs on the gate's thread) and never throws.
 */
object ErrorReports {
    const val MAX_PER_SITE = 5

    private val gate = AtomicReference<TelemetryGate?>(null)
    private val sent = ConcurrentHashMap<String, Int>()

    fun install(target: TelemetryGate) {
        gate.set(target)
    }

    /** [where] is a fixed code label such as "job:DailyScanWorker", never user data. */
    fun report(error: Throwable, where: String) {
        val target = gate.get() ?: return
        if (!target.canSend()) return
        val count = sent.merge("$where|${error.javaClass.name}", 1) { a, b -> a + b } ?: 1
        if (count <= MAX_PER_SITE) runCatching { target.report(error, where) }
    }

    /** For tests: forget the gate and the counts. */
    fun reset() {
        gate.set(null)
        sent.clear()
    }
}
