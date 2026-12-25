package com.mecres.security.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** One app's access bits, without loading the whole row. */
data class PackageFlags(@ColumnInfo(name = "package") val pkg: String, @ColumnInfo(name = "perm_flags") val flags: Int)

@Dao
interface AppSnapshotDao {
    @Query("SELECT * FROM app_snapshot ORDER BY label COLLATE NOCASE")
    suspend fun all(): List<AppSnapshotEntity>

    @Query("SELECT * FROM app_snapshot ORDER BY label COLLATE NOCASE")
    fun observe(): Flow<List<AppSnapshotEntity>>

    @Query("SELECT package FROM app_snapshot")
    suspend fun packages(): List<String>

    @Query("SELECT package, perm_flags FROM app_snapshot")
    suspend fun flags(): List<PackageFlags>

    @Query("SELECT package FROM app_snapshot WHERE user_trusted = 1")
    suspend fun trusted(): List<String>

    @Upsert suspend fun upsert(items: List<AppSnapshotEntity>)

    @Query("DELETE FROM app_snapshot WHERE package IN (:packages)")
    suspend fun delete(packages: List<String>)

    @Query("UPDATE app_snapshot SET user_trusted = :trusted WHERE package = :pkg")
    suspend fun setTrusted(pkg: String, trusted: Boolean)
}

@Dao
interface FindingDao {
    @Query("SELECT * FROM finding")
    suspend fun all(): List<FindingEntity>

    @Query("SELECT * FROM finding")
    fun observe(): Flow<List<FindingEntity>>

    @Query("SELECT * FROM finding WHERE type = :type AND subject = :subject")
    suspend fun find(type: String, subject: String): FindingEntity?

    @Query("SELECT * FROM finding WHERE id = :id")
    suspend fun byId(id: Long): FindingEntity?

    @Insert suspend fun insert(item: FindingEntity): Long

    @Update suspend fun update(item: FindingEntity)

    @Query("DELETE FROM finding WHERE state = 'FIXED' AND last_seen < :before")
    suspend fun deleteFixed(before: Long)
}

@Dao
interface DeviceStateDao {
    @Query("SELECT value FROM device_state WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Upsert suspend fun put(item: DeviceStateEntity)
}

@Dao
interface SimDao {
    @Query("SELECT hash FROM sim_fingerprint ORDER BY seen_at DESC LIMIT 1")
    suspend fun latest(): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(item: SimFingerprintEntity)

    @Query("DELETE FROM sim_fingerprint") suspend fun clear()
}

@Dao
interface ChecklistDao {
    @Query("SELECT * FROM checklist_state")
    fun observe(): Flow<List<ChecklistStateEntity>>

    @Query("SELECT * FROM checklist_state")
    suspend fun all(): List<ChecklistStateEntity>

    @Upsert suspend fun put(item: ChecklistStateEntity)

    @Query("DELETE FROM checklist_state WHERE country = :country AND step_id = :stepId")
    suspend fun delete(country: String, stepId: String)
}

@Dao
interface IntegrityDao {
    @Query("SELECT * FROM integrity_result ORDER BY checked_at DESC LIMIT 1")
    suspend fun latest(): IntegrityResultEntity?

    @Query("SELECT * FROM integrity_result ORDER BY checked_at DESC LIMIT 1")
    fun observeLatest(): Flow<IntegrityResultEntity?>

    @Insert suspend fun insert(item: IntegrityResultEntity)

    @Query("DELETE FROM integrity_result WHERE checked_at > :after")
    suspend fun deleteAfter(after: Long)

    /** Always keeps the newest row: it is the verdict on screen. */
    @Query("DELETE FROM integrity_result WHERE checked_at < :before AND id NOT IN (SELECT id FROM integrity_result ORDER BY checked_at DESC LIMIT 1)")
    suspend fun deleteOld(before: Long)
}

@Dao
interface AlertLogDao {
    @Query("SELECT COUNT(*) FROM alert_log WHERE severity = :severity AND shown_at >= :since AND channel IN ('notif', 'overlay')")
    suspend fun count(severity: String, since: Long): Int

    @Insert suspend fun insert(item: AlertLogEntity)

    @Query("DELETE FROM alert_log WHERE shown_at < :before OR shown_at > :after")
    suspend fun deleteOutside(before: Long, after: Long)
}
