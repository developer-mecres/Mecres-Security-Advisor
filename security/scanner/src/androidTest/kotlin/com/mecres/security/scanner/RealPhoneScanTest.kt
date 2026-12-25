package com.mecres.security.scanner

import android.content.pm.PackageManager
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.SecurityConfig
import com.mecres.security.risk.InstallSource
import com.mecres.security.risk.SourceKind
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.system.measureTimeMillis

/**
 * Runs on an emulator or a real phone. Only counts are logged (tag MecresScanTest), never app
 * names, and nothing leaves the device.
 */
@RunWith(AndroidJUnit4::class)
class RealPhoneScanTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidAppSource(context)
    private val stores = SecurityConfig.Defaults.trustedStores

    private fun apps(): List<AppSnapshot> = runBlocking { source.all() }

    private fun kind(app: AppSnapshot) = InstallSource.describe(app, stores)

    @Test fun reads_the_installed_apps() {
        val apps = apps()
        assertThat(apps.map { it.packageName }).containsAtLeast("android", context.packageName)
        assertThat(apps.map { it.packageName }).containsNoDuplicates()
    }

    @Test fun apps_from_a_store_are_never_reported_as_outside_a_store() {
        val wrong = apps().filter { it.sourceVerified && (it.installer in stores) && kind(it) == SourceKind.OUTSIDE_STORE }
        assertThat(wrong).isEmpty()
    }

    @Test fun apps_shipped_with_the_phone_are_never_reported_as_outside_a_store() {
        val pm = context.packageManager
        val preloaded = apps().filter {
            val dir = pm.getApplicationInfo(it.packageName, 0).sourceDir
            InstallSource.isPreloadedPath(dir)
        }
        assertThat(preloaded).isNotEmpty()
        assertWithMessage("preloaded apps flagged").that(preloaded.filter { kind(it) != SourceKind.PREINSTALLED }).isEmpty()
    }

    @Test fun logs_how_many_apps_fall_in_each_source() {
        val counts = apps().groupingBy { kind(it) }.eachCount()
        Log.i(TAG, "sources=$counts")
        assertThat(counts[SourceKind.PREINSTALLED] ?: 0).isGreaterThan(0)
    }

    @Test fun asking_for_some_apps_returns_only_those() = runBlocking<Unit> {
        val got = source.only(listOf(context.packageName, "com.example.not.installed"))
        assertThat(got.map { it.packageName }).containsExactly(context.packageName)
    }

    @Test fun a_full_read_is_quick() {
        val ms = measureTimeMillis { apps() }
        Log.i(TAG, "full read ms=$ms")
        assertThat(ms).isLessThan(FULL_READ_LIMIT_MS)
    }

    @Test fun granted_flags_agree_with_android() {
        val pm = context.packageManager
        apps().filter { com.mecres.security.model.PermFlag.CAM in it.flags }.forEach {
            assertThat(pm.checkPermission("android.permission.CAMERA", it.packageName)).isEqualTo(PackageManager.PERMISSION_GRANTED)
        }
    }

    private companion object {
        const val TAG = "MecresScanTest"
        const val FULL_READ_LIMIT_MS = 15_000L
    }
}
