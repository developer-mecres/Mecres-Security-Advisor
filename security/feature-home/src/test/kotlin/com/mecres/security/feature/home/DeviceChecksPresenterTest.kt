package com.mecres.security.feature.home

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.DeviceState
import com.mecres.security.model.WifiSecurity
import org.junit.Test
import java.time.LocalDate

class DeviceChecksPresenterTest {
    private val today = LocalDate.of(2026, 12, 19)

    @Test fun `prototype example - four settings could be safer`() {
        val rows = DeviceChecksPresenter.rows(
            DeviceState(developerOptions = true, usbDebugging = true, screenLockSecure = true, securityPatch = LocalDate.of(2026, 3, 5), wifi = WifiSecurity.SECURED),
            appsAllowedToInstall = listOf("Chrome"), wifiWarningsOn = true, today = today,
        )
        assertThat(rows.map { it.kind }).containsExactly(
            DeviceRow.Kind.SCREEN_LOCK, DeviceRow.Kind.SECURITY_UPDATE, DeviceRow.Kind.DEVELOPER_OPTIONS,
            DeviceRow.Kind.USB_DEBUGGING, DeviceRow.Kind.INSTALL_UNKNOWN, DeviceRow.Kind.WIFI_WARNINGS,
        ).inOrder()
        assertThat(rows.count { it.warn }).isEqualTo(4)
        assertThat(rows.first { it.kind == DeviceRow.Kind.SECURITY_UPDATE }.monthsOld).isEqualTo(9)
    }

    @Test fun `a recent patch and everything off is all good`() {
        val rows = DeviceChecksPresenter.rows(
            DeviceState(false, false, true, today.minusDays(10), WifiSecurity.SECURED), emptyList(), wifiWarningsOn = true, today = today,
        )
        assertThat(rows.none { it.warn }).isTrue()
    }

    @Test fun `unknown values are shown as unknown, not as a warning`() {
        val rows = DeviceChecksPresenter.rows(DeviceState(null, null, null, null, WifiSecurity.UNKNOWN), emptyList(), true, today)
        assertThat(rows.none { it.warn }).isTrue()
        assertThat(rows.first { it.kind == DeviceRow.Kind.SCREEN_LOCK }.unknown).isTrue()
    }

    @Test fun `switched-off Wi-Fi warnings is a warning row`() {
        val rows = DeviceChecksPresenter.rows(DeviceState(false, false, true, today, WifiSecurity.SECURED), emptyList(), wifiWarningsOn = false, today = today)
        assertThat(rows.first { it.kind == DeviceRow.Kind.WIFI_WARNINGS }.warn).isTrue()
    }
}
