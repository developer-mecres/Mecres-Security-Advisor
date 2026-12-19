package com.mecres.security.identity

/** Countries the user lives in: up to 3, at least 1 (section 9). */
data class CountrySelection(val picked: List<String>) {
    data class Toggle(val selection: CountrySelection, val refusedOverLimit: Boolean)

    fun toggle(iso: String): Toggle {
        val code = iso.uppercase()
        return when {
            code in picked && picked.size > 1 -> Toggle(CountrySelection(picked - code), false)
            code in picked -> Toggle(this, false)
            picked.size >= MAX -> Toggle(this, true)
            else -> Toggle(CountrySelection(picked + code), false)
        }
    }

    companion object {
        const val MAX = 3

        /** SIM country first (getSimCountryIso), else the phone's locale region. */
        fun initial(simIso: String?, localeRegion: String?, available: List<String>): CountrySelection {
            val pick = listOfNotNull(simIso, localeRegion).map { it.uppercase() }.firstOrNull { it in available }
            return CountrySelection(listOfNotNull(pick))
        }
    }
}

object CountrySearch {
    /** [names] maps ISO to the name shown; default is the English name from the catalogue key. */
    fun filter(countries: List<CountryContent>, query: String, name: (CountryContent) -> String = { englishNames[it.iso] ?: it.iso }): List<CountryContent> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return countries
        return countries.filter { name(it).lowercase().contains(q) }
    }

    val englishNames = mapOf(
        "IN" to "India", "US" to "United States", "GB" to "United Kingdom", "CA" to "Canada", "AU" to "Australia",
        "NZ" to "New Zealand", "IE" to "Ireland", "DE" to "Germany", "FR" to "France", "ES" to "Spain", "IT" to "Italy",
        "PT" to "Portugal", "NL" to "Netherlands", "BE" to "Belgium", "CH" to "Switzerland", "AT" to "Austria",
        "SE" to "Sweden", "NO" to "Norway", "DK" to "Denmark", "FI" to "Finland", "MY" to "Malaysia", "ID" to "Indonesia",
        "PK" to "Pakistan", "BD" to "Bangladesh", "LK" to "Sri Lanka", "AE" to "United Arab Emirates", "SA" to "Saudi Arabia",
        "QA" to "Qatar", "KW" to "Kuwait", "BH" to "Bahrain", "OM" to "Oman", "JO" to "Jordan", "IL" to "Israel",
        "TR" to "Turkey", "EG" to "Egypt",
    )
}

data class Progress(val done: Int, val total: Int)

/** Self-ticked steps (stored in checklist_state). Common steps are shared by all countries. */
object ChecklistProgress {
    fun key(iso: String, stepId: String) = "${iso.uppercase()}:$stepId"
    fun commonKey(stepId: String) = "common:$stepId"

    fun of(catalogue: IdentityCatalogue, iso: String, done: Set<String>): Progress = overall(catalogue, listOf(iso), done)

    fun overall(catalogue: IdentityCatalogue, countries: List<String>, done: Set<String>): Progress {
        val keys = countries.flatMap { iso -> catalogue.country(iso)?.steps.orEmpty().map { key(iso, it.id) } } +
            catalogue.commonSteps.map { commonKey(it.id) }
        return Progress(keys.count { it in done }, keys.size)
    }
}
