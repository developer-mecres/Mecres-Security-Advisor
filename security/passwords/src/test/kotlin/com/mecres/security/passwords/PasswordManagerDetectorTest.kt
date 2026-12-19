package com.mecres.security.passwords

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PasswordManagerDetectorTest {
    private val known = mapOf("com.x8bit.bitwarden" to "Bitwarden", "com.lastpass.lpandroid" to "LastPass")

    @Test fun `finds installed managers by package`() {
        val d = PasswordManagerDetector(known)
        assertThat(d.detect(setOf("com.x8bit.bitwarden", "com.chat"))).containsExactly("Bitwarden")
    }

    @Test fun `Google Password Manager counts when Play services and Chrome are both there`() {
        val d = PasswordManagerDetector(known)
        assertThat(d.detect(setOf("com.google.android.gms", "com.android.chrome"))).containsExactly(PasswordManagerDetector.GOOGLE)
        assertThat(d.detect(setOf("com.google.android.gms"))).isEmpty()
    }

    @Test fun `nothing found is empty`() {
        assertThat(PasswordManagerDetector(known).detect(emptySet())).isEmpty()
    }
}
