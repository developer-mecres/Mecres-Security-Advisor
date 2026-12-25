package com.mecres.security.shield

enum class CallDecision { Allow, Warn, Silence }

object PhoneNumbers {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it.isDigit() }
        return if (trimmed.startsWith("+")) "+$digits" else digits
    }
}

/**
 * Call screening (section 8). Android shows us only the number: no audio, no content.
 * The call always rings unless the user turned on "Silence likely scam calls" (off by default).
 * [userCountries] is kept for country-specific number rules added through remote config.
 */
class CallScreeningPolicy(
    @Suppress("unused") private val userCountries: Set<String>,
    blocklist: Set<String>,
    scamPrefixes: List<String>,
    private val silenceLikelyScams: Boolean,
) {
    private val blocked = blocklist.map { PhoneNumbers.normalize(it) }.filter { it.isNotEmpty() }.toSet()
    private val prefixes = scamPrefixes.map { PhoneNumbers.normalize(it) }.filter { it.length >= 3 }

    /** False while there is no number to compare calls with, so a warning could never fire. */
    val hasNumberData: Boolean get() = blocked.isNotEmpty() || prefixes.isNotEmpty()

    fun decide(rawNumber: String?): CallDecision {
        if (rawNumber.isNullOrBlank()) return CallDecision.Allow
        val n = PhoneNumbers.normalize(rawNumber)
        if (n.isEmpty()) return CallDecision.Allow
        val likelyScam = n in blocked || prefixes.any { n.startsWith(it) }
        return when {
            !likelyScam -> CallDecision.Allow
            silenceLikelyScams -> CallDecision.Silence
            else -> CallDecision.Warn
        }
    }
}
