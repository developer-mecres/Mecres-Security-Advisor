package com.mecres.security.shield

import com.google.common.truth.Truth.assertThat
import com.mecres.core.ai.ClassifyResult
import com.mecres.core.ai.TextIntelligence
import kotlinx.coroutines.runBlocking
import org.junit.Test

/**
 * Regression gate for the warning-sign rules alone (no AI). The corpus is a small,
 * hand-written seed set; the real golden corpus is a CHECK AT BUILD item (M7).
 */
class ScamCorpusTest {
    private object NoAi : TextIntelligence {
        override suspend fun classify(text: String, lang: String?) = ClassifyResult.Unavailable
        override suspend fun explain(text: String, allowedReasons: Set<String>) = emptyList<String>()
        override suspend fun extract(text: String, schema: String): String? = null
    }

    private fun load(name: String) = javaClass.getResourceAsStream("/corpus/$name")!!.bufferedReader().readLines()
        .map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }

    @Test fun `rules alone catch at least 85 percent of the seed scams`() {
        val scams = load("scam.txt")
        assertThat(scams.size).isAtLeast(30)
        val checker = ScamChecker(WarningSignRules(), NoAi)
        val caught = scams.count { runBlocking { checker.check(it).verdict } == Verdict.LOOKS_LIKE_SCAM }
        assertThat(caught.toDouble() / scams.size).isAtLeast(0.85)
    }

    @Test fun `rules alone flag at most 3 percent of the seed normal texts`() {
        val normal = load("normal.txt")
        assertThat(normal.size).isAtLeast(30)
        val checker = ScamChecker(WarningSignRules(), NoAi)
        val flagged = normal.filter { runBlocking { checker.check(it).verdict } == Verdict.LOOKS_LIKE_SCAM }
        assertThat(flagged.size.toDouble() / normal.size).isAtMost(0.03)
    }
}
