package com.mecres.core.telemetry

data class Overflow(val screen: String, val stringKey: String, val locale: String, val fontScale: Float, val widthDp: Int)

interface ReportedKeysStore {
    fun contains(key: String): Boolean
    fun add(key: String)
}

/**
 * In-app text overflow report (S6 step 3): only screen, string key, locale, font scale and
 * width; never the text. One report per key per app version per install.
 */
class OverflowReporter(
    private val appVersion: String,
    private val store: ReportedKeysStore,
    private val send: (Map<String, Any>) -> Unit,
) {
    fun report(o: Overflow) {
        val key = "$appVersion|${o.stringKey}"
        if (store.contains(key)) return
        store.add(key)
        send(
            linkedMapOf(
                "screen" to o.screen,
                "string_key" to o.stringKey,
                "locale" to o.locale,
                "font_scale" to o.fontScale,
                "width_dp" to o.widthDp,
            ),
        )
    }
}
