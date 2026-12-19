package com.mecres.core.designsystem

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PaletteTest {
    @Test fun `handoff key colors`() {
        assertThat(Palette.Dark.bg).isEqualTo(0xFF0F0B16)
        assertThat(Palette.Dark.card).isEqualTo(0xFF1B1526)
        assertThat(Palette.Dark.pri).isEqualTo(0xFFB79CFF)
        assertThat(Palette.Light.bg).isEqualTo(0xFFFBF8FF)
        assertThat(Palette.Light.card).isEqualTo(0xFFFFFFFF)
        assertThat(Palette.Light.pri).isEqualTo(0xFF5B2DB8)
    }

    @Test fun `contrast math matches WCAG reference values`() {
        assertThat(Contrast.ratio(0xFF000000, 0xFFFFFFFF)).isWithin(0.01).of(21.0)
        assertThat(Contrast.ratio(0xFF777777, 0xFFFFFFFF)).isWithin(0.05).of(4.48)
    }

    /** WCAG AA: 4.5 for body text, on every surface it is drawn on, in both themes. */
    @Test fun `text colors pass WCAG AA on their surfaces`() {
        listOf(Palette.Dark, Palette.Light).forEach { p ->
            listOf(p.bg, p.card, p.card2, p.dialog, p.nav, p.menu).forEach { surface ->
                assertThat(Contrast.ratio(p.text, surface)).isAtLeast(4.5)
                assertThat(Contrast.ratio(p.sub, surface)).isAtLeast(4.5)
            }
            assertThat(Contrast.ratio(p.onPri, p.pri)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.onPill, p.pill)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.onCont, p.cont)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.onAmber, p.amberCont)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.onAmberBtn, p.amberBtn)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.onOk, p.okCont)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.pri, p.bg)).isAtLeast(4.5)
            assertThat(Contrast.ratio(p.label, p.card)).isAtLeast(4.5)
        }
    }

    @Test fun `compact is smaller than comfortable everywhere`() {
        val a = Densities.Comfortable
        val b = Densities.Compact
        assertThat(b.f16).isLessThan(a.f16)
        assertThat(b.row).isLessThan(a.row)
        assertThat(b.button).isLessThan(a.button)
    }

    @Test fun `touch targets stay at least 44 dp in compact and 48 in comfortable`() {
        assertThat(Densities.Compact.button).isAtLeast(44)
        assertThat(Densities.Comfortable.button).isAtLeast(48)
        assertThat(Densities.Compact.compactRow).isAtLeast(44)
    }
}
