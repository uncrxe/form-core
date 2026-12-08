package com.formcore.core.domain

import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.SetType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeekLoadTier
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgressionEngineTest {

    private fun benchTemplate(
        reps: Int = 8,
        repsMin: Int = 8,
        repsMax: Int = 10,
        sets: Int = 3,
        targetWeight: Double = 0.0,
    ) = ProgramExerciseTemplate(
        exerciseId = "chest_barbell_bench_press",
        name = "Жим штанги лёжа",
        targetMuscle = MuscleGroup.CHEST,
        isBodyweight = false,
        requiredEquipment = EquipmentCategory.BARBELL,
        sets = sets,
        reps = reps,
        repsMin = repsMin,
        repsMax = repsMax,
        targetWeight = targetWeight,
        restSeconds = 120,
    )

    private fun isolationCurlTemplate() = ProgramExerciseTemplate(
        exerciseId = "biceps_dumbbell_curl",
        name = "Подъём гантелей на бицепс",
        targetMuscle = MuscleGroup.BICEPS,
        isBodyweight = false,
        requiredEquipment = EquipmentCategory.DUMBBELLS_FIXED,
        sets = 3,
        reps = 12,
        repsMin = 10,
        repsMax = 12,
        restSeconds = 60,
    )

    private fun completedSession(
        id: String,
        date: String,
        exerciseId: String,
        exerciseName: String,
        muscle: MuscleGroup,
        sets: List<ExerciseSet>,
        programId: String = "prog_1",
    ) = WorkoutSession(
        id = id,
        programId = programId,
        programName = "Тест программа",
        name = "Тренировка",
        date = date,
        startTime = "18:00",
        durationMinutes = 45,
        status = WorkoutSessionStatus.COMPLETED,
        completedAt = LocalDate.parse(date).toEpochDay() * 86_400_000L,
        exercises = listOf(
            WorkoutExercise(
                id = "ex_$id",
                exerciseId = exerciseId,
                name = exerciseName,
                targetMuscle = muscle,
                sets = sets,
            ),
        ),
    )

    private fun baseSnapshot(sessions: List<WorkoutSession> = emptyList()) = StartingWeightSnapshot(
        profile = UserProfile(weightKg = 80.0, age = 28, experienceLevel = "Средний"),
        userParameters = UserFitnessParameters(goal = "Набор мышечной массы", level = "Средний"),
        sessions = sessions,
        equipmentList = DEFAULT_EQUIPMENT_LIST,
    )

    @Test
    fun `first workout without history produces conservative starting weight and rationale`() {
        val now = LocalDate.of(2026, 4, 20)
        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            programType = ProgramType.HYPERTROPHY,
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(),
            now = now,
        )

        assertTrue(rec.recommendedWeightKg > 0.0)
        assertEquals(ProgressionActionType.SET_STARTING_WEIGHT, rec.actionType)
        assertTrue(rec.rationaleRu.contains("Первая сессия"))
    }

    @Test
    fun `double progression holds weight when not all sets hit target reps`() {
        val now = LocalDate.of(2026, 4, 20)
        val session = completedSession(
            id = "s1",
            date = "2026-04-17",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = listOf(
                ExerciseSet(1, weightKg = 80.0, reps = 8, completed = true, setType = SetType.WORKING),
                ExerciseSet(2, weightKg = 80.0, reps = 8, completed = true, setType = SetType.WORKING),
                ExerciseSet(3, weightKg = 80.0, reps = 7, completed = true, setType = SetType.WORKING),
            ),
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            progression = ProgressionConfig(strategy = ProgressionStrategy.DOUBLE_PROGRESSION),
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(listOf(session)),
            now = now,
        )

        assertEquals(ProgressionActionType.HOLD_CONSOLIDATE, rec.actionType)
        assertEquals(80.0, rec.recommendedWeightKg, 0.001)
        assertEquals(8, rec.recommendedReps)
        assertTrue(rec.rationaleRu.contains("80 кг") && rec.rationaleRu.contains("8,8,7"))
    }

    @Test
    fun `double progression increases target reps while holding weight until repMax reached`() {
        val now = LocalDate.of(2026, 4, 20)
        val session = completedSession(
            id = "s1",
            date = "2026-04-17",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = listOf(
                ExerciseSet(1, weightKg = 80.0, reps = 8, completed = true, setType = SetType.WORKING),
                ExerciseSet(2, weightKg = 80.0, reps = 8, completed = true, setType = SetType.WORKING),
                ExerciseSet(3, weightKg = 80.0, reps = 8, completed = true, setType = SetType.WORKING),
            ),
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            progression = ProgressionConfig(strategy = ProgressionStrategy.DOUBLE_PROGRESSION),
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(listOf(session)),
            now = now,
        )

        assertEquals(ProgressionActionType.INCREASE_REPS, rec.actionType)
        assertEquals(80.0, rec.recommendedWeightKg, 0.001)
        assertEquals(9, rec.recommendedReps)
    }

    @Test
    fun `double progression bumps weight by compound step and resets reps to repMin when all sets hit repMax`() {
        val now = LocalDate.of(2026, 4, 20)
        val session = completedSession(
            id = "s1",
            date = "2026-04-17",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = listOf(
                ExerciseSet(1, weightKg = 80.0, reps = 10, completed = true, setType = SetType.WORKING),
                ExerciseSet(2, weightKg = 80.0, reps = 10, completed = true, setType = SetType.WORKING),
                ExerciseSet(3, weightKg = 80.0, reps = 10, completed = true, setType = SetType.WORKING),
            ),
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            progression = ProgressionConfig(strategy = ProgressionStrategy.DOUBLE_PROGRESSION),
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(listOf(session)),
            now = now,
        )

        assertEquals(ProgressionActionType.INCREASE_WEIGHT, rec.actionType)
        assertEquals(82.5, rec.recommendedWeightKg, 0.001)
        assertEquals(8, rec.recommendedReps)
    }

    @Test
    fun `configurable compound and isolation weight steps are respected separately`() {
        val now = LocalDate.of(2026, 4, 20)
        val benchSession = completedSession(
            id = "sb",
            date = "2026-04-17",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = List(3) { ExerciseSet(it + 1, weightKg = 110.0, reps = 10, completed = true) },
        )
        val curlSession = completedSession(
            id = "sc",
            date = "2026-04-17",
            exerciseId = "biceps_dumbbell_curl",
            exerciseName = "Подъём гантелей на бицепс",
            muscle = MuscleGroup.BICEPS,
            sets = List(3) { ExerciseSet(it + 1, weightKg = 27.5, reps = 12, completed = true) },
        )

        val benchRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            compoundStepKg = 5.0,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(listOf(benchSession)),
            now = now,
        )
        val curlRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 1,
            exercise = isolationCurlTemplate(),
            compoundStepKg = 5.0,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(listOf(curlSession)),
            now = now,
        )

        assertEquals(115.0, benchRec.recommendedWeightKg, 0.001)
        assertEquals(28.75, curlRec.recommendedWeightKg, 0.001)
    }

    @Test
    fun `stagnation holds weight on 2 consecutive misses and deloads 5 to 10 percent on 3 misses`() {
        val now = LocalDate.of(2026, 4, 20)
        val missedSets = listOf(
            ExerciseSet(1, weightKg = 100.0, reps = 7, completed = true),
            ExerciseSet(2, weightKg = 100.0, reps = 6, completed = true),
            ExerciseSet(3, weightKg = 100.0, reps = 6, completed = true),
        )
        val twoSessions = listOf(
            completedSession("s2", "2026-04-17", "chest_barbell_bench_press", "Жим штанги лёжа", MuscleGroup.CHEST, missedSets),
            completedSession("s1", "2026-04-13", "chest_barbell_bench_press", "Жим штанги лёжа", MuscleGroup.CHEST, missedSets),
        )
        val threeSessions = listOf(
            completedSession("s3", "2026-04-17", "chest_barbell_bench_press", "Жим штанги лёжа", MuscleGroup.CHEST, missedSets),
            completedSession("s2", "2026-04-13", "chest_barbell_bench_press", "Жим штанги лёжа", MuscleGroup.CHEST, missedSets),
            completedSession("s1", "2026-04-09", "chest_barbell_bench_press", "Жим штанги лёжа", MuscleGroup.CHEST, missedSets),
        )

        val holdRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            snapshot = baseSnapshot(twoSessions),
            now = now,
        )
        val deloadRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            snapshot = baseSnapshot(threeSessions),
            now = now,
        )

        assertEquals(ProgressionActionType.HOLD_CONSOLIDATE, holdRec.actionType)
        assertEquals(100.0, holdRec.recommendedWeightKg, 0.001)
        assertEquals(ProgressionActionType.DELOAD_REDUCE, deloadRec.actionType)
        assertTrue(deloadRec.recommendedWeightKg in 90.0..95.0)
    }

    @Test
    fun `break over 14 days resets working weight to 85 to 90 percent`() {
        val now = LocalDate.of(2026, 4, 25)
        val oldSession = completedSession(
            id = "old",
            date = "2026-04-01", // 24 days ago
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = List(3) { ExerciseSet(it + 1, weightKg = 100.0, reps = 10, completed = true) },
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            snapshot = baseSnapshot(listOf(oldSession)),
            now = now,
        )

        assertEquals(ProgressionActionType.DELOAD_REDUCE, rec.actionType)
        assertEquals(87.5, rec.recommendedWeightKg, 0.001)
        assertEquals(8, rec.recommendedReps)
        assertTrue(rec.rationaleRu.contains(">14 дн"))
    }

    @Test
    fun `warmup sets are excluded from double progression and Epley 1RM rejects reps above 10`() {
        val now = LocalDate.of(2026, 4, 20)
        val sessionWithWarmups = completedSession(
            id = "sw",
            date = "2026-04-17",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = listOf(
                ExerciseSet(1, weightKg = 40.0, reps = 12, completed = true, setType = SetType.WARMUP),
                ExerciseSet(2, weightKg = 60.0, reps = 5, completed = true, setType = SetType.WARMUP),
                ExerciseSet(3, weightKg = 80.0, reps = 10, completed = true, setType = SetType.WORKING),
                ExerciseSet(4, weightKg = 80.0, reps = 10, completed = true, setType = SetType.WORKING),
                ExerciseSet(5, weightKg = 80.0, reps = 10, completed = true, setType = SetType.WORKING),
            ),
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10, sets = 3),
            compoundStepKg = 2.5,
            snapshot = baseSnapshot(listOf(sessionWithWarmups)),
            now = now,
        )

        // Warmup 60x5 must NOT block progression when working sets are all 80x10
        assertEquals(ProgressionActionType.INCREASE_WEIGHT, rec.actionType)
        assertEquals(82.5, rec.recommendedWeightKg, 0.001)

        // Epley 1RM formula caps reps at 10
        val highRepsResult = CoreMath.estimateEpley1RM(80.0, 15)
        assertTrue(highRepsResult is EpleyEstimateResult.OutOfRange)
        val validRepsResult = CoreMath.estimateEpley1RM(80.0, 10)
        assertTrue(validRepsResult is EpleyEstimateResult.Estimated)
    }

    @Test
    fun `timed and bodyweight-only exercises progress reps or seconds without adding kg`() {
        val now = LocalDate.of(2026, 4, 20)
        val plankTemplate = ProgramExerciseTemplate(
            exerciseId = "abs_plank",
            name = "Планка на локтях",
            targetMuscle = MuscleGroup.ABS,
            isBodyweight = true,
            sets = 3,
            reps = 45,
            repsMin = 30,
            repsMax = 60,
            isTimed = true,
            restSeconds = 45,
        )
        val plankSession = completedSession(
            id = "sp",
            date = "2026-04-17",
            exerciseId = "abs_plank",
            exerciseName = "Планка на локтях",
            muscle = MuscleGroup.ABS,
            sets = List(3) { ExerciseSet(it + 1, weightKg = 0.0, reps = 45, completed = true) },
        )
        val pushupTemplate = ProgramExerciseTemplate(
            exerciseId = "chest_push_ups",
            name = "Отжимания от пола",
            targetMuscle = MuscleGroup.CHEST,
            isBodyweight = true,
            sets = 3,
            reps = 12,
            repsMin = 10,
            repsMax = 15,
            restSeconds = 60,
        )
        val pushupSession = completedSession(
            id = "spu",
            date = "2026-04-17",
            exerciseId = "chest_push_ups",
            exerciseName = "Отжимания от пола",
            muscle = MuscleGroup.CHEST,
            sets = List(3) { ExerciseSet(it + 1, weightKg = 0.0, reps = 15, completed = true) },
        )

        val plankRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = plankTemplate,
            snapshot = baseSnapshot(listOf(plankSession)),
            now = now,
        )
        val pushupRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 1,
            exercise = pushupTemplate,
            snapshot = baseSnapshot(listOf(pushupSession)),
            now = now,
        )

        assertTrue(plankRec.isBodyweightOnly)
        assertEquals(0.0, plankRec.recommendedWeightKg, 0.001)
        assertEquals(50, plankRec.recommendedReps)
        assertTrue(plankRec.rationaleRu.contains("сек"))

        assertTrue(pushupRec.isBodyweightOnly)
        assertEquals(0.0, pushupRec.recommendedWeightKg, 0.001)
        assertEquals(ProgressionActionType.INCREASE_REPS, pushupRec.actionType)
    }

    @Test
    fun `deload week reduces sets and weight and missed weeks do not jump cycle week forward`() {
        val now = LocalDate.of(2026, 5, 10)
        val session = completedSession(
            id = "s1",
            date = "2026-04-10",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = List(4) { ExerciseSet(it + 1, weightKg = 100.0, reps = 8, completed = true) },
        )
        val deloadWeek = MesocycleWeekPrescription(
            weekNumber = 4,
            phase = com.formcore.core.model.MesocyclePhase.DELOAD,
            intensityMultiplier = 0.85,
            volumeMultiplier = 0.60,
            repShift = 0,
            restMultiplier = 0.9,
            targetRir = 3,
            isDeload = true,
            headlineRu = "Разгрузка",
            notesRu = "Восстановление",
            loadTier = WeekLoadTier.DELOAD,
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(sets = 4, reps = 8, repsMin = 8, repsMax = 10),
            weekPrescription = deloadWeek,
            snapshot = baseSnapshot(listOf(session)),
            now = now,
        )

        assertEquals(ProgressionActionType.DELOAD_REDUCE, rec.actionType)
        assertEquals(2, rec.recommendedSets)
        assertEquals(85.0, rec.recommendedWeightKg, 0.001)

        // Program created 30 days ago with only 1 completed session out of 3/week must stay on week 1
        val program = WorkoutProgram(
            id = "prog_1",
            name = "Тест программа",
            description = "Тест",
            goal = "Набор мышечной массы",
            daysPerWeek = 3,
            createdAt = "2026-04-06",
            status = ProgramStatus.ACTIVE,
            workouts = listOf(
                ProgramWorkoutDay(
                    id = "d1",
                    dayName = "День 1",
                    targetMuscleGroups = listOf(MuscleGroup.CHEST),
                    estimatedDuration = 45,
                    exercises = listOf(benchTemplate()),
                ),
            ),
        )
        val plan = ProgramEnginePlan(
            programId = "prog_1",
            programType = ProgramType.HYPERTROPHY,
            periodization = PeriodizationConfig(
                type = PeriodizationType.LINEAR,
                cycleWeeks = 4,
                deloadEveryWeeks = 4,
                currentWeek = 1,
                startDateIso = "2026-04-06",
            ),
            progression = ProgressionConfig(),
            scheduledWeekdays = listOf(1, 3, 5),
        )
        val cycleState = ProgramPeriodizationEngine.evaluateCycleState(
            program = program,
            plan = plan,
            sessions = listOf(session),
            today = now,
        )

        assertEquals(1, cycleState.suggestedNextWeek)
    }

    @Test
    fun `wave percent strategy bumps weight by stepKg at rep ceiling even when week intensityMultiplier is at or below 1_0`() {
        val now = LocalDate.of(2026, 4, 20)
        val session = completedSession(
            id = "swave",
            date = "2026-04-17",
            exerciseId = "chest_barbell_bench_press",
            exerciseName = "Жим штанги лёжа",
            muscle = MuscleGroup.CHEST,
            sets = List(3) {
                ExerciseSet(
                    setNumber = it + 1,
                    weightKg = 80.0,
                    reps = 10,
                    rir = 2,
                    completed = true,
                    setType = SetType.WORKING,
                )
            },
        )
        val moderateWaveWeek = MesocycleWeekPrescription(
            weekNumber = 1,
            phase = com.formcore.core.model.MesocyclePhase.ACCUMULATION,
            intensityMultiplier = 1.0,
            volumeMultiplier = 1.0,
            repShift = 0,
            restMultiplier = 1.0,
            targetRir = 2,
            isDeload = false,
            headlineRu = "Волна 1",
            notesRu = "Накопление",
            loadTier = WeekLoadTier.MEDIUM,
        )

        val rec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = benchTemplate(reps = 8, repsMin = 8, repsMax = 10),
            progression = ProgressionConfig(strategy = ProgressionStrategy.WAVE_PERCENT),
            weekPrescription = moderateWaveWeek,
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = baseSnapshot(listOf(session)),
            now = now,
        )

        assertEquals(ProgressionActionType.INCREASE_WEIGHT, rec.actionType)
        assertEquals(82.5, rec.recommendedWeightKg, 0.001)
        assertEquals(8, rec.recommendedReps)
    }
}
