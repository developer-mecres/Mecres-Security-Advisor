package com.mecres.security.feature.settings

import com.google.common.truth.Truth.assertThat
import com.mecres.core.telemetry.Consent
import org.junit.Test
import java.util.Locale

class TimeTextTest {
    @Test fun `12 hour clock`() {
        assertThat(TimeText.format(22 * 60, is24h = false, Locale.US)).isEqualTo("10:00 PM")
        assertThat(TimeText.format(7 * 60, false, Locale.US)).isEqualTo("7:00 AM")
        assertThat(TimeText.format(0, false, Locale.US)).isEqualTo("12:00 AM")
    }

    @Test fun `last minute of the day`() {
        assertThat(TimeText.format(1439, false, Locale.US)).isEqualTo("11:59 PM")
        assertThat(TimeText.format(1439, true, Locale.UK)).isEqualTo("23:59")
    }

    @Test fun `24 hour clock`() {
        assertThat(TimeText.format(22 * 60, is24h = true, Locale.UK)).isEqualTo("22:00")
        assertThat(TimeText.format(7 * 60 + 5, true, Locale.UK)).isEqualTo("07:05")
    }
}

class QuietEditTest {
    @Test fun `same start and end is refused`() {
        assertThat(QuietEdit.check(start = 600, end = 600)).isEqualTo(QuietEdit.Problem.SAME_TIME)
        assertThat(QuietEdit.check(1320, 420)).isNull()
    }

    @Test fun `out of range minutes are refused`() {
        assertThat(QuietEdit.check(-1, 420)).isEqualTo(QuietEdit.Problem.OUT_OF_RANGE)
        assertThat(QuietEdit.check(1320, 1440)).isEqualTo(QuietEdit.Problem.OUT_OF_RANGE)
    }
}

class LanguageRowsTest {
    @Test fun `follow phone first, then the 35 languages in mockup order`() {
        val rows = LanguageRows.build(selected = "follow", appLocale = Locale.ENGLISH)
        assertThat(rows.first().tag).isEqualTo("follow")
        assertThat(rows.drop(1).map { it.tag }.take(3)).containsExactly("en", "es", "pt-BR").inOrder()
        assertThat(rows).hasSize(36)
        assertThat(rows.first().selected).isTrue()
    }

    @Test fun `second line is the name in the current app language`() {
        val rows = LanguageRows.build("hi", Locale.forLanguageTag("fr"))
        val hi = rows.first { it.tag == "hi" }
        assertThat(hi.nativeName).isEqualTo("हिन्दी")
        assertThat(hi.localName.lowercase()).isEqualTo("hindi")
        assertThat(hi.selected).isTrue()
    }

    @Test fun `an unknown saved language falls back to Follow phone`() {
        val rows = LanguageRows.build("xx", Locale.ENGLISH)
        assertThat(rows.single { it.selected }.tag).isEqualTo("follow")
    }

    @Test fun `app locale list for AppCompat`() {
        assertThat(LanguageRows.appCompatTags("follow")).isEqualTo("")
        assertThat(LanguageRows.appCompatTags("pt-BR")).isEqualTo("pt-BR")
    }
}

class ContactMessageTest {
    private val device = DeviceInfo("15", "Google Pixel 9", "2026.12.19")

    @Test fun `topic is the first line and details are optional`() {
        val with = ContactMessage.build("A wrong warning", " It flagged my bank app ", includeDetails = true, device)
        assertThat(with.lines().first()).isEqualTo("A wrong warning")
        assertThat(with).contains("It flagged my bank app")
        assertThat(with).contains("Android 15")
        assertThat(with).contains("Google Pixel 9")
        val without = ContactMessage.build("Settings", "x", includeDetails = false, device)
        assertThat(without).isEqualTo("Settings\nx")
    }
}

class FeedbackTest {
    @Test fun `email, phone number and app names typed into feedback are taken out`() {
        val r = Feedback.scrub("Mail me at a@b.com or call +91 98765 43210, com.quickloan.pro is flagged")
        assertThat(r).doesNotContain("a@b.com")
        assertThat(r).doesNotContain("98765")
        assertThat(r).doesNotContain("com.quickloan.pro")
        assertThat(r).contains("is flagged")
    }
}

class ConsentSwitchTest {
    @Test fun `switch reads granted as on, everything else as off`() {
        assertThat(ConsentSwitch.isOn("granted")).isTrue()
        assertThat(ConsentSwitch.isOn("unknown")).isFalse()
        assertThat(ConsentSwitch.isOn("denied")).isFalse()
        assertThat(ConsentSwitch.of(true)).isEqualTo("granted")
        assertThat(ConsentSwitch.of(false)).isEqualTo("denied")
        assertThat(ConsentSwitch.toConsent("granted")).isEqualTo(Consent.Granted)
        assertThat(ConsentSwitch.toConsent("weird")).isEqualTo(Consent.Unknown)
    }
}
