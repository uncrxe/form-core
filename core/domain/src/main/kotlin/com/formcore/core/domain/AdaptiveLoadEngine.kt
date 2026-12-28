package com.formcore.core.domain

import com.formcore.core.model.AdaptiveProposedActionKind
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationCategory
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationExerciseDiff
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.PostWorkoutWellbeingStatus
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import kotlin.math.floor
import kotlin.math.round
import kotlin.math.roundToInt

object AdaptiveLoadConfig {
    const val MIN_TOTAL_SESSIONS_FOR_ANALYSIS = 2
    const val MIN_RATED_SESSIONS_FOR_WELLBEING_TREND = 2

    const val RECENT_WINDOW_DAYS = 7
    const val EXTENDED_WINDOW_DAYS = 14
    const val BASELINE_WINDOW_DAYS = 28
    const val TREND_FRESHNESS_DAYS = 21

    const val LOW_WELLBEING_MAX_SCORE = 2
    const val GOOD_WELLBEING_MIN_SCORE = 4

    const val HIGH_INTENSITY_SESSION_RPE_THRESHOLD = 7.5
    const val HIGH_INTENSITY_SESSION_UNITS_THRESHOLD = 420
    const val HIGH_LOAD_7D_UNITS_THRESHOLD = 1700
    const val ELEVATED_LOAD_7D_UNITS_THRESHOLD = 1300
    const val LOW_OR_NORMAL_LOAD_7D_CEILING_UNITS = 750
    const val CONSECUTIVE_ACTIVE_DAYS_WARNING_THRESHOLD = 4
    const val HIGH_SESSIONS_COUNT_7D_THRESHOLD = 4
    const val HIGH_INTENSITY_COUNT_7D_THRESHOLD = 3
    const val LOAD_SPIKE_RATIO_THRESHOLD = 1.35

    const val FATIGUE_WEIGHT_REDUCTION_RATIO = 0.1
    const val PAIN_WEIGHT_REDUCTION_RATIO = 0.15
}

enum class NormalizedActivitySource {
    STRENGTH,
    SPORT,
}

data class NormalizedActivityLoadItem(
    val id: String,
    val source: NormalizedActivitySource,
    val sportType: SportType,
    val sportLabelRu: String,
    val title: String,
    val date: String,
    val daysAgo: Int,
    val durationMinutes: Int,
    val effectiveRpe: Double?,
    val normalizedUnits: Int,
    val isHighIntensity: Boolean,
    val isReliableDuration: Boolean,
    val isEstimatedEffort: Boolean,
    val wellbeingStatus: PostWorkoutWellbeingStatus? = null,
    val wellbeingScore: Int? = null,
)

data class MultiSportLoadBreakdownItem(
    val sportType: SportType,
    val labelRu: String,
    val sessionsCount: Int,
    val totalMinutes: Int,
    val normalizedUnits: Int,
    val sharePercent: Int,
)

data class PostWorkoutWellbeingPoint(
    val sessionId: String,
    val sessionName: String,
    val date: String,
    val score: Int,
    val labelRu: String,
    val timestamp: Long,
)

enum class AdaptiveLoadOverallStatus {
    INSUFFICIENT_DATA,
    PAIN_OR_SEVERE_FATIGUE,
    FATIGUE_WARNING,
    OVERLOAD_WARNING,
    NON_TRAINING_FATIGUE,
    RECOVERING_POSITIVE,
    STABLE_NORMAL,
}

enum class WellbeingTrendDirection {
    IMPROVING,
    DECLINING,
    STABLE,
    INSUFFICIENT_DATA,
}

enum class ResolvedWellbeingStatus {
    RATED,
    SKIPPED,
    UNANSWERED,
}

data class ResolvedSessionWellbeing(
    val status: ResolvedWellbeingStatus,
    val score: Int?,
    val recordedAt: Long?,
)

data class AdaptiveLoadAnalysis(
    val status: AdaptiveLoadOverallStatus,
    val hasEnoughData: Boolean,
    val allowLoadIncrease: Boolean,
    val summaryMessage: String,
    val ratedSessionsCount: Int,
    val skippedSessionsCount: Int,
    val lowRatingSessionsCount: Int,
    val averageWellbeingScore: Double?,
    val wellbeingSeries: List<PostWorkoutWellbeingPoint>,
    val consecutiveLowRatingsCount: Int,
    val wellbeingTrend: WellbeingTrendDirection,
    val totalCompletedActivities: Int,
    val load7dUnits: Int,
    val load14dUnits: Int,
    val load30dUnits: Int,
    val weeklyBaselineUnits: Int?,
    val activeDays7d: Int,
    val restDays7d: Int,
    val consecutiveActiveDays: Int,
    val highIntensitySessions7d: Int,
    val sportBreakdown7d: List<MultiSportLoadBreakdownItem>,
    val sportBreakdown30d: List<MultiSportLoadBreakdownItem>,
    val activeRecommendation: AdaptiveRecommendation?,
    val suppressedRecommendation: AdaptiveRecommendation?,
)

data class AdaptiveLoadAnalysisInput(
    val workouts: List<WorkoutSession>,
    val sports: List<SportSession>,
    val checkins: List<WellbeingCheckin>,
    val programs: List<WorkoutProgram>,
    val recommendationHistory: List<AdaptiveRecommendationHistoryEntry>,
    val now: LocalDate = LocalDate.now(),
    val nowMs: Long = System.currentTimeMillis(),
)

data class AppliedRecommendationResult(
    val updatedPrograms: List<WorkoutProgram>,
    val appliedChangesSummary: List<String>,
)

object AdaptiveLoadEngine {
    fun isValidWellbeingScore(score: Int?): Boolean = score != null && score in 1..5

    fun getWellbeingLabelRu(score: Int): String =
        POST_WORKOUT_WELLBEING_LABELS[score] ?: ""

    fun resolveSessionWellbeing(session: WorkoutSession?): ResolvedSessionWellbeing {
        if (session == null) {
            return ResolvedSessionWellbeing(
                status = ResolvedWellbeingStatus.UNANSWERED,
                score = null,
                recordedAt = null,
            )
        }
        if (session.postWorkoutWellbeingStatus == PostWorkoutWellbeingStatus.SKIPPED) {
            return ResolvedSessionWellbeing(
                status = ResolvedWellbeingStatus.SKIPPED,
                score = null,
                recordedAt = session.postWorkoutWellbeingAt,
            )
        }
        val wb = session.postWorkoutWellbeing
        if (isValidWellbeingScore(wb)) {
            return ResolvedSessionWellbeing(
                status = ResolvedWellbeingStatus.RATED,
                score = wb,
                recordedAt = session.postWorkoutWellbeingAt ?: session.completedAt,
            )
        }
        return ResolvedSessionWellbeing(
            status = ResolvedWellbeingStatus.UNANSWERED,
            score = null,
            recordedAt = null,
        )
    }

    private fun roundReducedWeightKg(rawKg: Double): Double {
        if (!rawKg.isFinite() || rawKg <= 0.0) return 0.0
        val step = if (rawKg >= 20.0) 2.5 else 1.0
        val rounded = floor(rawKg / step) * step
        return maxOf(step, round(rounded * 10.0) / 10.0)
    }

    fun normalizeStrengthSessionLoad(
        session: WorkoutSession,
        now: LocalDate = LocalDate.now(),
    ): NormalizedActivityLoadItem? {
        if (session.status != WorkoutSessionStatus.COMPLETED || session.date.isBlank()) {
            return null
        }
        val daysAgoLong = DateUtils.getCalendarDaysAgo(session.date, now) ?: return null
        if (daysAgoLong < 0L) return null
        val daysAgo = daysAgoLong.toInt()

        var durationMinutes = 0
        var isReliableDuration = true
        val durSec = session.durationSeconds
        val durMin = session.durationMinutes
        if (durSec != null && durSec > 0) {
            durationMinutes = maxOf(1, (durSec / 60.0).roundToInt())
        } else if (durMin > 0) {
            durationMinutes = durMin
        } else {
            isReliableDuration = false
        }

        var completedSetsCount = 0
        val rirRpeValues = mutableListOf<Double>()

        if (session.exercises.isNotEmpty()) {
            for (ex in session.exercises) {
                if (ex.skipped == true) continue
                for (st in ex.sets) {
                    if (!CoreMath.isSetCompletedPure(st) || !CoreMath.isWorkingSet(st)) continue
                    completedSetsCount += 1
                    val explicitRpe = SetEffortMath.sanitizeRpe(st.rpe)
                    if (explicitRpe != null) {
                        rirRpeValues.add(explicitRpe.toDouble())
                    } else {
                        val classified = CoreMath.classifySet(st)
                        val rirVal = SetEffortMath.sanitizeRir(st.rir)
                        if (classified.status == SetClassificationStatus.COUNTED && rirVal != null) {
                            rirRpeValues.add(minOf(10.0, maxOf(5.0, 9.5 - rirVal)))
                        } else if (classified.status == SetClassificationStatus.TOO_EASY_WORKING) {
                            rirRpeValues.add(5.0)
                        } else if (st.setType == SetType.FAILURE) {
                            rirRpeValues.add(10.0)
                        }
                    }
                }
            }
        } else if (session.completedSets > 0) {
            completedSetsCount = session.completedSets
        }

        if (durationMinutes <= 0 && completedSetsCount > 0) {
            durationMinutes = minOf(90, maxOf(15, completedSetsCount * 3))
        }

        var effectiveRpe: Double? = null
        var isEstimatedEffort = false
        val sessionRpe = session.sessionRpe
        if (sessionRpe != null && sessionRpe in 1..10) {
            effectiveRpe = sessionRpe.toDouble()
        } else if (rirRpeValues.isNotEmpty()) {
            val avg = rirRpeValues.sum() / rirRpeValues.size
            effectiveRpe = round(avg * 10.0) / 10.0
        } else if (completedSetsCount > 0 || durationMinutes > 0) {
            effectiveRpe = 6.0
            isEstimatedEffort = true
        }

        val strengthFactor = SportDefinitions.of(SportType.STRENGTH).loadMultiplier / 2.0
        val normalizedUnits = if (durationMinutes > 0 && effectiveRpe != null) {
            (durationMinutes * effectiveRpe * strengthFactor).roundToInt()
        } else {
            0
        }

        val wellbeing = resolveSessionWellbeing(session)
        val wbStatus = when (wellbeing.status) {
            ResolvedWellbeingStatus.RATED -> PostWorkoutWellbeingStatus.RATED
            ResolvedWellbeingStatus.SKIPPED -> PostWorkoutWellbeingStatus.SKIPPED
            ResolvedWellbeingStatus.UNANSWERED -> null
        }

        return NormalizedActivityLoadItem(
            id = session.id,
            source = NormalizedActivitySource.STRENGTH,
            sportType = SportType.STRENGTH,
            sportLabelRu = SportDefinitions.of(SportType.STRENGTH).nameRu,
            title = session.name.ifBlank { "Силовая тренировка" },
            date = session.date,
            daysAgo = daysAgo,
            durationMinutes = durationMinutes,
            effectiveRpe = effectiveRpe,
            normalizedUnits = normalizedUnits,
            isHighIntensity = (effectiveRpe != null &&
                effectiveRpe >= AdaptiveLoadConfig.HIGH_INTENSITY_SESSION_RPE_THRESHOLD) ||
                normalizedUnits >= AdaptiveLoadConfig.HIGH_INTENSITY_SESSION_UNITS_THRESHOLD,
            isReliableDuration = isReliableDuration,
            isEstimatedEffort = isEstimatedEffort,
            wellbeingStatus = wbStatus,
            wellbeingScore = wellbeing.score,
        )
    }

    fun normalizeSportSessionLoad(
        session: SportSession,
        now: LocalDate = LocalDate.now(),
    ): NormalizedActivityLoadItem? {
        if (session.status != SportSessionStatus.COMPLETED || session.sportType == SportType.REST) {
            return null
        }
        if (session.date.isBlank()) return null

        val daysAgoLong = DateUtils.getCalendarDaysAgo(session.date, now) ?: return null
        if (daysAgoLong < 0L) return null
        val daysAgo = daysAgoLong.toInt()

        val rawDuration = when {
            (session.actualDurationMinutes ?: 0) > 0 -> session.actualDurationMinutes!!
            session.plannedDurationMinutes > 0 -> session.plannedDurationMinutes
            else -> 0
        }

        val def = SportDefinitions.of(session.sportType)
        if (rawDuration <= 0) {
            return NormalizedActivityLoadItem(
                id = session.id,
                source = NormalizedActivitySource.SPORT,
                sportType = session.sportType,
                sportLabelRu = def.nameRu,
                title = session.title.ifBlank { def.nameRu },
                date = session.date,
                daysAgo = daysAgo,
                durationMinutes = 0,
                effectiveRpe = null,
                normalizedUnits = 0,
                isHighIntensity = false,
                isReliableDuration = false,
                isEstimatedEffort = true,
            )
        }

        val sportLoad = CoreMath.calculateSportLoad(
            durationMinutes = rawDuration,
            rpe = session.rpe,
            legacyIntensity = session.intensity,
        )
        if (!sportLoad.isValid || sportLoad.usedRpe == null) {
            return null
        }

        val demandFactor = def.loadMultiplier / 2.0
        val normalizedUnits = (sportLoad.loadUnits * demandFactor).roundToInt()

        return NormalizedActivityLoadItem(
            id = session.id,
            source = NormalizedActivitySource.SPORT,
            sportType = session.sportType,
            sportLabelRu = def.nameRu,
            title = session.title.ifBlank { def.nameRu },
            date = session.date,
            daysAgo = daysAgo,
            durationMinutes = rawDuration,
            effectiveRpe = sportLoad.usedRpe.toDouble(),
            normalizedUnits = normalizedUnits,
            isHighIntensity = sportLoad.usedRpe >= AdaptiveLoadConfig.HIGH_INTENSITY_SESSION_RPE_THRESHOLD ||
                normalizedUnits >= AdaptiveLoadConfig.HIGH_INTENSITY_SESSION_UNITS_THRESHOLD,
            isReliableDuration = true,
            isEstimatedEffort = sportLoad.isLegacyMapping,
        )
    }

    private fun buildSportBreakdown(items: List<NormalizedActivityLoadItem>): List<MultiSportLoadBreakdownItem> {
        data class MutableAgg(var count: Int = 0, var minutes: Int = 0, var units: Int = 0)
        val bySport = LinkedHashMap<SportType, MutableAgg>()
        var totalUnits = 0

        for (item in items) {
            val agg = bySport.getOrPut(item.sportType) { MutableAgg() }
            agg.count += 1
            agg.minutes += item.durationMinutes
            agg.units += item.normalizedUnits
            totalUnits += item.normalizedUnits
        }

        return bySport.entries.map { (sportType, agg) ->
            MultiSportLoadBreakdownItem(
                sportType = sportType,
                labelRu = SportDefinitions.of(sportType).nameRu,
                sessionsCount = agg.count,
                totalMinutes = agg.minutes,
                normalizedUnits = agg.units,
                sharePercent = if (totalUnits > 0) ((agg.units.toDouble() / totalUnits) * 100.0).roundToInt() else 0,
            )
        }.sortedByDescending { it.normalizedUnits }
    }

    private fun computeConsecutiveActiveDays(items: List<NormalizedActivityLoadItem>): Int {
        val activeDayOffsets = items
            .asSequence()
            .filter { it.daysAgo in 0..30 && it.normalizedUnits > 0 }
            .map { it.daysAgo }
            .toSet()

        if (activeDayOffsets.isEmpty()) return 0

        val startOffset = when {
            0 in activeDayOffsets -> 0
            1 in activeDayOffsets -> 1
            else -> return 0
        }

        var streak = 0
        for (d in startOffset..30) {
            if (d in activeDayOffsets) {
                streak += 1
            } else {
                break
            }
        }
        return streak
    }

    private fun buildActiveProgramWeightDiffs(
        programs: List<WorkoutProgram>,
        sessions: List<WorkoutSession>,
        reductionRatio: Double,
    ): List<AdaptiveRecommendationExerciseDiff> {
        val activeProgram = programs.firstOrNull { it.status == ProgramStatus.ACTIVE }
            ?: return emptyList()

        val lastCompletedWeightByName = HashMap<String, Double>()
        val completedSorted = sessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED && it.exercises.isNotEmpty() }
            .sortedWith(
                compareByDescending<WorkoutSession> { it.date }
                    .thenByDescending { it.completedAt ?: 0L },
            )

        for (sess in completedSorted) {
            for (ex in sess.exercises) {
                if (ex.isBodyweight || ex.skipped == true) continue
                val key = ex.name.trim().lowercase()
                if (key.isEmpty() || lastCompletedWeightByName.containsKey(key)) continue
                val maxW = ex.sets
                    .asSequence()
                    .filter { CoreMath.isSetCompletedPure(it) && (it.weightKg ?: 0.0) > 0.0 }
                    .maxOfOrNull { it.weightKg ?: 0.0 } ?: 0.0
                if (maxW > 0.0) {
                    lastCompletedWeightByName[key] = maxW
                }
            }
        }

        val diffs = mutableListOf<AdaptiveRecommendationExerciseDiff>()
        for (day in activeProgram.workouts) {
            day.exercises.forEachIndexed { exIdx, ex ->
                if (ex.isBodyweight) return@forEachIndexed
                val explicitW = if (ex.targetWeight.isFinite() && ex.targetWeight > 0.0) ex.targetWeight else 0.0
                val historyW = lastCompletedWeightByName[ex.name.trim().lowercase()] ?: 0.0
                val currentW = if (explicitW > 0.0) explicitW else historyW
                if (currentW <= 0.0) return@forEachIndexed

                val proposedW = roundReducedWeightKg(currentW * (1.0 - reductionRatio))
                if (proposedW > 0.0 && proposedW < currentW && diffs.size < 4) {
                    diffs.add(
                        AdaptiveRecommendationExerciseDiff(
                            programId = activeProgram.id,
                            programName = activeProgram.name,
                            dayId = day.id,
                            dayName = day.dayName,
                            exerciseIndex = exIdx,
                            exerciseName = ex.name,
                            currentWeightKg = currentW,
                            proposedWeightKg = proposedW,
                        ),
                    )
                }
            }
        }
        return diffs
    }

    private fun formatShortRuDate(isoDate: String): String {
        val parts = isoDate.split('-')
        return if (parts.size == 3) "${parts[2]}.${parts[1]}" else isoDate
    }

    fun analyzeAdaptiveLoad(input: AdaptiveLoadAnalysisInput): AdaptiveLoadAnalysis {
        val now = input.now
        val nowMs = input.nowMs
        val workouts = input.workouts
        val sports = input.sports
        val checkins = input.checkins
        val programs = input.programs
        val recHistory = input.recommendationHistory

        // 1. Normalize completed workouts across all sports
        val normalizedStrength = workouts.mapNotNull { normalizeStrengthSessionLoad(it, now) }
        val normalizedSports = sports.mapNotNull { normalizeSportSessionLoad(it, now) }
        val allActivities = (normalizedStrength + normalizedSports).sortedWith(
            compareBy<NormalizedActivityLoadItem> { it.daysAgo }
                .thenByDescending { it.date },
        )

        // 2. Post-workout wellbeing stats (strictly rated sessions only; skipped ignored in averages/trends)
        val completedWorkouts = workouts.filter { it.status == WorkoutSessionStatus.COMPLETED }
        var skippedSessionsCount = 0
        val ratedPoints = mutableListOf<PostWorkoutWellbeingPoint>()

        for (w in completedWorkouts) {
            val wb = resolveSessionWellbeing(w)
            when (wb.status) {
                ResolvedWellbeingStatus.SKIPPED -> skippedSessionsCount += 1
                ResolvedWellbeingStatus.RATED -> {
                    val score = wb.score ?: continue
                    val fallbackTs = DateUtils.parseIsoDateLocal(w.date)
                        ?.atTime(12, 0)
                        ?.atZone(ZoneId.systemDefault())
                        ?.toInstant()
                        ?.toEpochMilli() ?: 0L
                    val ts = wb.recordedAt ?: w.completedAt ?: fallbackTs
                    ratedPoints.add(
                        PostWorkoutWellbeingPoint(
                            sessionId = w.id,
                            sessionName = w.name.ifBlank { "Силовая тренировка" },
                            date = w.date,
                            score = score,
                            labelRu = getWellbeingLabelRu(score),
                            timestamp = ts,
                        ),
                    )
                }
                ResolvedWellbeingStatus.UNANSWERED -> Unit
            }
        }

        val wellbeingSeries = ratedPoints.sortedWith(
            compareBy<PostWorkoutWellbeingPoint> { it.date }
                .thenBy { it.timestamp },
        )
        val ratedNewestFirst = wellbeingSeries.asReversed()
        val ratedSessionsCount = ratedNewestFirst.size
        val lowRatingSessionsCount = ratedNewestFirst.count {
            it.score <= AdaptiveLoadConfig.LOW_WELLBEING_MAX_SCORE
        }
        val averageWellbeingScore = if (ratedSessionsCount > 0) {
            round((ratedNewestFirst.sumOf { it.score }.toDouble() / ratedSessionsCount) * 10.0) / 10.0
        } else {
            null
        }

        var consecutiveLowRatingsCount = 0
        val recentLowStreakItems = mutableListOf<PostWorkoutWellbeingPoint>()
        for (pt in ratedNewestFirst) {
            val dAgo = DateUtils.getCalendarDaysAgo(pt.date, now)
            if (dAgo != null && dAgo > AdaptiveLoadConfig.TREND_FRESHNESS_DAYS) break
            if (pt.score <= AdaptiveLoadConfig.LOW_WELLBEING_MAX_SCORE) {
                consecutiveLowRatingsCount += 1
                recentLowStreakItems.add(pt)
            } else {
                break
            }
        }

        var wellbeingTrend = WellbeingTrendDirection.INSUFFICIENT_DATA
        val freshRatedAsc = wellbeingSeries.filter { pt ->
            val dAgo = DateUtils.getCalendarDaysAgo(pt.date, now)
            dAgo == null || dAgo <= 45L
        }

        if (freshRatedAsc.size >= 3) {
            val recentSlice = freshRatedAsc.takeLast(2)
            val earlierSlice = freshRatedAsc.dropLast(2)
            val recentAvg = recentSlice.sumOf { it.score }.toDouble() / recentSlice.size
            val earlierAvg = earlierSlice.sumOf { it.score }.toDouble() / earlierSlice.size

            wellbeingTrend = when {
                recentAvg - earlierAvg >= 1.0 &&
                    recentSlice.all { it.score >= AdaptiveLoadConfig.GOOD_WELLBEING_MIN_SCORE } ->
                    WellbeingTrendDirection.IMPROVING
                earlierAvg - recentAvg >= 1.0 && recentAvg <= 2.5 ->
                    WellbeingTrendDirection.DECLINING
                else -> WellbeingTrendDirection.STABLE
            }
        } else if (freshRatedAsc.size == 2) {
            val prevPt = freshRatedAsc[0]
            val lastPt = freshRatedAsc[1]
            wellbeingTrend = when {
                lastPt.score >= AdaptiveLoadConfig.GOOD_WELLBEING_MIN_SCORE &&
                    prevPt.score <= AdaptiveLoadConfig.LOW_WELLBEING_MAX_SCORE &&
                    lastPt.score - prevPt.score >= 2 ->
                    WellbeingTrendDirection.IMPROVING
                lastPt.score <= AdaptiveLoadConfig.LOW_WELLBEING_MAX_SCORE &&
                    prevPt.score <= AdaptiveLoadConfig.LOW_WELLBEING_MAX_SCORE ->
                    WellbeingTrendDirection.DECLINING
                else -> WellbeingTrendDirection.STABLE
            }
        }

        // 3. Multi-sport load for 7 / 14 / 30 days and prior baseline
        val items7d = allActivities.filter { it.daysAgo in 0 until AdaptiveLoadConfig.RECENT_WINDOW_DAYS }
        val items14d = allActivities.filter { it.daysAgo in 0 until AdaptiveLoadConfig.EXTENDED_WINDOW_DAYS }
        val items30d = allActivities.filter { it.daysAgo in 0 until 30 }

        val load7dUnits = items7d.sumOf { it.normalizedUnits }
        val load14dUnits = items14d.sumOf { it.normalizedUnits }
        val load30dUnits = items30d.sumOf { it.normalizedUnits }

        val priorBaselineItems = allActivities.filter {
            it.daysAgo in AdaptiveLoadConfig.RECENT_WINDOW_DAYS until AdaptiveLoadConfig.BASELINE_WINDOW_DAYS
        }
        val priorActiveWeeks = priorBaselineItems.map { it.daysAgo / 7 }.toSet()
        val weeklyBaselineUnits = if (priorActiveWeeks.size >= 2) {
            (priorBaselineItems.sumOf { it.normalizedUnits }.toDouble() / maxOf(1, priorActiveWeeks.size)).roundToInt()
        } else {
            null
        }

        val activeDays7d = items7d.map { it.date }.toSet().size
        val restDays7d = maxOf(0, 7 - activeDays7d)
        val consecutiveActiveDays = computeConsecutiveActiveDays(allActivities)
        val highIntensitySessions7d = items7d.count { it.isHighIntensity }

        val sportBreakdown7d = buildSportBreakdown(items7d)
        val sportBreakdown30d = buildSportBreakdown(items30d)

        // 4. Pain state from WellbeingCheckin via SafetyGuard
        val painState = SafetyGuard.resolveWellbeingPainStatePure(checkins, now)
        val latestFreshCheckin = checkins
            .filter { c ->
                val d = DateUtils.getCalendarDaysAgo(c.date, now)
                d != null && d in 0L..3L
            }
            .sortedWith(
                compareByDescending<WellbeingCheckin> { it.date }
                    .thenByDescending { it.createdAt },
            )
            .firstOrNull()

        val maxActiveMusclePain = painState.painByMuscle?.values?.maxOrNull() ?: 0
        val maxActivePainLevel = maxOf(painState.generalPainLevel ?: 0, maxActiveMusclePain)
        val hasFreshPain = painState.wellbeingFreshnessStatus == WellbeingFreshnessStatus.FRESH && maxActivePainLevel >= 1
        val hasSeverePain = painState.wellbeingFreshnessStatus == WellbeingFreshnessStatus.FRESH && maxActivePainLevel >= 3
        val hasRepeatedSevereWellbeing = consecutiveLowRatingsCount >= 2 &&
            recentLowStreakItems.take(2).all { it.score == 1 }
        val hasSuddenSevereDrop = ratedNewestFirst.size >= 2 &&
            ratedNewestFirst[0].score == 1 &&
            ratedNewestFirst[1].score >= 4 &&
            hasFreshPain

        // 5. Data sufficiency check
        val totalCompletedActivities = allActivities.size
        val hasEnoughData = totalCompletedActivities >= AdaptiveLoadConfig.MIN_TOTAL_SESSIONS_FOR_ANALYSIS

        var candidate: AdaptiveRecommendation? = null
        var status = AdaptiveLoadOverallStatus.STABLE_NORMAL
        var summaryMessage = "Нагрузка и самочувствие сбалансированы. Продолжайте в текущем режиме."

        if (hasSeverePain || (hasFreshPain && consecutiveLowRatingsCount >= 1) || hasRepeatedSevereWellbeing || hasSuddenSevereDrop) {
            status = AdaptiveLoadOverallStatus.PAIN_OR_SEVERE_FATIGUE
            summaryMessage = "Зафиксирована боль или выраженное ухудшение самочувствия. Повышение нагрузки заблокировано."

            val painEvidence = mutableListOf<String>()
            if (hasFreshPain && latestFreshCheckin != null) {
                painEvidence.add("${formatShortRuDate(latestFreshCheckin.date)}: отмечена боль ($maxActivePainLevel/10)")
            }
            ratedNewestFirst.take(3).forEach { pt ->
                if (pt.score <= 2) {
                    painEvidence.add("${formatShortRuDate(pt.date)} (${pt.sessionName}): оценка ${pt.score}/5 — ${pt.labelRu}")
                }
            }
            if (load7dUnits > 0) {
                painEvidence.add("Нагрузка за 7 дней: $load7dUnits у.е. (${items7d.size} тр.)")
            }

            val diffs = buildActiveProgramWeightDiffs(
                programs = programs,
                sessions = workouts,
                reductionRatio = AdaptiveLoadConfig.PAIN_WEIGHT_REDUCTION_RATIO,
            )
            val sigTrigger = listOf(
                "pain",
                maxActivePainLevel.toString(),
                latestFreshCheckin?.id ?: "no_checkin",
                recentLowStreakItems.joinToString(",") { "${it.sessionId}:${it.score}" },
                items7d.take(3).joinToString(",") { it.id },
            ).joinToString("|")

            candidate = AdaptiveRecommendation(
                id = "rec_pain_$sigTrigger",
                signature = sigTrigger,
                category = AdaptiveRecommendationCategory.PAIN_OR_SEVERE_FATIGUE,
                severity = AdaptiveRecommendationSeverity.CRITICAL,
                title = "Боль или выраженное ухудшение самочувствия",
                explanation = "Зафиксированы сигналы боли или крайне тяжёлой переносимости нагрузки. Продолжать работу через боль или повышать веса небезопасно.",
                evidence = painEvidence,
                proposedChange = if (diffs.isNotEmpty()) {
                    "Временно снизить рабочие веса на 15%, убрать провоцирующие движения и сделать паузу 1–2 дня для восстановления."
                } else {
                    "Прекратить нагрузку на беспокоящую область, временно снизить интенсивность и взять 1–2 дня восстановления."
                },
                proposedActionKind = if (diffs.isNotEmpty()) {
                    AdaptiveProposedActionKind.REDUCE_PROGRAM_WEIGHTS
                } else {
                    AdaptiveProposedActionKind.ADD_REST_DAY_NOTE
                },
                weightReductionRatio = AdaptiveLoadConfig.PAIN_WEIGHT_REDUCTION_RATIO,
                exerciseDiffs = diffs,
                medicalNotice = "Если боль или выраженное ухудшение самочувствия сохраняются, прекратите нагрузку на эту зону и обратитесь к врачу или профильному специалисту.",
                requiresMedicalAttention = true,
                createdAt = nowMs,
            )
        } else if (!hasEnoughData) {
            status = AdaptiveLoadOverallStatus.INSUFFICIENT_DATA
            summaryMessage = "Недостаточно данных для надёжных выводов по трендам нагрузки и самочувствия. Фиксируйте тренировки и оценки после занятий."
        } else {
            val hasMultipleSportsInWeek = sportBreakdown7d.size >= 2
            val isHighMultiSportLoad = load7dUnits >= AdaptiveLoadConfig.HIGH_LOAD_7D_UNITS_THRESHOLD ||
                (load7dUnits >= AdaptiveLoadConfig.ELEVATED_LOAD_7D_UNITS_THRESHOLD &&
                    (consecutiveActiveDays >= AdaptiveLoadConfig.CONSECUTIVE_ACTIVE_DAYS_WARNING_THRESHOLD ||
                        highIntensitySessions7d >= AdaptiveLoadConfig.HIGH_INTENSITY_COUNT_7D_THRESHOLD ||
                        restDays7d <= 1)) ||
                (hasMultipleSportsInWeek &&
                    items7d.size >= AdaptiveLoadConfig.HIGH_SESSIONS_COUNT_7D_THRESHOLD &&
                    restDays7d <= 2) ||
                (weeklyBaselineUnits != null &&
                    weeklyBaselineUnits >= 500 &&
                    load7dUnits >= weeklyBaselineUnits * AdaptiveLoadConfig.LOAD_SPIKE_RATIO_THRESHOLD &&
                    items7d.size >= 4)

            val isLowOrModerateLoad = load7dUnits <= AdaptiveLoadConfig.LOW_OR_NORMAL_LOAD_7D_CEILING_UNITS &&
                !isHighMultiSportLoad &&
                items7d.size <= 2 &&
                consecutiveActiveDays < AdaptiveLoadConfig.CONSECUTIVE_ACTIVE_DAYS_WARNING_THRESHOLD &&
                highIntensitySessions7d == 0

            if (consecutiveLowRatingsCount >= 2) {
                if (isLowOrModerateLoad) {
                    status = AdaptiveLoadOverallStatus.NON_TRAINING_FATIGUE
                    summaryMessage = "Самочувствие снижено, хотя тренировочная нагрузка за последние дни умеренная."

                    val evidence = recentLowStreakItems.take(4).map { pt ->
                        "${formatShortRuDate(pt.date)} (${pt.sessionName}): ${pt.score}/5 — ${pt.labelRu}"
                    }.toMutableList()
                    evidence.add("Суммарная нагрузка за 7 дней: $load7dUnits у.е. (${items7d.size} тр., $restDays7d дн. отдыха)")

                    val sigTrigger = listOf(
                        "non_training_fatigue",
                        recentLowStreakItems.take(3).joinToString(",") { "${it.sessionId}:${it.score}" },
                        (load7dUnits / 100.0).roundToInt().toString(),
                    ).joinToString("|")

                    candidate = AdaptiveRecommendation(
                        id = "rec_nontrain_$sigTrigger",
                        signature = sigTrigger,
                        category = AdaptiveRecommendationCategory.NON_TRAINING_FATIGUE,
                        severity = AdaptiveRecommendationSeverity.ADVISORY,
                        title = "Снижение самочувствия при умеренной нагрузке",
                        explanation = "Несколько оценок подряд низкие, но суммарная нагрузка по тренировкам оставалась умеренной. Причина может быть не только в зале: сон, стресс, питание или общее восстановление.",
                        evidence = evidence,
                        proposedChange = "Не повышать интенсивность на ближайшей тренировке, обратить внимание на сон и восстановление или провести занятие в облегчённом темпе.",
                        proposedActionKind = AdaptiveProposedActionKind.ADD_REST_DAY_NOTE,
                        createdAt = nowMs,
                    )
                } else {
                    status = AdaptiveLoadOverallStatus.FATIGUE_WARNING
                    summaryMessage = "Несколько тренировок подряд оценены тяжело. Рекомендуется временное снижение нагрузки."

                    val evidence = recentLowStreakItems.take(4).map { pt ->
                        "${formatShortRuDate(pt.date)} (${pt.sessionName}): ${pt.score}/5 — ${pt.labelRu}"
                    }.toMutableList()
                    if (sportBreakdown7d.isNotEmpty()) {
                        val breakdownText = sportBreakdown7d.joinToString(" · ") {
                            "${it.labelRu}: ${it.sessionsCount} (${it.normalizedUnits} у.е.)"
                        }
                        evidence.add("Нагрузка за 7 дней: $load7dUnits у.е. ($breakdownText)")
                    }
                    if (consecutiveActiveDays >= 3) {
                        evidence.add("Серия дней с нагрузкой подряд: $consecutiveActiveDays")
                    }

                    val diffs = buildActiveProgramWeightDiffs(
                        programs = programs,
                        sessions = workouts,
                        reductionRatio = AdaptiveLoadConfig.FATIGUE_WEIGHT_REDUCTION_RATIO,
                    )
                    val sigTrigger = listOf(
                        "consecutive_low",
                        recentLowStreakItems.take(4).joinToString(",") { "${it.sessionId}:${it.score}" },
                        items7d.take(4).joinToString(",") { it.id },
                    ).joinToString("|")

                    candidate = AdaptiveRecommendation(
                        id = "rec_fatigue_$sigTrigger",
                        signature = sigTrigger,
                        category = AdaptiveRecommendationCategory.CONSECUTIVE_LOW_WELLBEING,
                        severity = AdaptiveRecommendationSeverity.WARNING,
                        title = "Несколько тренировок подряд дались тяжело",
                        explanation = if (isHighMultiSportLoad) {
                            "Повторяющиеся низкие оценки самочувствия совпали с высокой накопленной нагрузкой. Организм не успевает полностью восстанавливаться."
                        } else {
                            "Несколько занятий подряд прошли с тяжёлым самочувствием. Временное облегчение поможет восстановить качество работы и избежать перетренированности."
                        },
                        evidence = evidence,
                        proposedChange = if (diffs.isNotEmpty()) {
                            "Снизить рабочие веса программы на 10% на ближайший цикл и добавить 1 день отдыха."
                        } else {
                            "Запланировать день отдыха или провести следующую тренировку с пониженной интенсивностью (без тяжёлых подходов)."
                        },
                        proposedActionKind = if (diffs.isNotEmpty()) {
                            AdaptiveProposedActionKind.REDUCE_PROGRAM_WEIGHTS
                        } else {
                            AdaptiveProposedActionKind.ADD_REST_DAY_NOTE
                        },
                        weightReductionRatio = AdaptiveLoadConfig.FATIGUE_WEIGHT_REDUCTION_RATIO,
                        exerciseDiffs = diffs,
                        createdAt = nowMs,
                    )
                }
            } else if (isHighMultiSportLoad && wellbeingTrend != WellbeingTrendDirection.IMPROVING) {
                status = AdaptiveLoadOverallStatus.OVERLOAD_WARNING
                summaryMessage = "Накопилась высокая нагрузка за последние дни с учётом всех видов активности."

                val breakdownStr = sportBreakdown7d.joinToString("; ") {
                    "${it.labelRu}: ${it.sessionsCount} тр. · ${it.totalMinutes} мин (${it.normalizedUnits} у.е.)"
                }
                val evidence = mutableListOf(
                    "Суммарно за 7 дней: ${items7d.size} тр., $load7dUnits у.е., дней отдыха: $restDays7d",
                    "Состав нагрузки: $breakdownStr",
                )
                if (consecutiveActiveDays >= AdaptiveLoadConfig.CONSECUTIVE_ACTIVE_DAYS_WARNING_THRESHOLD) {
                    evidence.add("Тренировки без полноценного дня отдыха: $consecutiveActiveDays дн. подряд")
                }
                if (highIntensitySessions7d >= AdaptiveLoadConfig.HIGH_INTENSITY_COUNT_7D_THRESHOLD) {
                    evidence.add("Высокоинтенсивных сессий за неделю: $highIntensitySessions7d")
                }

                val diffs = buildActiveProgramWeightDiffs(
                    programs = programs,
                    sessions = workouts,
                    reductionRatio = AdaptiveLoadConfig.FATIGUE_WEIGHT_REDUCTION_RATIO,
                )
                val sigTrigger = listOf(
                    "multi_sport_overload",
                    items7d.joinToString(",") { it.id },
                    (load7dUnits / 100.0).roundToInt().toString(),
                ).joinToString("|")

                candidate = AdaptiveRecommendation(
                    id = "rec_overload_$sigTrigger",
                    signature = sigTrigger,
                    category = AdaptiveRecommendationCategory.MULTI_SPORT_OVERLOAD,
                    severity = AdaptiveRecommendationSeverity.WARNING,
                    title = "Высокая нагрузка за последние дни",
                    explanation = if (hasMultipleSportsInWeek) {
                        "Суммарный объём силовых тренировок и других видов спорта за последние дни высок, а времени на восстановление было мало."
                    } else {
                        "За последние дни накопилось много нагрузочных тренировок подряд при дефиците дней отдыха."
                    },
                    evidence = evidence,
                    proposedChange = if (diffs.isNotEmpty()) {
                        "Добавить 1–2 дня отдыха или временно облегчить силовые рабочие веса на 10% до восстановления."
                    } else {
                        "Запланировать 1–2 дня отдыха или заменить ближайшую тяжёлую сессию на лёгкую восстановительную."
                    },
                    proposedActionKind = if (diffs.isNotEmpty()) {
                        AdaptiveProposedActionKind.REDUCE_PROGRAM_WEIGHTS
                    } else {
                        AdaptiveProposedActionKind.ADD_REST_DAY_NOTE
                    },
                    weightReductionRatio = AdaptiveLoadConfig.FATIGUE_WEIGHT_REDUCTION_RATIO,
                    exerciseDiffs = diffs,
                    createdAt = nowMs,
                )
            } else if (wellbeingTrend == WellbeingTrendDirection.IMPROVING) {
                status = AdaptiveLoadOverallStatus.RECOVERING_POSITIVE
                summaryMessage = "Самочувствие улучшается по сравнению с прошлыми занятиями. Можно спокойно придерживаться текущего плана без резкого форсирования нагрузки."
            } else {
                status = AdaptiveLoadOverallStatus.STABLE_NORMAL
                summaryMessage = if (ratedSessionsCount > 0) {
                    "Самочувствие и нагрузка в рабочем диапазоне. Продолжаем наблюдение в текущем режиме."
                } else {
                    "Физическая нагрузка в норме. Оценка самочувствия после тренировок остаётся на ваше усмотрение."
                }
            }
        }

        // 6. Suppress previously accepted/dismissed recommendation with identical trigger signature
        var activeRecommendation = candidate
        var suppressedRecommendation: AdaptiveRecommendation? = null
        if (candidate != null) {
            val matched = recHistory.any { entry ->
                entry.signature == candidate.signature &&
                    (entry.status == AdaptiveRecommendationDecisionStatus.DISMISSED ||
                        entry.status == AdaptiveRecommendationDecisionStatus.ACCEPTED)
            }
            if (matched) {
                activeRecommendation = null
                suppressedRecommendation = candidate
            }
        }

        return AdaptiveLoadAnalysis(
            status = status,
            hasEnoughData = hasEnoughData,
            allowLoadIncrease = false, // Always disabled per Safety Guard
            summaryMessage = summaryMessage,
            ratedSessionsCount = ratedSessionsCount,
            skippedSessionsCount = skippedSessionsCount,
            lowRatingSessionsCount = lowRatingSessionsCount,
            averageWellbeingScore = averageWellbeingScore,
            wellbeingSeries = wellbeingSeries,
            consecutiveLowRatingsCount = consecutiveLowRatingsCount,
            wellbeingTrend = wellbeingTrend,
            totalCompletedActivities = totalCompletedActivities,
            load7dUnits = load7dUnits,
            load14dUnits = load14dUnits,
            load30dUnits = load30dUnits,
            weeklyBaselineUnits = weeklyBaselineUnits,
            activeDays7d = activeDays7d,
            restDays7d = restDays7d,
            consecutiveActiveDays = consecutiveActiveDays,
            highIntensitySessions7d = highIntensitySessions7d,
            sportBreakdown7d = sportBreakdown7d,
            sportBreakdown30d = sportBreakdown30d,
            activeRecommendation = activeRecommendation,
            suppressedRecommendation = suppressedRecommendation,
        )
    }

    /**
     * Pure helper called ONLY upon explicit user confirmation ("Принять рекомендацию").
     */
    fun applyRecommendationDiffsToPrograms(
        programs: List<WorkoutProgram>,
        recommendation: AdaptiveRecommendation,
    ): AppliedRecommendationResult {
        if (recommendation.exerciseDiffs.isEmpty() ||
            recommendation.proposedActionKind != AdaptiveProposedActionKind.REDUCE_PROGRAM_WEIGHTS
        ) {
            return AppliedRecommendationResult(
                updatedPrograms = programs,
                appliedChangesSummary = emptyList(),
            )
        }

        val diffsByTarget = recommendation.exerciseDiffs.associateBy {
            "${it.programId}::${it.dayId}::${it.exerciseIndex}"
        }
        val targetProgramIds = recommendation.exerciseDiffs.map { it.programId }.toSet()
        val appliedChangesSummary = mutableListOf<String>()

        val updatedPrograms = programs.map { prog ->
            if (prog.id !in targetProgramIds) return@map prog
            prog.copy(
                workouts = prog.workouts.map { day ->
                    day.copy(
                        exercises = day.exercises.mapIndexed { exIdx, ex ->
                            val diff = diffsByTarget["${prog.id}::${day.id}::$exIdx"] ?: return@mapIndexed ex
                            appliedChangesSummary.add(
                                "${ex.name}: ${diff.currentWeightKg} → ${diff.proposedWeightKg} кг",
                            )
                            ex.copy(targetWeight = diff.proposedWeightKg)
                        },
                    )
                },
            )
        }

        return AppliedRecommendationResult(
            updatedPrograms = updatedPrograms,
            appliedChangesSummary = appliedChangesSummary,
        )
    }

    fun buildRecommendationHistoryEntry(
        recommendation: AdaptiveRecommendation,
        status: AdaptiveRecommendationDecisionStatus,
        appliedDetails: String? = null,
        now: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
    ): AdaptiveRecommendationHistoryEntry = AdaptiveRecommendationHistoryEntry(
        id = "rec_dec_${nowMs}_${UUID.randomUUID().toString().take(6)}",
        recommendationId = recommendation.id,
        signature = recommendation.signature,
        category = recommendation.category,
        severity = recommendation.severity,
        title = recommendation.title,
        explanation = recommendation.explanation,
        evidence = recommendation.evidence,
        proposedChange = recommendation.proposedChange,
        status = status,
        decidedAt = nowMs,
        decidedDate = DateUtils.formatLocalIsoDate(now),
        appliedDetails = appliedDetails,
    )
}
