package com.mecres.security.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SecurityConfigTest {
    @Test fun `bundled defaults trust Play and Galaxy Store`() {
        val c = SecurityConfig.Defaults
        assertThat(c.trustedStores).containsAtLeast("com.android.vending", "com.sec.android.app.samsungapps")
    }

    @Test fun `link check stays off`() {
        assertThat(SecurityConfig.Defaults.linkCheckEnabled).isFalse()
        val parsed = SecurityConfig.parse("""{"link_check_enabled": true}""")
        assertThat(parsed.linkCheckEnabled).isFalse()
    }

    @Test fun `parses lists and keeps defaults for missing keys`() {
        val c = SecurityConfig.parse(
            """{"trusted_stores":["com.android.vending"],"antivirus_packages":["com.bitdefender.security"],"unknown_key":5}""",
        )
        assertThat(c.trustedStores).containsExactly("com.android.vending")
        assertThat(c.antivirusPackages).containsExactly("com.bitdefender.security")
        assertThat(c.passwordManagerPackages).isEqualTo(SecurityConfig.Defaults.passwordManagerPackages)
    }

    @Test fun `bad json falls back to defaults`() {
        assertThat(SecurityConfig.parse("not json")).isEqualTo(SecurityConfig.Defaults)
    }

    @Test fun `odd permission hints parse`() {
        val c = SecurityConfig.parse("""{"odd_permission_hints":[{"keywords":["torch"],"unexpected":["MIC","LOC"]}]}""")
        assertThat(c.oddPermissionHints.single().keywords).containsExactly("torch")
        assertThat(c.oddPermissionHints.single().unexpected).containsExactly(PermFlag.MIC, PermFlag.LOC)
    }

    @Test fun `default password managers include the ones Arif listed`() {
        val names = SecurityConfig.Defaults.passwordManagerPackages.values
        assertThat(names).containsAtLeast("Bitwarden", "Dashlane", "LastPass")
    }
}
