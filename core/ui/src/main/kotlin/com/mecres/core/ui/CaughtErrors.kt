package com.mecres.core.ui

/**
 * Where library code reports an exception it caught, so that catching never hides it from crash
 * reporting. The app sets [sink] once at start (to Sentry, behind the user's consent); until
 * then reports are dropped. Thread-safe.
 */
object CaughtErrors {
    @Volatile var sink: (Throwable) -> Unit = {}

    /** Never throws: reporting must not break the code that is recovering. */
    fun report(t: Throwable) {
        runCatching { sink(t) }
    }
}
