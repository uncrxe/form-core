package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.AdaptiveProposedActionKind
import com.formcore.core.model.AdaptiveRecommendationCategory
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.PostWorkoutWellbeingStatus
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

class AdaptiveLoadEngineTest {
    private val nowDate = LocalDate.of(2026, 11, 20)
    private val nowMs = nowDate.atTime(15, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun isoDaysAgo(daysAgo: Long): String =
        DateUtils.formatLocalIsoDate(nowDate.minusDays(daysAgo))

    private fun makeStrengthSession(
        id: String,
        daysAgo: Long,
        name: String = "Силовая: Верх",
        durationMinutes: Int = 50,
        sessionRpe: Int? = null,
        rir: Int? = null,
        weightKg: Double = 80.0,
        reps: Int = 8,
        setsCount: Int = 3,
        wellbeingStatus: PostWorkoutWellbeingStatus? = null,
        wellbeingScore: Int? = null,
    ): WorkoutSession {
        val dateStr = isoDaysAgo(daysAgo)
        val completedAt = nowDate.minusDays(daysAgo)
            .atTime(18, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

        return WorkoutSession(
            id = id,
            name = name,
            date = dateStr,
            startTime = "17:00",
            completedAt = completedAt,
            durationMinutes = durationMinutes,
            durationSeconds = if (durationMinutes > 0) durationMinutes * 60 else 0,
            totalVolumeKg = (setsCount * weightKg * reps),
            completedSets = setsCount,
            status = WorkoutSessionStatus.COMPLETED,
            sessionRpe = sessionRpe,
            postWorkoutWellbeingStatus = wellbeingStatus,
            postWorkoutWellbeing = if (wellbeingStatus == PostWorkoutWellbeingStatus.RATED) wellbeingScore else null,
            postWorkoutWellbeingAt = if (wellbeingStatus != null) completedAt + 30_000L else null,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_$id",
                    exerciseId = "bench_press",
                    name = "Жим штанги лежа",
                    targetMuscle = MuscleGroup.CHEST,
                    isBodyweight = false,
                    restSeconds = 120,
                    sets = List(setsCount) { idx ->
                        ExerciseSet(
                            setNumber = idx + 1,
                            weightKg = weightKg,
                            reps = reps,
                            completed = true,
                            rir = rir,
                        )
                    },
                ),
            ),
        )
    }

    private fun makeSportSession(
        id: String,
        sportType: SportType,
        daysAgo: Long,
        durationMinutes: Int,
        rpe: Int,
    ): SportSession {
        val dateStr = isoDaysAgo(daysAgo)
        val completedAt = nowDate.minusDays(daysAgo)
            .atTime(19, 0)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        return SportSession(
            id = id,
            sportType = sportType,
            title = when (sportType) {
                SportType.BOXING -> "Спарринг бокс"
                SportType.RUNNING -> "Кросс"
                else -> "Спорт"
            },
            date = dateStr,
            plannedDurationMinutes = durationMinutes,
            actualDurationMinutes = durationMinutes,
            intensity = when {
                rpe >= 8 -> ActivityIntensity.HIGH
                rpe >= 5 -> ActivityIntensity.MEDIUM
                else -> ActivityIntensity.LOW
            },
            rpe = rpe,
            status = SportSessionStatus.COMPLETED,
            completedAt = completedAt,
        )
    }

    private fun makeProgram(benchKg: Double = 80.0, squatKg: Double = 100.0): WorkoutProgram = WorkoutProgram(
        id = "prog_test_1",
        name = "Базовая программа",
        description = "Тест",
        goal = "Сила и гипертрофия",
        daysPerWeek = 3,
        isCustom = true,
        createdAt = "2026-11-01",
        status = ProgramStatus.ACTIVE,
        workouts = listOf(
            ProgramWorkoutDay(
                id = "day_1",
                dayName = "День A — Жим и присед",
                targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.QUADS),
                estimatedDuration = 60,
                exercises = listOf(
                    ProgramExerciseTemplate(
                        exerciseId = "bench_press",
                        name = "Жим штанги лежа",
                        targetMuscle = MuscleGroup.CHEST,
                        sets = 4,
                        reps = 8,
                        targetWeight = benchKg,
                        isBodyweight = false,
                        restSeconds = 120,
                    ),
                    ProgramExerciseTemplate(
                        exerciseId = "barbell_squat",
                        name = "Приседания со штангой",
                        targetMuscle = MuscleGroup.QUADS,
                        sets = 4,
                        reps = 8,
                        targetWeight = squatKg,
                        isBodyweight = false,
                        restSeconds = 120,
                    ),
                ),
            ),
        ),
    )

    @Test
    fun `validates 1 to 5 wellbeing scores, labels, and handles legacy sessions safely`() {
        val expected = mapOf(
            1 to "очень плохо",
            2 to "плохо",
            3 to "нормально",
            4 to "хорошо",
            5 to "отлично",
        )
        for ((score, label) in expected) {
            assertTrue(AdaptiveLoadEngine.isValidWellbeingScore(score))
            assertEquals(label, AdaptiveLoadEngine.getWellbeingLabelRu(score))
            assertEquals(label, POST_WORKOUT_WELLBEING_LABELS[score])
        }
        assertFalse(AdaptiveLoadEngine.isValidWellbeingScore(0))
        assertFalse(AdaptiveLoadEngine.isValidWellbeingScore(6))
        assertFalse(AdaptiveLoadEngine.isValidWellbeingScore(null))

        val legacy = makeStrengthSession("legacy_1", 2)
        val resolved = AdaptiveLoadEngine.resolveSessionWellbeing(legacy)
        assertEquals(ResolvedWellbeingStatus.UNANSWERED, resolved.status)
        assertNull(resolved.score)
    }

    @Test
    fun `normalizes multi-sport load in AU without mixing kg tonnage and ignores rest days`() {
        val strength = makeStrengthSession(
            id = "str_1",
            daysAgo = 1,
            durationMinutes = 60,
            sessionRpe = 7,
            weightKg = 200.0,
        )
        val strNorm = AdaptiveLoadEngine.normalizeStrengthSessionLoad(strength, nowDate)
        assertNotNull(strNorm)
        assertEquals(420, strNorm!!.normalizedUnits)
        assertEquals(SportType.STRENGTH, strNorm.sportType)

        val boxing = makeSportSession("box_1", SportType.BOXING, 1, 60, 8)
        val boxNorm = AdaptiveLoadEngine.normalizeSportSessionLoad(boxing, nowDate)
        assertNotNull(boxNorm)
        val expectedBoxUnits = (60 * 8 * (SportDefinitions.of(SportType.BOXING).loadMultiplier / 2.0)).roundToInt()
        assertEquals(expectedBoxUnits, boxNorm!!.normalizedUnits)
        assertTrue(boxNorm.isHighIntensity)

        val restDay = makeSportSession("rest_1", SportType.REST, 1, 60, 1)
        assertNull(AdaptiveLoadEngine.normalizeSportSessionLoad(restDay, nowDate))
    }

    @Test
    fun `Scenario 1 detects consecutive low ratings on regular load and proposes weight reduction without mutating`() {
        val programs = listOf(makeProgram(80.0, 100.0))
        val workouts = listOf(
            makeStrengthSession(
                id = "w1",
                daysAgo = 4,
                durationMinutes = 60,
                sessionRpe = 8,
                wellbeingStatus = PostWorkoutWellbeingStatus.RATED,
                wellbeingScore = 2,
            ),
            makeStrengthSession(
                id = "w2",
                daysAgo = 1,
                durationMinutes = 65,
                sessionRpe = 9,
                wellbeingStatus = PostWorkoutWellbeingStatus.RATED,
                wellbeingScore = 2,
            ),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = programs,
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(AdaptiveLoadOverallStatus.FATIGUE_WARNING, res.status)
        assertEquals(2, res.consecutiveLowRatingsCount)
        assertFalse(res.allowLoadIncrease)
        assertNotNull(res.activeRecommendation)
        val rec = res.activeRecommendation!!
        assertEquals(AdaptiveRecommendationCategory.CONSECUTIVE_LOW_WELLBEING, rec.category)
        assertEquals(AdaptiveProposedActionKind.REDUCE_PROGRAM_WEIGHTS, rec.proposedActionKind)
        assertEquals(2, rec.exerciseDiffs.size)
        assertEquals(80.0, rec.exerciseDiffs[0].currentWeightKg, 0.001)
        assertTrue(rec.exerciseDiffs[0].proposedWeightKg < 80.0)
        assertEquals(80.0, programs[0].workouts[0].exercises[0].targetWeight, 0.001)
        assertEquals(100.0, programs[0].workouts[0].exercises[1].targetWeight, 0.001)
    }

    @Test
    fun `Scenario 2 detects high cumulative multi-sport load even without poor ratings`() {
        val workouts = listOf(
            makeStrengthSession("s1", 6, durationMinutes = 60, sessionRpe = 8),
            makeStrengthSession("s2", 3, durationMinutes = 60, sessionRpe = 8),
        )
        val sports = listOf(
            makeSportSession("sp1", SportType.BOXING, 5, 75, 9),
            makeSportSession("sp2", SportType.RUNNING, 4, 55, 8),
            makeSportSession("sp3", SportType.BASKETBALL, 2, 60, 8),
            makeSportSession("sp4", SportType.BOXING, 1, 60, 9),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = sports,
                checkins = emptyList(),
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(AdaptiveLoadOverallStatus.OVERLOAD_WARNING, res.status)
        assertFalse(res.allowLoadIncrease)
        assertTrue(res.load7dUnits > 1700)
        assertTrue(res.sportBreakdown7d.size >= 3)
        assertNotNull(res.activeRecommendation)
        assertEquals(AdaptiveRecommendationCategory.MULTI_SPORT_OVERLOAD, res.activeRecommendation!!.category)
        assertTrue(res.activeRecommendation!!.evidence.any { it.contains("Бокс") })
    }

    @Test
    fun `Scenario 3 low wellbeing on moderate load triggers non-training advisory`() {
        val workouts = listOf(
            makeStrengthSession(
                id = "low1",
                daysAgo = 5,
                durationMinutes = 35,
                sessionRpe = 5,
                wellbeingStatus = PostWorkoutWellbeingStatus.RATED,
                wellbeingScore = 2,
            ),
            makeStrengthSession(
                id = "low2",
                daysAgo = 1,
                durationMinutes = 40,
                sessionRpe = 5,
                wellbeingStatus = PostWorkoutWellbeingStatus.RATED,
                wellbeingScore = 2,
            ),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(AdaptiveLoadOverallStatus.NON_TRAINING_FATIGUE, res.status)
        assertFalse(res.allowLoadIncrease)
        assertNotNull(res.activeRecommendation)
        val rec = res.activeRecommendation!!
        assertEquals(AdaptiveRecommendationCategory.NON_TRAINING_FATIGUE, rec.category)
        assertEquals(AdaptiveRecommendationSeverity.ADVISORY, rec.severity)
        assertEquals(AdaptiveProposedActionKind.ADD_REST_DAY_NOTE, rec.proposedActionKind)
        assertTrue(rec.explanation.lowercase().contains("сон") || rec.explanation.lowercase().contains("стресс"))
    }

    @Test
    fun `Scenario 4 normal scores keep stable observation and never allow increase`() {
        val workouts = listOf(
            makeStrengthSession("n1", 6, durationMinutes = 50, sessionRpe = 6, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 3),
            makeStrengthSession("n2", 3, durationMinutes = 50, sessionRpe = 6, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 3),
            makeStrengthSession("n3", 1, durationMinutes = 50, sessionRpe = 6, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 3),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(AdaptiveLoadOverallStatus.STABLE_NORMAL, res.status)
        assertEquals(3.0, res.averageWellbeingScore!!, 0.01)
        assertNull(res.activeRecommendation)
        assertFalse(res.allowLoadIncrease)
    }

    @Test
    fun `Scenario 5 improving trend clears warnings and never auto-increases weight`() {
        val workouts = listOf(
            makeStrengthSession("imp1", 9, durationMinutes = 55, sessionRpe = 7, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
            makeStrengthSession("imp2", 6, durationMinutes = 55, sessionRpe = 7, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
            makeStrengthSession("imp3", 3, durationMinutes = 50, sessionRpe = 7, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 4),
            makeStrengthSession("imp4", 1, durationMinutes = 50, sessionRpe = 7, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 5),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(AdaptiveLoadOverallStatus.RECOVERING_POSITIVE, res.status)
        assertEquals(WellbeingTrendDirection.IMPROVING, res.wellbeingTrend)
        assertEquals(0, res.consecutiveLowRatingsCount)
        assertNull(res.activeRecommendation)
        assertFalse(res.allowLoadIncrease)
    }

    @Test
    fun `Scenario 6 skipped ratings never pull averages down yet physical overload is tracked`() {
        val workouts = listOf(
            makeStrengthSession("sk1", 5, durationMinutes = 65, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.SKIPPED),
            makeStrengthSession("sk2", 4, durationMinutes = 65, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.SKIPPED),
            makeStrengthSession("sk3", 2, durationMinutes = 65, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.SKIPPED),
            makeStrengthSession("rt1", 1, durationMinutes = 60, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 5),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = listOf(makeSportSession("box_sk", SportType.BOXING, 3, 60, 9)),
                checkins = emptyList(),
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(3, res.skippedSessionsCount)
        assertEquals(1, res.ratedSessionsCount)
        assertEquals(5.0, res.averageWellbeingScore!!, 0.01)
        assertEquals(0, res.lowRatingSessionsCount)
        assertEquals(0, res.consecutiveLowRatingsCount)
        assertEquals(1, res.wellbeingSeries.size)
        assertEquals(AdaptiveLoadOverallStatus.OVERLOAD_WARNING, res.status)
        assertTrue(res.load7dUnits > 1700)
    }

    @Test
    fun `Scenario 7 dismissed recommendation stays suppressed until new trigger arrives`() {
        val programs = listOf(makeProgram(80.0, 100.0))
        val workouts = listOf(
            makeStrengthSession("d1", 4, durationMinutes = 60, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
            makeStrengthSession("d2", 2, durationMinutes = 60, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
        )

        val initial = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = programs,
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )
        assertNotNull(initial.activeRecommendation)

        val dismissedHistory = listOf(
            AdaptiveLoadEngine.buildRecommendationHistoryEntry(
                recommendation = initial.activeRecommendation!!,
                status = AdaptiveRecommendationDecisionStatus.DISMISSED,
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        val suppressed = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = programs,
                recommendationHistory = dismissedHistory,
                now = nowDate,
                nowMs = nowMs,
            ),
        )
        assertNull(suppressed.activeRecommendation)
        assertNotNull(suppressed.suppressedRecommendation)

        val withNewWorkout = workouts + makeStrengthSession(
            id = "d3",
            daysAgo = 0,
            durationMinutes = 60,
            sessionRpe = 9,
            wellbeingStatus = PostWorkoutWellbeingStatus.RATED,
            wellbeingScore = 1,
        )
        val reTriggered = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = withNewWorkout,
                sports = emptyList(),
                checkins = emptyList(),
                programs = programs,
                recommendationHistory = dismissedHistory,
                now = nowDate,
                nowMs = nowMs,
            ),
        )
        assertNotNull(reTriggered.activeRecommendation)
        assertNotEquals(initial.activeRecommendation!!.signature, reTriggered.activeRecommendation!!.signature)
    }

    @Test
    fun `Scenario 8 insufficient data returns neutral state with no recommendations`() {
        val resEmpty = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = emptyList(),
                sports = emptyList(),
                checkins = emptyList(),
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )
        assertEquals(AdaptiveLoadOverallStatus.INSUFFICIENT_DATA, resEmpty.status)
        assertFalse(resEmpty.hasEnoughData)
        assertNull(resEmpty.activeRecommendation)
        assertNull(resEmpty.averageWellbeingScore)
        assertEquals(0, resEmpty.load7dUnits)
    }

    @Test
    fun `Scenario 9 pain blocks increase and attaches non-diagnostic medical notice`() {
        val checkins = listOf(
            WellbeingCheckin(
                id = "chk_pain_1",
                date = isoDaysAgo(0),
                jointPain = 4,
                painByMuscle = mapOf(MuscleGroup.SHOULDERS to 4),
                notes = "Дискомфорт в плече при жиме",
                createdAt = nowMs,
            ),
        )

        val res = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = listOf(
                    makeStrengthSession("p1", 1, durationMinutes = 45, sessionRpe = 7, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
                ),
                sports = emptyList(),
                checkins = checkins,
                programs = listOf(makeProgram()),
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )

        assertEquals(AdaptiveLoadOverallStatus.PAIN_OR_SEVERE_FATIGUE, res.status)
        assertFalse(res.allowLoadIncrease)
        val rec = res.activeRecommendation!!
        assertEquals(AdaptiveRecommendationCategory.PAIN_OR_SEVERE_FATIGUE, rec.category)
        assertEquals(AdaptiveRecommendationSeverity.CRITICAL, rec.severity)
        assertTrue(rec.requiresMedicalAttention)
        assertNotNull(rec.medicalNotice)
        assertTrue(rec.medicalNotice!!.lowercase().contains("врач"))
        assertFalse(Regex("диагноз|разрыв|тендинит|грыжа", RegexOption.IGNORE_CASE).containsMatchIn(rec.explanation))
    }

    @Test
    fun `applyRecommendationDiffsToPrograms updates only targeted exercises on explicit accept`() {
        val programs = listOf(makeProgram(80.0, 100.0))
        val workouts = listOf(
            makeStrengthSession("w1", 4, durationMinutes = 60, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
            makeStrengthSession("w2", 1, durationMinutes = 60, sessionRpe = 8, wellbeingStatus = PostWorkoutWellbeingStatus.RATED, wellbeingScore = 2),
        )
        val analysis = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = workouts,
                sports = emptyList(),
                checkins = emptyList(),
                programs = programs,
                recommendationHistory = emptyList(),
                now = nowDate,
                nowMs = nowMs,
            ),
        )
        val rec = analysis.activeRecommendation!!
        val applied = AdaptiveLoadEngine.applyRecommendationDiffsToPrograms(programs, rec)
        assertEquals(2, applied.appliedChangesSummary.size)
        assertEquals(70.0, applied.updatedPrograms[0].workouts[0].exercises[0].targetWeight, 0.001)
        assertEquals(90.0, applied.updatedPrograms[0].workouts[0].exercises[1].targetWeight, 0.001)
    }

    @Test
    fun `regression checks reject invalid RPE and avoid inflation on zero or negative duration`() {
        val invalidRpeHigh = makeSportSession("sp_inv1", SportType.RUNNING, 1, 60, 15)
        assertNull(AdaptiveLoadEngine.normalizeSportSessionLoad(invalidRpeHigh, nowDate))

        val invalidRpeNegative = makeSportSession("sp_inv2", SportType.RUNNING, 1, 60, -2)
        assertNull(AdaptiveLoadEngine.normalizeSportSessionLoad(invalidRpeNegative, nowDate))

        val missingRpe = makeSportSession("sp_missing", SportType.RUNNING, 1, 45, 8).copy(rpe = null)
        val normMissing = AdaptiveLoadEngine.normalizeSportSessionLoad(missingRpe, nowDate)!!
        assertEquals(8.0, normMissing.effectiveRpe!!, 0.01)
        assertTrue(normMissing.isEstimatedEffort)
        assertTrue(normMissing.normalizedUnits > 0)

        val zeroDur = makeSportSession("sp_zero", SportType.RUNNING, 1, 0, 8)
        val normZero = AdaptiveLoadEngine.normalizeSportSessionLoad(zeroDur, nowDate)!!
        assertEquals(0, normZero.durationMinutes)
        assertEquals(0, normZero.normalizedUnits)
        assertFalse(normZero.isReliableDuration)

        val negDur = makeSportSession("sp_neg", SportType.BOXING, 1, -30, 8).copy(plannedDurationMinutes = 0)
        val normNeg = AdaptiveLoadEngine.normalizeSportSessionLoad(negDur, nowDate)!!
        assertEquals(0, normNeg.durationMinutes)
        assertEquals(0, normNeg.normalizedUnits)

        val badDurStrength = makeStrengthSession("str_bad", 1, durationMinutes = 0).copy(
            durationSeconds = -3600,
            durationMinutes = -10,
            completedSets = 4,
        )
        val normStr = AdaptiveLoadEngine.normalizeStrengthSessionLoad(badDurStrength, nowDate)!!
        assertTrue(normStr.durationMinutes > 0)
        assertTrue(normStr.normalizedUnits > 0)
    }
}
