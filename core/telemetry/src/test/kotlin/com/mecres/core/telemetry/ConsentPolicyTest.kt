package com.mecres.core.telemetry

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ConsentPolicyTest {
    @Test fun `EU EEA and UK need an opt-in`() {
        listOf("DE", "FR", "IE", "PL", "SE", "NO", "IS", "LI", "GB", "AT", "CY", "MT").forEach {
            assertThat(ConsentPolicy.needsOptIn(it)).isTrue()
        }
    }

    @Test fun `everywhere else starts on`() {
        listOf("IN", "US", "CA", "AU", "MY", "AE", "PK", "CH", "TR").forEach {
            assertThat(ConsentPolicy.needsOptIn(it)).isFalse()
        }
    }

    @Test fun `region code is case insensitive and UK alias works`() {
        assertThat(ConsentPolicy.needsOptIn("gb")).isTrue()
        assertThat(ConsentPolicy.needsOptIn("UK")).isTrue()
    }

    @Test fun `unknown region asks, to be safe`() {
        assertThat(ConsentPolicy.needsOptIn(null)).isTrue()
        assertThat(ConsentPolicy.needsOptIn("")).isTrue()
    }

    @Test fun `initial consent follows the region`() {
        assertThat(ConsentPolicy.initial("IN")).isEqualTo(Consent.Granted)
        assertThat(ConsentPolicy.initial("DE")).isEqualTo(Consent.Unknown)
    }

    @Test fun `there are 31 opt-in regions (EU 27, EEA 3, UK)`() {
        assertThat(ConsentPolicy.optInRegions).hasSize(31)
    }
}
