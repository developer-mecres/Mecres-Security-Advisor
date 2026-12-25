package com.mecres.security.watch

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkSchedulerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val now = ZonedDateTime.of(2026, 12, 19, 12, 0, 0, 0, ZoneId.of("Asia/Kolkata"))

    @Before fun init() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
    }

    private fun info(name: String): WorkInfo = WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().single()

    @Test fun `all background jobs from section 13 are scheduled once`() {
        val s = WorkScheduler(context)
        s.scheduleAll(now)
        s.scheduleAll(now)
        listOf(WorkNames.CHANGE_WATCH, WorkNames.DAILY_SCAN, WorkNames.DEVICE_CHECK, WorkNames.SIDELOAD_REMINDER, WorkNames.REMOTE_CONFIG)
            .forEach { assertThat(WorkManager.getInstance(context).getWorkInfosForUniqueWork(it).get()).hasSize(1) }
    }

    @Test fun `change watch runs every 15 minutes, the minimum WorkManager allows`() {
        WorkScheduler(context).scheduleAll(now)
        assertThat(info(WorkNames.CHANGE_WATCH).periodicityInfo!!.repeatIntervalMillis).isEqualTo(TimeUnit.MINUTES.toMillis(15))
    }

    @Test fun `daily scan waits for idle and a battery that isn't low`() {
        WorkScheduler(context).scheduleAll(now)
        val c = info(WorkNames.DAILY_SCAN).constraints
        assertThat(c.requiresDeviceIdle()).isTrue()
        assertThat(c.requiresBatteryNotLow()).isTrue()
        assertThat(info(WorkNames.DAILY_SCAN).periodicityInfo!!.repeatIntervalMillis).isEqualTo(TimeUnit.DAYS.toMillis(1))
    }

    @Test fun `one hourly job checks the device and the SIM`() {
        WorkScheduler(context).scheduleAll(now)
        assertThat(info(WorkNames.DEVICE_CHECK).periodicityInfo!!.repeatIntervalMillis).isEqualTo(TimeUnit.HOURS.toMillis(1))
        assertThat(WorkManager.getInstance(context).getWorkInfosForUniqueWork(WorkNames.OLD_SIM_CHECK).get()).isEmpty()
    }

    @Test fun `the separate SIM job of an older version is cancelled`() {
        val wm = WorkManager.getInstance(context)
        val old = androidx.work.PeriodicWorkRequest.Builder(DeviceCheckWorker::class.java, 1, TimeUnit.HOURS).setInitialDelay(1, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(WorkNames.OLD_SIM_CHECK, androidx.work.ExistingPeriodicWorkPolicy.KEEP, old)
        WorkScheduler(context).scheduleAll(now)
        assertThat(info(WorkNames.OLD_SIM_CHECK).state).isEqualTo(WorkInfo.State.CANCELLED)
    }

    @Test fun `the quiet hours summary is one job, replaced when times change`() {
        val s = WorkScheduler(context)
        s.scheduleSummary(now.plusHours(3), now)
        s.scheduleSummary(now.plusHours(5), now)
        assertThat(WorkManager.getInstance(context).getWorkInfosForUniqueWork(WorkNames.QUIET_SUMMARY).get()
            .count { it.state == WorkInfo.State.ENQUEUED }).isEqualTo(1)
    }

    @Test fun `remote config and integrity need a network`() {
        val s = WorkScheduler(context)
        s.scheduleAll(now)
        s.integrityOnAppOpen()
        assertThat(info(WorkNames.REMOTE_CONFIG).constraints.requiredNetworkType).isEqualTo(androidx.work.NetworkType.CONNECTED)
        assertThat(info(WorkNames.INTEGRITY).constraints.requiredNetworkType).isEqualTo(androidx.work.NetworkType.CONNECTED)
    }

    private class FakeJobs : BackgroundJobs {
        val ran = mutableListOf<String>()
        var fail = false
        var failure: Exception = IllegalStateException("boom")
        val reported = mutableListOf<String>()
        override fun reportFailure(job: String, error: Throwable) { reported += job }
        private suspend fun r(n: String) { if (fail) throw failure; ran += n }
        override suspend fun changeWatch() = r("change")
        override suspend fun fullScan() = r("full")
        override suspend fun deviceCheck() = r("device")
        override suspend fun sideloadReminder() = r("sideload")
        override suspend fun integrityCheck() = r("integrity")
        override suspend fun refreshConfig() = r("config")
        override suspend fun releaseQuietSummary() = r("summary")
    }

    private fun factory(jobs: BackgroundJobs) = object : WorkerFactory() {
        override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
            JobWorkers.create(workerClassName, appContext, workerParameters, jobs)
    }

    @Test fun `each worker runs its job`() = runTest {
        val jobs = FakeJobs()
        listOf(ChangeWatchWorker::class.java, DailyScanWorker::class.java, DeviceCheckWorker::class.java,
            SideloadReminderWorker::class.java, IntegrityWorker::class.java, RemoteConfigWorker::class.java, QuietSummaryWorker::class.java).forEach {
            val w = TestListenableWorkerBuilder.from(context, it).setWorkerFactory(factory(jobs)).build()
            assertThat(w.startWork().get()).isEqualTo(ListenableWorker.Result.success())
        }
        assertThat(jobs.ran).containsExactly("change", "full", "device", "sideload", "integrity", "config", "summary").inOrder()
    }

    @Test fun `a failing job asks to retry instead of crashing`() = runTest {
        val jobs = FakeJobs().apply { fail = true }
        val w = TestListenableWorkerBuilder.from(context, ChangeWatchWorker::class.java).setWorkerFactory(factory(jobs)).build()
        assertThat(w.startWork().get()).isEqualTo(ListenableWorker.Result.retry())
    }

    // ---- Offline review (2026-12-21) ----

    @Test fun `a job that keeps failing (flaky network) retries, then gives up for this run`() = runTest {
        val jobs = FakeJobs().apply { fail = true }
        listOf(0, 1, 2).forEach { attempt ->
            val w = TestListenableWorkerBuilder.from(context, IntegrityWorker::class.java).setWorkerFactory(factory(jobs)).setRunAttemptCount(attempt).build()
            assertThat(w.startWork().get()).isEqualTo(ListenableWorker.Result.retry())
        }
        val last = TestListenableWorkerBuilder.from(context, IntegrityWorker::class.java).setWorkerFactory(factory(jobs))
            .setRunAttemptCount(JobWorker.MAX_ATTEMPTS).build()
        assertThat(last.startWork().get()).isEqualTo(ListenableWorker.Result.failure())
    }

    @Test fun `offline, opening the app many times leaves one Play Protect check waiting for a network`() {
        val s = WorkScheduler(context)
        repeat(5) { s.integrityOnAppOpen() }
        val all = WorkManager.getInstance(context).getWorkInfosForUniqueWork(WorkNames.INTEGRITY).get()
        assertThat(all).hasSize(1)
        assertThat(all.single().state).isEqualTo(WorkInfo.State.ENQUEUED) // no network in the test: it waits
    }

    @Test fun `the waiting check is held only by the network, and its worker runs the check`() = runTest {
        // Running it through WorkManager's own scheduler deadlocks under Robolectric (the worker starts on
        // the main looper the test thread is blocked on), so: the request waits on a network and nothing
        // else, and the same worker class, run directly, does the check.
        WorkScheduler(context).integrityOnAppOpen()
        val c = info(WorkNames.INTEGRITY).constraints
        assertThat(c.requiredNetworkType).isEqualTo(androidx.work.NetworkType.CONNECTED)
        assertThat(c.requiresDeviceIdle()).isFalse()
        assertThat(c.requiresCharging()).isFalse()
        assertThat(c.requiresBatteryNotLow()).isFalse()
        val jobs = FakeJobs()
        val w = TestListenableWorkerBuilder.from(context, IntegrityWorker::class.java).setWorkerFactory(factory(jobs)).build()
        assertThat(w.startWork().get()).isEqualTo(ListenableWorker.Result.success())
        assertThat(jobs.ran).containsExactly("integrity")
    }

    @Test fun `on-device jobs need no network, so they run in airplane mode`() {
        WorkScheduler(context).scheduleAll(now)
        listOf(WorkNames.CHANGE_WATCH, WorkNames.DAILY_SCAN, WorkNames.DEVICE_CHECK, WorkNames.SIDELOAD_REMINDER).forEach {
            assertThat(info(it).constraints.requiredNetworkType).isEqualTo(androidx.work.NetworkType.NOT_REQUIRED)
        }
    }

    @Test fun `scheduling again on every app start keeps the same jobs (no duplicates after a reboot or kill)`() {
        val s = WorkScheduler(context)
        s.scheduleAll(now)
        val ids = listOf(WorkNames.CHANGE_WATCH, WorkNames.DAILY_SCAN).associateWith { info(it).id }
        s.scheduleAll(now.plusHours(1))
        ids.forEach { (name, id) -> assertThat(info(name).id).isEqualTo(id) }
    }

    private suspend fun runOnce(jobs: BackgroundJobs, attempt: Int) {
        TestListenableWorkerBuilder.from(context, IntegrityWorker::class.java).setWorkerFactory(factory(jobs)).setRunAttemptCount(attempt).build().startWork().get()
    }

    @Test fun `a failing job is reported`() = runTest {
        val jobs = FakeJobs().apply { fail = true }
        runOnce(jobs, attempt = 0)
        assertThat(jobs.reported).containsExactly("IntegrityWorker")
    }

    @Test fun `a flaky network is reported only when the retries run out, a stuck step at once`() = runTest {
        val jobs = FakeJobs().apply { fail = true; failure = java.io.IOException("offline") }
        runOnce(jobs, attempt = 0)
        assertThat(jobs.reported).isEmpty()
        runOnce(jobs, attempt = JobWorker.MAX_ATTEMPTS)
        assertThat(jobs.reported).hasSize(1)
        jobs.failure = com.mecres.security.risk.OperationHung("read-apps")
        runOnce(jobs, attempt = 0)
        assertThat(jobs.reported).hasSize(2)
    }
}
