package com.mecres.security.feature.home

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.Severity
import com.mecres.security.risk.SafetyScore

/** One item in Home's "to fix" list. */
sealed interface FixItem {
    data class FromFinding(val finding: Finding) : FixItem
    /** Self-tick: "Turn on Find My Device" (prototype). */
    data object FindMyDevice : FixItem
    /** "Pick a password manager. None was found on this phone." */
    data object PasswordManager : FixItem

    /** Stable identity for list keys. */
    val key: String
        get() = when (this) {
            is FromFinding -> "finding:${finding.type}:${finding.subject}"
            FindMyDevice -> "fmd"
            PasswordManager -> "pm"
        }
}

data class HomeState(
    val score: Int,
    val ringProgress: Float,
    val fixes: List<FixItem>,
    val appsChecked: Int,
    val needALook: Int,
    val lastCheck: String,
)

/** Home tab (section 6): one score and every fix, most serious first. */
object HomePresenter {
    fun build(
        findings: List<Finding>,
        appCount: Int,
        ticked: Int,
        total: Int,
        findMyDeviceDone: Boolean,
        passwordManagerFound: Boolean,
        lastCheck: String,
        trusted: Set<String> = emptySet(),
        snoozed: Set<String> = emptySet(),
    ): HomeState {
        val score = SafetyScore.compute(findings, ticked, total)
        val fixes = buildList {
            score.fixes.filterNot { isQuiet(it, trusted) }.forEach { add(FixItem.FromFinding(it)) }
            if (!findMyDeviceDone) add(FixItem.FindMyDevice)
            if (!passwordManagerFound) add(FixItem.PasswordManager)
        }.filterNot { it.key in snoozed }
        val needALook = findings.filter { it.state == FindingState.OPEN && it.type.isAppFinding && !isQuiet(it, trusted) }
            .map { it.subject }.distinct().size
        return HomeState(score.score, score.score / 10f, fixes, appCount, needALook, lastCheck)
    }

    /**
     * An app from outside the store that the user trusts, or that came from the old phone (the
     * only P3 sideload cases): still scored, but not something to fix.
     */
    private fun isQuiet(f: Finding, trusted: Set<String>) =
        f.type == FindingType.SIDELOADED && (f.severity == Severity.P3 || f.subject in trusted)
}
