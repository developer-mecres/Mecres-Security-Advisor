package com.mecres.security.shield

import java.text.Normalizer

/**
 * Makes pasted text comparable before the rules read it: invisible and direction-changing
 * characters are removed (they can split a word or reorder a link) and compatibility forms
 * (full-width letters, ligatures) are folded with NFKC. Pure and thread-safe.
 */
object TextCleaner {
    /** Never read more than this much of the input, whatever it contains. */
    const val MAX_RAW = 10_000

    /** [checkedLength] counts characters of the original text that were looked at. */
    data class Cleaned(val text: String, val checkedLength: Int)

    fun clean(raw: String, maxChars: Int): Cleaned {
        val visible = stripInvisible(raw.take(MAX_RAW))
        val cut = raw.length > MAX_RAW || visible.length > maxChars
        val folded = Normalizer.normalize(visible.take(maxChars), Normalizer.Form.NFKC)
        // NFKC can expand a single character many times over, so cap again.
        return Cleaned(folded.take(maxChars * 2), if (cut) maxChars else raw.length)
    }

    fun stripInvisible(s: String): String {
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            if (!isInvisible(cp)) out.appendCodePoint(cp)
            i += Character.charCount(cp)
        }
        return out.toString()
    }

    private fun isInvisible(cp: Int): Boolean =
        Character.getType(cp) == Character.FORMAT.toInt() || cp in 0xFE00..0xFE0F || cp in fillers

    /** Characters that show as nothing but are not in Unicode's "format" class. */
    private val fillers = setOf(0x034F, 0x115F, 0x1160, 0x17B4, 0x17B5, 0x3164, 0xFFA0)
}
