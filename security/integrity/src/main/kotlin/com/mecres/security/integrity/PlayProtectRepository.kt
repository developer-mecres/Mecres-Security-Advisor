package com.mecres.security.integrity

import com.mecres.core.network.VerdictRequest
import com.mecres.core.network.WorkerApi
import com.mecres.security.model.PlayProtect
import com.mecres.security.risk.PlayProtectSource
import com.mecres.security.risk.PlayProtectVerdicts
import com.mecres.security.risk.Schedules
import java.security.MessageDigest
import java.time.Instant

/** Play Integrity Standard token for a request hash. */
interface IntegrityTokens {
    /** Throws if no token can be had; returns the opaque token for the Worker. */
    suspend fun token(requestHash: String): String

    /** No cloud project number in this build (CHECK AT BUILD: Play Console). */
    object Unconfigured : IntegrityTokens {
        override suspend fun token(requestHash: String): String = throw IllegalStateException("Play Integrity not configured")
    }
}

data class IntegrityResult(val checkedAt: Instant, val playProtect: String?)

interface IntegrityResults {
    suspend fun latest(): IntegrityResult?
    suspend fun save(at: Instant, playProtect: String?, appRecognition: String?)
}

/**
 * Play Protect check (section 7): nonce from the Worker, requestHash = SHA-256(nonce), token to
 * the Worker, which decodes it and returns only the verdicts. At most once a day.
 * The only data that leaves the phone for this is the token (privacy promise exception 1).
 */
class PlayProtectRepository(
    private val api: WorkerApi,
    private val tokens: IntegrityTokens,
    private val results: IntegrityResults,
    private val now: () -> Instant,
) : PlayProtectSource {

    override suspend fun current(): PlayProtect = PlayProtectVerdicts.map(results.latest()?.playProtect)

    /** Returns true if a check ran. */
    suspend fun refreshIfDue(): Boolean {
        if (tokens === IntegrityTokens.Unconfigured) return false
        if (!Schedules.integrityCheckDue(results.latest()?.checkedAt, now())) return false
        val nonce = api.nonce().nonce
        val token = tokens.token(sha256Hex(nonce))
        val v = api.verdict(VerdictRequest(token))
        results.save(now(), v.playProtectVerdict, v.appRecognitionVerdict)
        return true
    }

    companion object {
        fun sha256Hex(s: String): String = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
