package com.mecres.core.testing

import com.mecres.core.common.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

class FakeClock(var instant: Instant = Instant.parse("2026-12-19T09:40:00Z"), var zoneId: ZoneId = ZoneId.of("Asia/Kolkata")) : Clock {
    override fun now(): Instant = instant
    override fun zone(): ZoneId = zoneId
    fun advance(d: Duration) { instant = instant.plus(d) }
}
