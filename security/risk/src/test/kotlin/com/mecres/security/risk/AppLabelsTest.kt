package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AppLabelsTest {
    private fun clean(s: String?) = AppLabels.clean(s, "com.a")

    @Test fun `ordinary names in any script are unchanged`() {
        listOf("WhatsApp", "Super Bright Torch", "\u0928\u092E\u0938\u094D\u200D\u0924\u0947", "\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645", "Fun \uD83D\uDE00")
            .forEach { assertThat(clean(it)).isEqualTo(it) }
    }

    @Test fun `line breaks and tabs become one space`() {
        assertThat(clean("  Bank\n\r\n\tSafe\u2028App ")).isEqualTo("Bank Safe App")
    }

    @Test fun `direction and invisible characters are removed`() {
        assertThat(clean("\u202Eknab\u202C \u2066x\u2069\u200F\u200B\uFEFF")).isEqualTo("knab x")
    }

    @Test fun `an empty or invisible name falls back to the package name`() {
        listOf(null, "", " \n ", "\u202E\u200B", "\u200D").forEach { assertThat(clean(it)).isEqualTo("com.a") }
    }

    @Test fun `a very long name is cut, never through an emoji`() {
        assertThat(clean("x".repeat(100_000))).hasLength(AppLabels.MAX_LENGTH)
        assertThat(clean("x".repeat(99) + "\uD83D\uDE00")).isEqualTo("x".repeat(99))
    }
}
