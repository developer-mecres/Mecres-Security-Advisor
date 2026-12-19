package com.mecres.core.telemetry

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OverflowReporterTest {
    private class MemoryStore : ReportedKeysStore {
        val keys = mutableSetOf<String>()
        override fun contains(key: String) = key in keys
        override fun add(key: String) { keys += key }
    }

    @Test fun `reports only the allowed fields`() {
        val sent = mutableListOf<Map<String, Any>>()
        val r = OverflowReporter("2026.12.19", MemoryStore()) { sent += it }
        r.report(Overflow("home", "home_next_fix", "de", 2.0f, 360))
        assertThat(sent.single().keys).containsExactly("screen", "string_key", "locale", "font_scale", "width_dp")
    }

    @Test fun `one report per key per app version`() {
        val sent = mutableListOf<Map<String, Any>>()
        val store = MemoryStore()
        val r = OverflowReporter("2026.12.19", store) { sent += it }
        repeat(3) { r.report(Overflow("home", "home_next_fix", "de", 2.0f, 360)) }
        r.report(Overflow("home", "home_score_title", "de", 2.0f, 360))
        assertThat(sent).hasSize(2)
        OverflowReporter("2026.12.20", store) { sent += it }.report(Overflow("home", "home_next_fix", "de", 2.0f, 360))
        assertThat(sent).hasSize(3)
    }
}
