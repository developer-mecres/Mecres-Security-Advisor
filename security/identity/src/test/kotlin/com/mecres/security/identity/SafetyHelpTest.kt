package com.mecres.security.identity

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SafetyHelpTest {
    private val catalogue = IdentityCatalogue.bundled()

    @Test fun `India lists the 1930 helpline and cybercrime_gov_in`() {
        val h = catalogue.help("IN")
        assertThat(h.helplines.map { it.number }).contains("1930")
        assertThat(h.helplines.first().url).isEqualTo("https://cybercrime.gov.in")
        assertThat(h.stepKeys).hasSize(4)
    }

    @Test fun `countries without their own help use the three general steps`() {
        assertThat(catalogue.help("DE").stepKeys).containsExactly("help_call_bank_card", "help_change_pw", "help_keep_proof").inOrder()
    }

    @Test fun `every country has next steps`() {
        catalogue.countries.forEach { assertThat(catalogue.help(it.iso).stepKeys).isNotEmpty() }
    }

    @Test fun `phone numbers become dial strings without spaces`() {
        assertThat(Dial.uri("0300 123 2040")).isEqualTo("tel:03001232040")
        assertThat(Dial.uri("1-888-495-8501")).isEqualTo("tel:18884958501")
        assertThat(Dial.uri("+91 1930")).isEqualTo("tel:+911930")
    }

    @Test fun `every helpline has a source`() {
        catalogue.countries.forEach { c ->
            catalogue.help(c.iso).helplines.forEach { assertThat(it.sourceUrl).startsWith("https://") }
        }
    }
}
