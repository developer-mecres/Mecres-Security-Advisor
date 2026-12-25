package com.mecres.security.feature.apps

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class TrustResult { DONE, NOT_SAVED, NOT_CHECKED }

/** Saves "I trust this app" (or takes it back) and rescans. Never throws; changes apply in order. */
class TrustActions(
    private val setTrusted: suspend (String, Boolean) -> Unit,
    private val rescan: suspend () -> Unit,
    private val report: (String, Throwable) -> Unit,
) {
    private val lock = Mutex()

    suspend fun set(pkg: String, trusted: Boolean): TrustResult = lock.withLock {
        // A scan that started earlier still holds "trusted" and writes it back when it ends. The
        // first rescan waits it out, so taking trust back is saved a second time after it.
        val rounds = if (trusted) 1 else 2
        var result = TrustResult.DONE
        var round = 0
        while (round < rounds && result == TrustResult.DONE) {
            result = when {
                !attempt("save-trust") { setTrusted(pkg, trusted) } -> TrustResult.NOT_SAVED
                !attempt("trust-rescan", rescan) -> TrustResult.NOT_CHECKED
                else -> TrustResult.DONE
            }
            round++
        }
        result
    }

    private suspend fun attempt(operation: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        report(operation, e)
        false
    }
}
