package com.mecres.security.risk

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * Callers that arrive while [block] is already running share that run, so tapping "Check now"
 * eight times does not queue eight full scans.
 */
class SingleFlight<T>(private val scope: CoroutineScope, private val block: suspend () -> T) {
    private var current: Deferred<T>? = null

    suspend fun run(): T {
        val job = synchronized(this) {
            current?.takeIf { !it.isCompleted } ?: scope.async { block() }.also { current = it }
        }
        return job.await()
    }
}
