package com.mecres.security.watch

import com.mecres.core.telemetry.ErrorReports
/** What the background workers do (section 13). The app module implements it. */
interface BackgroundJobs {
    suspend fun changeWatch()
    suspend fun fullScan()
    suspend fun deviceCheck()
    suspend fun sideloadReminder()
    suspend fun integrityCheck()
    suspend fun refreshConfig()
    suspend fun releaseQuietSummary()

    /** A job failed; it may still be retried. */
    fun reportFailure(job: String, error: Throwable) = ErrorReports.report(error, "job:$job")
}

object WorkNames {
    const val CHANGE_WATCH = "change_watch"
    const val DAILY_SCAN = "daily_scan"
    const val DEVICE_CHECK = "device_check"
    /** No longer scheduled, only cancelled: DEVICE_CHECK covers it. */
    const val OLD_SIM_CHECK = "sim_check"
    const val SIDELOAD_REMINDER = "sideload_reminder"
    const val INTEGRITY = "integrity"
    const val REMOTE_CONFIG = "remote_config"
    const val QUIET_SUMMARY = "quiet_summary"
}
