package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import org.junit.Test
import java.time.Duration

class SafetyScoreTest {
    private fun f(sev: Severity, subject: String = sev.name, state: FindingState = FindingState.OPEN, ageMin: Long = 0) =
        Finding(FindingType.SIDELOADED, subject, sev, state, T0.minus(Duration.ofMinutes(ageMin)), T0)

    @Test fun `no findings is 10`() {
        assertThat(SafetyScore.compute(emptyList(), 0, 5).score).isEqualTo(10)
    }

    @Test fun `weights are 3, 1_5 and 0_5`() {
        assertThat(SafetyScore.compute(listOf(f(Severity.P1)), 0, 5).score).isEqualTo(7)
        assertThat(SafetyScore.compute(listOf(f(Severity.P2), f(Severity.P2, "b")), 0, 5).score).isEqualTo(7)
        assertThat(SafetyScore.compute(listOf(f(Severity.P3), f(Severity.P3, "b")), 0, 5).score).isEqualTo(9)
    }

    @Test fun `halves round up`() {
        assertThat(SafetyScore.compute(listOf(f(Severity.P1), f(Severity.P3)), 0, 5).score).isEqualTo(7)
    }

    @Test fun `floored at zero`() {
        val many = (1..5).map { f(Severity.P1, "s$it") }
        assertThat(SafetyScore.compute(many, 0, 5).score).isEqualTo(0)
    }

    @Test fun `fixed and dismissed findings do not count`() {
        val list = listOf(f(Severity.P1, state = FindingState.FIXED), f(Severity.P1, "b", FindingState.DISMISSED))
        assertThat(SafetyScore.compute(list, 0, 5).score).isEqualTo(10)
    }

    @Test fun `self-ticked steps add up to one point and never pass 10`() {
        assertThat(SafetyScore.compute(listOf(f(Severity.P1)), ticked = 5, total = 5).score).isEqualTo(8)
        assertThat(SafetyScore.compute(listOf(f(Severity.P1)), ticked = 10, total = 5).score).isEqualTo(8)
        assertThat(SafetyScore.compute(emptyList(), ticked = 5, total = 5).score).isEqualTo(10)
        assertThat(SafetyScore.compute(listOf(f(Severity.P2)), ticked = 3, total = 6).score).isEqualTo(9)
    }

    @Test fun `next fix is the most serious open finding, oldest first`() {
        val list = listOf(f(Severity.P3, "x", ageMin = 100), f(Severity.P1, "new", ageMin = 1), f(Severity.P1, "old", ageMin = 50))
        assertThat(SafetyScore.compute(list, 0, 5).nextFix!!.subject).isEqualTo("old")
    }

    @Test fun `no next fix when all is well`() {
        assertThat(SafetyScore.compute(emptyList(), 0, 5).nextFix).isNull()
    }

    @Test fun `ordered fix list for the home screen`() {
        val list = listOf(f(Severity.P3, "x"), f(Severity.P2, "y"), f(Severity.P1, "z"))
        assertThat(SafetyScore.compute(list, 0, 5).fixes.map { it.subject }).containsExactly("z", "y", "x").inOrder()
    }
}
