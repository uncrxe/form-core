package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SportType
import com.formcore.core.model.UserFitnessParameters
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

class StartingWeightRecommenderTest {

    @Test
    fun `strictly bodyweight exercise returns 0 kg and BODYWEIGHT_ONLY`() {
        val rec = StartingWeightRecommender.recommendStartingWeight(
            request = StartingWeightRequest(
                exerciseId = "pushups_classic",
                exerciseName = "Отжимания классические",
                targetMuscle = "chest",
                isBodyweight = true,
                requiredEquipment = EquipmentCategory.BODYWEIGHT.rawKey,
                setsCount = 3,
                targetReps = 12,
            ),
            snapshot = StartingWeightSnapshot(),
        )
        assertEquals(StartingWeightSource.BODYWEIGHT_ONLY, rec.source)
        assertEquals(0.0, rec.workingWeightKg ?: -1.0, 0.001)
        assertFalse(rec.usedTrialRamp)
    }

    @Test
    fun `exact reliable workout history takes priority 1 over profile estimate`() {
        val now = LocalDate.of(2026, 6, 15)
        val snapshot = StartingWeightSnapshot(
            profile = UserProfile(name = "Alex", age = 26, weightKg = 80.0),
            userParameters = UserFitnessParameters(level = "Средний"),
            sessions = listOf(
                WorkoutSession(
                    id = "s1",
                    name = "Грудь",
                    date = "2026-06-10",
                    startTime = "18:00",
                    durationMinutes = 50,
                    status = WorkoutSessionStatus.COMPLETED,
                    exercises = listOf(
                        WorkoutExercise(
                            id = "we1",
                            exerciseId = "barbell_bench_press",
                            name = "Жим штанги лёжа",
                            targetMuscle = MuscleGroup.CHEST,
                            sets = listOf(
                                ExerciseSet(setNumber = 1, weightKg = 75.0, reps = 8, completed = true),
                                ExerciseSet(setNumber = 2, weightKg = 75.0, reps = 8, completed = true),
                            ),
                        ),
                    ),
                ),
            ),
        )

        val rec = StartingWeightRecommender.recommendStartingWeight(
            request = StartingWeightRequest(
                exerciseId = "barbell_bench_press",
                exerciseName = "Жим штанги лёжа",
                targetMuscle = "chest",
                setsCount = 3,
                targetReps = 8,
                now = now,
            ),
            snapshot = snapshot,
        )

        assertEquals(StartingWeightSource.EXACT_HISTORY, rec.source)
        assertEquals(75.0, rec.workingWeightKg ?: 0.0, 0.01)
        assertFalse(rec.usedTrialRamp)
    }

    @Test
    fun `cross modality transfer blocks leg press from predicting barbell squat weight`() {
        val now = LocalDate.of(2026, 6, 15)
        val snapshot = StartingWeightSnapshot(
            profile = UserProfile(name = "Alex", age = 25, weightKg = 78.0),
            sessions = listOf(
                WorkoutSession(
                    id = "s_leg_press",
                    name = "Ноги",
                    date = "2026-06-12",
                    startTime = "18:00",
                    durationMinutes = 45,
                    status = WorkoutSessionStatus.COMPLETED,
                    exercises = listOf(
                        WorkoutExercise(
                            id = "we_lp",
                            exerciseId = "leg_press",
                            name = "Жим ногами в тренажёре",
                            targetMuscle = MuscleGroup.QUADS,
                            requiredEquipment = EquipmentCategory.GYM_MACHINES,
                            sets = listOf(
                                ExerciseSet(setNumber = 1, weightKg = 180.0, reps = 10, completed = true),
                            ),
                        ),
                    ),
                ),
            ),
        )

        val rec = StartingWeightRecommender.recommendStartingWeight(
            request = StartingWeightRequest(
                exerciseId = "barbell_back_squats",
                exerciseName = "Приседания со штангой на плечах",
                targetMuscle = "quads",
                requiredEquipment = EquipmentCategory.BARBELL.rawKey,
                isBodyweight = false,
                setsCount = 4,
                targetReps = 8,
                experience = "Новичок",
                now = now,
            ),
            snapshot = snapshot,
        )

        // Should NOT transfer machine 180 kg into barbell squat via SIMILAR_EXERCISE
        assertFalse(rec.source == StartingWeightSource.SIMILAR_EXERCISE)
    }

    @Test
    fun `non strength prior sports without verified strength experience stay conservative`() {
        val now = LocalDate.of(2026, 6, 15)
        val recWithBoxing = StartingWeightRecommender.recommendStartingWeight(
            request = StartingWeightRequest(
                exerciseId = "barbell_bench_press",
                exerciseName = "Жим штанги лёжа",
                targetMuscle = "chest",
                requiredEquipment = EquipmentCategory.BARBELL.rawKey,
                isBodyweight = false,
                setsCount = 3,
                targetReps = 10,
                experience = "Новичок",
                priorSports = listOf(SportType.BOXING, SportType.RUNNING),
                now = now,
            ),
            snapshot = StartingWeightSnapshot(
                profile = UserProfile(
                    name = "Boxer",
                    age = 24,
                    weightKg = 75.0,
                    priorSports = listOf(SportType.BOXING, SportType.RUNNING),
                ),
            ),
        )

        assertEquals(StartingWeightSource.PROFILE_ESTIMATE, recWithBoxing.source)
        assertNotNull(recWithBoxing.workingWeightKg)
        assertTrue(recWithBoxing.usedTrialRamp)
        assertTrue(recWithBoxing.reason.contains("несиловой спортивный опыт"))
    }

    @Test
    fun `missing experience and history falls back to NEEDS_SELECTION instead of inventing weight`() {
        val rec = StartingWeightRecommender.recommendStartingWeight(
            request = StartingWeightRequest(
                exerciseId = "barbell_bench_press",
                exerciseName = "Жим штанги лёжа",
                targetMuscle = "chest",
                requiredEquipment = EquipmentCategory.BARBELL.rawKey,
                isBodyweight = false,
                setsCount = 3,
                targetReps = 10,
            ),
            snapshot = StartingWeightSnapshot(),
        )
        assertEquals(StartingWeightSource.NEEDS_SELECTION, rec.source)
        assertNull(rec.workingWeightKg)
    }
}
