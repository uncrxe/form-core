package com.formcore.core.domain

import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStatus
import com.formcore.core.model.PersonalRecordInfo
import com.formcore.core.model.SetType
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import kotlin.math.roundToInt

enum class StatisticsPeriod(
    val labelRu: String,
    val musclePeriod: MusclePeriod,
    val windowDays: Int?,
) {
    DAYS_7("7 дней", MusclePeriod.DAYS_7, 7),
    DAYS_30("30 дней", MusclePeriod.DAYS_30, 30),
    DAYS_90("90 дней", MusclePeriod.DAYS_90, 90),
    ALL("Всё время", MusclePeriod.ALL, null),
}

enum class HistoryActivityFilter(val labelRu: String) {
    ALL("Все"),
    STRENGTH("Силовые"),
    SPORT("Спорт"),
}

enum class HistorySortOrder(val labelRu: String) {
    DATE_DESC("Сначала новые"),
    DATE_ASC("Сначала старые"),
    VOLUME_DESC("По объёму"),
    DURATION_DESC("По длительности"),
}

enum class ExerciseProgressMetric(val labelRu: String, val unitRu: String) {
    WEIGHT("Макс. рабочий вес", "кг"),
    ESTIMATED_1RM("Оценка 1ПМ (Эпли)", "кг"),
    REPS("Повторения", "повт"),
    VOLUME("Объём упражнения", "кг"),
}

data class StrengthPeriodSummary(
    val completedWorkoutsCount: Int,
    val completedSetsCount: Int,
    val completedRepsCount: Int,
    val totalVolumeKg: Int,
    val totalDurationMinutes: Int,
    val avgDurationMinutes: Int,
    val workoutsPerWeek: Double,
    val personalRecordsEarnedCount: Int,
)

data class SportPeriodSummary(
    val completedSportCount: Int,
    val totalDurationMinutes: Int,
    val totalLoadUnits: Int,
    val breakdown: List<MultiSportLoadBreakdownItem>,
)

data class PeriodComparisonDelta(
    val currentWorkoutsCount: Int,
    val previousWorkoutsCount: Int,
    val workoutsDiff: Int,
    val currentVolumeKg: Int,
    val previousVolumeKg: Int,
    val volumeDiffKg: Int,
    val volumeDiffPercent: Int?,
)

data class WeeklyDynamicsBar(
    val weekIndex: Int,
    val label: String,
    val rangeLabel: String,
    val workoutsCount: Int,
    val volumeKg: Int,
    val isCurrentWeek: Boolean,
)

data class MonthlyDynamicsBar(
    val label: String,
    val yearMonth: String,
    val workoutsCount: Int,
    val volumeKg: Int,
    val isCurrentMonth: Boolean,
)

data class MuscleCategorySummary(
    val id: String,
    val nameRu: String,
    val muscles: List<MuscleGroup>,
    val totalSets: Int,
    val totalVolumeKg: Int,
    val distinctExercisesCount: Int,
    val sharePercent: Int,
    val status: MuscleRecoveryStatus,
)

data class ExerciseSetDetailPoint(
    val setNumber: Int,
    val weightKg: Double,
    val reps: Int,
    val rir: Int?,
    val rpe: Int? = null,
    val setType: SetType?,
    val isBodyweight: Boolean,
    val effectiveWeightKg: Double,
)

data class ExerciseProgressPoint(
    val sessionId: String,
    val shortDate: String,
    val fullDate: String,
    val sessionName: String,
    val maxWeightKg: Double,
    val estimated1RMKg: Double?,
    val maxReps: Int,
    val totalReps: Int,
    val volumeKg: Int,
    val setsCount: Int,
    val setsDetails: List<ExerciseSetDetailPoint>,
)

data class ExercisePersonalRecordSummary(
    val canonicalKey: String,
    val exerciseName: String,
    val primaryMuscle: MuscleGroup?,
    val isBodyweightOnly: Boolean,
    val isBodyweight: Boolean,
    val bestWeightKg: Double?,
    val bestRepsAtWeight: Int,
    val bestReps: Int,
    val bestVolumeKg: Int,
    val estimated1RMKg: Double?,
    val recordDate: String,
    val sessionsCount: Int,
    val latestPrBadge: PersonalRecordInfo?,
)

sealed interface HistoryEntryItem {
    val id: String
    val date: String
    val sortTimestampMs: Long
    val durationMinutesResolved: Int

    data class Strength(
        val session: WorkoutSession,
        val computedVolumeKg: Int,
        val computedSetsCount: Int,
        val computedRepsCount: Int,
        val durationSecondsResolved: Int,
        override val durationMinutesResolved: Int,
        override val sortTimestampMs: Long,
    ) : HistoryEntryItem {
        override val id: String get() = "strength_${session.id}"
        override val date: String get() = session.date
    }

    data class Sport(
        val session: SportSession,
        val sportLabelRu: String,
        val colorHex: Long,
        override val durationMinutesResolved: Int,
        val loadUnitsResolved: Int,
        override val sortTimestampMs: Long,
    ) : HistoryEntryItem {
        override val id: String get() = "sport_${session.id}"
        override val date: String get() = session.date
    }
}

data class WorkoutStatisticsSnapshot(
    val period: StatisticsPeriod,
    val strengthSummary: StrengthPeriodSummary,
    val previousPeriodComparison: PeriodComparisonDelta?,
    val weekComparison: PeriodComparisonDelta,
    val monthComparison: PeriodComparisonDelta,
    val sportSummary: SportPeriodSummary,
    val weeklyDynamics: List<WeeklyDynamicsBar>,
    val monthlyDynamics: List<MonthlyDynamicsBar>,
    val muscleCategorySummaries: List<MuscleCategorySummary>,
    val detailedMuscleStats: List<MuscleLoadStats>,
    val personalRecords: List<ExercisePersonalRecordSummary>,
    val availableExercises: List<String>,
    val totalAllTimeCompletedCount: Int,
)

data class SessionResolvedMetrics(
    val volumeKg: Int,
    val completedSets: Int,
    val totalReps: Int,
    val durationSeconds: Int,
    val durationMinutes: Int,
)

object StatisticsEngine {

    private data class MajorMuscleCategoryDef(
        val id: String,
        val nameRu: String,
        val muscles: List<MuscleGroup>,
    )

    private val MAJOR_CATEGORIES: List<MajorMuscleCategoryDef> = listOf(
        MajorMuscleCategoryDef(
            id = "chest",
            nameRu = "Грудные мышцы",
            muscles = listOf(MuscleGroup.CHEST, MuscleGroup.CHEST_UPPER, MuscleGroup.CHEST_MID, MuscleGroup.CHEST_LOWER),
        ),
        MajorMuscleCategoryDef(
            id = "back",
            nameRu = "Спина",
            muscles = listOf(
                MuscleGroup.LATS,
                MuscleGroup.TRAPS,
                MuscleGroup.LOWERBACK,
                MuscleGroup.TRAPS_UPPER,
                MuscleGroup.TRAPS_MID,
                MuscleGroup.TRAPS_LOWER,
                MuscleGroup.RHOMBOIDS,
            ),
        ),
        MajorMuscleCategoryDef(
            id = "shoulders",
            nameRu = "Плечи (Дельты)",
            muscles = listOf(
                MuscleGroup.SHOULDERS,
                MuscleGroup.FRONT_DELTS,
                MuscleGroup.SIDE_DELTS,
                MuscleGroup.REAR_DELTS,
                MuscleGroup.REAR_DELTS_CAMEL,
            ),
        ),
        MajorMuscleCategoryDef(
            id = "arms",
            nameRu = "Руки (Бицепс, Трицепс, Предплечья)",
            muscles = listOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.FOREARMS, MuscleGroup.BRACHIALIS),
        ),
        MajorMuscleCategoryDef(
            id = "legs",
            nameRu = "Ноги и ягодицы",
            muscles = listOf(
                MuscleGroup.QUADS,
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.GLUTES,
                MuscleGroup.CALVES,
                MuscleGroup.TIBIALIS,
                MuscleGroup.QUADS_RECTUS,
                MuscleGroup.QUADS_LATERALIS,
                MuscleGroup.QUADS_MEDIALIS,
            ),
        ),
        MajorMuscleCategoryDef(
            id = "core",
            nameRu = "Кор и пресс",
            muscles = listOf(MuscleGroup.ABS, MuscleGroup.OBLIQUES),
        ),
    )

    private val SHORT_MONTHS_RU = listOf(
        "Янв", "Фев", "Мар", "Апр", "Май", "Июн",
        "Июл", "Авг", "Сен", "Окт", "Ноя", "Дек",
    )

    fun resolveStrengthSessionMetrics(
        session: WorkoutSession,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): SessionResolvedMetrics {
        val resolvedBw = MuscleLoadEngine.resolveSessionBodyWeightKg(session, userProfile?.weightKg)
        val loadMetrics = if (session.exercises.isNotEmpty()) {
            val normalizedExercises = session.exercises.map { ex ->
                ex.copy(isBodyweight = MuscleLoadEngine.resolveExerciseIsBodyweight(ex, customExercises))
            }
            CoreMath.calculateWorkoutMetrics(normalizedExercises, resolvedBw)
        } else {
            WorkoutLoadMetrics(
                totalVolumeKg = if (session.totalVolumeKg.isFinite() && session.totalVolumeKg > 0.0) {
                    session.totalVolumeKg.roundToInt()
                } else {
                    0
                },
                completedSets = session.completedSets.coerceAtLeast(0),
                totalReps = (session.totalReps ?: 0).coerceAtLeast(0),
            )
        }

        val durSec = session.durationSeconds?.takeIf { it > 0 }
            ?: (session.durationMinutes.coerceAtLeast(0) * 60)
        val durMin = when {
            (session.durationSeconds ?: 0) > 0 -> maxOf(1, (session.durationSeconds!! / 60.0).roundToInt())
            session.durationMinutes > 0 -> session.durationMinutes
            else -> 0
        }

        return SessionResolvedMetrics(
            volumeKg = loadMetrics.totalVolumeKg,
            completedSets = loadMetrics.completedSets,
            totalReps = loadMetrics.totalReps,
            durationSeconds = durSec,
            durationMinutes = durMin,
        )
    }

    fun resolveSportDurationMinutes(session: SportSession): Int = when {
        (session.actualDurationMinutes ?: 0) > 0 -> session.actualDurationMinutes!!
        session.plannedDurationMinutes > 0 -> session.plannedDurationMinutes
        else -> 0
    }

    fun resolveSportLoadUnits(
        session: SportSession,
        today: LocalDate = LocalDate.now(),
    ): Int {
        val normalized = AdaptiveLoadEngine.normalizeSportSessionLoad(session, today)?.normalizedUnits
        if (normalized != null && normalized > 0) return normalized
        val duration = resolveSportDurationMinutes(session)
        if (duration <= 0) return (session.loadScore ?: 0).coerceAtLeast(0)
        val raw = CoreMath.calculateSportLoad(
            durationMinutes = duration,
            rpe = session.rpe,
            legacyIntensity = session.intensity,
        )
        return if (raw.isValid) {
            val demandFactor = SportDefinitions.of(session.sportType).loadMultiplier / 2.0
            (raw.loadUnits * demandFactor).roundToInt()
        } else {
            (session.loadScore ?: 0).coerceAtLeast(0)
        }
    }

    fun matchesStatisticsPeriod(
        dateStr: String,
        period: StatisticsPeriod,
        today: LocalDate,
    ): Boolean {
        if (period == StatisticsPeriod.ALL) return true
        val windowDays = period.windowDays ?: return true
        val daysDiff = DateUtils.getCalendarDaysAgo(dateStr, today) ?: return false
        return daysDiff in 0L..windowDays.toLong()
    }

    private fun isInPreviousWindow(
        dateStr: String,
        windowDays: Int,
        today: LocalDate,
    ): Boolean {
        val daysDiff = DateUtils.getCalendarDaysAgo(dateStr, today) ?: return false
        val start = windowDays.toLong() + 1L
        val end = windowDays.toLong() * 2L + 1L
        return daysDiff in start..end
    }

    fun computeStatistics(
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        period: StatisticsPeriod = StatisticsPeriod.DAYS_30,
        today: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
    ): WorkoutStatisticsSnapshot {
        // Strictly ignore IN_PROGRESS and SKIPPED strength sessions
        val completedWorkoutsAll = workoutSessions.filter {
            it.status == WorkoutSessionStatus.COMPLETED
        }
        // Strictly ignore non-completed and REST sport sessions
        val completedSportsAll = sportSessions.filter {
            it.status == SportSessionStatus.COMPLETED && it.sportType != SportType.REST
        }

        val metricsBySessionId = completedWorkoutsAll.associate { s ->
            s.id to resolveStrengthSessionMetrics(s, userProfile, customExercises)
        }

        val filteredWorkouts = completedWorkoutsAll.filter {
            matchesStatisticsPeriod(it.date, period, today)
        }
        val filteredSports = completedSportsAll.filter {
            matchesStatisticsPeriod(it.date, period, today)
        }

        val totalWorkouts = filteredWorkouts.size
        var totalSets = 0
        var totalReps = 0
        var totalVolume = 0
        var totalDuration = 0
        var totalPrEarned = 0

        for (s in filteredWorkouts) {
            val m = metricsBySessionId.getValue(s.id)
            totalVolume += m.volumeKg
            totalSets += m.completedSets
            totalReps += m.totalReps
            totalDuration += m.durationMinutes
            totalPrEarned += s.personalRecords.size
        }

        val avgDuration = if (totalWorkouts > 0) {
            (totalDuration.toDouble() / totalWorkouts).roundToInt()
        } else {
            0
        }

        val weeksSpan = when (period) {
            StatisticsPeriod.DAYS_7 -> 1.0
            StatisticsPeriod.DAYS_30 -> 30.0 / 7.0
            StatisticsPeriod.DAYS_90 -> 90.0 / 7.0
            StatisticsPeriod.ALL -> {
                val minDate = filteredWorkouts.mapNotNull { DateUtils.parseIsoDateLocal(it.date) }.minOrNull()
                if (minDate == null) {
                    1.0
                } else {
                    val spanDays = (DateUtils.getCalendarDaysAgo(DateUtils.formatLocalIsoDate(minDate), today) ?: 0L)
                        .coerceAtLeast(6L) + 1L
                    maxOf(1.0, spanDays / 7.0)
                }
            }
        }
        val workoutsPerWeek = kotlin.math.round((totalWorkouts / weeksSpan) * 10.0) / 10.0

        val strengthSummary = StrengthPeriodSummary(
            completedWorkoutsCount = totalWorkouts,
            completedSetsCount = totalSets,
            completedRepsCount = totalReps,
            totalVolumeKg = totalVolume,
            totalDurationMinutes = totalDuration,
            avgDurationMinutes = avgDuration,
            workoutsPerWeek = workoutsPerWeek,
            personalRecordsEarnedCount = totalPrEarned,
        )

        // Previous period comparison for 7d/30d/90d
        val previousPeriodComparison = period.windowDays?.let { windowDays ->
            val prevWorkouts = completedWorkoutsAll.filter {
                isInPreviousWindow(it.date, windowDays, today)
            }
            val prevCount = prevWorkouts.size
            val prevVol = prevWorkouts.sumOf { metricsBySessionId.getValue(it.id).volumeKg }
            buildDelta(
                currentCount = totalWorkouts,
                previousCount = prevCount,
                currentVolume = totalVolume,
                previousVolume = prevVol,
            )
        }

        // ISO Week vs Previous Week and Calendar Month vs Previous Month
        val startOfWeek = DateUtils.getStartOfIsoWeekLocal(today)
        val startOfPrevWeek = startOfWeek.minusDays(7)
        val endOfPrevWeek = startOfWeek.minusDays(1)
        val startOfMonth = today.withDayOfMonth(1)
        val startOfPrevMonth = startOfMonth.minusMonths(1)
        val endOfPrevMonth = startOfMonth.minusDays(1)

        var weekCount = 0
        var prevWeekCount = 0
        var weekVol = 0
        var prevWeekVol = 0

        var monthCount = 0
        var prevMonthCount = 0
        var monthVol = 0
        var prevMonthVol = 0

        for (s in completedWorkoutsAll) {
            val d = DateUtils.parseIsoDateLocal(s.date) ?: continue
            val vol = metricsBySessionId.getValue(s.id).volumeKg
            if (!d.isBefore(startOfWeek) && !d.isAfter(today)) {
                weekCount += 1
                weekVol += vol
            } else if (!d.isBefore(startOfPrevWeek) && !d.isAfter(endOfPrevWeek)) {
                prevWeekCount += 1
                prevWeekVol += vol
            }

            if (!d.isBefore(startOfMonth) && !d.isAfter(today)) {
                monthCount += 1
                monthVol += vol
            } else if (!d.isBefore(startOfPrevMonth) && !d.isAfter(endOfPrevMonth)) {
                prevMonthCount += 1
                prevMonthVol += vol
            }
        }

        val weekComparison = buildDelta(weekCount, prevWeekCount, weekVol, prevWeekVol)
        val monthComparison = buildDelta(monthCount, prevMonthCount, monthVol, prevMonthVol)

        // Multi-Sport Summary (strictly separated from strength volume!)
        val sportSummary = buildSportPeriodSummary(filteredSports, today)

        // 8-Week Dynamics (strictly completed strength sessions)
        val weeklyDynamics = (7 downTo 0).mapIndexed { idx, offsetWeeks ->
            val wStart = startOfWeek.minusWeeks(offsetWeeks.toLong())
            val wEnd = DateUtils.getEndOfIsoWeekLocal(wStart)
            val weekSessions = completedWorkoutsAll.filter { s ->
                val d = DateUtils.parseIsoDateLocal(s.date)
                d != null && !d.isBefore(wStart) && !d.isAfter(wEnd)
            }
            val startStr = "${wStart.dayOfMonth}.${wStart.monthValue.toString().padStart(2, '0')}"
            val endStr = "${wEnd.dayOfMonth}.${wEnd.monthValue.toString().padStart(2, '0')}"
            WeeklyDynamicsBar(
                weekIndex = idx,
                label = if (offsetWeeks == 0) "Тек." else startStr,
                rangeLabel = "$startStr–$endStr",
                workoutsCount = weekSessions.size,
                volumeKg = weekSessions.sumOf { metricsBySessionId.getValue(it.id).volumeKg },
                isCurrentWeek = offsetWeeks == 0,
            )
        }

        // 6-Month Dynamics
        val monthlyDynamics = (5 downTo 0).map { offsetMonths ->
            val mStart = today.withDayOfMonth(1).minusMonths(offsetMonths.toLong())
            val monthPrefix = "${mStart.year}-${mStart.monthValue.toString().padStart(2, '0')}"
            val monthSessions = completedWorkoutsAll.filter { it.date.startsWith(monthPrefix) }
            MonthlyDynamicsBar(
                label = SHORT_MONTHS_RU[mStart.monthValue - 1],
                yearMonth = monthPrefix,
                workoutsCount = monthSessions.size,
                volumeKg = monthSessions.sumOf { metricsBySessionId.getValue(it.id).volumeKg },
                isCurrentMonth = offsetMonths == 0,
            )
        }

        // Muscle Stats via MuscleLoadEngine (without anatomy heatmap reset cutoff so historical analytics are complete)
        val rawMuscleStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = completedWorkoutsAll,
            sportSessions = completedSportsAll,
            userProfile = userProfile,
            customExercises = customExercises,
            period = period.musclePeriod,
            resetTimeMs = null,
            today = today,
            nowMs = nowMs,
        )

        val muscleCategories = buildMuscleCategories(
            filteredWorkouts = filteredWorkouts,
            filteredSports = filteredSports,
            userProfile = userProfile,
            customExercises = customExercises,
            rawMuscleStats = rawMuscleStats,
        )
        val detailedMuscleStats = rawMuscleStats.values
            .filter { it.hasData }
            .sortedWith(
                compareByDescending<MuscleLoadStats> { it.weeklyTonnageKg }
                    .thenByDescending { it.setsCount }
                    .thenBy { it.nameRu },
            )

        // Personal Records & Available Exercises
        val personalRecords = computePersonalRecords(
            workoutSessions = completedWorkoutsAll,
            userProfile = userProfile,
            customExercises = customExercises,
        )

        val exerciseFreq = LinkedHashMap<String, Int>()
        val completedSortedDesc = completedWorkoutsAll.sortedWith(
            compareByDescending<WorkoutSession> { it.date }
                .thenByDescending { it.completedAt ?: 0L },
        )
        for (sess in completedSortedDesc) {
            for (ex in sess.exercises) {
                if (ex.skipped == true || ex.name.isBlank()) continue
                if (ex.sets.none { CoreMath.isSetCompletedPure(it) && CoreMath.isWorkingSet(it) }) continue
                val cleanName = ex.name.trim()
                exerciseFreq[cleanName] = (exerciseFreq[cleanName] ?: 0) + 1
            }
        }
        val availableExercises = exerciseFreq.entries
            .sortedByDescending { it.value }
            .map { it.key }

        return WorkoutStatisticsSnapshot(
            period = period,
            strengthSummary = strengthSummary,
            previousPeriodComparison = previousPeriodComparison,
            weekComparison = weekComparison,
            monthComparison = monthComparison,
            sportSummary = sportSummary,
            weeklyDynamics = weeklyDynamics,
            monthlyDynamics = monthlyDynamics,
            muscleCategorySummaries = muscleCategories,
            detailedMuscleStats = detailedMuscleStats,
            personalRecords = personalRecords,
            availableExercises = availableExercises,
            totalAllTimeCompletedCount = completedWorkoutsAll.size + completedSportsAll.size,
        )
    }

    private fun buildDelta(
        currentCount: Int,
        previousCount: Int,
        currentVolume: Int,
        previousVolume: Int,
    ): PeriodComparisonDelta {
        val volDiff = currentVolume - previousVolume
        val volPct = if (previousVolume > 0) {
            ((volDiff.toDouble() / previousVolume.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }
        return PeriodComparisonDelta(
            currentWorkoutsCount = currentCount,
            previousWorkoutsCount = previousCount,
            workoutsDiff = currentCount - previousCount,
            currentVolumeKg = currentVolume,
            previousVolumeKg = previousVolume,
            volumeDiffKg = volDiff,
            volumeDiffPercent = volPct,
        )
    }

    private fun buildSportPeriodSummary(
        completedSports: List<SportSession>,
        today: LocalDate,
    ): SportPeriodSummary {
        data class MutableSportAgg(var count: Int = 0, var minutes: Int = 0, var units: Int = 0)
        val bySport = LinkedHashMap<SportType, MutableSportAgg>()
        var totalMin = 0
        var totalUnits = 0

        for (s in completedSports) {
            val dur = resolveSportDurationMinutes(s)
            val units = resolveSportLoadUnits(s, today)
            val agg = bySport.getOrPut(s.sportType) { MutableSportAgg() }
            agg.count += 1
            agg.minutes += dur
            agg.units += units
            totalMin += dur
            totalUnits += units
        }

        val breakdown = bySport.entries.map { (type, agg) ->
            MultiSportLoadBreakdownItem(
                sportType = type,
                labelRu = SportDefinitions.of(type).nameRu,
                sessionsCount = agg.count,
                totalMinutes = agg.minutes,
                normalizedUnits = agg.units,
                sharePercent = if (totalUnits > 0) {
                    ((agg.units.toDouble() / totalUnits.toDouble()) * 100.0).roundToInt()
                } else {
                    0
                },
            )
        }.sortedByDescending { it.normalizedUnits }

        return SportPeriodSummary(
            completedSportCount = completedSports.size,
            totalDurationMinutes = totalMin,
            totalLoadUnits = totalUnits,
            breakdown = breakdown,
        )
    }

    private fun buildMuscleCategories(
        filteredWorkouts: List<WorkoutSession>,
        filteredSports: List<SportSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem>,
        rawMuscleStats: Map<MuscleGroup, MuscleLoadStats>,
    ): List<MuscleCategorySummary> {
        val fallbackWeight = userProfile?.weightKg
        var totalAllVolume = 0
        val rawList = MAJOR_CATEGORIES.map { cat ->
            val catMuscleSet = cat.muscles.toSet()
            var catStrengthVol = 0.0
            var catSets = 0
            val distinctEx = LinkedHashSet<String>()

            for (session in filteredWorkouts) {
                val sessionBodyWeight = MuscleLoadEngine.resolveSessionBodyWeightKg(session, fallbackWeight)
                for (ex in session.exercises) {
                    if (ex.skipped == true) continue
                    var isPrimary = false
                    var isSecondary = false
                    for (m in cat.muscles) {
                        val p = MuscleLoadEngine.resolveMuscleParticipation(m, ex, customExercises)
                        if (p.isPrimary) {
                            isPrimary = true
                            break
                        }
                        if (p.isSecondary) {
                            isSecondary = true
                        }
                    }
                    if (!isPrimary && !isSecondary) continue

                    val multiplier = if (isPrimary) 1.0 else 0.45
                    val isBw = MuscleLoadEngine.resolveExerciseIsBodyweight(ex, customExercises)
                    var countedSet = false
                    for (st in ex.sets) {
                        if (!CoreMath.isSetCompletedPure(st) || !CoreMath.isWorkingSet(st)) continue
                        countedSet = true
                        catSets++
                        val load = CoreMath.calculateSetLoad(
                            isBodyweight = isBw,
                            weightKg = st.weightKg,
                            reps = st.reps,
                            userBodyWeightKg = sessionBodyWeight,
                        )
                        catStrengthVol += load.volumeKg * multiplier
                    }
                    if (countedSet) {
                        distinctEx.add(ex.name)
                    }
                }
            }

            var catSportPoints = 0.0
            for (sp in filteredSports) {
                val spDef = SportDefinitions.of(sp.sportType)
                val isPrimary = spDef.primaryMuscles.any { normalizeCategoryMuscle(it) in catMuscleSet } ||
                    sp.manualMuscles.any { normalizeCategoryMuscle(it) in catMuscleSet }
                val isSecondary = !isPrimary &&
                    spDef.secondaryMuscles.any { normalizeCategoryMuscle(it) in catMuscleSet }
                if (!isPrimary && !isSecondary) continue

                val rawDuration = sp.actualDurationMinutes ?: sp.plannedDurationMinutes
                val duration = if (rawDuration > 0) rawDuration else 45
                val intensityMult = sp.rpe
                    ?.takeIf { it in 1..10 }
                    ?.let { rpe -> rpe / 4.0 }
                    ?: when (sp.intensity.name) {
                        "HIGH" -> 2.2
                        "MEDIUM" -> 1.5
                        else -> 1.0
                    }
                val weight = if (isPrimary) 1.0 else 0.5
                catSportPoints += duration * intensityMult * weight
                distinctEx.add(sp.title.ifBlank { spDef.nameRu })
            }

            var isFatigued = false
            var isRecovering = false
            for (m in cat.muscles) {
                val stat = rawMuscleStats[m] ?: continue
                if (!stat.hasData) continue
                if (stat.status == MuscleRecoveryStatus.FATIGUED) isFatigued = true
                if (stat.status == MuscleRecoveryStatus.RECOVERING) isRecovering = true
            }

            val catVol = (catStrengthVol + catSportPoints * 20.0).roundToInt()
            totalAllVolume += catVol
            val status = when {
                isFatigued -> MuscleRecoveryStatus.FATIGUED
                isRecovering -> MuscleRecoveryStatus.RECOVERING
                else -> MuscleRecoveryStatus.RECOVERED
            }
            MuscleCategorySummary(
                id = cat.id,
                nameRu = cat.nameRu,
                muscles = cat.muscles,
                totalSets = catSets,
                totalVolumeKg = catVol,
                distinctExercisesCount = distinctEx.size,
                sharePercent = 0,
                status = status,
            )
        }

        return rawList.map { item ->
            item.copy(
                sharePercent = if (totalAllVolume > 0) {
                    ((item.totalVolumeKg.toDouble() / totalAllVolume.toDouble()) * 100.0).roundToInt()
                } else {
                    0
                },
            )
        }
    }

    private fun normalizeCategoryMuscle(muscle: MuscleGroup): MuscleGroup =
        if (muscle == MuscleGroup.REAR_DELTS_CAMEL) MuscleGroup.REAR_DELTS else muscle

    fun computePersonalRecords(
        workoutSessions: List<WorkoutSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<ExercisePersonalRecordSummary> {
        val completedAsc = workoutSessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED }
            .sortedWith(
                compareBy<WorkoutSession> { it.date }
                    .thenBy { it.startTime }
                    .thenBy { it.completedAt ?: 0L },
            )

        data class Accumulator(
            val canonicalKey: String,
            var displayName: String,
            var primaryMuscle: MuscleGroup?,
            var isBodyweightOnly: Boolean,
            var isBodyweight: Boolean,
            var bestWeightKg: Double? = null,
            var bestRepsAtWeight: Int = 0,
            var bestReps: Int = 0,
            var bestVolumeKg: Int = 0,
            var best1RMKg: Double? = null,
            var recordDate: String = "",
            val sessionIds: MutableSet<String> = LinkedHashSet(),
            var latestPrBadge: PersonalRecordInfo? = null,
        )

        val map = LinkedHashMap<String, Accumulator>()

        for (session in completedAsc) {
            val resolvedBw = MuscleLoadEngine.resolveSessionBodyWeightKg(session, userProfile?.weightKg)
            val prByNormName = session.personalRecords.associateBy {
                SafetyGuard.normalizeSafetyToken(it.exerciseName)
            }

            for (ex in session.exercises) {
                if (ex.skipped == true || ex.name.isBlank()) continue
                val completedSets = ex.sets.filter { CoreMath.isSetCompletedPure(it) && CoreMath.isWorkingSet(it) }
                if (completedSets.isEmpty()) continue

                val catalogEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                    exerciseId = ex.exerciseId,
                    exerciseName = ex.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = ex.targetMuscle.rawKey,
                )
                val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    customExercises = customExercises,
                )
                val isBw = bwOnly || MuscleLoadEngine.resolveExerciseIsBodyweight(ex, customExercises)
                val key = catalogEntry?.id ?: SafetyGuard.normalizeSafetyToken(ex.name)
                if (key.isEmpty()) continue

                val acc = map.getOrPut(key) {
                    Accumulator(
                        canonicalKey = key,
                        displayName = ex.name.trim(),
                        primaryMuscle = catalogEntry?.primaryMuscle ?: ex.targetMuscle,
                        isBodyweightOnly = bwOnly,
                        isBodyweight = isBw,
                    )
                }
                acc.displayName = ex.name.trim()
                acc.sessionIds.add(session.id)
                prByNormName[SafetyGuard.normalizeSafetyToken(ex.name)]?.let { badge ->
                    acc.latestPrBadge = badge
                }

                var exSessionVolume = 0.0
                for (st in completedSets) {
                    val rawW = st.weightKg?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                    val effectiveWorkingW = if (bwOnly) 0.0 else rawW
                    val reps = st.reps.coerceAtLeast(0)
                    val load = CoreMath.calculateSetLoad(
                        isBodyweight = isBw,
                        weightKg = effectiveWorkingW,
                        reps = reps,
                        userBodyWeightKg = resolvedBw,
                    )
                    exSessionVolume += load.volumeKg

                    if (!bwOnly && effectiveWorkingW > 0.0) {
                        val curBestW = acc.bestWeightKg
                        val beatsWeight = curBestW == null ||
                            effectiveWorkingW > curBestW ||
                            (effectiveWorkingW == curBestW && reps > acc.bestRepsAtWeight)
                        if (beatsWeight) {
                            acc.bestWeightKg = effectiveWorkingW
                            acc.bestRepsAtWeight = reps
                            acc.recordDate = session.date
                        }
                        if (reps > 0) {
                            val est = CoreMath.estimateEpley1RM(effectiveWorkingW, reps).valueKg
                            if (est != null && (acc.best1RMKg == null || est > acc.best1RMKg!!)) {
                                acc.best1RMKg = est
                            }
                        }
                    }

                    if (reps > acc.bestReps && (bwOnly || isBw || effectiveWorkingW > 0.0)) {
                        acc.bestReps = reps
                        if (acc.bestWeightKg == null) {
                            acc.recordDate = session.date
                        }
                    }
                }

                val roundedExVol = exSessionVolume.roundToInt()
                if (roundedExVol > acc.bestVolumeKg) {
                    acc.bestVolumeKg = roundedExVol
                    if (acc.recordDate.isBlank()) acc.recordDate = session.date
                }
            }
        }

        return map.values
            .filter { it.bestWeightKg != null || it.bestReps > 0 }
            .map { acc ->
                ExercisePersonalRecordSummary(
                    canonicalKey = acc.canonicalKey,
                    exerciseName = acc.displayName,
                    primaryMuscle = acc.primaryMuscle,
                    isBodyweightOnly = acc.isBodyweightOnly,
                    isBodyweight = acc.isBodyweight,
                    bestWeightKg = acc.bestWeightKg,
                    bestRepsAtWeight = acc.bestRepsAtWeight,
                    bestReps = acc.bestReps,
                    bestVolumeKg = acc.bestVolumeKg,
                    estimated1RMKg = acc.best1RMKg,
                    recordDate = acc.recordDate,
                    sessionsCount = acc.sessionIds.size,
                    latestPrBadge = acc.latestPrBadge,
                )
            }
            .sortedWith(
                compareByDescending<ExercisePersonalRecordSummary> { it.recordDate }
                    .thenByDescending { it.bestWeightKg ?: 0.0 }
                    .thenByDescending { it.bestReps },
            )
    }

    fun getExerciseProgression(
        exerciseName: String,
        workoutSessions: List<WorkoutSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<ExerciseProgressPoint> {
        if (exerciseName.isBlank()) return emptyList()
        val targetNorm = SafetyGuard.normalizeSafetyToken(exerciseName)
        val targetCatalog = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
            exerciseName = exerciseName,
            customExercises = customExercises,
        )

        val completedAsc = workoutSessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED && it.exercises.isNotEmpty() }
            .sortedWith(
                compareBy<WorkoutSession> { it.date }
                    .thenBy { it.startTime }
                    .thenBy { it.completedAt ?: 0L },
            )

        val points = mutableListOf<ExerciseProgressPoint>()

        for (session in completedAsc) {
            val resolvedBw = MuscleLoadEngine.resolveSessionBodyWeightKg(session, userProfile?.weightKg)
            for (ex in session.exercises) {
                if (ex.skipped == true || ex.name.isBlank() || ex.sets.isEmpty()) continue
                val exCatalog = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                    exerciseId = ex.exerciseId,
                    exerciseName = ex.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = ex.targetMuscle.rawKey,
                )
                val exNorm = SafetyGuard.normalizeSafetyToken(ex.name)
                val isMatch = when {
                    targetCatalog != null && exCatalog != null -> targetCatalog.id == exCatalog.id
                    else -> exNorm.isNotEmpty() && exNorm == targetNorm
                }
                if (!isMatch) continue

                val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    customExercises = customExercises,
                )
                val isBw = bwOnly || MuscleLoadEngine.resolveExerciseIsBodyweight(ex, customExercises)

                var maxW = 0.0
                var max1Rm: Double? = null
                var maxR = 0
                var totalR = 0
                var vol = 0.0
                var workingSetsCount = 0
                val setDetails = mutableListOf<ExerciseSetDetailPoint>()

                ex.sets.forEachIndexed { idx, st ->
                    if (!CoreMath.isSetCompletedPure(st)) return@forEachIndexed
                    val isWorking = CoreMath.isWorkingSet(st)
                    val rawW = st.weightKg?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                    val workingW = if (bwOnly) 0.0 else rawW
                    val reps = st.reps.coerceAtLeast(0)
                    val load = CoreMath.calculateSetLoad(
                        isBodyweight = isBw,
                        weightKg = workingW,
                        reps = reps,
                        userBodyWeightKg = resolvedBw,
                    )

                    if (isWorking) {
                        workingSetsCount += 1
                        if (workingW > maxW) maxW = workingW
                        if (reps > maxR) maxR = reps
                        totalR += reps
                        vol += load.volumeKg

                        if (!bwOnly && workingW > 0.0 && reps > 0) {
                            val est = CoreMath.estimateEpley1RM(workingW, reps).valueKg
                            if (est != null && (max1Rm == null || est > max1Rm!!)) {
                                max1Rm = est
                            }
                        }
                    }

                    setDetails.add(
                        ExerciseSetDetailPoint(
                            setNumber = if (st.setNumber > 0) st.setNumber else idx + 1,
                            weightKg = workingW,
                            reps = reps,
                            rir = st.rir,
                            rpe = st.rpe,
                            setType = st.setType,
                            isBodyweight = isBw,
                            effectiveWeightKg = load.effectiveWeightKg,
                        ),
                    )
                }

                if (workingSetsCount > 0) {
                    val parts = session.date.split("-")
                    val shortDate = if (parts.size == 3) "${parts[2]}.${parts[1]}" else session.date
                    points.add(
                        ExerciseProgressPoint(
                            sessionId = session.id,
                            shortDate = shortDate,
                            fullDate = session.date,
                            sessionName = session.name.ifBlank { "Тренировка" },
                            maxWeightKg = maxW,
                            estimated1RMKg = max1Rm,
                            maxReps = maxR,
                            totalReps = totalR,
                            volumeKg = vol.roundToInt(),
                            setsCount = workingSetsCount,
                            setsDetails = setDetails,
                        ),
                    )
                }
            }
        }
        return points
    }

    fun buildHistoryFeed(
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        period: StatisticsPeriod = StatisticsPeriod.ALL,
        activityFilter: HistoryActivityFilter = HistoryActivityFilter.ALL,
        selectedSportType: SportType? = null,
        sortOrder: HistorySortOrder = HistorySortOrder.DATE_DESC,
        searchQuery: String = "",
        today: LocalDate = LocalDate.now(),
    ): List<HistoryEntryItem> {
        val entries = mutableListOf<HistoryEntryItem>()
        val cleanQuery = searchQuery.trim().lowercase()

        if (activityFilter != HistoryActivityFilter.SPORT) {
            workoutSessions
                .filter { it.status == WorkoutSessionStatus.COMPLETED }
                .filter { matchesStatisticsPeriod(it.date, period, today) }
                .forEach { session ->
                    val metrics = resolveStrengthSessionMetrics(session, userProfile, customExercises)
                    val matchesQuery = cleanQuery.isEmpty() ||
                        session.name.lowercase().contains(cleanQuery) ||
                        (session.programName?.lowercase()?.contains(cleanQuery) == true) ||
                        session.exercises.any { it.name.lowercase().contains(cleanQuery) }
                    if (matchesQuery) {
                        val ts = session.completedAt ?: session.endTimestamp ?: session.startTimestamp ?: 0L
                        entries.add(
                            HistoryEntryItem.Strength(
                                session = session,
                                computedVolumeKg = metrics.volumeKg,
                                computedSetsCount = metrics.completedSets,
                                computedRepsCount = metrics.totalReps,
                                durationSecondsResolved = metrics.durationSeconds,
                                durationMinutesResolved = metrics.durationMinutes,
                                sortTimestampMs = ts,
                            ),
                        )
                    }
                }
        }

        if (activityFilter != HistoryActivityFilter.STRENGTH) {
            sportSessions
                .filter { it.status == SportSessionStatus.COMPLETED && it.sportType != SportType.REST }
                .filter { selectedSportType == null || it.sportType == selectedSportType }
                .filter { matchesStatisticsPeriod(it.date, period, today) }
                .forEach { sport ->
                    val def = SportDefinitions.of(sport.sportType)
                    val matchesQuery = cleanQuery.isEmpty() ||
                        sport.title.lowercase().contains(cleanQuery) ||
                        def.nameRu.lowercase().contains(cleanQuery) ||
                        (sport.notes?.lowercase()?.contains(cleanQuery) == true)
                    if (matchesQuery) {
                        entries.add(
                            HistoryEntryItem.Sport(
                                session = sport,
                                sportLabelRu = def.nameRu,
                                colorHex = def.colorHex,
                                durationMinutesResolved = resolveSportDurationMinutes(sport),
                                loadUnitsResolved = resolveSportLoadUnits(sport, today),
                                sortTimestampMs = sport.completedAt ?: 0L,
                            ),
                        )
                    }
                }
        }

        return when (sortOrder) {
            HistorySortOrder.DATE_DESC -> entries.sortedWith(
                compareByDescending<HistoryEntryItem> { it.date }
                    .thenByDescending { it.sortTimestampMs },
            )
            HistorySortOrder.DATE_ASC -> entries.sortedWith(
                compareBy<HistoryEntryItem> { it.date }
                    .thenBy { it.sortTimestampMs },
            )
            HistorySortOrder.VOLUME_DESC -> entries.sortedWith(
                compareByDescending<HistoryEntryItem> { entry ->
                    when (entry) {
                        is HistoryEntryItem.Strength -> entry.computedVolumeKg
                        is HistoryEntryItem.Sport -> entry.loadUnitsResolved
                    }
                }.thenByDescending { it.date },
            )
            HistorySortOrder.DURATION_DESC -> entries.sortedWith(
                compareByDescending<HistoryEntryItem> { it.durationMinutesResolved }
                    .thenByDescending { it.date },
            )
        }
    }
}
