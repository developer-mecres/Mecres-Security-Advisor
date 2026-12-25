package com.mecres.security.feature.shield

import android.app.role.RoleManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.PinnedActionColumn
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.QuietButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.core.ui.StatusPill
import com.mecres.core.ui.SwitchRow
import com.mecres.security.alerts.FixIntents
import com.mecres.security.data.IntegrityStore
import com.mecres.security.data.RoomSnapshotStore
import com.mecres.security.data.SettingsRepository
import com.mecres.security.model.PlayProtect
import com.mecres.security.resources.R
import com.mecres.security.risk.PlayProtectVerdicts
import com.mecres.security.risk.SecurityConfigProvider
import com.mecres.security.shield.CallScreeningPolicy
import com.mecres.security.shield.ScamChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ScamShieldViewModel @Inject constructor(
    private val checker: ScamChecker,
    private val settings: SettingsRepository,
    private val config: SecurityConfigProvider,
) : ViewModel() {
    val result = MutableStateFlow<ScamUi?>(null)
    val warnCalls: StateFlow<Boolean> = settings.settings.map { it.warnScamCalls }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** The call warning is offered only once there are numbers to check calls against. */
    val hasNumberData: StateFlow<Boolean> = settings.settings.map { s ->
        CallScreeningPolicy(s.countries.toSet(), s.callBlocklist.toSet(), config.current().scamNumberPatterns, s.silenceScamCalls).hasNumberData
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private var running: Job? = null

    /** Only the latest request counts, so repeated taps do not queue up. */
    fun check(text: String) {
        if (text.isBlank()) return
        running?.cancel()
        running = viewModelScope.launch { result.value = ScamShieldPresenter.present(checker.check(text), text.length) }
    }

    fun clear() { running?.cancel(); result.value = null }
    fun setWarnCalls(on: Boolean) { viewModelScope.launch { settings.update { it.copy(warnScamCalls = on) } } }
}

fun hasScreeningRole(context: Context): Boolean =
    context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true

/** Scam shield (prototype "scam"). Paste or share in; everything is checked on the phone. */
@Composable
fun ScamShieldScreen(vm: ScamShieldViewModel, ui: ScamUi?, warnCalls: Boolean, sharedText: String?) {
    val context = LocalContext.current
    val c = MecresTheme.colors
    var text by rememberSaveable(sharedText) { mutableStateOf(sharedText.orEmpty()) }
    val hasNumbers by vm.hasNumberData.collectAsState()
    var roleHeld by rememberSaveable { mutableStateOf(hasScreeningRole(context)) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        roleHeld = hasScreeningRole(context)
        vm.setWarnCalls(roleHeld)
    }
    // Check stays on screen however long the pasted text or the result is.
    val actions: @Composable ColumnScope.() -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(stringResource(R.string.scam_check), { vm.check(text) }, Modifier.weight(1f), enabled = text.isNotBlank())
            if (text.isNotEmpty() || ui != null) QuietButton(stringResource(R.string.scam_clear), { text = ""; vm.clear() })
        }
    }
    PinnedActionColumn(MecresTheme.sizes.pad, 12.dp, actions) {
        if (hasNumbers) {
            com.mecres.core.ui.SectionLabel(stringResource(R.string.scam_calls))
            MecresCard {
                SwitchRow(stringResource(R.string.scam_calls_warn), stringResource(R.string.scam_calls_note), warnCalls && roleHeld, onChange = { on ->
                    if (on && !roleHeld) {
                        val rm = context.getSystemService(RoleManager::class.java)
                        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                    } else vm.setWarnCalls(on)
                })
                if (warnCalls && !roleHeld) Text(stringResource(R.string.scam_calls_role_needed), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
        }
        com.mecres.core.ui.SectionLabel(stringResource(R.string.scam_check_title))
        MecresCard {
            Text(stringResource(R.string.scam_check_body), color = c.sub)
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 220.dp), placeholder = { Text(stringResource(R.string.scam_paste_hint)) })
            Text(stringResource(R.string.scam_on_phone), color = c.sub, style = MaterialTheme.typography.bodySmall)
        }
        if (ui != null) ScamResultCard(ui)
    }
}

@Composable
fun ScamResultCard(ui: ScamUi) {
    val c = MecresTheme.colors
    Column(
        Modifier.fillMaxWidth().background(if (ui.isScam) c.amberCont else c.card, RoundedCornerShape(18.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val fg = if (ui.isScam) c.onAmber else c.text
        Text(com.mecres.security.feature.shield.key(ui.titleKey), color = fg, style = MaterialTheme.typography.titleLarge)
        CheckRow(stringResource(R.string.scam_signs), key(ui.signsBadgeKey), ui.signLineKeys.map { key(it) }, fg)
        CheckRow(stringResource(R.string.scam_ai), key(ui.aiBadgeKey), listOf(key(ui.aiLineKey)), fg)
        ui.cutAt?.let { Text(stringResource(R.string.scam_cut_note, it), color = fg, style = MaterialTheme.typography.bodySmall) }
        Text(stringResource(R.string.scam_disclaimer), color = fg, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun CheckRow(title: String, badge: String, lines: List<String>, fg: androidx.compose.ui.graphics.Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = fg, style = MaterialTheme.typography.titleSmall)
            StatusPill(badge, MecresTheme.colors.card2, fg)
        }
        lines.forEach { Text(it, color = fg) }
    }
}

@android.annotation.SuppressLint("DiscouragedApi")
@Composable
internal fun key(name: String): String {
    val res = androidx.compose.ui.platform.LocalResources.current
    val pkg = LocalContext.current.packageName
    val id = remember(name, res) { res.getIdentifier(name, "string", pkg) }
    return if (id == 0) name else res.getString(id)
}

data class AntivirusData(val pp: PlayProtect, val installed: Set<String>, val labels: Map<String, String>, val checkedToday: Boolean)

@HiltViewModel
class AntivirusViewModel @Inject constructor(
    integrity: IntegrityStore,
    snapshots: RoomSnapshotStore,
    private val config: SecurityConfigProvider,
) : ViewModel() {
    val data: StateFlow<AntivirusData> = combine(integrity.observe(), snapshots.observe()) { r, apps ->
        val checkedToday = r != null && java.time.Duration.between(r.checkedAt, java.time.Instant.now()).toHours() < 24
        AntivirusData(PlayProtectVerdicts.map(r?.playProtect), apps.map { it.packageName }.toSet(), apps.associate { it.packageName to it.label }, checkedToday)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AntivirusData(PlayProtect.UNKNOWN, emptySet(), emptyMap(), false))

    fun ui(d: AntivirusData) = AntivirusPresenter.present(d.pp, d.installed, config.current().antivirusPackages, d.labels)
}

/** Antivirus check (prototype "av"). Bitdefender sits apart from alerts, with the commission said plainly. */
@Composable
fun AntivirusScreen(data: AntivirusData, ui: AntivirusUi, onSuggestionTapped: () -> Unit) {
    val context = LocalContext.current
    val c = MecresTheme.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MecresCard {
            Text(key(ui.ppTitleKey), style = MaterialTheme.typography.titleMedium)
            if (data.checkedToday) Text(stringResource(R.string.av_pp_server), color = c.sub, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.av_pp_body), color = c.sub)
            if (ui.ppNeedsAction) SecondaryButton(stringResource(R.string.av_pp_open), { FixIntents.launch(context, FixIntents.playProtect()) })
        }
        MecresCard {
            if (ui.found.isEmpty()) {
                Text(stringResource(R.string.av_none), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.av_none_sub), color = c.sub)
            } else {
                Text(stringResource(R.string.av_found, ui.found.joinToString(", ")), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (ui.showSuggestion) {
            com.mecres.core.ui.SectionLabel(stringResource(R.string.av_extra))
            MecresCard {
                Text("Bitdefender Mobile Security", style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.av_bd_sub), color = c.sub)
                SecondaryButton(stringResource(R.string.av_see_play), {
                    onSuggestionTapped()
                    FixIntents.launch(context, FixIntents.browser(AntivirusPresenter.suggestionUrl()))
                }, icon = Icons.AutoMirrored.Filled.OpenInNew)
                Text(stringResource(R.string.av_commission), color = c.sub, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
