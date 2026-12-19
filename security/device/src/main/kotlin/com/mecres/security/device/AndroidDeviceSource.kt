package com.mecres.security.device

import android.app.KeyguardManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import com.mecres.security.model.DeviceState
import com.mecres.security.model.WifiSecurity
import com.mecres.security.risk.DeviceSource
import com.mecres.security.risk.PhoneState
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Device checks (section 4): developer options, USB debugging, screen lock, patch age, Wi-Fi. */
class AndroidDeviceSource(private val context: Context) : DeviceSource {
    override suspend fun read(): DeviceState {
        val cr = context.contentResolver
        fun global(name: String): Boolean? = runCatching { Settings.Global.getInt(cr, name) == 1 }.getOrNull()
        return DeviceState(
            developerOptions = global(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) ?: false,
            usbDebugging = global(Settings.Global.ADB_ENABLED) ?: false,
            screenLockSecure = context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure,
            securityPatch = SecurityPatch.parse(Build.VERSION.SECURITY_PATCH),
            wifi = wifi(),
        )
    }

    /**
     * Open Wi-Fi (section 4). CHECK AT BUILD: that the security type is returned without
     * location permission (we never request location).
     */
    private fun wifi(): WifiSecurity {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return WifiSecurity.UNKNOWN
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return WifiSecurity.NOT_ON_WIFI
        val onWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val type = if (Build.VERSION.SDK_INT >= 31) (caps.transportInfo as? WifiInfo)?.currentSecurityType else null
        return WifiSecurityMapper.map(Build.VERSION.SDK_INT, onWifi, type)
    }
}

object SecurityPatch {
    fun parse(value: String?): LocalDate? = try {
        if (value.isNullOrBlank()) null else LocalDate.parse(value.trim())
    } catch (_: DateTimeParseException) {
        null
    }
}

object WifiSecurityMapper {
    private const val OPEN = 0 // WifiInfo.SECURITY_TYPE_OPEN
    private const val UNKNOWN = -1 // WifiInfo.SECURITY_TYPE_UNKNOWN

    fun map(sdk: Int, onWifi: Boolean, securityType: Int?): WifiSecurity = when {
        !onWifi -> WifiSecurity.NOT_ON_WIFI
        sdk < 31 || securityType == null || securityType == UNKNOWN -> WifiSecurity.UNKNOWN
        securityType == OPEN -> WifiSecurity.OPEN
        else -> WifiSecurity.SECURED
    }
}

object PhoneUse {
    fun inUse(interactive: Boolean, keyguardLocked: Boolean) = interactive && !keyguardLocked
}

object Maker {
    fun isXiaomiFamily(manufacturer: String = Build.MANUFACTURER, brand: String = Build.BRAND): Boolean =
        listOf(manufacturer, brand).any { it.lowercase() in setOf("xiaomi", "redmi", "poco") }
}

/** What the alert pipeline needs to know about the phone right now. */
class AndroidPhoneState(private val context: Context) {
    fun read(): PhoneState {
        val pm = context.getSystemService(PowerManager::class.java)
        val km = context.getSystemService(KeyguardManager::class.java)
        return PhoneState(
            overlayAllowed = Settings.canDrawOverlays(context),
            interactive = pm?.isInteractive ?: false,
            keyguardLocked = km?.isKeyguardLocked ?: true,
        )
    }

    fun isIgnoringBatteryOptimizations(): Boolean =
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: false
}
