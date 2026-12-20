package com.mecres.core.network

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test

class WorkerApiTest {
    private val server = MockWebServer()
    private lateinit var api: WorkerApi

    @Before fun start() {
        server.start()
        api = WorkerApiFactory.create(server.url("/").toString(), NetworkClients.plain(setOf(server.hostName)))
    }
    @After fun stop() { server.close() }

    @Test fun `nonce is fetched with GET`() = runTest {
        server.enqueue(MockResponse.Builder().body("""{"nonce":"abc123"}""").build())
        assertThat(api.nonce().nonce).isEqualTo("abc123")
        val req = server.takeRequest()
        assertThat(req.method).isEqualTo("GET")
        assertThat(req.url.encodedPath).isEqualTo("/v1/integrity/nonce")
    }

    @Test fun `verdict posts only the token`() = runTest {
        server.enqueue(MockResponse.Builder().body(
            """{"playProtectVerdict":"NO_ISSUES","appRecognitionVerdict":"PLAY_RECOGNIZED","deviceRecognitionVerdict":["MEETS_DEVICE_INTEGRITY"]}""",
        ).build())
        val v = api.verdict(VerdictRequest(token = "tok"))
        assertThat(v.playProtectVerdict).isEqualTo("NO_ISSUES")
        val req = server.takeRequest()
        assertThat(req.method).isEqualTo("POST")
        assertThat(req.url.encodedPath).isEqualTo("/v1/integrity/verdict")
        assertThat(req.body!!.utf8()).isEqualTo("""{"token":"tok"}""")
    }

    @Test fun `unknown fields in a verdict are ignored`() = runTest {
        server.enqueue(MockResponse.Builder().body("""{"playProtectVerdict":"NO_DATA","extra":1}""").build())
        assertThat(api.verdict(VerdictRequest("t")).playProtectVerdict).isEqualTo("NO_DATA")
    }

    @Test fun `feedback carries category text and the integrity token header`() = runTest {
        server.enqueue(MockResponse.Builder().code(204).build())
        api.feedback("tok", FeedbackRequest(app = "security-advisor", category = "A wrong warning", text = "hi", version = "2026.12.19"))
        val req = server.takeRequest()
        assertThat(req.headers["X-Integrity-Token"]).isEqualTo("tok")
        assertThat(req.url.encodedPath).isEqualTo("/v1/feedback")
    }
}
