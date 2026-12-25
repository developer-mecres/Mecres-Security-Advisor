package com.mecres.security.risk

import kotlinx.coroutines.CancellationException

/**
 * The one place a caught failure goes. Work that recovers from an error (retry, skip, fall back)
 * calls this, so the error is still seen. The app wires the real one (AppModule); the default does
 * nothing.
 *
 * `step` is a fixed name of ours, never an app or person's name. The error's own message can hold
 * a package name (Android puts them there), so an implementation must drop or scrub messages.
 * It may be called from any thread.
 */
fun interface FailureReporter {
    fun report(step: String, error: Throwable)

    companion object {
        val None = FailureReporter { _, _ -> }
    }
}

/** Reporting must never cause a second failure. */
fun FailureReporter.reportSafely(step: String, error: Throwable) {
    runCatching { report(step, error) }
}

/** Reports a failure and passes it on, for work whose caller only shows "it didn't finish". Being cancelled is not a failure. */
suspend fun <T> FailureReporter.watching(step: String, block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    reportSafely(step, e)
    throw e
}
