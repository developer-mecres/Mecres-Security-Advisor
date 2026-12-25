package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import com.mecres.security.model.PlayProtect
import com.mecres.security.model.DeviceState
import com.mecres.security.model.FindingType
import com.mecres.security.model.SecurityConfig
import com.mecres.security.model.Severity
import com.mecres.security.model.WifiSecurity
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration
import java.time.LocalDate

class AccessWatchTest {
    private val snapshots = InMemorySnapshotStore()
    private var access = SpecialAccess(emptySet(), emptySet())
    private val watch = AccessWatch({ access }, snapshots)

    @Test fun `nothing before the first scan`() = runTest {
        access = SpecialAccess(setOf("com.a"), emptySet())
        assertThat(watch.changedPackages()).isEmpty()
    }

    @Test fun `access switched on or off is noticed, unchanged access is not`() = runTest {
        snapshots.replaceAll(listOf(app("on"), app("off", flags = setOf(PermFlag.NOTIF)), app("same", flags = setOf(PermFlag.A11Y)), app("none")))
        access = SpecialAccess(accessibility = setOf("on", "same"), notificationListeners = emptySet())
        assertThat(watch.changedPackages()).containsExactly("on", "off")
    }

    @Test fun `an app not scanned yet is left to the changed packages list`() = runTest {
        snapshots.replaceAll(listOf(app("a")))
        access = SpecialAccess(setOf("unknown"), emptySet())
        assertThat(watch.changedPackages()).isEmpty()
    }

    // ---- How serious a new grant is ----

    private fun severityOf(app: AppSnapshot, before: PermFlags?, installedDaysAgo: Long = 60): Severity {
        val input = ScanInput(
            apps = listOf(app), knownPackages = setOf(app.packageName),
            device = DeviceState(false, false, true, null, WifiSecurity.SECURED), config = SecurityConfig.Defaults,
            simChanged = false, playProtect = PlayProtect.ON, today = LocalDate.of(2026, 12, 19),
            previousFlags = if (before == null) emptyMap() else mapOf(app.packageName to before),
            now = T0.plus(Duration.ofDays(installedDaysAgo)),
        )
        return RiskEngine("own").evaluate(input).single { it.type == FindingType.ACCESSIBILITY }.severity
    }

    private val a11y = setOf(PermFlag.A11Y)

    @Test fun `accessibility newly given to an app from outside a store is serious`() {
        assertThat(severityOf(app("q", installer = null, flags = a11y), PermFlags.NONE)).isEqualTo(Severity.P1)
    }

    @Test fun `newly given to a store app is serious only when it was installed recently`() {
        assertThat(severityOf(app("q", flags = a11y), PermFlags.NONE, installedDaysAgo = 1)).isEqualTo(Severity.P1)
        assertThat(severityOf(app("q", flags = a11y), PermFlags.NONE, installedDaysAgo = 60)).isEqualTo(Severity.P2)
    }

    @Test fun `access it already had, an unknown past, or a trusted app stays P2`() {
        assertThat(severityOf(app("q", installer = null, flags = a11y), PermFlags.of(PermFlag.A11Y))).isEqualTo(Severity.P2)
        assertThat(severityOf(app("q", installer = null, flags = a11y), before = null)).isEqualTo(Severity.P2)
        assertThat(severityOf(app("q", installer = null, flags = a11y, trusted = true), PermFlags.NONE)).isEqualTo(Severity.P2)
    }
}
