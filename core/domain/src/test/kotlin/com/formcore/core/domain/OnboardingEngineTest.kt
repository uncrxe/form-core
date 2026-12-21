package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.ProgramType
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class OnboardingEngineTest {

    @Test
    fun `rawKey round-trips and display helpers resolve all onboarding enums`() {
        TrainingGoal.entries.forEach { goal ->
            assertEquals(goal, TrainingGoal.fromRawKey(goal.rawKey))
            assertEquals(goal, OnboardingEngine.resolveTrainingGoal(goal.rawKey))
            assertEquals(goal, OnboardingEngine.resolveTrainingGoal(OnboardingEngine.displayGoalRu(goal)))
        }
        TrainingExperience.entries.forEach { exp ->
            assertEquals(exp, TrainingExperience.fromRawKey(exp.rawKey))
            assertEquals(exp, OnboardingEngine.resolveTrainingExperience(exp.rawKey))
            assertEquals(exp, OnboardingEngine.resolveTrainingExperience(OnboardingEngine.displayExperienceRu(exp)))
        }
        TrainingLocation.entries.forEach { loc ->
            assertEquals(loc, TrainingLocation.fromRawKey(loc.rawKey))
            assertEquals(loc, OnboardingEngine.resolveTrainingLocation(loc.rawKey))
            assertEquals(loc, OnboardingEngine.resolveTrainingLocation(OnboardingEngine.displayLocationRu(loc)))
        }

        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.displayGoalRu(""))
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.displayExperienceRu(null))
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.displayLocationRu("   "))
        assertEquals("Своя цель", OnboardingEngine.displayGoalRu("Своя цель"))
    }

    @Test
    fun `equipmentForLocation strictly filters DEFAULT_EQUIPMENT_LIST and sanitizes incompatible choices`() {
        val defaultIds = DEFAULT_EQUIPMENT_LIST.map { it.id }.toSet()

        TrainingLocation.entries.forEach { location ->
            val items = OnboardingEngine.equipmentForLocation(location)
            assertTrue(items.isNotEmpty())
            assertTrue(items.all { it.id in defaultIds })
        }

        val outdoorIds = OnboardingEngine.equipmentForLocation(TrainingLocation.OUTDOOR).map { it.id }.toSet()
        assertFalse(EquipmentCategory.BARBELL in outdoorIds)
        assertFalse(EquipmentCategory.GYM_MACHINES in outdoorIds)
        assertTrue(EquipmentCategory.PULLUP_BAR in outdoorIds)

        val sanitized = OnboardingEngine.sanitizeEquipmentForLocation(
            selected = setOf(EquipmentCategory.BARBELL, EquipmentCategory.GYM_MACHINES, EquipmentCategory.PULLUP_BAR),
            location = TrainingLocation.OUTDOOR,
        )
        assertEquals(setOf(EquipmentCategory.PULLUP_BAR), sanitized)
    }

    @Test
    fun `toEquipmentItems leaves owned null when skipped and marks owned true or false when selected`() {
        val skippedDraft = OnboardingDraft(
            location = TrainingLocation.HOME,
            selectedEquipment = emptySet(),
            equipmentSelectionTouched = false,
        )
        val skippedItems = OnboardingEngine.toEquipmentItems(skippedDraft)
        assertEquals(DEFAULT_EQUIPMENT_LIST.size, skippedItems.size)
        assertTrue(skippedItems.all { !it.selected && it.owned == null })

        val selectedDraft = OnboardingDraft(
            location = TrainingLocation.HOME,
            selectedEquipment = setOf(EquipmentCategory.DUMBBELLS_ADJUSTABLE, EquipmentCategory.BODYWEIGHT),
            equipmentSelectionTouched = true,
        )
        val selectedItems = OnboardingEngine.toEquipmentItems(selectedDraft)
        val byId = selectedItems.associateBy { it.id }
        assertTrue(byId.getValue(EquipmentCategory.DUMBBELLS_ADJUSTABLE).selected)
        assertEquals(true, byId.getValue(EquipmentCategory.DUMBBELLS_ADJUSTABLE).owned)
        assertTrue(byId.getValue(EquipmentCategory.BODYWEIGHT).selected)
        assertEquals(true, byId.getValue(EquipmentCategory.BODYWEIGHT).owned)
        assertFalse(byId.getValue(EquipmentCategory.BARBELL).selected)
        assertEquals(false, byId.getValue(EquipmentCategory.BARBELL).owned)
    }

    @Test
    fun `canProceed and step navigation enforce mandatory vs optional steps`() {
        assertEquals(10, OnboardingEngine.totalSteps())
        assertEquals(OnboardingStepId.AGE, OnboardingEngine.nextStep(OnboardingStepId.EXPERIENCE))
        assertEquals(OnboardingStepId.WEIGHT, OnboardingEngine.nextStep(OnboardingStepId.AGE))
        assertEquals(OnboardingStepId.LOCATION, OnboardingEngine.nextStep(OnboardingStepId.WEIGHT))

        assertTrue(OnboardingEngine.canProceed(OnboardingStepId.WELCOME, OnboardingDraft()))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.GOAL, OnboardingDraft()))
        assertTrue(OnboardingEngine.canProceed(OnboardingStepId.GOAL, OnboardingDraft(goal = TrainingGoal.STRENGTH)))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.EXPERIENCE, OnboardingDraft()))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.AGE, OnboardingDraft()))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.AGE, OnboardingDraft(ageYears = 9)))
        assertTrue(OnboardingEngine.canProceed(OnboardingStepId.AGE, OnboardingDraft(ageYears = 10)))
        assertTrue(OnboardingEngine.canProceed(OnboardingStepId.AGE, OnboardingDraft(ageYears = 13)))
        assertTrue(OnboardingEngine.canProceed(OnboardingStepId.AGE, OnboardingDraft(ageYears = 18)))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.WEIGHT, OnboardingDraft()))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.WEIGHT, OnboardingDraft(weightKg = 34.0)))
        assertTrue(OnboardingEngine.canProceed(OnboardingStepId.WEIGHT, OnboardingDraft(weightKg = 70.0)))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.LOCATION, OnboardingDraft()))
        assertFalse(OnboardingEngine.canProceed(OnboardingStepId.EQUIPMENT, OnboardingDraft()))
        assertTrue(OnboardingEngine.isOptionalStep(OnboardingStepId.AGE))
        assertTrue(OnboardingEngine.isOptionalStep(OnboardingStepId.WEIGHT))
        assertTrue(OnboardingEngine.isOptionalStep(OnboardingStepId.EQUIPMENT))
        assertTrue(OnboardingEngine.isOptionalStep(OnboardingStepId.WORKOUTS_PER_WEEK))
        assertTrue(OnboardingEngine.isOptionalStep(OnboardingStepId.ADDITIONAL_SPORTS))
        assertFalse(OnboardingEngine.isOptionalStep(OnboardingStepId.GOAL))
        assertNull(OnboardingEngine.previousStep(OnboardingStepId.WELCOME))
        assertNull(OnboardingEngine.nextStep(OnboardingStepId.SUMMARY))
    }

    @Test
    fun `hasExistingUserData returns false for clean defaults and true for any active user signal`() {
        val emptySignals = ExistingUserSignals(
            profile = UserProfile(),
            parameters = EMPTY_USER_FITNESS_PARAMETERS,
            equipmentList = DEFAULT_EQUIPMENT_LIST,
        )
        assertFalse(OnboardingEngine.hasExistingUserData(emptySignals))
        assertFalse(OnboardingEngine.hasExistingUserData(ExistingUserSignals()))
        assertFalse(DEFAULT_WEEKLY_SCHEDULE.any { it.activities.isNotEmpty() })

        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(profile = UserProfile(name = "Иван"))))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(parameters = UserFitnessParameters(goal = "strength"))))
        assertTrue(
            OnboardingEngine.hasExistingUserData(
                emptySignals.copy(
                    equipmentList = DEFAULT_EQUIPMENT_LIST.map {
                        if (it.id == EquipmentCategory.BODYWEIGHT) it.copy(selected = true, owned = true) else it
                    },
                ),
            ),
        )
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasWorkoutHistory = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasSportHistory = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasPrograms = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasWellbeingCheckins = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasBodyMeasurements = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasCustomExercises = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasCustomActivityDays = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasScheduledActivities = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasActiveDirection = true)))
        assertTrue(OnboardingEngine.hasExistingUserData(emptySignals.copy(hasProgramPlans = true)))
    }

    @Test
    fun `additionalSportOptions excludes STRENGTH and REST and formats unset cleanly`() {
        val options = OnboardingEngine.additionalSportOptions().map { it.type }
        assertFalse(SportType.STRENGTH in options)
        assertFalse(SportType.REST in options)
        assertTrue(SportType.RUNNING in options)

        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.formatWorkoutsPerWeekRu(0))
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.formatWorkoutsPerWeekRu(null))
        assertEquals("4 тренировки в неделю", OnboardingEngine.formatWorkoutsPerWeekRu(4))
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.formatAdditionalSportsRu(emptySet()))
        assertEquals(
            OnboardingEngine.UNSET_LABEL_RU,
            OnboardingEngine.formatAdditionalSportsRu(setOf(SportType.STRENGTH, SportType.REST)),
        )
    }

    @Test
    fun `generator, periodization, starting weight and calculator handle new onboarding raw keys and Russian labels`() {
        assertEquals(ProgramType.EXPLOSIVE_POWER, ProgramPeriodizationEngine.inferProgramTypeFromGoal("athletic_performance"))
        assertEquals(ProgramType.STRENGTH, ProgramPeriodizationEngine.inferProgramTypeFromGoal("strength"))
        assertEquals(ProgramType.ENDURANCE, ProgramPeriodizationEngine.inferProgramTypeFromGoal("endurance"))
        assertEquals(ProgramType.GPP, ProgramPeriodizationEngine.inferProgramTypeFromGoal("general_fitness"))
        assertEquals(ProgramType.GPP, ProgramPeriodizationEngine.inferProgramTypeFromGoal("Смешанное", ActiveDirection.MOBILITY))

        assertEquals(ResolvedLevelTier.INTERMEDIATE, StartingWeightRecommender.resolveLevelFromText("продолжающий").tier)
        assertEquals(ResolvedLevelTier.INTERMEDIATE, StartingWeightRecommender.resolveLevelFromText("intermediate").tier)
        assertEquals(ExperienceLevel.INTERMEDIATE, ProgressionCalculatorEngine.resolveExperienceLevel("продолжающий"))
        assertEquals(ExperienceLevel.INTERMEDIATE, ProgressionCalculatorEngine.resolveExperienceLevel("intermediate"))
        assertEquals(ExperienceLevel.ADVANCED, ProgressionCalculatorEngine.resolveExperienceLevel("advanced"))

        val program = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "athletic_performance",
                daysPerWeek = 6,
                duration = 60,
                experience = "продолжающий",
                location = "mixed",
                priorSports = listOf(SportType.RUNNING),
            ),
            availableEquipmentIds = listOf("barbell", "dumbbells_adjustable", "pullup_bar", "bodyweight"),
            snapshot = StartingWeightSnapshot(
                profile = UserProfile(age = 26, weightKg = 78.0, experienceLevel = "intermediate"),
            ),
            now = LocalDate.of(2026, 12, 1),
            timestampMillis = 123456L,
        )

        assertEquals(6, program.daysPerWeek)
        assertEquals(6, program.workouts.size)
        assertEquals("Спортивные результаты", program.goal)
        assertTrue(program.workouts.all { it.exercises.isNotEmpty() })
        val catalogIds = UnifiedExerciseCatalog.getUnifiedCatalog().map { it.id }.toSet()
        assertTrue(program.workouts.flatMap { it.exercises }.all { it.exerciseId in catalogIds })
    }

    @Test
    fun `age and weight parsing and sanitization enforce valid bounds and minor check`() {
        assertNull(OnboardingEngine.parseAgeInput(""))
        assertNull(OnboardingEngine.parseAgeInput("9"))
        assertEquals(10, OnboardingEngine.parseAgeInput("10"))
        assertEquals(13, OnboardingEngine.parseAgeInput("13"))
        assertEquals(14, OnboardingEngine.parseAgeInput("14"))
        assertEquals(17, OnboardingEngine.parseAgeInput("17"))
        assertEquals(90, OnboardingEngine.parseAgeInput("90"))
        assertNull(OnboardingEngine.parseAgeInput("91"))

        assertFalse(OnboardingEngine.isChildAge(9))
        assertTrue(OnboardingEngine.isChildAge(10))
        assertTrue(OnboardingEngine.isChildAge(13))
        assertFalse(OnboardingEngine.isChildAge(14))
        assertFalse(OnboardingEngine.isChildAge(null))

        assertTrue(OnboardingEngine.isMinorAge(10))
        assertTrue(OnboardingEngine.isMinorAge(13))
        assertTrue(OnboardingEngine.isMinorAge(14))
        assertTrue(OnboardingEngine.isMinorAge(17))
        assertFalse(OnboardingEngine.isMinorAge(18))
        assertFalse(OnboardingEngine.isMinorAge(9))
        assertFalse(OnboardingEngine.isMinorAge(null))

        assertNull(OnboardingEngine.parseWeightInput(""))
        assertNull(OnboardingEngine.parseWeightInput("34.9"))
        assertEquals(35.0, OnboardingEngine.parseWeightInput("35")!!, 0.001)
        assertEquals(72.5, OnboardingEngine.parseWeightInput("72,5")!!, 0.001)
        assertEquals(250.0, OnboardingEngine.parseWeightInput("250")!!, 0.001)
        assertNull(OnboardingEngine.parseWeightInput("250.1"))
        assertNull(OnboardingEngine.sanitizeWeightKg(Double.NaN))

        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.formatAgeRu(null))
        assertEquals("21 год", OnboardingEngine.formatAgeRu(21))
        assertEquals("24 года", OnboardingEngine.formatAgeRu(24))
        assertEquals("25 лет", OnboardingEngine.formatAgeRu(25))
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, OnboardingEngine.formatWeightKgRu(null))
        assertEquals("75 кг", OnboardingEngine.formatWeightKgRu(75.0))
        assertEquals("75.5 кг", OnboardingEngine.formatWeightKgRu(75.5))
    }
}
