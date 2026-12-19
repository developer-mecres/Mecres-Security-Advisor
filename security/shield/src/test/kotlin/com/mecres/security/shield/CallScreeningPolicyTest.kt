package com.mecres.security.shield

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CallScreeningPolicyTest {
    private fun policy(silence: Boolean = false, block: Set<String> = emptySet(), patterns: List<String> = listOf("+232", "+882")) =
        CallScreeningPolicy(userCountries = setOf("IN"), blocklist = block, scamPrefixes = patterns, silenceLikelyScams = silence)

    @Test fun `a local number is allowed with no warning`() {
        assertThat(policy().decide("+91 98765 43210")).isEqualTo(CallDecision.Allow)
        assertThat(policy().decide("09876543210")).isEqualTo(CallDecision.Allow)
    }

    @Test fun `a hidden number is allowed with no warning`() {
        assertThat(policy().decide(null)).isEqualTo(CallDecision.Allow)
        assertThat(policy().decide("")).isEqualTo(CallDecision.Allow)
    }

    @Test fun `a number on the user's own blocklist warns`() {
        assertThat(policy(block = setOf("+919876543210")).decide("+91 98765-43210")).isEqualTo(CallDecision.Warn)
    }

    @Test fun `a known spoof prefix from another country warns`() {
        assertThat(policy().decide("+232 76 123456")).isEqualTo(CallDecision.Warn)
    }

    @Test fun `an ordinary foreign number is allowed`() {
        assertThat(policy().decide("+44 20 7946 0000")).isEqualTo(CallDecision.Allow)
    }

    @Test fun `calls are only silenced when the user turned that on`() {
        assertThat(policy(silence = false).decide("+232 76 123456")).isEqualTo(CallDecision.Warn)
        assertThat(policy(silence = true).decide("+232 76 123456")).isEqualTo(CallDecision.Silence)
    }

    @Test fun `known scam prefixes apply in the user's own country too`() {
        val p = CallScreeningPolicy(setOf("IN"), emptySet(), listOf("+91140"), silenceLikelyScams = false)
        assertThat(p.decide("+91 140 1234567")).isEqualTo(CallDecision.Warn)
    }

    @Test fun `number normalising keeps the plus and digits only`() {
        assertThat(PhoneNumbers.normalize(" +91 (98765) 43-210 ")).isEqualTo("+919876543210")
    }
}
