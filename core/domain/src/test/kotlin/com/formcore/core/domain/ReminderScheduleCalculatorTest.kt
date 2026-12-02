package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.AppSettings
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleCalculatorTest {

    private val zone = ZoneId.of("Europe/Moscow")

    private fun scheduleWithStrengthAndSport(dayOfWeek: Int): List<WeeklyScheduleDay> =
        (0..6).map { dow ->
            if (dow == dayOfWeek) {
                WeeklyScheduleDay(
                    dayOfWeek = dow,
                    dayName = "Пн",
                    fullDayName = "Понедельник",
                    activities = listOf(
                        DayActivityItem(
                            id = "a_str",
                            sportType = SportType.STRENGTH,
                            title = "Жим и спина",
                            startTime = "18:30",
                            durationMinutes = 60,
                            intensity = ActivityIntensity.HIGH,
                        ),
                        DayActivityItem(
                            id = "a_run",
                            sportType = SportType.RUNNING,
                            title = "Лёгкий бег",
                            startTime = "20:00",
                            durationMinutes = 30,
                            intensity = ActivityIntensity.MEDIUM,
                        ),
                    ),
                )
            } else {
                WeeklyScheduleDay(
                    dayOfWeek = dow,
                    dayName = "День",
                    fullDayName = "День недели",
                    activities = emptyList(),
                )
            }
        }

    @Test
    fun `parseReminderTime parses valid HH_mm and falls back to 18_00 on invalid input`() {
        assertEquals(LocalTime.of(7, 5), ReminderScheduleCalculator.parseReminderTime("7:05"))
        assertEquals(LocalTime.of(21, 45), ReminderScheduleCalculator.parseReminderTime("21:45"))
        assertEquals(LocalTime.of(18, 0), ReminderScheduleCalculator.parseReminderTime("25:99"))
        assertEquals(LocalTime.of(18, 0), ReminderScheduleCalculator.parseReminderTime("bad"))
        assertEquals("07:05", ReminderScheduleCalculator.formatReminderTime(7, 5))
    }

    @Test
    fun `computeNextReminder returns null when notifications are disabled`() {
        val monday = LocalDate.of(2026, 11, 30)
        val now = ZonedDateTime.of(monday, LocalTime.of(10, 0), zone)
        val settings = AppSettings(notificationsEnabled = false, reminderTime = "18:00")

        val planned = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = settings,
            weeklySchedule = scheduleWithStrengthAndSport(1),
            workoutSessions = emptyList(),
            sportSessions = emptyList(),
        )
        assertNull(planned)
    }

    @Test
    fun `computeNextReminder combines strength and sport when both enabled and skips completed workout`() {
        val monday = LocalDate.of(2026, 11, 30) // Monday = 0
        val now = ZonedDateTime.of(monday, LocalTime.of(12, 0), zone)
        val settings = AppSettings(
            notificationsEnabled = true,
            workoutReminders = true,
            scheduledActivityReminders = true,
            reminderTime = "18:00",
        )
        val schedule = scheduleWithStrengthAndSport(0)

        val combined = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = settings,
            weeklySchedule = schedule,
            workoutSessions = emptyList(),
            sportSessions = emptyList(),
        )
        assertNotNull(combined)
        assertEquals(ReminderNotificationKind.COMBINED, combined?.kind)
        assertEquals("2026-11-30", combined?.scheduledDateIso)

        val completedWorkout = WorkoutSession(
            id = "w_done",
            name = "Жим и спина",
            date = "2026-11-30",
            startTime = "10:00",
            durationMinutes = 50,
            status = WorkoutSessionStatus.COMPLETED,
        )
        val sportOnlyAfterWorkoutDone = ReminderScheduleCalculator.computeNextReminder(
            now = now,
            settings = settings,
            weeklySchedule = schedule,
            workoutSessions = listOf(completedWorkout),
            sportSessions = emptyList(),
        )
        assertEquals(ReminderNotificationKind.SCHEDULED_ACTIVITY, sportOnlyAfterWorkoutDone?.kind)
        assertEquals(ReminderScheduleCalculator.CHANNEL_SCHEDULED_ACTIVITY_REMINDERS, sportOnlyAfterWorkoutDone?.channelId)
    }

    @Test
    fun `evaluateDueReminderForDate suppresses reminder when all scheduled activities are completed`() {
        val monday = LocalDate.of(2026, 11, 30)
        val schedule = scheduleWithStrengthAndSport(0)
        val settings = AppSettings(notificationsEnabled = true, workoutReminders = true, scheduledActivityReminders = true)

        val completedWorkout = WorkoutSession(
            id = "w_done",
            name = "Силовая",
            date = "2026-11-30",
            startTime = "10:00",
            durationMinutes = 50,
            status = WorkoutSessionStatus.COMPLETED,
        )
        val completedRun = SportSession(
            id = "sp_done",
            sportType = SportType.RUNNING,
            title = "Бег",
            date = "2026-11-30",
            plannedDurationMinutes = 30,
            status = SportSessionStatus.COMPLETED,
        )

        val result = ReminderScheduleCalculator.evaluateDueReminderForDate(
            date = monday,
            settings = settings,
            weeklySchedule = schedule,
            workoutSessions = listOf(completedWorkout),
            sportSessions = listOf(completedRun),
        )
        assertNull(result)
    }
}
