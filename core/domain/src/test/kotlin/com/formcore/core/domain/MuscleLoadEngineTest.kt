package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MuscleLoadHistoryItem
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStatus
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class MuscleLoadEngineTest {

    private val zone: ZoneId = ZoneId.of("UTC")
    private val today: LocalDate = LocalDate.of(2026, 11, 25)
    private val nowMs: Long = today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

    private fun makeSession(
        id: String = "session_1",
        date: String = "2026-11-25",
        completedAt: Long? = nowMs - 3_600_000L,
        status: WorkoutSessionStatus = WorkoutSessionStatus.COMPLETED,
        bodyWeightKgAtWorkout: Double? = 80.0,
        exercises: List<WorkoutExercise> = emptyList(),
    ): WorkoutSession = WorkoutSession(
        id = id,
        name = "Тренировка груди и спины",
        date = date,
        startTime = "17:00",
        durationMinutes = 45,
        exercises = exercises,
        bodyWeightKgAtWorkout = bodyWeightKgAtWorkout,
        status = status,
        completedAt = completedAt,
    )

    @Test
    fun `strength sets calculate primary 1_0x and secondary 0_45x volume and ignore skipped`() {
        val bench = WorkoutExercise(
            id = "ex_1",
            exerciseId = "bench_press",
            name = "Жим штанги лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            secondaryMuscles = listOf("triceps", "front_delts"),
            isBodyweight = false,
            sets = listOf(
                ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 10, completed = true),
                ExerciseSet(setNumber = 2, weightKg = 80.0, reps = 10, completed = true),
                ExerciseSet(setNumber = 3, weightKg = 80.0, reps = 10, completed = false),
            ),
        )
        val skippedPushups = WorkoutExercise(
            id = "ex_2",
            exerciseId = "pushups",
            name = "Отжимания",
            targetMuscle = MuscleGroup.CHEST_MID,
            isBodyweight = true,
            skipped = true,
            sets = listOf(
                ExerciseSet(setNumber = 1, weightKg = 0.0, reps = 20, completed = true),
            ),
        )

        val stats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(makeSession(exercises = listOf(bench, skippedPushups))),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 80.0),
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )

        val chestMid = stats.getValue(MuscleGroup.CHEST_MID)
        assertTrue(chestMid.hasData)
        assertEquals(1600, chestMid.weeklyTonnageKg)
        assertEquals(2, chestMid.setsCount)
        assertEquals(1, chestMid.exerciseCount)
        assertEquals(15, chestMid.percent) // round(1600/8000*75) = 15

        val triceps = stats.getValue(MuscleGroup.TRICEPS)
        assertTrue(triceps.hasData)
        assertEquals(720, triceps.weeklyTonnageKg) // 1600 * 0.45 = 720
        assertEquals(10, triceps.percent) // max(10, round(720/8000*75)=7) = 10
    }

    @Test
    fun `bodyweight exercise uses session bodyWeightKgAtWorkout snapshot`() {
        val pullups = WorkoutExercise(
            id = "ex_bw",
            exerciseId = "pullups",
            name = "Подтягивания",
            targetMuscle = MuscleGroup.LATS,
            secondaryMuscles = listOf("biceps"),
            isBodyweight = true,
            sets = listOf(
                ExerciseSet(setNumber = 1, weightKg = 10.0, reps = 10, completed = true),
            ),
        )

        val stats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(
                makeSession(
                    bodyWeightKgAtWorkout = 80.0, // equiv 40 + add 10 = 50kg * 10 = 500kg
                    exercises = listOf(pullups),
                ),
            ),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 100.0),
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )

        assertEquals(500, stats.getValue(MuscleGroup.LATS).weeklyTonnageKg)
        assertEquals(225, stats.getValue(MuscleGroup.BICEPS).weeklyTonnageKg)
    }

    @Test
    fun `period filtering differentiates 7d, 30d, all time, and session`() {
        val benchToday = WorkoutExercise(
            id = "e1",
            exerciseId = "bench",
            name = "Жим лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true)),
        )
        val bench15DaysAgo = WorkoutExercise(
            id = "e2",
            exerciseId = "bench",
            name = "Жим лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true)),
        )
        val bench60DaysAgo = WorkoutExercise(
            id = "e3",
            exerciseId = "bench",
            name = "Жим лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 20, completed = true)),
        )

        val sessions = listOf(
            makeSession(id = "s1", date = "2026-11-25", exercises = listOf(benchToday)),
            makeSession(id = "s2", date = "2026-11-10", exercises = listOf(bench15DaysAgo)),
            makeSession(id = "s3", date = "2026-09-25", exercises = listOf(bench60DaysAgo)),
        )

        val statsSession = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = sessions,
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.SESSION,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        val stats7d = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = sessions,
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        val stats30d = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = sessions,
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_30,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        val statsAll = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = sessions,
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.ALL,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )

        assertEquals(1000, statsSession.getValue(MuscleGroup.CHEST_MID).weeklyTonnageKg)
        assertEquals(1000, stats7d.getValue(MuscleGroup.CHEST_MID).weeklyTonnageKg)
        assertEquals(2000, stats30d.getValue(MuscleGroup.CHEST_MID).weeklyTonnageKg)
        assertEquals(4000, statsAll.getValue(MuscleGroup.CHEST_MID).weeklyTonnageKg)
    }

    @Test
    fun `sport sessions contribute load and sync rearDelts to rear_delts`() {
        val boxing = SportSession(
            id = "sport_1",
            sportType = SportType.BOXING,
            title = "Бокс спарринг",
            date = "2026-11-25",
            plannedDurationMinutes = 60,
            actualDurationMinutes = 60,
            intensity = ActivityIntensity.HIGH,
            status = SportSessionStatus.COMPLETED,
            completedAt = nowMs - 1_000L,
        )

        val stats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = emptyList(),
            sportSessions = listOf(boxing),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )

        // 60 * 2.2 * 1.0 = 132 points -> * 20 = 2640 kg effective
        val rearDelt = stats.getValue(MuscleGroup.REAR_DELTS)
        assertTrue(rearDelt.hasData)
        assertEquals(2640, rearDelt.weeklyTonnageKg)
        assertEquals(MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.FRONT_DELTS, stats), stats.getValue(MuscleGroup.SHOULDERS).percent)
    }

    @Test
    fun `reset timestamp hides prior workouts while keeping future workouts`() {
        val ex = WorkoutExercise(
            id = "e1",
            exerciseId = "squat",
            name = "Приседания со штангой",
            targetMuscle = MuscleGroup.QUADS_RECTUS,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true)),
        )
        val beforeReset = makeSession(
            id = "s_old",
            date = "2026-11-24",
            completedAt = nowMs - 86_400_000L,
            exercises = listOf(ex),
        )
        val afterReset = makeSession(
            id = "s_new",
            date = "2026-11-25",
            completedAt = nowMs - 1_000L,
            exercises = listOf(ex),
        )

        val stats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(beforeReset, afterReset),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.ALL,
            resetTimeMs = nowMs - 10_000L,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )

        assertEquals(1000, stats.getValue(MuscleGroup.QUADS_RECTUS).weeklyTonnageKg)
        assertEquals(1, stats.getValue(MuscleGroup.QUADS_RECTUS).recentWorkoutsCount)
    }

    @Test
    fun `recovery status transitions from fatigued to recovering to recovered`() {
        val ex = WorkoutExercise(
            id = "e1",
            exerciseId = "bench",
            name = "Жим лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 35, completed = true)), // 3500kg -> 48 * 1.1 = 53h
        )
        val session = makeSession(date = "2026-11-25", exercises = listOf(ex))

        // 6 hours after 12:00 -> remaining ~47h > 50% of 53h -> FATIGUED
        val sixHoursLaterMs = today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val fatiguedStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(session),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = sixHoursLaterMs,
            zoneId = zone,
        ).getValue(MuscleGroup.CHEST_MID)
        assertEquals(MuscleRecoveryStatus.FATIGUED, fatiguedStats.status)

        // 40 hours later -> remaining ~13h < 50% of 53h -> RECOVERING
        val fortyHoursLaterMs = today.plusDays(1).atTime(28 - 24, 0).atZone(zone).toInstant().toEpochMilli() + 24 * 3_600_000L
        val recoveringStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(session),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today.plusDays(2),
            nowMs = fortyHoursLaterMs,
            zoneId = zone,
        ).getValue(MuscleGroup.CHEST_MID)
        assertEquals(MuscleRecoveryStatus.RECOVERING, recoveringStats.status)

        // 72 hours later -> RECOVERED
        val seventyTwoHoursLaterMs = today.plusDays(3).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        val recoveredStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(session),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today.plusDays(3),
            nowMs = seventyTwoHoursLaterMs,
            zoneId = zone,
        ).getValue(MuscleGroup.CHEST_MID)
        assertEquals(MuscleRecoveryStatus.RECOVERED, recoveredStats.status)
        assertEquals("Восстановлена", recoveredStats.recoveryTime)
    }

    @Test
    fun `hyper mint color scale stays unbounded above 100 percent and null at zero`() {
        assertNull(MuscleLoadEngine.getMuscleColorRgbAlpha(0))
        assertNull(MuscleLoadEngine.getMuscleColorPackedArgb(0))

        val low = MuscleLoadEngine.getMuscleColorRgbAlpha(15)!!
        val mid = MuscleLoadEngine.getMuscleColorRgbAlpha(50)!!
        val high = MuscleLoadEngine.getMuscleColorRgbAlpha(90)!!
        val overload150 = MuscleLoadEngine.getMuscleColorRgbAlpha(150)!!
        val overload300 = MuscleLoadEngine.getMuscleColorRgbAlpha(300)!!

        // Uses FORM Core mint tokens only (#10B981 -> #00FFA3): G > B > R and smooth ramp
        listOf(low, mid, high, overload150, overload300).forEach { c ->
            assertTrue("Expected mint-dominant channels in $c", c.g > c.b && c.b >= c.r)
        }
        assertTrue(low.alpha < mid.alpha && mid.alpha < high.alpha && high.alpha < overload150.alpha)
        assertTrue(high.g >= mid.g && overload150.g >= high.g)
        assertTrue(overload300.b >= overload150.b)
        assertTrue(overload300.alpha >= overload150.alpha)
        assertTrue(overload300.alpha <= 0.96f)
        assertNotNull(MuscleLoadEngine.getMuscleColorPackedArgb(50))
    }

    @Test
    fun `extended state returns humorous status above 150 percent`() {
        val info = MuscleLoadEngine.getExtendedMuscleStateAndRecommendation(
            percent = 175,
            status = MuscleRecoveryStatus.FATIGUED,
            history = listOf(MuscleLoadHistoryItem("2026-11-25", 18000, 12, "День ног")),
            muscleKey = MuscleGroup.QUADS_RECTUS,
        )
        assertNotNull(info.humorousStatus)
        assertEquals(info.humorousStatus, info.displayStatus)
        assertEquals(MuscleStateTone.DANGER, info.tone)
        assertEquals("Сегодня лучше не нагружать.", info.recommendation)
    }

    @Test
    fun `effective muscle percent rolls up to parent without sibling cross-leak`() {
        val stats = mapOf(
            MuscleGroup.CHEST_UPPER to MuscleLoadStats(
                muscle = MuscleGroup.CHEST_UPPER,
                nameRu = "Верхняя часть груди",
                percent = 80,
                weeklyTonnageKg = 8500,
                recentWorkoutsCount = 2,
                exerciseCount = 2,
                setsCount = 8,
                hasData = true,
            ),
            MuscleGroup.SIDE_DELTS to MuscleLoadStats(
                muscle = MuscleGroup.SIDE_DELTS,
                nameRu = "Средняя дельта",
                percent = 50,
                weeklyTonnageKg = 4000,
                recentWorkoutsCount = 1,
                exerciseCount = 1,
                setsCount = 4,
                hasData = true,
            ),
        )

        assertEquals(80, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.CHEST, stats))
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.CHEST_MID, stats))
        assertEquals(50, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.SIDE_DELTS, stats))
        assertEquals(50, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.SHOULDERS, stats))
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.FRONT_DELTS, stats))
        assertEquals(0, MuscleGroup.REAR_DELTS.let { MuscleLoadEngine.getEffectiveMusclePercent(it, stats) })
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.BICEPS, stats))
    }

    @Test
    fun `deltoid sub-heads stay isolated across lateral raises front raises and face pulls`() {
        val lateralRaises = WorkoutExercise(
            id = "e_side",
            exerciseId = "dumbbell_lateral_raises",
            name = "Махи гантелями в стороны",
            targetMuscle = MuscleGroup.SIDE_DELTS,
            secondaryMuscles = listOf("traps", "shoulders"),
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 20.0, reps = 20, completed = true)),
        )
        val sideStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(makeSession(id = "s_side", exercises = listOf(lateralRaises))),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        assertTrue(sideStats.getValue(MuscleGroup.SIDE_DELTS).percent > 0)
        assertEquals(0, sideStats.getValue(MuscleGroup.FRONT_DELTS).percent)
        assertEquals(0, sideStats.getValue(MuscleGroup.REAR_DELTS).percent)
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.FRONT_DELTS, sideStats))
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.REAR_DELTS, sideStats))

        val frontRaises = WorkoutExercise(
            id = "e_front",
            exerciseId = "dumbbell_front_raises",
            name = "Махи гантелями перед собой",
            targetMuscle = MuscleGroup.FRONT_DELTS,
            secondaryMuscles = listOf("shoulders"),
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 15.0, reps = 20, completed = true)),
        )
        val frontStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(makeSession(id = "s_front", exercises = listOf(frontRaises))),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        assertTrue(frontStats.getValue(MuscleGroup.FRONT_DELTS).percent > 0)
        assertEquals(0, frontStats.getValue(MuscleGroup.SIDE_DELTS).percent)
        assertEquals(0, frontStats.getValue(MuscleGroup.REAR_DELTS).percent)
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.SIDE_DELTS, frontStats))
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.REAR_DELTS, frontStats))

        val facePull = WorkoutExercise(
            id = "e_rear",
            exerciseId = "cable_face_pull",
            name = "Тяга каната к лицу (Face Pull)",
            targetMuscle = MuscleGroup.REAR_DELTS_CAMEL,
            secondaryMuscles = listOf("traps", "shoulders"),
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 30.0, reps = 10, completed = true)),
        )
        val rearStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(makeSession(id = "s_rear", exercises = listOf(facePull))),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        assertTrue(rearStats.getValue(MuscleGroup.REAR_DELTS).percent > 0)
        assertEquals(0, rearStats.getValue(MuscleGroup.FRONT_DELTS).percent)
        assertEquals(0, rearStats.getValue(MuscleGroup.SIDE_DELTS).percent)
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.FRONT_DELTS, rearStats))
        assertEquals(0, MuscleLoadEngine.getEffectiveMusclePercent(MuscleGroup.SIDE_DELTS, rearStats))
    }

    @Test
    fun `symmetry summary handles zero and non-zero tonnage`() {
        val emptySymmetry = MuscleLoadEngine.calculateSymmetry(
            workoutSessions = emptyList(),
            stats = emptyMap(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            resetTimeMs = null,
            today = today,
            zoneId = zone,
        )
        assertEquals(50.0, emptySymmetry.leftPercent, 0.01)
        assertEquals("0.0", emptySymmetry.diffPercentText)

        val ex = WorkoutExercise(
            id = "e1",
            exerciseId = "bench",
            name = "Жим лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true)),
        )
        val activeSymmetry = MuscleLoadEngine.calculateSymmetry(
            workoutSessions = listOf(makeSession(exercises = listOf(ex))),
            stats = emptyMap(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            resetTimeMs = null,
            today = today,
            zoneId = zone,
        )
        assertEquals(1000, activeSymmetry.leftTonnageKg + activeSymmetry.rightTonnageKg)
        assertFalse(activeSymmetry.diffPercentText == "0.0")
    }

    @Test
    fun `repeat training load restarts recovery from latest timestamp and updates effective tint`() {
        val ex = WorkoutExercise(
            id = "e1",
            exerciseId = "bench",
            name = "Жим лёжа",
            targetMuscle = MuscleGroup.CHEST_MID,
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 10, completed = true)),
        )
        val firstSession = makeSession(
            id = "s_first",
            date = "2026-11-23",
            completedAt = nowMs - 40L * 3_600_000L,
            exercises = listOf(ex),
        )
        val repeatSession = makeSession(
            id = "s_repeat",
            date = "2026-11-25",
            completedAt = nowMs - 1_800_000L, // 30 minutes ago
            exercises = listOf(ex),
        )

        val stats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(firstSession, repeatSession),
            sportSessions = emptyList(),
            userProfile = null,
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )

        val chestMid = stats.getValue(MuscleGroup.CHEST_MID)
        assertEquals(nowMs - 1_800_000L, chestMid.lastLoadTimestampMs)
        assertEquals(MuscleRecoveryStatus.FATIGUED, chestMid.status)
        assertTrue(chestMid.recoveryProgress < 0.05f)
        assertNotNull(MuscleLoadEngine.getEffectiveMuscleRecoveryTintArgb(MuscleGroup.CHEST_MID, stats))
        assertNotNull(MuscleLoadEngine.getEffectiveMuscleRecoveryTintArgb(MuscleGroup.CHEST, stats))
        assertNull(MuscleLoadEngine.getEffectiveMuscleRecoveryTintArgb(MuscleGroup.CHEST_LOWER, stats))
        assertNull(MuscleLoadEngine.getEffectiveMuscleRecoveryTintArgb(MuscleGroup.BICEPS, stats))
    }
}
