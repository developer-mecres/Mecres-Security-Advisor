package com.mecres.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Theme setting (S3): Follow phone (default), Dark (Midnight Plum), Light (Lavender Day). */
enum class ThemeMode { FOLLOW_PHONE, DARK, LIGHT }

/** Display size setting (S3): exactly two. */
enum class DisplayDensity { COMFORTABLE, COMPACT }

@Immutable
data class MecresColors(
    val bg: Color, val card: Color, val card2: Color, val nav: Color, val menu: Color, val dialog: Color,
    val text: Color, val sub: Color, val line: Color, val line2: Color,
    val pri: Color, val onPri: Color, val pill: Color, val onPill: Color, val cont: Color, val onCont: Color,
    val label: Color, val track: Color,
    val amber: Color, val amberCont: Color, val onAmber: Color, val amberBtn: Color, val onAmberBtn: Color,
    val okCont: Color, val onOk: Color,
    val isDark: Boolean,
)

@Immutable
data class MecresSizes(val tokens: DensityTokens) {
    val pad: Dp get() = tokens.pad.dp
    val gap: Dp get() = tokens.gap.dp
    val row: Dp get() = tokens.row.dp
    val compactRow: Dp get() = tokens.compactRow.dp
    val button: Dp get() = tokens.button.dp
    val ring: Dp get() = tokens.ring.dp
    val bar: Dp get() = tokens.bar.dp
    val nav: Dp get() = tokens.nav.dp
}

fun PaletteTokens.toColors(dark: Boolean) = MecresColors(
    Color(bg), Color(card), Color(card2), Color(nav), Color(menu), Color(dialog),
    Color(text), Color(sub), Color(line), Color(line2),
    Color(pri), Color(onPri), Color(pill), Color(onPill), Color(cont), Color(onCont),
    Color(label), Color(track),
    Color(amber), Color(amberCont), Color(onAmber), Color(amberBtn), Color(onAmberBtn),
    Color(okCont), Color(onOk),
    dark,
)

val LocalMecresColors = staticCompositionLocalOf { Palette.Dark.toColors(true) }
val LocalMecresSizes = staticCompositionLocalOf { MecresSizes(Densities.Comfortable) }

object MecresTheme {
    val colors: MecresColors @Composable get() = LocalMecresColors.current
    val sizes: MecresSizes @Composable get() = LocalMecresSizes.current
}

private fun scheme(c: MecresColors): ColorScheme = if (c.isDark) {
    darkColorScheme(
        primary = c.pri, onPrimary = c.onPri, primaryContainer = c.cont, onPrimaryContainer = c.onCont,
        secondaryContainer = c.pill, onSecondaryContainer = c.onPill,
        background = c.bg, onBackground = c.text, surface = c.bg, onSurface = c.text,
        surfaceVariant = c.card2, onSurfaceVariant = c.sub, surfaceContainer = c.card, surfaceContainerHigh = c.card2,
        surfaceContainerLow = c.nav, outline = c.line, outlineVariant = c.line2,
        tertiary = c.amber, tertiaryContainer = c.amberCont, onTertiaryContainer = c.onAmber,
    )
} else {
    lightColorScheme(
        primary = c.pri, onPrimary = c.onPri, primaryContainer = c.cont, onPrimaryContainer = c.onCont,
        secondaryContainer = c.pill, onSecondaryContainer = c.onPill,
        background = c.bg, onBackground = c.text, surface = c.bg, onSurface = c.text,
        surfaceVariant = c.card2, onSurfaceVariant = c.sub, surfaceContainer = c.card, surfaceContainerHigh = c.card2,
        surfaceContainerLow = c.nav, outline = c.line, outlineVariant = c.line2,
        tertiary = c.amber, tertiaryContainer = c.amberCont, onTertiaryContainer = c.onAmber,
    )
}

private fun typography(t: DensityTokens): Typography {
    val roboto = FontFamily.Default
    fun s(size: Int, weight: FontWeight = FontWeight.Normal, line: Float = 1.35f) =
        TextStyle(fontFamily = roboto, fontSize = size.sp, fontWeight = weight, lineHeight = (size * line).sp)
    return Typography(
        displayLarge = s(t.score, FontWeight.Bold, 1.1f),
        headlineMedium = s(t.f28, FontWeight.SemiBold, 1.2f),
        headlineSmall = s(t.f22, FontWeight.SemiBold, 1.25f),
        titleLarge = s(t.f20, FontWeight.SemiBold),
        titleMedium = s(t.f18, FontWeight.Medium),
        titleSmall = s(t.f16, FontWeight.Medium),
        bodyLarge = s(t.f16),
        bodyMedium = s(t.f15),
        bodySmall = s(t.f13),
        labelLarge = s(t.f15, FontWeight.Medium),
        labelMedium = s(t.f13, FontWeight.Medium),
        labelSmall = s(t.f12, FontWeight.Medium),
    )
}

/**
 * The Mecres theme. Dynamic color is off on purpose (S3: brand consistency with Battery Doctor
 * and Family Den).
 */
@Composable
fun MecresTheme(
    themeMode: ThemeMode = ThemeMode.FOLLOW_PHONE,
    density: DisplayDensity = DisplayDensity.COMFORTABLE,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.FOLLOW_PHONE -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colors = (if (dark) Palette.Dark else Palette.Light).toColors(dark)
    val tokens = if (density == DisplayDensity.COMPACT) Densities.Compact else Densities.Comfortable
    CompositionLocalProvider(LocalMecresColors provides colors, LocalMecresSizes provides MecresSizes(tokens)) {
        MaterialTheme(colorScheme = scheme(colors), typography = typography(tokens), content = content)
    }
}
