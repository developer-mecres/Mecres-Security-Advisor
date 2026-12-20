package com.mecres.security.identity

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ChecklistProgressTest {
    private val catalogue = IdentityCatalogue.bundled()

    @Test fun `progress counts country steps and common steps`() {
        val p = ChecklistProgress.of(catalogue, "IN", done = setOf("IN:aadhaar", "common:g2"))
        assertThat(p.total).isEqualTo(3 + 5)
        assertThat(p.done).isEqualTo(2)
    }

    @Test fun `common steps count once across countries`() {
        val p = ChecklistProgress.overall(catalogue, listOf("IN", "US"), done = setOf("common:g2", "US:eq"))
        assertThat(p.total).isEqualTo(3 + 3 + 5)
        assertThat(p.done).isEqualTo(2)
    }

    @Test fun `keys are country and step id`() {
        assertThat(ChecklistProgress.key("IN", "aadhaar")).isEqualTo("IN:aadhaar")
        assertThat(ChecklistProgress.commonKey("fmd")).isEqualTo("common:fmd")
    }
}
