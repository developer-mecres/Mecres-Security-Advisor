package com.mecres.security.feature.apps

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PermFlag
import com.mecres.security.model.Severity

enum class AppFilter(val flags: List<PermFlag>) {
    ALL(PermFlag.coreRisky), SMS(listOf(PermFlag.SMS)), NOTIFICATIONS(listOf(PermFlag.NOTIF)), ACCESSIBILITY(listOf(PermFlag.A11Y))
}

/** Amber note under an app: outside the Play Store, or "may not need" access. Never "dangerous". */
enum class AppFlag { OUTSIDE_STORE, ODD_ACCESS }

data class AppRow(val pkg: String, val label: String, val tags: List<PermFlag>, val flag: AppFlag?)

data class SensorRow(val pkg: String, val label: String, val odd: Boolean)

object AppsPresenter {
    /**
     * Apps with risky access. [AppFilter.ALL] also has every app with an open finding, and every
     * trusted app, so the user can always reach it (and stop trusting it).
     */
    fun list(apps: List<AppSnapshot>, findings: List<Finding>, filter: AppFilter): List<AppRow> {
        val trusted = apps.filter { it.userTrusted }.map { it.packageName }.toSet()
        val open = openBySubject(findings, trusted)
        val flags = flagsBySubject(findings, trusted)
        return apps.filter { a ->
            filter.flags.any { it in a.flags } || (filter == AppFilter.ALL && (a.packageName in open || a.userTrusted))
        }.map { a ->
            val tags = PermFlag.coreRisky.filter { it in a.flags }
            val installs = FindingType.INSTALL_UNKNOWN_APPS in open[a.packageName].orEmpty()
            AppRow(a.packageName, a.label, if (installs) tags + PermFlag.INSTALL_UNKNOWN else tags, flags[a.packageName])
        }.sortedWith(
            compareBy<AppRow> { it.flag?.ordinal ?: Int.MAX_VALUE }.thenBy { it.pkg !in open }.thenBy { it.label.lowercase() },
        )
    }

    /**
     * Open app findings worth a look, by package. A sideload the user trusts, or one copied from
     * the old phone (the only P3 sideload cases), is not.
     */
    private fun openBySubject(findings: List<Finding>, trusted: Set<String>): Map<String, List<FindingType>> =
        findings.filter { it.state == FindingState.OPEN && it.type.isAppFinding && !isQuiet(it, trusted) }
            .groupBy({ it.subject }, { it.type })

    private fun isQuiet(f: Finding, trusted: Set<String>) =
        f.type == FindingType.SIDELOADED && (f.severity == Severity.P3 || f.subject in trusted)

    fun sensor(apps: List<AppSnapshot>, findings: List<Finding>, sensor: PermFlag): List<SensorRow> {
        val odd = findings.filter { it.state == FindingState.OPEN && it.type == FindingType.ODD_SENSOR_ACCESS }.map { it.subject }.toSet()
        return apps.filter { sensor in it.flags }.map { SensorRow(it.packageName, it.label, it.packageName in odd) }
            .sortedWith(compareBy<SensorRow> { !it.odd }.thenBy { it.label.lowercase() })
    }

    fun flagsBySubject(findings: List<Finding>, trusted: Set<String> = emptySet()): Map<String, AppFlag> =
        openBySubject(findings, trusted).mapNotNull { (pkg, types) ->
            when {
                FindingType.SIDELOADED in types -> pkg to AppFlag.OUTSIDE_STORE
                FindingType.ODD_SENSOR_ACCESS in types -> pkg to AppFlag.ODD_ACCESS
                else -> null
            }
        }.toMap()

    fun letter(label: String): String = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
}
