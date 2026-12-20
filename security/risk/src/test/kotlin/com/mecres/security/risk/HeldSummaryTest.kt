package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HeldSummaryTest {
    @Test fun `one summary with the count when the window ends`() {
        val s = HeldSummary()
        s.hold(1L); s.hold(2L); s.hold(2L)
        assertThat(s.release()).isEqualTo(2)
        assertThat(s.release()).isEqualTo(0)
    }

    @Test fun `findings fixed during the night are not counted`() {
        val s = HeldSummary()
        s.hold(1L); s.hold(2L)
        s.forget(1L)
        assertThat(s.release()).isEqualTo(1)
    }

    @Test fun `state survives a restart`() {
        val s = HeldSummary()
        s.hold(7L); s.hold(9L)
        val restored = HeldSummary.restore(s.save())
        assertThat(restored.release()).isEqualTo(2)
    }
}
