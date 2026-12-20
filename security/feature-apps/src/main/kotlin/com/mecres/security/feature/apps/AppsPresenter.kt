package com.mecres.security.feature.apps

import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PermFlag

enum class AppFilter(val flags: List<PermFlag>) {
    ALL(PermFlag.coreRisky), SMS(listOf(PermFlag.SMS)), NOTIFICATIONS(listOf(PermFlag.NOTIF)), ACCESSIBILITY(listOf(PermFlag.A11Y))
}

/** Amber note under an app: outside the Play Store, or "may not need" access. Never "dangerous". */
enum class AppFlag { OUTSIDE_STORE, ODD_ACCESS }

data class AppRow(val pkg: String, val label: String, val tags: List<PermFlag>, val flag: AppFlag?)

data class SensorRow(val pkg: String, val label: String, val odd: Boolean)

object AppsPresenter {
    fun list(apps: List<AppSnapshot>, findings: List<Finding>, filter: AppFilter): List<AppRow> {
        val flags = flagsBySubject(findings)
        return apps.filter { a -> filter.flags.any { it in a.flags } }
            .map { AppRow(it.packageName, it.label, PermFlag.coreRisky.filter { f -> f in it.flags }, flags[it.packageName]) }
            .sortedWith(compareBy<AppRow> { it.flag?.ordinal ?: Int.MAX_VALUE }.thenBy { it.label.lowercase() })
    }

    fun sensor(apps: List<AppSnapshot>, findings: List<Finding>, sensor: PermFlag): List<SensorRow> {
        val odd = findings.filter { it.state == FindingState.OPEN && it.type == FindingType.ODD_SENSOR_ACCESS }.map { it.subject }.toSet()
        return apps.filter { sensor in it.flags }.map { SensorRow(it.packageName, it.label, it.packageName in odd) }
            .sortedWith(compareBy<SensorRow> { !it.odd }.thenBy { it.label.lowercase() })
    }

    fun flagsBySubject(findings: List<Finding>): Map<String, AppFlag> {
        val open = findings.filter { it.state == FindingState.OPEN }
        val out = HashMap<String, AppFlag>()
        open.filter { it.type == FindingType.ODD_SENSOR_ACCESS }.forEach { out[it.subject] = AppFlag.ODD_ACCESS }
        open.filter { it.type == FindingType.SIDELOADED }.forEach { out[it.subject] = AppFlag.OUTSIDE_STORE }
        return out
    }

    fun letter(label: String): String = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
}
