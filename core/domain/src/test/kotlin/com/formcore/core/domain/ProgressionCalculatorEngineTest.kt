package com.formcore.core.domain

import com.formcore.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressionCalculatorEngineTest {

    @Test
    fun `estimate1Rm reuses Epley for 1 to 10 reps and evaluates Brzycki above 10`() {
        val epleyExpected = (CoreMath.estimateEpley1RM(90.0, 5) as EpleyEstimateResult.Estimated).valueKg
        assertEquals(epleyExpected, ProgressionCalculatorEngine.estimate1Rm(90.0, 5), 0.01)

        val highRepEst = ProgressionCalculatorEngine.estimate1Rm(60.0, 12)
        assertTrue(highRepEst > 75.0 && highRepEst < 95.0)

        val explicitEval = ProgressionCalculatorEngine.evaluate1RmDetails(90.0, 5, explicit1RmKg = 140.0)
        assertFalse(explicitEval.isEstimated)
        assertEquals(140.0, explicitEval.effective1RmKg, 0.01)

        val autoEval = ProgressionCalculatorEngine.evaluate1RmDetails(90.0, 5, explicit1RmKg = null)
        assertTrue(autoEval.isEstimated)
        assertEquals(epleyExpected, autoEval.effective1RmKg, 0.01)
    }

    @Test
    fun `quantize rounds to available equipment step`() {
        assertEquals(90.0, ProgressionCalculatorEngine.quantize(91.2, 2.5), 0.01)
        assertEquals(92.5, ProgressionCalculatorEngine.quantize(91.3, 2.5), 0.01)
        assertEquals(90.0, ProgressionCalculatorEngine.quantize(88.9, 2.5), 0.01)
        assertEquals(31.25, ProgressionCalculatorEngine.quantize(31.1, 1.25), 0.01)
        assertEquals(105.0, ProgressionCalculatorEngine.quantize(103.0, 5.0), 0.01)
    }

    @Test
    fun `rpe and percent of 1RM lookup are consistent`() {
        val pct5At10 = ProgressionCalculatorEngine.lookupPercentOf1Rm(reps = 5, rpe = 10.0)
        val pct5At8 = ProgressionCalculatorEngine.lookupPercentOf1Rm(reps = 5, rpe = 8.0)
        assertTrue(pct5At10 > pct5At8)
        assertEquals(8.0, ProgressionCalculatorEngine.estimateRpeFromPercent(5, pct5At8), 0.5)
    }

    @Test
    fun `prompt test scenario bench 90kg 5x5 1rm 140kg goal 160kg 16 weeks accessory 4x12`() {
        val input = CalculatorInput(
            mode = CalculatorMode.POWERLIFTING,
            exerciseName = "Жим штанги лёжа",
            primaryExerciseId = "barbell_bench_press_flat",
            primaryMuscle = MuscleGroup.CHEST,
            workingWeightKg = 90.0,
            workingSets = 5,
            workingReps = 5,
            current1RmKg = 140.0,
            targetGoalWeightKg = 160.0,
            durationWeeks = 16,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            workoutsPerWeek = 3,
            weightStepKg = 2.5,
            periodizationType = PeriodizationType.LINEAR,
            extraExercises = listOf(
                CalculatorExerciseInput(
                    id = "dumbbell_bench_press_flat",
                    name = "Жим гантелей лёжа",
                    primaryMuscle = MuscleGroup.CHEST,
                    role = CalculatorExerciseRole.ACCESSORY,
                    workingWeightKg = 28.0,
                    sets = 4,
                    reps = 12,
                ),
            ),
        )

        val result = ProgressionCalculatorEngine.calculate(input)

        // 1. Discrepancy warning (90kg x 5 implies ~105kg 1RM vs explicit 140kg) + accessory volume warning (4x12 = 48 reps)
        assertTrue(result.warnings.any { it.contains("Несоответствие рабочего веса и 1ПМ") })
        assertTrue(result.warnings.any { it.contains("Большой объём подсобки") })

        // 2. Honest feasibility check (+20kg for intermediate bench in 16 weeks at 3x/wk is unlikely/ambitious)
        assertTrue(result.feasibility.status != FeasibilityStatus.REALISTIC)
        assertTrue(result.feasibility.achievableEstimateKg < 160.0)
        assertTrue(result.feasibility.achievableEstimateKg > 140.0)
        assertTrue(result.feasibility.disclaimer.isNotBlank())

        // 3. 16 weeks with deloads, pre-peak taper, checkpoint final test, and accessory set capping
        assertEquals(16, result.weeklyPlan.size)
        assertTrue(result.weeklyPlan.any { it.isDeload })
        assertTrue(result.weeklyPlan[14].phaseTitle.contains("Подводка"))
        assertTrue(result.weeklyPlan.last().isCheckpoint)
        assertEquals(1, result.weeklyPlan.last().reps)

        // Accessory volume must be capped below user's 4 sets in heavy/taper weeks and 0 on checkpoint
        val taperAccessories = result.weeklyPlan[14].exercisePrescriptions.filter { it.role == CalculatorExerciseRole.ACCESSORY }
        assertTrue(taperAccessories.all { it.sets <= ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_TAPER })
        val checkpointAccessories = result.weeklyPlan.last().exercisePrescriptions.filter { it.role == CalculatorExerciseRole.ACCESSORY }
        assertTrue(checkpointAccessories.isEmpty())

        // Quantized weights to 2.5 kg step
        assertTrue(result.weeklyPlan.all { row -> ((row.targetWeightKg / 2.5) % 1.0) < 0.001 || (1.0 - ((row.targetWeightKg / 2.5) % 1.0)) < 0.001 })
        assertTrue(result.summaryPlainText.contains("Жим штанги лёжа"))
    }

    @Test
    fun `auto periodization selects linear for short beginner and undulating for intermediate long cycle`() {
        val beginnerShort = CalculatorInput(
            mode = CalculatorMode.POWERLIFTING,
            exerciseName = "Приседания со штангой",
            workingWeightKg = 80.0,
            workingSets = 4,
            workingReps = 5,
            current1RmKg = 100.0,
            targetGoalWeightKg = 107.5,
            durationWeeks = 8,
            experienceLevel = ExperienceLevel.BEGINNER,
            workoutsPerWeek = 3,
            periodizationType = PeriodizationType.AUTO,
        )
        val resBeg = ProgressionCalculatorEngine.calculate(beginnerShort)
        assertEquals(PeriodizationType.LINEAR, resBeg.resolvedPeriodization)
        assertEquals(FeasibilityStatus.REALISTIC, resBeg.feasibility.status)

        val resBegAmbitious = ProgressionCalculatorEngine.calculate(
            beginnerShort.copy(targetGoalWeightKg = 112.5),
        )
        assertEquals(FeasibilityStatus.AMBITIOUS, resBegAmbitious.feasibility.status)

        val interLong = beginnerShort.copy(
            durationWeeks = 12,
            targetGoalWeightKg = 110.0,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
        )
        val resInt = ProgressionCalculatorEngine.calculate(interLong)
        assertEquals(PeriodizationType.UNDULATING, resInt.resolvedPeriodization)
        assertTrue(resInt.weeklyPlan.any { it.phaseTitle.contains("Тяжёлая") })
        assertTrue(resInt.weeklyPlan.any { it.phaseTitle.contains("Лёгкая") })
    }

    @Test
    fun `validation warns on high-rep 1RM estimate and non-progressive goal`() {
        val input = CalculatorInput(
            mode = CalculatorMode.POWERLIFTING,
            exerciseName = "Жим штанги лёжа",
            workingWeightKg = 60.0,
            workingSets = 3,
            workingReps = 15,
            current1RmKg = null,
            targetGoalWeightKg = 75.0,
            durationWeeks = 8,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            workoutsPerWeek = 3,
        )
        val result = ProgressionCalculatorEngine.calculate(input)
        assertNotNull(result.oneRmEvaluation)
        assertTrue(result.oneRmEvaluation!!.isEstimated)
        assertTrue(result.warnings.any { it.contains(">10 повт") })
        assertTrue(result.warnings.any { it.contains("не превышает текущий 1ПМ") })
    }

    @Test
    fun `bodybuilding mode executes double progression volume growth and deloads`() {
        val input = CalculatorInput(
            mode = CalculatorMode.BODYBUILDING,
            exerciseName = "Жим гантелей лёжа",
            primaryExerciseId = "dumbbell_bench_press_flat",
            primaryMuscle = MuscleGroup.CHEST,
            secondaryMuscles = listOf(MuscleGroup.TRICEPS, MuscleGroup.FRONT_DELTS),
            workingWeightKg = 30.0,
            workingSets = 3,
            workingReps = 8,
            repRangeMin = 8,
            repRangeMax = 10,
            targetGoalWeightKg = 35.0,
            durationWeeks = 10,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            workoutsPerWeek = 4,
            muscleGroupFrequencyPerWeek = 2,
            weightStepKg = 2.5,
            periodizationType = PeriodizationType.DOUBLE_PROGRESSION,
        )

        val result = ProgressionCalculatorEngine.calculate(input)
        assertEquals(10, result.weeklyPlan.size)
        assertEquals(PeriodizationType.DOUBLE_PROGRESSION, result.resolvedPeriodization)

        // Week 1 starts at 30kg x 8
        assertEquals(30.0, result.weeklyPlan[0].targetWeightKg, 0.01)
        assertEquals(8, result.weeklyPlan[0].reps)

        // Double progression increases reps (8 -> 9 -> 10) then bumps weight to 32.5 and resets reps to 8
        val nonDeloadWeeks = result.weeklyPlan.filter { !it.isDeload }
        assertTrue(nonDeloadWeeks.any { it.reps == 10 })
        assertTrue(nonDeloadWeeks.any { it.targetWeightKg >= 32.5 })

        // Muscle volume entries populated with primary and secondary muscles
        val wk1Muscles = result.weeklyPlan[0].muscleGroupVolumes
        assertTrue(wk1Muscles.any { it.muscle == MuscleGroup.CHEST })
        assertTrue(wk1Muscles.any { it.muscle == MuscleGroup.TRICEPS })

        // Deload drops sets & sets RIR to 4
        val deloadRow = result.weeklyPlan.firstOrNull { it.isDeload }
        assertNotNull(deloadRow)
        assertEquals(ProgressionCalculatorConfig.Bodybuilding.DELOAD_RIR, deloadRow!!.targetRir)
        assertTrue(deloadRow.sets < result.weeklyPlan[2].sets)
    }

    @Test
    fun `suggested accessories exist in UnifiedExerciseCatalog`() {
        val catalogIds = UnifiedExerciseCatalog.getUnifiedCatalog().map { it.id }.toSet()
        val benchAccessories = ProgressionCalculatorEngine.suggestAccessoryExercises(
            primaryName = "Жим штанги лёжа",
            primaryMuscle = MuscleGroup.CHEST,
            workingWeightKg = 90.0,
            stepKg = 2.5,
        )
        assertTrue(benchAccessories.isNotEmpty())
        assertTrue(benchAccessories.all { it.id in catalogIds })
    }

    @Test
    fun `engine is strictly deterministic across all weekly rows`() {
        val input = CalculatorInput(
            mode = CalculatorMode.POWERLIFTING,
            exerciseName = "Приседания",
            workingWeightKg = 100.0,
            workingSets = 4,
            workingReps = 6,
            current1RmKg = 150.0,
            targetGoalWeightKg = 165.0,
            durationWeeks = 12,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            workoutsPerWeek = 3,
            weightStepKg = 2.5,
        )

        val res1 = ProgressionCalculatorEngine.calculate(input)
        val res2 = ProgressionCalculatorEngine.calculate(input)

        assertEquals(res1, res2)
    }

    @Test
    fun `validateAndNormalizeWeightStep rejects invalid values and normalizes awkward in-range steps`() {
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(0.0) is WeightStepValidation.Invalid)
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(-2.5) is WeightStepValidation.Invalid)
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(Double.NaN) is WeightStepValidation.Invalid)
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(Double.POSITIVE_INFINITY) is WeightStepValidation.Invalid)
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(Double.NEGATIVE_INFINITY) is WeightStepValidation.Invalid)
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(0.05) is WeightStepValidation.Invalid)
        assertTrue(ProgressionCalculatorEngine.validateAndNormalizeWeightStep(25.0) is WeightStepValidation.Invalid)

        val valid = ProgressionCalculatorEngine.validateAndNormalizeWeightStep(1.25)
        assertTrue(valid is WeightStepValidation.Valid)
        assertEquals(1.25, valid.normalizedStepKg!!, 0.0001)

        val normalized03 = ProgressionCalculatorEngine.validateAndNormalizeWeightStep(0.3)
        assertTrue(normalized03 is WeightStepValidation.Normalized)
        assertEquals(0.25, normalized03.normalizedStepKg!!, 0.0001)

        val normalized17 = ProgressionCalculatorEngine.validateAndNormalizeWeightStep(1.7)
        assertTrue(normalized17 is WeightStepValidation.Normalized)
        assertEquals(1.75, normalized17.normalizedStepKg!!, 0.0001)
    }

    @Test
    fun `calculateResult fails with clear error on invalid weightStepKg and never silently falls back`() {
        val base = CalculatorInput(
            mode = CalculatorMode.POWERLIFTING,
            exerciseName = "Жим штанги лёжа",
            workingWeightKg = 80.0,
            workingSets = 4,
            workingReps = 5,
            targetGoalWeightKg = 95.0,
            durationWeeks = 8,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            workoutsPerWeek = 3,
            weightStepKg = 2.5,
        )

        listOf(0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, 0.1, 50.0).forEach { badStep ->
            val res = ProgressionCalculatorEngine.calculateResult(base.copy(weightStepKg = badStep))
            assertTrue("Expected failure for weightStepKg=$badStep", res.isFailure)
        }

        val awkwardRes = ProgressionCalculatorEngine.calculateResult(base.copy(weightStepKg = 0.3))
        assertTrue(awkwardRes.isSuccess)
        val plan = awkwardRes.getOrThrow()
        assertTrue(plan.warnings.any { it.contains("нормализован") && it.contains("0.25") })
        assertTrue(plan.weeklyPlan.all { row -> row.targetWeightKg.isFinite() })
    }

    @Test
    fun `multi-week bodybuilding accumulation with small fractional step avoids Double drift`() {
        val input = CalculatorInput(
            mode = CalculatorMode.BODYBUILDING,
            exerciseName = "Сгибания с гантелями",
            primaryMuscle = MuscleGroup.BICEPS,
            workingWeightKg = 10.0,
            workingSets = 3,
            workingReps = 8,
            repRangeMin = 8,
            repRangeMax = 9,
            targetGoalWeightKg = 14.0,
            durationWeeks = 24,
            experienceLevel = ExperienceLevel.INTERMEDIATE,
            workoutsPerWeek = 4,
            muscleGroupFrequencyPerWeek = 2,
            weightStepKg = 0.25,
            includeAutoAccessories = false,
        )

        val result = ProgressionCalculatorEngine.calculateResult(input).getOrThrow()
        assertEquals(24, result.weeklyPlan.size)
        result.weeklyPlan.forEach { row ->
            assertTrue(row.targetWeightKg.isFinite())
            val ticks = row.targetWeightKg / 0.25
            assertEquals(ticks, kotlin.math.round(ticks), 1e-9)
        }
        assertEquals("0", ProgressionCalculatorEngine.formatKg(Double.NaN))
        assertEquals("31.25", ProgressionCalculatorEngine.formatKg(31.25))
        assertEquals("90", ProgressionCalculatorEngine.formatKg(90.0))
    }

    @Test
    fun `buildSeedFromHistory returns empty exercise list when user has no completed weighted workouts`() {
        val emptySeed = ProgressionCalculatorEngine.buildSeedFromHistory(
            workoutSessions = emptyList(),
            userProfile = com.formcore.core.model.UserProfile(experienceLevel = "Новичок"),
            userParameters = com.formcore.core.model.UserFitnessParameters(daysPerWeek = 4),
            settings = com.formcore.core.model.AppSettings(compoundWeightStepKg = 1.25),
        )
        assertFalse(emptySeed.hasWorkoutHistory)
        assertTrue(emptySeed.exercises.isEmpty())
        assertEquals(ExperienceLevel.BEGINNER, emptySeed.experienceLevel)
        assertEquals(4, emptySeed.workoutsPerWeek)
        assertEquals(1.25, emptySeed.weightStepKg, 0.001)
    }

    @Test
    fun `buildSeedFromHistory seeds latest completed weighted exercise from user history`() {
        val olderSession = com.formcore.core.model.WorkoutSession(
            id = "old",
            name = "Old",
            date = "2026-10-01",
            startTime = "18:00",
            durationMinutes = 40,
            status = com.formcore.core.model.WorkoutSessionStatus.COMPLETED,
            occurredAtEpochMs = 1_000L,
            exercises = listOf(
                com.formcore.core.model.WorkoutExercise(
                    id = "w1",
                    exerciseId = "barbell_squat",
                    name = "Приседания со штангой",
                    targetMuscle = MuscleGroup.QUADS,
                    sets = listOf(
                        com.formcore.core.model.ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 5, completed = true),
                    ),
                ),
            ),
        )
        val newerSession = com.formcore.core.model.WorkoutSession(
            id = "new",
            name = "New",
            date = "2026-11-10",
            startTime = "18:00",
            durationMinutes = 45,
            status = com.formcore.core.model.WorkoutSessionStatus.COMPLETED,
            occurredAtEpochMs = 2_000L,
            exercises = listOf(
                com.formcore.core.model.WorkoutExercise(
                    id = "w2",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(
                        com.formcore.core.model.ExerciseSet(setNumber = 1, weightKg = 40.0, reps = 8, completed = true, setType = com.formcore.core.model.SetType.WARMUP),
                        com.formcore.core.model.ExerciseSet(setNumber = 2, weightKg = 72.5, reps = 6, completed = true, setType = com.formcore.core.model.SetType.WORKING),
                        com.formcore.core.model.ExerciseSet(setNumber = 3, weightKg = 72.5, reps = 6, completed = true, setType = com.formcore.core.model.SetType.WORKING),
                    ),
                ),
            ),
        )

        val seed = ProgressionCalculatorEngine.buildSeedFromHistory(
            workoutSessions = listOf(olderSession, newerSession),
            userProfile = com.formcore.core.model.UserProfile(experienceLevel = "Продвинутый"),
            userParameters = com.formcore.core.model.UserFitnessParameters(daysPerWeek = 5),
            settings = com.formcore.core.model.AppSettings(compoundWeightStepKg = 2.5),
        )
        assertTrue(seed.hasWorkoutHistory)
        assertEquals(1, seed.exercises.size)
        val seeded = seed.exercises.first()
        assertEquals("Жим штанги лёжа", seeded.name)
        assertEquals(72.5, seeded.workingWeightKg, 0.001)
        assertEquals(2, seeded.sets)
        assertEquals(6, seeded.reps)
        assertEquals(ExperienceLevel.ADVANCED, seed.experienceLevel)
        assertEquals(5, seed.workoutsPerWeek)
        assertNotNull(seed.suggestedCurrent1RmKg)
    }
}
