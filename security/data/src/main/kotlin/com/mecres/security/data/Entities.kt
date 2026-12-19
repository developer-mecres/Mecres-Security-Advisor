package com.mecres.security.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Tables from section 12 of the handoff. Times are epoch milliseconds. */
@Entity(tableName = "app_snapshot")
data class AppSnapshotEntity(
    @PrimaryKey @ColumnInfo(name = "package") val pkg: String,
    val label: String,
    @ColumnInfo(name = "version_code") val versionCode: Long,
    val installer: String?,
    @ColumnInfo(name = "initiating_installer") val initiatingInstaller: String?,
    @ColumnInfo(name = "is_system") val isSystem: Boolean,
    @ColumnInfo(name = "is_updated_system") val isUpdatedSystem: Boolean,
    @ColumnInfo(name = "is_trusted_source") val isTrustedSource: Boolean,
    @ColumnInfo(name = "first_install") val firstInstall: Long,
    @ColumnInfo(name = "last_update") val lastUpdate: Long,
    @ColumnInfo(name = "perm_flags") val permFlags: Int,
    @ColumnInfo(name = "user_trusted") val userTrusted: Boolean,
)

@Entity(
    tableName = "finding",
    indices = [Index(value = ["state", "severity"]), Index(value = ["type", "subject"], unique = true)],
)
data class FindingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val subject: String,
    val severity: String,
    val state: String,
    @ColumnInfo(name = "first_seen") val firstSeen: Long,
    @ColumnInfo(name = "last_seen") val lastSeen: Long,
    @ColumnInfo(name = "dismissed_until") val dismissedUntil: Long?,
)

@Entity(tableName = "device_state")
data class DeviceStateEntity(
    @PrimaryKey val key: String,
    val value: String,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
)

/** Only a hash of the SIM details is kept (section 4). */
@Entity(tableName = "sim_fingerprint")
data class SimFingerprintEntity(
    @PrimaryKey val hash: String,
    @ColumnInfo(name = "seen_at") val seenAt: Long,
)

@Entity(tableName = "checklist_state", primaryKeys = ["country", "step_id"])
data class ChecklistStateEntity(
    val country: String,
    @ColumnInfo(name = "step_id") val stepId: String,
    @ColumnInfo(name = "done_at") val doneAt: Long,
)

@Entity(tableName = "integrity_result", indices = [Index("checked_at")])
data class IntegrityResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "checked_at") val checkedAt: Long,
    @ColumnInfo(name = "play_protect") val playProtect: String?,
    @ColumnInfo(name = "app_recognition") val appRecognition: String?,
)

@Entity(tableName = "alert_log", indices = [Index("shown_at")])
data class AlertLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "finding_id") val findingId: Long,
    val severity: String,
    @ColumnInfo(name = "shown_at") val shownAt: Long,
    val channel: String,
)
