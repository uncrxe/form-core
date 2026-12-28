package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class EquipmentCategory(val rawKey: String) {
    @SerialName("bodyweight") BODYWEIGHT("bodyweight"),
    @SerialName("pullup_bar") PULLUP_BAR("pullup_bar"),
    @SerialName("dip_bars") DIP_BARS("dip_bars"),
    @SerialName("dumbbells_adjustable") DUMBBELLS_ADJUSTABLE("dumbbells_adjustable"),
    @SerialName("dumbbells_fixed") DUMBBELLS_FIXED("dumbbells_fixed"),
    @SerialName("barbell") BARBELL("barbell"),
    @SerialName("bench") BENCH("bench"),
    @SerialName("resistance_bands") RESISTANCE_BANDS("resistance_bands"),
    @SerialName("kettlebells") KETTLEBELLS("kettlebells"),
    @SerialName("jump_rope") JUMP_ROPE("jump_rope"),
    @SerialName("gym_machines") GYM_MACHINES("gym_machines"),
    @SerialName("crossover") CROSSOVER("crossover"),
    @SerialName("other") OTHER("other"),
}

@Serializable
data class EquipmentItem(
    val id: EquipmentCategory,
    val name: String,
    val categoryName: String,
    val iconName: String,
    val selected: Boolean,
    val owned: Boolean? = null,
    val minWeightKg: Double? = null,
    val maxWeightKg: Double? = null,
    val weightStepKg: Double? = null,
    val singleDumbbellWeightKg: Double? = null,
    val notes: String? = null,
)

@Serializable
data class UserFitnessParameters(
    val goal: String = "Развитие мышц",
    val level: String = "Средний",
    val location: String = "В зале",
    val daysPerWeek: Int = 3,
    val durationMinutes: Int = 60,
    val availableDays: List<String> = emptyList(),
    val preferredMuscles: List<MuscleGroup> = emptyList(),
    val excludedExercises: List<String> = emptyList(),
    val healthRestrictions: List<String> = emptyList(),
    val notes: String? = null,
    val trainingExperienceMonths: Int? = null,
    val priorSports: List<SportType> = emptyList(),
)

@Serializable
enum class SetType(
    val labelRu: String,
    val shortBadgeRu: String,
    val descriptionRu: String,
    val isWarmup: Boolean,
) {
    @SerialName("warmup")
    WARMUP(
        labelRu = "Разминочный",
        shortBadgeRu = "Р",
        descriptionRu = "Разминка, не учитывается в рабочем объёме и рекордах",
        isWarmup = true,
    ),

    @SerialName("working")
    WORKING(
        labelRu = "Рабочий",
        shortBadgeRu = "Раб",
        descriptionRu = "Основной рабочий подход",
        isWarmup = false,
    ),

    @SerialName("drop_set")
    DROP_SET(
        labelRu = "Дроп-сет",
        shortBadgeRu = "ДР",
        descriptionRu = "Подход со снижением веса без отдыха",
        isWarmup = false,
    ),

    @SerialName("failure")
    FAILURE(
        labelRu = "До отказа",
        shortBadgeRu = "ОТК",
        descriptionRu = "Предельное усилие до мышечного отказа (обычно RIR 0)",
        isWarmup = false,
    ),

    @SerialName("amrap")
    AMRAP(
        labelRu = "AMRAP",
        shortBadgeRu = "AMRAP",
        descriptionRu = "Максимум качественных повторений с заданным весом",
        isWarmup = false,
    ),

    @SerialName("back_off")
    BACK_OFF(
        labelRu = "Облегчённый",
        shortBadgeRu = "ОЛ",
        descriptionRu = "Облегчённый рабочий подход после основных тяжёлых",
        isWarmup = false,
    ),
}

fun SetType?.effectiveType(): SetType = this ?: SetType.WORKING

fun SetType?.isWarmupSet(): Boolean = this == SetType.WARMUP

fun SetType?.isWorkingSetType(): Boolean = this != SetType.WARMUP

object SetEffortMath {
    const val MIN_RIR: Int = 0
    const val MAX_RIR: Int = 10
    const val MIN_RPE: Int = 1
    const val MAX_RPE: Int = 10

    fun isValidRir(value: Int?): Boolean = value == null || value in MIN_RIR..MAX_RIR

    fun isValidRpe(value: Int?): Boolean = value == null || value in MIN_RPE..MAX_RPE

    fun sanitizeRir(value: Int?): Int? = value?.takeIf { it in MIN_RIR..MAX_RIR }

    fun sanitizeRpe(value: Int?): Int? = value?.takeIf { it in MIN_RPE..MAX_RPE }

    fun impliedRpeFromRir(rir: Int): Int =
        (10 - rir.coerceIn(MIN_RIR, MAX_RIR)).coerceIn(MIN_RPE, MAX_RPE)

    fun impliedRirFromRpe(rpe: Int): Int =
        (10 - rpe.coerceIn(MIN_RPE, MAX_RPE)).coerceIn(MIN_RIR, MAX_RIR)

    fun isSignificantMismatch(rir: Int?, rpe: Int?): Boolean {
        val cleanRir = sanitizeRir(rir) ?: return false
        val cleanRpe = sanitizeRpe(rpe) ?: return false
        val expectedRir = impliedRirFromRpe(cleanRpe)
        return kotlin.math.abs(cleanRir - expectedRir) > 2
    }

    fun resolveEffectiveRir(rir: Int?, rpe: Int?): Int? = when {
        rir != null && rir in MIN_RIR..MAX_RIR -> rir
        rpe != null && rpe in MIN_RPE..MAX_RPE -> impliedRirFromRpe(rpe)
        else -> null
    }

    fun resolveEffectiveRpe(rir: Int?, rpe: Int?): Int? = when {
        rpe != null && rpe in MIN_RPE..MAX_RPE -> rpe
        rir != null && rir in MIN_RIR..MAX_RIR -> impliedRpeFromRir(rir)
        else -> null
    }

    fun consistencyHintRu(setType: SetType?, rir: Int?, rpe: Int?): String? {
        val cleanRir = sanitizeRir(rir)
        val cleanRpe = sanitizeRpe(rpe)
        if (setType == SetType.FAILURE && ((cleanRir != null && cleanRir > 0) || (cleanRpe != null && cleanRpe < 9))) {
            return "Подход до отказа обычно соответствует RIR 0 / RPE 9–10"
        }
        if (isSignificantMismatch(cleanRir, cleanRpe) && cleanRir != null && cleanRpe != null) {
            return "Обычно RIR $cleanRir ≈ RPE ${impliedRpeFromRir(cleanRir)} (указано RPE $cleanRpe)"
        }
        if (cleanRir != null && cleanRpe == null) {
            return "Ориентир: RIR $cleanRir ≈ RPE ${impliedRpeFromRir(cleanRir)}"
        }
        if (cleanRpe != null && cleanRir == null) {
            return "Ориентир: RPE $cleanRpe ≈ RIR ${impliedRirFromRpe(cleanRpe)}"
        }
        return null
    }
}

@Serializable
data class ExerciseSet(
    val setNumber: Int,
    val weightKg: Double? = null,
    val reps: Int,
    val completed: Boolean = false,
    val previousWeightKg: Double? = null,
    val previousReps: Int? = null,
    val note: String? = null,
    val isAutoFilled: Boolean? = null,
    val rir: Int? = null,
    val rpe: Int? = null,
    val setType: SetType? = SetType.WORKING,
    val setId: String? = null,
)

@Serializable
data class WorkoutExercise(
    val id: String,
    val exerciseId: String,
    val name: String,
    val targetMuscle: MuscleGroup,
    val secondaryMuscles: List<String> = emptyList(),
    val isBodyweight: Boolean = false,
    val requiredEquipment: EquipmentCategory? = null,
    val sets: List<ExerciseSet> = emptyList(),
    val restSeconds: Int = 90,
    val notes: String? = null,
    val technique: String? = null,
    val skipped: Boolean? = null,
    val targetRepsMin: Int? = null,
    val targetRepsMax: Int? = null,
    val isTimed: Boolean = false,
    val progressionRecommendationRu: String? = null,
)

@Serializable
data class ProgramExerciseTemplate(
    val exerciseId: String? = null,
    val name: String,
    val targetMuscle: MuscleGroup,
    val secondaryMuscles: List<String> = emptyList(),
    val isBodyweight: Boolean = false,
    val requiredEquipment: EquipmentCategory? = null,
    val sets: Int,
    val reps: Int,
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val isTimed: Boolean = false,
    val targetWeight: Double = 0.0,
    val targetWeightOrigin: String? = null,
    val weightRecommendationReason: String? = null,
    val restSeconds: Int = 90,
    val technique: String? = null,
    val notes: String? = null,
)

@Serializable
data class ProgramWorkoutDay(
    val id: String,
    val dayName: String,
    val targetMuscleGroups: List<MuscleGroup> = emptyList(),
    val estimatedDuration: Int = 55,
    val exercises: List<ProgramExerciseTemplate> = emptyList(),
)

@Serializable
enum class ProgramStatus {
    @SerialName("active") ACTIVE,
    @SerialName("paused") PAUSED,
    @SerialName("completed") COMPLETED,
    @SerialName("archived") ARCHIVED,
}

@Serializable
enum class ActiveDirection {
    @SerialName("programs") PROGRAMS,
    @SerialName("mobility") MOBILITY,
}

@Serializable
data class ProgramCompletionStats(
    val completedAt: String,
    val totalWorkoutsCompleted: Int,
    val totalVolumeKg: Double,
    val totalDurationMinutes: Int,
    val personalRecordsCount: Int,
    val summaryNote: String? = null,
)

@Serializable
data class ProgramWeekPhase(
    val weekNumber: Int,
    val titleRu: String,
    val noteRu: String,
    val isDeload: Boolean = false,
)

@Serializable
data class WorkoutProgram(
    val id: String,
    val name: String,
    val description: String,
    val goal: String,
    val daysPerWeek: Int,
    val workouts: List<ProgramWorkoutDay> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleDay>? = null,
    val weeklyProgressionPlan: List<ProgramWeekPhase> = emptyList(),
    val isCustom: Boolean = true,
    val createdAt: String,
    val status: ProgramStatus = ProgramStatus.ACTIVE,
    val pausedAt: String? = null,
    val completedAt: String? = null,
    val archivedAt: String? = null,
    val completionStats: ProgramCompletionStats? = null,
    val iterationCount: Int = 1,
    val direction: ActiveDirection? = null,
)

@Serializable
data class PersonalRecordInfo(
    val exerciseName: String,
    val recordType: String? = null,
    val weightKg: Double? = null,
    val reps: Int,
    val date: String,
    val isNew: Boolean? = null,
)

@Serializable
data class ProgramSnapshotExercise(
    val name: String,
    val targetMuscle: MuscleGroup,
    val sets: Int,
    val reps: Int,
    val targetWeight: Double? = null,
    val isBodyweight: Boolean? = null,
    val restSeconds: Int? = null,
)

@Serializable
data class ProgramSnapshot(
    val programId: String? = null,
    val programName: String? = null,
    val dayId: String? = null,
    val dayName: String? = null,
    val targetMuscleGroups: List<MuscleGroup>? = null,
    val plannedExercises: List<ProgramSnapshotExercise>? = null,
)

@Serializable
enum class WorkoutSessionStatus {
    @SerialName("completed") COMPLETED,
    @SerialName("in_progress") IN_PROGRESS,
    @SerialName("skipped") SKIPPED,
}

@Serializable
enum class PostWorkoutWellbeingStatus {
    @SerialName("rated") RATED,
    @SerialName("skipped") SKIPPED,
}

@Serializable
data class WorkoutSession(
    val id: String,
    val programId: String? = null,
    val programName: String? = null,
    val programDayId: String? = null,
    val programDayName: String? = null,
    val programSnapshot: ProgramSnapshot? = null,
    val name: String,
    val date: String,
    val startTime: String,
    val endTime: String? = null,
    val startTimestamp: Long? = null,
    val endTimestamp: Long? = null,
    val durationSeconds: Int? = null,
    val pausedAtTimestamp: Long? = null,
    val accumulatedPausedMs: Long? = null,
    val durationMinutes: Int,
    val exercises: List<WorkoutExercise> = emptyList(),
    val totalVolumeKg: Double = 0.0,
    val completedSets: Int = 0,
    val totalReps: Int? = null,
    val bodyWeightKgAtWorkout: Double? = null,
    val notes: String? = null,
    val status: WorkoutSessionStatus = WorkoutSessionStatus.IN_PROGRESS,
    val personalRecords: List<PersonalRecordInfo> = emptyList(),
    val completedAt: Long? = null,
    val postWorkoutWellbeing: Int? = null,
    val postWorkoutWellbeingAt: Long? = null,
    val postWorkoutWellbeingStatus: PostWorkoutWellbeingStatus? = null,
    val sessionRpe: Int? = null,
    val occurredAtEpochMs: Long? = null,
)

@Serializable
data class RestTimerState(
    val totalSeconds: Int = 90,
    val endTimestampMs: Long? = null,
    val pausedRemainingSeconds: Int? = null,
    val exerciseId: String? = null,
    val exerciseName: String = "",
)

val POST_WORKOUT_WELLBEING_LABELS: Map<Int, String> = mapOf(
    1 to "очень плохо",
    2 to "плохо",
    3 to "нормально",
    4 to "хорошо",
    5 to "отлично",
)

