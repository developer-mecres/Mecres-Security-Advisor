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

enum class SourceKind { PLAY_STORE, OTHER_TRUSTED_STORE, PREINSTALLED, TRANSFERRED, OUTSIDE_STORE }

/** Install source (section 4): trusted stores come from remote config, and count only when [AppSnapshot.sourceVerified]. */
object InstallSource {
    const val PLAY = "com.android.vending"

    /**
     * Phone makers' "copy my old phone" tools. An app they bring over has no installer, so where it
     * first came from is unknown: listed quietly (P3), never an alarm.
     */
    private val transferTools = setOf(
        "com.miui.huanji", "com.sec.android.easyMover", "com.google.android.apps.restore",
        "com.coloros.backuprestore", "com.oneplus.backuprestore", "com.vivo.easyshare", "com.hihonor.android.clone",
    )

    /** Apps the maker ships outside the system image's app folders (e.g. /product/data-app) live outside /data. */
    fun isPreloadedPath(sourceDir: String?): Boolean =
        sourceDir != null && sourceDir.startsWith("/") && !sourceDir.startsWith("/data/") && !sourceDir.startsWith("/mnt/")

    fun isSideloaded(app: AppSnapshot, trustedStores: Set<String>): Boolean =
        describe(app, trustedStores) == SourceKind.OUTSIDE_STORE

    fun describe(app: AppSnapshot, trustedStores: Set<String>): SourceKind {
        val sources = listOfNotNull(app.installer, app.initiatingInstaller)
        return when {
            app.isSystem || app.isUpdatedSystem -> SourceKind.PREINSTALLED
            !app.sourceVerified -> SourceKind.OUTSIDE_STORE
            PLAY in sources -> SourceKind.PLAY_STORE
            sources.any { it in trustedStores } -> SourceKind.OTHER_TRUSTED_STORE
            app.installer == null && app.initiatingInstaller in transferTools -> SourceKind.TRANSFERRED
            else -> SourceKind.OUTSIDE_STORE
        }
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
