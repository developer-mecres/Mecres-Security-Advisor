package com.mecres.security.risk

import java.time.Duration
import java.time.Instant

/** Deletes old rows nothing reads any more, so the database doesn't grow for as long as the app is installed. */
fun interface Housekeeping {
    suspend fun prune(now: Instant)

    companion object {
        val None = Housekeeping { }

        /** Fixed findings: long enough to look back on, and one that returns simply opens again. */
        val KEEP_FIXED: Duration = Duration.ofDays(90)

        /** Only today's alerts are counted. */
        val KEEP_ALERT_LOG: Duration = Duration.ofDays(30)
        val KEEP_INTEGRITY: Duration = Duration.ofDays(30)

        /** Rows dated later than this were written while the clock was wrong, and would distort today's counts. */
        val FUTURE_SLACK: Duration = Duration.ofDays(1)
    }
}
