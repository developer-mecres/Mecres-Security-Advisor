package com.mecres.security.model

import java.time.LocalDate

enum class WifiSecurity { OPEN, SECURED, NOT_ON_WIFI, UNKNOWN }

enum class PlayProtect { ON, OFF, HARMFUL_APPS_FOUND, UNKNOWN }

/** Device settings read on each check. Null means Android didn't let us read it. */
data class DeviceState(
    val developerOptions: Boolean?,
    val usbDebugging: Boolean?,
    val screenLockSecure: Boolean?,
    val securityPatch: LocalDate?,
    val wifi: WifiSecurity,
)
