package com.mecres.security.model

import com.mecres.core.telemetry.EventCatalogue
import com.mecres.core.telemetry.EventSpec
import com.mecres.core.telemetry.PropType

/**
 * PostHog event catalogue for Security Advisor (section 16). Never package names, app labels,
 * numbers, pasted text or Wi-Fi names.
 */
object SecurityEvents {
    val catalogue = EventCatalogue(
        listOf(
            EventSpec("app_opened"),
            EventSpec("onboarding_done"),
            EventSpec("countries_selected", mapOf("count" to PropType.INT)),
            EventSpec("overlay_permission_granted"),
            EventSpec("call_screening_enabled"),
            EventSpec("scan_completed", mapOf("finding_count_bucket" to PropType.STRING)),
            EventSpec("finding_shown", mapOf("type" to PropType.STRING, "severity" to PropType.STRING)),
            EventSpec("finding_fixed", mapOf("type" to PropType.STRING)),
            EventSpec("uninstall_tapped"),
            EventSpec("safety_help_opened", mapOf("country" to PropType.STRING)),
            EventSpec("scam_check_run", mapOf("result" to PropType.STRING)),
            EventSpec("password_interview_done", mapOf("recommendation" to PropType.STRING)),
            EventSpec("antivirus_card_tapped"),
            EventSpec("checklist_step_done", mapOf("country" to PropType.STRING)),
        ),
    )

    fun countBucket(count: Int): String = when {
        count <= 0 -> "0"
        count == 1 -> "1"
        count <= 3 -> "2-3"
        count <= 10 -> "4-10"
        else -> "11+"
    }
}
