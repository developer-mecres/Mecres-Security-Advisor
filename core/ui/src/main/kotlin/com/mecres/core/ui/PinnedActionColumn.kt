package com.mecres.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp

/**
 * Owner design rule: the primary action is visible without scrolling. [content] scrolls;
 * [actions] stay below it, and above the keyboard when it is open. On a tall screen the
 * actions sit straight after the content.
 */
@Composable
fun PinnedActionColumn(
    pad: Dp,
    spacing: Dp,
    actions: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth().aboveKeyboard()) {
        Column(
            Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()).padding(pad),
            verticalArrangement = Arrangement.spacedBy(spacing), horizontalAlignment = horizontalAlignment, content = content,
        )
        Column(Modifier.fillMaxWidth().padding(start = pad, end = pad, bottom = pad), verticalArrangement = Arrangement.spacedBy(spacing / 2), content = actions)
    }
}

/** Pads by only the part of the keyboard that covers this element (bars below it already count). */
@Composable
private fun Modifier.aboveKeyboard(): Modifier {
    var below by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime.getBottom(density)
    return onGloballyPositioned { below = (view.rootView.height - it.boundsInWindow().bottom).toInt().coerceAtLeast(0) }
        .padding(bottom = with(density) { (keyboard - below).coerceAtLeast(0).toDp() })
}
