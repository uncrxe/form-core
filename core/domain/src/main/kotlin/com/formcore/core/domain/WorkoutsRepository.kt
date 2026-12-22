package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

data class WorkoutsSnapshot(
    val programs: List<WorkoutProgram>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val equipmentList: List<EquipmentItem>,
    val userParameters: UserFitnessParameters,
    val profile: UserProfile?,
    val checkins: List<WellbeingCheckin>,
    val activeDraft: WorkoutSession?,
    val customExercises: List<ExerciseLibraryItem>,
    val favoriteExerciseIds: Set<String>,
    val activeDirection: ActiveDirection?,
    val activeRestTimer: RestTimerState? = null,
    val appSettings: AppSettings = AppSettings(),
    val storageWarning: String? = null,
    val programPlans: Map<String, ProgramEnginePlan> = emptyMap(),
) {
    fun toSafetySnapshot(): SafetyStorageSnapshot = SafetyStorageSnapshot(
        profile = profile,
        userParameters = userParameters,
        checkins = checkins,
        sessions = workoutSessions,
        activeDraft = activeDraft,
        customExercises = customExercises,
    )

    fun toStartingWeightSnapshot(): StartingWeightSnapshot = StartingWeightSnapshot(
        profile = profile,
        userParameters = userParameters,
        checkins = checkins,
        sessions = workoutSessions,
        activeDraft = activeDraft,
        customExercises = customExercises,
        equipmentList = equipmentList,
        sportSessions = sportSessions,
        weeklySchedule = weeklySchedule,
    )
}

interface WorkoutsRepository {
    fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot>
    suspend fun ensureInitialDataSeeded()

    suspend fun saveProgram(program: WorkoutProgram, makePrimaryActive: Boolean = false)
    suspend fun adoptDirectionProgram(
        template: WorkoutProgram,
        syncToSchedule: Boolean,
        selectedDayIndices: List<Int>? = null,
    ): WorkoutProgram

    suspend fun setProgramStatus(programId: String, newStatus: ProgramStatus)
    suspend fun makeProgramPrimary(programId: String)
    suspend fun duplicateProgram(programId: String): WorkoutProgram?
    suspend fun updateProgramGoal(programId: String, newGoal: String)
    suspend fun deleteProgram(programId: String)
    suspend fun syncProgramToSchedule(programId: String, selectedDayIndices: List<Int>? = null)

    suspend fun generateLocalProgram(
        params: GeneratorParams,
        saveImmediately: Boolean = true,
    ): Result<WorkoutProgram>

    suspend fun toggleFavorite(exerciseId: String, isCurrentlyFavorite: Boolean)
    suspend fun saveCustomExercise(exercise: ExerciseLibraryItem)
    suspend fun deleteCustomExercise(exerciseId: String)

    suspend fun saveEquipmentList(items: List<EquipmentItem>)
    suspend fun resetEquipmentToDefaults()
    suspend fun saveUserFitnessParameters(params: UserFitnessParameters)

    fun evaluateWorkoutLaunchSafety(
        snapshot: WorkoutsSnapshot,
        day: ProgramWorkoutDay,
    ): WorkoutLaunchSafetyEvaluation

    suspend fun recordStalePainConfirmationCheckin(
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
    )

    suspend fun startProgramWorkoutDraft(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
    ): WorkoutSession

    suspend fun startProgramWorkoutDraftForDate(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
        overrideDate: String? = null,
    ): WorkoutSession

    suspend fun startQuickWorkoutDraft(
        overrideDate: String? = null,
        customName: String = "Свободная тренировка",
    ): WorkoutSession

    suspend fun repeatWorkoutSession(sourceSession: WorkoutSession): WorkoutSession

    suspend fun saveActiveDraft(draft: WorkoutSession)

    fun enqueueSaveActiveDraft(draft: WorkoutSession)

    suspend fun saveRestTimerState(timer: RestTimerState?)

    fun enqueueSaveRestTimerState(timer: RestTimerState?)

    suspend fun setRestTimerSoundEnabled(enabled: Boolean) = Unit

    suspend fun completeWorkoutSession(
        draft: WorkoutSession,
        notes: String? = draft.notes,
        sessionRpe: Int? = draft.sessionRpe,
        nowMs: Long = System.currentTimeMillis(),
    ): Result<WorkoutSession>

    suspend fun cancelActiveWorkoutDraft(draftId: String?)

    suspend fun recordPostWorkoutWellbeing(
        sessionId: String,
        rating: Int?,
        skipped: Boolean,
    ): Result<WorkoutSession>
}
