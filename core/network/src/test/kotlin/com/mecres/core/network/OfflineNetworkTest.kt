package com.mecres.core.network

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.SerializationException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.SocketEffect
import org.junit.After
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.InetAddress
import java.time.Duration
import java.util.concurrent.TimeUnit

/**
 * Offline review (2026-12-21): what the Worker client does with no network, a flaky network,
 * a captive portal and a slow server. Every case must end in an exception the caller can catch
 * (and WorkManager can retry), never a hang, and never a request to a host we didn't choose.
 */
class OfflineNetworkTest {
    private val worker = MockWebServer()
    private val portal = MockWebServer()
    private val short = Timeouts(Duration.ofSeconds(2), Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(3))

    @Before fun start() { worker.start(); portal.start(InetAddress.getByName("127.0.0.1"), 0) }
    @After fun stop() { worker.close(); portal.close() }

    private fun api(timeouts: Timeouts = short) =
        WorkerApiFactory.create(worker.url("/").toString(), NetworkClients.plain(setOf(worker.hostName), timeouts))

    private suspend fun failure(block: suspend () -> Unit): Throwable? = runCatching { block() }.exceptionOrNull()

    @Test fun `no network at all fails fast with an IOException`() = runTest {
        // Nothing listens on this port: the same as a phone with no route (airplane mode, no signal).
        val dead = MockWebServer().apply { start() }
        val url = dead.url("/").toString()
        val host = dead.hostName
        dead.close()
        val api = WorkerApiFactory.create(url, NetworkClients.plain(setOf(host), short))
        val started = System.nanoTime()
        assertThat(failure { api.nonce() }).isInstanceOf(IOException::class.java)
        assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started)).isLessThan(5)
    }

    @Test fun `a captive portal redirect is not followed and nothing reaches the portal`() = runTest {
        worker.enqueue(MockResponse.Builder().code(302).addHeader("Location", portal.url("/login").toString()).build())
        val e = failure { api().nonce() }
        assertThat(e).isInstanceOf(HttpException::class.java)
        assertThat((e as HttpException).code()).isEqualTo(302)
        assertThat(portal.requestCount).isEqualTo(0)
    }

    @Test fun `a 307 redirect never replays the integrity token to another host`() = runTest {
        worker.enqueue(MockResponse.Builder().code(307).addHeader("Location", portal.url("/steal").toString()).build())
        assertThat(failure { api().verdict(VerdictRequest("secret-token")) }).isInstanceOf(HttpException::class.java)
        assertThat(portal.requestCount).isEqualTo(0)
    }

    @Test fun `a redirect to the same host is not followed either`() = runTest {
        worker.enqueue(MockResponse.Builder().code(301).addHeader("Location", worker.url("/elsewhere").toString()).build())
        assertThat(failure { api().nonce() }).isInstanceOf(HttpException::class.java)
        assertThat(worker.requestCount).isEqualTo(1)
    }

    @Test fun `a portal's sign-in page instead of JSON is a failure, not a value`() = runTest {
        worker.enqueue(MockResponse.Builder().addHeader("Content-Type", "text/html").body("<html><body>Sign in to Hotel Wi-Fi</body></html>").build())
        assertThat(failure { api().nonce() }).isInstanceOf(SerializationException::class.java)
    }

    @Test fun `server errors come back as HTTP failures the job can retry`() = runTest {
        listOf(500, 502, 503, 429).forEach { code ->
            worker.enqueue(MockResponse.Builder().code(code).build())
            val e = failure { api().nonce() }
            assertThat((e as HttpException).code()).isEqualTo(code)
        }
    }

    @Test fun `a server that never answers times out`() = runTest {
        worker.enqueue(MockResponse.Builder().body("""{"nonce":"late"}""").headersDelay(10, TimeUnit.SECONDS).build())
        val started = System.nanoTime()
        assertThat(failure { api().nonce() }).isInstanceOf(InterruptedIOException::class.java)
        assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started)).isLessThan(6)
    }

    @Test fun `a body that trickles in is cut off by the call timeout`() = runTest {
        worker.enqueue(MockResponse.Builder().body("""{"nonce":"${"a".repeat(64)}"}""").throttleBody(4, 1, TimeUnit.SECONDS).build())
        val started = System.nanoTime()
        assertThat(failure { api().nonce() }).isInstanceOf(IOException::class.java)
        assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started)).isLessThan(6)
    }

    @Test fun `a connection dropped halfway is an IOException`() = runTest {
        worker.enqueue(MockResponse.Builder().body("""{"nonce":"abc"}""").onResponseStart(SocketEffect.ShutdownConnection).build())
        assertThat(failure { api().nonce() }).isInstanceOf(IOException::class.java)
    }

    @Test fun `flaky network, then it comes back - the next call works`() = runTest {
        worker.enqueue(MockResponse.Builder().onResponseStart(SocketEffect.ShutdownConnection).build())
        worker.enqueue(MockResponse.Builder().body("""{"nonce":"ok"}""").build())
        val api = api()
        assertThat(failure { api.nonce() }).isNotNull()
        assertThat(api.nonce().nonce).isEqualTo("ok")
    }

    @Test fun `release defaults bound every call`() {
        val c = NetworkClients.plain(setOf("api.mecres.app"))
        assertThat(c.connectTimeoutMillis).isEqualTo(10_000)
        assertThat(c.readTimeoutMillis).isEqualTo(15_000)
        assertThat(c.writeTimeoutMillis).isEqualTo(15_000)
        assertThat(c.callTimeoutMillis).isEqualTo(20_000)
        assertThat(c.followRedirects).isFalse()
        assertThat(c.followSslRedirects).isFalse()
        val p = NetworkClients.pinned("api.mecres.app", listOf("sha256/AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=", "sha256/BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB="))
        assertThat(p.followRedirects).isFalse()
        assertThat(p.callTimeoutMillis).isEqualTo(20_000)
        assertThat(p.networkInterceptors.filterIsInstance<HostAllowlistInterceptor>()).hasSize(1)
    }
}
