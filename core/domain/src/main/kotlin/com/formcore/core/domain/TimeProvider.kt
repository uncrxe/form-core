package com.formcore.core.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface TimeProvider {
    fun currentTimeMillis(): Long
    fun currentLocalDate(): LocalDate
    fun currentZoneId(): ZoneId
}

object SystemTimeProvider : TimeProvider {
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
    override fun currentLocalDate(): LocalDate = LocalDate.now(currentZoneId())
    override fun currentZoneId(): ZoneId = ZoneId.systemDefault()
}

class FixedTimeProvider(
    var nowMs: Long,
    var zoneId: ZoneId = ZoneId.systemDefault(),
) : TimeProvider {
    override fun currentTimeMillis(): Long = nowMs
    override fun currentLocalDate(): LocalDate =
        Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    override fun currentZoneId(): ZoneId = zoneId
}
