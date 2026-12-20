package com.mecres.core.l10n

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class BidiTest {
    @Test fun `numbers and codes are wrapped in left-to-right isolates`() {
        assertThat(Bidi.ltr("1930")).isEqualTo("\u20661930\u2069")
    }

    @Test fun `wrapping twice does not double wrap`() {
        assertThat(Bidi.ltr(Bidi.ltr("+91 98765"))).isEqualTo("\u2066+91 98765\u2069")
    }

    @Test fun `empty text stays empty`() {
        assertThat(Bidi.ltr("")).isEmpty()
    }
}
