package com.mecres.security.alerts

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.mecres.security.risk.FixAction

/**
 * Deep links to the exact settings page for each fix (section 6). CHECK AT BUILD on Pixel,
 * Samsung, Xiaomi and OnePlus that each one opens the right page (docs/manual-device-checklist.md).
 */
object FixIntents {
    fun forAction(context: Context, action: FixAction, pkg: String?): Intent? = when (action) {
        FixAction.UNINSTALL -> pkg?.let { Intent(Intent.ACTION_DELETE, Uri.parse("package:$it")) }
        FixAction.ACCESSIBILITY_SETTINGS -> Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        FixAction.NOTIFICATION_ACCESS_SETTINGS -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        FixAction.APP_DETAILS -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${pkg ?: context.packageName}"))
        FixAction.UNKNOWN_SOURCES_FOR_APP -> if (pkg != null) Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$pkg"))
        else Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
        FixAction.DEVELOPER_OPTIONS -> Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        FixAction.SECURITY_SETTINGS -> Intent(Settings.ACTION_SECURITY_SETTINGS)
        // No public constant; works on Pixel and most phones. CHECK AT BUILD; falls back to Settings.
        FixAction.SYSTEM_UPDATE -> Intent("android.settings.SYSTEM_UPDATE_SETTINGS")
        FixAction.PLAY_PROTECT -> Intent("com.google.android.gms.settings.VERIFY_APPS_SETTINGS")
        FixAction.WIFI_SETTINGS -> Intent(Settings.ACTION_WIFI_SETTINGS)
        FixAction.SAFETY_HELP -> null
    }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun fallback(): Intent = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /**
     * Unrestricted background (section 4): Android 12+ opens the app's own App info page
     * ("Tap Battery, then Unrestricted"); 10 and 11 open the battery optimisation list.
     * Never REQUEST_IGNORE_BATTERY_OPTIMIZATIONS (Play allows it for few apps).
     */
    fun battery(context: Context, sdk: Int = Build.VERSION.SDK_INT): Intent =
        if (sdk >= 31) Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
        else Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    /** CHECK AT BUILD: screen name on current HyperOS versions. */
    fun xiaomiAutostart(): Intent = Intent().setComponent(
        ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
    )

    /** "Home screen shortcuts" ("Create desktop shortcuts"). CHECK AT BUILD on HyperOS. */
    fun xiaomiPermissionEditor(context: Context): Intent =
        Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", context.packageName)

    fun appDetails(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))

    fun overlayPermission(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    /** External browser (dark-web check): no WebView, ever. */
    fun browser(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)

    /** ACTION_DIAL only fills the number; the app never places a call (section 9). */
    fun dial(telUri: String): Intent = Intent(Intent.ACTION_DIAL, Uri.parse(telUri))

    fun playProtect(): Intent = Intent("com.google.android.gms.settings.VERIFY_APPS_SETTINGS")

    fun playStore(pkg: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))

    /**
     * Opens a web page in the user's browser. Offline the browser shows its own "no internet"
     * page, which is the right answer. With no browser at all this returns false, so the screen
     * can say so, instead of [launch]'s fallback to Settings, which made no sense for a web link
     * (offline review, 2026-12-21).
     */
    fun launchBrowser(context: Context, url: String): Boolean = try {
        context.startActivity(browser(url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: android.content.ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    /**
     * Settings and uninstall requests must be answered by the phone itself, never by an installed
     * app that claims the same action. Returns the intent aimed at the system's screen, the intent
     * unchanged when the rule does not apply or nothing is listed, and null when only other apps
     * claim it.
     */
    fun systemOnly(context: Context, intent: Intent): Intent? {
        val action = intent.action
        val protected = intent.component == null && action != null &&
            (action == Intent.ACTION_DELETE || SYSTEM_ACTION_PREFIXES.any { action.startsWith(it) })
        if (!protected) return intent
        val found = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        if (found.isEmpty()) return intent
        val system = found.mapNotNull { it.activityInfo }
            .firstOrNull { (it.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM != 0 } ?: return null
        return Intent(intent).setClassName(system.packageName, system.name)
    }

    private val SYSTEM_ACTION_PREFIXES = listOf("android.settings.", "com.google.android.gms.settings.", "miui.")

    /** Starts an intent, falling back to the main Settings page if the phone lacks it. */
    fun launch(context: Context, intent: Intent?): Boolean {
        val i = intent ?: return false
        return try {
            val target = systemOnly(context, i) ?: return runCatching { context.startActivity(fallback()) }.isSuccess
            context.startActivity(target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: android.content.ActivityNotFoundException) {
            runCatching { context.startActivity(fallback()) }.isSuccess
        } catch (_: SecurityException) {
            runCatching { context.startActivity(fallback()) }.isSuccess
        }
    }
}
