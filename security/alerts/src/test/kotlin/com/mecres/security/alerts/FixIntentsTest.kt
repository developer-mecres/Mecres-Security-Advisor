package com.mecres.security.alerts

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.mecres.security.risk.FixAction
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FixIntentsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun `uninstall uses Android's own dialog for that package`() {
        val i = FixIntents.forAction(context, FixAction.UNINSTALL, "com.quickloan.pro")!!
        assertThat(i.action).isEqualTo(Intent.ACTION_DELETE)
        assertThat(i.data.toString()).isEqualTo("package:com.quickloan.pro")
    }

    @Test fun `settings pages`() {
        assertThat(FixIntents.forAction(context, FixAction.ACCESSIBILITY_SETTINGS, null)!!.action).isEqualTo(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        assertThat(FixIntents.forAction(context, FixAction.NOTIFICATION_ACCESS_SETTINGS, null)!!.action).isEqualTo(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        assertThat(FixIntents.forAction(context, FixAction.DEVELOPER_OPTIONS, null)!!.action).isEqualTo(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        assertThat(FixIntents.forAction(context, FixAction.SECURITY_SETTINGS, null)!!.action).isEqualTo(Settings.ACTION_SECURITY_SETTINGS)
        assertThat(FixIntents.forAction(context, FixAction.WIFI_SETTINGS, null)!!.action).isEqualTo(Settings.ACTION_WIFI_SETTINGS)
    }

    @Test fun `app pages carry the package`() {
        val d = FixIntents.forAction(context, FixAction.APP_DETAILS, "com.bright.torch")!!
        assertThat(d.action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(d.data.toString()).isEqualTo("package:com.bright.torch")
        val u = FixIntents.forAction(context, FixAction.UNKNOWN_SOURCES_FOR_APP, "com.android.chrome")!!
        assertThat(u.action).isEqualTo(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
        assertThat(u.data.toString()).isEqualTo("package:com.android.chrome")
    }

    @Test fun `in-app destinations return no system intent`() {
        assertThat(FixIntents.forAction(context, FixAction.SAFETY_HELP, null)).isNull()
    }

    @Test fun `battery and Xiaomi pages`() {
        assertThat(FixIntents.battery(context, sdk = 35).action).isEqualTo(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
        assertThat(FixIntents.battery(context, sdk = 30).action).isEqualTo(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        assertThat(FixIntents.xiaomiAutostart().component!!.packageName).isEqualTo("com.miui.securitycenter")
        val perm = FixIntents.xiaomiPermissionEditor(context)
        assertThat(perm.action).isEqualTo("miui.intent.action.APP_PERM_EDITOR")
        assertThat(perm.getStringExtra("extra_pkgname")).isEqualTo(context.packageName)
    }

    @Test fun `browser links never open inside the app`() {
        val i = FixIntents.browser("https://haveibeenpwned.com")
        assertThat(i.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(i.`package`).isNull()
    }

    @Test fun `dialing only fills the number, never calls`() {
        val i = FixIntents.dial("tel:1930")
        assertThat(i.action).isEqualTo(Intent.ACTION_DIAL)
    }

    // ---- Offline review (2026-12-21): the haveibeenpwned.com link ----

    @Test fun `the data leak link opens the browser even offline (the browser shows its own offline page)`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val shadowPm = org.robolectric.Shadows.shadowOf(app.packageManager)
        val probe = FixIntents.browser("https://haveibeenpwned.com")
        shadowPm.addResolveInfoForIntent(probe, android.content.pm.ResolveInfo().apply {
            activityInfo = android.content.pm.ActivityInfo().apply { packageName = "com.android.chrome"; name = "Main" }
        })
        org.robolectric.Shadows.shadowOf(app).checkActivities(true)
        assertThat(FixIntents.launchBrowser(app, "https://haveibeenpwned.com")).isTrue()
        val started = org.robolectric.Shadows.shadowOf(app).nextStartedActivity
        assertThat(started.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(started.data.toString()).isEqualTo("https://haveibeenpwned.com")
        assertThat(started.categories).contains(Intent.CATEGORY_BROWSABLE)
    }

    @Test fun `with no browser the link reports it, and never opens Settings instead`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).checkActivities(true)
        assertThat(FixIntents.launchBrowser(app, "https://haveibeenpwned.com")).isFalse()
        assertThat(org.robolectric.Shadows.shadowOf(app).nextStartedActivity).isNull()
    }
}
