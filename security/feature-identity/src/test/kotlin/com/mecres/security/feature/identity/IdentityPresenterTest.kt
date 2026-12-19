package com.mecres.security.feature.identity

import com.google.common.truth.Truth.assertThat
import com.mecres.security.identity.IdentityCatalogue
import org.junit.Test

class IdentityPresenterTest {
    private val cat = IdentityCatalogue.bundled()

    @Test fun `India shows its 3 steps then the 5 common ones`() {
        val s = IdentityPresenter.items(cat, "IN", done = setOf("IN:aadhaar", "common:g2"), passwordManagerFound = false)
        assertThat(s.items.map { it.key }).containsExactly(
            "IN:aadhaar", "IN:in_sims", "IN:in_chakshu", "common:g2", "common:wa", "common:bk", "common:pm", "common:fmd",
        ).inOrder()
        assertThat(s.done).isEqualTo(2)
        assertThat(s.total).isEqualTo(8)
        assertThat(s.noStepNote).isFalse()
    }

    @Test fun `country steps show their source, common ones don't`() {
        val s = IdentityPresenter.items(cat, "IN", emptySet(), false)
        assertThat(s.items.first().source).isEqualTo("uidai.gov.in")
        assertThat(s.items.last().source).isNull()
    }

    @Test fun `password manager row opens the interview unless one is found`() {
        assertThat(IdentityPresenter.items(cat, "IN", emptySet(), false).items.first { it.key == "common:pm" }.opensPasswordSafety).isTrue()
        val found = IdentityPresenter.items(cat, "IN", emptySet(), passwordManagerFound = true).items.first { it.key == "common:pm" }
        assertThat(found.done).isTrue()
    }

    @Test fun `countries without confirmed steps show the note and only the common steps`() {
        val s = IdentityPresenter.items(cat, "BD", emptySet(), false)
        assertThat(s.noStepNote).isTrue()
        assertThat(s.items).hasSize(5)
    }

    @Test fun `source shows the host only`() {
        assertThat(IdentityPresenter.host("https://consumer.ftc.gov/articles/credit-freezes-and-fraud-alerts")).isEqualTo("consumer.ftc.gov")
        assertThat(IdentityPresenter.host("https://www.cifas.org.uk/pr")).isEqualTo("cifas.org.uk")
    }
}
