package com.mecres.security.feature.onboarding

import com.google.common.truth.Truth.assertThat
import com.mecres.core.ui.PermissionState
import org.junit.Test

class OnboardingFlowTest {
    @Test fun `an earlier answer survives a replay of onboarding`() {
        assertThat(OnboardingFlow.consentAtFinish("IN", chosen = null, stored = "denied")).isEqualTo("denied")
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = null, stored = "granted")).isEqualTo("granted")
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = null, stored = "denied")).isEqualTo("denied")
    }

    @Test fun `a new answer replaces the earlier one`() {
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = true, stored = "denied")).isEqualTo("granted")
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = false, stored = "granted")).isEqualTo("denied")
    }

    @Test fun `four steps everywhere, and the consent question only in the EU and UK`() {
        assertThat(OnboardingFlow.steps).containsExactly(Step.Welcome, Step.Countries, Step.Privacy, Step.Permissions).inOrder()
        assertThat(OnboardingFlow.askConsent("DE")).isTrue()
        assertThat(OnboardingFlow.askConsent("GB")).isTrue()
        assertThat(OnboardingFlow.askConsent("IN")).isFalse()
        assertThat(OnboardingFlow.askConsent(null)).isTrue()
    }

    @Test fun `outside the EU sharing starts on, inside it stays off until Allow`() {
        assertThat(OnboardingFlow.consentAtFinish("IN", chosen = null, stored = "unknown")).isEqualTo("granted")
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = null, stored = "unknown")).isEqualTo("unknown")
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = true, stored = "unknown")).isEqualTo("granted")
        assertThat(OnboardingFlow.consentAtFinish("FR", chosen = false, stored = "unknown")).isEqualTo("denied")
    }

    @Test fun `continue from countries needs at least one`() {
        assertThat(OnboardingFlow.canContinue(Step.Countries, emptyList())).isFalse()
        assertThat(OnboardingFlow.canContinue(Step.Countries, listOf("IN"))).isTrue()
        assertThat(OnboardingFlow.canContinue(Step.Welcome, emptyList())).isTrue()
    }
}

class PermissionRowsTest {
    private val none = PermStatus(notifications = false, overlay = false, phone = false, unrestricted = false, isXiaomi = false, autostartConfirmed = false, shortcutsConfirmed = false)

    @Test fun `notifications is the only needed row`() {
        val r = PermissionRows.of(none)
        assertThat(r.needed.map { it.id }).containsExactly(PermId.NOTIFICATIONS)
        assertThat(r.optional.map { it.id }).containsExactly(PermId.OVERLAY, PermId.PHONE, PermId.BATTERY).inOrder()
        assertThat(r.xiaomi).isEmpty()
    }

    @Test fun `granted rows turn green Done`() {
        val r = PermissionRows.of(none.copy(notifications = true, phone = true))
        assertThat(r.needed.single().state).isEqualTo(PermissionState.Done)
        assertThat(r.optional.first { it.id == PermId.PHONE }.state).isEqualTo(PermissionState.Done)
        assertThat(r.optional.first { it.id == PermId.OVERLAY }.state).isEqualTo(PermissionState.Ask)
    }

    @Test fun `xiaomi rows can't be read, so they ask the user to check, then show their answer`() {
        val r = PermissionRows.of(none.copy(isXiaomi = true))
        assertThat(r.xiaomi.map { it.id }).containsExactly(PermId.AUTOSTART, PermId.SHORTCUTS).inOrder()
        assertThat(r.xiaomi.all { it.state == PermissionState.Ask }).isTrue()
        assertThat(PermissionRows.of(none.copy(isXiaomi = true), opened = setOf(PermId.AUTOSTART)).xiaomi.first().state).isEqualTo(PermissionState.PleaseCheck)
        assertThat(PermissionRows.of(none.copy(isXiaomi = true, autostartConfirmed = true)).xiaomi.first().state).isEqualTo(PermissionState.UserConfirmed)
    }
}
