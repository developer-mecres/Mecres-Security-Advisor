package com.mecres.security.feature.identity

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.mecres.core.designsystem.MecresTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PasswordSafetyUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `Chrome-only answers recommend Google Password Manager with the encryption warning`() {
        compose.setContent { MecresTheme { PasswordSafetyScreen(onDone = {}) } }
        compose.onNodeWithText("Just this phone").performScrollTo().performClick()
        compose.onNodeWithText("Nothing else").performScrollTo().performClick()
        compose.onNodeWithText("Only Chrome").performScrollTo().performClick()
        compose.onNodeWithText("Google Password Manager is enough for you").performScrollTo().assertExists()
        compose.onNodeWithText("Only your devices can read your passwords. Keep at least one other device signed in, or you could lose access to your saved passwords.").performScrollTo().assertExists()
    }

    @Test fun `iPhone answers recommend the three cross-platform managers`() {
        compose.setContent { MecresTheme { PasswordSafetyScreen(onDone = {}) } }
        compose.onNodeWithText("2 or 3").performScrollTo().performClick()
        compose.onNodeWithText("iPhone or iPad").performScrollTo().performClick()
        compose.onNodeWithText("Only Chrome").performScrollTo().performClick()
        compose.onNodeWithText("Use Bitwarden, Dashlane or LastPass").performScrollTo().assertExists()
    }

    @Test fun `no suggestion until all three questions are answered`() {
        compose.setContent { MecresTheme { PasswordSafetyScreen(onDone = {}) } }
        compose.onNodeWithText("2 or 3").performScrollTo().performClick()
        compose.onNodeWithText("Our suggestion").assertDoesNotExist()
    }
}
