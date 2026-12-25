package com.mecres.security.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.SecondaryButton
import com.mecres.security.alerts.FixIntents
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.data.SettingsRepository
import com.mecres.security.device.AndroidDeviceSource
import com.mecres.security.model.DeviceState
import com.mecres.security.model.PermFlag
import com.mecres.security.resources.R
import com.mecres.security.risk.FixAction
import com.mecres.security.risk.PatchAge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import javax.inject.Inject

data class DeviceRow(
    val kind: Kind,
    val warn: Boolean,
    val unknown: Boolean = false,
    val monthsOld: Int = 0,
    val patch: LocalDate? = null,
    val apps: List<String> = emptyList(),
) {
    enum class Kind { SCREEN_LOCK, SECURITY_UPDATE, DEVELOPER_OPTIONS, USB_DEBUGGING, INSTALL_UNKNOWN, WIFI_WARNINGS }
}

/** Device checks screen (prototype "devices"). */
object DeviceChecksPresenter {
    fun rows(d: DeviceState, appsAllowedToInstall: List<String>, wifiWarningsOn: Boolean, today: LocalDate): List<DeviceRow> = listOf(
        DeviceRow(DeviceRow.Kind.SCREEN_LOCK, warn = d.screenLockSecure == false, unknown = d.screenLockSecure == null),
        DeviceRow(
            DeviceRow.Kind.SECURITY_UPDATE,
            warn = PatchAge.severity(d.securityPatch, today) != null,
            unknown = d.securityPatch == null,
            monthsOld = d.securityPatch?.let { ChronoUnit.MONTHS.between(it, today).toInt() } ?: 0,
            patch = d.securityPatch,
        ),
        DeviceRow(DeviceRow.Kind.DEVELOPER_OPTIONS, warn = d.developerOptions == true, unknown = d.developerOptions == null),
        DeviceRow(DeviceRow.Kind.USB_DEBUGGING, warn = d.usbDebugging == true, unknown = d.usbDebugging == null),
        DeviceRow(DeviceRow.Kind.INSTALL_UNKNOWN, warn = appsAllowedToInstall.isNotEmpty(), apps = appsAllowedToInstall),
        DeviceRow(DeviceRow.Kind.WIFI_WARNINGS, warn = !wifiWarningsOn),
    )
}

@HiltViewModel
class DeviceChecksViewModel @Inject constructor(
    private val device: AndroidDeviceSource,
    snapshots: RoomSnapshotStore,
    settings: SettingsRepository,
) : ViewModel() {
    private val live = MutableStateFlow<DeviceState?>(null)

    val rows: StateFlow<List<DeviceRow>> = combine(live, snapshots.observe(), settings.settings) { d, apps, s ->
        if (d == null) emptyList() else DeviceChecksPresenter.rows(
            d, apps.filter { PermFlag.INSTALL_UNKNOWN in it.flags }.map { it.label }, s.wifiWarnings, LocalDate.now(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Re-read on every screen visit: the user may have just changed a setting. */
    fun refresh() {
        viewModelScope.launch {
            try {
                live.value = device.read()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                HandledErrors.report("read-device", e)
            }
        }
    }
}

@Composable
fun DeviceChecksScreen(vm: DeviceChecksViewModel, onLeftForFix: (FixAction) -> Unit = {}) {
    // On every resume, so coming back from a settings page shows the new state.
    LifecycleResumeEffect(vm) {
        vm.refresh()
        onPauseOrDispose {}
    }
    val rows by vm.rows.collectAsStateWithLifecycle()
    DeviceChecksContent(rows, LocalTime.now(), onLeftForFix)
}

@Composable
fun DeviceChecksContent(rows: List<DeviceRow>, checkedAt: LocalTime, onLeftForFix: (FixAction) -> Unit = {}) {
    val context = LocalContext.current
    val c = MecresTheme.colors
    val warnCount = rows.count { it.warn }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (warnCount > 0) {
            Text(
                pluralStringResource(R.plurals.dev_summary, warnCount, warnCount, checkedAt.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))),
                color = c.sub,
            )
        }
        rows.forEach { row ->
            MecresCard {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.size(32.dp).background(if (row.warn) c.amberCont else c.pri, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (row.warn) Icons.Filled.Warning else Icons.Filled.Check, null, tint = if (row.warn) c.onAmber else c.onPri, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(title(row), style = MaterialTheme.typography.titleSmall)
                        Text(line(row), style = MaterialTheme.typography.bodySmall, color = c.sub)
                        action(row)?.let { (label, act) ->
                            SecondaryButton(label, { if (FixIntents.launch(context, FixIntents.forAction(context, act, null))) onLeftForFix(act) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun title(r: DeviceRow) = stringResource(
    when (r.kind) {
        DeviceRow.Kind.SCREEN_LOCK -> R.string.dev_screen_lock
        DeviceRow.Kind.SECURITY_UPDATE -> R.string.dev_update
        DeviceRow.Kind.DEVELOPER_OPTIONS -> R.string.dev_devopts
        DeviceRow.Kind.USB_DEBUGGING -> R.string.dev_usb
        DeviceRow.Kind.INSTALL_UNKNOWN -> R.string.dev_unknown
        DeviceRow.Kind.WIFI_WARNINGS -> R.string.dev_wifi
    },
)

@Composable
private fun line(r: DeviceRow): String {
    if (r.unknown) return stringResource(R.string.dev_unknown_value)
    val month = r.patch?.format(DateTimeFormatter.ofPattern("LLLL yyyy")).orEmpty()
    return when (r.kind) {
        DeviceRow.Kind.SCREEN_LOCK -> stringResource(if (r.warn) R.string.dev_screen_lock_off else R.string.dev_screen_lock_on)
        DeviceRow.Kind.SECURITY_UPDATE -> if (r.warn) stringResource(R.string.dev_update_old, month, r.monthsOld) else stringResource(R.string.dev_update_ok, month)
        DeviceRow.Kind.DEVELOPER_OPTIONS -> stringResource(if (r.warn) R.string.dev_devopts_on else R.string.dev_off)
        DeviceRow.Kind.USB_DEBUGGING -> stringResource(if (r.warn) R.string.dev_usb_on else R.string.dev_off)
        DeviceRow.Kind.INSTALL_UNKNOWN -> if (r.warn) stringResource(R.string.dev_unknown_allowed, r.apps.joinToString(", ")) else stringResource(R.string.dev_unknown_none)
        DeviceRow.Kind.WIFI_WARNINGS -> stringResource(if (r.warn) R.string.common_off else R.string.common_on)
    }
}

@Composable
private fun action(r: DeviceRow): Pair<String, FixAction>? {
    if (!r.warn) return null
    return when (r.kind) {
        DeviceRow.Kind.SCREEN_LOCK -> stringResource(R.string.common_open_settings) to FixAction.SECURITY_SETTINGS
        DeviceRow.Kind.SECURITY_UPDATE -> stringResource(R.string.dev_check_update) to FixAction.SYSTEM_UPDATE
        DeviceRow.Kind.DEVELOPER_OPTIONS, DeviceRow.Kind.USB_DEBUGGING -> stringResource(R.string.common_open_settings) to FixAction.DEVELOPER_OPTIONS
        DeviceRow.Kind.INSTALL_UNKNOWN -> stringResource(R.string.common_open_settings) to FixAction.UNKNOWN_SOURCES_FOR_APP
        DeviceRow.Kind.WIFI_WARNINGS -> null
    }
}
