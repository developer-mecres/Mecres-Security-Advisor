package com.mecres.securityadvisor

import android.content.Context
import com.mecres.core.telemetry.TelemetrySink
import com.posthog.PostHog
import com.posthog.android.PostHogAndroid
import com.posthog.android.PostHogAndroidConfig
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid

/**
 * Sentry and PostHog behind TelemetryGate: they start only after consent and stop when it ends.
 * No IP, no user id, no screen text, no session replay, no autocapture.
 */
object Telemetry {
    fun sinks(context: Context): List<TelemetrySink> = listOfNotNull(
        BuildConfig.SENTRY_DSN.takeIf { it.isNotBlank() }?.let { SentrySink(context, it) },
        BuildConfig.POSTHOG_KEY.takeIf { it.isNotBlank() }?.let { PostHogSink(context, it) },
    )
}

class SentrySink(private val context: Context, private val dsn: String) : TelemetrySink {
    override fun start() = SentryAndroid.init(context) { o ->
        o.dsn = dsn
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
        o.beforeSend = SentryOptions.BeforeSendCallback { event, _ -> event.apply { user = null; serverName = null } }
        // Logs: only while consent holds (this sink starts/stops with TelemetryGate). Every log is scrubbed and
        // loses all attributes except the allow-listed ones before it leaves the device.
        o.logs.isEnabled = true
        o.logs.setBeforeSend { log -> LogScrub.clean(log) }
    }

    override fun stop() = io.sentry.Sentry.close()

    override fun capture(name: String, props: Map<String, Any>) {
        if (name == "text_overflow") io.sentry.Sentry.captureMessage("text_overflow ${props["screen"]} ${props["string_key"]} ${props["locale"]}")
    }
}

class PostHogSink(private val context: Context, private val key: String) : TelemetrySink {
    private var started = false

    override fun start() {
        if (started) { PostHog.optIn(); return }
        val c = PostHogAndroidConfig(projectToken = key, host = BuildConfig.POSTHOG_HOST).apply {
            captureApplicationLifecycleEvents = false
            captureDeepLinks = false
            captureScreenViews = false
            sessionReplay = false
            personProfiles = com.posthog.PersonProfiles.NEVER
        }
        PostHogAndroid.setup(context, c)
        started = true
    }

    override fun stop() { if (started) PostHog.optOut() }

    override fun capture(name: String, props: Map<String, Any>) { if (started) PostHog.capture(name, properties = props) }
}
