package com.mecres.security.feature.home

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

class LastCheckTextTest {
    private val now = Instant.parse("2026-12-19T12:00:00Z")
    private fun text(at: String) = LastCheckText.format(Instant.parse(at).toEpochMilli(), now, ZoneOffset.UTC, Locale.UK)

    @Test fun `today shows the time`() {
        assertThat(text("2026-12-19T09:40:00Z")).isEqualTo("09:40")
    }

    @Test fun `another day shows the date`() {
        assertThat(text("2026-12-18T23:59:00Z")).isEqualTo("18/12/2026")
        assertThat(text("2025-12-19T12:00:00Z")).isEqualTo("19/12/2025")
    }
}
