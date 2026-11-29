package com.formcore.core.domain

import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ScheduledSlotStatus(val labelRu: String) {
    COMPLETED("Выполнена"),
    MISSED("Пропущена"),
    SCHEDULED_TODAY("Сегодня по плану"),
    REST("Отдых"),
}

data class ProgramScheduleSlotStatus(
    val dateIso: String,
    val dayOfWeek: Int, // 0 = Mon .. 6 = Sun
    val plannedDay: ProgramWorkoutDay?,
    val status: ScheduledSlotStatus,
    val completedSessionId: String? = null,
    val completedVolumeKg: Double = 0.0,
)

data class ProgramAdherenceReport(
    val programId: String,
    val trackingStartDateIso: String,
    val trackingEndDateIso: String,
    val scheduledCount: Int,
    val completedScheduledCount: Int,
    val offScheduleCompletedCount: Int,
    val missedCount: Int,
    val adherencePercent: Int,
    val currentStreakWorkouts: Int,
    val bestStreakWorkouts: Int,
    val currentMesocycleWeek: Int,
    val totalMesocycleWeeks: Int,
    val missedSlots: List<ProgramScheduleSlotStatus>,
    val recentTimeline: List<ProgramScheduleSlotStatus>,
    val liveStats: ProgramCompletionStats,
)

object ProgramAdherenceEngine {

    private const val MAX_TRACKING_LOOKBACK_DAYS = 365L

    fun computeProgramAdherence(
        program: WorkoutProgram,
        plan: ProgramEnginePlan?,
        sessions: List<WorkoutSession>,
        customDayStatuses: Map<String, CalendarDayStatus> = emptyMap(),
        globalWeeklySchedule: List<WeeklyScheduleDay> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): ProgramAdherenceReport {
        val liveStats = ProgramStatsCalculator.computeLiveStats(program, sessions, today)
        val totalCycleWeeks = (plan?.periodization?.cycleWeeks ?: 6).coerceIn(3, 12)

        val scheduledWeekdays = resolveScheduledWeekdays(
            program = program,
            plan = plan,
            globalWeeklySchedule = globalWeeklySchedule,
        )

        val programSessions = sessions.filter { session ->
            belongsToProgram(session, program)
        }
        val completedSessions = programSessions.filter { it.status == WorkoutSessionStatus.COMPLETED }
        val skippedSessionDates = programSessions
            .filter { it.status == WorkoutSessionStatus.SKIPPED }
            .mapNotNull { DateUtils.parseIsoDateLocal(it.date) }
            .toSet()

        val completedByDate = completedSessions
            .mapNotNull { s -> DateUtils.parseIsoDateLocal(s.date)?.let { it to s } }
            .groupBy({ it.first }, { it.second })

        val earliestSessionDate = programSessions
            .mapNotNull { DateUtils.parseIsoDateLocal(it.date) }
            .minOrNull()

        val rawStartDate = DateUtils.parseIsoDateLocal(plan?.periodization?.startDateIso)
            ?: DateUtils.parseIsoDateLocal(program.createdAt)
            ?: earliestSessionDate
            ?: today

        val startCandidate = if (earliestSessionDate != null && earliestSessionDate.isBefore(rawStartDate)) {
            earliestSessionDate
        } else {
            rawStartDate
        }

        val endBound = when (program.status) {
            ProgramStatus.COMPLETED -> DateUtils.parseIsoDateLocal(program.completedAt)?.takeIf { !it.isAfter(today) } ?: today
            ProgramStatus.PAUSED -> DateUtils.parseIsoDateLocal(program.pausedAt)?.takeIf { !it.isAfter(today) } ?: today
            ProgramStatus.ARCHIVED -> DateUtils.parseIsoDateLocal(program.archivedAt)?.takeIf { !it.isAfter(today) } ?: today
            ProgramStatus.ACTIVE -> today
        }

        val effectiveStart = if (startCandidate.isAfter(endBound)) {
            endBound
        } else if (ChronoUnit.DAYS.between(startCandidate, endBound) > MAX_TRACKING_LOOKBACK_DAYS) {
            endBound.minusDays(MAX_TRACKING_LOOKBACK_DAYS)
        } else {
            startCandidate
        }

        val weekdayToWorkoutDay = mapWeekdaysToWorkoutDays(
            scheduledWeekdays = scheduledWeekdays,
            workouts = program.workouts,
            programSchedule = program.weeklySchedule ?: globalWeeklySchedule,
        )

        val timeline = mutableListOf<ProgramScheduleSlotStatus>()
        val scheduledSlotOutcomes = mutableListOf<Boolean>()
        var scheduledCount = 0
        var completedScheduledCount = 0
        var missedCount = 0
        val matchedDates = mutableSetOf<LocalDate>()

        var cursor = effectiveStart
        while (!cursor.isAfter(endBound)) {
            val dow = DateUtils.getMondayBasedDayOfWeek(cursor)
            val dateIso = DateUtils.formatLocalIsoDate(cursor)
            val plannedDay = weekdayToWorkoutDay[dow]
            val daySessions = completedByDate[cursor].orEmpty()
            val explicitCustomStatus = customDayStatuses[dateIso]

            if (plannedDay != null || dow in scheduledWeekdays) {
                scheduledCount += 1
                if (daySessions.isNotEmpty()) {
                    completedScheduledCount += 1
                    matchedDates.add(cursor)
                    scheduledSlotOutcomes.add(true)
                    val primarySession = daySessions.first()
                    timeline.add(
                        ProgramScheduleSlotStatus(
                            dateIso = dateIso,
                            dayOfWeek = dow,
                            plannedDay = plannedDay,
                            status = ScheduledSlotStatus.COMPLETED,
                            completedSessionId = primarySession.id,
                            completedVolumeKg = daySessions.sumOf { it.totalVolumeKg },
                        )
                    )
                } else if (cursor == today && explicitCustomStatus != CalendarDayStatus.SKIPPED && cursor !in skippedSessionDates) {
                    timeline.add(
                        ProgramScheduleSlotStatus(
                            dateIso = dateIso,
                            dayOfWeek = dow,
                            plannedDay = plannedDay,
                            status = ScheduledSlotStatus.SCHEDULED_TODAY,
                        )
                    )
                } else {
                    missedCount += 1
                    scheduledSlotOutcomes.add(false)
                    timeline.add(
                        ProgramScheduleSlotStatus(
                            dateIso = dateIso,
                            dayOfWeek = dow,
                            plannedDay = plannedDay,
                            status = ScheduledSlotStatus.MISSED,
                        )
                    )
                }
            } else if (daySessions.isNotEmpty()) {
                matchedDates.add(cursor)
                val primarySession = daySessions.first()
                timeline.add(
                    ProgramScheduleSlotStatus(
                        dateIso = dateIso,
                        dayOfWeek = dow,
                        plannedDay = null,
                        status = ScheduledSlotStatus.COMPLETED,
                        completedSessionId = primarySession.id,
                        completedVolumeKg = daySessions.sumOf { it.totalVolumeKg },
                    )
                )
            }

            cursor = cursor.plusDays(1)
        }

        val offScheduleCompletedCount = completedByDate.keys.count { it !in matchedDates }

        val completedTotalForRate = completedScheduledCount + offScheduleCompletedCount
        val adherencePercent = if (scheduledCount == 0) {
            if (completedTotalForRate > 0) 100 else 0
        } else {
            min(100, ((completedTotalForRate.toDouble() / scheduledCount.toDouble()) * 100.0).roundToInt())
        }

        // Streak calculations over scheduled slots
        var currentStreak = 0
        for (ok in scheduledSlotOutcomes.asReversed()) {
            if (ok) currentStreak += 1 else break
        }
        var bestStreak = 0
        var running = 0
        for (ok in scheduledSlotOutcomes) {
            if (ok) {
                running += 1
                bestStreak = max(bestStreak, running)
            } else {
                running = 0
            }
        }

        val weeksElapsed = max(0L, ChronoUnit.DAYS.between(effectiveStart, today) / 7L).toInt() + 1
        val currentMesocycleWeek = plan?.periodization?.currentWeek?.coerceIn(1, totalCycleWeeks)
            ?: ((weeksElapsed - 1) % totalCycleWeeks + 1)

        val missedSlots = timeline
            .filter { it.status == ScheduledSlotStatus.MISSED }
            .sortedByDescending { it.dateIso }

        return ProgramAdherenceReport(
            programId = program.id,
            trackingStartDateIso = DateUtils.formatLocalIsoDate(effectiveStart),
            trackingEndDateIso = DateUtils.formatLocalIsoDate(endBound),
            scheduledCount = scheduledCount,
            completedScheduledCount = completedScheduledCount,
            offScheduleCompletedCount = offScheduleCompletedCount,
            missedCount = missedCount,
            adherencePercent = adherencePercent,
            currentStreakWorkouts = currentStreak,
            bestStreakWorkouts = bestStreak,
            currentMesocycleWeek = currentMesocycleWeek,
            totalMesocycleWeeks = totalCycleWeeks,
            missedSlots = missedSlots,
            recentTimeline = timeline.takeLast(21).reversed(),
            liveStats = liveStats,
        )
    }

    fun resolveScheduledWeekdays(
        program: WorkoutProgram,
        plan: ProgramEnginePlan?,
        globalWeeklySchedule: List<WeeklyScheduleDay>,
    ): List<Int> {
        val fromPlan = plan?.scheduledWeekdays?.filter { it in 0..6 }?.distinct()?.sorted().orEmpty()
        if (fromPlan.isNotEmpty()) return fromPlan

        val dayIds = program.workouts.map { it.id }.toSet()
        val fromProgram = program.weeklySchedule.orEmpty()
            .filter { day -> day.activities.any { it.strengthWorkoutDayId != null && it.strengthWorkoutDayId in dayIds } }
            .map { it.dayOfWeek }
            .distinct()
            .sorted()
        if (fromProgram.isNotEmpty()) return fromProgram

        val fromGlobal = globalWeeklySchedule
            .filter { day -> day.activities.any { it.strengthWorkoutDayId != null && it.strengthWorkoutDayId in dayIds } }
            .map { it.dayOfWeek }
            .distinct()
            .sorted()
        if (fromGlobal.isNotEmpty()) return fromGlobal

        val daysCount = max(1, program.workouts.size.takeIf { it > 0 } ?: program.daysPerWeek)
        return ProgramStatsCalculator.pickRecommendedScheduleSlots(daysCount)
    }

    private fun mapWeekdaysToWorkoutDays(
        scheduledWeekdays: List<Int>,
        workouts: List<ProgramWorkoutDay>,
        programSchedule: List<WeeklyScheduleDay>,
    ): Map<Int, ProgramWorkoutDay> {
        if (workouts.isEmpty()) return emptyMap()
        val workoutsById = workouts.associateBy { it.id }
        val result = LinkedHashMap<Int, ProgramWorkoutDay>()

        for (day in programSchedule) {
            val strengthId = day.activities.firstOrNull { it.strengthWorkoutDayId != null }?.strengthWorkoutDayId
            val matched = strengthId?.let { workoutsById[it] }
            if (matched != null && day.dayOfWeek in scheduledWeekdays) {
                result[day.dayOfWeek] = matched
            }
        }

        scheduledWeekdays.forEachIndexed { idx, dow ->
            if (!result.containsKey(dow)) {
                result[dow] = workouts[idx % workouts.size]
            }
        }
        return result
    }

    private fun belongsToProgram(session: WorkoutSession, program: WorkoutProgram): Boolean {
        if (session.programId == program.id || session.programSnapshot?.programId == program.id) {
            return true
        }
        val dayIds = program.workouts.map { it.id }.toSet()
        if (session.programDayId != null && session.programDayId in dayIds) {
            return true
        }
        return !program.name.isBlank() &&
            (session.programName == program.name || session.programSnapshot?.programName == program.name)
    }
}
