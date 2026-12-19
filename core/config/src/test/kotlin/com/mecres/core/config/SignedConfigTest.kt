package com.mecres.core.config

import com.google.common.truth.Truth.assertThat
import com.google.crypto.tink.subtle.Ed25519Sign
import org.junit.Test
import java.time.Duration
import java.time.Instant

class SignedConfigTest {
    private val keys = Ed25519Sign.KeyPair.newKeyPair()
    private val signer = Ed25519Sign(keys.privateKey)
    private val verifier = SignedConfigVerifier(keys.publicKey)

    private fun signed(json: String) = json.toByteArray() to signer.sign(json.toByteArray())

    @Test fun `a correctly signed file verifies`() {
        val (body, sig) = signed("""{"v":1}""")
        assertThat(verifier.verify(body, sig)).isTrue()
    }

    @Test fun `a changed byte fails`() {
        val (body, sig) = signed("""{"helpline":"1930"}""")
        val forged = """{"helpline":"1931"}""".toByteArray()
        assertThat(verifier.verify(forged, sig)).isFalse()
    }

    @Test fun `a signature from another key fails`() {
        val other = Ed25519Sign(Ed25519Sign.KeyPair.newKeyPair().privateKey)
        val body = """{"v":1}""".toByteArray()
        assertThat(verifier.verify(body, other.sign(body))).isFalse()
    }

    @Test fun `garbage signature fails without throwing`() {
        assertThat(verifier.verify("x".toByteArray(), byteArrayOf(1, 2, 3))).isFalse()
    }

    @Test fun `store keeps the last good copy when a new file is invalid`() {
        val cache = InMemoryConfigCache()
        val store = SignedConfigStore(verifier, cache, bundled = """{"v":0}""")
        val (good, goodSig) = signed("""{"v":2}""")
        assertThat(store.offer(good, goodSig, Instant.EPOCH)).isEqualTo(OfferResult.Accepted)
        assertThat(store.current()).isEqualTo("""{"v":2}""")
        assertThat(store.offer("""{"v":3}""".toByteArray(), goodSig, Instant.EPOCH)).isEqualTo(OfferResult.RejectedSignature)
        assertThat(store.current()).isEqualTo("""{"v":2}""")
    }

    @Test fun `store falls back to the bundled copy before any download`() {
        val store = SignedConfigStore(verifier, InMemoryConfigCache(), bundled = """{"v":0}""")
        assertThat(store.current()).isEqualTo("""{"v":0}""")
    }

    @Test fun `a fetch is due when the copy is older than 24 hours`() {
        val cache = InMemoryConfigCache()
        val store = SignedConfigStore(verifier, cache, bundled = "{}")
        val t0 = Instant.parse("2026-12-19T10:00:00Z")
        assertThat(store.isFetchDue(t0)).isTrue()
        val (b, s) = signed("{}")
        store.offer(b, s, t0)
        assertThat(store.isFetchDue(t0.plus(Duration.ofHours(23)))).isFalse()
        assertThat(store.isFetchDue(t0.plus(Duration.ofHours(25)))).isTrue()
    }

    @Test fun `public key must be 32 bytes`() {
        val ex = runCatching { SignedConfigVerifier(ByteArray(10)) }.exceptionOrNull()
        assertThat(ex).isInstanceOf(IllegalArgumentException::class.java)
    }
}
