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
                // Robolectric's own temp path would look like a maker's preload folder on Linux.
                sourceDir = "/data/app/$pkg/base.apk"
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

    private suspend fun verified(pkg: String) = AndroidAppSource(context).all().single { it.packageName == pkg }.sourceVerified

    @Test fun `a store that came with the phone is a verified source`() = runTest {
        install("com.android.vending", system = true, installer = null)
        install("com.bank")
        assertThat(verified("com.bank")).isTrue()
    }

    @Test fun `an ordinary app using a store's name is not a verified source`() = runTest {
        install("com.amazon.venezia", installer = null)
        install("com.quickloan.pro", installer = "com.amazon.venezia")
        assertThat(verified("com.quickloan.pro")).isFalse()
    }

    @Test fun `an installer that is no longer on the phone is not a verified source`() = runTest {
        install("com.quickloan.pro", installer = "com.amazon.venezia")
        assertThat(verified("com.quickloan.pro")).isFalse()
    }

    @Test fun `an installer that came from the phone's own Play Store is verified`() = runTest {
        install("com.android.vending", system = true, installer = null)
        install("com.vivo.easyshare")
        install("com.moved", installer = "com.vivo.easyshare")
        assertThat(verified("com.moved")).isTrue()
    }

    @Test fun `a Play Store that is not part of the system verifies nothing`() = runTest {
        install("com.android.vending", installer = null)
        install("com.vivo.easyshare")
        install("com.moved", installer = "com.vivo.easyshare")
        assertThat(verified("com.vivo.easyshare")).isFalse()
        assertThat(verified("com.moved")).isFalse()
    }

    @Test fun `app names are cleaned before they are stored`() = runTest {
        install("com.trick", label = "Bank\n\u202EApp")
        assertThat(AndroidAppSource(context).only(listOf("com.trick")).single().label).isEqualTo("Bank App")
    }

    @Test fun `reads accessibility and notification access for the change watch`() = runTest {
        Settings.Secure.putString(context.contentResolver, "enabled_notification_listeners", "com.fitwatch/com.fitwatch.Svc")
        val access = AndroidAppSource(context).specialAccess()
        assertThat(access.notificationListeners).containsExactly("com.fitwatch")
        assertThat(access.accessibility).isEmpty()
    }

    @Test fun `only reads the packages asked for`() = runTest {
        install("com.a"); install("com.b")
        assertThat(AndroidAppSource(context).only(listOf("com.b")).map { it.packageName }).containsExactly("com.b")
    }

    @Test fun `an uninstalled package is simply missing`() = runTest {
        assertThat(AndroidAppSource(context).only(listOf("com.gone"))).isEmpty()
    }
}
