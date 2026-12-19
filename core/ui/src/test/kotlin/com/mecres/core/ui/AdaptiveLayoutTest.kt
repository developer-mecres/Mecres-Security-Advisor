package com.mecres.core.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AdaptiveLayoutTest {
    @Test fun `phones get the bottom bar and one pane`() {
        listOf(323f, 360f, 412f, 599f).forEach {
            assertThat(AdaptiveLayouts.forWidth(it)).isEqualTo(AdaptiveLayout(NavKind.BOTTOM_BAR, false))
        }
    }

    @Test fun `600 to 699 gets a rail and one pane`() {
        assertThat(AdaptiveLayouts.forWidth(600f)).isEqualTo(AdaptiveLayout(NavKind.RAIL, false))
        assertThat(AdaptiveLayouts.forWidth(699f)).isEqualTo(AdaptiveLayout(NavKind.RAIL, false))
    }

    @Test fun `700 to 1199 gets a rail and two panes`() {
        assertThat(AdaptiveLayouts.forWidth(700f)).isEqualTo(AdaptiveLayout(NavKind.RAIL, true))
        assertThat(AdaptiveLayouts.forWidth(840f)).isEqualTo(AdaptiveLayout(NavKind.RAIL, true))
        assertThat(AdaptiveLayouts.forWidth(1199f)).isEqualTo(AdaptiveLayout(NavKind.RAIL, true))
    }

    @Test fun `1200 and up gets a permanent drawer`() {
        assertThat(AdaptiveLayouts.forWidth(1200f)).isEqualTo(AdaptiveLayout(NavKind.PERMANENT_DRAWER, true))
        assertThat(AdaptiveLayouts.forWidth(1280f)).isEqualTo(AdaptiveLayout(NavKind.PERMANENT_DRAWER, true))
    }
}
