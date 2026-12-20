package com.mecres.core.designsystem

/**
 * Mecres color tokens, copied from the approved Security Advisor prototype (proto_logic.js),
 * which matches the SMS Organizer mockup: dark Midnight Plum, light Lavender Day.
 * Raw ARGB so the values are testable without Android.
 */
data class PaletteTokens(
    val bg: Long, val card: Long, val card2: Long, val nav: Long, val menu: Long, val dialog: Long,
    val text: Long, val sub: Long, val line: Long, val line2: Long,
    val pri: Long, val onPri: Long, val pill: Long, val onPill: Long, val cont: Long, val onCont: Long,
    val label: Long, val track: Long,
    val amber: Long, val amberCont: Long, val onAmber: Long, val amberBtn: Long, val onAmberBtn: Long,
    val okCont: Long, val onOk: Long,
)

object Palette {
    val Dark = PaletteTokens(
        bg = 0xFF0F0B16, card = 0xFF1B1526, card2 = 0xFF2A2238, nav = 0xFF17111F, menu = 0xFF211A2E, dialog = 0xFF231A33,
        text = 0xFFF3EEFB, sub = 0xFFB9AECB, line = 0xFF4A3F5C, line2 = 0xFF2E2640,
        pri = 0xFFB79CFF, onPri = 0xFF1E0F45, pill = 0xFF3B2A66, onPill = 0xFFE6DCFF, cont = 0xFF3B2A66, onCont = 0xFFE6DCFF,
        label = 0xFFCBB8FF, track = 0xFF2E2640,
        amber = 0xFFFFB95C, amberCont = 0xFF4A3200, onAmber = 0xFFFFDDB3, amberBtn = 0xFFFFB95C, onAmberBtn = 0xFF2C1600,
        okCont = 0xFF1E3A2B, onOk = 0xFF8FE0A8,
    )
    val Light = PaletteTokens(
        bg = 0xFFFBF8FF, card = 0xFFFFFFFF, card2 = 0xFFF3EDFC, nav = 0xFFF3EDFC, menu = 0xFFFFFFFF, dialog = 0xFFFFFFFF,
        text = 0xFF1C1726, sub = 0xFF5E5670, line = 0xFFCFC6DD, line2 = 0xFFECE6F5,
        pri = 0xFF5B2DB8, onPri = 0xFFFFFFFF, pill = 0xFFDCCBFF, onPill = 0xFF2E1270, cont = 0xFFEFE7FF, onCont = 0xFF2E1270,
        label = 0xFF5B2DB8, track = 0xFFE6DAFF,
        amber = 0xFF8A5100, amberCont = 0xFFFFDDB8, onAmber = 0xFF2C1600, amberBtn = 0xFF8A5100, onAmberBtn = 0xFFFFFFFF,
        okCont = 0xFFDFF5E6, onOk = 0xFF1B6B3A,
    )
}

/** Comfortable (default) and Compact, the only two densities (S3). Sizes in sp/dp. */
data class DensityTokens(
    val f12: Int, val f13: Int, val f14: Int, val f15: Int, val f16: Int, val f18: Int, val f20: Int, val f22: Int, val f28: Int,
    val score: Int, val ring: Int, val row: Int, val compactRow: Int, val drawerRow: Int, val button: Int,
    val pad: Int, val gap: Int, val nav: Int, val bar: Int,
)

object Densities {
    val Comfortable = DensityTokens(13, 14, 15, 16, 17, 19, 22, 24, 30, 54, 196, 64, 52, 52, 52, 16, 14, 80, 64)
    val Compact = DensityTokens(12, 13, 14, 15, 16, 17, 20, 22, 27, 44, 160, 54, 44, 46, 44, 12, 10, 72, 56)
}
