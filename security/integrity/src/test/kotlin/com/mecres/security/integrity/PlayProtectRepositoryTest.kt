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
