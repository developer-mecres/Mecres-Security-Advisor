package com.mecres.core.l10n

enum class TextRole(val minSp: Float) { Body(12f), Label(11f) }

sealed interface HealStep {
    data class MoreLines(val maxLines: Int) : HealStep
    data object UseShortVariant : HealStep
    data class Shrink(val toSp: Float) : HealStep
    data object Stack : HealStep
    data object EllipsizeAndReport : HealStep
}

/**
 * The order Arif approved for text that doesn't fit (S6 step 4):
 * more lines, then the _short string, then up to 10% smaller (never below the minimum),
 * then stack side-by-side items, then ellipsize + long press + Sentry report.
 */
object SelfHealingPlan {
    private const val MAX_SHRINK = 0.10f

    fun steps(
        currentMaxLines: Int,
        componentMaxLines: Int,
        hasShortVariant: Boolean,
        fontSizeSp: Float,
        role: TextRole,
        canStack: Boolean,
    ): List<HealStep> = buildList {
        if (componentMaxLines > currentMaxLines) add(HealStep.MoreLines(componentMaxLines))
        if (hasShortVariant) add(HealStep.UseShortVariant)
        val target = maxOf(role.minSp, round1(fontSizeSp * (1 - MAX_SHRINK)))
        if (target < fontSizeSp) add(HealStep.Shrink(target))
        if (canStack) add(HealStep.Stack)
        add(HealStep.EllipsizeAndReport)
    }

    fun shortKey(key: String) = key + "_short"

    private fun round1(v: Float) = Math.round(v * 10f) / 10f
}
