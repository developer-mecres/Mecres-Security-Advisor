package com.mecres.security.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.mecres.security.model.AppSnapshot
import com.mecres.security.model.Finding
import com.mecres.security.model.FindingState
import com.mecres.security.model.FindingType
import com.mecres.security.model.PermFlag
import com.mecres.security.model.PermFlags
import com.mecres.security.model.Severity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoresTest {
    private lateinit var db: SecurityDatabase
    private val t0 = Instant.parse("2026-12-19T09:40:00Z")

    @Before fun open() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), SecurityDatabase::class.java)
            .allowMainThreadQueries().build()
    }
    @After fun close() = db.close()

    private fun app(pkg: String, trusted: Boolean = false) = AppSnapshot(pkg, pkg, 3, "com.android.vending", null, false, false, t0, t0, PermFlags.of(PermFlag.SMS), trusted)

    @Test fun `findings get ids and keep them across saves`() = runTest {
        val store = RoomFindingStore(db)
        val f = Finding(FindingType.SIDELOADED, "q", Severity.P1, FindingState.OPEN, t0, t0)
        val first = store.saveAll(listOf(f)).single()
        assertThat(first.id).isGreaterThan(0L)
        val again = store.saveAll(listOf(f.copy(lastSeen = t0.plusSeconds(60)))).single()
        assertThat(again.id).isEqualTo(first.id)
        assertThat(store.all().single().lastSeen).isEqualTo(t0.plusSeconds(60))
    }

    @Test fun `one row per type and subject`() = runTest {
        val store = RoomFindingStore(db)
        val f = Finding(FindingType.SMS_READ, "a", Severity.P2, FindingState.OPEN, t0, t0)
        store.saveAll(listOf(f))
        store.saveAll(listOf(f.copy(state = FindingState.FIXED)))
        assertThat(store.all()).hasSize(1)
        assertThat(store.all().single().state).isEqualTo(FindingState.FIXED)
    }

    @Test fun `known packages are null until the first full scan`() = runTest {
        val store = RoomSnapshotStore(db)
        assertThat(store.knownPackagesOrNull()).isNull()
        store.replaceAll(listOf(app("a"), app("b")))
        assertThat(store.knownPackagesOrNull()).containsExactly("a", "b")
    }

    @Test fun `trusting an app survives the next full scan`() = runTest {
        val store = RoomSnapshotStore(db)
        store.replaceAll(listOf(app("q")))
        store.setUserTrusted("q", true)
        store.replaceAll(listOf(app("q")))
        assertThat(store.trusted()).containsExactly("q")
        assertThat(store.all().single().flags.toSet()).containsExactly(PermFlag.SMS)
    }

    @Test fun `whether the source was verified is kept`() = runTest {
        val store = RoomSnapshotStore(db)
        store.replaceAll(listOf(app("a"), app("b").copy(sourceVerified = false)))
        assertThat(store.all().associate { it.packageName to it.sourceVerified }).containsExactly("a", true, "b", false)
        assertThat(store.flags()).containsExactly("a", PermFlags.of(PermFlag.SMS), "b", PermFlags.of(PermFlag.SMS))
    }

    @Test fun `upsert and remove`() = runTest {
        val store = RoomSnapshotStore(db)
        store.replaceAll(listOf(app("a")))
        store.upsert(listOf(app("b")))
        store.remove(listOf("a"))
        assertThat(store.knownPackagesOrNull()).containsExactly("b")
    }

    @Test fun `sim store keeps only a hash`() = runTest {
        val store = RoomSimStore(db) { t0 }
        assertThat(store.stored()).isNull()
        store.store("abc")
        store.store("def")
        assertThat(store.stored()).isEqualTo("def")
    }

    @Test fun `alert log counts notifications of a severity since a time`() = runTest {
        val log = RoomAlertLog(db)
        log.record(1, Severity.P2, t0, "notif")
        log.record(2, Severity.P2, t0.plus(Duration.ofHours(1)), "notif")
        log.record(3, Severity.P1, t0, "overlay")
        assertThat(log.countNotified(Severity.P2, t0)).isEqualTo(2)
        assertThat(log.countNotified(Severity.P2, t0.plus(Duration.ofMinutes(30)))).isEqualTo(1)
    }

    @Test fun `checklist ticks are stored by country and step`() = runTest {
        val repo = ChecklistRepository(db) { t0 }
        repo.setDone("IN:aadhaar", true)
        repo.setDone("common:g2", true)
        repo.setDone("common:g2", false)
        assertThat(repo.done()).containsExactly("IN:aadhaar")
    }

    @Test fun `integrity results keep the latest`() = runTest {
        val repo = IntegrityStore(db)
        assertThat(repo.latest()).isNull()
        repo.save(t0, "ON", "PLAY_RECOGNIZED")
        repo.save(t0.plusSeconds(10), "OFF", null)
        assertThat(repo.latest()!!.playProtect).isEqualTo("OFF")
    }

    // ---- Efficiency and housekeeping (2026-12-25) ----

    @Test fun `a full scan drops removed apps and keeps the rest, however many there are`() = runTest {
        val store = RoomSnapshotStore(db)
        store.replaceAll((1..1_200).map { app("p$it") })
        store.replaceAll(listOf(app("p1"), app("new")))
        assertThat(store.knownPackagesOrNull()).containsExactly("p1", "new")
    }

    @Test fun `trust the user changed while a scan was running is kept`() = runTest {
        val store = RoomSnapshotStore(db)
        store.replaceAll(listOf(app("q", trusted = true)))
        store.setUserTrusted("q", false)
        store.upsert(listOf(app("q", trusted = true).copy(versionCode = 4)))
        assertThat(store.trusted()).isEmpty()
        assertThat(store.all().single().versionCode).isEqualTo(4)
    }

    @Test fun `old fixed findings are deleted, open and recent ones stay`() = runTest {
        val store = RoomFindingStore(db)
        val old = t0.minus(Duration.ofDays(200))
        fun f(subject: String, state: FindingState, seen: Instant) = Finding(FindingType.SMS_READ, subject, Severity.P2, state, old, seen)
        store.saveAll(listOf(f("old", FindingState.FIXED, old), f("recent", FindingState.FIXED, t0), f("open", FindingState.OPEN, old)))
        RoomHousekeeping(db).prune(t0)
        assertThat(store.all().map { it.subject }).containsExactly("recent", "open")
    }

    @Test fun `alert log rows from a wrong clock no longer count against today`() = runTest {
        val log = RoomAlertLog(db)
        log.record(1, Severity.P2, t0.plus(Duration.ofDays(300)), "notif")
        log.record(2, Severity.P2, t0.minus(Duration.ofDays(60)), "notif")
        log.record(3, Severity.P2, t0, "notif")
        RoomHousekeeping(db).prune(t0)
        assertThat(log.countNotified(Severity.P2, Instant.EPOCH)).isEqualTo(1)
    }

    @Test fun `the newest integrity result is kept however old, and a future one gives way`() = runTest {
        val repo = IntegrityStore(db)
        repo.save(t0.minus(Duration.ofDays(90)), "A", null)
        repo.save(t0.minus(Duration.ofDays(60)), "B", null)
        RoomHousekeeping(db).prune(t0)
        assertThat(repo.latest()!!.playProtect).isEqualTo("B")
        repo.save(t0.plus(Duration.ofDays(300)), "WRONG_CLOCK", null)
        repo.save(t0, "C", null)
        assertThat(repo.latest()!!.playProtect).isEqualTo("C")
    }
}
