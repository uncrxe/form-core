package com.formcore.core.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

object DateUtils {
    private val ISO_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val RU_LOCALE = Locale("ru", "RU")
    private val ISO_DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    fun isValidIsoDateString(value: String?): Boolean {
        if (value == null || !ISO_DATE_REGEX.matches(value)) return false
        return parseIsoDateLocal(value) != null
    }

    fun formatLocalIsoDate(date: LocalDate): String = date.format(ISO_FORMATTER)

    fun parseIsoDateLocal(dateStr: String?): LocalDate? {
        if (dateStr.isNullOrBlank()) return null
        val trimmed = dateStr.trim()
        val prefix = if (trimmed.length >= 10) trimmed.substring(0, 10) else trimmed
        if (!ISO_DATE_REGEX.matches(prefix)) return null
        return try {
            LocalDate.parse(prefix, ISO_FORMATTER)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    /** 0 = Monday .. 6 = Sunday (matching (getDay() + 6) % 7 in JS source). */
    fun getMondayBasedDayOfWeek(date: LocalDate): Int =
        (date.dayOfWeek.value - DayOfWeek.MONDAY.value)

    fun getMondayBasedDayOfWeek(dateStr: String): Int? =
        parseIsoDateLocal(dateStr)?.let(::getMondayBasedDayOfWeek)

    fun getStartOfIsoWeekLocal(referenceDate: LocalDate): LocalDate =
        referenceDate.with(DayOfWeek.MONDAY)

    fun getEndOfIsoWeekLocal(referenceDate: LocalDate): LocalDate =
        referenceDate.with(DayOfWeek.SUNDAY)

    fun isIsoDateInCurrentWeek(dateStr: String, referenceNow: LocalDate): Boolean {
        val parsed = parseIsoDateLocal(dateStr) ?: return false
        val weekStart = getStartOfIsoWeekLocal(referenceNow)
        val weekEnd = getEndOfIsoWeekLocal(referenceNow)
        return !parsed.isBefore(weekStart) && !parsed.isAfter(weekEnd)
    }

    fun getCalendarDaysAgo(dateStr: String, referenceNow: LocalDate): Long? {
        val parsed = parseIsoDateLocal(dateStr) ?: return null
        return ChronoUnit.DAYS.between(parsed, referenceNow)
    }

    fun formatTodayHeaderRu(date: LocalDate): String {
        val formatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", RU_LOCALE)
        val raw = date.format(formatter)
        return raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(RU_LOCALE) else it.toString() }
    }

    fun formatRussianFullDate(dateStr: String): String {
        val parsed = parseIsoDateLocal(dateStr) ?: return dateStr
        val months = listOf(
            "января", "февраля", "марта", "апреля", "мая", "июня",
            "июля", "августа", "сентября", "октября", "ноября", "декабря"
        )
        return "${parsed.dayOfMonth} ${months[parsed.monthValue - 1]} ${parsed.year} г."
    }

    fun resolveCanonicalEpochMs(
        dateStr: String?,
        fallbackEpochMs: Long? = null,
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    ): Long? {
        if (fallbackEpochMs != null && fallbackEpochMs > 0L) return fallbackEpochMs
        val parsed = parseIsoDateLocal(dateStr) ?: return null
        return parsed.atStartOfDay(zoneId).plusHours(12).toInstant().toEpochMilli()
    }

    fun millisUntilNextLocalMidnight(
        nowMs: Long = System.currentTimeMillis(),
        zoneId: java.time.ZoneId = java.time.ZoneId.systemDefault(),
    ): Long {
        val nowZoned = java.time.Instant.ofEpochMilli(nowMs).atZone(zoneId)
        val nextMidnight = nowZoned.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        return (nextMidnight - nowMs).coerceAtLeast(1_000L)
    }
}
