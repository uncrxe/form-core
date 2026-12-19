package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveWorkoutEngineTest {

    private fun sampleBenchExercise(
        sets: List<ExerciseSet> = listOf(
            ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 10, completed = false),
            ExerciseSet(setNumber = 2, weightKg = 60.0, reps = 10, completed = false),
        ),
    ) = WorkoutExercise(
        id = "ex_bench_1",
        exerciseId = "bench_press",
        name = "Жим штанги лёжа",
        targetMuscle = MuscleGroup.CHEST,
        requiredEquipment = EquipmentCategory.BARBELL,
        isBodyweight = false,
        sets = sets,
        restSeconds = 90,
    )

    private fun sampleBodyweightExercise() = WorkoutExercise(
        id = "ex_pushups_1",
        exerciseId = "push_ups",
        name = "Отжимания от пола",
        targetMuscle = MuscleGroup.CHEST,
        requiredEquipment = EquipmentCategory.BODYWEIGHT,
        isBodyweight = true,
        sets = listOf(
            ExerciseSet(setNumber = 1, weightKg = 0.0, reps = 15, completed = true),
        ),
        restSeconds = 60,
    )

    @Test
    fun `rest timer supports single active countdown pause resume adjust and expiration`() {
        val t0 = 10_000L
        val timer = RestTimerEngine.start(durationSeconds = 90, exerciseId = "bench_press", exerciseName = "Жим", nowMs = t0)
        assertEquals(90, RestTimerEngine.remainingSeconds(timer, t0))
        assertFalse(RestTimerEngine.isPaused(timer))

        val paused = RestTimerEngine.pause(timer, t0 + 15_000L)
        assertNotNull(paused)
        assertTrue(RestTimerEngine.isPaused(paused))
        assertEquals(75, RestTimerEngine.remainingSeconds(paused, t0 + 45_000L))

        val adjusted = RestTimerEngine.adjustRemaining(paused, +15, t0 + 45_000L)
        assertEquals(90, RestTimerEngine.remainingSeconds(adjusted, t0 + 45_000L))

        val resumed = RestTimerEngine.resume(adjusted, t0 + 50_000L)
        assertNotNull(resumed)
        assertFalse(RestTimerEngine.isPaused(resumed))
        assertTrue(RestTimerEngine.isExpired(resumed, t0 + 140_000L))
        assertEquals(0, RestTimerEngine.remainingSeconds(resumed, t0 + 140_000L))
    }

    @Test
    fun `toggleSetCompleted blocks completion when reps are zero`() {
        val ex = sampleBenchExercise(
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 50.0, reps = 0, completed = false)),
        )
        val outcome = ActiveWorkoutEngine.toggleSetCompleted(listOf(ex), 0, 0)
        assertTrue(outcome is SetToggleOutcome.ValidationError)

        val updatedReps = ActiveWorkoutEngine.updateSetReps(listOf(ex), 0, 0, 8)
        val okOutcome = ActiveWorkoutEngine.toggleSetCompleted(updatedReps, 0, 0)
        assertTrue(okOutcome is SetToggleOutcome.Updated)
        val updated = okOutcome as SetToggleOutcome.Updated
        assertTrue(updated.markedCompleted)
        assertTrue(updated.exercises[0].sets[0].completed)
    }

    @Test
    fun `updateSetWeight preserves null when cleared and blocks bodyweight-only weight edits`() {
        val bench = sampleBenchExercise(
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = null, reps = 10, completed = false)),
        )
        val withWeight = ActiveWorkoutEngine.updateSetWeight(listOf(bench), 0, 0, 42.5)
        assertEquals(42.5, withWeight[0].sets[0].weightKg!!, 0.01)

        val cleared = ActiveWorkoutEngine.updateSetWeight(withWeight, 0, 0, null)
        assertNull(cleared[0].sets[0].weightKg)

        val bw = sampleBodyweightExercise()
        val bwAttempt = ActiveWorkoutEngine.updateSetWeight(listOf(bw), 0, 0, 20.0)
        assertEquals(0.0, bwAttempt[0].sets[0].weightKg!!, 0.01)
    }

    @Test
    fun `removeSet preserves minimum one set and restoreSet re-inserts at original index`() {
        val ex = sampleBenchExercise()
        val removed = ActiveWorkoutEngine.removeSet(listOf(ex), 0, 0)
        assertNotNull(removed.removedSet)
        assertEquals(1, removed.exercises[0].sets.size)
        assertEquals(1, removed.exercises[0].sets[0].setNumber)

        val cannotRemoveLast = ActiveWorkoutEngine.removeSet(removed.exercises, 0, 0)
        assertNull(cannotRemoveLast.removedSet)
        assertEquals(1, cannotRemoveLast.exercises[0].sets.size)

        val restored = ActiveWorkoutEngine.restoreSet(
            exercises = removed.exercises,
            exerciseIndex = 0,
            deletedSet = removed.removedSet!!,
            originalIndex = removed.removedIndex,
        )
        assertEquals(2, restored[0].sets.size)
        assertEquals(1, restored[0].sets[0].setNumber)
        assertEquals(2, restored[0].sets[1].setNumber)
    }

    @Test
    fun `finalizeCompletedSession rejects empty 0-completed-set workouts and computes PRs when valid`() {
        val emptyDraft = WorkoutSession(
            id = "sess_empty",
            name = "Пустая",
            date = "2026-11-24",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            durationMinutes = 30,
            exercises = listOf(sampleBenchExercise()),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val failed = ActiveWorkoutEngine.finalizeCompletedSession(
            draft = emptyDraft,
            historicalSessions = emptyList(),
            profileWeightKg = 75.0,
            endTimestampMs = 2_800_000L,
            endTimeFormatted = "10:30",
        )
        assertTrue(failed.isFailure)

        val previousHistory = listOf(
            WorkoutSession(
                id = "sess_prev",
                name = "Прошлая",
                date = "2026-11-20",
                startTime = "10:00",
                durationMinutes = 40,
                exercises = listOf(
                    sampleBenchExercise(
                        sets = listOf(ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 10, completed = true)),
                    ),
                ),
                status = WorkoutSessionStatus.COMPLETED,
            ),
        )

        val validDraft = emptyDraft.copy(
            id = "sess_valid",
            exercises = listOf(
                sampleBenchExercise(
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 65.0, reps = 8, completed = true),
                        ExerciseSet(setNumber = 2, weightKg = 65.0, reps = 8, completed = true),
                    ),
                ),
            ),
        )
        val completed = ActiveWorkoutEngine.finalizeCompletedSession(
            draft = validDraft,
            historicalSessions = previousHistory,
            profileWeightKg = 75.0,
            endTimestampMs = 2_800_000L,
            endTimeFormatted = "10:30",
        )
        assertTrue(completed.isSuccess)
        val session = completed.getOrThrow()
        assertEquals(WorkoutSessionStatus.COMPLETED, session.status)
        assertEquals(2, session.completedSets)
        assertEquals(16, session.totalReps)
        assertEquals(1040.0, session.totalVolumeKg, 0.01)
        assertEquals(1800, session.durationSeconds)
        assertEquals(30, session.durationMinutes)
        assertEquals(1, session.personalRecords.size)
        assertEquals("weight", session.personalRecords.first().recordType)
        assertEquals(65.0, session.personalRecords.first().weightKg!!, 0.01)
    }

    @Test
    fun `ensureStableSetIds assigns unique IDs without overwriting existing setIds`() {
        val ex = sampleBenchExercise(
            sets = listOf(
                ExerciseSet(setNumber = 1, weightKg = 50.0, reps = 10, setId = "keep_id_1"),
                ExerciseSet(setNumber = 2, weightKg = 50.0, reps = 10, setId = null),
                ExerciseSet(setNumber = 3, weightKg = 50.0, reps = 10, setId = null),
            ),
        )
        val normalized = ActiveWorkoutEngine.ensureStableSetIds(listOf(ex))
        val sets = normalized[0].sets
        assertEquals("keep_id_1", sets[0].setId)
        assertFalse(sets[1].setId.isNullOrBlank())
        assertFalse(sets[2].setId.isNullOrBlank())
        assertEquals(3, sets.mapNotNull { it.setId }.toSet().size)

        val added = ActiveWorkoutEngine.addSet(normalized, 0)
        assertEquals(4, added[0].sets.size)
        assertEquals(4, added[0].sets.mapNotNull { it.setId }.toSet().size)
    }

    @Test
    fun `detectPersonalRecords matches non-positional exerciseId across sessions`() {
        val previousHistory = listOf(
            WorkoutSession(
                id = "sess_prev",
                name = "Прошлая",
                date = "2026-11-20",
                startTime = "10:00",
                durationMinutes = 40,
                exercises = listOf(
                    sampleBenchExercise(
                        sets = listOf(ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 8, completed = true)),
                    ).copy(id = "ex_prev_uuid_111"),
                ),
                status = WorkoutSessionStatus.COMPLETED,
            ),
        )
        val currentExercises = listOf(
            sampleBenchExercise(
                sets = listOf(ExerciseSet(setNumber = 1, weightKg = 75.0, reps = 8, completed = true)),
            ).copy(id = "ex_curr_uuid_999"),
        )
        val prsNotBeaten = ActiveWorkoutEngine.detectPersonalRecords(
            exercises = currentExercises,
            historicalSessions = previousHistory,
            workoutDate = "2026-11-24",
        )
        assertTrue(prsNotBeaten.isEmpty())

        val beatenExercises = listOf(
            sampleBenchExercise(
                sets = listOf(ExerciseSet(setNumber = 1, weightKg = 85.0, reps = 8, completed = true)),
            ).copy(id = "ex_curr_uuid_999"),
        )
        val prsBeaten = ActiveWorkoutEngine.detectPersonalRecords(
            exercises = beatenExercises,
            historicalSessions = previousHistory,
            workoutDate = "2026-11-24",
        )
        assertEquals(1, prsBeaten.size)
        assertEquals(85.0, prsBeaten.first().weightKg!!, 0.01)
    }

    @Test
    fun `updateSetNote stores and clears per-set note cleanly`() {
        val exercises = listOf(sampleBenchExercise())
        val updated = ActiveWorkoutEngine.updateSetNote(
            exercises = exercises,
            exerciseIndex = 0,
            setIndex = 1,
            note = "Пауза на груди 2 сек",
        )
        assertNull(updated[0].sets[0].note)
        assertEquals("Пауза на груди 2 сек", updated[0].sets[1].note)

        val cleared = ActiveWorkoutEngine.updateSetNote(
            exercises = updated,
            exerciseIndex = 0,
            setIndex = 1,
            note = null,
        )
        assertNull(cleared[0].sets[1].note)
    }

    @Test
    fun `addSet copies previous set values and leaves fields empty when no history exists`() {
        val withValues = sampleBenchExercise(
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = 72.5, reps = 6, completed = false)),
        )
        val copied = ActiveWorkoutEngine.addSet(listOf(withValues), 0)
        assertEquals(2, copied[0].sets.size)
        assertEquals(72.5, copied[0].sets[1].weightKg!!, 0.01)
        assertEquals(6, copied[0].sets[1].reps)
        assertFalse(copied[0].sets[1].completed)

        val emptyCurrent = sampleBenchExercise(
            sets = listOf(ExerciseSet(setNumber = 1, weightKg = null, reps = 0, completed = false)),
        )
        val addedEmpty = ActiveWorkoutEngine.addSet(listOf(emptyCurrent), 0)
        assertNull(addedEmpty[0].sets[1].weightKg)
        assertEquals(0, addedEmpty[0].sets[1].reps)

        val noSetsWithHistory = sampleBenchExercise(sets = emptyList())
        val prevHistory = listOf(
            ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 8, completed = true),
            ExerciseSet(setNumber = 2, weightKg = 65.0, reps = 7, completed = true),
        )
        val fromHistory = ActiveWorkoutEngine.addSet(
            exercises = listOf(noSetsWithHistory),
            exerciseIndex = 0,
            previousWorkoutSets = prevHistory,
        )
        assertEquals(65.0, fromHistory[0].sets[0].weightKg!!, 0.01)
        assertEquals(7, fromHistory[0].sets[0].reps)
    }
}
