package com.mecres.security.alerts

import android.content.Context
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingType
import com.mecres.security.resources.R
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class FindingText(val title: String, val body: String)

/** Words for each finding, from the approved strings (notifications, overlay, home list). */
class FindingTexts(private val context: Context, private val today: () -> LocalDate = { LocalDate.now() }) {
    fun label(pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString()
    }.getOrDefault(pkg)

    fun of(f: Finding, patch: LocalDate? = null): FindingText {
        val s: (Int) -> String = { context.getString(it) }
        return when (f.type) {
            FindingType.SIDELOADED -> FindingText(s(R.string.alert_risky), s(R.string.alert_risky_body))
            FindingType.ACCESSIBILITY -> FindingText(context.getString(R.string.finding_a11y_title, label(f.subject)), s(R.string.finding_a11y_body))
            FindingType.NOTIFICATION_ACCESS -> FindingText(context.getString(R.string.finding_notif_title, label(f.subject)), s(R.string.finding_notif_body))
            FindingType.SMS_READ -> FindingText(context.getString(R.string.finding_sms_title, label(f.subject)), s(R.string.perm_sms_d))
            FindingType.INSTALL_UNKNOWN_APPS -> FindingText(s(R.string.dev_unknown), context.getString(R.string.dev_unknown_allowed, label(f.subject)))
            FindingType.ODD_SENSOR_ACCESS -> FindingText(context.getString(R.string.finding_odd_title, label(f.subject)), s(R.string.finding_odd_body))
            FindingType.SIM_CHANGED -> FindingText(s(R.string.alert_sim), s(R.string.alert_sim_body))
            FindingType.USB_DEBUGGING -> FindingText(s(R.string.dev_usb), s(R.string.dev_usb_on))
            FindingType.DEVELOPER_OPTIONS -> FindingText(s(R.string.dev_devopts), s(R.string.dev_devopts_on))
            FindingType.NO_SCREEN_LOCK -> FindingText(s(R.string.dev_screen_lock), s(R.string.finding_no_lock_body))
            FindingType.OLD_SECURITY_PATCH -> FindingText(s(R.string.dev_update), patchLine(patch))
            FindingType.OPEN_WIFI -> FindingText(s(R.string.alert_wifi), s(R.string.alert_wifi_body))
            FindingType.NO_ANTIVIRUS -> FindingText(s(R.string.finding_pp_off_title), s(R.string.finding_pp_off_body))
        }
    }

    /** The one-line "next fix" text on Home. */
    fun fixLine(f: Finding): String = when (f.type) {
        FindingType.SIDELOADED -> context.getString(R.string.fix_remove_app, label(f.subject))
        else -> of(f).title
    }

    fun patchLine(patch: LocalDate?): String {
        patch ?: return context.getString(R.string.dev_unknown_value)
        val months = ChronoUnit.MONTHS.between(patch, today()).toInt()
        val month = patch.format(DateTimeFormatter.ofPattern("LLLL yyyy"))
        return context.getString(R.string.dev_update_old, month, months)
    }

}
