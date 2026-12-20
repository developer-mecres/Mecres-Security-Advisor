package com.mecres.core.network

import com.google.common.truth.Truth.assertThat
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.After
import org.junit.Before
import org.junit.Test

class HostAllowlistTest {
    private val server = MockWebServer()

    @Before fun start() { server.start() }
    @After fun stop() { server.close() }

    @Test fun `requests to an allowed host go through`() {
        server.enqueue(MockResponse.Builder().body("ok").build())
        val client = OkHttpClient.Builder().addInterceptor(HostAllowlistInterceptor(setOf(server.hostName))).build()
        val res = client.newCall(Request.Builder().url(server.url("/v1/integrity/nonce")).build()).execute()
        assertThat(res.body.string()).isEqualTo("ok")
    }

    @Test fun `requests to any other host are refused before they leave the phone`() {
        val client = OkHttpClient.Builder().addInterceptor(HostAllowlistInterceptor(setOf("api.example.invalid"))).build()
        val ex = runCatching {
            client.newCall(Request.Builder().url(server.url("/leak")).build()).execute()
        }.exceptionOrNull()
        assertThat(ex).isInstanceOf(UnexpectedHostException::class.java)
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test fun `subdomains are not allowed unless listed`() {
        val i = HostAllowlistInterceptor(setOf("api.mecres.app"))
        assertThat(i.isAllowed("api.mecres.app")).isTrue()
        assertThat(i.isAllowed("evil.api.mecres.app")).isFalse()
        assertThat(i.isAllowed("api.mecres.app.evil.com")).isFalse()
    }
}
