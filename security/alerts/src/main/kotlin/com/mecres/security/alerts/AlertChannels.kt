package com.mecres.security.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.mecres.security.resources.R

/** Notification channels. Quiet hours use setSilent(true) on these, never a sound (Mecres rule). */
object AlertChannels {
    const val SERIOUS = "alerts_serious"
    const val OTHER = "alerts_other"
    const val SUMMARY = "quiet_summary"
    const val REMINDERS = "reminders"

    fun ensure(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(SERIOUS, context.getString(R.string.channel_serious), NotificationManager.IMPORTANCE_HIGH)
                    .apply { lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE },
                NotificationChannel(OTHER, context.getString(R.string.channel_other), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(SUMMARY, context.getString(R.string.channel_summary), NotificationManager.IMPORTANCE_DEFAULT),
                NotificationChannel(REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }
}
