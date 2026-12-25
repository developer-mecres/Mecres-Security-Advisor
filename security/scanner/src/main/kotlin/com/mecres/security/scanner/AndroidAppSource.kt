package com.mecres.security.scanner

import android.annotation.SuppressLint
import android.app.AppOpsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.provider.Telephony
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import com.mecres.security.model.AppSnapshot
import com.mecres.security.risk.AppSource
import com.mecres.security.risk.InstallSource
import com.mecres.security.risk.NotificationListeners
import com.mecres.security.risk.PermissionMapper
import com.mecres.security.risk.SpecialAccess
import com.mecres.security.risk.SpecialAccessSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Reads installed apps (section 4). Package metadata only: never opens other apps' files.
 * What Android doesn't expose is simply not seen ("We check what Android lets us see").
 */
class AndroidAppSource(private val context: Context) : AppSource, SpecialAccessSource {
    private val pm: PackageManager = context.packageManager

    private companion object { const val MAX_LABEL = 100 }

    override suspend fun all(): List<AppSnapshot> = withContext(Dispatchers.IO) {
        val ctx = ScanContext()
        installed().map { ensureActive(); it.toSnapshot(ctx) }
    }

    override suspend fun only(packages: Collection<String>): List<AppSnapshot> = withContext(Dispatchers.IO) {
        val ctx = ScanContext()
        packages.mapNotNull { pkg -> runCatching { packageInfo(pkg) }.getOrNull()?.toSnapshot(ctx) }
    }

    /** The same two reads a scan uses, so the access watch and the scan always agree. */
    override suspend fun specialAccess(): SpecialAccess = withContext(Dispatchers.IO) {
        SpecialAccess(enabledAccessibilityPackages(), notificationListenerPackages())
    }

    fun defaultSmsPackage(): String? = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()

    private inner class ScanContext {
        val a11y: Set<String> = enabledAccessibilityPackages()
        val listeners: Set<String> = notificationListenerPackages()
    }

    @SuppressLint("QueryPermissionsNeeded")
    private fun installed(): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= 33) pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        else @Suppress("DEPRECATION") pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)

    private fun packageInfo(pkg: String): PackageInfo =
        if (Build.VERSION.SDK_INT >= 33) pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        else @Suppress("DEPRECATION") pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS)

    private fun PackageInfo.toSnapshot(ctx: ScanContext): AppSnapshot {
        val ai = applicationInfo
        val granted = requestedPermissions.orEmpty().filterIndexed { i, _ ->
            (requestedPermissionsFlags?.getOrNull(i) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0
        }.toSet()
        val requestsInstall = "android.permission.REQUEST_INSTALL_PACKAGES" in requestedPermissions.orEmpty()
        val (installer, initiating) = installSource(packageName)
        return AppSnapshot(
            packageName = packageName,
            // Capped: an app chooses its own name, and a huge one could break every database read.
            label = ai?.loadLabel(pm)?.toString()?.take(MAX_LABEL) ?: packageName,
            versionCode = if (Build.VERSION.SDK_INT >= 28) longVersionCode else @Suppress("DEPRECATION") versionCode.toLong(),
            installer = installer,
            initiatingInstaller = initiating,
            isSystem = ai != null && (ai.flags and ApplicationInfo.FLAG_SYSTEM != 0 || InstallSource.isPreloadedPath(ai.sourceDir)),
            isUpdatedSystem = ai != null && ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            firstInstall = Instant.ofEpochMilli(firstInstallTime),
            lastUpdate = Instant.ofEpochMilli(lastUpdateTime),
            flags = PermissionMapper.flags(
                granted = granted,
                accessibilityEnabled = packageName in ctx.a11y,
                notificationListener = packageName in ctx.listeners,
                canInstallUnknown = requestsInstall && ai != null && canInstallUnknown(ai),
            ),
        )
    }

    private fun installSource(pkg: String): Pair<String?, String?> = runCatching {
        if (Build.VERSION.SDK_INT >= 30) {
            val s = pm.getInstallSourceInfo(pkg)
            s.installingPackageName to s.initiatingPackageName
        } else {
            @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg) to null
        }
    }.getOrDefault(null to null)

    private fun notificationListenerPackages(): Set<String> =
        NotificationListeners.parse(Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners"))

    private fun enabledAccessibilityPackages(): Set<String> {
        val am = context.getSystemService(AccessibilityManager::class.java) ?: return emptySet()
        return am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }.toSet()
    }

    /**
     * Install unknown apps, per app (section 4). CHECK AT BUILD: works without a privileged
     * permission on API 29 to 36; if a phone refuses, the device checks screen shows it as a
     * manual check instead.
     */
    private fun canInstallUnknown(ai: ApplicationInfo): Boolean = runCatching {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        ops.unsafeCheckOpNoThrow("android:request_install_packages", ai.uid, ai.packageName) == AppOpsManager.MODE_ALLOWED
    }.getOrDefault(false)
}
