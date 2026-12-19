package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.PermFlag
import org.junit.Test

class PermissionMapperTest {
    @Test fun `sms read or receive maps to SMS`() {
        assertThat(PermissionMapper.flags(setOf("android.permission.READ_SMS")).toSet()).containsExactly(PermFlag.SMS)
        assertThat(PermissionMapper.flags(setOf("android.permission.RECEIVE_SMS")).toSet()).containsExactly(PermFlag.SMS)
    }

    @Test fun `sending sms alone is not reading`() {
        assertThat(PermissionMapper.flags(setOf("android.permission.SEND_SMS")).toSet()).isEmpty()
    }

    @Test fun `mic camera and any location`() {
        val f = PermissionMapper.flags(
            setOf(
                "android.permission.RECORD_AUDIO", "android.permission.CAMERA",
                "android.permission.ACCESS_COARSE_LOCATION",
            ),
        )
        assertThat(f.toSet()).containsExactly(PermFlag.MIC, PermFlag.CAM, PermFlag.LOC)
        assertThat(PermissionMapper.flags(setOf("android.permission.ACCESS_FINE_LOCATION")).toSet()).containsExactly(PermFlag.LOC)
        assertThat(PermissionMapper.flags(setOf("android.permission.ACCESS_BACKGROUND_LOCATION")).toSet()).containsExactly(PermFlag.LOC)
    }

    @Test fun `accessibility notification access and install unknown come from other sources`() {
        val f = PermissionMapper.flags(
            granted = emptySet(), accessibilityEnabled = true, notificationListener = true, canInstallUnknown = true,
        )
        assertThat(f.toSet()).containsExactly(PermFlag.A11Y, PermFlag.NOTIF, PermFlag.INSTALL_UNKNOWN)
    }
}
