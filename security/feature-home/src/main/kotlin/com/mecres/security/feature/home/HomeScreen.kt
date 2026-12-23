package com.mecres.security.feature.home

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mecres.core.designsystem.MecresTheme
import com.mecres.core.ui.LocalScreenName
import com.mecres.core.ui.MecresCard
import com.mecres.core.ui.PrimaryButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.core.ui.SelfHealingText
import com.mecres.security.alerts.FindingTexts
import com.mecres.security.resources.R

/** Home tab: score ring, status, three tiles, next fix, Get safety help (prototype "home"). */
@Composable
fun HomeScreen(state: HomeState, onFix: (FixItem) -> Unit, onApps: () -> Unit, onCheckNow: () -> Unit, onSafetyHelp: () -> Unit) {
    val c = MecresTheme.colors
    val context = LocalContext.current
    val texts = androidx.compose.runtime.remember { FindingTexts(context) }
    androidx.compose.runtime.CompositionLocalProvider(LocalScreenName provides "home") {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(MecresTheme.sizes.pad),
            verticalArrangement = Arrangement.spacedBy(MecresTheme.sizes.gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ScoreRing(state.score, state.ringProgress)
            Text(
                if (state.fixes.isEmpty()) stringResource(R.string.home_status_good)
                else pluralStringResource(R.plurals.home_status_fixes, state.fixes.size, state.fixes.size),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Tile(state.appsChecked.toString(), stringResource(R.string.home_apps_checked), onApps, Modifier.weight(1f))
                Tile(state.needALook.toString(), stringResource(R.string.home_need_look), onApps, Modifier.weight(1f))
                Tile(state.lastCheck.ifEmpty { "–" }, stringResource(R.string.home_last_check), onCheckNow, Modifier.weight(1f))
            }
            val next = state.fixes.firstOrNull()
            if (next != null) {
                MecresCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Warning, null, tint = c.amber)
                        Text(stringResource(R.string.home_next_fix, state.fixes.size), style = MaterialTheme.typography.labelLarge, color = c.label)
                    }
                    Text(fixText(next, texts), style = MaterialTheme.typography.titleMedium)
                    PrimaryButton(stringResource(R.string.home_fix_now), { onFix(next) })
                }
            } else {
                MecresCard {
                    Text(stringResource(R.string.home_nice), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.home_nice_body), color = c.sub)
                }
            }
            SecondaryButton(
                stringResource(R.string.get_help), onSafetyHelp,
                Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.HelpOutline,
            )
        }
    }
}

@Composable
internal fun fixText(item: FixItem, texts: FindingTexts): String = when (item) {
    is FixItem.FromFinding -> texts.fixLine(item.finding)
    FixItem.FindMyDevice -> stringResource(R.string.fix_fmd)
    FixItem.PasswordManager -> stringResource(R.string.fix_pm)
}

@Composable
private fun ScoreRing(score: Int, progress: Float) {
    val c = MecresTheme.colors
    val size = MecresTheme.sizes.ring
    val label = stringResource(R.string.home_score_a11y, score)
    Box(Modifier.size(size).semantics(mergeDescendants = true) { contentDescription = label }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = size.toPx() * 0.09f
            val inset = stroke / 2
            val arc = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(c.track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
            drawArc(c.pri, -90f, 360f * progress, false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(score.toString(), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.home_score_of), style = MaterialTheme.typography.titleMedium, color = c.sub)
            }
            SelfHealingText(stringResource(R.string.home_score), "home_score", style = MaterialTheme.typography.labelLarge, color = c.sub, componentMaxLines = 2)
        }
    }
}

@Composable
private fun Tile(value: String, label: String, onClick: () -> Unit, modifier: Modifier) {
    Surface(
        modifier.heightIn(min = 72.dp).clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MecresTheme.colors.card,
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Shrinks rather than clips: "12:55 AM" in a third of a narrow screen at large text.
            val big = MaterialTheme.typography.titleLarge
            Text(value, style = big, maxLines = 1, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = big.fontSize))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MecresTheme.colors.sub, maxLines = 2)
        }
    }
}
