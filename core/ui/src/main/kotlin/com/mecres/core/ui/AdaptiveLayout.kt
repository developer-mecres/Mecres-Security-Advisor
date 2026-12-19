package com.mecres.core.ui

enum class NavKind { BOTTOM_BAR, RAIL, PERMANENT_DRAWER }

data class AdaptiveLayout(val nav: NavKind, val twoPanes: Boolean)

/**
 * Breakpoints from the approved SMS mockup, used by both apps (S4). They differ from Google's
 * default 600/840 classes on purpose.
 */
object AdaptiveLayouts {
    fun forWidth(widthDp: Float): AdaptiveLayout = when {
        widthDp < 600f -> AdaptiveLayout(NavKind.BOTTOM_BAR, twoPanes = false)
        widthDp < 700f -> AdaptiveLayout(NavKind.RAIL, twoPanes = false)
        widthDp < 1200f -> AdaptiveLayout(NavKind.RAIL, twoPanes = true)
        else -> AdaptiveLayout(NavKind.PERMANENT_DRAWER, twoPanes = true)
    }
}
