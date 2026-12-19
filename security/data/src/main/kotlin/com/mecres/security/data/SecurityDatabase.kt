package com.mecres.security.data

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * security.db (section 12). Not SQLCipher: it holds app metadata and findings only, no
 * messages or money; file-based encryption is enough and allowBackup is off.
 */
@Database(
    entities = [
        AppSnapshotEntity::class, FindingEntity::class, DeviceStateEntity::class, SimFingerprintEntity::class,
        ChecklistStateEntity::class, IntegrityResultEntity::class, AlertLogEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SecurityDatabase : RoomDatabase() {
    abstract fun apps(): AppSnapshotDao
    abstract fun findings(): FindingDao
    abstract fun deviceState(): DeviceStateDao
    abstract fun sims(): SimDao
    abstract fun checklist(): ChecklistDao
    abstract fun integrity(): IntegrityDao
    abstract fun alertLog(): AlertLogDao

    companion object { const val NAME = "security.db" }
}
