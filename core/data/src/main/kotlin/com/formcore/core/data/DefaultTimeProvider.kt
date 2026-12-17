package com.formcore.core.data

import com.formcore.core.domain.SystemTimeProvider
import com.formcore.core.domain.TimeProvider
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultTimeProvider @Inject constructor() : TimeProvider {
    override fun currentTimeMillis(): Long = SystemTimeProvider.currentTimeMillis()
    override fun currentLocalDate(): LocalDate = SystemTimeProvider.currentLocalDate()
    override fun currentZoneId(): ZoneId = SystemTimeProvider.currentZoneId()
}
