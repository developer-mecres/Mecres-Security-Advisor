package com.mecres.security.shield

import com.mecres.core.ai.ClassifyResult
import com.mecres.core.ai.OutputValidator
import com.mecres.core.ai.TextIntelligence
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Never "Safe" (Arif). */
enum class Verdict { LOOKS_LIKE_SCAM, NO_WARNING_SIGNS }

enum class AiCheck { LikelyScam, Uncertain, Low, NotAvailable }

data class ScamResult(
    val verdict: Verdict,
    /** Up to 3, only from the fixed list, most telling first. */
    val reasons: List<WarningSign>,
    val ai: AiCheck,
    val checkedLength: Int,
)

/**
 * Share/paste check (section 8): warning-sign rules + on-device classifier + on-device
 * explanation. All offline: this module has no network library on its classpath.
 * The text is not kept after the result is shown.
 */
class ScamChecker(
    private val rules: WarningSignRules,
    private val ai: TextIntelligence,
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    /** Safe to call from the main thread: the work runs on [dispatcher]. */
    suspend fun check(text: String): ScamResult {
        require(text.isNotBlank()) { "Nothing to check" }
        return withContext(dispatcher) { analyse(text) }
    }

    private suspend fun analyse(text: String): ScamResult {
        val cleaned = TextCleaner.clean(text, MAX_CHARS)
        val t = cleaned.text
        val signs = rules.detectWeighted(t)
        val ruleScore = signs.values.sum()

        val aiScore = when (val r = ai.classify(t)) {
            is ClassifyResult.Scores -> r.labels["scam"]?.let { OutputValidator.score(it) }
            ClassifyResult.Unavailable -> null
        }
        val aiCheck = when {
            aiScore == null -> AiCheck.NotAvailable
            aiScore >= AI_LIKELY -> AiCheck.LikelyScam
            aiScore >= AI_UNCERTAIN -> AiCheck.Uncertain
            else -> AiCheck.Low
        }
        val scam = ruleScore >= RULE_THRESHOLD || aiCheck == AiCheck.LikelyScam ||
            (ruleScore >= 1f && (aiScore ?: 0f) >= AI_UNCERTAIN)

        val reasons = if (!scam) emptyList() else {
            val fromRules = signs.entries.sortedByDescending { it.value }.map { it.key }
            val allowed = WarningSign.entries.map { it.name }.toSet()
            val fromAi = if (aiScore == null) emptyList() else
                OutputValidator.reasons(ai.explain(t, allowed), allowed, MAX_REASONS).map { WarningSign.valueOf(it) }
            (fromRules + fromAi).distinct().filter { it != WarningSign.HAS_LINK || fromRules.size < MAX_REASONS }.take(MAX_REASONS)
        }
        return ScamResult(if (scam) Verdict.LOOKS_LIKE_SCAM else Verdict.NO_WARNING_SIGNS, reasons, aiCheck, cleaned.checkedLength)
    }

    companion object {
        const val MAX_CHARS = 2000
        const val MAX_REASONS = 3
        const val RULE_THRESHOLD = 2f
        const val AI_LIKELY = 0.8f
        const val AI_UNCERTAIN = 0.6f

        /** Online link check removed for v1 (Arif, 2026-12-19). No URL reputation code exists. */
        const val LINK_CHECK_ENABLED = false

        /** Shown under every result (Arif). */
        const val DISCLAIMER = "This check can be wrong. A scam can get past it, and a real message can be flagged by mistake. " +
            "If you're unsure, don't tap links or share codes, and contact the company on a number you already trust."
    }
}
