package com.mecres.security.feature.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.AmberBox
import com.mecres.core.ui.ChoiceChips
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.NavRow
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.QuietButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.security.alerts.FixIntents
import com.mecres.security.data.RoomFindingStore
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.PermFlag
import com.mecres.security.risk.SecurityConfigProvider
import com.mecres.security.resources.R
import com.mecres.security.risk.CheckNow
import com.mecres.security.risk.FixAction
import com.mecres.security.risk.InstallSource
import com.mecres.security.risk.SourceKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppsData(val apps: List<AppSnapshot>, val findings: List<Finding>)

@HiltViewModel
class AppsViewModel @Inject constructor(
    findings: RoomFindingStore,
    private val snapshots: RoomSnapshotStore,
    private val config: SecurityConfigProvider,
    private val checkNow: CheckNow,
) : ViewModel() {
    val data: StateFlow<AppsData> = combine(snapshots.observe(), findings.observe()) { a, f -> AppsData(a, f) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppsData(emptyList(), emptyList()))

    fun trustedStores() = config.current().trustedStores

    /** "I trust this app": the finding drops to P3 and the daily reminder stops (section 6). */
    fun trust(pkg: String) {
        viewModelScope.launch {
            snapshots.setUserTrusted(pkg, true)
            checkNow.run()
        }
    }
}

@Composable
fun permTitle(f: PermFlag) = stringResource(
    when (f) {
        PermFlag.SMS -> R.string.perm_sms; PermFlag.NOTIF -> R.string.perm_notif; PermFlag.A11Y -> R.string.perm_acc
        PermFlag.MIC -> R.string.perm_mic; PermFlag.CAM -> R.string.perm_cam; PermFlag.LOC -> R.string.perm_loc
        PermFlag.INSTALL_UNKNOWN -> R.string.dev_unknown
    },
)

@Composable
fun permDescription(f: PermFlag) = stringResource(
    when (f) {
        PermFlag.SMS -> R.string.perm_sms_d; PermFlag.NOTIF -> R.string.perm_notif_d; PermFlag.A11Y -> R.string.perm_acc_d
        PermFlag.MIC -> R.string.perm_mic_d; PermFlag.CAM -> R.string.perm_cam_d; PermFlag.LOC -> R.string.perm_loc_d
        PermFlag.INSTALL_UNKNOWN -> R.string.dev_unknown
    },
)

@Composable
fun LetterAvatar(label: String, modifier: Modifier = Modifier) {
    val c = MecresTheme.colors
    Box(modifier.size(40.dp).background(c.cont, CircleShape), contentAlignment = Alignment.Center) {
        Text(AppsPresenter.letter(label), color = c.onCont, style = MaterialTheme.typography.titleMedium)
    }
}

/** Apps tab (prototype "apps"). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(data: AppsData, onOpen: (String) -> Unit, onSensors: () -> Unit) {
    val c = MecresTheme.colors
    var filter by rememberSaveable { mutableIntStateOf(0) }
    val rows = remember(data, filter) { AppsPresenter.list(data.apps, data.findings, AppFilter.entries[filter]) }
    // Lazy: a phone can have 300+ apps.
    androidx.compose.foundation.lazy.LazyColumn(
        Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(MecresTheme.sizes.pad),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { Text(stringResource(R.string.apps_body), color = c.sub) }
        item { ChoiceChips(
            listOf(stringResource(R.string.apps_chip_all), stringResource(R.string.apps_chip_sms), stringResource(R.string.apps_chip_notif), stringResource(R.string.apps_chip_acc)),
            filter, { filter = it },
        ) }
        items(rows, key = { it.pkg }) { row ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp).background(c.card, RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button) { onOpen(row.pkg) }.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LetterAvatar(row.label)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(row.label, style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.tags.forEach { t ->
                            Text(
                                permTitle(t),
                                Modifier.background(if (row.flag != null) c.amberCont else c.card2, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp),
                                color = if (row.flag != null) c.onAmber else c.sub, style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    row.flag?.let {
                        Text(stringResource(if (it == AppFlag.OUTSIDE_STORE) R.string.apps_not_play else R.string.apps_flashlight), color = c.amber, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = c.sub, modifier = Modifier.align(Alignment.CenterVertically))
            }
        }
        item { MecresCard { NavRow(stringResource(R.string.apps_sensors), stringResource(R.string.apps_sensors_sub), onSensors, icon = Icons.Filled.Mic) } }
    }
}

/** App details (prototype "appDetail"). Uninstall goes through Android's own dialog. */
@Composable
fun AppDetailScreen(pkg: String, data: AppsData, trustedStores: Set<String>, onTrust: (String) -> Unit) {
    val context = LocalContext.current
    val c = MecresTheme.colors
    val app = data.apps.firstOrNull { it.packageName == pkg } ?: return
    val flag = AppsPresenter.flagsBySubject(data.findings)[pkg]
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LetterAvatar(app.label, Modifier.size(52.dp))
            Column {
                Text(app.label, style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(
                        when (InstallSource.describe(app, trustedStores)) {
                            SourceKind.PLAY_STORE -> R.string.detail_from_play
                            SourceKind.OTHER_TRUSTED_STORE -> R.string.detail_from_other_store
                            SourceKind.PREINSTALLED -> R.string.detail_preinstalled
                            SourceKind.TRANSFERRED, SourceKind.OUTSIDE_STORE -> R.string.detail_outside_store
                        },
                    ),
                    color = c.sub, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        when {
            app.userTrusted -> AmberBox(stringResource(R.string.detail_trusted))
            flag == AppFlag.OUTSIDE_STORE -> AmberBox(stringResource(R.string.detail_note_unknown), icon = Icons.Filled.Warning)
            flag == AppFlag.ODD_ACCESS -> AmberBox(stringResource(R.string.finding_odd_body), icon = Icons.Filled.Warning)
        }
        val uses = PermFlag.entries.filter { it in app.flags && it != PermFlag.INSTALL_UNKNOWN }
        if (uses.isNotEmpty()) {
            MecresCard {
                Text(stringResource(R.string.detail_can_use), style = MaterialTheme.typography.labelLarge, color = c.label)
                uses.forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(permTitle(p), style = MaterialTheme.typography.titleSmall)
                            Text(permDescription(p), color = c.sub, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { FixIntents.launch(context, FixIntents.forAction(context, turnOff(p), pkg)) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text(stringResource(R.string.detail_turn_off))
                        }
                    }
                }
                Text(stringResource(R.string.detail_turn_off_note), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
        }
        PrimaryButton(
            stringResource(R.string.detail_uninstall), { FixIntents.launch(context, FixIntents.forAction(context, FixAction.UNINSTALL, pkg)) },
            Modifier.fillMaxWidth(), icon = Icons.Filled.Delete, amber = flag == AppFlag.OUTSIDE_STORE,
        )
        SecondaryButton(stringResource(R.string.common_open_settings), { FixIntents.launch(context, FixIntents.forAction(context, FixAction.APP_DETAILS, pkg)) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Settings)
        if (flag == AppFlag.OUTSIDE_STORE && !app.userTrusted) QuietButton(stringResource(R.string.detail_trust_app), { onTrust(pkg) }, Modifier.fillMaxWidth())
    }
}

private fun turnOff(p: PermFlag): FixAction = when (p) {
    PermFlag.A11Y -> FixAction.ACCESSIBILITY_SETTINGS
    PermFlag.NOTIF -> FixAction.NOTIFICATION_ACCESS_SETTINGS
    else -> FixAction.APP_DETAILS
}

/** Mic, camera and location (prototype "sensors"). We see who is allowed, not live use. */
@Composable
fun SensorsScreen(data: AppsData, onOpen: (String) -> Unit) {
    val c = MecresTheme.colors
    var pick by rememberSaveable { mutableIntStateOf(0) }
    val sensor = PermFlag.sensors[pick]
    val rows = remember(data, pick) { AppsPresenter.sensor(data.apps, data.findings, sensor) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ChoiceChips(listOf(stringResource(R.string.sens_mic), stringResource(R.string.sens_cam), stringResource(R.string.sens_loc)), pick, { pick = it })
        Text(
            stringResource(
                when (sensor) { PermFlag.MIC -> R.string.sens_count_mic; PermFlag.CAM -> R.string.sens_count_cam; else -> R.string.sens_count_loc },
                rows.size,
            ),
            color = c.sub,
        )
        rows.forEach { r ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).background(c.card, RoundedCornerShape(18.dp)).clickable(role = Role.Button) { onOpen(r.pkg) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LetterAvatar(r.label)
                Column(Modifier.weight(1f)) {
                    Text(r.label, style = MaterialTheme.typography.titleSmall)
                    if (r.odd) Text(stringResource(R.string.finding_odd_body), color = c.amber, style = MaterialTheme.typography.bodySmall)
                }
                Text(stringResource(R.string.common_settings), color = c.pri, style = MaterialTheme.typography.labelLarge)
            }
        }
        Text(stringResource(R.string.sens_note), color = c.sub, style = MaterialTheme.typography.bodySmall)
    }
}
