package com.mecres.security.feature.home

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/** How long "Not now" hides a fix. */
object FixSnooze {
    val PERIOD: Duration = Duration.ofDays(7)

    /**
     * Keys still hidden at [now]. An end further away than [PERIOD] means the phone's clock was
     * moved back; it is ignored so a fix can't stay hidden for ever.
     */
    fun active(until: Map<String, Long>, now: Long): Set<String> =
        until.filterValues { it > now && it - now <= PERIOD.toMillis() }.keys
}

/** "Not now" for the self-tick items, which have no finding to dismiss. Thread safe. */
@Singleton
class FixSnoozeStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs by lazy { context.getSharedPreferences("home_fix_snooze", Context.MODE_PRIVATE) }
    private val state = MutableStateFlow<Map<String, Long>?>(null)

    /** Null until [load] or [snooze] has run. */
    val until: StateFlow<Map<String, Long>?> = state

    /** Reads the disk: call off the main thread. */
    @Synchronized
    fun load() {
        state.value = prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
    }

    @Synchronized
    fun snooze(key: String, now: Long) {
        prefs.edit().putLong(key, now + FixSnooze.PERIOD.toMillis()).apply()
        load()
    }
}
