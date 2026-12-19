package com.mecres.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mecres.core.designsystem.MecresTheme

/** Rounded card in the prototype's style. */
@Composable
fun MecresCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MecresTheme.colors.card,
        contentColor = MecresTheme.colors.text,
    ) {
        Column(Modifier.padding(MecresTheme.sizes.pad), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

/** Small uppercase group label ("Appearance", "Needed", ...). */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(top = 8.dp, start = 4.dp).semantics { heading() },
        style = MaterialTheme.typography.labelMedium,
        color = MecresTheme.colors.label,
    )
}

/** Amber notice used for warnings (never red: Arif). */
@Composable
fun AmberBox(text: String, modifier: Modifier = Modifier, icon: ImageVector = Icons.Filled.Info) {
    Row(
        modifier
            .fillMaxWidth()
            .background(MecresTheme.colors.amberCont, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MecresTheme.colors.onAmber)
        Text(text, color = MecresTheme.colors.onAmber, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun PrimaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, amber: Boolean = false, enabled: Boolean = true) {
    val c = MecresTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = maxOf(48.dp, MecresTheme.sizes.button)),
        colors = if (amber) ButtonDefaults.buttonColors(containerColor = c.amberBtn, contentColor = c.onAmberBtn) else ButtonDefaults.buttonColors(),
    ) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun SecondaryButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = maxOf(48.dp, MecresTheme.sizes.button))) {
        if (icon != null) { Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label)
    }
}

@Composable
fun QuietButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) { Text(label) }
}

/** A tappable row with a title, a line under it and a chevron. */
@Composable
fun NavRow(title: String, subtitle: String?, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = MecresTheme.sizes.compactRow)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = MecresTheme.colors.pri)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MecresTheme.colors.sub)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MecresTheme.colors.sub)
    }
}

/** A settings row with a switch; the whole row toggles (48 dp target). */
@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = MecresTheme.sizes.compactRow)
            // toggleable, not clickable: TalkBack then reads "on" or "off" for the whole row.
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MecresTheme.colors.sub)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
@Composable
fun PermissionRow(
    title: String,
    description: String,
    actionLabel: String,
    state: PermissionState,
    strings: PermissionRowStrings,
    onAction: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = MecresTheme.colors
    Row(
        modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = c.sub)
        }
        when (state) {
            PermissionState.Ask -> OutlinedButton(onClick = onAction, modifier = Modifier.heightIn(min = 48.dp)) { Text(actionLabel) }
            PermissionState.Done -> StatusPill(strings.done, c.okCont, c.onOk, Modifier.semantics { stateDescription = strings.done })
            PermissionState.PleaseCheck -> Column(horizontalAlignment = Alignment.End) {
                Text(strings.pleaseCheck, style = MaterialTheme.typography.labelSmall, color = c.sub)
                TextButton(onClick = onConfirm, modifier = Modifier.heightIn(min = 48.dp)) { Text(strings.confirm) }
            }
            PermissionState.UserConfirmed -> StatusPill(strings.userConfirmed, c.card2, c.sub)
        }
    }
}

@Composable
fun StatusPill(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier = modifier.background(bg, RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        color = fg,
        style = MaterialTheme.typography.labelMedium,
    )
}

/** Filter chips row (Apps filter, sensors, samples). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ChoiceChips(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            androidx.compose.material3.FilterChip(
                selected = i == selected,
                onClick = { onSelect(i) },
                label = { Text(label) },
                modifier = Modifier.heightIn(min = 48.dp),
            )
        }
    }
}
