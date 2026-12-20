package com.mecres.security.risk

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.OddPermissionHint
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags

/** Turns what PackageManager reports into our access flags (section 4). */
object PermissionMapper {
    private val sms = setOf("android.permission.READ_SMS", "android.permission.RECEIVE_SMS")
    private val mic = setOf("android.permission.RECORD_AUDIO")
    private val cam = setOf("android.permission.CAMERA")
    private val loc = setOf(
        "android.permission.ACCESS_FINE_LOCATION",
        "android.permission.ACCESS_COARSE_LOCATION",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
    )

    fun flags(
        granted: Set<String>,
        accessibilityEnabled: Boolean = false,
        notificationListener: Boolean = false,
        canInstallUnknown: Boolean = false,
    ): PermFlags {
        val out = mutableListOf<PermFlag>()
        if (granted.any { it in sms }) out += PermFlag.SMS
        if (notificationListener) out += PermFlag.NOTIF
        if (accessibilityEnabled) out += PermFlag.A11Y
        if (granted.any { it in mic }) out += PermFlag.MIC
        if (granted.any { it in cam }) out += PermFlag.CAM
        if (granted.any { it in loc }) out += PermFlag.LOC
        if (canInstallUnknown) out += PermFlag.INSTALL_UNKNOWN
        return PermFlags.of(out)
    }
}

/** Parses Settings.Secure "enabled_notification_listeners" (pkg/cls:pkg/cls). */
object NotificationListeners {
    fun parse(value: String?): Set<String> {
        if (value.isNullOrBlank()) return emptySet()
        return value.split(':')
            .mapNotNull { entry -> entry.substringBefore('/', missingDelimiterValue = "").takeIf { it.isNotBlank() && entry.contains('/') } }
            .toCollection(LinkedHashSet())
    }
}

enum class SourceKind { PLAY_STORE, OTHER_TRUSTED_STORE, PREINSTALLED, OUTSIDE_STORE }

/** Install source (section 4): trusted stores come from remote config. */
object InstallSource {
    const val PLAY = "com.android.vending"

    fun isSideloaded(app: AppSnapshot, trustedStores: Set<String>): Boolean =
        describe(app, trustedStores) == SourceKind.OUTSIDE_STORE

    fun describe(app: AppSnapshot, trustedStores: Set<String>): SourceKind {
        if (app.isSystem || app.isUpdatedSystem) return SourceKind.PREINSTALLED
        val sources = listOfNotNull(app.installer, app.initiatingInstaller)
        if (PLAY in sources) return SourceKind.PLAY_STORE
        if (sources.any { it in trustedStores }) return SourceKind.OTHER_TRUSTED_STORE
        return SourceKind.OUTSIDE_STORE
    }
}

/** "May not need" microphone, camera or location (section 11). Never called dangerous. */
object OddAccess {
    fun unexpected(app: AppSnapshot, hints: List<OddPermissionHint>): Set<PermFlag> {
        val haystack = (app.label + " " + app.packageName).lowercase()
        val out = LinkedHashSet<PermFlag>()
        hints.filter { h -> h.keywords.any { haystack.contains(it.lowercase()) } }
            .forEach { h -> h.unexpected.filterTo(out) { it in app.flags } }
        return PermFlag.entries.filterTo(LinkedHashSet()) { it in out }
    }
}
