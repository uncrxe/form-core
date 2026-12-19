package com.formcore.core.domain

import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RepeatWorkoutSessionTest {

    @Test
    fun `createRepeatedWorkoutSession copies exercises and sets with today date and leaves source unchanged`() {
        val sourceSet1 = ExerciseSet(
            setNumber = 1,
            weightKg = 60.0,
            reps = 10,
            completed = true,
            setType = SetType.WARMUP,
            setId = "orig_s1",
        )
        val sourceSet2 = ExerciseSet(
            setNumber = 2,
            weightKg = 90.0,
            reps = 6,
            completed = true,
            setType = SetType.WORKING,
            setId = "orig_s2",
        )
        val source = WorkoutSession(
            id = "orig_session",
            name = "Грудь и трицепс",
            date = "2026-10-01",
            startTime = "19:00",
            durationMinutes = 62,
            totalVolumeKg = 1140.0,
            completedSets = 2,
            totalReps = 16,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "orig_ex_1",
                    exerciseId = "bench_press",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(sourceSet1, sourceSet2),
                    restSeconds = 120,
                    skipped = true,
                ),
            ),
        )

        val repeated = ActiveWorkoutEngine.createRepeatedWorkoutSession(
            source = source,
            todayDateIso = "2026-11-25",
            startTimeHHmm = "14:20",
            nowMs = 999_000L,
        )

        // New identity & today's date
        assertNotEquals(source.id, repeated.id)
        assertEquals("2026-11-25", repeated.date)
        assertEquals("14:20", repeated.startTime)
        assertEquals("Грудь и трицепс", repeated.name)
        assertEquals(WorkoutSessionStatus.IN_PROGRESS, repeated.status)
        assertEquals(0, repeated.completedSets)
        assertEquals(0.0, repeated.totalVolumeKg, 0.001)

        // Exercises & sets copied with identical weight, reps, setType, restSeconds
        assertEquals(1, repeated.exercises.size)
        val repeatedEx = repeated.exercises.first()
        assertNotEquals("orig_ex_1", repeatedEx.id)
        assertEquals("bench_press", repeatedEx.exerciseId)
        assertEquals(120, repeatedEx.restSeconds)
        assertEquals(false, repeatedEx.skipped)

        assertEquals(2, repeatedEx.sets.size)
        assertEquals(60.0, repeatedEx.sets[0].weightKg!!, 0.001)
        assertEquals(10, repeatedEx.sets[0].reps)
        assertEquals(SetType.WARMUP, repeatedEx.sets[0].setType)
        assertFalse(repeatedEx.sets[0].completed)
        assertNotEquals("orig_s1", repeatedEx.sets[0].setId)

        assertEquals(90.0, repeatedEx.sets[1].weightKg!!, 0.001)
        assertEquals(6, repeatedEx.sets[1].reps)
        assertEquals(SetType.WORKING, repeatedEx.sets[1].setType)
        assertFalse(repeatedEx.sets[1].completed)
        assertNotEquals("orig_s2", repeatedEx.sets[1].setId)

        // Source workout untouched
        assertEquals("2026-10-01", source.date)
        assertEquals(WorkoutSessionStatus.COMPLETED, source.status)
        assertTrue(source.exercises.first().sets[0].completed)
        assertTrue(source.exercises.first().sets[1].completed)
        assertEquals(true, source.exercises.first().skipped)
    }
}
