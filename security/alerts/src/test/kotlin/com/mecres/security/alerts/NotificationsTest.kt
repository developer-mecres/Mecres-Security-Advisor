package com.mecres.security.alerts

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import com.mecres.security.risk.AlertDecision
import com.mecres.security.risk.Priority
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NotificationsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val nm = context.getSystemService(NotificationManager::class.java)
    private val t0 = Instant.parse("2026-12-19T09:40:00Z")
    private val presenter = AndroidAlertPresenter(context, FindingTexts(context), OverlayController.Noop)

    private fun f(type: FindingType, sev: Severity, subject: String = "com.quickloan.pro") = Finding(type, subject, sev, FindingState.OPEN, t0, t0, id = 7)

    @Test fun `channels are created once with the right importance`() {
        AlertChannels.ensure(context)
        assertThat(nm.getNotificationChannel(AlertChannels.SERIOUS).importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
        assertThat(nm.getNotificationChannel(AlertChannels.OTHER).importance).isEqualTo(NotificationManager.IMPORTANCE_DEFAULT)
        assertThat(nm.getNotificationChannel(AlertChannels.SUMMARY)).isNotNull()
        assertThat(nm.getNotificationChannel(AlertChannels.REMINDERS)).isNotNull()
    }

    @Test fun `a serious alert posts on the serious channel with the approved wording`() = runTest {
        presenter.present(f(FindingType.SIDELOADED, Severity.P1), AlertDecision.Notify(Priority.HIGH, silent = false, overlayAtUnlock = false))
        val n = shadowOf(nm).allNotifications.single()
        assertThat(n.channelId).isEqualTo(AlertChannels.SERIOUS)
        assertThat(n.extras.getString("android.title")).isEqualTo("Check this new app")
        assertThat(n.extras.getCharSequence("android.bigText").toString()).startsWith("We don't recognise this app.")
    }

    @Test fun `quiet hours alerts are silent`() = runTest {
        presenter.present(f(FindingType.SIM_CHANGED, Severity.P1, "device:sim"), AlertDecision.Notify(Priority.HIGH, silent = true, overlayAtUnlock = true))
        val n = shadowOf(nm).allNotifications.single()
        assertThat(n.sound).isNull()
        assertThat(n.vibrate).isNull()
        assertThat(n.group == "silent" || n.groupAlertBehavior == android.app.Notification.GROUP_ALERT_SUMMARY).isTrue()
    }

    @Test fun `normal alerts go to the other channel`() = runTest {
        presenter.present(f(FindingType.USB_DEBUGGING, Severity.P2, "device:usb_debugging"), AlertDecision.Notify(Priority.NORMAL, false, false))
        assertThat(shadowOf(nm).allNotifications.single().channelId).isEqualTo(AlertChannels.OTHER)
    }

    @Test fun `one summary after quiet hours says how many came in`() = runTest {
        presenter.showSummary(3)
        val n = shadowOf(nm).allNotifications.single()
        assertThat(n.channelId).isEqualTo(AlertChannels.SUMMARY)
        assertThat(n.extras.getString("android.title")).isEqualTo("3 alerts came in during quiet hours")
    }

    @Test fun `score-only and held decisions post nothing`() = runTest {
        presenter.present(f(FindingType.ODD_SENSOR_ACCESS, Severity.P3), AlertDecision.ScoreOnly)
        presenter.present(f(FindingType.USB_DEBUGGING, Severity.P2), AlertDecision.Held)
        assertThat(shadowOf(nm).allNotifications).isEmpty()
    }

    @Test fun `overlay falls back to a notification when it can't be shown`() = runTest {
        presenter.present(f(FindingType.SIDELOADED, Severity.P1), AlertDecision.Overlay(silent = false))
        assertThat(shadowOf(nm).allNotifications).hasSize(1)
    }

    @Test fun `notification text never names a Wi-Fi network`() = runTest {
        presenter.present(f(FindingType.OPEN_WIFI, Severity.P2, "device:wifi"), AlertDecision.Notify(Priority.NORMAL, false, false))
        val n = shadowOf(nm).allNotifications.single()
        assertThat(n.extras.getString("android.title")).isEqualTo("Unprotected Wi-Fi")
    }

    @Test fun `scam call warning is silent, on the serious channel, with the approved words`() {
        presenter.scamCallWarning()
        val n = shadowOf(nm).allNotifications.single()
        assertThat(n.channelId).isEqualTo(AlertChannels.SERIOUS)
        assertThat(n.extras.getString(android.app.Notification.EXTRA_TITLE)).isEqualTo("Possible scam call")
        assertThat(n.extras.getCharSequence(android.app.Notification.EXTRA_TEXT).toString()).startsWith("This number looks like ones used in scams.")
        assertThat(n.sound).isNull()
    }
}
