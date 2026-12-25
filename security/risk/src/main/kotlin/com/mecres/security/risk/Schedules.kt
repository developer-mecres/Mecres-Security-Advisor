package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZonedDateTime

/** Times for the background jobs in section 13. */
object Schedules {
    const val SIDELOAD_REMINDER_HOUR = 10
    const val DAILY_SCAN_HOUR = 2

    fun nextAt(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
        val today = ZonedDateTime.of(now.toLocalDate(), LocalTime.of(hour, minute), now.zone)
        return if (today.isAfter(now)) today else ZonedDateTime.of(now.toLocalDate().plusDays(1), LocalTime.of(hour, minute), now.zone)
    }

    fun dailyScanAt(now: ZonedDateTime) = nextAt(now, DAILY_SCAN_HOUR, 0)

    fun sideloadReminderAt(now: ZonedDateTime) = nextAt(now, SIDELOAD_REMINDER_HOUR, 0)

    /** Daily reminder until removed or the user taps "I trust this app" (then P3 only, no reminder). */
    fun sideloadReminderSubjects(findings: List<Finding>): List<String> = findings
        .filter { it.type == FindingType.SIDELOADED && it.state == FindingState.OPEN && it.severity != Severity.P3 }
        .map { it.subject }

    /** Play Protect check on app open, at most once a day (section 7). A last check in the future is a wrong clock: check. */
    fun integrityCheckDue(last: Instant?, now: Instant): Boolean =
        last == null || last.isAfter(now) || Duration.between(last, now) >= Duration.ofHours(24)
}
