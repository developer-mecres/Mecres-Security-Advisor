package com.mecres.security.model

import java.time.Instant

/** P1 serious, P2 notable, P3 minor. Weights feed the safety score (section 6). */
enum class Severity(val weight: Double) {
    P1(3.0), P2(1.5), P3(0.5);

    fun isMoreSeriousThan(other: Severity) = ordinal < other.ordinal
}

enum class FindingType(val isAppFinding: Boolean, val isEvent: Boolean = false) {
    SIDELOADED(true),
    ACCESSIBILITY(true),
    NOTIFICATION_ACCESS(true),
    SMS_READ(true),
    INSTALL_UNKNOWN_APPS(true),
    ODD_SENSOR_ACCESS(true),
    SIM_CHANGED(false, isEvent = true),
    USB_DEBUGGING(false),
    DEVELOPER_OPTIONS(false),
    NO_SCREEN_LOCK(false),
    OLD_SECURITY_PATCH(false),
    OPEN_WIFI(false),
    NO_ANTIVIRUS(false),
}

enum class FindingState { OPEN, FIXED, DISMISSED }

data class Finding(
    val type: FindingType,
    /** Package name for app findings; a fixed device key otherwise. Never a Wi-Fi name. */
    val subject: String,
    val severity: Severity,
    val state: FindingState,
    val firstSeen: Instant,
    val lastSeen: Instant,
    val dismissedUntil: Instant? = null,
    val id: Long = 0,
)
