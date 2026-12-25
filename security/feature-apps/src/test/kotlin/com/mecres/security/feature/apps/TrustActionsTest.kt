package com.mecres.security.feature.apps

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.Test

class TrustActionsTest {
    private val log = mutableListOf<String>()
    private val reported = mutableListOf<String>()

    private fun actions(saveFails: Boolean = false, scanFails: Boolean = false) = TrustActions(
        setTrusted = { pkg, on -> check(!saveFails); log += "save $pkg $on" },
        rescan = { check(!scanFails); log += "scan" },
        report = { op, _ -> reported += op },
    )

    @Test fun `trust saves then rescans`() = runBlocking<Unit> {
        assertThat(actions().set("a", true)).isEqualTo(TrustResult.DONE)
        assertThat(log).containsExactly("save a true", "scan").inOrder()
    }

    @Test fun `taking trust back saves again after a scan that was running`() = runBlocking<Unit> {
        actions().set("a", false)
        assertThat(log).containsExactly("save a false", "scan", "save a false", "scan").inOrder()
    }

    @Test fun `a failed save does not crash, is reported and does not scan`() = runBlocking<Unit> {
        assertThat(actions(saveFails = true).set("a", true)).isEqualTo(TrustResult.NOT_SAVED)
        assertThat(log).isEmpty()
        assertThat(reported).containsExactly("save-trust")
    }

    @Test fun `a failed scan does not crash and is reported`() = runBlocking<Unit> {
        assertThat(actions(scanFails = true).set("a", true)).isEqualTo(TrustResult.NOT_CHECKED)
        assertThat(reported).containsExactly("trust-rescan")
    }
}
