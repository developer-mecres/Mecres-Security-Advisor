package com.mecres.security.watch

import com.mecres.security.risk.FailureReporter
import com.mecres.security.risk.reportSafely
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Collects a burst of package changes (the store updating twenty apps) into one partial scan. The
 * scan starts once nothing has changed for [quiet], or after [maxWait] while changes keep coming.
 * Batches run one at a time; changes during a scan go into the next one.
 *
 * A batch lost to a failure or a killed process is not lost for good: the 15-minute change watch
 * asks Android for the same packages.
 */
class PackageBatcher(
    scope: CoroutineScope,
    private val quiet: Duration = 2.seconds,
    private val maxWait: Duration = 15.seconds,
    private val failures: FailureReporter = FailureReporter.None,
    private val onBatch: suspend (List<String>) -> Unit,
) {
    private val pending = LinkedHashSet<String>()

    /** Only a signal: the names are in [pending], so a signal dropped by a timeout loses nothing. */
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch { while (true) { wake.receive(); settle(); deliver() } }
    }

    /** From any thread; never blocks on a scan. */
    fun add(pkg: String) {
        synchronized(pending) { pending += pkg }
        wake.trySend(Unit)
    }

    private suspend fun settle() {
        withTimeoutOrNull(maxWait) {
            while (withTimeoutOrNull(quiet) { wake.receive() } != null) { /* another change: wait again */ }
        }
    }

    private suspend fun deliver() {
        val batch = synchronized(pending) { pending.toList().also { pending.clear() } }
        if (batch.isEmpty()) return
        try {
            onBatch(batch)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            failures.reportSafely("live-package-scan", e)
        }
    }
}
