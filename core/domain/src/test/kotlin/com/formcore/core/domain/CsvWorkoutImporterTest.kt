package com.formcore.core.domain

import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class CsvWorkoutImporterTest {

    private val zone = ZoneId.of("UTC")

    @Test
    fun `imports Strong CSV with warmup sets, lbs conversion, quoted fields and custom exercise`() {
        val csv = """
            Date,Workout Name,Duration,Exercise Name,Set Order,Weight (lbs),Reps,Distance,Seconds,Notes,Workout Notes,RPE
            2025-02-14 18:30:00,"Upper Body, Heavy",1h 5m,Bench Press (Barbell),W,135,8,0,0,Warmup,"Felt strong",
            2025-02-14 18:30:00,"Upper Body, Heavy",1h 5m,Bench Press (Barbell),1,225,5,0,0,,,8.5
            2025-02-14 18:30:00,"Upper Body, Heavy",1h 5m,Mystery Cable Fly XYZ,1,40,12,0,0,,,
            bad-date,"Upper Body, Heavy",1h 5m,Bench Press (Barbell),2,225,5,0,0,,,
        """.trimIndent()

        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = zone,
        ).getOrThrow()

        assertEquals(CsvImportFormat.STRONG, plan.format)
        assertEquals(1, plan.sessionsToInsert.size)
        assertEquals(3, plan.addedSets)
        assertEquals(1, plan.skippedRows)
        assertEquals(0, plan.skippedDuplicates)
        assertEquals(1, plan.customExercisesToCreate.size)

        val custom = plan.customExercisesToCreate.first()
        assertEquals("Mystery Cable Fly XYZ", custom.name)
        assertEquals("Прочее", custom.categoryNameRu)
        assertTrue(custom.isCustom)

        val session = plan.sessionsToInsert.first()
        assertEquals("2025-02-14", session.date)
        assertEquals("18:30", session.startTime)
        assertEquals("Upper Body, Heavy", session.name)
        assertEquals(65, session.durationMinutes)
        assertEquals(WorkoutSessionStatus.COMPLETED, session.status)

        val firstEx = session.exercises.first()
        assertEquals("barbell_bench_press_flat", firstEx.exerciseId)
        assertEquals("Жим штанги лёжа", firstEx.name)

        val firstExSets = firstEx.sets
        assertEquals(SetType.WARMUP, firstExSets[0].setType)
        // 135 lbs * 0.45359237 = 61.23496995 -> 61.23 kg (HALF_UP, 2 decimals)
        assertEquals(61.23, firstExSets[0].weightKg!!, 0.0001)
        assertEquals(SetType.WORKING, firstExSets[1].setType)
        // 225 lbs * 0.45359237 = 102.05828325 -> 102.06 kg (HALF_UP, 2 decimals)
        assertEquals(102.06, firstExSets[1].weightKg!!, 0.0001)
    }

    @Test
    fun `imports Hevy CSV with 0-based set_index, warmup flag and MMM date`() {
        val csv = """
            title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe
            Push Day,"14 Feb 2025, 09:15","14 Feb 2025, 10:05",Morning session,Barbell Bench Press,,Slow eccentric,0,warmup,40,10,,,
            Push Day,"14 Feb 2025, 09:15","14 Feb 2025, 10:05",Morning session,Barbell Bench Press,,,1,normal,80,8,,,8
            Push Day,"14 Feb 2025, 09:15","14 Feb 2025, 10:05",Morning session,Unlisted Machine Press,,,0,normal,55,0,,,
        """.trimIndent()

        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = zone,
        ).getOrThrow()

        assertEquals(CsvImportFormat.HEVY, plan.format)
        assertEquals(1, plan.sessionsToInsert.size)
        assertEquals(2, plan.addedSets)
        assertEquals(1, plan.skippedRows) // reps = 0 skipped

        val session = plan.sessionsToInsert.first()
        assertEquals("2025-02-14", session.date)
        assertEquals("09:15", session.startTime)
        val sets = session.exercises.first().sets
        assertEquals(1, sets[0].setNumber)
        assertEquals(SetType.WARMUP, sets[0].setType)
        assertEquals(2, sets[1].setNumber)
        assertEquals(SetType.WORKING, sets[1].setType)
        assertEquals(80.0, sets[1].weightKg!!, 0.01)
    }

    @Test
    fun `skips duplicate workouts matching date, time and name`() {
        val existing = WorkoutSession(
            id = "existing_1",
            name = "Push Day",
            date = "2025-02-14",
            startTime = "09:15",
            durationMinutes = 50,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex1",
                    exerciseId = "bench",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 8, completed = true)),
                ),
            ),
        )
        val csv = """
            title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe
            Push Day,"14 Feb 2025, 09:15","14 Feb 2025, 10:05",,Barbell Bench Press,,,0,normal,80,8,,,8
        """.trimIndent()

        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = listOf(existing),
            existingCustomExercises = emptyList(),
            zoneId = zone,
        ).getOrThrow()

        assertEquals(0, plan.sessionsToInsert.size)
        assertEquals(0, plan.addedSets)
        assertEquals(1, plan.skippedDuplicates)
    }

    @Test
    fun `fails cleanly on unrecognized CSV headers`() {
        val csv = """
            foo,bar,baz
            1,2,3
        """.trimIndent()

        val result = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = zone,
        )

        assertTrue(result.isFailure)
    }

    @Test
    fun `converts lbs to kg using explicit HALF_UP rounding to 2 decimals`() {
        assertEquals(102.06, CsvWorkoutImporter.convertLbsToKg(225.0), 0.0)
        assertEquals(61.23, CsvWorkoutImporter.convertLbsToKg(135.0), 0.0)
        assertEquals(45.36, CsvWorkoutImporter.convertLbsToKg(100.0), 0.0)
        assertEquals(18.14, CsvWorkoutImporter.convertLbsToKg(40.0), 0.0)
        assertEquals(4.54, CsvWorkoutImporter.convertLbsToKg(10.0), 0.0)
        assertEquals(10.01, CsvWorkoutImporter.roundWeightKg(10.005), 0.0)
    }

    @Test
    fun `interleaved superset rows produce unique setIds across exercises`() {
        val csv = """
            title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe
            Upper,"14 Feb 2025, 09:00","14 Feb 2025, 09:50",,Custom Alpha,1,,0,normal,50,10,,,
            Upper,"14 Feb 2025, 09:00","14 Feb 2025, 09:50",,Custom Beta,1,,0,normal,40,12,,,
            Upper,"14 Feb 2025, 09:00","14 Feb 2025, 09:50",,Custom Alpha,1,,1,normal,50,10,,,
            Upper,"14 Feb 2025, 09:00","14 Feb 2025, 09:50",,Custom Beta,1,,1,normal,40,12,,,
        """.trimIndent()

        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = zone,
        ).getOrThrow()

        val session = plan.sessionsToInsert.single()
        val allSetIds = session.exercises.flatMap { ex -> ex.sets.mapNotNull { it.setId } }
        assertEquals(4, allSetIds.size)
        assertEquals(4, allSetIds.toSet().size)
        assertEquals(50, session.durationMinutes)
    }

    @Test
    fun `hevy end_time overrides per-set duration_seconds for workout duration`() {
        val csv = """
            title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,distance_km,duration_seconds,rpe
            Core,"14 Feb 2025, 10:00","14 Feb 2025, 10:42",,Plank,,,0,normal,0,1,,60,
        """.trimIndent()

        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = zone,
        ).getOrThrow()

        val session = plan.sessionsToInsert.single()
        assertEquals(42, session.durationMinutes)
    }

    @Test
    fun `offset ISO timestamp converts to target timezone`() {
        val moscowZone = java.time.ZoneId.of("Europe/Moscow")
        val csv = """
            Date,Workout Name,Duration,Exercise Name,Set Order,Weight,Reps
            2025-02-14T18:30:00Z,Evening Session,45m,Custom Press,1,60,8
        """.trimIndent()

        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = moscowZone,
        ).getOrThrow()

        val session = plan.sessionsToInsert.single()
        assertEquals("2025-02-14", session.date)
        assertEquals("21:30", session.startTime)
    }
}
