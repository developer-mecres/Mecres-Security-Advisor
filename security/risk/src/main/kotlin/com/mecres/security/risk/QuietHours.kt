package com.mecres.security.risk

import java.time.LocalTime
import java.time.ZonedDateTime

/**
 * Quiet hours (section 6): a switch (on by default) and start/end in minutes after midnight,
 * default 22:00 to 07:00. Times are local to the phone's current zone and recomputed each
 * time with java.time, so time-zone and daylight-saving changes are handled.
 */
data class QuietHours(val enabled: Boolean, val startMinute: Int, val endMinute: Int) {
    init {
        require(startMinute in 0 until MINUTES_PER_DAY && endMinute in 0 until MINUTES_PER_DAY) { "Minutes must be 0 to 1439" }
        require(startMinute != endMinute) { "Start and end can't be the same time" }
    }

    private val overnight get() = startMinute > endMinute

    fun isQuiet(now: ZonedDateTime): Boolean {
        if (!enabled) return false
        val m = now.hour * 60 + now.minute
        return if (overnight) m >= startMinute || m < endMinute else m in startMinute until endMinute
    }

    /** When the current quiet window ends, or null if it is not quiet now. */
    fun windowEnd(now: ZonedDateTime): ZonedDateTime? {
        if (!isQuiet(now)) return null
        val m = now.hour * 60 + now.minute
        val endToday = at(now, endMinute, 0)
        return if (m < endMinute) endToday else at(now, endMinute, 1)
    }

    /** The next time a quiet window starts. */
    fun nextStart(now: ZonedDateTime): ZonedDateTime {
        val today = at(now, startMinute, 0)
        return if (today.isAfter(now)) today else at(now, startMinute, 1)
    }

    private fun at(base: ZonedDateTime, minute: Int, plusDays: Long): ZonedDateTime {
        val date = base.toLocalDate().plusDays(plusDays)
        // ZonedDateTime.of moves a time in a daylight-saving gap forward by the gap length.
        return ZonedDateTime.of(date, LocalTime.of(minute / 60, minute % 60), base.zone)
    }

    enum class Problem { SAME_TIME }

    companion object {
        const val MINUTES_PER_DAY = 1440
        val Default = QuietHours(enabled = true, startMinute = 22 * 60, endMinute = 7 * 60)

        fun validate(start: Int, end: Int): Problem? = if (start == end) Problem.SAME_TIME else null
    }
}
