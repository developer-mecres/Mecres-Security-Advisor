package com.mecres.core.ai

/** Every model output is checked before use (S13a). Invalid output is thrown away. */
object OutputValidator {
    fun reasons(raw: List<String>, allowed: Set<String>, max: Int): List<String> =
        raw.map { it.trim() }.filter { it in allowed }.distinct().take(max)

    fun score(raw: Float): Float? = if (raw.isNaN() || raw < 0f || raw > 1f) null else raw
}
