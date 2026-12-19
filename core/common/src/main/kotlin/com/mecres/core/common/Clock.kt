package com.mecres.core.common

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** Time source. Everything that reads the time goes through this so tests can move it. */
interface Clock {
    fun now(): Instant
    fun zone(): ZoneId
    fun zonedNow(): ZonedDateTime = now().atZone(zone())
}

object SystemClock : Clock {
    override fun now(): Instant = Instant.now()
    override fun zone(): ZoneId = ZoneId.systemDefault()
}
