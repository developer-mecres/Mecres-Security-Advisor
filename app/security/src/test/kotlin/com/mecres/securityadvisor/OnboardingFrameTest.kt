package com.mecres.securityadvisor

import androidx.compose.material3.LocalContentColor
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.common.truth.Truth.assertThat
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.designsystem.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnboardingFrameTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `onboarding text uses the theme colour in dark mode`() {
        var content = Color.Unspecified
        var text = Color.Unspecified
        compose.setContent {
            MecresTheme(ThemeMode.DARK) {
                text = MecresTheme.colors.text
                OnboardingFrame { content = LocalContentColor.current }
            }
        }
        compose.waitForIdle()
        assertThat(content).isEqualTo(text)
    }
}
