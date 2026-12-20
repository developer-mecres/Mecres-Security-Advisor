package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.FindingType
import org.junit.Test

class FixActionsTest {
    @Test fun `each finding opens the exact place to fix it`() {
        assertThat(FixActions.primary(FindingType.SIDELOADED)).isEqualTo(FixAction.UNINSTALL)
        assertThat(FixActions.primary(FindingType.ACCESSIBILITY)).isEqualTo(FixAction.ACCESSIBILITY_SETTINGS)
        assertThat(FixActions.primary(FindingType.NOTIFICATION_ACCESS)).isEqualTo(FixAction.NOTIFICATION_ACCESS_SETTINGS)
        assertThat(FixActions.primary(FindingType.SMS_READ)).isEqualTo(FixAction.APP_DETAILS)
        assertThat(FixActions.primary(FindingType.ODD_SENSOR_ACCESS)).isEqualTo(FixAction.APP_DETAILS)
        assertThat(FixActions.primary(FindingType.INSTALL_UNKNOWN_APPS)).isEqualTo(FixAction.UNKNOWN_SOURCES_FOR_APP)
        assertThat(FixActions.primary(FindingType.USB_DEBUGGING)).isEqualTo(FixAction.DEVELOPER_OPTIONS)
        assertThat(FixActions.primary(FindingType.DEVELOPER_OPTIONS)).isEqualTo(FixAction.DEVELOPER_OPTIONS)
        assertThat(FixActions.primary(FindingType.NO_SCREEN_LOCK)).isEqualTo(FixAction.SECURITY_SETTINGS)
        assertThat(FixActions.primary(FindingType.OLD_SECURITY_PATCH)).isEqualTo(FixAction.SYSTEM_UPDATE)
        assertThat(FixActions.primary(FindingType.NO_ANTIVIRUS)).isEqualTo(FixAction.PLAY_PROTECT)
        assertThat(FixActions.primary(FindingType.SIM_CHANGED)).isEqualTo(FixAction.SAFETY_HELP)
        assertThat(FixActions.primary(FindingType.OPEN_WIFI)).isEqualTo(FixAction.WIFI_SETTINGS)
    }

    @Test fun `every finding type has an action`() {
        FindingType.entries.forEach { assertThat(FixActions.primary(it)).isNotNull() }
    }

    @Test fun `uninstall always goes through Android's own dialog`() {
        assertThat(FixAction.UNINSTALL.needsUserConfirmInSystemDialog).isTrue()
    }
}
