package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.PlayProtect
import org.junit.Test

class PlayProtectVerdictsTest {
    @Test fun `verdict strings from the Worker map to Play Protect state`() {
        assertThat(PlayProtectVerdicts.map("NO_ISSUES")).isEqualTo(PlayProtect.ON)
        assertThat(PlayProtectVerdicts.map("NO_DATA")).isEqualTo(PlayProtect.ON)
        assertThat(PlayProtectVerdicts.map("POSSIBLE_RISK")).isEqualTo(PlayProtect.OFF)
        assertThat(PlayProtectVerdicts.map("MEDIUM_RISK")).isEqualTo(PlayProtect.HARMFUL_APPS_FOUND)
        assertThat(PlayProtectVerdicts.map("HIGH_RISK")).isEqualTo(PlayProtect.HARMFUL_APPS_FOUND)
    }

    @Test fun `unevaluated, missing or new values are unknown`() {
        assertThat(PlayProtectVerdicts.map("UNEVALUATED")).isEqualTo(PlayProtect.UNKNOWN)
        assertThat(PlayProtectVerdicts.map(null)).isEqualTo(PlayProtect.UNKNOWN)
        assertThat(PlayProtectVerdicts.map("SOMETHING_NEW")).isEqualTo(PlayProtect.UNKNOWN)
    }
}
