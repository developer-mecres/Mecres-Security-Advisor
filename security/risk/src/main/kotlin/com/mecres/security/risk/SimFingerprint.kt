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

/** Only this hash is stored (section 4); no SIM detail is kept. */
object SimFingerprint {
    fun hash(sims: List<SimInfo>): String? {
        if (sims.isEmpty()) return null
        val canonical = sims
            .map { "${it.subscriptionId}|${it.carrierId}|${it.countryIso.lowercase()}|${it.cardId}|${it.mccMnc}" }
            .sorted()
            .joinToString(";")
        val digest = MessageDigest.getInstance("SHA-256").digest(canonical.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object SimChange {
    enum class Result { FirstSeen, Same, Changed, NoReading }

    fun check(stored: String?, current: String?): Result = when {
        current == null -> Result.NoReading
        stored == null -> Result.FirstSeen
        stored == current -> Result.Same
        else -> Result.Changed
    }
}
