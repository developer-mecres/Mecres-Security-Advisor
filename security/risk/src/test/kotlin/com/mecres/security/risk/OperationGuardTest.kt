package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.FindingType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class OperationGuardTest {
    private val hung = mutableListOf<String>()
    private val guard = OperationGuard(onHang = { hung += it })

    /** Blocks its thread and ignores cancellation, like a system call that never returns. */
    private suspend fun stuck(release: CountDownLatch) = guard.run("call", 50.milliseconds) { release.await() }

    @Test fun `a quick step returns its value and its errors`() = runBlocking {
        assertThat(guard.run("call", 5.seconds) { 7 }).isEqualTo(7)
        val failure = runCatching { guard.run("call", 5.seconds) { error("boom") } }.exceptionOrNull()
        assertThat(failure).hasMessageThat().isEqualTo("boom")
        assertThat(hung).isEmpty()
    }

    @Test fun `a stuck step is reported and the caller moves on`() = runBlocking {
        val release = CountDownLatch(1)
        assertThat(runCatching { stuck(release) }.exceptionOrNull()).isInstanceOf(OperationHung::class.java)
        assertThat(hung).containsExactly("call")
        release.countDown()
    }

    @Test fun `no more threads are spent once two steps are stuck`() = runBlocking {
        val release = CountDownLatch(1)
        repeat(3) { runCatching { stuck(release) } }
        assertThat(hung).hasSize(2)
        release.countDown()
    }

    @Test fun `callers during a run share it, and the next caller starts a new one`() = runBlocking {
        val runs = AtomicInteger()
        val gate = CompletableDeferred<Unit>()
        val flight = SingleFlight(CoroutineScope(Dispatchers.Default)) { runs.incrementAndGet().also { gate.await() } }
        val first = async { flight.run() }
        val second = async { flight.run() }
        kotlinx.coroutines.delay(100)
        gate.complete(Unit)
        assertThat(listOf(first.await(), second.await())).containsExactly(1, 1)
        assertThat(flight.run()).isEqualTo(2)
    }

    @Test fun `an owed alert survives being written out and read back`() {
        val alert = PendingAlert(FindingType.SIDELOADED, "com.quickloan.pro", firstScan = false)
        assertThat(PendingAlert.decode(alert.encode())).isEqualTo(alert)
        assertThat(PendingAlert.decode("GONE_TYPE|false|x")).isNull()
        assertThat(PendingAlert.decode("rubbish")).isNull()
    }
}
