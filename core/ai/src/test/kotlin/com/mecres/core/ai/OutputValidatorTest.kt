package com.mecres.core.ai

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class OutputValidatorTest {
    private val allowed = setOf("urgency", "asks_for_code", "link_shortener")

    @Test fun `keeps only reasons from the fixed list, at most three`() {
        val out = OutputValidator.reasons(listOf("urgency", "made_up", "asks_for_code", "link_shortener", "urgency"), allowed, max = 3)
        assertThat(out).containsExactly("urgency", "asks_for_code", "link_shortener").inOrder()
    }

    @Test fun `free text from the model is thrown away`() {
        assertThat(OutputValidator.reasons(listOf("This is definitely a scam!!"), allowed, 3)).isEmpty()
    }

    @Test fun `scores outside 0 to 1 are invalid`() {
        assertThat(OutputValidator.score(1.2f)).isNull()
        assertThat(OutputValidator.score(Float.NaN)).isNull()
        assertThat(OutputValidator.score(0.7f)).isEqualTo(0.7f)
    }
}
