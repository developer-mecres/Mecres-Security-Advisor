package com.mecres.security.identity

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate

@Serializable
data class IdentityStep(
    val id: String,
    @SerialName("title_key") val titleKey: String,
    @SerialName("body_key") val bodyKey: String,
    val url: String? = null,
    @SerialName("source_url") val sourceUrl: String,
    @SerialName("verified_on") val verifiedOn: String? = null,
)

@Serializable
data class Helpline(
    val id: String,
    @SerialName("name_key") val nameKey: String,
    /** Translated line under the name (web address etc.), when there is one. */
    @SerialName("web_key") val webKey: String? = null,
    val number: String? = null,
    val url: String? = null,
    @SerialName("source_url") val sourceUrl: String,
    @SerialName("verified_on") val verifiedOn: String? = null,
)

@Serializable
data class CountryContent(
    val iso: String,
    @SerialName("no_confirmed_step") val noConfirmedStep: Boolean = false,
    val steps: List<IdentityStep> = emptyList(),
    val helplines: List<Helpline> = emptyList(),
    @SerialName("help_step_keys") val helpStepKeys: List<String> = emptyList(),
)

/** Steps shown for every country (two-step logins, password manager, Find My Device). */
data class CommonStep(val id: String, val titleKey: String)

data class HelpContent(val stepKeys: List<String>, val helplines: List<Helpline>)

data class ReleaseProblem(val country: String, val itemId: String, val reason: String)

@Serializable
private data class Index(
    val countries: List<String>,
    val common: List<String>,
    @SerialName("common_keys") val commonKeys: Map<String, String>,
    @SerialName("generic_help") val genericHelp: List<String>,
)

/**
 * Country checklists and Get safety help (section 9). Bundled from resources/identity; a signed
 * remote config copy can replace it (S10). Text is in Android string resources by key.
 */
class IdentityCatalogue(
    val countries: List<CountryContent>,
    val commonSteps: List<CommonStep>,
    private val genericHelpKeys: List<String>,
) {
    private val byIso = countries.associateBy { it.iso }

    fun country(iso: String): CountryContent? = byIso[iso.uppercase()]

    fun help(iso: String): HelpContent {
        val c = country(iso) ?: return HelpContent(genericHelpKeys, emptyList())
        return HelpContent(c.helpStepKeys.ifEmpty { genericHelpKeys }, c.helplines)
    }

    /**
     * Items that can't ship yet: no verified date (marked "confirm" in research) or a check
     * older than [maxAgeDays]. Release CI fails while this is not empty (CHECK AT BUILD).
     */
    fun releaseProblems(today: LocalDate = LocalDate.now(), maxAgeDays: Long = 180): List<ReleaseProblem> {
        val out = mutableListOf<ReleaseProblem>()
        fun check(iso: String, id: String, verified: String?) {
            when {
                verified == null -> out += ReleaseProblem(iso, id, "not verified")
                LocalDate.parse(verified).plusDays(maxAgeDays).isBefore(today) -> out += ReleaseProblem(iso, id, "verified more than $maxAgeDays days ago")
            }
        }
        countries.forEach { c ->
            c.steps.forEach { check(c.iso, it.id, it.verifiedOn) }
            c.helplines.forEach { check(c.iso, it.id, it.verifiedOn) }
        }
        return out
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(index: String, files: (String) -> String): IdentityCatalogue {
            val idx = json.decodeFromString(Index.serializer(), index)
            val countries = idx.countries.map { json.decodeFromString(CountryContent.serializer(), files(it.lowercase())) }
            return IdentityCatalogue(countries, idx.common.map { CommonStep(it, idx.commonKeys.getValue(it)) }, idx.genericHelp)
        }

        fun bundled(): IdentityCatalogue {
            fun read(path: String) = requireNotNull(IdentityCatalogue::class.java.getResourceAsStream(path)) { "Missing $path" }
                .bufferedReader(Charsets.UTF_8).use { it.readText() }
            return parse(read("/identity/index.json")) { read("/identity/$it.json") }
        }
    }
}

object Dial {
    /** For ACTION_DIAL only; the app never places a call itself. */
    fun uri(number: String): String {
        val t = number.trim()
        val digits = t.filter { it.isDigit() }
        return "tel:" + (if (t.startsWith("+")) "+" else "") + digits
    }
}
