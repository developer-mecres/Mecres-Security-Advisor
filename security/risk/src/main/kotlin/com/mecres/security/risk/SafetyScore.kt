package com.mecres.security.risk

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import java.math.BigDecimal
import java.math.RoundingMode

data class ScoreResult(val score: Int, val nextFix: Finding?, val fixes: List<Finding>)

/**
 * Section 6: 10 minus weighted open findings (P1 3, P2 1.5, P3 0.5), floored at 0, rounded
 * to a whole number (halves up). Self-ticked steps add up to +1 in proportion. Never above 10.
 */
object SafetyScore {
    const val MAX = 10

    fun compute(findings: List<Finding>, ticked: Int, total: Int): ScoreResult {
        val open = findings.filter { it.state == FindingState.OPEN }
        val penalty = open.sumOf { it.severity.weight }
        val bonus = if (total <= 0) 0.0 else minOf(1.0, ticked.toDouble() / total)
        val raw = (MAX - penalty + bonus).coerceIn(0.0, MAX.toDouble())
        val score = BigDecimal.valueOf(raw).setScale(0, RoundingMode.HALF_UP).toInt()
        val ordered = open.sortedWith(compareBy<Finding> { it.severity.ordinal }.thenBy { it.firstSeen })
        return ScoreResult(score, ordered.firstOrNull(), ordered)
    }
}
