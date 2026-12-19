package com.mecres.core.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThemeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `dark theme is Midnight Plum`() {
        var bg = Color.Unspecified
        var primary = Color.Unspecified
        compose.setContent {
            MecresTheme(ThemeMode.DARK) {
                bg = MaterialTheme.colorScheme.background
                primary = MaterialTheme.colorScheme.primary
            }
        }
        assertThat(bg).isEqualTo(Color(0xFF0F0B16))
        assertThat(primary).isEqualTo(Color(0xFFB79CFF))
    }

    @Test fun `light theme is Lavender Day`() {
        var bg = Color.Unspecified
        compose.setContent { MecresTheme(ThemeMode.LIGHT) { bg = MaterialTheme.colorScheme.background } }
        assertThat(bg).isEqualTo(Color(0xFFFBF8FF))
    }

    @Test fun `compact display size uses the compact tokens`() {
        var row = 0
        compose.setContent { MecresTheme(density = DisplayDensity.COMPACT) { row = MecresTheme.sizes.tokens.row } }
        assertThat(row).isEqualTo(Densities.Compact.row)
    }
}
