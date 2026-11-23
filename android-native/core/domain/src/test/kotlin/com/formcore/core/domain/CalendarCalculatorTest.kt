package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.HeatmapDayStatus
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalendarCalculatorTest {

    private fun sampleWorkout(
        id: String,
        date: String,
        status: WorkoutSessionStatus = WorkoutSessionStatus.COMPLETED,
        durationMinutes: Int = 45,
        volumeKg: Double = 2500.0,
    ) = WorkoutSession(
        id = id,
        name = "Тренировка $id",
        date = date,
        startTime = "18:00",
        durationMinutes = durationMinutes,
        totalVolumeKg = volumeKg,
        status = status,
    )

    private fun sampleSport(
        id: String,
        date: String,
        type: SportType = SportType.BOXING,
        status: SportSessionStatus = SportSessionStatus.COMPLETED,
        durationMinutes: Int = 60,
        loadScore: Int = 420,
    ) = SportSession(
        id = id,
        sportType = type,
        title = "Спорт $id",
        date = date,
        plannedDurationMinutes = durationMinutes,
        actualDurationMinutes = durationMinutes,
        intensity = ActivityIntensity.HIGH,
        status = status,
        loadScore = loadScore,
    )

    @Test
    fun `getWorkoutsPluralRu handles Russian grammatical cases accurately`() {
        assertEquals("тренировок", CalendarCalculator.getWorkoutsPluralRu(0))
        assertEquals("тренировка", CalendarCalculator.getWorkoutsPluralRu(1))
        assertEquals("тренировки", CalendarCalculator.getWorkoutsPluralRu(2))
        assertEquals("тренировки", CalendarCalculator.getWorkoutsPluralRu(4))
        assertEquals("тренировок", CalendarCalculator.getWorkoutsPluralRu(5))
        assertEquals("тренировок", CalendarCalculator.getWorkoutsPluralRu(11))
        assertEquals("тренировок", CalendarCalculator.getWorkoutsPluralRu(14))
        assertEquals("тренировка", CalendarCalculator.getWorkoutsPluralRu(21))
        assertEquals("тренировки", CalendarCalculator.getWorkoutsPluralRu(23))
    }

    @Test
    fun `buildAnnualCalendarData handles leap and non-leap years and marks future days`() {
        val today = LocalDate.of(2026, 6, 15)
        val data2026 = CalendarCalculator.buildAnnualCalendarData(
            year = 2026,
            workoutSessions = listOf(sampleWorkout("w1", "2026-06-15")),
            today = today,
        )
        assertEquals(365, data2026.totalDays)
        assertEquals(365, data2026.squares.size)
        assertEquals(1, data2026.completedWorkoutsCount)
        assertEquals(1, data2026.completedDaysCount)

        val todaySquare = data2026.squares.first { it.dateStr == "2026-06-15" }
        assertTrue(todaySquare.isToday)
        assertEquals(HeatmapDayStatus.COMPLETED, todaySquare.status)

        val futureSquare = data2026.squares.first { it.dateStr == "2026-06-16" }
        assertFalse(futureSquare.isToday)
        assertEquals(HeatmapDayStatus.FUTURE, futureSquare.status)

        val data2024 = CalendarCalculator.buildAnnualCalendarData(
            year = 2024,
            workoutSessions = emptyList(),
            today = today,
        )
        assertEquals(366, data2024.totalDays)
    }

    @Test
    fun `deriveRealActivityMap marks completed sport sessions and ignores unscheduled raw skips`() {
        // 2026-06-15 is Monday (dayOfWeekIndex = 0)
        // 2026-06-16 is Tuesday (dayOfWeekIndex = 1)
        val schedule = listOf(
            WeeklyScheduleDay(
                dayOfWeek = 0,
                dayName = "Пн",
                fullDayName = "Понедельник",
                activities = listOf(
                    DayActivityItem(
                        id = "act1",
                        sportType = SportType.STRENGTH,
                        title = "Жим",
                        durationMinutes = 60,
                    )
                ),
            ),
            WeeklyScheduleDay(dayOfWeek = 1, dayName = "Вт", fullDayName = "Вторник", activities = emptyList()),
        )

        val map = CalendarCalculator.deriveRealActivityMap(
            workoutSessions = listOf(sampleWorkout("w1", "2026-06-10", WorkoutSessionStatus.COMPLETED)),
            sportSessions = listOf(
                sampleSport("s1", "2026-06-12", SportType.RUNNING, SportSessionStatus.COMPLETED),
                sampleSport("s2", "2026-06-13", SportType.REST, SportSessionStatus.COMPLETED),
            ),
            weeklySchedule = schedule,
            rawSkipMap = mapOf(
                "2026-06-15" to CalendarDayStatus.SKIPPED, // Scheduled -> valid skip
                "2026-06-16" to CalendarDayStatus.SKIPPED, // Not scheduled -> ignored
            ),
        )

        assertEquals(CalendarDayStatus.COMPLETED, map["2026-06-10"])
        assertEquals(CalendarDayStatus.COMPLETED, map["2026-06-12"])
        assertEquals(null, map["2026-06-13"])
        assertEquals(CalendarDayStatus.SKIPPED, map["2026-06-15"])
        assertEquals(null, map["2026-06-16"])
    }

    @Test
    fun `calculateYearStats computes consecutive active streak ending today or yesterday`() {
        val today = LocalDate.of(2026, 6, 15)
        val sessions = listOf(
            sampleWorkout("w1", "2026-06-12"),
            sampleWorkout("w2", "2026-06-13"),
            sampleWorkout("w3", "2026-06-14"),
        )
        val statsFromYesterday = CalendarCalculator.calculateYearStats(
            year = 2026,
            workoutSessions = sessions,
            today = today,
        )
        assertEquals(3, statsFromYesterday.streakDays)
        assertEquals(3, statsFromYesterday.completed)

        val brokenStats = CalendarCalculator.calculateYearStats(
            year = 2026,
            workoutSessions = listOf(sampleWorkout("old", "2026-06-10")),
            today = today,
        )
        assertEquals(0, brokenStats.streakDays)
    }

    @Test
    fun `calculateTotalActivityStats aggregates strength and non-rest sports accurately`() {
        val stats = CalendarCalculator.calculateTotalActivityStats(
            workoutSessions = listOf(
                sampleWorkout("w1", "2026-06-14", WorkoutSessionStatus.COMPLETED, durationMinutes = 50, volumeKg = 3000.0),
                sampleWorkout("w2", "2026-06-15", WorkoutSessionStatus.IN_PROGRESS, durationMinutes = 20, volumeKg = 500.0),
            ),
            sportSessions = listOf(
                sampleSport("s1", "2026-06-15", SportType.BOXING, SportSessionStatus.COMPLETED, durationMinutes = 40, loadScore = 320),
                sampleSport("s2", "2026-06-13", SportType.REST, SportSessionStatus.COMPLETED, durationMinutes = 0, loadScore = 0),
            ),
        )

        assertEquals(1, stats.completedWorkoutsCount)
        assertEquals(1, stats.completedSportsCount)
        assertEquals(2, stats.totalSessionsCount)
        assertEquals(90, stats.totalActiveMinutes)
        assertEquals(30 + 320, stats.totalLoadScore)
        assertEquals(1, stats.sportCounts[SportType.STRENGTH])
        assertEquals(1, stats.sportCounts[SportType.BOXING])
        assertEquals(1, stats.sportCounts[SportType.REST])
    }
}
