package com.mecres.security.risk

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.Duration

class ChangeWatchPolicyTest {
    @Test fun `first run ever does a full scan`() {
        assertThat(ChangeWatchPolicy.decide(WatchState(null, null, null), bootCount = 3, changed = null, now = T0))
            .isEqualTo(WatchAction.FullScan)
    }

    @Test fun `a reboot resets sequence numbers, so full scan`() {
        val s = WatchState(lastSequence = 40, bootCount = 3, lastFullScan = T0)
        assertThat(ChangeWatchPolicy.decide(s, bootCount = 4, changed = ChangedPackagesResult(2, listOf("a")), now = T0))
            .isEqualTo(WatchAction.FullScan)
    }

    @Test fun `no changes does nothing`() {
        val s = WatchState(40, 3, T0)
        assertThat(ChangeWatchPolicy.decide(s, 3, changed = null, now = T0.plus(Duration.ofMinutes(15))))
            .isEqualTo(WatchAction.Nothing)
    }

    @Test fun `a daily scan more than 26 hours late is caught up by the change watch`() {
        val s = WatchState(40, 3, T0)
        assertThat(ChangeWatchPolicy.decide(s, 3, changed = null, now = T0.plus(Duration.ofHours(25)))).isEqualTo(WatchAction.Nothing)
        assertThat(ChangeWatchPolicy.decide(s, 3, changed = null, now = T0.plus(Duration.ofHours(27)))).isEqualTo(WatchAction.FullScan)
    }

    @Test fun `changed packages are scanned alone`() {
        val s = WatchState(40, 3, T0)
        assertThat(ChangeWatchPolicy.decide(s, 3, ChangedPackagesResult(42, listOf("com.quickloan.pro")), T0))
            .isEqualTo(WatchAction.Partial(listOf("com.quickloan.pro"), newSequence = 42))
    }

    @Test fun `full scan on app open when the last one is older than 6 hours`() {
        val s = WatchState(40, 3, T0)
        assertThat(ChangeWatchPolicy.onAppOpen(s, T0.plus(Duration.ofHours(5)))).isFalse()
        assertThat(ChangeWatchPolicy.onAppOpen(s, T0.plus(Duration.ofHours(7)))).isTrue()
        assertThat(ChangeWatchPolicy.onAppOpen(WatchState(null, null, null), T0)).isTrue()
    }

    @Test fun `a last scan in the future (the clock was wrong) counts as overdue`() {
        val s = WatchState(40, 3, T0.plus(Duration.ofDays(300)))
        assertThat(ChangeWatchPolicy.decide(s, 3, changed = null, now = T0)).isEqualTo(WatchAction.FullScan)
        assertThat(ChangeWatchPolicy.onAppOpen(s, T0)).isTrue()
    }
}
