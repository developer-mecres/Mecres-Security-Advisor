package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SimFingerprintTest {
    private val jio = SimInfo(subscriptionId = 1, carrierId = 2018, countryIso = "in", cardId = 0, mccMnc = "405857")
    private val airtel = SimInfo(subscriptionId = 2, carrierId = 1892, countryIso = "in", cardId = 1, mccMnc = "40445")

    @Test fun `hash does not depend on order`() {
        assertThat(SimFingerprint.hash(listOf(jio, airtel))).isEqualTo(SimFingerprint.hash(listOf(airtel, jio)))
    }

    @Test fun `each SIM is a hex sha-256 and contains no SIM details`() {
        val h = SimFingerprint.hash(listOf(jio))!!
        assertThat(h).matches("v2:[0-9a-f]{64}")
        assertThat(h).doesNotContain("405857")
    }

    @Test fun `no SIM gives no hash`() {
        assertThat(SimFingerprint.hash(emptyList())).isNull()
    }

    @Test fun `country is case insensitive`() {
        assertThat(SimFingerprint.hash(listOf(jio.copy(countryIso = "IN")))).isEqualTo(SimFingerprint.hash(listOf(jio)))
    }

    @Test fun `first time stores without an alert`() {
        assertThat(SimChange.check(stored = null, current = SimFingerprint.hash(listOf(jio))))
            .isEqualTo(SimChange.Result.FirstSeen)
    }

    @Test fun `same SIMs is no change`() {
        val h = SimFingerprint.hash(listOf(jio))
        assertThat(SimChange.check(h, h)).isEqualTo(SimChange.Result.Same)
    }

    @Test fun `different SIM is a change`() {
        val before = SimFingerprint.hash(listOf(jio))
        val after = SimFingerprint.hash(listOf(jio.copy(carrierId = 9999, mccMnc = "40410")))
        assertThat(SimChange.check(before, after)).isEqualTo(SimChange.Result.Changed)
    }

    @Test fun `second SIM switched off and on again is not a change`() {
        val both = SimFingerprint.hash(listOf(jio, airtel))!!
        assertThat(SimChange.check(both, SimFingerprint.hash(listOf(jio)))).isEqualTo(SimChange.Result.Same)
        assertThat(SimChange.check(both, both)).isEqualTo(SimChange.Result.Same)
    }

    @Test fun `a carrier id renamed by Android is not a change`() {
        val h = SimFingerprint.hash(listOf(jio))
        assertThat(SimChange.check(h, SimFingerprint.hash(listOf(jio.copy(carrierId = 1))))).isEqualTo(SimChange.Result.Same)
    }

    @Test fun `a new SIM next to a known one is a change, and is remembered`() {
        val one = SimFingerprint.hash(listOf(jio))!!
        val two = SimFingerprint.hash(listOf(jio, airtel))!!
        assertThat(SimChange.check(one, two)).isEqualTo(SimChange.Result.Changed)
        assertThat(SimChange.check(SimChange.remember(one, two), two)).isEqualTo(SimChange.Result.Same)
    }

    @Test fun `a value in the old format is replaced quietly`() {
        assertThat(SimChange.check("a".repeat(64), SimFingerprint.hash(listOf(jio)))).isEqualTo(SimChange.Result.FirstSeen)
    }

    @Test fun `no SIM readable (removed, airplane mode, no permission) decides nothing and keeps the stored value`() {
        assertThat(SimChange.check(SimFingerprint.hash(listOf(jio)), null)).isEqualTo(SimChange.Result.NoReading)
    }
}
