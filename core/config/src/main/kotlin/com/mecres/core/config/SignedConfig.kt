package com.mecres.core.config

import com.google.crypto.tink.subtle.Ed25519Verify
import java.security.GeneralSecurityException
import java.time.Duration
import java.time.Instant

/**
 * Verifies remote config files (S10): config.json + config.json.sig, Ed25519.
 * The public key is compiled into the app.
 */
class SignedConfigVerifier(publicKey: ByteArray) {
    init { require(publicKey.size == Ed25519Verify.PUBLIC_KEY_LEN) { "Ed25519 public key must be 32 bytes" } }

    private val verifier = Ed25519Verify(publicKey)

    fun verify(body: ByteArray, signature: ByteArray): Boolean = try {
        verifier.verify(signature, body)
        true
    } catch (_: GeneralSecurityException) {
        false
    } catch (_: IllegalArgumentException) {
        false
    }
}

data class CachedConfig(val body: String, val fetchedAt: Instant, val etag: String? = null)

interface ConfigCache {
    fun read(): CachedConfig?
    fun write(value: CachedConfig)
}

class InMemoryConfigCache : ConfigCache {
    private var value: CachedConfig? = null
    override fun read() = value
    override fun write(value: CachedConfig) { this.value = value }
}

enum class OfferResult { Accepted, RejectedSignature }

/** Keeps the last good copy; unsigned or invalid files are ignored. */
class SignedConfigStore(
    private val verifier: SignedConfigVerifier,
    private val cache: ConfigCache,
    private val bundled: String,
    private val maxAge: Duration = Duration.ofHours(24),
) {
    fun offer(body: ByteArray, signature: ByteArray, now: Instant, etag: String? = null): OfferResult {
        if (!verifier.verify(body, signature)) return OfferResult.RejectedSignature
        cache.write(CachedConfig(body.decodeToString(), now, etag))
        return OfferResult.Accepted
    }

    fun current(): String = cache.read()?.body ?: bundled

    fun etag(): String? = cache.read()?.etag

    fun isFetchDue(now: Instant): Boolean {
        val last = cache.read()?.fetchedAt ?: return true
        return Duration.between(last, now) >= maxAge
    }
}
