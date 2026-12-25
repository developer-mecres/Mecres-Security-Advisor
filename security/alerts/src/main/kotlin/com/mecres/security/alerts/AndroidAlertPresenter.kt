package com.mecres.security.alerts

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingType
import com.mecres.security.resources.R
import com.mecres.security.risk.AlertDecision
import com.mecres.security.risk.AlertPresenter
import com.mecres.security.risk.Priority

/** Shows what the alert pipeline decided (section 6). */
class AndroidAlertPresenter(
    private val context: Context,
    private val texts: FindingTexts,
    private val overlay: OverlayController,
) : AlertPresenter {

    override suspend fun present(finding: Finding, decision: AlertDecision) {
        when (decision) {
            is AlertDecision.Overlay -> if (!overlay.show(finding)) notify(finding, Priority.HIGH, decision.silent)
            is AlertDecision.Notify -> notify(finding, decision.priority, decision.silent)
            AlertDecision.Held, AlertDecision.ScoreOnly -> Unit
        }
    }

    override suspend fun showSummary(count: Int) {
        AlertChannels.ensure(context)
        val title = context.resources.getQuantityString(R.plurals.alerts_summary, count, count)
        post(SUMMARY_ID, NotificationCompat.Builder(context, AlertChannels.SUMMARY).setContentTitle(title).setContentIntent(openApp(null)))
    }

    fun sideloadReminder(finding: Finding) {
        AlertChannels.ensure(context)
        val b = NotificationCompat.Builder(context, AlertChannels.REMINDERS)
            .setContentTitle(context.getString(R.string.reminder_sideload_title, texts.label(finding.subject)))
            .setContentText(context.getString(R.string.alert_risky_remind))
            .setContentIntent(openApp(finding.id))
        post(REMINDER_BASE + finding.id.toInt(), b)
    }

    /** While a likely scam call rings. Silent: the phone is already ringing. */
    fun scamCallWarning() {
        AlertChannels.ensure(context)
        val body = context.getString(R.string.call_warn_body)
        val b = NotificationCompat.Builder(context, AlertChannels.SERIOUS)
            .setContentTitle(context.getString(R.string.call_warn_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSilent(true)
            .setAutoCancel(true)
            .setTimeoutAfter(CALL_WARNING_TIMEOUT_MS)
        post(CALL_WARNING_ID, b)
    }

    private fun notify(f: Finding, priority: Priority, silent: Boolean) {
        AlertChannels.ensure(context)
        val t = texts.of(f)
        val channel = if (priority == Priority.HIGH) AlertChannels.SERIOUS else AlertChannels.OTHER
        val b = NotificationCompat.Builder(context, channel)
            .setContentTitle(t.title)
            .setContentText(t.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(t.body))
            .setPriority(if (priority == Priority.HIGH) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            .setContentIntent(openApp(f.id))
        if (silent) b.setSilent(true)
        // The title is generic for this one, so the header says which app it is about.
        if (f.type == FindingType.SIDELOADED) b.setSubText(texts.label(f.subject))
        post(f.id.toInt(), b)
    }

    @SuppressLint("MissingPermission")
    private fun post(id: Int, b: NotificationCompat.Builder) {
        b.setSmallIcon(R.drawable.ic_stat_shield)
        val nm = NotificationManagerCompat.from(context)
        if (nm.areNotificationsEnabled()) runCatching { nm.notify(id, b.build()) }
    }

    private fun openApp(findingId: Long?): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (findingId != null) launch.putExtra(EXTRA_FINDING_ID, findingId)
        return PendingIntent.getActivity(context, findingId?.toInt() ?: 0, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val EXTRA_FINDING_ID = "com.mecres.securityadvisor.FINDING_ID"
        private const val SUMMARY_ID = 900_000
        private const val REMINDER_BASE = 800_000
        private const val CALL_WARNING_ID = 910_000
        private const val CALL_WARNING_TIMEOUT_MS = 120_000L
    }
}
