package com.mecres.security.model

import java.time.Instant

/** What a scan reads about one installed app. Metadata only; scans never open other apps' files. */
data class AppSnapshot(
    val packageName: String,
    val label: String,
    val versionCode: Long,
    /** installingPackageName (API 30+) or getInstallerPackageName (API 29). */
    val installer: String?,
    /** initiatingPackageName (API 30+); null on API 29. */
    val initiatingInstaller: String?,
    val isSystem: Boolean,
    val isUpdatedSystem: Boolean,
    val firstInstall: Instant,
    val lastUpdate: Instant,
    val flags: PermFlags,
    val userTrusted: Boolean = false,
    /**
     * False when an app named as the installer is not one Android vouches for (part of the system,
     * or from the Play Store). Any app can take a store's package name, so the name alone proves nothing.
     */
    val sourceVerified: Boolean = true,
)
