package com.mecres.security.risk

import com.mecres.security.model.PlayProtect

/**
 * Play Integrity playProtectVerdict (decoded on the Worker, section 7).
 * CHECK AT BUILD: value meanings against Google's current Play Integrity docs.
 * POSSIBLE_RISK means Play Protect is turned off; MEDIUM/HIGH mean harmful apps were found.
 */
object PlayProtectVerdicts {
    fun map(verdict: String?): PlayProtect = when (verdict) {
        "NO_ISSUES", "NO_DATA" -> PlayProtect.ON
        "POSSIBLE_RISK" -> PlayProtect.OFF
        "MEDIUM_RISK", "HIGH_RISK" -> PlayProtect.HARMFUL_APPS_FOUND
        else -> PlayProtect.UNKNOWN
    }
}
