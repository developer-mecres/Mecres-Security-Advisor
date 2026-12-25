package com.mecres.security.risk

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Duration
import java.time.Instant

/** What happened on one app open, for tests and logs (no app or user data in it). */
data class AppOpenRun(val ran: List<String>, val failed: List<String>, val skipped: Boolean = false)

/**
 * Section 13's "on app open" column: the change watch (or a full scan when the last one is over
 * 6 hours old), the device check, and a Play Protect check if the last one is over a day old.
 *
 * Offline review (2026-12-21): none of this ran before, because nothing called it, so a phone
 * whose background work was held back by the system never caught up when the user opened the app,
 * and the Play Protect check never ran at all.
 *
 * Everything here works with no network: the scans read only the phone. The Play Protect check is
 * only asked for: WorkManager holds it until there is a network, so opening the app offline never
 * waits on it. One step failing doesn't stop the others, and nothing here can crash the app.
 */
class AppOpenRoutine(
    private val onboardingDone: suspend () -> Boolean,
    private val scanIfStale: suspend () -> Boolean,
    private val changeWatch: suspend () -> Unit,
    private val deviceCheck: suspend () -> Unit,
    private val requestIntegrityCheck: () -> Unit,
    private val now: () -> Instant,
    private val minGap: Duration = Duration.ofMinutes(1),
    private val failures: FailureReporter = FailureReporter.None,
) {
    private val lock = Mutex()
    private var lastRun: Instant? = null

    /** Rotating the phone or coming back from the share sheet re-opens the screen: at most once a minute. */
    suspend fun run(): AppOpenRun = lock.withLock {
        val t = now()
        // Not when the clock went back: the last run then looks like the future.
        val tooSoon = lastRun?.let { !t.isBefore(it) && Duration.between(it, t) < minGap } ?: false
        if (tooSoon || !onboardingDone()) return@withLock AppOpenRun(emptyList(), emptyList(), skipped = true)
        lastRun = t
        val ran = mutableListOf<String>()
        val failed = mutableListOf<String>()
        suspend fun step(name: String, block: suspend () -> Unit) {
            try {
                block(); ran += name
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                failed += name // retried by its WorkManager job or the next app open
                failures.reportSafely("app-open-$name", e)
            }
        }
        step("integrity") { requestIntegrityCheck() }
        step("scan") { if (!scanIfStale()) changeWatch() }
        step("device") { deviceCheck() }
        AppOpenRun(ran, failed)
    }
}
