package com.mecres.core.ui

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.mecres.core.l10n.HealStep
import com.mecres.core.l10n.SelfHealingPlan
import com.mecres.core.l10n.TextRole
import kotlinx.coroutines.launch

/** Receives overflow reports (S6 step 3). The app wires this to Sentry; tests collect them. */
fun interface OverflowSink {
    fun report(screen: String, stringKey: String, fontScale: Float, widthDp: Int)
}

val LocalOverflowSink = compositionLocalOf<OverflowSink> { OverflowSink { _, _, _, _ -> } }
val LocalScreenName = compositionLocalOf { "unknown" }

/**
 * Text that fixes itself when it doesn't fit (S6 step 4): more lines, then the _short string,
 * then up to 10% smaller (never below 12 sp body / 11 sp label), then ellipsis with the full
 * text on long press, and one overflow report.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun SelfHealingText(
    text: String,
    stringKey: String,
    modifier: Modifier = Modifier,
    shortText: String? = null,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    color: Color = Color.Unspecified,
    maxLines: Int = 1,
    componentMaxLines: Int = maxLines,
    role: TextRole = TextRole.Body,
) {
    val sink = LocalOverflowSink.current
    val screen = LocalScreenName.current
    val fontScale = LocalDensity.current.fontScale
    val width = LocalConfiguration.current.screenWidthDp
    val baseSize: TextUnit = if (style.fontSize == TextUnit.Unspecified) 14.sp else style.fontSize
    val steps = remember(text, shortText, maxLines, componentMaxLines, baseSize) {
        SelfHealingPlan.steps(maxLines, componentMaxLines, shortText != null, baseSize.value, role, canStack = false)
    }
    var stepIndex by remember(text) { mutableIntStateOf(-1) }
    val applied = steps.take(stepIndex + 1)
    val lines = applied.filterIsInstance<HealStep.MoreLines>().lastOrNull()?.maxLines ?: maxLines
    val shown = if (applied.any { it == HealStep.UseShortVariant } && shortText != null) shortText else text
    val size = applied.filterIsInstance<HealStep.Shrink>().lastOrNull()?.toSp?.sp ?: baseSize
    val gaveUp = applied.lastOrNull() == HealStep.EllipsizeAndReport
    val tooltip = rememberTooltipState()
    val scope = rememberCoroutineScope()

    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = { PlainTooltip { Text(text) } },
        state = tooltip,
        enableUserInput = gaveUp,
    ) {
        // Long press shows the full text. Not a click target (it does nothing on tap), so screen
        // readers get a "long press" action instead of an empty button.
        val longPress = if (!gaveUp) modifier else modifier
            .pointerInput(text) { detectTapGestures(onLongPress = { scope.launch { tooltip.show() } }) }
            .semantics { onLongClick { scope.launch { tooltip.show() }; true } }
        Box(modifier = longPress) {
            Text(
                text = shown,
                style = style.copy(fontSize = size),
                color = color,
                maxLines = lines,
                overflow = if (gaveUp) TextOverflow.Ellipsis else TextOverflow.Clip,
                onTextLayout = { r ->
                    if ((r.hasVisualOverflow || r.didOverflowHeight) && stepIndex < steps.lastIndex) {
                        stepIndex += 1
                        if (steps[stepIndex] == HealStep.EllipsizeAndReport) sink.report(screen, stringKey, fontScale, width)
                    }
                },
            )
        }
    }
}
