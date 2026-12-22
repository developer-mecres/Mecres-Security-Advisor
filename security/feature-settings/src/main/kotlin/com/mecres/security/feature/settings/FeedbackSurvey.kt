package com.mecres.security.feature.settings

import java.net.HttpURLConnection
import java.net.URL

/**
 * Sends feedback to the PostHog surveys of the Security Advisor project (411101) as headless
 * "survey sent" events. It is the person's own Send, so it does not depend on
 * the share-data setting. The text is already scrubbed by [Feedback.request]. Random distinct id,
 * no person profile, no geoip.
 */
object FeedbackSurvey {
    const val TOKEN = "phc_w9zCwQXgMoNWKWizM2EJtmCHfiWr9MttMb2W7LAzQVeH"
    const val URL_CAPTURE = "https://eu.i.posthog.com/capture/"
    const val FEEDBACK_SURVEY = "01a29a64-00f1-0000-bf58-1408b65a63d0"
    const val RATING_SURVEY = "01a29a64-0382-0000-8e20-cd51a4690bf9"
    const val Q_RATING = "1281fb14-d38d-4e91-836c-cd95cc186442"
    const val Q_MESSAGE = "7db2e846-2fab-426e-a593-cc825af1a5f2"

    /** Mood index 0 happy, 1 angry: the same two smileys in every Mecres app. */
    fun mood(mood: Int?): String? = when (mood) { 0 -> "Happy"; 1 -> "Angry"; else -> null }

    /** The request bodies to post: a feedback event when there is text, a rating event for a mood. */
    fun bodies(mood: Int?, text: String, version: String, id: String): List<String> {
        val out = ArrayList<String>(2)
        if (text.isNotBlank()) {
            out += event(
                FEEDBACK_SURVEY, "$id-f", version,
                questions = """[{"id":"$Q_MESSAGE","question":"What would you like to tell us?"}]""",
                responseKey = Q_MESSAGE, response = text.trim(),
            )
        }
        mood(mood)?.let {
            out += event(
                RATING_SURVEY, "$id-r", version,
                questions = """[{"id":"$Q_RATING","question":"How is Security Advisor working for you?"}]""",
                responseKey = Q_RATING, response = it,
            )
        }
        return out
    }

    private fun event(survey: String, submission: String, version: String, questions: String, responseKey: String, response: String) =
        """{"api_key":"$TOKEN","event":"survey sent","distinct_id":"${esc(submission)}","properties":{""" +
            """"${'$'}survey_id":"$survey","${'$'}survey_submission_id":"${esc(submission)}","${'$'}survey_completed":true,""" +
            """"${'$'}survey_questions":$questions,"${'$'}survey_response_$responseKey":"${esc(response)}",""" +
            """"app_version":"${esc(version)}","platform":"android","${'$'}process_person_profile":false,"${'$'}geoip_disable":true}}"""

    internal fun esc(s: String): String = buildString {
        for (c in s) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append("\\u%04x".format(c.code))
            else -> append(c)
        }
    }

    /** Blocking; call off the main thread. True when PostHog accepted it. */
    fun post(body: String): Boolean =
        runCatching {
            val c = URL(URL_CAPTURE).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 10_000
                c.readTimeout = 10_000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                c.responseCode == 200
            } finally {
                c.disconnect()
            }
        }.getOrDefault(false)
}
