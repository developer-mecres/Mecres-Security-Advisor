package com.mecres.security.feature.settings

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FeedbackSurveyTest {
    @Test fun `text goes to the feedback survey and a mood to the rating survey`() {
        val b = FeedbackSurvey.bodies(0, "Nice \"app\"\nthanks", "1.0", "fb-1")
        assertThat(b).hasSize(2)
        assertThat(b[0]).contains("\"survey sent\"")
        assertThat(b[0]).contains(FeedbackSurvey.FEEDBACK_SURVEY)
        assertThat(b[0]).contains("Nice \\\"app\\\"\\nthanks")
        assertThat(b[1]).contains(FeedbackSurvey.RATING_SURVEY)
        assertThat(b[1]).contains("Happy")
    }

    @Test fun `angry mood is Angry and no mood sends no rating`() {
        assertThat(FeedbackSurvey.bodies(1, "", "1.0", "x").single()).contains("Angry")
        assertThat(FeedbackSurvey.bodies(-1, "", "1.0", "x")).isEmpty()
        assertThat(FeedbackSurvey.bodies(null, "hi", "1.0", "x")).hasSize(1)
    }

    @Test fun `bodies have no person profile and no geoip`() {
        val b = FeedbackSurvey.bodies(0, "hi", "1.0", "x").joinToString()
        assertThat(b).contains("\"\$process_person_profile\":false")
        assertThat(b).contains("\"\$geoip_disable\":true")
    }
}
