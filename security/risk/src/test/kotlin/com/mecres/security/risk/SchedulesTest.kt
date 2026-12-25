package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class SchedulesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private fun at(h: Int, day: Int = 19) = ZonedDateTime.of(2026, 12, day, h, 0, 0, 0, zone)

    @Test fun `sideload reminder is at 10_00 local, next one`() {
        assertThat(Schedules.nextAt(at(9), 10, 0)).isEqualTo(at(10))
        assertThat(Schedules.nextAt(at(11), 10, 0)).isEqualTo(at(10, day = 20))
        assertThat(Schedules.nextAt(at(10), 10, 0)).isEqualTo(at(10, day = 20))
    }

    @Test fun `daily full scan is at 02_00`() {
        assertThat(Schedules.dailyScanAt(at(12))).isEqualTo(at(2, day = 20))
    }

    @Test fun `reminder only for open sideloaded apps the user hasn't trusted`() {
        val open = Finding(FindingType.SIDELOADED, "q", Severity.P1, FindingState.OPEN, T0, T0)
        val trusted = open.copy(subject = "t", severity = Severity.P3)
        val fixed = open.copy(subject = "f", state = FindingState.FIXED)
        assertThat(Schedules.sideloadReminderSubjects(listOf(open, trusted, fixed))).containsExactly("q")
    }

    @Test fun `Play Protect check at most once a day`() {
        val last = Instant.parse("2026-12-19T08:00:00Z")
        assertThat(Schedules.integrityCheckDue(null, last)).isTrue()
        assertThat(Schedules.integrityCheckDue(last, last.plus(Duration.ofHours(23)))).isFalse()
        assertThat(Schedules.integrityCheckDue(last, last.plus(Duration.ofHours(25)))).isTrue()
    }

    @Test fun `a Play Protect check dated in the future doesn't block the next one`() {
        assertThat(Schedules.integrityCheckDue(T0.plus(Duration.ofDays(30)), T0)).isTrue()
    }
}
