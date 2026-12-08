package com.formcore.core.domain

import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.SetType
import com.formcore.core.model.WeekLoadTier
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ProgressionActionType(val labelRu: String) {
    INCREASE_WEIGHT("Увеличить вес"),
    INCREASE_ADDED_WEIGHT("Добавить отягощение"),
    INCREASE_REPS("Добавить повторения"),
    HOLD_CONSOLIDATE("Закрепить результат"),
    DELOAD_REDUCE("Разгрузочное снижение"),
    SET_STARTING_WEIGHT("Подобрать стартовый вес"),
    SAFETY_HOLD("Удержать (Safety Guard)"),
}

data class ExerciseProgressionRecommendation(
    val dayId: String,
    val dayName: String,
    val exerciseIndex: Int,
    val exerciseId: String?,
    val exerciseName: String,
    val isBodyweight: Boolean,
    val isBodyweightOnly: Boolean,
    val currentWeightKg: Double,
    val recommendedWeightKg: Double,
    val currentReps: Int,
    val recommendedReps: Int,
    val currentSets: Int,
    val recommendedSets: Int,
    val effectiveTotalLoadKg: Double,
    val lastSessionDate: String?,
    val lastAvgReps: Double?,
    val lastWorkingWeightKg: Double?,
    val lastAvgRir: Double?,
    val actionType: ProgressionActionType,
    val rationaleRu: String,
    val safetyBlocked: Boolean = false,
)

data class DayProgressionPlan(
    val dayId: String,
    val dayName: String,
    val recommendations: List<ExerciseProgressionRecommendation>,
)

object ProgramProgressionEngine {

    fun computeProgramProgressionPlan(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        snapshot: StartingWeightSnapshot,
        targetWeekNumber: Int = plan.periodization.currentWeek,
        now: LocalDate = LocalDate.now(),
        compoundStepKg: Double = plan.progression.defaultWeightStepKg,
        isolationStepKg: Double = 1.25,
    ): List<DayProgressionPlan> {
        val userContext = UndulatingUserContext(
            age = snapshot.profile?.age?.takeIf { it > 0 },
            experience = snapshot.userParameters?.level ?: snapshot.profile?.experienceLevel,
            trainingExperienceMonths = snapshot.userParameters?.trainingExperienceMonths
                ?: snapshot.profile?.trainingExperienceMonths,
            workoutSessions = snapshot.sessions,
            sportSessions = snapshot.sportSessions,
            checkins = snapshot.checkins,
            now = now,
        )
        val mesocycleWeeks = ProgramPeriodizationEngine.computeMesocycleWeeks(plan, userContext)
        val weekPrescription = mesocycleWeeks.firstOrNull { it.weekNumber == targetWeekNumber }
            ?: mesocycleWeeks.firstOrNull()

        return program.workouts.map { day ->
            val recs = day.exercises.mapIndexed { idx, ex ->
                recommendExerciseProgression(
                    dayId = day.id,
                    dayName = day.dayName,
                    exerciseIndex = idx,
                    exercise = ex,
                    programType = plan.programType,
                    progression = plan.progression,
                    weekPrescription = weekPrescription,
                    snapshot = snapshot,
                    now = now,
                    compoundStepKg = compoundStepKg,
                    isolationStepKg = isolationStepKg,
                )
            }
            DayProgressionPlan(
                dayId = day.id,
                dayName = day.dayName,
                recommendations = recs,
            )
        }
    }

    fun recommendExerciseProgression(
        dayId: String,
        dayName: String,
        exerciseIndex: Int,
        exercise: ProgramExerciseTemplate,
        programType: ProgramType,
        progression: ProgressionConfig,
        weekPrescription: MesocycleWeekPrescription? = null,
        snapshot: StartingWeightSnapshot,
        now: LocalDate = LocalDate.now(),
        compoundStepKg: Double = progression.defaultWeightStepKg,
        isolationStepKg: Double = 1.25,
    ): ExerciseProgressionRecommendation = ProgressionEngine.recommendExercise(
        dayId = dayId,
        dayName = dayName,
        exerciseIndex = exerciseIndex,
        exercise = exercise,
        programType = programType,
        progression = progression,
        compoundStepKg = compoundStepKg,
        isolationStepKg = isolationStepKg,
        weekPrescription = weekPrescription,
        snapshot = snapshot,
        now = now,
    )

    fun applyProgressionToProgram(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        snapshot: StartingWeightSnapshot,
        targetWeekNumber: Int = plan.periodization.currentWeek,
        now: LocalDate = LocalDate.now(),
        compoundStepKg: Double = plan.progression.defaultWeightStepKg,
        isolationStepKg: Double = 1.25,
    ): WorkoutProgram {
        val dayPlans = computeProgramProgressionPlan(
            program = program,
            plan = plan,
            snapshot = snapshot,
            targetWeekNumber = targetWeekNumber,
            now = now,
            compoundStepKg = compoundStepKg,
            isolationStepKg = isolationStepKg,
        ).associateBy { it.dayId }

        val updatedDays = program.workouts.map { day ->
            val recs = dayPlans[day.id]?.recommendations.orEmpty()
            day.copy(
                exercises = day.exercises.mapIndexed { idx, ex ->
                    val rec = recs.getOrNull(idx) ?: return@mapIndexed ex
                    ex.copy(
                        sets = rec.recommendedSets.coerceAtLeast(1),
                        reps = rec.recommendedReps.coerceAtLeast(1),
                        targetWeight = if (rec.isBodyweightOnly) 0.0 else rec.recommendedWeightKg,
                        targetWeightOrigin = if (rec.isBodyweightOnly) "none" else "auto",
                        weightRecommendationReason = rec.rationaleRu,
                    )
                },
            )
        }
        return program.copy(workouts = updatedDays)
    }
}
