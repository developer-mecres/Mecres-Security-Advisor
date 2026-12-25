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
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val findings: RoomFindingStore,
    snapshots: RoomSnapshotStore,
    checklist: ChecklistRepository,
    settings: SettingsRepository,
    private val catalogue: IdentityCatalogue,
    private val passwordManagers: PasswordManagerDetector,
    private val checkNow: CheckNow,
    private val snoozes: FixSnoozeStore,
) : ViewModel() {

    private val _events = MutableSharedFlow<ScanResult>(extraBufferCapacity = 1)
    val checked: SharedFlow<ScanResult> = _events

    private val _failed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** "Check now" didn't finish (Android gave no app list, storage full): the screen says so. */
    val checkFailed: SharedFlow<Unit> = _failed

    /** Bumped by "Not now" and on resume, so expired snoozes and "today" are worked out again. */
    private val refreshed = MutableStateFlow(0L)

    val state: StateFlow<HomeState?> = combine(
        findings.observe(), snapshots.observe(), checklist.observe(), settings.settings,
        combine(snoozes.until, refreshed) { until, _ -> until.orEmpty() },
    ) { f, apps, done, s, until ->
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
            trusted = apps.filter { it.userTrusted }.map { it.packageName }.toSet(),
            snoozed = FixSnooze.active(until, System.currentTimeMillis()),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _saveFailed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** "Not now" couldn't be saved. */
    val saveFailed: SharedFlow<Unit> = _saveFailed

    init {
        viewModelScope.launch(Dispatchers.IO) { guarded("load-snoozes") { snoozes.load() } }
    }

    /** "Not now": hides the fix for [FixSnooze.PERIOD]. */
    fun notNow(item: FixItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = guarded("not-now") {
                if (item is FixItem.FromFinding) {
                    findings.dismiss(item.finding.id, Instant.now().plus(FixSnooze.PERIOD))
                } else {
                    snoozes.snooze(item.key, System.currentTimeMillis())
                }
            }
            if (!ok) _saveFailed.tryEmit(Unit)
        }
    }

    /** Call when the screen resumes. */
    fun refresh() { refreshed.update { it + 1 } }

    private suspend fun guarded(operation: String, block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        HandledErrors.report(operation, e)
        false
    }

    /** Before the offline review an exception here crashed the app (viewModelScope has no handler). */
    fun checkNow() {
        viewModelScope.launch {
            try {
                _events.tryEmit(checkNow.run())
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                HandledErrors.report("check-now", e)
                _failed.tryEmit(Unit)
            }
        }
    }

    private fun format(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
}
