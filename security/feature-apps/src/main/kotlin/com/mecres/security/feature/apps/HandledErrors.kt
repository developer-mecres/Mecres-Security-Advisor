package com.mecres.security.feature.apps

import io.sentry.Sentry

/**
 * Sends a caught exception to Sentry, so a try/catch never hides it. Only the operation name, the
 * exception class and the stack are sent: a message could name an installed app. A no-op while
 * Sentry is off (no consent).
 */
internal object HandledErrors {
    fun sanitized(operation: String, e: Throwable): Throwable =
        IllegalStateException("$operation failed: ${e.javaClass.name}").also { it.stackTrace = e.stackTrace }

    fun report(operation: String, e: Throwable) {
        Sentry.captureException(sanitized(operation, e))
    }
}
