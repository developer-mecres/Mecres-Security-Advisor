package com.mecres.security.integrity

import com.mecres.core.network.VerdictRequest
import com.mecres.core.network.VerdictResponse
import com.mecres.core.network.WorkerApi
import com.mecres.security.model.PlayProtect
import com.mecres.security.risk.PlayProtectSource
import com.mecres.security.risk.PlayProtectVerdicts
import com.mecres.security.risk.Schedules
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant

/** Play Integrity Standard token for a request hash. */
interface IntegrityTokens {
    /** Throws if no token can be had; returns the opaque token for the Worker. */
    suspend fun token(requestHash: String): String

    /** No cloud project number in this build (CHECK AT BUILD: Play Console). */
    object Unconfigured : IntegrityTokens {
        override suspend fun token(requestHash: String): String = error("Play Integrity not configured")
    }
}

/** The check took too long (Play services or the network stalled). An IOException, so jobs retry it. */
class IntegrityCheckTimedOut : IOException("Play Protect check timed out")

/** Something other than our Worker answered (a captive portal, a proxy): nothing is saved. */
class UnexpectedWorkerResponse(what: String) : IOException("Unexpected Worker response: $what")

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
    private val timeout: Duration = DEFAULT_TIMEOUT,
    private val now: () -> Instant,
) : PlayProtectSource {

    override suspend fun current(): PlayProtect = PlayProtectVerdicts.map(results.latest()?.playProtect)

    /**
     * Returns true if a check ran. Offline, on a captive portal or on a timeout it throws an
     * IOException and saves nothing, so the last good verdict stays on screen and the job retries.
     * A timeout is not a CancellationException here: WorkManager must see a failure, not a cancel.
     */
    suspend fun refreshIfDue(): Boolean {
        if (tokens === IntegrityTokens.Unconfigured) return false
        if (!Schedules.integrityCheckDue(results.latest()?.checkedAt, now())) return false
        val v = withTimeoutOrNull(timeout.toMillis()) {
            val nonce = checkedNonce(api.nonce().nonce)
            val token = tokens.token(sha256Hex(nonce))
            checkedVerdict(api.verdict(VerdictRequest(token)))
        } ?: throw IntegrityCheckTimedOut()
        results.save(now(), v.playProtectVerdict, v.appRecognitionVerdict)
        return true
    }

    private fun checkedNonce(n: String): String {
        if (n.isBlank() || n.length > MAX_NONCE) throw UnexpectedWorkerResponse("nonce")
        return n
    }

    /** An empty object (a proxy's "{}") would otherwise be saved as a check and block the next one for a day. */
    private fun checkedVerdict(v: VerdictResponse): VerdictResponse {
        if (v.playProtectVerdict == null && v.appRecognitionVerdict == null) throw UnexpectedWorkerResponse("verdict")
        return v
    }

    companion object {
        val DEFAULT_TIMEOUT: Duration = Duration.ofSeconds(45)
        private const val MAX_NONCE = 512

        fun sha256Hex(s: String): String = MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
    }
}
