package com.mecres.security.integrity

import com.google.common.truth.Truth.assertThat
import com.mecres.core.network.FeedbackRequest
import com.mecres.core.network.NonceResponse
import com.mecres.core.network.VerdictRequest
import com.mecres.core.network.VerdictResponse
import com.mecres.core.network.WorkerApi
import com.mecres.security.model.PlayProtect
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.Instant

class PlayProtectRepositoryTest {
    private class FakeApi(var verdict: String? = "NO_ISSUES") : WorkerApi {
        var verdictCalls = 0
        override suspend fun nonce() = NonceResponse("n0nce")
        override suspend fun verdict(body: VerdictRequest): VerdictResponse { verdictCalls++; return VerdictResponse(verdict, "PLAY_RECOGNIZED") }
        override suspend fun feedback(token: String, body: FeedbackRequest) = Unit
    }

    private class FakeTokens : IntegrityTokens {
        var lastHash: String? = null
        override suspend fun token(requestHash: String): String { lastHash = requestHash; return "tok" }
    }

    private class MemoryResults : IntegrityResults {
        var saved: Triple<Instant, String?, String?>? = null
        override suspend fun latest() = saved?.let { IntegrityResult(it.first, it.second) }
        override suspend fun save(at: Instant, playProtect: String?, appRecognition: String?) { saved = Triple(at, playProtect, appRecognition) }
    }

    private val t0 = Instant.parse("2026-12-19T09:40:00Z")

    @Test fun `unknown before the first check`() = runTest {
        val repo = PlayProtectRepository(FakeApi(), FakeTokens(), MemoryResults()) { t0 }
        assertThat(repo.current()).isEqualTo(PlayProtect.UNKNOWN)
    }

    @Test fun `a check stores and maps the verdict, with the nonce hashed into the request`() = runTest {
        val tokens = FakeTokens()
        val repo = PlayProtectRepository(FakeApi("POSSIBLE_RISK"), tokens, MemoryResults()) { t0 }
        assertThat(repo.refreshIfDue()).isTrue()
        assertThat(repo.current()).isEqualTo(PlayProtect.OFF)
        assertThat(tokens.lastHash).isEqualTo(PlayProtectRepository.sha256Hex("n0nce"))
    }

    @Test fun `at most once a day`() = runTest {
        val api = FakeApi()
        var now = t0
        val repo = PlayProtectRepository(api, FakeTokens(), MemoryResults()) { now }
        repo.refreshIfDue()
        now = t0.plus(Duration.ofHours(5))
        assertThat(repo.refreshIfDue()).isFalse()
        now = t0.plus(Duration.ofHours(25))
        assertThat(repo.refreshIfDue()).isTrue()
        assertThat(api.verdictCalls).isEqualTo(2)
    }

    @Test fun `no Play Integrity project configured means no check and unknown`() = runTest {
        val repo = PlayProtectRepository(FakeApi(), IntegrityTokens.Unconfigured, MemoryResults()) { t0 }
        assertThat(repo.refreshIfDue()).isFalse()
        assertThat(repo.current()).isEqualTo(PlayProtect.UNKNOWN)
    }

    @Test fun `sha256 hex`() {
        assertThat(PlayProtectRepository.sha256Hex("abc")).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }
}

/** Offline review (2026-12-21): the Play Protect check with no network, a captive portal or a stall. */
class PlayProtectOfflineTest {
    private val t0 = Instant.parse("2026-12-21T09:40:00Z")

    private class Results : IntegrityResults {
        var saved: IntegrityResult? = null
        var saves = 0
        override suspend fun latest() = saved
        override suspend fun save(at: Instant, playProtect: String?, appRecognition: String?) { saves++; saved = IntegrityResult(at, playProtect) }
    }

    private open class Api : WorkerApi {
        override suspend fun nonce() = NonceResponse("n0nce")
        override suspend fun verdict(body: VerdictRequest) = VerdictResponse("NO_ISSUES", "PLAY_RECOGNIZED")
        override suspend fun feedback(token: String, body: FeedbackRequest) = Unit
    }

    private object Tokens : IntegrityTokens { override suspend fun token(requestHash: String) = "tok" }

    private suspend fun failure(block: suspend () -> Unit): Throwable? = runCatching { block() }.exceptionOrNull()

    @Test fun `offline the check fails, saves nothing and keeps the last good verdict`() = runTest {
        val results = Results().apply { saved = IntegrityResult(t0.minus(Duration.ofDays(2)), "NO_ISSUES") }
        val offline = object : Api() { override suspend fun nonce(): NonceResponse = throw java.net.UnknownHostException("no network") }
        val repo = PlayProtectRepository(offline, Tokens, results) { t0 }
        assertThat(failure { repo.refreshIfDue() }).isInstanceOf(java.io.IOException::class.java)
        assertThat(results.saves).isEqualTo(0)
        assertThat(repo.current()).isEqualTo(PlayProtect.ON)
    }

    @Test fun `a failed check stays due, so the next try runs`() = runTest {
        var fail = true
        val api = object : Api() { override suspend fun nonce(): NonceResponse = if (fail) throw java.io.IOException("flaky") else NonceResponse("n") }
        val results = Results()
        val repo = PlayProtectRepository(api, Tokens, results) { t0 }
        assertThat(failure { repo.refreshIfDue() }).isNotNull()
        fail = false
        assertThat(repo.refreshIfDue()).isTrue()
        assertThat(results.saves).isEqualTo(1)
    }

    @Test fun `Play services offline (token fails) saves nothing`() = runTest {
        val tokens = object : IntegrityTokens { override suspend fun token(requestHash: String): String = throw IllegalStateException("NETWORK_ERROR") }
        val results = Results()
        assertThat(failure { PlayProtectRepository(Api(), tokens, results) { t0 }.refreshIfDue() }).isNotNull()
        assertThat(results.saves).isEqualTo(0)
    }

    @Test fun `a stalled Play services call times out as an IOException, not a cancel`() = runTest {
        val tokens = object : IntegrityTokens { override suspend fun token(requestHash: String): String { kotlinx.coroutines.awaitCancellation() } }
        val results = Results()
        val e = failure { PlayProtectRepository(Api(), tokens, results, Duration.ofSeconds(5)) { t0 }.refreshIfDue() }
        assertThat(e).isInstanceOf(IntegrityCheckTimedOut::class.java)
        assertThat(e).isNotInstanceOf(kotlinx.coroutines.CancellationException::class.java)
        assertThat(results.saves).isEqualTo(0)
    }

    @Test fun `an empty answer from a proxy is not saved as a check`() = runTest {
        val api = object : Api() { override suspend fun verdict(body: VerdictRequest) = VerdictResponse() }
        val results = Results()
        assertThat(failure { PlayProtectRepository(api, Tokens, results) { t0 }.refreshIfDue() }).isInstanceOf(UnexpectedWorkerResponse::class.java)
        assertThat(results.saves).isEqualTo(0)
    }

    @Test fun `a blank or oversized nonce is refused before Play services is asked`() = runTest {
        listOf("", "   ", "x".repeat(4096)).forEach { n ->
            var asked = false
            val tokens = object : IntegrityTokens { override suspend fun token(requestHash: String): String { asked = true; return "tok" } }
            val api = object : Api() { override suspend fun nonce() = NonceResponse(n) }
            assertThat(failure { PlayProtectRepository(api, tokens, Results()) { t0 }.refreshIfDue() }).isInstanceOf(UnexpectedWorkerResponse::class.java)
            assertThat(asked).isFalse()
        }
    }

    @Test fun `only Play Protect's appRecognition present still counts as a check`() = runTest {
        val api = object : Api() { override suspend fun verdict(body: VerdictRequest) = VerdictResponse(null, "PLAY_RECOGNIZED") }
        val results = Results()
        assertThat(PlayProtectRepository(api, Tokens, results) { t0 }.refreshIfDue()).isTrue()
        assertThat(results.saves).isEqualTo(1)
    }
}
