package com.mecres.security.risk

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration

/** A step that did not finish in time. An [IOException], so background jobs retry it. */
class OperationHung(val operation: String) : IOException("$operation did not finish in time")

/**
 * Detects a stuck step and lets the caller move on, so one hung Android call cannot hold the scan
 * locks until the process dies (review 2026-12-24, F10).
 *
 * The step runs apart from the caller. On timeout the caller gets [OperationHung] and releases its
 * locks. A thread blocked inside Android cannot be killed, only left behind, so after [maxStuck]
 * steps of one name are still stuck, new ones fail at once instead of using up more threads.
 * A late result is dropped: nobody is waiting for it any more.
 */
class OperationGuard(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val maxStuck: Int = 2,
    private val onHang: (String) -> Unit = {},
) {
    private val stuck = ConcurrentHashMap<String, AtomicInteger>()

    suspend fun <T> run(name: String, budget: Duration, block: suspend () -> T): T {
        val count = stuck.getOrPut(name) { AtomicInteger() }
        if (count.get() >= maxStuck) throw OperationHung(name)
        val work = scope.async { block() }
        try {
            // Dispatchers.Default: the budget is real time, also under a test's virtual clock.
            val finished = withContext(Dispatchers.Default) { withTimeoutOrNull(budget) { work.join() } != null }
            if (finished) return work.await()
            count.incrementAndGet()
            work.invokeOnCompletion { count.decrementAndGet() }
            onHang(name)
            throw OperationHung(name)
        } finally {
            // Timed out or the caller was cancelled: stop the step if it can still be stopped.
            if (!work.isCompleted) work.cancel()
        }
    }
}
