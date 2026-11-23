package com.formcore.core.domain

import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.HeatmapDayStatus
import com.formcore.core.model.OverviewYearStats
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.TotalActivityStats
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.time.Year
import kotlin.math.abs
import kotlin.math.roundToInt

object CalendarCalculator {

    val MONTH_SHORT_NAMES = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    fun getWorkoutsPluralRu(count: Int): String {
        val absCount = abs(count)
        val mod10 = absCount % 10
        val mod100 = absCount % 100
        return when {
            mod10 == 1 && mod100 != 11 -> "тренировка"
            mod10 in 2..4 && (mod100 < 10 || mod100 >= 20) -> "тренировки"
            else -> "тренировок"
        }
    }

    fun getCompletedWorkoutSessions(sessions: List<WorkoutSession>): List<WorkoutSession> =
        sessions.filter { it.status == WorkoutSessionStatus.COMPLETED && DateUtils.isValidIsoDateString(it.date) }

    /**
     * Derives the real activity map from persisted strength workouts, sport sessions,
     * weekly schedule, and confirmed skip entries.
     * Per FORM_ANDROID_FINAL_REVIEW, completed non-rest SportSessions are included alongside
     * completed WorkoutSessions so multi-sport days accurately appear as completed on the heatmap.
     */
    fun deriveRealActivityMap(
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession> = emptyList(),
        weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
        rawSkipMap: Map<String, CalendarDayStatus> = emptyMap(),
    ): Map<String, CalendarDayStatus> {
        val result = linkedMapOf<String, CalendarDayStatus>()

        for (session in workoutSessions) {
            if (session.status == WorkoutSessionStatus.COMPLETED && DateUtils.isValidIsoDateString(session.date)) {
                result[session.date] = CalendarDayStatus.COMPLETED
            }
        }

        for (sport in sportSessions) {
            if (sport.status == SportSessionStatus.COMPLETED &&
                sport.sportType != SportType.REST &&
                DateUtils.isValidIsoDateString(sport.date)
            ) {
                result[sport.date] = CalendarDayStatus.COMPLETED
            }
        }

        for (session in workoutSessions) {
            if (session.status == WorkoutSessionStatus.SKIPPED &&
                DateUtils.isValidIsoDateString(session.date) &&
                result[session.date] != CalendarDayStatus.COMPLETED
            ) {
                result[session.date] = CalendarDayStatus.SKIPPED
            }
        }

        for (sport in sportSessions) {
            if (sport.status == SportSessionStatus.SKIPPED &&
                DateUtils.isValidIsoDateString(sport.date) &&
                result[sport.date] != CalendarDayStatus.COMPLETED
            ) {
                result[sport.date] = CalendarDayStatus.SKIPPED
            }
        }

        for ((dateStr, rawStatus) in rawSkipMap) {
            if (rawStatus != CalendarDayStatus.SKIPPED || !DateUtils.isValidIsoDateString(dateStr)) continue
            if (result[dateStr] == CalendarDayStatus.COMPLETED) continue
            val dow = DateUtils.getMondayBasedDayOfWeek(dateStr) ?: continue
            val hasScheduledActivity = weeklySchedule.getOrNull(dow)?.activities?.isNotEmpty() == true
            if (hasScheduledActivity) {
                result[dateStr] = CalendarDayStatus.SKIPPED
            }
        }

        return result
    }

    fun buildAnnualCalendarData(
        year: Int,
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession> = emptyList(),
        weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
        rawActivityMap: Map<String, CalendarDayStatus> = emptyMap(),
        today: LocalDate = LocalDate.now(),
    ): AnnualCalendarData {
        val todayStr = DateUtils.formatLocalIsoDate(today)
        val completedWorkouts = getCompletedWorkoutSessions(workoutSessions)
        val completedByDate = completedWorkouts.groupBy { it.date }

        val yearPrefix = "$year-"
        var completedWorkoutsCount = completedWorkouts.count { it.date.startsWith(yearPrefix) }
        val completedSportDatesInYear = sportSessions
            .filter {
                it.status == SportSessionStatus.COMPLETED &&
                    it.sportType != SportType.REST &&
                    DateUtils.isValidIsoDateString(it.date) &&
                    it.date.startsWith(yearPrefix)
            }
        completedWorkoutsCount += completedSportDatesInYear.size

        val realActivityMap = deriveRealActivityMap(
            workoutSessions = workoutSessions,
            sportSessions = sportSessions,
            weeklySchedule = weeklySchedule,
            rawSkipMap = rawActivityMap,
        )

        val totalDays = if (Year.isLeap(year.toLong())) 366 else 365
        val janFirst = LocalDate.of(year, 1, 1)
        val janFirstDayOffset = DateUtils.getMondayBasedDayOfWeek(janFirst)

        val squares = ArrayList<AnnualCalendarSquare>(totalDays)
        var completedDaysCount = 0
        var missedCount = 0

        for (i in 0 until totalDays) {
            val date = janFirst.plusDays(i.toLong())
            val dateStr = DateUtils.formatLocalIsoDate(date)
            val dayOfWeekIndex = DateUtils.getMondayBasedDayOfWeek(date)
            val weekIndex = (i + janFirstDayOffset) / 7
            val isToday = dateStr == todayStr
            val isFuture = dateStr > todayStr

            val workoutsForDay = completedByDate[dateStr].orEmpty()
            val mappedStatus = realActivityMap[dateStr]

            val status = when {
                isFuture -> HeatmapDayStatus.FUTURE
                workoutsForDay.isNotEmpty() || mappedStatus == CalendarDayStatus.COMPLETED -> {
                    completedDaysCount++
                    HeatmapDayStatus.COMPLETED
                }
                mappedStatus == CalendarDayStatus.SKIPPED -> {
                    missedCount++
                    HeatmapDayStatus.SKIPPED
                }
                else -> HeatmapDayStatus.NONE
            }

            squares.add(
                AnnualCalendarSquare(
                    dateStr = dateStr,
                    dayOfYear = i + 1,
                    weekIndex = weekIndex,
                    dayOfWeekIndex = dayOfWeekIndex,
                    status = status,
                    isToday = isToday,
                    completedWorkouts = workoutsForDay,
                )
            )
        }

        return AnnualCalendarData(
            year = year,
            squares = squares,
            completedDaysCount = completedDaysCount,
            completedWorkoutsCount = completedWorkoutsCount,
            missedCount = missedCount,
            totalDays = totalDays,
        )
    }

    fun computeMonthStartColumns(year: Int): Map<Int, String> {
        val map = linkedMapOf<Int, String>()
        val janFirst = LocalDate.of(year, 1, 1)
        val startDowOffset = DateUtils.getMondayBasedDayOfWeek(janFirst)

        for (month in 1..12) {
            val firstOfMonth = LocalDate.of(year, month, 1)
            val dayOfYear0Based = firstOfMonth.dayOfYear - 1
            val weekIdx = (dayOfYear0Based + startDowOffset) / 7
            if (!map.containsKey(weekIdx)) {
                map[weekIdx] = MONTH_SHORT_NAMES[month - 1]
            }
        }
        return map
    }

    fun calculateYearStats(
        year: Int,
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession> = emptyList(),
        weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
        rawSkipMap: Map<String, CalendarDayStatus> = emptyMap(),
        today: LocalDate = LocalDate.now(),
    ): OverviewYearStats {
        val map = deriveRealActivityMap(
            workoutSessions = workoutSessions,
            sportSessions = sportSessions,
            weeklySchedule = weeklySchedule,
            rawSkipMap = rawSkipMap,
        )
        val yearPrefix = year.toString()
        var completed = 0
        var skipped = 0

        for ((dateStr, status) in map) {
            if (dateStr.startsWith(yearPrefix)) {
                if (status == CalendarDayStatus.COMPLETED) completed++
                if (status == CalendarDayStatus.SKIPPED) skipped++
            }
        }

        val streak = calculateWorkoutStreakDays(map, today)
        return OverviewYearStats(
            total = completed + skipped,
            completed = completed,
            skipped = skipped,
            streakDays = streak,
        )
    }

    fun calculateWorkoutStreakDays(
        activityMap: Map<String, CalendarDayStatus>,
        today: LocalDate = LocalDate.now(),
    ): Int {
        val hasAnyCompleted = activityMap.values.any { it == CalendarDayStatus.COMPLETED }
        if (!hasAnyCompleted) return 0

        val todayStr = DateUtils.formatLocalIsoDate(today)
        var checkDate = if (activityMap[todayStr] == CalendarDayStatus.COMPLETED) {
            today
        } else {
            today.minusDays(1)
        }

        var streak = 0
        while (activityMap[DateUtils.formatLocalIsoDate(checkDate)] == CalendarDayStatus.COMPLETED) {
            streak++
            checkDate = checkDate.minusDays(1)
        }
        return streak
    }

    fun calculateTotalActivityStats(
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
    ): TotalActivityStats {
        val completedWorkouts = workoutSessions.filter { it.status == WorkoutSessionStatus.COMPLETED }
        val completedSports = sportSessions.filter {
            it.status == SportSessionStatus.COMPLETED && it.sportType != SportType.REST
        }

        val totalStrengthMinutes = completedWorkouts.sumOf { it.durationMinutes.coerceAtLeast(0) }
        val totalSportMinutes = completedSports.sumOf {
            (it.actualDurationMinutes ?: it.plannedDurationMinutes).coerceAtLeast(0)
        }

        val strengthLoadPoints = completedWorkouts.sumOf { (it.totalVolumeKg / 100.0).roundToInt() }
        val sportLoadPoints = completedSports.sumOf { it.loadScore ?: 0 }

        val sportCounts = SportType.entries.associateWith { type ->
            when (type) {
                SportType.STRENGTH -> completedWorkouts.size
                SportType.REST -> sportSessions.count { it.sportType == SportType.REST }
                else -> completedSports.count { it.sportType == type }
            }
        }

        return TotalActivityStats(
            completedWorkoutsCount = completedWorkouts.size,
            completedSportsCount = completedSports.size,
            totalSessionsCount = completedWorkouts.size + completedSports.size,
            totalActiveMinutes = totalStrengthMinutes + totalSportMinutes,
            totalLoadScore = strengthLoadPoints + sportLoadPoints,
            sportCounts = sportCounts,
        )
    }
}
