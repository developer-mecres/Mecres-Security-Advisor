package com.mecres.security.feature.onboarding

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.mecres.core.designsystem.MecresTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OnboardingUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `welcome shows the ad-free promise and Arif's wording`() {
        compose.setContent { MecresTheme { WelcomeStep({}, {}, {}, {}) } }
        compose.onNodeWithText("Ad-free").assertExists()
        compose.onNodeWithText("This app is ad-free and will remain ad-free.", substring = true).performScrollTo().assertExists()
    }

    @Test fun `consent card shows only when asked, and neither answer is chosen for you`() {
        var choice: Boolean? = null
        compose.setContent { MecresTheme { PrivacyStep(askConsent = true, choice = null, onChoice = { choice = it }, onPolicy = {}, onNext = {}) } }
        compose.onNodeWithText("Share usage and crash data?").performScrollTo().assertExists()
        compose.onNodeWithText("Don't allow").performScrollTo().performClick()
        assertThat(choice).isFalse()
    }

    @Test fun `no consent card outside the EU and UK`() {
        compose.setContent { MecresTheme { PrivacyStep(askConsent = false, choice = null, onChoice = {}, onPolicy = {}, onNext = {}) } }
        compose.onNodeWithText("Share usage and crash data?").assertDoesNotExist()
    }
}
