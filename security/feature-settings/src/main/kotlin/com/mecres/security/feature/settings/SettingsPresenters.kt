package com.mecres.security.feature.settings

import com.mecres.core.l10n.AppLocales
import com.mecres.core.network.FeedbackRequest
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
data class Email(val subject: String, val body: String)

/** Contact support: an email the user sends from their own mail app (handoff: Help and support). */
object SupportEmail {
    /** CHECK AT BUILD: Arif to give the support address. .invalid never delivers. */
    const val ADDRESS = "support@mecres.invalid"

    fun mailto(): String = "mailto:$ADDRESS"

    fun build(topic: String, text: String, includeDetails: Boolean, device: DeviceInfo): Email {
        val body = buildString {
            append(text.trim())
            if (includeDetails) {
                append("\n\n---\n")
                append("Android ${device.androidVersion}\n")
                append("${device.model}\n")
                append("Mecres Security Advisor ${device.appVersion}\n")
            }
        }
        return Email("Mecres Security Advisor: $topic", body)
    }
}

/** Send feedback: posted to the Worker's /v1/feedback with a Play Integrity token. */
object Feedback {
    const val MAX_CHARS = 2000
    private val moods = listOf("good", "okay", "bad")
    private val scrubber = com.mecres.core.telemetry.PiiScrubber()

    fun canSend(mood: Int, text: String) = mood in moods.indices || text.isNotBlank()

    fun request(mood: Int, text: String, version: String) = FeedbackRequest(
        app = "security_advisor",
        category = "feedback",
        // The privacy promise says no email, phone number or app list leaves the phone, even typed into feedback.
        text = scrubber.scrub(text.trim()).take(MAX_CHARS),
        version = version,
        mood = moods.getOrNull(mood),
    )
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
