package com.mecres.core.l10n

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppLocalesTest {
    private val approved = listOf(
        "en", "es", "pt-BR", "fr", "de", "ru", "ar", "it", "nl", "pl", "uk", "tr", "ro", "el",
        "hi", "bn", "ur", "ta", "te", "mr", "gu", "kn", "pa", "id", "ms", "vi", "th", "fil",
        "ja", "ko", "zh-Hans", "zh-Hant", "fa", "he", "sw",
    )

    @Test fun `exactly the 35 approved languages in the approved order`() {
        assertThat(AppLocales.all.map { it.tag }).containsExactlyElementsIn(approved).inOrder()
    }

    @Test fun `tags are unique`() {
        assertThat(AppLocales.all.map { it.tag }.toSet()).hasSize(35)
    }

    @Test fun `right to left is exactly Arabic Urdu Persian Hebrew`() {
        assertThat(AppLocales.all.filter { it.isRtl }.map { it.tag }).containsExactly("ar", "ur", "fa", "he")
    }

    @Test fun `every language has its own name and an English name`() {
        AppLocales.all.forEach {
            assertThat(it.nativeName).isNotEmpty()
            assertThat(it.englishName).isNotEmpty()
        }
        assertThat(AppLocales.byTag("hi")!!.nativeName).isEqualTo("हिन्दी")
        assertThat(AppLocales.byTag("zh-Hant")!!.nativeName).isEqualTo("繁體中文")
        assertThat(AppLocales.byTag("en")!!.englishName).isEqualTo("English")
    }

    @Test fun `resource folders match the supplied translation folders`() {
        assertThat(AppLocales.byTag("en")!!.resourceFolder).isEqualTo("values")
        assertThat(AppLocales.byTag("fr")!!.resourceFolder).isEqualTo("values-fr")
        assertThat(AppLocales.byTag("pt-BR")!!.resourceFolder).isEqualTo("values-pt-rBR")
        assertThat(AppLocales.byTag("zh-Hans")!!.resourceFolder).isEqualTo("values-b+zh+Hans")
        assertThat(AppLocales.byTag("zh-Hant")!!.resourceFolder).isEqualTo("values-b+zh+Hant")
        assertThat(AppLocales.byTag("fil")!!.resourceFolder).isEqualTo("values-fil")
        assertThat(AppLocales.byTag("he")!!.resourceFolder).isEqualTo("values-iw")
        assertThat(AppLocales.byTag("id")!!.resourceFolder).isEqualTo("values-in")
    }

    @Test fun `locales_config xml lists exactly the 35 tags`() {
        val xml = AppLocales.localesConfigXml()
        assertThat(xml).startsWith("<?xml")
        approved.forEach { assertThat(xml).contains("android:name=\"$it\"") }
        assertThat(Regex("<locale ").findAll(xml).count()).isEqualTo(35)
    }

    @Test fun `unknown tag is null`() {
        assertThat(AppLocales.byTag("xx")).isNull()
    }

    @Test fun `pseudo locales are used only for tests`() {
        assertThat(AppLocales.pseudoLocales).containsExactly("en-XA", "ar-XB")
        assertThat(AppLocales.all.map { it.tag }).containsNoneOf("en-XA", "ar-XB")
    }
}
