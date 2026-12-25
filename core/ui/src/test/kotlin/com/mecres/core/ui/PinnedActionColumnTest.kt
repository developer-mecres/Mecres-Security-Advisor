package com.mecres.core.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.mecres.core.designsystem.MecresTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h480dp")
class PinnedActionColumnTest {
    @get:Rule val compose = createComposeRule()

    @Test fun `the action stays on screen however long the content is`() {
        compose.setContent {
            MecresTheme {
                PinnedActionColumn(16.dp, 8.dp, actions = { PrimaryButton("Send", {}) }) {
                    repeat(60) { Text("Line $it") }
                }
            }
        }
        compose.onNodeWithText("Send").assertIsDisplayed()
    }
}
