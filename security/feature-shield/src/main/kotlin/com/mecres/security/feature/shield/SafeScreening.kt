package com.mecres.security.feature.shield

import com.mecres.security.shield.CallDecision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

/** Decides how to answer a call. Anything slow or broken lets the call ring as normal. */
object SafeScreening {
    suspend fun answer(budgetMs: Long, onError: (Throwable) -> Unit, decide: suspend () -> ScreeningAnswer): ScreeningAnswer {
        val allow = CallResponses.of(CallDecision.Allow, false)
        return runCatching { withTimeoutOrNull(budgetMs) { decide() } ?: allow }
            .getOrElse { e ->
                if (e is CancellationException) throw e
                onError(e)
                allow
            }
    }
}
