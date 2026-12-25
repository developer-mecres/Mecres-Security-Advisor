package com.mecres.security.feature.shield

import com.google.common.truth.Truth.assertThat
import com.mecres.security.shield.CallDecision
import com.mecres.security.shield.CallScreeningPolicy
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SafeScreeningTest {
    private val allow = CallResponses.of(CallDecision.Allow, false)
    private val silence = CallResponses.of(CallDecision.Silence, true)
    private val errors = mutableListOf<Throwable>()

    @Test fun `a good answer is passed through`() = runTest {
        assertThat(SafeScreening.answer(2_000, errors::add) { silence }).isEqualTo(silence)
        assertThat(errors).isEmpty()
    }

    @Test fun `any error lets the call ring and is reported`() = runTest {
        val r = SafeScreening.answer(2_000, errors::add) { error("settings unreadable") }
        assertThat(r).isEqualTo(allow)
        assertThat(errors).hasSize(1)
    }

    @Test fun `a slow decision lets the call ring`() = runTest {
        assertThat(SafeScreening.answer(2_000, errors::add) { delay(5_000); silence }).isEqualTo(allow)
    }

    @Test fun `without number data there is nothing to warn about`() {
        assertThat(CallScreeningPolicy(emptySet(), setOf(" "), listOf("1"), false).hasNumberData).isFalse()
        assertThat(CallScreeningPolicy(emptySet(), setOf("+911234567890"), emptyList(), false).hasNumberData).isTrue()
        assertThat(CallScreeningPolicy(emptySet(), emptySet(), listOf("+92"), false).hasNumberData).isTrue()
    }
}
