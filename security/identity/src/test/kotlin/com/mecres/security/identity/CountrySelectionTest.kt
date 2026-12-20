package com.mecres.security.identity

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CountrySelectionTest {
    private val all = IdentityCatalogue.bundled().countries.map { it.iso }

    @Test fun `SIM country is preselected`() {
        assertThat(CountrySelection.initial(simIso = "in", localeRegion = "US", available = all).picked).containsExactly("IN")
    }

    @Test fun `locale region is used when there is no SIM`() {
        assertThat(CountrySelection.initial(simIso = null, localeRegion = "GB", available = all).picked).containsExactly("GB")
    }

    @Test fun `unsupported region preselects nothing`() {
        assertThat(CountrySelection.initial(simIso = "cn", localeRegion = null, available = all).picked).isEmpty()
    }

    @Test fun `up to 3 countries, the fourth is refused with a warning`() {
        var s = CountrySelection(listOf("IN"))
        s = s.toggle("US").selection
        s = s.toggle("GB").selection
        val r = s.toggle("CA")
        assertThat(r.selection.picked).containsExactly("IN", "US", "GB").inOrder()
        assertThat(r.refusedOverLimit).isTrue()
    }

    @Test fun `the last country cannot be removed`() {
        val r = CountrySelection(listOf("IN")).toggle("IN")
        assertThat(r.selection.picked).containsExactly("IN")
    }

    @Test fun `removing a country works when another stays`() {
        val r = CountrySelection(listOf("IN", "US")).toggle("IN")
        assertThat(r.selection.picked).containsExactly("US")
        assertThat(r.refusedOverLimit).isFalse()
    }

    @Test fun `search matches names, ignoring case`() {
        val names = IdentityCatalogue.bundled().countries
        assertThat(CountrySearch.filter(names, "unit").map { it.iso }).containsExactly("US", "GB", "AE")
        assertThat(CountrySearch.filter(names, "").size).isEqualTo(35)
    }
}
