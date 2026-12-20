package com.mecres.security.feature.identity

import com.mecres.security.identity.ChecklistProgress
import com.mecres.security.identity.IdentityCatalogue

data class IdentityItem(
    val key: String,
    val titleKey: String,
    val bodyKey: String?,
    val source: String?,
    val done: Boolean,
    val opensPasswordSafety: Boolean = false,
)

data class IdentityList(val items: List<IdentityItem>, val done: Int, val total: Int, val noStepNote: Boolean)

/** Identity tab (prototype "identity"): country steps, then the steps for everyone. */
object IdentityPresenter {
    fun items(catalogue: IdentityCatalogue, iso: String, done: Set<String>, passwordManagerFound: Boolean): IdentityList {
        val country = catalogue.country(iso)
        val local = country?.steps.orEmpty().map {
            val key = ChecklistProgress.key(iso, it.id)
            IdentityItem(key, it.titleKey, it.bodyKey, host(it.sourceUrl), key in done)
        }
        val common = catalogue.commonSteps.map {
            val key = ChecklistProgress.commonKey(it.id)
            val isPm = it.id == "pm"
            IdentityItem(key, it.titleKey, null, null, key in done || (isPm && passwordManagerFound), opensPasswordSafety = isPm && !passwordManagerFound)
        }
        val all = local + common
        return IdentityList(all, all.count { it.done }, all.size, country?.noConfirmedStep == true)
    }

    fun host(url: String): String = url.substringAfter("://").substringBefore('/').removePrefix("www.")
}
