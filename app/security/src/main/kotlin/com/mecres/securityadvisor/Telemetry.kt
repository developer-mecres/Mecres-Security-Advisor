package com.mecres.securityadvisor

import android.content.Context
import com.mecres.core.telemetry.PendingTelemetry
import com.mecres.core.telemetry.TelemetrySink
import com.posthog.PostHog
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import java.io.File

/**
 * Sentry and PostHog behind TelemetryGate: they start only after consent and stop when it ends.
 * No IP, no user id, no screen text, no session replay, no autocapture. Events are scrubbed
 * ([SentryScrub], [LogScrub]) and marked internal for debug builds and opted-in devices ([TelemetryMarks]).
 *
 * Offline (review 2026-12-21): both keep unsent reports in the app's private cache folder (not
 * backed up, not readable by other apps) and send them when the phone is online again. Sentry
 * keeps at most [SentrySink.MAX_OFFLINE_REPORTS]; PostHog keeps its own limit (1,000 events).
 * Turning sharing off deletes both folders, so nothing waiting is sent afterwards. CHECK ON SDK
 * UPGRADE: PostHog's folder names below (posthog-android PostHogAndroid.setup, 4.4.0).
 */
object Telemetry {
    fun sinks(context: Context): List<TelemetrySink> = listOfNotNull(
        BuildConfig.SENTRY_DSN.takeIf { it.isNotBlank() }?.let { dsn -> SentrySink(context, dsn) { InternalDevice.isInternal(context) } },
        BuildConfig.POSTHOG_KEY.takeIf { it.isNotBlank() }?.let { key -> PostHogSink(context, key) { InternalDevice.isInternal(context) } },
    )
}

class SentrySink(private val context: Context, private val dsn: String, private val internal: () -> Boolean) : TelemetrySink {
    private val queue get() = File(context.cacheDir, "sentry")

    override fun start() = SentryAndroid.init(context) { o ->
        o.dsn = dsn
        o.cacheDirPath = queue.absolutePath
        o.maxCacheItems = MAX_OFFLINE_REPORTS
        o.shutdownTimeoutMillis = SHUTDOWN_MILLIS
        o.isSendDefaultPii = false
        o.isAttachScreenshot = false
        o.isAttachViewHierarchy = false
        o.isEnableUserInteractionBreadcrumbs = false
        o.isEnableActivityLifecycleBreadcrumbs = false
        o.isEnableAppComponentBreadcrumbs = false
        o.isEnableSystemEventBreadcrumbs = false
        o.isEnableNetworkEventBreadcrumbs = false
        o.isEnableAutoSessionTracking = false
        o.release = BuildConfig.VERSION_NAME
        o.environment = TelemetryMarks.environment(internal())
        o.beforeSend = SentryOptions.BeforeSendCallback { event, _ -> SentryScrub.clean(event, internal()) }
        o.beforeBreadcrumb = SentryOptions.BeforeBreadcrumbCallback { _, _ -> null }
        // Logs: only while consent holds (this sink starts/stops with TelemetryGate). Every log is scrubbed and
        // loses all attributes except the allow-listed ones before it leaves the device.
        o.logs.isEnabled = true
        o.logs.setBeforeSend { log -> LogScrub.clean(log, internal()) }
    }

    /** Runs on the telemetry thread (TelemetryGate): close may wait for the network. */
    override fun stop() {
        io.sentry.Sentry.close()
        PendingTelemetry.purge(listOf(queue))
    }

    override fun captureError(error: Throwable, where: String) {
        io.sentry.Sentry.captureException(error) { scope -> scope.setTag("where", where) }
    }

    override fun capture(name: String, props: Map<String, Any>) {
        if (name == "text_overflow") io.sentry.Sentry.captureMessage("text_overflow ${props["screen"]} ${props["string_key"]} ${props["locale"]}")
    }

    companion object {
        const val MAX_OFFLINE_REPORTS = 30
        const val SHUTDOWN_MILLIS = 2_000L
    }
}

class PostHogSink(private val context: Context, private val key: String, private val internal: () -> Boolean) : TelemetrySink {
    private var started = false

    private val queues get() = listOf("posthog-disk-queue", "posthog-disk-replay-queue", "posthog-disk-logs-queue", "posthog-disk-ai-queue")
        .map { File(context.cacheDir, it) }

    override fun start() {
        if (started) return
        val c = PostHogAndroidConfig(projectToken = key, host = BuildConfig.POSTHOG_HOST).apply {
            captureApplicationLifecycleEvents = false
            captureDeepLinks = false
            captureScreenViews = false
            sessionReplay = false
            preloadFeatureFlags = false // no flags are used, and the request would carry the IP address
            personProfiles = com.posthog.PersonProfiles.NEVER
        }
        PostHogAndroid.setup(context, c)
        PostHog.optIn() // stop() opted out, and PostHog remembers that across launches
        started = true
    }

    /**
     * PostHog's opt-out doesn't stop its queue sending what was captured before it, and close()
     * sends the queue first. So: delete the queue, opt out, close, delete again.
     */
    override fun stop() {
        if (!started) return
        PendingTelemetry.purge(queues)
        PostHog.optOut()
        PostHog.close()
        PendingTelemetry.purge(queues)
        started = false
    }

    override fun capture(name: String, props: Map<String, Any>) {
        if (started) PostHog.capture(name, properties = TelemetryMarks.postHogProperties(props, internal()))
    }
}
