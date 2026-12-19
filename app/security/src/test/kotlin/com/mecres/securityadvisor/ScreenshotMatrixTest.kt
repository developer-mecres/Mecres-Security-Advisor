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
import com.mecres.security.feature.apps.AppDetailScreen
import com.mecres.security.feature.apps.AppsData
import com.mecres.security.feature.apps.AppsScreen
import com.mecres.security.feature.apps.SensorsScreen
import com.mecres.security.feature.home.DeviceChecksContent
import com.mecres.security.feature.home.DeviceRow
import com.mecres.security.feature.home.HomePresenter
import com.mecres.security.feature.identity.SafetyHelpScreen
import com.mecres.security.feature.onboarding.PermissionsStep
import com.mecres.security.feature.settings.ContactScreen
import com.mecres.security.feature.settings.CountriesScreen
import com.mecres.security.feature.settings.LanguageScreen
import com.mecres.security.feature.settings.PrivacyPromiseScreen
import com.mecres.security.feature.shield.AntivirusData
import com.mecres.security.feature.shield.AntivirusPresenter
import com.mecres.security.feature.shield.AntivirusScreen
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.SecurityConfig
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
        checkNothingSpillsSideways(name)
    }

    /** Text or buttons running past the screen's left or right edge (the overlap a screenshot shows best). */
    private fun checkNothingSpillsSideways(screen: String) {
        val root = compose.onRoot().fetchSemanticsNode().boundsInRoot
        compose.onAllNodes(androidx.compose.ui.test.hasText("", substring = true)).fetchSemanticsNodes().forEach { n ->
            val b = n.boundsInRoot
            assertWithMessage("$screen [$locale $device x$fontScale]: text runs off screen at $b (screen $root)")
                .that(b.left >= root.left - 1f && b.right <= root.right + 1f).isTrue()
        }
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
    private val apps = listOf(
        AppSnapshot("com.quickloan.pro", "QuickLoan Pro", 1, null, null, false, false, now, now, PermFlags.of(PermFlag.SMS, PermFlag.NOTIF)),
        AppSnapshot("com.whatsapp", "WhatsApp", 1, "com.android.vending", "com.android.vending", false, false, now, now, PermFlags.of(PermFlag.MIC, PermFlag.CAM)),
        AppSnapshot("com.flash.light", "Super Bright Flashlight Torch Pro", 1, "com.android.vending", "com.android.vending", false, false, now, now, PermFlags.of(PermFlag.MIC)),
    )
    private val findings = listOf(
        Finding(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P1, FindingState.OPEN, now, now, id = 1),
        Finding(FindingType.ODD_SENSOR_ACCESS, "com.flash.light", Severity.P2, FindingState.OPEN, now, now, id = 2),
    )
    private val appsData = AppsData(apps, findings)
    private val catalogue by lazy { com.mecres.security.identity.IdentityCatalogue.bundled() }

    @Test fun apps() = shoot("apps") { AppsScreen(appsData, {}, {}) }
    @Test fun appDetail() = shoot("app_detail") { AppDetailScreen("com.quickloan.pro", appsData, setOf("com.sec.android.app.samsungapps"), {}) }
    @Test fun sensors() = shoot("sensors") { SensorsScreen(appsData) {} }
    @Test fun devices() = shoot("devices") {
        DeviceChecksContent(
            listOf(
                DeviceRow(DeviceRow.Kind.SCREEN_LOCK, warn = false),
                DeviceRow(DeviceRow.Kind.SECURITY_UPDATE, warn = true, monthsOld = 7, patch = java.time.LocalDate.of(2026, 5, 1)),
                DeviceRow(DeviceRow.Kind.DEVELOPER_OPTIONS, warn = true),
                DeviceRow(DeviceRow.Kind.USB_DEBUGGING, warn = false),
                DeviceRow(DeviceRow.Kind.INSTALL_UNKNOWN, warn = true, apps = listOf("Chrome", "Files by Google")),
                DeviceRow(DeviceRow.Kind.WIFI_WARNINGS, warn = false),
            ),
            java.time.LocalTime.of(9, 40),
        )
    }
    @Test fun antivirus() = shoot("antivirus") {
        val d = AntivirusData(PlayProtect.ON, setOf("com.whatsapp"), mapOf("com.whatsapp" to "WhatsApp"), true)
        AntivirusScreen(d, AntivirusPresenter.present(d.pp, d.installed, SecurityConfig.Defaults.antivirusPackages, d.labels)) {}
    }
    @Test fun countries() = shoot("countries") { CountriesScreen(catalogue, listOf("IN", "US"), "IN") {} }
    @Test fun language() = shoot("language") { LanguageScreen("hi") {} }
    @Test fun permissions() = shoot("permissions") { PermissionsStep(false, false, {}, {}) {} }
    @Test fun safetyHelp() = shoot("safety_help") { SafetyHelpScreen(catalogue, "IN", listOf("IN")) {} }
    @Test fun promise() = shoot("promise") { PrivacyPromiseScreen {} }
    @Test fun contact() = shoot("contact") { ContactScreen("2026.12.19") }

    @Test fun scamResult() = shoot("scam_result") {
        ScamResultCard(ScamUi(true, "scam_result_bad", "scam_found", listOf("sign_kyc", "sign_has_link"), "scam_likely", "scam_ai_bad", null))
    }

    companion object {
        private val MIN_TARGET = 48.dp
        /**
         * Popular screen sizes of the last three years, in dp (same groups as the clickable mockup):
         * small phone (or a big display-size setting), mid Android phones, Pixel, large phones,
         * phone landscape, foldable inner screen, 8-inch and 11-inch tablets, tablet landscape.
         */
        val allDevices = listOf(
            "w320dp-h640dp-xhdpi", "w360dp-h800dp-xxhdpi", "w393dp-h873dp-xxhdpi", "w412dp-h915dp-xxxhdpi",
            "w800dp-h360dp-land-xxhdpi", "w673dp-h841dp-xhdpi", "w600dp-h960dp-xhdpi", "w800dp-h1280dp-xhdpi", "w1280dp-h800dp-land-xhdpi",
        )
        private val prDevices = listOf("w320dp-h640dp-xhdpi", "w360dp-h800dp-xxhdpi", "w412dp-h915dp-xxxhdpi", "w673dp-h841dp-xhdpi", "w1280dp-h800dp-land-xhdpi")

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} {1} x{2}")
        fun params(): List<Array<Any>> {
            val full = System.getProperty("mecres.screenshots") == "full"
            if (!full) {
                // PR: English, the longest Latin (de), RTL (ar), a tall script (ta) and a pseudo-locale, at the largest font.
                return listOf("en", "de", "ar", "ta", "en-XA").flatMap { l -> prDevices.map { d -> arrayOf<Any>(l, d, 2f) } }
            }
            // Nightly: every language on the PR sizes at the largest font, plus every size at both font scales in en and ar.
            val everyLanguage = (AppLocales.all.map { it.tag } + AppLocales.pseudoLocales).flatMap { l -> prDevices.map { d -> arrayOf<Any>(l, d, 2f) } }
            val everySize = listOf("en", "ar").flatMap { l -> allDevices.flatMap { d -> listOf(1f, 2f).map { s -> arrayOf<Any>(l, d, s) } } }
            return (everyLanguage + everySize).distinctBy { it.toList() }
        }
    }
}
