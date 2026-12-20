package com.mecres.security.shield

import com.google.common.truth.Truth.assertThat
import com.mecres.core.ai.ClassifyResult
import com.mecres.core.ai.TextIntelligence
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ScamCheckerTest {
    private class FakeAi(private val score: Float?, private val reasons: List<String> = emptyList()) : TextIntelligence {
        override suspend fun classify(text: String, lang: String?): ClassifyResult =
            if (score == null) ClassifyResult.Unavailable else ClassifyResult.Scores(mapOf("scam" to score))
        override suspend fun explain(text: String, allowedReasons: Set<String>): List<String> = reasons
        override suspend fun extract(text: String, schema: String): String? = null
    }

    @Test fun `prototype KYC text looks like a scam`() = runTest {
        val r = ScamChecker(WarningSignRules(), FakeAi(0.92f)).check("Your KYC has expired. Update now or your account will be blocked: sbi-kyc-update.co/verify")
        assertThat(r.verdict).isEqualTo(Verdict.LOOKS_LIKE_SCAM)
        assertThat(r.ai).isEqualTo(AiCheck.LikelyScam)
    }

    @Test fun `normal text has no warning signs`() = runTest {
        val r = ScamChecker(WarningSignRules(), FakeAi(0.03f)).check("Hi, are we still meeting at 6 today? See you at the cafe.")
        assertThat(r.verdict).isEqualTo(Verdict.NO_WARNING_SIGNS)
        assertThat(r.ai).isEqualTo(AiCheck.Low)
    }

    @Test fun `the AI alone can raise a scam`() = runTest {
        val r = ScamChecker(WarningSignRules(), FakeAi(0.95f)).check("hello dear, I am a friend of your uncle")
        assertThat(r.verdict).isEqualTo(Verdict.LOOKS_LIKE_SCAM)
    }

    @Test fun `with no AI on the phone the rules still work and the result says so`() = runTest {
        val r = ScamChecker(WarningSignRules(), FakeAi(null)).check("Share the OTP to get your refund now bit.ly/r")
        assertThat(r.verdict).isEqualTo(Verdict.LOOKS_LIKE_SCAM)
        assertThat(r.ai).isEqualTo(AiCheck.NotAvailable)
    }

    @Test fun `at most three reasons, only from the fixed list`() = runTest {
        val r = ScamChecker(WarningSignRules(), FakeAi(0.9f, listOf("URGENCY", "made up reason"))).check(
            "URGENT: KYC expired, account blocked, share OTP, pay fee now at sbi-kyc.co bit.ly/x you won a prize",
        )
        assertThat(r.reasons.size).isAtMost(3)
        r.reasons.forEach { assertThat(WarningSign.entries).contains(it) }
    }

    @Test fun `there is no Safe verdict`() {
        assertThat(Verdict.entries.map { it.name }).containsExactly("LOOKS_LIKE_SCAM", "NO_WARNING_SIGNS")
    }

    @Test fun `empty text is not checked`() = runTest {
        val ex = runCatching { ScamChecker(WarningSignRules(), FakeAi(0f)).check("   ") }.exceptionOrNull()
        assertThat(ex).isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test fun `very long text is cut to the first 2000 characters before checking`() = runTest {
        val r = ScamChecker(WarningSignRules(), FakeAi(0f)).check("a ".repeat(5000))
        assertThat(r.checkedLength).isEqualTo(2000)
    }

    @Test fun `the shield module cannot reach the network`() {
        val okhttp = runCatching { Class.forName("okhttp3.OkHttpClient") }
        assertThat(okhttp.isFailure).isTrue()
        val retrofit = runCatching { Class.forName("retrofit2.Retrofit") }
        assertThat(retrofit.isFailure).isTrue()
    }

    @Test fun `link check stays switched off`() {
        assertThat(ScamChecker.LINK_CHECK_ENABLED).isFalse()
    }
}
