package com.mecres.security.feature.home

import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.risk.SafetyScore

/** One item in Home's "to fix" list. */
sealed interface FixItem {
    data class FromFinding(val finding: Finding) : FixItem
    /** Self-tick: "Turn on Find My Device" (prototype). */
    data object FindMyDevice : FixItem
    /** "Pick a password manager. None was found on this phone." */
    data object PasswordManager : FixItem
}

data class HomeState(
    val score: Int,
    val ringProgress: Float,
    val fixes: List<FixItem>,
    val appsChecked: Int,
    val needALook: Int,
    val lastCheck: String,
)

/** Home tab (section 6): one score and the one next fix. */
object HomePresenter {
    fun build(
        findings: List<Finding>,
        appCount: Int,
        ticked: Int,
        total: Int,
        findMyDeviceDone: Boolean,
        passwordManagerFound: Boolean,
        lastCheck: String,
    ): HomeState {
        val score = SafetyScore.compute(findings, ticked, total)
        val fixes = buildList {
            score.fixes.forEach { add(FixItem.FromFinding(it)) }
            if (!findMyDeviceDone) add(FixItem.FindMyDevice)
            if (!passwordManagerFound) add(FixItem.PasswordManager)
        }
        val needALook = findings.filter { it.state == FindingState.OPEN && it.type.isAppFinding }.map { it.subject }.distinct().size
        return HomeState(score.score, score.score / 10f, fixes, appCount, needALook, lastCheck)
    }
}
