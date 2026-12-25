package com.mecres.security.risk

/**
 * Makes an app's own name safe to show and store. An app chooses its name, so it can hold line
 * breaks, characters that reverse the text around them, or be thousands of characters long.
 */
object AppLabels {
    const val MAX_LENGTH = 100

    /** Enough raw text to find [MAX_LENGTH] good characters in, without walking a huge name. */
    private const val MAX_RAW = 1_000

    /** Joiners that Persian, Indic scripts and emoji need; every other invisible format character goes. */
    private const val ZWNJ = '\u200C'
    private const val ZWJ = '\u200D'

    /** The cleaned name, or [fallback] (the package name) when nothing readable is left. */
    fun clean(raw: CharSequence?, fallback: String): String {
        val out = StringBuilder()
        for (c in raw?.take(MAX_RAW) ?: "") {
            when {
                c.isWhitespace() || c.isISOControl() -> if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
                c.category == CharCategory.FORMAT && c != ZWNJ && c != ZWJ -> Unit
                else -> out.append(c)
            }
            if (out.length >= MAX_LENGTH) break
        }
        // The cut can land between the two halves of an emoji.
        if (out.isNotEmpty() && out.last().isHighSurrogate()) out.setLength(out.length - 1)
        val text = out.trim().toString()
        return if (text.all { it == ZWNJ || it == ZWJ }) fallback else text
    }
}
