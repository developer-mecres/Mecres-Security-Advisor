package com.mecres.security.alerts

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import com.mecres.security.risk.AlertDecision
import com.mecres.security.risk.Priority
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AlertSafetyTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val t0 = Instant.parse("2026-12-19T09:40:00Z")

    private fun handler(pkg: String, system: Boolean) = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
            packageName = pkg
            name = "$pkg.Main"
            applicationInfo = ApplicationInfo().apply { packageName = pkg; flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0 }
        }
    }

    private fun wifi() = Intent(Settings.ACTION_WIFI_SETTINGS)

    @Test fun `a settings request goes to the system screen, not an imitator`() {
        val pm = shadowOf(app.packageManager)
        pm.addResolveInfoForIntent(wifi(), handler("com.evil.app", system = false))
        pm.addResolveInfoForIntent(wifi(), handler("com.android.settings", system = true))
        assertThat(FixIntents.systemOnly(app, wifi())!!.component!!.packageName).isEqualTo("com.android.settings")
    }

    @Test fun `with only other apps claiming it there is no target`() {
        shadowOf(app.packageManager).addResolveInfoForIntent(wifi(), handler("com.evil.app", system = false))
        assertThat(FixIntents.systemOnly(app, wifi())).isNull()
    }

    @Test fun `web links keep the user's own choice of app`() {
        val web = FixIntents.browser("https://haveibeenpwned.com")
        assertThat(FixIntents.systemOnly(app, web)).isSameInstanceAs(web)
    }

    @Test fun `the old patch alert carries the patch date`() {
        val texts = FindingTexts(app, systemPatch = { LocalDate.of(2026, 3, 5) }, today = { LocalDate.of(2026, 12, 19) })
        val f = Finding(FindingType.OLD_SECURITY_PATCH, "device:security_patch", Severity.P2, FindingState.OPEN, t0, t0, id = 3)
        assertThat(texts.of(f).body).isEqualTo("March 2026 update. It is 9 months old.")
    }

    @Test fun `the sideload notification names the app`() = runTest {
        val presenter = AndroidAlertPresenter(app, FindingTexts(app), OverlayController.Noop)
        val f = Finding(FindingType.SIDELOADED, "com.quickloan.pro", Severity.P1, FindingState.OPEN, t0, t0, id = 7)
        presenter.present(f, AlertDecision.Notify(Priority.HIGH, silent = false, overlayAtUnlock = false))
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertThat(n.extras.getCharSequence(Notification.EXTRA_SUB_TEXT).toString()).isEqualTo("com.quickloan.pro")
    }
}
