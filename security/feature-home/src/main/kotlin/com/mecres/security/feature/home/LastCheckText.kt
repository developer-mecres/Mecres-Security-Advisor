package com.mecres.security.feature.home

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** The "Last check" tile: the time for today, otherwise the date (a time alone would mislead). */
object LastCheckText {
    fun format(millis: Long, now: Instant, zone: ZoneId, locale: Locale = Locale.getDefault()): String {
        val at = Instant.ofEpochMilli(millis).atZone(zone)
        val formatter = if (at.toLocalDate() == now.atZone(zone).toLocalDate()) {
            DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        } else {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT)
        }
        return at.format(formatter.withLocale(locale))
    }
}
