package com.mecres.security.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SettingsTest {
    @Test fun `defaults follow the handoff`() {
        val s = AppSettings()
        assertThat(s.theme).isEqualTo("follow")
        assertThat(s.density).isEqualTo("comfortable")
        assertThat(s.language).isEqualTo("follow")
        assertThat(s.quietHoursEnabled).isTrue()
        assertThat(s.quietStart).isEqualTo(1320)
        assertThat(s.quietEnd).isEqualTo(420)
        assertThat(s.newAppWarnings).isTrue()
        assertThat(s.simAlerts).isTrue()
        assertThat(s.wifiWarnings).isTrue()
        assertThat(s.silenceScamCalls).isFalse()
        assertThat(s.consent).isEqualTo("unknown")
        assertThat(s.onboardingDone).isFalse()
        assertThat(s.dailyCheckMinute).isEqualTo(120)
    }

    @Test fun `round trip through the serializer`() = runTest {
        val s = AppSettings(countries = listOf("IN", "US"), quietStart = 1380, consent = "denied", pendingOverlayIds = listOf(4L))
        val out = ByteArrayOutputStream()
        SettingsSerializer.writeTo(s, out)
        assertThat(SettingsSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))).isEqualTo(s)
    }

    @Test fun `corrupt or empty file gives defaults instead of crashing`() = runTest {
        assertThat(SettingsSerializer.readFrom(ByteArrayInputStream(ByteArray(0)))).isEqualTo(AppSettings())
        assertThat(SettingsSerializer.readFrom(ByteArrayInputStream("{nope".toByteArray()))).isEqualTo(AppSettings())
    }

    @Test fun `alert prefs come from settings`() {
        val p = AppSettings(quietHoursEnabled = false, quietStart = 60, quietEnd = 300, wifiWarnings = false).alertPrefs()
        assertThat(p.quietHours.enabled).isFalse()
        assertThat(p.quietHours.startMinute).isEqualTo(60)
        assertThat(p.wifiWarnings).isFalse()
    }

    @Test fun `a broken quiet hours pair falls back to the defaults`() {
        val p = AppSettings(quietStart = 600, quietEnd = 600).alertPrefs()
        assertThat(p.quietHours.startMinute).isEqualTo(1320)
    }

    @Test fun `a damaged settings file is reported`() = runTest {
        val steps = mutableListOf<String>()
        SettingsSerializer.failures = com.mecres.security.risk.FailureReporter { step, _ -> steps += step }
        try {
            assertThat(SettingsSerializer.readFrom(ByteArrayInputStream("{nope".toByteArray()))).isEqualTo(AppSettings())
        } finally {
            SettingsSerializer.failures = com.mecres.security.risk.FailureReporter.None
        }
        assertThat(steps).containsExactly("read-settings")
    }
}
