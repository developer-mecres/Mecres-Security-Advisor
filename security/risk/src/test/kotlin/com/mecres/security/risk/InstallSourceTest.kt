package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class InstallSourceTest {
    private val trusted = setOf("com.android.vending", "com.sec.android.app.samsungapps")

    @Test fun `Play Store and Galaxy Store are trusted`() {
        assertThat(InstallSource.isSideloaded(app("a", installer = "com.android.vending"), trusted)).isFalse()
        assertThat(InstallSource.isSideloaded(app("a", installer = "com.sec.android.app.samsungapps"), trusted)).isFalse()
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
}
