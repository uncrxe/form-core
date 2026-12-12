package com.formcore.feature.workouts

import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.ExerciseSafetyDecision
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.StartingWeightRecommender
import com.formcore.core.domain.StartingWeightRequest
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.domain.WorkoutsRepository
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

class WorkoutProgramUseCases @Inject constructor(
    private val repository: WorkoutsRepository,
) {
    fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot> = repository.observeWorkoutsSnapshot()

    suspend fun ensureInitialDataSeeded() {
        repository.ensureInitialDataSeeded()
    }

    suspend fun toggleFavorite(exerciseId: String, isCurrentlyFavorite: Boolean) {
        repository.toggleFavorite(exerciseId, isCurrentlyFavorite)
    }

    suspend fun saveCustomExercise(item: ExerciseLibraryItem) {
        repository.saveCustomExercise(item)
    }

    suspend fun deleteCustomExercise(exerciseId: String) {
        repository.deleteCustomExercise(exerciseId)
    }

    suspend fun adoptDirectionProgram(
        template: WorkoutProgram,
        syncToSchedule: Boolean,
        selectedDayIndices: List<Int>?,
    ): WorkoutProgram = repository.adoptDirectionProgram(
        template = template,
        syncToSchedule = syncToSchedule,
        selectedDayIndices = selectedDayIndices,
    )

    suspend fun generateLocalProgram(
        params: GeneratorParams,
        syncToSchedule: Boolean,
    ): Result<WorkoutProgram> {
        val result = repository.generateLocalProgram(params, saveImmediately = true)
        result.onSuccess { generated ->
            if (syncToSchedule) {
                val preferredIndices = ProgramStatsCalculator.pickRecommendedScheduleSlots(
                    daysCount = generated.workouts.size,
                    preferredDays = params.preferredDays,
                )
                repository.syncProgramToSchedule(generated.id, preferredIndices)
            }
        }
        return result
    }

    fun createBlankProgramTemplate(
        defaultGoal: String?,
        nowMs: Long,
        today: LocalDate,
    ): WorkoutProgram = WorkoutProgram(
        id = "prog_custom_$nowMs",
        name = "Моя программа",
        description = "Персональная тренировочная программа",
        goal = defaultGoal?.ifBlank { "Развитие мышц" } ?: "Развитие мышц",
        daysPerWeek = 1,
        workouts = listOf(
            ProgramWorkoutDay(
                id = "w_custom_${nowMs}_0",
                dayName = "День 1: Тренировка А",
                targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                estimatedDuration = 55,
                exercises = emptyList(),
            ),
        ),
        isCustom = true,
        createdAt = DateUtils.formatLocalIsoDate(today),
        status = ProgramStatus.ACTIVE,
        direction = ActiveDirection.PROGRAMS,
    )

    suspend fun saveEditedProgram(
        program: WorkoutProgram,
        syncToSchedule: Boolean,
    ): WorkoutProgram {
        val normalized = program.copy(daysPerWeek = program.workouts.size.coerceAtLeast(1))
        repository.saveProgram(normalized, makePrimaryActive = (normalized.status == ProgramStatus.ACTIVE))
        if (syncToSchedule) {
            repository.syncProgramToSchedule(normalized.id, null)
        }
        return normalized
    }

    fun evaluateCandidateForEditor(
        snapshot: WorkoutsSnapshot?,
        exercise: ExerciseLibraryItem,
        targetWeight: Double?,
    ): ExerciseSafetyBannerInfo {
        val safetyDecision = if (snapshot != null) {
            val ctx = SafetyGuard.buildSafetyContextFromData(snapshot.toSafetySnapshot())
            SafetyGuard.evaluateExerciseSafety(
                ExerciseSafetyCandidate(
                    exerciseId = exercise.id,
                    name = exercise.name,
                    targetMuscle = exercise.primaryMuscle.rawKey,
                    secondaryMuscles = exercise.secondaryMuscles,
                    requiredEquipment = exercise.requiredEquipment.rawKey,
                    isBodyweight = exercise.isBodyweight,
                    targetWeight = targetWeight,
                ),
                ctx,
            )
        } else {
            ExerciseSafetyDecision(
                allowed = true,
                blockedByExclusion = false,
                blockedByHealthRestriction = false,
                blockedByPain = false,
                blockedByAge = false,
                matchedRestrictions = emptyList(),
                vetoReasons = emptyList(),
                advisories = emptyList(),
                conservativeMode = true,
            )
        }

        val weightRec = StartingWeightRecommender.recommendStartingWeight(
            request = StartingWeightRequest(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                targetMuscle = exercise.primaryMuscle.rawKey,
                secondaryMuscles = exercise.secondaryMuscles,
                requiredEquipment = exercise.requiredEquipment.rawKey,
                isBodyweight = exercise.isBodyweight,
                setsCount = exercise.defaultSets,
                targetReps = exercise.defaultReps,
                explicitTargetWeight = targetWeight,
                goal = snapshot?.userParameters?.goal,
                experience = snapshot?.userParameters?.level,
            ),
            snapshot = snapshot?.toStartingWeightSnapshot() ?: StartingWeightSnapshot(),
        )
        return ExerciseSafetyBannerInfo(decision = safetyDecision, startingWeight = weightRec)
    }

    suspend fun updateProgramGoal(programId: String, goal: String) {
        repository.updateProgramGoal(programId, goal)
    }

    suspend fun deleteProgram(programId: String) {
        repository.deleteProgram(programId)
    }

    suspend fun setProgramStatus(programId: String, status: ProgramStatus) {
        repository.setProgramStatus(programId, status)
    }

    suspend fun duplicateProgram(programId: String): WorkoutProgram? =
        repository.duplicateProgram(programId)

    suspend fun syncProgramToSchedule(programId: String) {
        repository.syncProgramToSchedule(programId)
    }

    fun computeLiveStatsFor(
        program: WorkoutProgram,
        sessions: List<WorkoutSession>,
    ): ProgramCompletionStats = ProgramStatsCalculator.computeLiveStats(
        program = program,
        sessions = sessions,
    )

    suspend fun saveEquipmentList(items: List<EquipmentItem>) {
        repository.saveEquipmentList(items)
    }

    suspend fun resetEquipmentToDefaults() {
        repository.resetEquipmentToDefaults()
    }

    suspend fun saveUserFitnessParameters(params: UserFitnessParameters) {
        repository.saveUserFitnessParameters(params)
    }
}
