package com.mecres.security.risk

import com.mecres.security.model.FindingType

/** An alert that is owed to the user but not yet confirmed as handed to Android. */
data class PendingAlert(val type: FindingType, val subject: String, val firstScan: Boolean) {
    fun encode(): String = "${type.name}|$firstScan|$subject"

    companion object {
        /** Null for anything unreadable, for example a finding type removed by an update. */
        fun decode(text: String): PendingAlert? {
            val parts = text.split('|', limit = 3)
            if (parts.size != 3) return null
            val type = FindingType.entries.firstOrNull { it.name == parts[0] } ?: return null
            return PendingAlert(type, parts[2], parts[1].toBoolean())
        }
    }
}

/**
 * Written before a finding is saved and cleared after its alert is sent, so a scan that is
 * cancelled or killed in between sends it next time (review 2026-12-24, F2). Must survive restarts.
 */
interface AlertOutbox {
    suspend fun add(alerts: List<PendingAlert>)
    suspend fun all(): List<PendingAlert>
    suspend fun remove(alert: PendingAlert)
}

/** For tests and previews. */
class InMemoryAlertOutbox : AlertOutbox {
    private val items = LinkedHashSet<PendingAlert>()
    override suspend fun add(alerts: List<PendingAlert>) { items += alerts }
    override suspend fun all() = items.toList()
    override suspend fun remove(alert: PendingAlert) { items -= alert }
}
