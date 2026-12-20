package com.mecres.security.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SecurityEventsTest {
    @Test fun `catalogue has the handoff events`() {
        assertThat(SecurityEvents.catalogue.names).containsAtLeast(
            "app_opened", "onboarding_done", "countries_selected", "overlay_permission_granted",
            "call_screening_enabled", "scan_completed", "finding_shown", "finding_fixed", "uninstall_tapped",
            "safety_help_opened", "scam_check_run", "password_interview_done", "antivirus_card_tapped",
            "checklist_step_done",
        )
    }

    @Test fun `no event can carry package names, labels, numbers, text or wifi names`() {
        val forbidden = setOf("package", "package_name", "label", "app", "number", "phone", "text", "ssid", "wifi_name", "url", "email")
        SecurityEvents.catalogue.specs.forEach { spec ->
            assertThat(spec.props.keys.intersect(forbidden)).isEmpty()
        }
    }

    @Test fun `countries_selected carries only a count`() {
        assertThat(SecurityEvents.catalogue.spec("countries_selected")!!.props.keys).containsExactly("count")
    }
}
