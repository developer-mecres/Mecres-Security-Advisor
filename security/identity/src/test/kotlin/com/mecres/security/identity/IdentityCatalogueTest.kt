package com.mecres.security.identity

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class IdentityCatalogueTest {
    private val catalogue = IdentityCatalogue.bundled()

    @Test fun `all 35 countries from the prototype are there`() {
        assertThat(catalogue.countries).hasSize(35)
        assertThat(catalogue.countries.map { it.iso }).containsAtLeast("IN", "US", "GB", "CA", "AU", "NZ", "MY", "PK", "BD", "LK", "AE", "EG")
    }

    @Test fun `China is not offered`() {
        assertThat(catalogue.countries.map { it.iso }).doesNotContain("CN")
    }

    @Test fun `every step names an official source and an id unique within its country`() {
        catalogue.countries.forEach { c ->
            assertThat(c.steps.map { it.id }.toSet()).hasSize(c.steps.size)
            c.steps.forEach { s ->
                assertThat(s.sourceUrl).startsWith("https://")
                assertThat(s.titleKey).isNotEmpty()
            }
        }
    }

    @Test fun `India has the Aadhaar lock and Sanchar Saathi steps`() {
        val ids = catalogue.country("IN")!!.steps.map { it.id }
        assertThat(ids).containsExactly("aadhaar", "in_sims", "in_chakshu").inOrder()
    }

    @Test fun `the US has the three credit freezes`() {
        assertThat(catalogue.country("US")!!.steps.map { it.id }).containsExactly("eq", "ex", "tu").inOrder()
    }

    @Test fun `countries without a confirmed step show the note and list no step`() {
        listOf("BD", "BH", "OM", "IL", "EG").forEach {
            val c = catalogue.country(it)!!
            assertThat(c.steps).isEmpty()
            assertThat(c.noConfirmedStep).isTrue()
        }
    }

    @Test fun `steps still marked confirm are reported before release`() {
        val pending = catalogue.releaseProblems()
        assertThat(pending.map { it.country }).containsAtLeast("ID", "PK", "ES", "IT", "BE", "DE")
    }

    @Test fun `common steps are shown for every country`() {
        assertThat(catalogue.commonSteps.map { it.id }).containsExactly("g2", "wa", "bk", "pm", "fmd").inOrder()
    }

    @Test fun `lookup is case insensitive`() {
        assertThat(catalogue.country("in")).isEqualTo(catalogue.country("IN"))
    }
}
