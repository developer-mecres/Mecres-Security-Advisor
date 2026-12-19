package com.mecres.security.feature.shield

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.PlayProtect
import org.junit.Test

class AntivirusPresenterTest {
    private val av = setOf("com.bitdefender.security", "com.avast.android.mobilesecurity")

    @Test fun `play protect states map to their titles`() {
        assertThat(AntivirusPresenter.present(PlayProtect.ON, emptySet(), av, emptyMap()).ppTitleKey).isEqualTo("av_pp_on")
        assertThat(AntivirusPresenter.present(PlayProtect.OFF, emptySet(), av, emptyMap()).ppTitleKey).isEqualTo("av_pp_off")
        assertThat(AntivirusPresenter.present(PlayProtect.HARMFUL_APPS_FOUND, emptySet(), av, emptyMap()).ppTitleKey).isEqualTo("av_pp_harmful")
        assertThat(AntivirusPresenter.present(PlayProtect.UNKNOWN, emptySet(), av, emptyMap()).ppTitleKey).isEqualTo("av_pp_unknown")
    }

    @Test fun `bitdefender suggestion only when no antivirus is installed`() {
        val none = AntivirusPresenter.present(PlayProtect.ON, setOf("com.whatsapp"), av, emptyMap())
        assertThat(none.found).isEmpty()
        assertThat(none.showSuggestion).isTrue()
        val some = AntivirusPresenter.present(PlayProtect.ON, setOf("com.avast.android.mobilesecurity"), av, mapOf("com.avast.android.mobilesecurity" to "Avast"))
        assertThat(some.found).containsExactly("Avast")
        assertThat(some.showSuggestion).isFalse()
    }

    @Test fun `referral link is a placeholder until Arif sends it`() {
        assertThat(AntivirusPresenter.REFERRAL_URL_PLACEHOLDER).isNull()
        assertThat(AntivirusPresenter.suggestionUrl()).isEqualTo("https://play.google.com/store/apps/details?id=com.bitdefender.security")
    }
}
