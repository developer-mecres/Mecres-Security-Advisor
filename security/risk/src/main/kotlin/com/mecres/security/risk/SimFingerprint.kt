package com.mecres.security.risk

import java.security.MessageDigest

/** What SubscriptionManager gives per active SIM. ICCID isn't readable on API 29+. */
data class SimInfo(
    val subscriptionId: Int,
    val carrierId: Int,
    val countryIso: String,
    val cardId: Int,
    val mccMnc: String,
)

/**
 * One salt-free hash per SIM, so SIMs can be compared one by one. Carrier id is left out: Android's
 * carrier list updates can rename it for the same SIM, which looked like a SIM swap.
 */
object SimFingerprint {
    const val VERSION = "v2:"

    fun hash(sims: List<SimInfo>): String? =
        if (sims.isEmpty()) null else join(sims.map { sha256("${it.subscriptionId}|${it.countryIso.lowercase()}|${it.cardId}|${it.mccMnc}") })

    fun parts(value: String): Set<String> = value.removePrefix(VERSION).split(',').toSet()

    fun join(parts: Collection<String>): String = VERSION + parts.toSortedSet().joinToString(",")

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}

/**
 * Only a SIM never seen on this phone is a change. A SIM that is missing for a while (second SIM
 * switched off, or not loaded yet after a restart) and then comes back is not.
 */
object SimChange {
    enum class Result { FirstSeen, Same, Changed, NoReading }

    fun check(stored: String?, current: String?): Result = when {
        current == null -> Result.NoReading
        // A value saved in the old format can't be compared: save the new one quietly.
        stored == null || !stored.startsWith(SimFingerprint.VERSION) -> Result.FirstSeen
        SimFingerprint.parts(stored).containsAll(SimFingerprint.parts(current)) -> Result.Same
        else -> Result.Changed
    }

    /** Every SIM seen so far. */
    fun remember(stored: String, current: String): String =
        SimFingerprint.join(SimFingerprint.parts(stored) + SimFingerprint.parts(current))
}
