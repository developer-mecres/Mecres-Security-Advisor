package com.mecres.core.telemetry

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Offline review (2026-12-21): Sentry and PostHog with no network, and the switch turned off while offline. */
class TelemetryOfflineTest {
    /** Stands in for an SDK: queues to a folder while offline, sends when online, deletes the queue on stop. */
    private class QueueingSink(private val dir: File) : TelemetrySink {
        var online = false
        var running = false
        val sent = mutableListOf<String>()
        override fun start() { running = true; flush() }
        override fun stop() { running = false; PendingTelemetry.purge(listOf(dir)) }
        override fun capture(name: String, props: Map<String, Any>) {
            if (!running) return
            dir.mkdirs(); File(dir, "${System.nanoTime()}-$name").writeText(props.toString()); flush()
        }
        fun flush() {
            if (!online || !running) return
            dir.listFiles().orEmpty().sortedBy { it.name }.forEach { sent += it.name.substringAfter('-'); it.delete() }
        }
        fun queued() = dir.listFiles().orEmpty().size
    }

    private val catalogue = EventCatalogue(listOf(EventSpec("scan_completed"), EventSpec("text_overflow", mapOf("screen" to PropType.STRING))))
    private fun tmp() = Files.createTempDirectory("tel").toFile()

    @Test fun `offline events wait on disk and go once the phone is online`() {
        val sink = QueueingSink(File(tmp(), "q"))
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        repeat(3) { gate.track("scan_completed") }
        assertThat(sink.sent).isEmpty()
        assertThat(sink.queued()).isEqualTo(3)
        sink.online = true; sink.flush()
        assertThat(sink.sent).containsExactly("scan_completed", "scan_completed", "scan_completed")
        assertThat(sink.queued()).isEqualTo(0)
    }

    @Test fun `turning the switch off while offline deletes what was waiting, so it is never sent`() {
        val sink = QueueingSink(File(tmp(), "q"))
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.track("scan_completed")
        gate.setConsent(Consent.Denied)
        sink.online = true; sink.flush()
        gate.setConsent(Consent.Granted) // even turning it back on later doesn't send the old ones
        assertThat(sink.sent).isEmpty()
    }

    @Test fun `what is queued offline is already scrubbed`() {
        val dir = File(tmp(), "q")
        val sink = QueueingSink(dir)
        val gate = TelemetryGate(catalogue, listOf(sink))
        gate.setConsent(Consent.Granted)
        gate.track("text_overflow", mapOf("screen" to "home user@example.com +91 98765 43210 com.quickloan.pro"))
        val onDisk = dir.listFiles()!!.single().readText()
        assertThat(onDisk).doesNotContain("example.com")
        assertThat(onDisk).doesNotContain("98765")
        assertThat(onDisk).doesNotContain("quickloan")
    }

    @Test fun `SDK calls run on the SDK thread, in order, never on the caller's`() {
        val pool = Executors.newSingleThreadExecutor { Thread(it, "telemetry-test") }
        val threads = mutableListOf<String>()
        val order = mutableListOf<String>()
        val sink = object : TelemetrySink {
            override fun start() { threads += Thread.currentThread().name; order += "start" }
            override fun stop() { Thread.sleep(200); threads += Thread.currentThread().name; order += "stop" } // a slow Sentry.close()
            override fun capture(name: String, props: Map<String, Any>) { order += name }
        }
        val gate = TelemetryGate(catalogue, listOf(sink), sdkThread = pool)
        val t0 = System.nanoTime()
        gate.setConsent(Consent.Granted)
        gate.setConsent(Consent.Denied)
        gate.setConsent(Consent.Granted)
        gate.track("scan_completed")
        val callerMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - t0)
        pool.shutdown(); pool.awaitTermination(5, TimeUnit.SECONDS)
        assertThat(callerMillis).isLessThan(150) // the caller (the Settings screen) didn't wait for stop()
        assertThat(threads.toSet()).containsExactly("telemetry-test")
        assertThat(order.count { it == "scan_completed" }).isEqualTo(1)
        assertThat(order).containsExactly("start", "stop", "start", "scan_completed").inOrder()
    }

    @Test fun `an event tracked just before the switch goes off is not sent after it`() {
        val held = mutableListOf<Runnable>()
        val sink = QueueingSink(File(tmp(), "q")).apply { online = true }
        val gate = TelemetryGate(catalogue, listOf(sink), sdkThread = Executor { held += it })
        gate.setConsent(Consent.Granted)
        held.removeAt(0).run()
        gate.track("scan_completed") // waiting on the SDK thread...
        gate.setConsent(Consent.Denied) // ...when the switch goes off
        held.forEach { it.run() }
        assertThat(sink.sent).isEmpty()
    }

    @Test fun `an SDK that throws (full disk, broken start) doesn't crash the app`() {
        val bad = object : TelemetrySink {
            override fun start() = error("disk full")
            override fun stop() = error("disk full")
            override fun capture(name: String, props: Map<String, Any>) = error("disk full")
        }
        val gate = TelemetryGate(catalogue, listOf(bad))
        gate.setConsent(Consent.Granted)
        gate.track("scan_completed")
        gate.setConsent(Consent.Denied)
        assertThat(gate.canSend()).isFalse()
    }

    @Test fun `purge removes nested queue files and survives a missing folder`() {
        val root = tmp()
        File(root, "posthog-disk-queue/token").mkdirs()
        File(root, "posthog-disk-queue/token/1.event").writeText("x")
        File(root, "sentry/outbox").mkdirs()
        File(root, "sentry/outbox/env").writeText("y")
        File(root, "sentry/env2").writeText("z")
        val n = PendingTelemetry.purge(listOf(File(root, "posthog-disk-queue"), File(root, "sentry"), File(root, "missing")))
        assertThat(n).isEqualTo(3)
        assertThat(File(root, "sentry").walk().count { it.isFile }).isEqualTo(0)
    }
}
