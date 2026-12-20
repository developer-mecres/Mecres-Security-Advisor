package com.mecres.core.telemetry

enum class Consent { Unknown, Granted, Denied }

/**
 * "Share usage and crash data" (S8): on by default outside the EU, EEA and UK;
 * inside them it stays off until the user opts in during onboarding.
 */
object ConsentPolicy {
    private val eu = setOf(
        "AT", "BE", "BG", "HR", "CY", "CZ", "DK", "EE", "FI", "FR", "DE", "GR", "HU", "IE", "IT",
        "LV", "LT", "LU", "MT", "NL", "PL", "PT", "RO", "SK", "SI", "ES", "SE",
    )
    private val eeaOnly = setOf("IS", "LI", "NO")
    private val uk = setOf("GB")

    val optInRegions: Set<String> = eu + eeaOnly + uk

    /** Unknown region asks first; asking costs one tap, assuming costs trust. */
    fun needsOptIn(regionIso: String?): Boolean {
        val r = regionIso?.trim()?.uppercase().orEmpty()
        if (r.isEmpty()) return true
        val normalized = if (r == "UK") "GB" else r
        return normalized in optInRegions
    }

    fun initial(regionIso: String?): Consent = if (needsOptIn(regionIso)) Consent.Unknown else Consent.Granted
}
