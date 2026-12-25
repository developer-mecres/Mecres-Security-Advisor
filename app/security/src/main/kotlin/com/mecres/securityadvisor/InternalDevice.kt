package com.mecres.securityadvisor

import android.content.Context

/**
 * Is this the maker's own phone or build? Every debug build is. A release build becomes internal
 * only when someone at the phone enters the hidden key sequence (see [SecretSequence]); the same
 * sequence turns it off. No serial numbers or personal data are involved: one local flag, in the
 * app's private storage, never backed up. Thread-safe.
 */
object InternalDevice {
    private const val PREFS = "mecres_internal"
    private const val KEY = "internal"

    fun isInternal(context: Context): Boolean = BuildConfig.DEBUG || prefs(context).getBoolean(KEY, false)

    /** Flips the opt-in and returns its new value. */
    @Synchronized
    fun toggle(context: Context): Boolean {
        val on = !prefs(context).getBoolean(KEY, false)
        prefs(context).edit().putBoolean(KEY, on).apply()
        return on
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
