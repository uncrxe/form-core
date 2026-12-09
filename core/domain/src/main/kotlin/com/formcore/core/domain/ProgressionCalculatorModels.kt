package com.formcore.core.domain

import com.formcore.core.model.MuscleGroup
import kotlinx.serialization.Serializable

@Serializable
enum class CalculatorMode(val labelRu: String) {
    POWERLIFTING("Пауэрлифтинг"),
    BODYBUILDING("Бодибилдинг"),
}

@Serializable
enum class ExperienceLevel(val labelRu: String) {
    BEGINNER("Новичок"),
    INTERMEDIATE("Средний"),
    ADVANCED("Продвинутый"),
}

/**
 * Выбор периодизации в калькуляторе.
 * Поддерживает линейную, волновую, авто-выбор и двойную прогрессию (для совместимости с тестами/ББ).
 */
@Serializable
enum class PeriodizationType(val labelRu: String) {
    AUTO("Авто (по стажу и сроку)"),
    LINEAR("Линейная"),
    UNDULATING("Волновая"),
    DOUBLE_PROGRESSION("Двойная прогрессия"),
}

@Serializable
enum class FeasibilityStatus(val labelRu: String) {
    REALISTIC("Реалистично"),
    AMBITIOUS("Амбициозно"),
    UNLIKELY("Маловероятно"),
}

@Serializable
enum class CalculatorExerciseRole(val labelRu: String) {
    PRIMARY("Основное"),
    ACCESSORY("Подсобка / Изоляция"),
}

@Serializable
data class CalculatorExerciseInput(
    val id: String = "",
    val name: String,
    val primaryMuscle: MuscleGroup = MuscleGroup.CHEST,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val role: CalculatorExerciseRole = CalculatorExerciseRole.PRIMARY,
    val workingWeightKg: Double,
    val sets: Int,
    val reps: Int,
    val repRangeMin: Int = ProgressionCalculatorConfig.Bodybuilding.DEFAULT_REP_MIN,
    val repRangeMax: Int = ProgressionCalculatorConfig.Bodybuilding.DEFAULT_REP_MAX,
    val explicit1RmKg: Double? = null,
    val isCompound: Boolean = true,
)

sealed interface WeightStepValidation {
    val normalizedStepKg: Double?

    data class Valid(override val normalizedStepKg: Double) : WeightStepValidation

    data class Normalized(
        override val normalizedStepKg: Double,
        val reason: String,
    ) : WeightStepValidation

    data class Invalid(val errorMessage: String) : WeightStepValidation {
        override val normalizedStepKg: Double? = null
    }
}

@Serializable
data class ProgressionCalculatorSeed(
    val exercises: List<CalculatorExerciseInput> = emptyList(),
    val suggestedCurrent1RmKg: Double? = null,
    val experienceLevel: ExperienceLevel = ExperienceLevel.INTERMEDIATE,
    val workoutsPerWeek: Int = 3,
    val weightStepKg: Double = ProgressionCalculatorConfig.Bounds.DEFAULT_WEIGHT_STEP_KG,
    val hasWorkoutHistory: Boolean = false,
)

@Serializable
data class CalculatorInput(
    val mode: CalculatorMode,
    val exerciseName: String,
    val workingWeightKg: Double,
    val workingSets: Int,
    val workingReps: Int,
    val current1RmKg: Double? = null,
    val targetGoalWeightKg: Double,
    val durationWeeks: Int,
    val experienceLevel: ExperienceLevel,
    val workoutsPerWeek: Int,
    val weightStepKg: Double = ProgressionCalculatorConfig.Bounds.DEFAULT_WEIGHT_STEP_KG,
    val periodizationType: PeriodizationType = PeriodizationType.AUTO,
    val primaryExerciseId: String = "",
    val primaryMuscle: MuscleGroup = MuscleGroup.CHEST,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val repRangeMin: Int = ProgressionCalculatorConfig.Bodybuilding.DEFAULT_REP_MIN,
    val repRangeMax: Int = ProgressionCalculatorConfig.Bodybuilding.DEFAULT_REP_MAX,
    val muscleGroupFrequencyPerWeek: Int = 2,
    val includeAutoAccessories: Boolean = true,
    val extraExercises: List<CalculatorExerciseInput> = emptyList(),
)

data class OneRmEvaluation(
    val effective1RmKg: Double,
    val isEstimated: Boolean,
    val formulaName: String,
    val estimatedFromWorkingWeightKg: Double?,
    val impliedWorkingIntensityPercent: Double?,
    val note: String,
)

data class FeasibilityAssessment(
    val status: FeasibilityStatus,
    val currentBaselineKg: Double,
    val requestedGoalKg: Double,
    val achievableEstimateKg: Double,
    val expectedWeeklyGainKg: Double,
    val requiredWeeklyGainKg: Double,
    val reasoning: String,
    val disclaimer: String = "Оценка основана на усреднённых темпах адаптации и формулах RPE/1ПМ. Результат не гарантируется.",
)

data class WeeklyExercisePrescription(
    val exerciseName: String,
    val role: CalculatorExerciseRole,
    val targetWeightKg: Double,
    val sets: Int,
    val reps: Int,
    val repRangeLabel: String? = null,
    val intensityPercentOf1Rm: Double? = null,
    val targetRpe: Double? = null,
    val targetRir: Int? = null,
    val volumeNote: String? = null,
)

data class MuscleGroupVolumeEntry(
    val muscle: MuscleGroup,
    val muscleNameRu: String,
    val weeklySets: Int,
    val frequencyPerWeek: Int,
    val guidelineRangeLabel: String,
)

data class WeeklyPlanRow(
    val weekNumber: Int,
    val phaseTitle: String,
    val targetWeightKg: Double,
    val sets: Int,
    val reps: Int,
    val intensityPercentOf1Rm: Double? = null,
    val targetRpe: Double? = null,
    val targetRir: Int? = null,
    val isDeload: Boolean,
    val isCheckpoint: Boolean = false,
    val rationale: String,
    val exercisePrescriptions: List<WeeklyExercisePrescription> = emptyList(),
    val muscleGroupVolumes: List<MuscleGroupVolumeEntry> = emptyList(),
)

data class ProgressionCalculatorResult(
    val mode: CalculatorMode,
    val resolvedPeriodization: PeriodizationType,
    val goalExerciseName: String,
    val oneRmEvaluation: OneRmEvaluation?,
    val feasibility: FeasibilityAssessment,
    val warnings: List<String>,
    val keyDecisions: List<String>,
    val weeklyPlan: List<WeeklyPlanRow>,
    val summaryPlainText: String,
)
