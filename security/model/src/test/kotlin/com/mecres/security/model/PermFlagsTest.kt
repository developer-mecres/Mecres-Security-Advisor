package com.mecres.security.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PermFlagsTest {
    @Test fun `bits are stable because they are stored in the database`() {
        assertThat(PermFlag.SMS.bit).isEqualTo(1)
        assertThat(PermFlag.NOTIF.bit).isEqualTo(2)
        assertThat(PermFlag.A11Y.bit).isEqualTo(4)
        assertThat(PermFlag.MIC.bit).isEqualTo(8)
        assertThat(PermFlag.CAM.bit).isEqualTo(16)
        assertThat(PermFlag.LOC.bit).isEqualTo(32)
        assertThat(PermFlag.INSTALL_UNKNOWN.bit).isEqualTo(64)
    }

    @Test fun `set and check flags`() {
        val f = PermFlags.of(PermFlag.SMS, PermFlag.MIC)
        assertThat(PermFlag.SMS in f).isTrue()
        assertThat(PermFlag.MIC in f).isTrue()
        assertThat(PermFlag.CAM in f).isFalse()
        assertThat((f + PermFlag.CAM).bits).isEqualTo(1 or 8 or 16)
        assertThat(f.toSet()).containsExactly(PermFlag.SMS, PermFlag.MIC)
    }

    @Test fun `none is empty`() {
        assertThat(PermFlags.NONE.toSet()).isEmpty()
    }

    @Test fun `core risky accesses are sms notifications and accessibility`() {
        assertThat(PermFlag.coreRisky).containsExactly(PermFlag.SMS, PermFlag.NOTIF, PermFlag.A11Y)
        assertThat(PermFlag.sensors).containsExactly(PermFlag.MIC, PermFlag.CAM, PermFlag.LOC)
    }
}
