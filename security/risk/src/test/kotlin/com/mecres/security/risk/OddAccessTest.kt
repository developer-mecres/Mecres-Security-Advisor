package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.OddPermissionHint
import com.mecres.security.model.PermFlag
import org.junit.Test

class OddAccessTest {
    private val hints = listOf(
        OddPermissionHint(keywords = listOf("flashlight", "torch"), unexpected = setOf(PermFlag.MIC, PermFlag.LOC, PermFlag.NOTIF)),
        OddPermissionHint(keywords = listOf("calculator"), unexpected = setOf(PermFlag.MIC, PermFlag.CAM, PermFlag.LOC)),
    )

    @Test fun `flashlight with microphone and location is odd`() {
        val a = app("com.bright.torch", label = "Bright Torch", flags = setOf(PermFlag.MIC, PermFlag.LOC, PermFlag.NOTIF))
        assertThat(OddAccess.unexpected(a, hints)).containsExactly(PermFlag.MIC, PermFlag.LOC, PermFlag.NOTIF)
    }

    @Test fun `flashlight with only camera is fine (camera runs the flash)`() {
        val a = app("com.bright.torch", label = "Bright Torch", flags = setOf(PermFlag.CAM))
        assertThat(OddAccess.unexpected(a, hints)).isEmpty()
    }

    @Test fun `matching ignores case and checks label and package`() {
        val a = app("com.tools.calculator", label = "Calc Plus", flags = setOf(PermFlag.MIC))
        assertThat(OddAccess.unexpected(a, hints)).containsExactly(PermFlag.MIC)
        val b = app("com.x", label = "FLASHLIGHT", flags = setOf(PermFlag.LOC))
        assertThat(OddAccess.unexpected(b, hints)).containsExactly(PermFlag.LOC)
    }

    @Test fun `ordinary apps are not odd`() {
        val a = app("com.chatnow", label = "ChatNow", flags = setOf(PermFlag.MIC, PermFlag.CAM, PermFlag.NOTIF))
        assertThat(OddAccess.unexpected(a, hints)).isEmpty()
    }
}
