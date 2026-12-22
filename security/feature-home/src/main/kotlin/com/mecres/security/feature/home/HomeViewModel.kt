package com.mecres.security.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mecres.security.data.ChecklistRepository
import com.mecres.security.data.RoomFindingStore
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.data.SettingsRepository
import com.mecres.security.identity.ChecklistProgress
import com.mecres.security.identity.IdentityCatalogue
import com.mecres.security.passwords.PasswordManagerDetector
import com.mecres.security.risk.CheckNow
import com.mecres.security.risk.ScanResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    findings: RoomFindingStore,
    snapshots: RoomSnapshotStore,
    checklist: ChecklistRepository,
    settings: SettingsRepository,
    private val catalogue: IdentityCatalogue,
    private val passwordManagers: PasswordManagerDetector,
    private val checkNow: CheckNow,
) : ViewModel() {

    private val _events = MutableSharedFlow<ScanResult>(extraBufferCapacity = 1)
    val checked: SharedFlow<ScanResult> = _events

    private val _failed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** "Check now" didn't finish (Android gave no app list, storage full): the screen says so. */
    val checkFailed: SharedFlow<Unit> = _failed

    val state: StateFlow<HomeState?> = combine(findings.observe(), snapshots.observe(), checklist.observe(), settings.settings) { f, apps, done, s ->
        val countries = s.countries
        val progress = ChecklistProgress.overall(catalogue, countries, done)
        HomePresenter.build(
            findings = f,
            appCount = apps.size,
            ticked = progress.done,
            total = progress.total,
            findMyDeviceDone = ChecklistProgress.commonKey("fmd") in done,
            passwordManagerFound = passwordManagers.detect(apps.map { it.packageName }.toSet()).isNotEmpty() || ChecklistProgress.commonKey("pm") in done,
            lastCheck = s.lastCheckMillis?.let { format(it) } ?: "",
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Before the offline review an exception here crashed the app (viewModelScope has no handler). */
    fun checkNow() {
        viewModelScope.launch {
            try {
                _events.tryEmit(checkNow.run())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                _failed.tryEmit(Unit)
            }
        }
    }

    private fun format(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}
