package com.formcore.core.domain

import com.formcore.core.model.AppSettings
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.max

enum class ReminderNotificationKind {
    WORKOUT,
    SCHEDULED_ACTIVITY,
    COMBINED,
}

data class PlannedReminderNotification(
    val kind: ReminderNotificationKind,
    val scheduledDateIso: String,
    val triggerAtEpochMillis: Long,
    val delayMillis: Long,
    val title: String,
    val body: String,
    val channelId: String,
)

object ReminderScheduleCalculator {
    const val CHANNEL_WORKOUT_REMINDERS = "form_workout_reminders"
    const val CHANNEL_SCHEDULED_ACTIVITY_REMINDERS = "form_scheduled_activity_reminders"
    private val TIME_REGEX = Regex("^(\\d{1,2}):(\\d{2})$")

    fun parseReminderTime(raw: String): LocalTime {
        val match = TIME_REGEX.matchEntire(raw.trim()) ?: return LocalTime.of(18, 0)
        val hour = match.groupValues[1].toIntOrNull() ?: return LocalTime.of(18, 0)
        val minute = match.groupValues[2].toIntOrNull() ?: return LocalTime.of(18, 0)
        if (hour !in 0..23 || minute !in 0..59) return LocalTime.of(18, 0)
        return LocalTime.of(hour, minute)
    }

    fun formatReminderTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    fun computeNextReminder(
        now: ZonedDateTime,
        settings: AppSettings,
        weeklySchedule: List<WeeklyScheduleDay>,
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
    ): PlannedReminderNotification? {
        if (!settings.notificationsEnabled) return null
        if (!settings.workoutReminders && !settings.scheduledActivityReminders) return null

        val targetTime = parseReminderTime(settings.reminderTime)
        val effectiveSchedule = weeklySchedule.ifEmpty { DEFAULT_WEEKLY_SCHEDULE }

        for (offsetDays in 0..7) {
            val candidateDate = now.toLocalDate().plusDays(offsetDays.toLong())
            val candidateZdt = ZonedDateTime.of(candidateDate, targetTime, now.zone)
            if (!candidateZdt.isAfter(now)) continue

            val planned = evaluateDueReminderForDate(
                date = candidateDate,
                settings = settings,
                weeklySchedule = effectiveSchedule,
                workoutSessions = workoutSessions,
                sportSessions = sportSessions,
                nowEpochMillis = now.toInstant().toEpochMilli(),
                triggerZdt = candidateZdt,
            )
            if (planned != null) return planned
        }

        return null
    }

    fun evaluateDueReminderForDate(
        date: LocalDate,
        settings: AppSettings,
        weeklySchedule: List<WeeklyScheduleDay>,
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
        nowEpochMillis: Long = System.currentTimeMillis(),
        triggerZdt: ZonedDateTime? = null,
    ): PlannedReminderNotification? {
        if (!settings.notificationsEnabled) return null
        if (!settings.workoutReminders && !settings.scheduledActivityReminders) return null

        val effectiveSchedule = weeklySchedule.ifEmpty { DEFAULT_WEEKLY_SCHEDULE }
        val dow = DateUtils.getMondayBasedDayOfWeek(date)
        val plannedActivities = effectiveSchedule
            .firstOrNull { it.dayOfWeek == dow }
            ?.activities
            .orEmpty()
            .filter { it.sportType != SportType.REST }
        if (plannedActivities.isEmpty()) return null

        val dateIso = DateUtils.formatLocalIsoDate(date)
        val completedWorkoutOnDate = workoutSessions.any {
            it.status == WorkoutSessionStatus.COMPLETED && it.date == dateIso
        }
        val completedSportsOnDate = sportSessions.filter {
            it.status == SportSessionStatus.COMPLETED && it.date == dateIso
        }

        val strengthActivities = plannedActivities.filter { it.sportType == SportType.STRENGTH }
        val sportActivities = plannedActivities.filter { it.sportType != SportType.STRENGTH }

        val needsWorkoutReminder = settings.workoutReminders &&
            strengthActivities.isNotEmpty() &&
            !completedWorkoutOnDate
        val uncompletedScheduledSports = sportActivities.filter { planned ->
            completedSportsOnDate.none { completed -> completed.sportType == planned.sportType }
        }
        val needsSportReminder = settings.scheduledActivityReminders &&
            uncompletedScheduledSports.isNotEmpty()

        if (!needsWorkoutReminder && !needsSportReminder) return null

        val kind: ReminderNotificationKind
        val title: String
        val body: String
        val channelId: String

        when {
            needsWorkoutReminder && needsSportReminder -> {
                kind = ReminderNotificationKind.COMBINED
                val allNames = (strengthActivities + uncompletedScheduledSports).joinToString(", ") {
                    it.title
                }
                title = "План тренировок на сегодня"
                body = "По расписанию запланировано: $allNames."
                channelId = CHANNEL_WORKOUT_REMINDERS
            }

            needsWorkoutReminder -> {
                kind = ReminderNotificationKind.WORKOUT
                val first = strengthActivities.first()
                title = "Время силовой тренировки"
                body = "${first.title} (${first.startTime}, ~${first.durationMinutes} мин) ждёт в плане на сегодня."
                channelId = CHANNEL_WORKOUT_REMINDERS
            }

            else -> {
                kind = ReminderNotificationKind.SCHEDULED_ACTIVITY
                val summary = uncompletedScheduledSports.joinToString(", ") {
                    "${it.title} (${it.startTime})"
                }
                title = "Запланированная активность"
                body = "Сегодня по расписанию: $summary."
                channelId = CHANNEL_SCHEDULED_ACTIVITY_REMINDERS
            }
        }

        val triggerMs = triggerZdt?.toInstant()?.toEpochMilli() ?: nowEpochMillis
        val delayMs = max(1_000L, triggerMs - nowEpochMillis)
        return PlannedReminderNotification(
            kind = kind,
            scheduledDateIso = dateIso,
            triggerAtEpochMillis = triggerMs,
            delayMillis = delayMs,
            title = title,
            body = body,
            channelId = channelId,
        )
    }
}
