package com.mecres.security.device

import android.app.KeyguardManager
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.WifiSecurity
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DeviceChecksTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test fun `developer options and USB debugging come from global settings`() = runTest {
        Settings.Global.putInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 1)
        Settings.Global.putInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0)
        val s = AndroidDeviceSource(context).read()
        assertThat(s.developerOptions).isTrue()
        assertThat(s.usbDebugging).isFalse()
    }

    @Test fun `screen lock comes from the keyguard`() = runTest {
        val km = context.getSystemService(KeyguardManager::class.java)
        shadowOf(km).setIsDeviceSecure(false)
        assertThat(AndroidDeviceSource(context).read().screenLockSecure).isFalse()
        shadowOf(km).setIsDeviceSecure(true)
        assertThat(AndroidDeviceSource(context).read().screenLockSecure).isTrue()
    }

    @Test fun `security patch date parses, bad values are unknown`() {
        assertThat(SecurityPatch.parse("2026-03-05")).isEqualTo(LocalDate.of(2026, 3, 5))
        assertThat(SecurityPatch.parse("")).isNull()
        assertThat(SecurityPatch.parse(null)).isNull()
        assertThat(SecurityPatch.parse("March")).isNull()
    }

    @Test fun `Wi-Fi security type mapping`() {
        assertThat(WifiSecurityMapper.map(sdk = 35, onWifi = true, securityType = 0)).isEqualTo(WifiSecurity.OPEN)
        assertThat(WifiSecurityMapper.map(35, true, 2)).isEqualTo(WifiSecurity.SECURED)
        assertThat(WifiSecurityMapper.map(35, true, 6)).isEqualTo(WifiSecurity.SECURED) // OWE (Enhanced Open) is encrypted
        assertThat(WifiSecurityMapper.map(35, true, -1)).isEqualTo(WifiSecurity.UNKNOWN)
        assertThat(WifiSecurityMapper.map(35, false, null)).isEqualTo(WifiSecurity.NOT_ON_WIFI)
        assertThat(WifiSecurityMapper.map(30, true, 0)).isEqualTo(WifiSecurity.UNKNOWN) // hidden below API 31
    }

    @Test fun `phone in use means screen on and unlocked`() {
        assertThat(PhoneUse.inUse(interactive = true, keyguardLocked = false)).isTrue()
        assertThat(PhoneUse.inUse(interactive = true, keyguardLocked = true)).isFalse()
        assertThat(PhoneUse.inUse(interactive = false, keyguardLocked = false)).isFalse()
    }

    @Test fun `Xiaomi family is detected from the maker`() {
        assertThat(Maker.isXiaomiFamily("Xiaomi")).isTrue()
        assertThat(Maker.isXiaomiFamily("xiaomi")).isTrue()
        assertThat(Maker.isXiaomiFamily("Redmi")).isTrue()
        assertThat(Maker.isXiaomiFamily("POCO")).isTrue()
        assertThat(Maker.isXiaomiFamily("samsung")).isFalse()
    }
}
