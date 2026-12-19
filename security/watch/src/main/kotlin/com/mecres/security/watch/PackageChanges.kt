package com.mecres.security.watch

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.mecres.security.risk.ChangedPackagesResult

/** getChangedPackages + boot count (section 5). */
class PackageChanges(private val context: Context) {
    fun since(sequence: Int?): ChangedPackagesResult? {
        if (sequence == null) return null
        val c = context.packageManager.getChangedPackages(sequence) ?: return null
        return ChangedPackagesResult(c.sequenceNumber, c.packageNames)
    }

    fun currentSequence(): Int = context.packageManager.getChangedPackages(0)?.sequenceNumber ?: 0

    fun bootCount(): Int? = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrNull()

}

/**
 * While the process is alive, a context-registered receiver gives instant results for installs
 * (manifest receivers don't get PACKAGE_ADDED on Android 8+).
 */
class LivePackageReceiver(private val onChanged: (String) -> Unit) : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pkg = intent.data?.schemeSpecificPart ?: return
        // An update sends REMOVED and ADDED with EXTRA_REPLACING, then REPLACED: scan once, on REPLACED.
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false) && intent.action != Intent.ACTION_PACKAGE_REPLACED) return
        onChanged(pkg)
    }

    fun register(context: Context) {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(context, this, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
