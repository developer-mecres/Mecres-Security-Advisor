package com.mecres.security.feature.apps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.AmberBox
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.QuietButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.security.alerts.FixIntents
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.PermFlag
import com.mecres.security.resources.R
import com.mecres.security.risk.FixAction
import com.mecres.security.risk.InstallSource
import com.mecres.security.risk.SourceKind

/**
 * App details (prototype "appDetail"). Uninstall is pinned at the bottom and goes through
 * Android's own dialog. [onLeftForFix] runs when a system screen was opened; [onGone] when the
 * app shown has been removed.
 */
@Composable
fun AppDetailScreen(
    pkg: String,
    data: AppsData,
    trustedStores: Set<String>,
    onTrust: (String) -> Unit,
    onUntrust: (String) -> Unit = {},
    onLeftForFix: (String) -> Unit = {},
    onGone: () -> Unit = {},
) {
    val context = LocalContext.current
    val app = data.apps.firstOrNull { it.packageName == pkg }
    var seen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(app == null) { if (app != null) seen = true else if (seen) onGone() }
    if (app == null) return
    val flag = AppsPresenter.flagsBySubject(data.findings, if (app.userTrusted) setOf(pkg) else emptySet())[pkg]
    val open: (FixAction) -> Unit = { action ->
        if (FixIntents.launch(context, FixIntents.forAction(context, action, pkg))) onLeftForFix(pkg)
    }
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Header(app, InstallSource.describe(app, trustedStores))
            when {
                app.userTrusted -> AmberBox(stringResource(R.string.detail_trusted))
                flag == AppFlag.OUTSIDE_STORE -> AmberBox(stringResource(R.string.detail_note_unknown), icon = Icons.Filled.Warning)
                flag == AppFlag.ODD_ACCESS -> AmberBox(stringResource(R.string.finding_odd_body), icon = Icons.Filled.Warning)
            }
            Permissions(app) { open(turnOff(it)) }
            SecondaryButton(stringResource(R.string.common_open_settings), { open(FixAction.APP_DETAILS) }, Modifier.fillMaxWidth(), icon = Icons.Filled.Settings)
            if (app.userTrusted) {
                QuietButton(stringResource(R.string.detail_stop_trusting), { onUntrust(pkg) }, Modifier.fillMaxWidth())
            } else if (flag == AppFlag.OUTSIDE_STORE) {
                QuietButton(stringResource(R.string.detail_trust_app), { onTrust(pkg) }, Modifier.fillMaxWidth())
            }
        }
        PrimaryButton(
            stringResource(R.string.detail_uninstall), { open(FixAction.UNINSTALL) },
            Modifier.fillMaxWidth().padding(horizontal = MecresTheme.sizes.pad, vertical = 8.dp),
            icon = Icons.Filled.Delete, amber = flag == AppFlag.OUTSIDE_STORE,
        )
    }
}

/** Name, package name (names can be copied by another app; this can't) and where it came from. */
@Composable
private fun Header(app: AppSnapshot, source: SourceKind) {
    val c = MecresTheme.colors
    val small = MaterialTheme.typography.bodySmall
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        LetterAvatar(app.label, Modifier.size(52.dp))
        Column {
            Text(app.label, style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(
                    when (source) {
                        SourceKind.PLAY_STORE -> R.string.detail_from_play
                        SourceKind.OTHER_TRUSTED_STORE -> R.string.detail_from_other_store
                        SourceKind.PREINSTALLED -> R.string.detail_preinstalled
                        SourceKind.TRANSFERRED -> R.string.detail_transferred
                        SourceKind.OUTSIDE_STORE -> R.string.detail_outside_store
                    },
                ),
                color = c.sub, style = small,
            )
            Text(stringResource(R.string.detail_package, app.packageName), color = c.sub, style = small)
            (app.installer ?: app.initiatingInstaller)?.let { Text(stringResource(R.string.detail_installed_by, it), color = c.sub, style = small) }
        }
    }
}

@Composable
private fun Permissions(app: AppSnapshot, onTurnOff: (PermFlag) -> Unit) {
    val uses = PermFlag.entries.filter { it in app.flags }
    if (uses.isEmpty()) return
    val c = MecresTheme.colors
    MecresCard {
        Text(stringResource(R.string.detail_can_use), style = MaterialTheme.typography.labelLarge, color = c.label)
        uses.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(permTitle(p), style = MaterialTheme.typography.titleSmall)
                    Text(permDescription(p), color = c.sub, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(onClick = { onTurnOff(p) }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.detail_turn_off))
                }
            }
        }
        Text(stringResource(R.string.detail_turn_off_note), color = c.sub, style = MaterialTheme.typography.bodySmall)
    }
}

private fun turnOff(p: PermFlag): FixAction = when (p) {
    PermFlag.A11Y -> FixAction.ACCESSIBILITY_SETTINGS
    PermFlag.NOTIF -> FixAction.NOTIFICATION_ACCESS_SETTINGS
    PermFlag.INSTALL_UNKNOWN -> FixAction.UNKNOWN_SOURCES_FOR_APP
    else -> FixAction.APP_DETAILS
}
