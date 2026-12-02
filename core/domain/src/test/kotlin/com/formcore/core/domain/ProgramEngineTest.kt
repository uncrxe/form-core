package com.formcore.core.domain

import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MesocyclePhase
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
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProgramEngineTest {

    private fun sampleBenchProgram(): WorkoutProgram = WorkoutProgram(
        id = "prog_test_1",
        name = "Силовой тест",
        description = "Тест",
        goal = "Развитие мышц",
        daysPerWeek = 3,
        createdAt = "2026-04-06", // Monday
        status = ProgramStatus.ACTIVE,
        workouts = listOf(
            ProgramWorkoutDay(
                id = "day_1",
                dayName = "День 1: Жим и Тяга",
                targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                estimatedDuration = 60,
                exercises = listOf(
                    ProgramExerciseTemplate(
                        exerciseId = "barbell_bench_press_flat",
                        name = "Жим штанги лежа",
                        targetMuscle = MuscleGroup.CHEST,
                        isBodyweight = false,
                        requiredEquipment = EquipmentCategory.BARBELL,
                        sets = 4,
                        reps = 10,
                        repsMin = 8,
                        repsMax = 10,
                        targetWeight = 80.0,
                        restSeconds = 90,
                    ),
                    ProgramExerciseTemplate(
                        exerciseId = "pushups_standard",
                        name = "Отжимания от пола",
                        targetMuscle = MuscleGroup.CHEST,
                        isBodyweight = true,
                        requiredEquipment = EquipmentCategory.BODYWEIGHT,
                        sets = 3,
                        reps = 15,
                        repsMin = 12,
                        repsMax = 15,
                        targetWeight = 0.0,
                        restSeconds = 60,
                    ),
                    ProgramExerciseTemplate(
                        exerciseId = "pullups_wide",
                        name = "Подтягивания широким хватом",
                        targetMuscle = MuscleGroup.LATS,
                        isBodyweight = true,
                        requiredEquipment = EquipmentCategory.PULLUP_BAR,
                        sets = 3,
                        reps = 10,
                        repsMin = 6,
                        repsMax = 10,
                        targetWeight = 5.0,
                        restSeconds = 90,
                    ),
                ),
            ),
        ),
    )

    @Test
    fun periodizationEngine_computesBlockAndDeloadWeeksCorrectly() {
        val plan = ProgramEnginePlan(
            programId = "prog_test_1",
            programType = ProgramType.STRENGTH,
            periodization = PeriodizationConfig(
                type = PeriodizationType.BLOCK,
                cycleWeeks = 6,
                deloadEveryWeeks = 4,
                currentWeek = 1,
            ),
        )
        val weeks = ProgramPeriodizationEngine.computeMesocycleWeeks(plan)
        assertEquals(6, weeks.size)
        assertEquals(MesocyclePhase.ACCUMULATION, weeks[0].phase)
        assertEquals(MesocyclePhase.DELOAD, weeks[3].phase)
        assertTrue(weeks[3].isDeload)
        assertEquals(0.60, weeks[3].volumeMultiplier, 0.01)
        assertEquals(0.85, weeks[3].intensityMultiplier, 0.01)
        assertEquals(MesocyclePhase.DELOAD, weeks[5].phase)
    }

    @Test
    fun periodizationEngine_adaptsProgramTypes_andAppliesDeloadWithoutAddingBodyweightKg() {
        val base = sampleBenchProgram()
        val strengthDays = ProgramPeriodizationEngine.adaptDaysToProgramType(
            days = base.workouts,
            programType = ProgramType.STRENGTH,
        )
        val benchStrength = strengthDays.first().exercises.first()
        val pushupsStrength = strengthDays.first().exercises[1]
        assertTrue(benchStrength.repsMax!! <= 6)
        assertTrue(benchStrength.restSeconds >= 120)
        assertEquals(0.0, pushupsStrength.targetWeight, 0.001)

        val plan = ProgramEnginePlan(
            programId = base.id,
            programType = ProgramType.HYPERTROPHY,
            periodization = PeriodizationConfig(
                type = PeriodizationType.LINEAR,
                cycleWeeks = 4,
                deloadEveryWeeks = 4,
                currentWeek = 4,
            ),
        )
        val deloadDays = ProgramPeriodizationEngine.applyWeekPeriodizationToDays(
            days = base.workouts,
            plan = plan,
            weekNumber = 4,
            equipmentList = DEFAULT_EQUIPMENT_LIST,
        )
        val deloadBench = deloadDays.first().exercises[0]
        val deloadPushups = deloadDays.first().exercises[1]
        assertTrue(deloadBench.sets < base.workouts.first().exercises[0].sets)
        assertTrue(deloadBench.targetWeight < 80.0)
        assertEquals(0.0, deloadPushups.targetWeight, 0.001)
    }

    @Test
    fun progressionEngine_doubleProgression_incrementsWeightWhenRepCeilingReached() {
        val program = sampleBenchProgram()
        val plan = ProgramEnginePlan(
            programId = program.id,
            programType = ProgramType.HYPERTROPHY,
            progression = ProgressionConfig(
                strategy = ProgressionStrategy.DOUBLE_PROGRESSION,
                defaultWeightStepKg = 2.5,
                targetRirMin = 1,
                targetRirMax = 3,
            ),
        )
        val completedSession = WorkoutSession(
            id = "sess_1",
            programId = program.id,
            name = "День 1",
            date = "2026-04-10",
            startTime = "18:00",
            durationMinutes = 55,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лежа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = List(4) { idx ->
                        ExerciseSet(
                            setNumber = idx + 1,
                            weightKg = 80.0,
                            reps = 10,
                            completed = true,
                            rir = 2,
                            setType = SetType.WORKING,
                        )
                    },
                ),
                WorkoutExercise(
                    id = "ex_2",
                    exerciseId = "pushups_standard",
                    name = "Отжимания от пола",
                    targetMuscle = MuscleGroup.CHEST,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.BODYWEIGHT,
                    sets = List(3) { idx ->
                        ExerciseSet(
                            setNumber = idx + 1,
                            weightKg = 0.0,
                            reps = 15,
                            completed = true,
                            rir = 2,
                            setType = SetType.WORKING,
                        )
                    },
                ),
                WorkoutExercise(
                    id = "ex_3",
                    exerciseId = "pullups_wide",
                    name = "Подтягивания широким хватом",
                    targetMuscle = MuscleGroup.LATS,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.PULLUP_BAR,
                    sets = List(3) { idx ->
                        ExerciseSet(
                            setNumber = idx + 1,
                            weightKg = 5.0,
                            reps = 10,
                            completed = true,
                            rir = 2,
                            setType = SetType.WORKING,
                        )
                    },
                ),
            ),
        )

        val snapshot = StartingWeightSnapshot(
            profile = UserProfile(name = "Test", age = 28, weightKg = 80.0),
            equipmentList = listOf(
                EquipmentItem(
                    id = EquipmentCategory.BARBELL,
                    name = "Штанга",
                    categoryName = "Штанги",
                    iconName = "barbell",
                    selected = true,
                    minWeightKg = 20.0,
                    maxWeightKg = 250.0,
                    weightStepKg = 2.5,
                ),
            ),
            sessions = listOf(completedSession),
        )

        val dayPlan = ProgramProgressionEngine.computeProgramProgressionPlan(
            program = program,
            plan = plan,
            snapshot = snapshot,
            targetWeekNumber = 1,
            now = LocalDate.of(2026, 4, 12),
        ).first()

        // Bench hit 10/10 reps across 4 sets -> bumps +2.5kg to 82.5kg and resets reps to 8
        val benchRec = dayPlan.recommendations[0]
        assertEquals(ProgressionActionType.INCREASE_WEIGHT, benchRec.actionType)
        assertEquals(82.5, benchRec.recommendedWeightKg, 0.01)
        assertEquals(8, benchRec.recommendedReps)

        // Pushups are bodyweight-only -> never adds kg, increases reps
        val pushupsRec = dayPlan.recommendations[1]
        assertTrue(pushupsRec.isBodyweightOnly)
        assertEquals(0.0, pushupsRec.recommendedWeightKg, 0.001)
        assertEquals(ProgressionActionType.INCREASE_REPS, pushupsRec.actionType)
        assertTrue(pushupsRec.recommendedReps > 15)

        // Pullups are weighted bodyweight -> calculates 40kg eq + 7.5kg added = 47.5kg effective load
        val pullupsRec = dayPlan.recommendations[2]
        assertFalse(pullupsRec.isBodyweightOnly)
        assertTrue(pullupsRec.isBodyweight)
        assertEquals(ProgressionActionType.INCREASE_ADDED_WEIGHT, pullupsRec.actionType)
        assertEquals(7.5, pullupsRec.recommendedWeightKg, 0.01)
        assertEquals(47.5, pullupsRec.effectiveTotalLoadKg, 0.01)
    }

    @Test
    fun progressionEngine_holdsWeightWhenSafetyGuardDetectsMusclePain() {
        val program = sampleBenchProgram()
        val plan = ProgramEnginePlan(
            programId = program.id,
            programType = ProgramType.STRENGTH,
            progression = ProgressionConfig(
                strategy = ProgressionStrategy.LINEAR_WEIGHT,
                defaultWeightStepKg = 2.5,
            ),
        )
        val completedSession = WorkoutSession(
            id = "sess_pain",
            programId = program.id,
            name = "День 1",
            date = "2026-04-10",
            startTime = "18:00",
            durationMinutes = 50,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лежа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = List(4) { idx ->
                        ExerciseSet(
                            setNumber = idx + 1,
                            weightKg = 80.0,
                            reps = 10,
                            completed = true,
                            rir = 2,
                            setType = SetType.WORKING,
                        )
                    },
                ),
            ),
        )
        val snapshot = StartingWeightSnapshot(
            profile = UserProfile(name = "Test", age = 28, weightKg = 80.0),
            checkins = listOf(
                WellbeingCheckin(
                    id = "chk_1",
                    date = "2026-04-11",
                    painByMuscle = mapOf(MuscleGroup.CHEST to 4),
                    createdAt = 1L,
                ),
            ),
            sessions = listOf(completedSession),
        )

        val dayPlan = ProgramProgressionEngine.computeProgramProgressionPlan(
            program = program,
            plan = plan,
            snapshot = snapshot,
            now = LocalDate.of(2026, 4, 12),
        ).first()

        val benchRec = dayPlan.recommendations[0]
        assertTrue(benchRec.safetyBlocked)
        assertEquals(ProgressionActionType.SAFETY_HOLD, benchRec.actionType)
        assertEquals(80.0, benchRec.recommendedWeightKg, 0.01)
    }

    @Test
    fun adherenceEngine_tracksCompletedMissedAndStreaks() {
        // Program created Mon 2026-04-06, scheduled Mon(0), Wed(2), Fri(4)
        // Inspect on Mon 2026-04-13:
        // Scheduled slots: 04-06 (Mon), 04-08 (Wed), 04-10 (Fri), 04-13 (Mon = today)
        // Completed on 04-06 and 04-10; 04-08 missed; 04-13 marked SKIPPED -> missed!
        val program = sampleBenchProgram().copy(createdAt = "2026-04-06")
        val plan = ProgramEnginePlan(
            programId = program.id,
            scheduledWeekdays = listOf(0, 2, 4),
            periodization = PeriodizationConfig(startDateIso = "2026-04-06", cycleWeeks = 6, currentWeek = 2),
        )
        val sessions = listOf(
            WorkoutSession(
                id = "s1",
                programId = program.id,
                name = "День 1",
                date = "2026-04-06",
                startTime = "18:00",
                durationMinutes = 50,
                totalVolumeKg = 2400.0,
                status = WorkoutSessionStatus.COMPLETED,
            ),
            WorkoutSession(
                id = "s2",
                programId = program.id,
                name = "День 1",
                date = "2026-04-10",
                startTime = "18:00",
                durationMinutes = 55,
                totalVolumeKg = 2600.0,
                status = WorkoutSessionStatus.COMPLETED,
            ),
        )
        val customDays = mapOf("2026-04-13" to CalendarDayStatus.SKIPPED)

        val report = ProgramAdherenceEngine.computeProgramAdherence(
            program = program,
            plan = plan,
            sessions = sessions,
            customDayStatuses = customDays,
            today = LocalDate.of(2026, 4, 13),
        )

        assertEquals(4, report.scheduledCount)
        assertEquals(2, report.completedScheduledCount)
        assertEquals(2, report.missedCount)
        assertEquals(50, report.adherencePercent)
        assertEquals(listOf("2026-04-13", "2026-04-08"), report.missedSlots.map { it.dateIso })
        assertEquals(1, report.bestStreakWorkouts)
        assertEquals(5000.0, report.liveStats.totalVolumeKg, 0.01)
    }

    @Test
    fun localGenerator_respectsEquipmentRestrictionsAndExperience() {
        val snapshot = StartingWeightSnapshot(
            profile = UserProfile(name = "Alex", age = 26, weightKg = 78.0),
            userParameters = UserFitnessParameters(
                goal = "Сила и базовые показатели",
                level = "Новичок",
                location = "Дома",
                daysPerWeek = 3,
                durationMinutes = 45,
            ),
        )
        val generated = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Сила и базовые показатели",
                daysPerWeek = 3,
                duration = 45,
                experience = "Новичок",
                location = "Дома",
                preferredDays = listOf("Пн", "Ср", "Пт"),
            ),
            availableEquipmentIds = listOf("bodyweight", "dumbbells_adjustable"),
            snapshot = snapshot,
            now = LocalDate.of(2026, 4, 12),
        )
        assertEquals(3, generated.workouts.size)
        val allReqEquipment = generated.workouts.flatMap { it.exercises }.mapNotNull { it.requiredEquipment }
        assertTrue(allReqEquipment.none { it == EquipmentCategory.BARBELL || it == EquipmentCategory.GYM_MACHINES })
    }
}
