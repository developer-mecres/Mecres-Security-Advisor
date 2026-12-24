package com.mecres.security.feature.onboarding

import com.mecres.core.telemetry.ConsentPolicy
import com.mecres.core.ui.PermissionState

enum class Step { Welcome, Countries, Privacy, Permissions }

/** Battery Doctor style onboarding (Arif, 2026-12-19): welcome, countries, privacy, permissions. */
object OnboardingFlow {
    val steps = listOf(Step.Welcome, Step.Countries, Step.Privacy, Step.Permissions)

    /** Unknown region asks too: the safe side. */
    fun askConsent(region: String?): Boolean = ConsentPolicy.needsOptIn(region)

    /**
     * The consent to save when onboarding ends. [stored] matters because onboarding can be replayed
     * and the privacy policy opens on top of it: an earlier yes or no is kept unless the user
     * answers again here (review 2026-12-24, F1).
     */
    fun consentAtFinish(region: String?, chosen: Boolean?, stored: String): String = when {
        chosen == true -> "granted"
        chosen == false -> "denied"
        stored == "granted" || stored == "denied" -> stored
        askConsent(region) -> "unknown"
        else -> "granted"
    }

    fun canContinue(step: Step, countries: List<String>) = step != Step.Countries || countries.isNotEmpty()
}

enum class PermId { NOTIFICATIONS, OVERLAY, PHONE, BATTERY, AUTOSTART, SHORTCUTS }

data class PermStatus(
    val notifications: Boolean,
    val overlay: Boolean,
    val phone: Boolean,
    val unrestricted: Boolean,
    val isXiaomi: Boolean,
    val autostartConfirmed: Boolean,
    val shortcutsConfirmed: Boolean,
)

data class PermRow(val id: PermId, val state: PermissionState)
data class PermRows(val needed: List<PermRow>, val optional: List<PermRow>, val xiaomi: List<PermRow>)

object PermissionRows {
    /** [opened]: Xiaomi screens the user has opened this session (they can't be read back). */
    fun of(s: PermStatus, opened: Set<PermId> = emptySet()): PermRows {
        fun sys(id: PermId, on: Boolean) = PermRow(id, if (on) PermissionState.Done else PermissionState.Ask)
        fun self(id: PermId, confirmed: Boolean) = PermRow(
            id,
            when {
                confirmed -> PermissionState.UserConfirmed
                id in opened -> PermissionState.PleaseCheck
                else -> PermissionState.Ask
            },
        )
        return PermRows(
            needed = listOf(sys(PermId.NOTIFICATIONS, s.notifications)),
            optional = listOf(sys(PermId.OVERLAY, s.overlay), sys(PermId.PHONE, s.phone), sys(PermId.BATTERY, s.unrestricted)),
            xiaomi = if (!s.isXiaomi) emptyList() else listOf(self(PermId.AUTOSTART, s.autostartConfirmed), self(PermId.SHORTCUTS, s.shortcutsConfirmed)),
        )
    }
}
