package com.mecres.security.watch

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.mecres.core.telemetry.ErrorReports
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Shared body: run the job, retry on failure (never crash the process from background). */
abstract class JobWorker(context: Context, params: WorkerParameters, private val jobs: BackgroundJobs) : CoroutineWorker(context, params) {
    protected abstract suspend fun run(jobs: BackgroundJobs)

    override suspend fun doWork(): Result = try {
        run(jobs)
        Result.success()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // A background job must never crash the app; WorkManager retries with backoff.
        ErrorReports.report(e, "job:${javaClass.simpleName}")
        if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
    }

    companion object { const val MAX_ATTEMPTS = 3 }
}

@HiltWorker class ChangeWatchWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.changeWatch()
}

@HiltWorker class DailyScanWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.fullScan()
}

@HiltWorker class DeviceCheckWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.deviceCheck()
}

/** SIM is part of the device check; this runs it hourly (section 13). */
@HiltWorker class SimCheckWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.deviceCheck()
}

@HiltWorker class SideloadReminderWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.sideloadReminder()
}

@HiltWorker class IntegrityWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.integrityCheck()
}

@HiltWorker class RemoteConfigWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.refreshConfig()
}

@HiltWorker class QuietSummaryWorker @AssistedInject constructor(@Assisted c: Context, @Assisted p: WorkerParameters, jobs: BackgroundJobs) : JobWorker(c, p, jobs) {
    override suspend fun run(jobs: BackgroundJobs) = jobs.releaseQuietSummary()
}

/** Builds workers without Hilt (tests, or a custom WorkerFactory). */
object JobWorkers {
    fun create(className: String, c: Context, p: WorkerParameters, jobs: BackgroundJobs): ListenableWorker? = when (className) {
        ChangeWatchWorker::class.java.name -> ChangeWatchWorker(c, p, jobs)
        DailyScanWorker::class.java.name -> DailyScanWorker(c, p, jobs)
        DeviceCheckWorker::class.java.name -> DeviceCheckWorker(c, p, jobs)
        SimCheckWorker::class.java.name -> SimCheckWorker(c, p, jobs)
        SideloadReminderWorker::class.java.name -> SideloadReminderWorker(c, p, jobs)
        IntegrityWorker::class.java.name -> IntegrityWorker(c, p, jobs)
        RemoteConfigWorker::class.java.name -> RemoteConfigWorker(c, p, jobs)
        QuietSummaryWorker::class.java.name -> QuietSummaryWorker(c, p, jobs)
        else -> null
    }
}
