package com.mecres.core.testing

import com.mecres.core.ai.ClassifyResult
import com.mecres.core.ai.TextIntelligence

/** Models are fakes in unit tests (S13); real models run in nightly only. */
class FakeTextIntelligence(var scamScore: Float? = null, var reasons: List<String> = emptyList()) : TextIntelligence {
    override suspend fun classify(text: String, lang: String?): ClassifyResult =
        scamScore?.let { ClassifyResult.Scores(mapOf("scam" to it)) } ?: ClassifyResult.Unavailable
    override suspend fun explain(text: String, allowedReasons: Set<String>) = reasons
    override suspend fun extract(text: String, schema: String): String? = null
}
