package com.mecres.security.feature.settings

import com.mecres.core.l10n.AppLocales
import com.mecres.core.telemetry.Consent
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Times shown in the phone's own clock style (12 or 24 hour). */
object TimeText {
    fun format(minuteOfDay: Int, is24h: Boolean, locale: Locale): String {
        val t = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        val pattern = if (is24h) "HH:mm" else "h:mm a"
        return t.format(DateTimeFormatter.ofPattern(pattern, locale))
    }
}

object QuietEdit {
    enum class Problem { SAME_TIME, OUT_OF_RANGE }

    fun check(start: Int, end: Int): Problem? = when {
        start !in 0..1439 || end !in 0..1439 -> Problem.OUT_OF_RANGE
        start == end -> Problem.SAME_TIME
        else -> null
    }
}

data class LanguageRow(val tag: String, val nativeName: String, val localName: String, val selected: Boolean)

/** Language picker (prototype "language"): native name on top, name in the app's language under it. */
object LanguageRows {
    const val FOLLOW = "follow"

    fun build(selected: String, appLocale: Locale): List<LanguageRow> =
        listOf(LanguageRow(FOLLOW, "", "", selected == FOLLOW || AppLocales.byTag(selected) == null)) + AppLocales.all.map {
            LanguageRow(it.tag, it.nativeName, Locale.forLanguageTag(it.tag).getDisplayName(appLocale).ifEmpty { it.englishName }, it.tag == selected)
        }

    /** Argument for LocaleListCompat.forLanguageTags; empty means follow the phone. */
    fun appCompatTags(selected: String): String = if (selected == FOLLOW) "" else selected
}

data class DeviceInfo(val androidVersion: String, val model: String, val appVersion: String)
/** The message sent from Contact support: topic on the first line, then the words, then details if wanted. */
object ContactMessage {
    fun build(topic: String, text: String, includeDetails: Boolean, device: DeviceInfo): String = buildString {
        append(topic)
        append('\n')
        append(text.trim())
        if (includeDetails) {
            append("\n\n---\n")
            append("Android ${device.androidVersion}\n")
            append("${device.model}\n")
            append("Mecres Security Advisor ${device.appVersion}")
        }
    }
}

/** Feedback text is scrubbed before it is sent to the surveys (see FeedbackForm). */
object Feedback {
    private val scrubber = com.mecres.core.telemetry.PiiScrubber()

    fun scrub(text: String): String = scrubber.scrub(text.trim())
}

/** Settings stores consent as text: "unknown", "granted", "denied". */
object ConsentSwitch {
    fun isOn(stored: String) = stored == "granted"
    fun of(on: Boolean) = if (on) "granted" else "denied"
    fun toConsent(stored: String) = when (stored) {
        "granted" -> Consent.Granted
        "denied" -> Consent.Denied
        else -> Consent.Unknown
    }
}
