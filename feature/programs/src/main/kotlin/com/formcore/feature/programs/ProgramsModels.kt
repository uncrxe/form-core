package com.formcore.feature.programs

import com.formcore.core.domain.CycleEvaluationState
import com.formcore.core.domain.DayProgressionPlan
import com.formcore.core.domain.MesocycleWeekPrescription
import com.formcore.core.domain.ProgramAdherenceReport
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationContextFactors
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.WorkoutProgram

enum class ProgramsDetailTab(val labelRu: String) {
    OVERVIEW("План"),
    PERIODIZATION("Периодизация"),
    PROGRESSION("Прогрессия"),
    ADHERENCE("Выполнение"),
}

enum class ProgramStatusFilter(val labelRu: String) {
    ALL("Все"),
    ACTIVE("Активные"),
    PAUSED("Пауза"),
    COMPLETED("Завершены"),
    ARCHIVED("Архив"),
}

enum class ProgramTypeFilter(val labelRu: String, val type: ProgramType?) {
    ALL("Все типы", null),
    STRENGTH("Сила", ProgramType.STRENGTH),
    HYPERTROPHY("Гипертрофия", ProgramType.HYPERTROPHY),
    ENDURANCE("Выносливость", ProgramType.ENDURANCE),
    GPP("ОФП", ProgramType.GPP),
    EXPLOSIVE_POWER("Взрывная сила", ProgramType.EXPLOSIVE_POWER),
}

data class ProgramItemAnalysis(
    val program: WorkoutProgram,
    val plan: ProgramEnginePlan,
    val mesocycleWeeks: List<MesocycleWeekPrescription>,
    val currentWeekPrescription: MesocycleWeekPrescription?,
    val progressionDays: List<DayProgressionPlan>,
    val adherence: ProgramAdherenceReport,
    val contextFactors: PeriodizationContextFactors? = null,
    val cycleEvaluationState: CycleEvaluationState? = null,
)

data class ProgramsWorkspaceSummary(
    val totalPrograms: Int = 0,
    val activePrograms: Int = 0,
    val averageAdherencePercent: Int = 0,
    val totalMissedWorkouts: Int = 0,
    val totalCompletedWorkouts: Int = 0,
)

data class BuilderExerciseDraft(
    val uid: String,
    val exerciseId: String?,
    val name: String,
    val targetMuscle: MuscleGroup,
    val secondaryMuscles: List<String> = emptyList(),
    val isBodyweight: Boolean = false,
    val isBodyweightOnly: Boolean = false,
    val requiredEquipment: EquipmentCategory? = null,
    val sets: Int = 3,
    val reps: Int = 10,
    val repsMin: Int = 8,
    val repsMax: Int = 12,
    val targetWeight: Double = 0.0,
    val restSeconds: Int = 90,
    val notes: String? = null,
    val weightHintRu: String? = null,
    val safetyWarningRu: String? = null,
) {
    fun toTemplate(): ProgramExerciseTemplate = ProgramExerciseTemplate(
        exerciseId = exerciseId,
        name = name.trim(),
        targetMuscle = targetMuscle,
        secondaryMuscles = secondaryMuscles,
        isBodyweight = isBodyweight,
        requiredEquipment = requiredEquipment,
        sets = sets.coerceIn(1, 10),
        reps = reps.coerceIn(1, 100),
        repsMin = repsMin.coerceIn(1, reps.coerceIn(1, 100)),
        repsMax = repsMax.coerceAtLeast(repsMin).coerceIn(1, 100),
        targetWeight = if (isBodyweightOnly) 0.0 else targetWeight.coerceAtLeast(0.0),
        targetWeightOrigin = when {
            isBodyweightOnly -> "none"
            targetWeight > 0.0 -> "user"
            else -> "none"
        },
        weightRecommendationReason = weightHintRu,
        restSeconds = restSeconds.coerceIn(15, 360),
        notes = notes,
    )
}

data class BuilderDayDraft(
    val id: String,
    val dayName: String,
    val targetMuscleGroups: List<MuscleGroup> = emptyList(),
    val estimatedDuration: Int = 55,
    val exercises: List<BuilderExerciseDraft> = emptyList(),
) {
    fun toProgramWorkoutDay(): ProgramWorkoutDay {
        val muscles = exercises.map { it.targetMuscle }.distinct()
            .ifEmpty { targetMuscleGroups.ifEmpty { listOf(MuscleGroup.CHEST) } }
        return ProgramWorkoutDay(
            id = id,
            dayName = dayName.trim().ifEmpty { "Тренировочный день" },
            targetMuscleGroups = muscles,
            estimatedDuration = estimatedDuration.coerceIn(15, 180),
            exercises = exercises.map { it.toTemplate() },
        )
    }
}

data class WeeklyBuilderDraft(
    val existingProgramId: String? = null,
    val existingCreatedAt: String? = null,
    val existingStatus: ProgramStatus = ProgramStatus.ACTIVE,
    val name: String = "",
    val description: String = "",
    val programType: ProgramType = ProgramType.HYPERTROPHY,
    val periodization: PeriodizationConfig = PeriodizationConfig(),
    val progression: ProgressionConfig = ProgressionConfig(),
    val scheduledWeekdays: List<Int> = listOf(0, 2, 4),
    val days: List<BuilderDayDraft> = emptyList(),
    val selectedDayIndex: Int = 0,
    val syncToSchedule: Boolean = true,
    val makePrimaryActive: Boolean = true,
    val validationError: String? = null,
)

data class ProgramGeneratorDraft(
    val customName: String = "",
    val programType: ProgramType = ProgramType.HYPERTROPHY,
    val daysPerWeek: Int = 3,
    val durationMinutes: Int = 60,
    val experience: String = "Средний",
    val location: String = "В зале",
    val preferredWeekdays: List<Int> = listOf(0, 2, 4),
    val preferredMuscles: List<MuscleGroup> = emptyList(),
    val healthRestrictions: List<String> = emptyList(),
    val excludedExercises: List<String> = emptyList(),
    val periodizationType: PeriodizationType = PeriodizationType.UNDULATING,
    val cycleWeeks: Int = 6,
    val deloadEveryWeeks: Int = 6,
    val progressionStrategy: ProgressionStrategy = ProgressionStrategy.DOUBLE_PROGRESSION,
    val weightStepKg: Double = 2.5,
    val autoApplyBodyweightExternalLoad: Boolean = true,
    val syncToSchedule: Boolean = true,
)

fun EquipmentItem.isEnabledForGeneration(): Boolean = selected || owned == true
