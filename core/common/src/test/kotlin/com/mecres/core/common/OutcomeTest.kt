package com.mecres.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.concurrent.CancellationException

class OutcomeTest {
    @Test fun `a value comes back as Ok`() {
        assertThat(outcomeOf { 42 }).isEqualTo(Outcome.Ok(42))
    }

    @Test fun `an exception comes back as Failed with its type`() {
        val r = outcomeOf { error("boom") }
        assertThat(r).isInstanceOf(Outcome.Failed::class.java)
        assertThat((r as Outcome.Failed).reason).isEqualTo("IllegalStateException")
    }

    @Test fun `cancellation is rethrown, not turned into a failure`() {
        assertThrows(CancellationException::class.java) { outcomeOf { throw CancellationException("stop") } }
    }
}
