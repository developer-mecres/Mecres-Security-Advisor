package com.mecres.securityadvisor

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.google.common.truth.Truth.assertWithMessage
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.designsystem.ThemeMode
import com.mecres.core.l10n.AppLocales
import com.mecres.security.feature.home.HomePresenter
import com.mecres.security.feature.home.HomeScreen
import com.mecres.security.feature.identity.LeakScreen
import com.mecres.security.feature.identity.PasswordSafetyScreen
import com.mecres.security.feature.onboarding.PrivacyStep
import com.mecres.security.feature.onboarding.WelcomeStep
import com.mecres.security.feature.settings.PrivacyPolicyScreen
import com.mecres.security.feature.settings.SupportScreen
import com.mecres.security.feature.shield.ScamResultCard
import com.mecres.security.feature.shield.ScamUi
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

/**
 * Layout QA (Arif, 2026-12-19): key screens in every language, phone and tablet widths, largest font,
 * pseudo-locales. Pictures go to build/outputs/roborazzi for review; touch targets are asserted here.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = android.app.Application::class)
class ScreenshotMatrixTest(private val locale: String, private val device: String, private val fontScale: Float) {
    @get:Rule val compose = createComposeRule()

    private fun qualifiers(): String {
        val l = when (locale) {
            "en-XA" -> "en-rXA"
            "ar-XB" -> "ar-rXB"
            else -> AppLocales.byTag(locale)?.resourceFolder?.let { if (it == "values") "en" else it.removePrefix("values-") } ?: locale
        }
        return "$l-$device"
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        RuntimeEnvironment.setQualifiers(qualifiers())
        RuntimeEnvironment.setFontScale(fontScale)
        compose.setContent { MecresTheme(ThemeMode.DARK) { content() } }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name/${locale}_${device}_x$fontScale.png")
        checkTouchTargets(name)
    }

    private fun checkTouchTargets(screen: String) {
        val nodes = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        nodes.forEach { n ->
            val h = with(compose.density) { n.size.height.toDp() }
            assertWithMessage("$screen [$locale $device]: tap target ${n.config} is ${h}").that(h.value).isAtLeast(MIN_TARGET.value - 0.5f)
        }
    }

    private val now = Instant.parse("2026-12-19T09:00:00Z")
    private val sample = HomePresenter.build(
        findings = listOf(Finding(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P1, FindingState.OPEN, now, now, id = 1)),
        appCount = 87, ticked = 2, total = 8, findMyDeviceDone = false, passwordManagerFound = false, lastCheck = "9:40 AM",
    )

    @Test fun home() = shoot("home") { HomeScreen(sample, {}, {}, {}, {}) }
    @Test fun welcome() = shoot("welcome") { WelcomeStep({}, {}, {}, {}) }
    @Test fun consent() = shoot("consent") { PrivacyStep(true, null, {}, {}, {}) }
    @Test fun policy() = shoot("policy") { PrivacyPolicyScreen(true) {} }
    @Test fun support() = shoot("support") { SupportScreen("2026.12.19", 2026, {}, {}, {}) }
    @Test fun leak() = shoot("leak") { LeakScreen() }
    @Test fun passwords() = shoot("passwords") { PasswordSafetyScreen {} }
    @Test fun scamResult() = shoot("scam_result") {
        ScamResultCard(ScamUi(true, "scam_result_bad", "scam_found", listOf("sign_kyc", "sign_has_link"), "scam_likely", "scam_ai_bad", null))
    }

    companion object {
        private val MIN_TARGET = 48.dp
        private val devices = listOf("w360dp-h800dp-xxhdpi", "w600dp-h960dp-xhdpi", "w840dp-h1200dp-xhdpi")

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1} x{2}")
        fun params(): List<Array<Any>> {
            val full = System.getProperty("mecres.screenshots") == "full"
            // pr: English, the longest Latin (de), RTL (ar, iw), a tall script (ta) and a pseudo-locale.
            val locales = if (full) AppLocales.all.map { it.tag } + AppLocales.pseudoLocales else listOf("en", "de", "ar", "he", "ta", "en-XA")
            val scales = if (full) listOf(1f, 2f) else listOf(2f)
            return locales.flatMap { l -> devices.flatMap { d -> scales.map { s -> arrayOf<Any>(l, d, s) } } }
        }
    }
}
