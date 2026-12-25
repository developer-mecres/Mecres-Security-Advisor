package com.mecres.security.feature.home

import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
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
import com.mecres.core.ui.QuietButton
import com.mecres.core.ui.SecondaryButton
import com.mecres.core.ui.SelfHealingText
import com.mecres.security.alerts.FindingTexts
import com.mecres.security.resources.R

/**
 * Home tab: score ring, status, three tiles, every fix, Get safety help. The next fix is pinned
 * under the scrolling part, so it and its button are visible without scrolling.
 */
@Composable
fun HomeScreen(
    state: HomeState,
    onFix: (FixItem) -> Unit,
    onApps: () -> Unit,
    onCheckNow: () -> Unit,
    onSafetyHelp: () -> Unit,
    onNotNow: (FixItem) -> Unit = {},
) {
    val context = LocalContext.current
    val texts = remember(context) { FindingTexts(context) }
    CompositionLocalProvider(LocalScreenName provides "home") {
        Column(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(MecresTheme.sizes.pad),
                verticalArrangement = Arrangement.spacedBy(MecresTheme.sizes.gap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                item(key = "ring") { ScoreRing(state.score, state.ringProgress) }
                item(key = "status") {
                    Text(
                        if (state.fixes.isEmpty()) stringResource(R.string.home_status_good)
                        else pluralStringResource(R.plurals.home_status_fixes, state.fixes.size, state.fixes.size),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                item(key = "tiles") { Tiles(state, onApps, onCheckNow) }
                if (state.fixes.isEmpty()) {
                    item(key = "nice") {
                        MecresCard {
                            Text(stringResource(R.string.home_nice), style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.home_nice_body), color = MecresTheme.colors.sub)
                        }
                    }
                }
                items(state.fixes.drop(1), key = { it.key }) { item ->
                    MecresCard {
                        Text(fixText(item, texts), style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SecondaryButton(stringResource(R.string.home_fix_now), { onFix(item) })
                            QuietButton(stringResource(R.string.common_not_now), { onNotNow(item) })
                        }
                    }
                }
                item(key = "help") {
                    SecondaryButton(
                        stringResource(R.string.get_help), onSafetyHelp,
                        Modifier.fillMaxWidth(), icon = Icons.AutoMirrored.Filled.HelpOutline,
                    )
                }
            }
            state.fixes.firstOrNull()?.let { next -> NextFix(next, state.fixes.size, texts, onFix, onNotNow) }
        }
    }
}

@Composable
private fun Tiles(state: HomeState, onApps: () -> Unit, onCheckNow: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Tile(state.appsChecked.toString(), stringResource(R.string.home_apps_checked), onApps, Modifier.weight(1f))
        Tile(state.needALook.toString(), stringResource(R.string.home_need_look), onApps, Modifier.weight(1f))
        Tile(state.lastCheck.ifEmpty { "–" }, stringResource(R.string.home_last_check), onCheckNow, Modifier.weight(1f))
    }
}

/** The pinned card. Its text scrolls if it must; the buttons always show. */
@Composable
private fun NextFix(next: FixItem, count: Int, texts: FindingTexts, onFix: (FixItem) -> Unit, onNotNow: (FixItem) -> Unit) {
    val c = MecresTheme.colors
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = MecresTheme.sizes.pad, vertical = 8.dp),
        shape = RoundedCornerShape(20.dp),
        color = c.card,
        contentColor = c.text,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Warning, null, tint = c.amber)
                    Text(stringResource(R.string.home_next_fix, count), style = MaterialTheme.typography.labelLarge, color = c.label)
                }
                Text(fixText(next, texts), style = MaterialTheme.typography.titleMedium)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton(stringResource(R.string.home_fix_now), { onFix(next) })
                QuietButton(stringResource(R.string.common_not_now), { onNotNow(next) })
            }
        }
    }
}

@Composable
internal fun fixText(item: FixItem, texts: FindingTexts): String = when (item) {
    // Remembered: the line looks the app's label up in PackageManager.
    is FixItem.FromFinding -> remember(item.finding.type, item.finding.subject) { texts.fixLine(item.finding) }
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
            val small = MaterialTheme.typography.bodySmall
            Text(
                label, style = small, color = MecresTheme.colors.sub, maxLines = 2,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = small.fontSize),
            )
        }
    }
}
