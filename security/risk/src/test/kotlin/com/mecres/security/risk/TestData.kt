package com.mecres.security.risk

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import java.time.Instant

internal val T0: Instant = Instant.parse("2026-12-19T09:40:00Z")

internal fun app(
    pkg: String,
    installer: String? = "com.android.vending",
    system: Boolean = false,
    updatedSystem: Boolean = false,
    flags: Set<PermFlag> = emptySet(),
    label: String = pkg.substringAfterLast('.'),
    trusted: Boolean = false,
    initiating: String? = installer,
) = AppSnapshot(
    packageName = pkg,
    label = label,
    versionCode = 1,
    installer = installer,
    initiatingInstaller = initiating,
    isSystem = system,
    isUpdatedSystem = updatedSystem,
    firstInstall = T0,
    lastUpdate = T0,
    flags = PermFlags.of(flags),
    userTrusted = trusted,
)
