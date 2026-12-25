package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstallSourceTest {
    private val trusted = setOf("com.android.vending", "com.sec.android.app.samsungapps")

    @Test fun `Play Store and Galaxy Store are trusted`() {
        assertThat(InstallSource.isSideloaded(app("a", installer = "com.android.vending"), trusted)).isFalse()
        assertThat(InstallSource.isSideloaded(app("a", installer = "com.sec.android.app.samsungapps"), trusted)).isFalse()
    }

    @Test fun `a store name that Android doesn't vouch for is not trusted`() {
        val a = app("a", installer = "com.sec.android.app.samsungapps").copy(sourceVerified = false)
        assertThat(InstallSource.describe(a, trusted)).isEqualTo(SourceKind.OUTSIDE_STORE)
        val moved = app("b", installer = null, initiating = "com.miui.huanji").copy(sourceVerified = false)
        assertThat(InstallSource.describe(moved, trusted)).isEqualTo(SourceKind.OUTSIDE_STORE)
        assertThat(InstallSource.describe(app("c", system = true).copy(sourceVerified = false), trusted)).isEqualTo(SourceKind.PREINSTALLED)
    }

    @Test fun `browser download through the package installer is sideloaded`() {
        val a = app("com.quickloan.pro", installer = "com.google.android.packageinstaller", initiating = "com.android.chrome")
        assertThat(InstallSource.isSideloaded(a, trusted)).isTrue()
    }

    @Test fun `no installer at all (adb) is sideloaded`() {
        assertThat(InstallSource.isSideloaded(app("a", installer = null, initiating = null), trusted)).isTrue()
    }

    @Test fun `preinstalled apps are never sideloaded`() {
        assertThat(InstallSource.isSideloaded(app("a", installer = null, system = true), trusted)).isFalse()
        assertThat(InstallSource.isSideloaded(app("a", installer = null, updatedSystem = true), trusted)).isFalse()
    }

    @Test fun `trusted store that only initiated counts as trusted`() {
        val a = app("a", installer = "com.google.android.packageinstaller", initiating = "com.android.vending")
        assertThat(InstallSource.isSideloaded(a, trusted)).isFalse()
    }

    @Test fun `source text for the app page`() {
        assertThat(InstallSource.describe(app("a"), trusted)).isEqualTo(SourceKind.PLAY_STORE)
        assertThat(InstallSource.describe(app("a", installer = "com.sec.android.app.samsungapps"), trusted)).isEqualTo(SourceKind.OTHER_TRUSTED_STORE)
        assertThat(InstallSource.describe(app("a", installer = null, system = true), trusted)).isEqualTo(SourceKind.PREINSTALLED)
        assertThat(InstallSource.describe(app("a", installer = null), trusted)).isEqualTo(SourceKind.OUTSIDE_STORE)
    }

    @Test fun `maker stores are trusted by default`() {
        val stores = com.mecres.security.model.SecurityConfig.Defaults.trustedStores
        listOf("com.xiaomi.mipicks", "com.xiaomi.discover", "com.heytap.market", "com.vivo.appstore", "com.facebook.system")
            .forEach { assertThat(InstallSource.isSideloaded(app("a", installer = it), stores)).isFalse() }
    }

    @Test fun `apps copied from an old phone are of unknown source, not sideloaded`() {
        val moved = app("com.hdfcbank.android.now", installer = null, initiating = "com.miui.huanji")
        assertThat(InstallSource.describe(moved, trusted)).isEqualTo(SourceKind.TRANSFERRED)
        assertThat(InstallSource.isSideloaded(moved, trusted)).isFalse()
    }

    @Test fun `an APK opened by hand stays sideloaded even if a transfer tool started it`() {
        val a = app("a", installer = "com.google.android.packageinstaller", initiating = "com.miui.huanji")
        assertThat(InstallSource.isSideloaded(a, trusted)).isTrue()
    }

    @Test fun `maker preloads outside data are preinstalled`() {
        assertThat(InstallSource.isPreloadedPath("/product/data-app/Calculator/Calculator.apk")).isTrue()
        assertThat(InstallSource.isPreloadedPath("/data/app/~~x/com.a/base.apk")).isFalse()
        assertThat(InstallSource.isPreloadedPath("/mnt/expand/id/app/base.apk")).isFalse()
        assertThat(InstallSource.isPreloadedPath(null)).isFalse()
    }
}
