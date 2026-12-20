package com.mecres.security.feature.shield

import com.mecres.security.model.PlayProtect
import com.mecres.security.shield.AiCheck
import com.mecres.security.shield.CallDecision
import com.mecres.security.shield.ScamResult
import com.mecres.security.shield.Verdict
import com.mecres.security.shield.WarningSign

/** What the Scam shield result card shows, as string keys. Never "Safe" (handoff do-not list). */
data class ScamUi(
    val isScam: Boolean,
    val titleKey: String,
    val signsBadgeKey: String,
    val signLineKeys: List<String>,
    val aiBadgeKey: String,
    val aiLineKey: String,
    val cutAt: Int?,
)

object ScamShieldPresenter {
    fun present(r: ScamResult, inputLength: Int): ScamUi {
        val scam = r.verdict == Verdict.LOOKS_LIKE_SCAM
        val (aiBadge, aiLine) = when (r.ai) {
            AiCheck.LikelyScam -> "scam_likely" to "scam_ai_bad"
            AiCheck.Uncertain -> "scam_ai_uncertain" to "scam_ai_uncertain_d"
            AiCheck.Low -> "scam_low" to "scam_ai_ok"
            AiCheck.NotAvailable -> "scam_ai_unavailable" to "scam_ai_unavailable_d"
        }
        return ScamUi(
            isScam = scam,
            titleKey = if (scam) "scam_result_bad" else "scam_result_ok",
            signsBadgeKey = if (r.reasons.isEmpty()) "scam_none_found" else "scam_found",
            signLineKeys = if (r.reasons.isEmpty()) listOf("scam_signs_none") else r.reasons.map(::signKey),
            aiBadgeKey = aiBadge,
            aiLineKey = aiLine,
            cutAt = if (inputLength > r.checkedLength) r.checkedLength else null,
        )
    }

    fun signKey(s: WarningSign): String = when (s) {
        WarningSign.ASKS_FOR_CODE -> "sign_asks_for_code"
        WarningSign.LOOKALIKE_LINK -> "sign_lookalike_link"
        WarningSign.LINK_SHORTENER -> "sign_link_shortener"
        WarningSign.KYC_UPDATE -> "sign_kyc"
        WarningSign.ACCOUNT_BLOCKED -> "sign_account_blocked"
        WarningSign.PAYMENT_REQUEST -> "sign_payment"
        WarningSign.PRIZE -> "sign_prize"
        WarningSign.THREAT -> "sign_threat"
        WarningSign.NEW_NUMBER_FAMILY -> "sign_new_number"
        WarningSign.URGENCY -> "sign_urgency"
        WarningSign.HAS_LINK -> "sign_has_link"
    }

    /** Text shared to the app (ACTION_SEND text/plain): EXTRA_TEXT, else EXTRA_SUBJECT. */
    fun fromShare(text: String?, subject: String?): String? =
        (text?.trim()?.takeIf { it.isNotEmpty() } ?: subject?.trim()?.takeIf { it.isNotEmpty() })?.take(MAX_SHARED_CHARS)

    /** A shared document can be huge; the check reads 2,000 characters, the field keeps a little more. */
    const val MAX_SHARED_CHARS = 10_000
}

data class AntivirusUi(val ppTitleKey: String, val found: List<String>, val showSuggestion: Boolean, val ppNeedsAction: Boolean)

object AntivirusPresenter {
    /** Bitdefender referral link: Arif to send. Until then the plain Play Store page. */
    val REFERRAL_URL_PLACEHOLDER: String? = null
    const val BITDEFENDER_PACKAGE = "com.bitdefender.security"

    fun suggestionUrl(): String = REFERRAL_URL_PLACEHOLDER ?: "https://play.google.com/store/apps/details?id=$BITDEFENDER_PACKAGE"

    fun present(pp: PlayProtect, installed: Set<String>, antivirus: Set<String>, labels: Map<String, String>): AntivirusUi {
        val found = installed.filter { it in antivirus }.map { labels[it] ?: it }.sorted()
        val title = when (pp) {
            PlayProtect.ON -> "av_pp_on"
            PlayProtect.OFF -> "av_pp_off"
            PlayProtect.HARMFUL_APPS_FOUND -> "av_pp_harmful"
            PlayProtect.UNKNOWN -> "av_pp_unknown"
        }
        return AntivirusUi(title, found, found.isEmpty(), pp == PlayProtect.OFF || pp == PlayProtect.HARMFUL_APPS_FOUND)
    }
}

/** How the call screening service answers Android. It never rejects or blocks a call. */
data class ScreeningAnswer(val disallow: Boolean, val silence: Boolean, val warn: Boolean)

object CallResponses {
    fun of(d: CallDecision, enabled: Boolean): ScreeningAnswer = when {
        !enabled || d == CallDecision.Allow -> ScreeningAnswer(false, false, false)
        d == CallDecision.Silence -> ScreeningAnswer(false, true, true)
        else -> ScreeningAnswer(false, false, true)
    }
}
