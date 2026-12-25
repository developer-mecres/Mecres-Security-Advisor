package com.mecres.security.watch

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.mecres.security.risk.Schedules
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Background work inventory (section 13). No foreground service: alerts can be up to about
 * 15 minutes late, longer in Doze (Arif accepted).
 */
class WorkScheduler(private val context: Context) {
    private val wm get() = WorkManager.getInstance(context)

    fun scheduleAll(now: ZonedDateTime) {
        periodic<ChangeWatchWorker>(WorkNames.CHANGE_WATCH, Duration.ofMinutes(15))
        periodic<DailyScanWorker>(
            WorkNames.DAILY_SCAN, Duration.ofDays(1), Duration.between(now, Schedules.dailyScanAt(now)),
            Constraints.Builder().setRequiresDeviceIdle(true).setRequiresBatteryNotLow(true).build(),
        )
        // Device settings and SIM in one job. Versions before 2026-12-25 also had a second, identical one.
        periodic<DeviceCheckWorker>(WorkNames.DEVICE_CHECK, Duration.ofHours(1))
        wm.cancelUniqueWork(WorkNames.OLD_SIM_CHECK)
        periodic<SideloadReminderWorker>(WorkNames.SIDELOAD_REMINDER, Duration.ofDays(1), Duration.between(now, Schedules.sideloadReminderAt(now)))
        periodic<RemoteConfigWorker>(WorkNames.REMOTE_CONFIG, Duration.ofDays(1), constraints = network)
    }

    /** On app open; the worker itself skips the check if the last one is under 24 h old. */
    fun integrityOnAppOpen() {
        wm.enqueueUniqueWork(WorkNames.INTEGRITY, ExistingWorkPolicy.KEEP, oneTime<IntegrityWorker>(Duration.ZERO, network))
    }

    fun runNow(name: String, worker: Class<out ListenableWorker>) {
        wm.enqueueUniqueWork("$name-now", ExistingWorkPolicy.REPLACE, OneTimeWorkRequest.Builder(worker).build())
    }

    /** One-time job at the end of quiet hours, re-set whenever the times change (section 6). */
    fun scheduleSummary(at: ZonedDateTime, now: ZonedDateTime) {
        val delay = Duration.between(now, at).coerceAtLeast(Duration.ZERO)
        wm.enqueueUniqueWork(WorkNames.QUIET_SUMMARY, ExistingWorkPolicy.REPLACE, oneTime<QuietSummaryWorker>(delay, Constraints.NONE))
    }

    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    private inline fun <reified W : ListenableWorker> periodic(
        name: String,
        every: Duration,
        initialDelay: Duration = Duration.ZERO,
        constraints: Constraints = Constraints.NONE,
    ) {
        val req = PeriodicWorkRequest.Builder(W::class.java, every.toMillis(), TimeUnit.MILLISECONDS)
            .setInitialDelay(initialDelay.toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            // WorkManager refuses backoff on an idle-only job (the daily scan); it retries in the next idle window.
            .apply { if (!constraints.requiresDeviceIdle()) setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_AFTER.toMillis(), TimeUnit.MILLISECONDS) }
            .build()
        // A job aimed at a clock time is left alone once scheduled. UPDATE keeps the first enqueue
        // time but takes the new delay, so each app start moved the 10:00 reminder earlier (F9).
        val policy = if (initialDelay.isZero) ExistingPeriodicWorkPolicy.UPDATE else ExistingPeriodicWorkPolicy.KEEP
        wm.enqueueUniquePeriodicWork(name, policy, req)
    }

    private inline fun <reified W : ListenableWorker> oneTime(delay: Duration, constraints: Constraints) =
        OneTimeWorkRequest.Builder(W::class.java)
            .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_AFTER.toMillis(), TimeUnit.MILLISECONDS)
            .build()

    companion object {
        /**
         * Offline review (2026-12-21): a failed job (flaky network, a server error, a captive
         * portal) retries after 1, 2 and then 4 minutes, at most [JobWorker.MAX_ATTEMPTS] tries a
         * run. Jobs that need a network don't start at all while there is none: WorkManager holds
         * them, also across app kills and reboots, and runs them when the phone is back online.
         */
        val RETRY_AFTER: Duration = Duration.ofMinutes(1)
    }
}
