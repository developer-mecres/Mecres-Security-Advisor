package com.mecres.securityadvisor

import com.mecres.security.data.SettingsRepository
import com.mecres.security.risk.WatchState
import com.mecres.security.risk.WatchStore
import java.time.Instant

/** Change-watch state lives in Settings (sequence, boot count, last full scan). */
class SettingsWatchStore(private val repo: SettingsRepository) : WatchStore {
    override suspend fun load(): WatchState = repo.current().let {
        WatchState(it.lastSequence, it.bootCount, it.lastFullScanMillis?.let(Instant::ofEpochMilli))
    }

    override suspend fun save(state: WatchState) = repo.update {
        it.copy(lastSequence = state.lastSequence, bootCount = state.bootCount, lastFullScanMillis = state.lastFullScan?.toEpochMilli(), lastCheckMillis = state.lastFullScan?.toEpochMilli() ?: it.lastCheckMillis)
    }
}
