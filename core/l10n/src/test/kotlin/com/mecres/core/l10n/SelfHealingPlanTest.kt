package com.mecres.core.l10n

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SelfHealingPlanTest {
    @Test fun `order is more lines, short string, shrink, stack, then give up`() {
        val steps = SelfHealingPlan.steps(
            currentMaxLines = 1, componentMaxLines = 3, hasShortVariant = true,
            fontSizeSp = 16f, role = TextRole.Body, canStack = true,
        )
        assertThat(steps).containsExactly(
            HealStep.MoreLines(3),
            HealStep.UseShortVariant,
            HealStep.Shrink(14.4f),
            HealStep.Stack,
            HealStep.EllipsizeAndReport,
        ).inOrder()
    }

    @Test fun `skips steps that do not apply`() {
        val steps = SelfHealingPlan.steps(
            currentMaxLines = 2, componentMaxLines = 2, hasShortVariant = false,
            fontSizeSp = 16f, role = TextRole.Body, canStack = false,
        )
        assertThat(steps).containsExactly(HealStep.Shrink(14.4f), HealStep.EllipsizeAndReport).inOrder()
    }

    @Test fun `never shrinks body text below 12 sp`() {
        val steps = SelfHealingPlan.steps(1, 1, false, 12.5f, TextRole.Body, false)
        assertThat(steps.first()).isEqualTo(HealStep.Shrink(12f))
    }

    @Test fun `never shrinks labels below 11 sp`() {
        val steps = SelfHealingPlan.steps(1, 1, false, 11.5f, TextRole.Label, false)
        assertThat(steps.first()).isEqualTo(HealStep.Shrink(11f))
    }

    @Test fun `no shrink step when already at the minimum`() {
        val steps = SelfHealingPlan.steps(1, 1, false, 12f, TextRole.Body, false)
        assertThat(steps).containsExactly(HealStep.EllipsizeAndReport)
    }

    @Test fun `short variant key gets the _short suffix`() {
        assertThat(SelfHealingPlan.shortKey("settings_backup_title")).isEqualTo("settings_backup_title_short")
    }
}
