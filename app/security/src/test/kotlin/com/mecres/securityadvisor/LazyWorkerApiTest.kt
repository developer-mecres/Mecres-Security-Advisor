package com.mecres.securityadvisor

import com.google.common.truth.Truth.assertThat
import com.mecres.core.network.FeedbackRequest
import com.mecres.core.network.NonceResponse
import com.mecres.core.network.VerdictRequest
import com.mecres.core.network.VerdictResponse
import com.mecres.core.network.WorkerApi
import kotlinx.coroutines.runBlocking
import org.junit.Test

class LazyWorkerApiTest {
    private class Fake : WorkerApi {
        override suspend fun nonce() = NonceResponse("n")
        override suspend fun verdict(body: VerdictRequest) = VerdictResponse(playProtectVerdict = body.token)
        override suspend fun feedback(token: String, body: FeedbackRequest) = Unit
    }

    @Test fun `the client is built on the first call and only once`() = runBlocking<Unit> {
        var built = 0
        val api = LazyWorkerApi { built++; Fake() }
        assertThat(built).isEqualTo(0)
        assertThat(api.nonce().nonce).isEqualTo("n")
        assertThat(api.verdict(VerdictRequest("t")).playProtectVerdict).isEqualTo("t")
        assertThat(built).isEqualTo(1)
    }
}
