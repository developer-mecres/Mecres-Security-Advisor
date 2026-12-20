package com.mecres.core.l10n

/** Keeps numbers, codes and phone numbers left to right inside right-to-left text (S5). */
object Bidi {
    private const val LRI = '\u2066'
    private const val PDI = '\u2069'

    fun ltr(text: String): String {
        if (text.isEmpty()) return text
        if (text.first() == LRI && text.last() == PDI) return text
        return "$LRI$text$PDI"
    }
}
