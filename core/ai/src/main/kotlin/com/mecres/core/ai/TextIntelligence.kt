package com.mecres.core.ai

sealed interface ClassifyResult {
    data class Scores(val labels: Map<String, Float>) : ClassifyResult
    /** The model pack isn't on this phone (yet). Callers fall back to rules. */
    data object Unavailable : ClassifyResult
}

/**
 * On-device text intelligence (S13a). All inference is offline; nothing here may use the network.
 * Engines: MiniLM classifier (LiteRT, install-time pack), Gemini Nano (ML Kit GenAI) when the
 * phone has it, else Gemma 3 270M (on-demand pack).
 */
interface TextIntelligence {
    suspend fun classify(text: String, lang: String? = null): ClassifyResult
    /** Up to a few reasons, each from [allowedReasons]; anything else is dropped by the caller. */
    suspend fun explain(text: String, allowedReasons: Set<String>): List<String>
    /** JSON matching [schema], or null. */
    suspend fun extract(text: String, schema: String): String?
}

/** Used until the trained model packs exist: no AI, so checks rely on the rules alone. */
object NoTextIntelligence : TextIntelligence {
    override suspend fun classify(text: String, lang: String?) = ClassifyResult.Unavailable
    override suspend fun explain(text: String, allowedReasons: Set<String>) = emptyList<String>()
    override suspend fun extract(text: String, schema: String): String? = null
}
