package com.mecres.core.ui

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.width
import androidx.compose.ui.test.assertHeightIsAtLeast
import com.google.common.truth.Truth.assertThat
import com.mecres.core.designsystem.MecresTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ComponentsTest {
    @get:Rule val compose = createComposeRule()
    private val strings = PermissionRowStrings("Done", "Please check", "I turned it on", "You turned it on")

    @Test fun `permission row shows Allow then Done`() {
        var state: PermissionState by mutableStateOf(PermissionState.Ask)
        compose.setContent {
            MecresTheme { PermissionRow("Notifications", "So we can tell you", "Allow", state, strings, { state = PermissionState.Done }, {}) }
        }
        compose.onNodeWithText("Allow").performClick()
        compose.onNodeWithText("Done").assertExists()
        compose.onNodeWithText("Allow").assertDoesNotExist()
    }

    @Test fun `unreadable setting asks the user and never shows a green Done`() {
        var state: PermissionState by mutableStateOf(PermissionState.PleaseCheck)
        compose.setContent {
            MecresTheme { PermissionRow("Autostart", "So checks start again", "Open settings", state, strings, {}, { state = PermissionState.UserConfirmed }) }
        }
        compose.onNodeWithText("Please check").assertExists()
        compose.onNodeWithText("I turned it on").performClick()
        compose.onNodeWithText("You turned it on").assertExists()
        compose.onNodeWithText("Done").assertDoesNotExist()
    }

    @Test fun `switch row toggles from anywhere on the row and is at least 48dp`() {
        compose.setContent {
            MecresTheme {
                var on by remember { mutableStateOf(true) }
                SwitchRow("Quiet hours", "Nothing makes a sound", on, { on = it })
            }
        }
        val row = compose.onNodeWithText("Quiet hours", useUnmergedTree = false)
        compose.onNode(androidx.compose.ui.test.isToggleable()).assertIsOn()
        compose.onNodeWithText("Nothing makes a sound").performClick()
        compose.onNode(androidx.compose.ui.test.isToggleable()).assertIsOff().assertHeightIsAtLeast(48.dp)
        row.assertExists()
    }

    @Test fun `country list refuses a fourth pick with the warning text`() {
        var picked by mutableStateOf(listOf("IN", "US", "GB"))
        var warn: String? by mutableStateOf(null)
        compose.setContent {
            MecresTheme {
                CountryChecklist(
                    "Pick up to 3", warn,
                    listOf(CountryItem("IN", "India", "From your SIM"), CountryItem("US", "United States", null), CountryItem("GB", "United Kingdom", null), CountryItem("CA", "Canada", null)),
                    picked,
                    { code -> if (code !in picked && picked.size >= 3) warn = "You can pick up to 3. Remove one first." },
                )
            }
        }
        compose.onNodeWithText("Canada").performClick()
        compose.onNodeWithText("You can pick up to 3. Remove one first.").assertExists()
        assertThat(picked).hasSize(3)
    }

    @Test fun `self-healing text reports once when it can't fit`() {
        val reports = mutableListOf<String>()
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalOverflowSink provides OverflowSink { _, key, _, _ -> reports += key }) {
                MecresTheme {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(40.dp)) {
                        SelfHealingText("A very long label that cannot possibly fit in forty dp", "long_label")
                    }
                }
            }
        }
        compose.waitForIdle()
        assertThat(reports).containsExactly("long_label")
    }

    @Test fun `self-healing text uses the short string before giving up`() {
        val reports = mutableListOf<String>()
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalOverflowSink provides OverflowSink { _, key, _, _ -> reports += key }) {
                MecresTheme {
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.width(120.dp)) {
                        SelfHealingText("Back up your messages to Google Drive", "settings_backup_title", shortText = "Backup")
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Backup").assertExists()
        assertThat(reports).isEmpty()
    }
}
