package com.mecres.security.scanner

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.PermFlag
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AndroidAppSourceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val pm = context.packageManager

    private fun install(pkg: String, perms: Map<String, Boolean> = emptyMap(), system: Boolean = false, installer: String? = "com.android.vending", label: String = pkg) {
        val info = PackageInfo().apply {
            packageName = pkg
            longVersionCode = 7
            firstInstallTime = 1_000
            lastUpdateTime = 2_000
            requestedPermissions = perms.keys.toTypedArray()
            requestedPermissionsFlags = perms.values.map { if (it) PackageInfo.REQUESTED_PERMISSION_GRANTED else 0 }.toIntArray()
            applicationInfo = ApplicationInfo().apply {
                packageName = pkg
                flags = if (system) ApplicationInfo.FLAG_SYSTEM else 0
                nonLocalizedLabel = label
            }
        }
        shadowOf(pm).installPackage(info)
        if (installer != null) shadowOf(pm).setInstallSourceInfo(pkg, installer, installer)
    }

    @Test fun `reads granted SMS mic and location, not the ones only requested`() = runTest {
        install(
            "com.bank",
            mapOf("android.permission.READ_SMS" to true, "android.permission.RECORD_AUDIO" to false, "android.permission.ACCESS_FINE_LOCATION" to true),
        )
        val app = AndroidAppSource(context).all().single { it.packageName == "com.bank" }
        assertThat(app.flags.toSet()).containsExactly(PermFlag.SMS, PermFlag.LOC)
        assertThat(app.versionCode).isEqualTo(7)
    }

    @Test fun `reads the installer`() = runTest {
        install("com.quickloan.pro", installer = "com.google.android.packageinstaller")
        val app = AndroidAppSource(context).all().single { it.packageName == "com.quickloan.pro" }
        assertThat(app.installer).isEqualTo("com.google.android.packageinstaller")
    }

    @Test fun `marks preinstalled apps`() = runTest {
        install("com.android.messaging", system = true, installer = null)
        assertThat(AndroidAppSource(context).all().single { it.packageName == "com.android.messaging" }.isSystem).isTrue()
    }

    @Test fun `reads notification listeners from settings`() = runTest {
        install("com.fitwatch")
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "com.fitwatch/com.fitwatch.Svc")
        val app = AndroidAppSource(context).all().single { it.packageName == "com.fitwatch" }
        assertThat(PermFlag.NOTIF in app.flags).isTrue()
    }

    @Test fun `only reads the packages asked for`() = runTest {
        install("com.a"); install("com.b")
        assertThat(AndroidAppSource(context).only(listOf("com.b")).map { it.packageName }).containsExactly("com.b")
    }

    @Test fun `an uninstalled package is simply missing`() = runTest {
        assertThat(AndroidAppSource(context).only(listOf("com.gone"))).isEmpty()
    }
}
