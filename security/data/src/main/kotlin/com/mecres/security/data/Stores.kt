package com.mecres.security.data

import androidx.room.withTransaction
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PermFlags
import com.mecres.security.model.Severity
import com.mecres.security.risk.AlertLog
import com.mecres.security.risk.FindingStore
import com.mecres.security.risk.SimStore
import com.mecres.security.risk.SnapshotStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

internal fun FindingEntity.toModel() = Finding(
    type = FindingType.valueOf(type),
    subject = subject,
    severity = Severity.valueOf(severity),
    state = FindingState.valueOf(state),
    firstSeen = Instant.ofEpochMilli(firstSeen),
    lastSeen = Instant.ofEpochMilli(lastSeen),
    dismissedUntil = dismissedUntil?.let(Instant::ofEpochMilli),
    id = id,
)

internal fun Finding.toEntity(id: Long) = FindingEntity(
    id, type.name, subject, severity.name, state.name, firstSeen.toEpochMilli(), lastSeen.toEpochMilli(), dismissedUntil?.toEpochMilli(),
)

internal fun AppSnapshotEntity.toModel() = AppSnapshot(
    pkg, label, versionCode, installer, initiatingInstaller, isSystem, isUpdatedSystem,
    Instant.ofEpochMilli(firstInstall), Instant.ofEpochMilli(lastUpdate), PermFlags(permFlags), userTrusted,
)

internal fun AppSnapshot.toEntity(trustedSource: Boolean, userTrusted: Boolean) = AppSnapshotEntity(
    packageName, label, versionCode, installer, initiatingInstaller, isSystem, isUpdatedSystem, trustedSource,
    firstInstall.toEpochMilli(), lastUpdate.toEpochMilli(), flags.bits, userTrusted,
)

class RoomFindingStore(private val db: SecurityDatabase) : FindingStore {
    private val dao = db.findings()

    override suspend fun all(): List<Finding> = dao.all().map { it.toModel() }

    fun observe(): Flow<List<Finding>> = dao.observe().map { list -> list.map { it.toModel() } }

    suspend fun byId(id: Long): Finding? = dao.byId(id)?.toModel()

    override suspend fun saveAll(findings: List<Finding>): List<Finding> = db.withTransaction {
        findings.map { f ->
            val existing = dao.find(f.type.name, f.subject)
            if (existing == null) {
                val id = dao.insert(f.toEntity(0))
                f.copy(id = id)
            } else {
                dao.update(f.toEntity(existing.id))
                f.copy(id = existing.id)
            }
        }
    }

    /** "Not now" on a finding: hidden for [until], then it can come back (section 6). */
    suspend fun dismiss(id: Long, until: Instant) {
        val e = dao.byId(id) ?: return
        dao.update(e.copy(state = FindingState.DISMISSED.name, dismissedUntil = until.toEpochMilli()))
    }
}

class RoomSnapshotStore(private val db: SecurityDatabase, private val trustedStores: () -> Set<String> = { emptySet() }) : SnapshotStore {
    private val dao = db.apps()
    private val state = db.deviceState()

    override suspend fun knownPackagesOrNull(): Set<String>? =
        if (state.get(KEY_FIRST_SCAN) == null) null else dao.packages().toSet()

    override suspend fun all(): List<AppSnapshot> = dao.all().map { it.toModel() }

    fun observe(): Flow<List<AppSnapshot>> = dao.observe().map { list -> list.map { it.toModel() } }

    override suspend fun flags(): Map<String, PermFlags> = dao.flags().associate { it.pkg to PermFlags(it.flags) }

    override suspend fun trusted(): Set<String> = dao.trusted().toSet()

    suspend fun setUserTrusted(pkg: String, trusted: Boolean) = dao.setTrusted(pkg, trusted)

    override suspend fun replaceAll(apps: List<AppSnapshot>) = db.withTransaction {
        val trusted = dao.trusted().toSet()
        dao.clear()
        dao.upsert(apps.map { it.toEntity(isTrusted(it), it.packageName in trusted || it.userTrusted) })
        state.put(DeviceStateEntity(KEY_FIRST_SCAN, "1", System.currentTimeMillis()))
    }

    override suspend fun upsert(apps: List<AppSnapshot>) {
        val trusted = dao.trusted().toSet()
        dao.upsert(apps.map { it.toEntity(isTrusted(it), it.packageName in trusted || it.userTrusted) })
    }

    override suspend fun remove(packages: Collection<String>) = dao.delete(packages.toList())

    private fun isTrusted(a: AppSnapshot) = listOfNotNull(a.installer, a.initiatingInstaller).any { it in trustedStores() }

    companion object { const val KEY_FIRST_SCAN = "first_full_scan_done" }
}

class RoomSimStore(private val db: SecurityDatabase, private val now: () -> Instant) : SimStore {
    override suspend fun stored(): String? = db.sims().latest()
    /** One row only: "latest" by time is ambiguous when two writes share a millisecond. */
    override suspend fun store(hash: String) = db.withTransaction {
        db.sims().clear()
        db.sims().insert(SimFingerprintEntity(hash, now().toEpochMilli()))
    }
}

class RoomAlertLog(private val db: SecurityDatabase) : AlertLog {
    override suspend fun countNotified(severity: Severity, since: Instant): Int = db.alertLog().count(severity.name, since.toEpochMilli())
    override suspend fun record(findingId: Long, severity: Severity, at: Instant, channel: String) =
        db.alertLog().insert(AlertLogEntity(findingId = findingId, severity = severity.name, shownAt = at.toEpochMilli(), channel = channel))
}

/** Self-ticked steps; keys are "IN:aadhaar" or "common:g2" (ChecklistProgress). */
class ChecklistRepository(private val db: SecurityDatabase, private val now: () -> Instant) {
    fun observe(): Flow<Set<String>> = db.checklist().observe().map { l -> l.map { "${it.country}:${it.stepId}" }.toSet() }

    suspend fun done(): Set<String> = db.checklist().all().map { "${it.country}:${it.stepId}" }.toSet()

    suspend fun setDone(key: String, done: Boolean) {
        val country = key.substringBefore(':')
        val step = key.substringAfter(':')
        if (done) db.checklist().put(ChecklistStateEntity(country, step, now().toEpochMilli())) else db.checklist().delete(country, step)
    }
}

data class IntegrityRecord(val checkedAt: Instant, val playProtect: String?, val appRecognition: String?)

class IntegrityStore(private val db: SecurityDatabase) {
    suspend fun latest(): IntegrityRecord? = db.integrity().latest()?.let { IntegrityRecord(Instant.ofEpochMilli(it.checkedAt), it.playProtect, it.appRecognition) }

    fun observe(): Flow<IntegrityRecord?> = db.integrity().observeLatest().map { e -> e?.let { IntegrityRecord(Instant.ofEpochMilli(it.checkedAt), it.playProtect, it.appRecognition) } }

    suspend fun save(at: Instant, playProtect: String?, appRecognition: String?) =
        db.integrity().insert(IntegrityResultEntity(checkedAt = at.toEpochMilli(), playProtect = playProtect, appRecognition = appRecognition))
}
