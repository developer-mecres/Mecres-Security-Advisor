package com.mecres.security.feature.shield

import com.google.common.truth.Truth.assertThat
import com.mecres.security.shield.AiCheck
import com.mecres.security.shield.ScamResult
import com.mecres.security.shield.Verdict
import com.mecres.security.shield.WarningSign
import org.junit.Test

class ScamShieldPresenterTest {
    private fun result(v: Verdict, signs: List<WarningSign>, ai: AiCheck, len: Int = 40) = ScamResult(v, signs, ai, len)

    @Test fun `scam result shows found signs and their lines`() {
        val ui = ScamShieldPresenter.present(result(Verdict.LOOKS_LIKE_SCAM, listOf(WarningSign.KYC_UPDATE, WarningSign.HAS_LINK), AiCheck.LikelyScam), inputLength = 40)
        assertThat(ui.titleKey).isEqualTo("scam_result_bad")
        assertThat(ui.signsBadgeKey).isEqualTo("scam_found")
        assertThat(ui.signLineKeys).containsExactly("sign_kyc", "sign_has_link").inOrder()
        assertThat(ui.aiBadgeKey).isEqualTo("scam_likely")
        assertThat(ui.isScam).isTrue()
    }

    @Test fun `clean result never says safe`() {
        val ui = ScamShieldPresenter.present(result(Verdict.NO_WARNING_SIGNS, emptyList(), AiCheck.Low), 10)
        assertThat(ui.titleKey).isEqualTo("scam_result_ok")
        assertThat(ui.signsBadgeKey).isEqualTo("scam_none_found")
        assertThat(ui.signLineKeys).containsExactly("scam_signs_none")
        assertThat(ui.aiLineKey).isEqualTo("scam_ai_ok")
    }

    @Test fun `ai missing says so and the rules still ran`() {
        val ui = ScamShieldPresenter.present(result(Verdict.NO_WARNING_SIGNS, emptyList(), AiCheck.NotAvailable), 10)
        assertThat(ui.aiBadgeKey).isEqualTo("scam_ai_unavailable")
        assertThat(ui.aiLineKey).isEqualTo("scam_ai_unavailable_d")
    }

    @Test fun `long input notes how much was checked`() {
        val ui = ScamShieldPresenter.present(result(Verdict.NO_WARNING_SIGNS, emptyList(), AiCheck.Low, len = 2000), inputLength = 5000)
        assertThat(ui.cutAt).isEqualTo(2000)
        assertThat(ScamShieldPresenter.present(result(Verdict.NO_WARNING_SIGNS, emptyList(), AiCheck.Low, 10), 10).cutAt).isNull()
    }

    @Test fun `every warning sign has a line`() {
        WarningSign.entries.forEach { assertThat(ScamShieldPresenter.signKey(it)).startsWith("sign_") }
    }

    @Test fun `shared text keeps only text, trimmed`() {
        assertThat(ScamShieldPresenter.fromShare("  hi there \n", null)).isEqualTo("hi there")
        assertThat(ScamShieldPresenter.fromShare(null, "Your parcel")).isEqualTo("Your parcel")
        assertThat(ScamShieldPresenter.fromShare("", null)).isNull()
    }

    @Test fun `a huge share is cut so the screen stays quick`() {
        assertThat(ScamShieldPresenter.fromShare("a".repeat(1_000_000), null)).hasLength(ScamShieldPresenter.MAX_SHARED_CHARS)
    }

    @Test fun `whitespace-only share gives nothing to check`() {
        assertThat(ScamShieldPresenter.fromShare(" \n\t ", "  ")).isNull()
    }
}
