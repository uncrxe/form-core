package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate

object ProgramStatsCalculator {

    private val RU_DAY_TO_INDEX = mapOf(
        "пн" to 0, "понедельник" to 0,
        "вт" to 1, "вторник" to 1,
        "ср" to 2, "среда" to 2,
        "чт" to 3, "четверг" to 3,
        "пт" to 4, "пятница" to 4,
        "сб" to 5, "суббота" to 5,
        "вс" to 6, "воскресенье" to 6,
    )

    fun computeLiveStats(
        program: WorkoutProgram,
        sessions: List<WorkoutSession>,
        now: LocalDate = LocalDate.now(),
    ): ProgramCompletionStats {
        val matchingSessions = sessions.filter { session ->
            session.status == WorkoutSessionStatus.COMPLETED && (
                session.programId == program.id ||
                    session.programSnapshot?.programId == program.id ||
                    (!program.name.isBlank() &&
                        (session.programName == program.name || session.programSnapshot?.programName == program.name))
                )
        }
        val totalVolume = matchingSessions.sumOf { it.totalVolumeKg }
        val totalDuration = matchingSessions.sumOf { it.durationMinutes }
        val prCount = matchingSessions.sumOf { it.personalRecords.size }
        return ProgramCompletionStats(
            completedAt = DateUtils.formatLocalIsoDate(now),
            totalWorkoutsCompleted = matchingSessions.size,
            totalVolumeKg = totalVolume,
            totalDurationMinutes = totalDuration,
            personalRecordsCount = prCount,
        )
    }

    fun pickRecommendedScheduleSlots(
        daysCount: Int,
        preferredDays: List<String> = emptyList(),
    ): List<Int> {
        val count = daysCount.coerceIn(1, 7)
        val parsedPreferred = preferredDays
            .mapNotNull { RU_DAY_TO_INDEX[it.trim().lowercase()] }
            .distinct()
            .sorted()
        if (parsedPreferred.size >= count) {
            return parsedPreferred.take(count)
        }

        val defaults = when (count) {
            1 -> listOf(0)
            2 -> listOf(0, 3)
            3 -> listOf(0, 2, 4)
            4 -> listOf(0, 1, 3, 4)
            5 -> listOf(0, 1, 2, 4, 5)
            6 -> listOf(0, 1, 2, 3, 4, 5)
            else -> listOf(0, 1, 2, 3, 4, 5, 6)
        }

        if (parsedPreferred.isEmpty()) return defaults
        val combined = (parsedPreferred + defaults.filter { it !in parsedPreferred })
            .take(count)
            .sorted()
        return combined
    }

    /**
     * Синхронизирует тренировочные дни программы с недельным расписанием.
     * Сохраняет все несиловые виды спорта пользователя, заменяя только авто-привязанные силовые активности
     * или все силовые слоты, если replaceAllStrength = true.
     */
    fun buildSyncedWeeklySchedule(
        currentSchedule: List<WeeklyScheduleDay>,
        program: WorkoutProgram,
        selectedDayIndices: List<Int>? = null,
        preferredDays: List<String> = emptyList(),
        defaultStartTime: String = "18:00",
        replaceAllStrength: Boolean = true,
    ): List<WeeklyScheduleDay> {
        val baseSchedule = if (currentSchedule.size == 7) currentSchedule else DEFAULT_WEEKLY_SCHEDULE
        val workouts = program.workouts
        if (workouts.isEmpty()) return baseSchedule

        val targetSlots = (selectedDayIndices?.distinct()?.sorted()?.take(workouts.size))
            ?.takeIf { it.isNotEmpty() }
            ?: pickRecommendedScheduleSlots(workouts.size, preferredDays)

        val dayToWorkoutMap = targetSlots.mapIndexedNotNull { idx, dayIdx ->
            workouts.getOrNull(idx)?.let { workout -> dayIdx to workout }
        }.toMap()

        return baseSchedule.map { day ->
            val keptActivities = day.activities.filter { act ->
                if (replaceAllStrength) {
                    act.sportType != SportType.STRENGTH
                } else {
                    act.sportType != SportType.STRENGTH || act.strengthWorkoutDayId == null
                }
            }
            val assignedWorkout = dayToWorkoutMap[day.dayOfWeek]
            if (assignedWorkout == null) {
                day.copy(activities = keptActivities)
            } else {
                val strengthActivity = DayActivityItem(
                    id = "act_prog_${program.id}_${assignedWorkout.id}_${day.dayOfWeek}",
                    sportType = SportType.STRENGTH,
                    title = assignedWorkout.dayName,
                    startTime = defaultStartTime,
                    durationMinutes = assignedWorkout.estimatedDuration.coerceAtLeast(20),
                    intensity = if (program.direction == ActiveDirection.MOBILITY) {
                        ActivityIntensity.LOW
                    } else {
                        ActivityIntensity.MEDIUM
                    },
                    notes = program.name,
                    strengthWorkoutDayId = assignedWorkout.id,
                )
                day.copy(activities = listOf(strengthActivity) + keptActivities)
            }
        }
    }
}
