package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class QuietHoursTest {
    private val kolkata = ZoneId.of("Asia/Kolkata")
    private val ny = ZoneId.of("America/New_York")
    private fun at(h: Int, m: Int, zone: ZoneId = kolkata, day: Int = 19, month: Int = 12, year: Int = 2026) =
        ZonedDateTime.of(year, month, day, h, m, 0, 0, zone)

    private val default = QuietHours.Default

    @Test fun `defaults are on, 22_00 to 07_00`() {
        assertThat(default.enabled).isTrue()
        assertThat(default.startMinute).isEqualTo(1320)
        assertThat(default.endMinute).isEqualTo(420)
    }

    @Test fun `overnight window includes late night and early morning`() {
        assertThat(default.isQuiet(at(22, 0))).isTrue()
        assertThat(default.isQuiet(at(23, 30))).isTrue()
        assertThat(default.isQuiet(at(0, 0))).isTrue()
        assertThat(default.isQuiet(at(6, 59))).isTrue()
    }

    @Test fun `overnight window excludes the day`() {
        assertThat(default.isQuiet(at(7, 0))).isFalse()
        assertThat(default.isQuiet(at(12, 0))).isFalse()
        assertThat(default.isQuiet(at(21, 59))).isFalse()
    }

    @Test fun `same-day window`() {
        val q = QuietHours(true, 13 * 60, 15 * 60)
        assertThat(q.isQuiet(at(13, 0))).isTrue()
        assertThat(q.isQuiet(at(14, 59))).isTrue()
        assertThat(q.isQuiet(at(15, 0))).isFalse()
        assertThat(q.isQuiet(at(12, 59))).isFalse()
    }

    @Test fun `switched off means never quiet`() {
        assertThat(default.copy(enabled = false).isQuiet(at(23, 0))).isFalse()
    }

    @Test fun `start equal to end is not allowed`() {
        assertThrows(IllegalArgumentException::class.java) { QuietHours(true, 600, 600) }
        assertThat(QuietHours.validate(600, 600)).isEqualTo(QuietHours.Problem.SAME_TIME)
        assertThat(QuietHours.validate(1320, 420)).isNull()
    }

    @Test fun `minutes must be within a day`() {
        assertThrows(IllegalArgumentException::class.java) { QuietHours(true, -1, 420) }
        assertThrows(IllegalArgumentException::class.java) { QuietHours(true, 1320, 1440) }
    }

    @Test fun `the window follows the phone's current time zone`() {
        // 17:00 UTC is 22:30 in India: quiet there, not quiet in New York (12:00).
        val instant = java.time.Instant.parse("2026-12-19T17:00:00Z")
        assertThat(default.isQuiet(instant.atZone(kolkata))).isTrue()
        assertThat(default.isQuiet(instant.atZone(ny))).isFalse()
    }

    @Test fun `end of the window, later today or tomorrow`() {
        assertThat(default.windowEnd(at(23, 0))).isEqualTo(at(7, 0, day = 20))
        assertThat(default.windowEnd(at(6, 0))).isEqualTo(at(7, 0))
    }

    @Test fun `end of window is null when not quiet`() {
        assertThat(default.windowEnd(at(12, 0))).isNull()
    }

    @Test fun `next start, for scheduling`() {
        assertThat(default.nextStart(at(12, 0))).isEqualTo(at(22, 0))
        assertThat(default.nextStart(at(23, 0))).isEqualTo(at(22, 0, day = 20))
    }

    @Test fun `daylight saving gap moves the end forward instead of failing`() {
        // 2026-03-08 New York jumps from 02:00 to 03:00.
        val q = QuietHours(true, 60, 150) // 01:00 to 02:30
        val end = q.windowEnd(ZonedDateTime.of(2026, 3, 8, 1, 30, 0, 0, ny))!!
        assertThat(end.toLocalTime().toString()).isEqualTo("03:30")
    }

    @Test fun `daylight saving day still covers the night`() {
        val night = ZonedDateTime.of(2026, 3, 8, 3, 30, 0, 0, ny)
        assertThat(default.isQuiet(night)).isTrue()
    }

    @Test fun `quiet hours of 22_00 to 07_00 last 9 hours, 8 on the spring forward night`() {
        val start = ZonedDateTime.of(2026, 3, 7, 22, 0, 0, 0, ny)
        val end = default.windowEnd(start)!!
        assertThat(java.time.Duration.between(start, end).toHours()).isEqualTo(8)
        val normal = default.windowEnd(at(22, 0))!!
        assertThat(java.time.Duration.between(at(22, 0), normal).toHours()).isEqualTo(9)
    }
}
