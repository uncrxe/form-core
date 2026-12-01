package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditWorkoutSessionEngineTest {

    private fun completedSession(
        id: String = "s_completed",
        date: String = "2026-11-24",
        weightKg: Double = 80.0,
        reps: Int = 8,
    ) = WorkoutSession(
        id = id,
        name = "Базовая силовая",
        date = date,
        startTime = "18:00",
        durationMinutes = 50,
        durationSeconds = 3000,
        bodyWeightKgAtWorkout = 75.0,
        notes = "Отличное самочувствие",
        status = WorkoutSessionStatus.COMPLETED,
        completedSets = 2,
        totalReps = reps * 2,
        totalVolumeKg = weightKg * reps * 2,
        exercises = listOf(
            WorkoutExercise(
                id = "ex_bench",
                exerciseId = "bench_press",
                name = "Жим штанги лёжа",
                targetMuscle = MuscleGroup.CHEST_MID,
                requiredEquipment = EquipmentCategory.BARBELL,
                isBodyweight = false,
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = weightKg, reps = reps, completed = true, setId = "set_1"),
                    ExerciseSet(setNumber = 2, weightKg = weightKg, reps = reps, completed = true, setId = "set_2"),
                ),
            ),
            WorkoutExercise(
                id = "ex_pushups",
                exerciseId = "push_ups",
                name = "Отжимания от пола",
                targetMuscle = MuscleGroup.CHEST_MID,
                requiredEquipment = EquipmentCategory.BODYWEIGHT,
                isBodyweight = true,
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = 0.0, reps = 15, completed = true, setId = "set_pu_1"),
                ),
            ),
        ),
    )

    @Test
    fun `createDraft rejects IN_PROGRESS workout session`() {
        val draftOnly = completedSession().copy(status = WorkoutSessionStatus.IN_PROGRESS)
        val result = EditWorkoutSessionEngine.createDraft(draftOnly)
        assertTrue(result.isFailure)
    }

    @Test
    fun `bodyweight exercise weight lock prevents setting external weight in edit draft`() {
        val orig = completedSession()
        val draft = EditWorkoutSessionEngine.createDraft(orig).getOrThrow()
        assertFalse(EditWorkoutSessionEngine.isDirty(orig, draft))

        val attempted = EditWorkoutSessionEngine.updateSetWeight(
            draft = draft,
            exerciseIndex = 1,
            setIndex = 0,
            weightKg = 25.0,
        )
        assertEquals(0.0, attempted.exercises[1].sets[0].weightKg ?: -1.0, 0.01)
    }

    @Test
    fun `finalizeEditedSession validates inputs, recalculates metrics, PRs, notes, and warmup sets`() {
        val orig = completedSession(id = "s_edit", date = "2026-11-24", weightKg = 80.0, reps = 8)
        val previous = completedSession(id = "s_prev", date = "2026-11-20", weightKg = 90.0, reps = 8)

        var draft = EditWorkoutSessionEngine.createDraft(orig).getOrThrow()
        draft = EditWorkoutSessionEngine.updateName(draft, "Грудь PR день")
        draft = EditWorkoutSessionEngine.updateDurationMinutes(draft, 65)
        draft = EditWorkoutSessionEngine.updateSetWeight(draft, exerciseIndex = 0, setIndex = 0, weightKg = 100.0)
        draft = EditWorkoutSessionEngine.updateSetNote(draft, exerciseIndex = 0, setIndex = 0, note = "Чисто с паузой")
        draft = EditWorkoutSessionEngine.toggleSetWarmup(draft, exerciseIndex = 0, setIndex = 1)
        assertTrue(EditWorkoutSessionEngine.isDirty(orig, draft))

        val finalized = EditWorkoutSessionEngine.finalizeEditedSession(
            original = orig,
            draft = draft,
            historicalSessions = listOf(previous, orig),
        ).getOrThrow()

        assertEquals("Грудь PR день", finalized.name)
        assertEquals(65, finalized.durationMinutes)
        assertEquals(3900, finalized.durationSeconds)
        assertEquals("Чисто с паузой", finalized.exercises[0].sets[0].note)
        assertEquals(SetType.WARMUP, finalized.exercises[0].sets[1].setType)
        assertEquals(1, finalized.personalRecords.size)
        assertEquals(100.0, finalized.personalRecords.first().weightKg!!, 0.01)
        assertTrue(finalized.totalVolumeKg > orig.totalVolumeKg)
    }

    @Test
    fun `finalizeEditedSession fails when no completed sets remain`() {
        val orig = completedSession()
        var draft = EditWorkoutSessionEngine.createDraft(orig).getOrThrow()
        draft = EditWorkoutSessionEngine.toggleSetCompleted(draft, 0, 0)
        draft = EditWorkoutSessionEngine.toggleSetCompleted(draft, 0, 1)
        draft = EditWorkoutSessionEngine.toggleSetCompleted(draft, 1, 0)

        val result = EditWorkoutSessionEngine.finalizeEditedSession(
            original = orig,
            draft = draft,
            historicalSessions = listOf(orig),
        )
        assertTrue(result.isFailure)
    }
}
