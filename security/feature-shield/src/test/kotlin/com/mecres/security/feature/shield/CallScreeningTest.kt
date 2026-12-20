package com.mecres.security.feature.shield

import com.google.common.truth.Truth.assertThat
import com.mecres.security.shield.CallDecision
import org.junit.Test

class CallScreeningTest {
    @Test fun `allow lets the call ring as normal`() {
        val r = CallResponses.of(CallDecision.Allow, enabled = true)
        assertThat(r.disallow).isFalse(); assertThat(r.silence).isFalse(); assertThat(r.warn).isFalse()
    }

    @Test fun `warn keeps ringing and posts the warning`() {
        val r = CallResponses.of(CallDecision.Warn, enabled = true)
        assertThat(r.disallow).isFalse(); assertThat(r.silence).isFalse(); assertThat(r.warn).isTrue()
    }

    @Test fun `silence never rejects or blocks the call`() {
        val r = CallResponses.of(CallDecision.Silence, enabled = true)
        assertThat(r.disallow).isFalse(); assertThat(r.silence).isTrue(); assertThat(r.warn).isTrue()
    }

    @Test fun `switched off allows everything`() {
        val r = CallResponses.of(CallDecision.Warn, enabled = false)
        assertThat(r.warn).isFalse(); assertThat(r.silence).isFalse()
    }
}
