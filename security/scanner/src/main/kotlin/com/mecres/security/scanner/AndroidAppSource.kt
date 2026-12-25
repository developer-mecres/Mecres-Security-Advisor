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
import com.mecres.security.risk.AppLabels
import com.mecres.security.risk.AppSource
import com.mecres.security.risk.FailureReporter
import com.mecres.security.risk.InstallSource
import com.mecres.security.risk.NotificationListeners
import com.mecres.security.risk.PermissionMapper
import com.mecres.security.risk.SpecialAccess
import com.mecres.security.risk.SpecialAccessSource
import com.mecres.security.risk.reportSafely
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Reads installed apps (section 4). Package metadata only: never opens other apps' files.
 * What Android doesn't expose is simply not seen ("We check what Android lets us see").
 */
class AndroidAppSource(private val context: Context, private val failures: FailureReporter = FailureReporter.None) : AppSource, SpecialAccessSource {
    private val pm: PackageManager = context.packageManager

    /** Opening another app's resources for its name is the slowest part of a scan. */
    private val labels = LabelCache()

    override suspend fun all(): List<AppSnapshot> = withContext(Dispatchers.IO) {
        val ctx = ScanContext()
        installed().map { ensureActive(); it.toSnapshot(ctx) }.also { apps -> labels.keepOnly(apps.mapTo(HashSet()) { it.packageName }) }
    }

    override suspend fun only(packages: Collection<String>): List<AppSnapshot> = withContext(Dispatchers.IO) {
        val ctx = ScanContext()
        packages.mapNotNull { pkg -> packageInfoOrNull(pkg)?.toSnapshot(ctx) }
    }

    /** The same two reads a scan uses, so the access watch and the scan always agree. */
    override suspend fun specialAccess(): SpecialAccess = withContext(Dispatchers.IO) {
        SpecialAccess(enabledAccessibilityPackages(), notificationListenerPackages())
    }

    fun defaultSmsPackage(): String? = runCatching { Telephony.Sms.getDefaultSmsPackage(context) }.getOrNull()

    private inner class ScanContext {
        val language: String = context.resources.configuration.locales.toLanguageTags()
        val a11y: Set<String> = enabledAccessibilityPackages()
        val listeners: Set<String> = notificationListenerPackages()
        private val verified = HashMap<String, Boolean>()

        /** A handful of installers cover every app, so each is looked up once per scan. */
        fun isVerifiedInstaller(pkg: String): Boolean = verified.getOrPut(pkg) { verifyInstaller(pkg) }
    }

    @SuppressLint("QueryPermissionsNeeded")
    private fun installed(): List<PackageInfo> =
        if (Build.VERSION.SDK_INT >= 33) pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        else @Suppress("DEPRECATION") pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)

    /**
     * Null only when the app is really gone. Any other failure is thrown, so the scan is retried:
     * taking it for "uninstalled" would mark the app's findings as fixed.
     */
    private fun packageInfoOrNull(pkg: String): PackageInfo? = try {
        packageInfo(pkg)
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    /** One app with a broken name must not stop the whole scan: it is listed by its package name. */
    private fun readLabel(ai: ApplicationInfo?, pkg: String): String =
        AppLabels.clean(runCatching { ai?.loadLabel(pm) }.onFailure { failures.reportSafely("read-label", it) }.getOrNull(), pkg)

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
            label = labels.get(packageName, lastUpdateTime, ctx.language) { readLabel(ai, packageName) },
            versionCode = if (Build.VERSION.SDK_INT >= 28) longVersionCode else @Suppress("DEPRECATION") versionCode.toLong(),
            installer = installer,
            initiatingInstaller = initiating,
            isSystem = ai != null && isPreinstalled(ai),
            isUpdatedSystem = ai != null && ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0,
            firstInstall = Instant.ofEpochMilli(firstInstallTime),
            lastUpdate = Instant.ofEpochMilli(lastUpdateTime),
            flags = PermissionMapper.flags(
                granted = granted,
                accessibilityEnabled = packageName in ctx.a11y,
                notificationListener = packageName in ctx.listeners,
                canInstallUnknown = requestsInstall && ai != null && canInstallUnknown(ai),
            ),
            sourceVerified = listOfNotNull(installer, initiating).all(ctx::isVerifiedInstaller),
        )
    }

    private fun isPreinstalled(ai: ApplicationInfo): Boolean =
        ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0 || InstallSource.isPreloadedPath(ai.sourceDir)

    /**
     * Whether an installer is really what its name says: it came with the phone, or the phone's own
     * Play Store installed it (some makers' "copy my phone" tools do). Its package name proves
     * nothing, because an installed app can use the name of a store this phone doesn't have.
     */
    private fun verifyInstaller(pkg: String): Boolean {
        val ai = applicationInfo(pkg) ?: return false
        if (isPreinstalled(ai)) return true
        val (installer, initiating) = installSource(pkg)
        val fromPlay = installer == InstallSource.PLAY && (initiating == null || initiating == InstallSource.PLAY)
        return fromPlay && applicationInfo(InstallSource.PLAY)?.let(::isPreinstalled) == true
    }

    /** Also finds a system app the user removed for themselves; the apps it installed are still genuine. */
    private fun applicationInfo(pkg: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= 33) pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong()))
        else @Suppress("DEPRECATION") pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
    } catch (_: PackageManager.NameNotFoundException) {
        null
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

/**
 * App names read earlier in this process, reused while the app isn't updated and the phone's
 * language stays the same. In memory only, one entry per installed app. Safe from any thread.
 */
internal class LabelCache {
    private data class Entry(val lastUpdate: Long, val language: String, val label: String)

    private val entries = ConcurrentHashMap<String, Entry>()

    fun get(pkg: String, lastUpdate: Long, language: String, load: () -> String): String {
        entries[pkg]?.takeIf { it.lastUpdate == lastUpdate && it.language == language }?.let { return it.label }
        return load().also { entries[pkg] = Entry(lastUpdate, language, it) }
    }

    /** After a full read: forget apps that are gone. */
    fun keepOnly(packages: Set<String>) { entries.keys.retainAll(packages) }
}
