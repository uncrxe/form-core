package com.formcore.feature.workouts

import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.WorkoutLaunchSafetyEvaluation
import com.formcore.core.domain.WorkoutsRepository
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.first
import javax.inject.Inject

internal sealed interface ExternalStartTargetResolution {
    data class OpenPreview(
        val program: WorkoutProgram,
        val day: ProgramWorkoutDay,
    ) : ExternalStartTargetResolution

    data object FallbackQuickStart : ExternalStartTargetResolution
}

class WorkoutSessionUseCases @Inject constructor(
    private val repository: WorkoutsRepository,
) {
    suspend fun getLatestSnapshot(): WorkoutsSnapshot = repository.observeWorkoutsSnapshot().first()

    suspend fun recordStalePainAndReEvaluate(
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
        day: ProgramWorkoutDay,
    ): WorkoutLaunchSafetyEvaluation {
        repository.recordStalePainConfirmationCheckin(staleAreas, keepPain)
        val updatedSnap = repository.observeWorkoutsSnapshot().first()
        return repository.evaluateWorkoutLaunchSafety(updatedSnap, day)
    }

    internal fun resolveExternalStartTarget(
        snapshot: WorkoutsSnapshot,
        request: WorkoutsExternalRequest.StartPlannedWorkout,
    ): ExternalStartTargetResolution {
        val program = snapshot.programs.firstOrNull { it.id == request.programId }
            ?: snapshot.programs.firstOrNull { it.status == ProgramStatus.ACTIVE }
        val day = program?.workouts?.firstOrNull { it.id == request.dayId }
            ?: program?.workouts?.firstOrNull()
        return if (program != null && day != null) {
            ExternalStartTargetResolution.OpenPreview(program, day)
        } else {
            ExternalStartTargetResolution.FallbackQuickStart
        }
    }

    suspend fun startProgramWorkoutDraft(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
        overrideDate: String?,
    ): WorkoutSession = if (overrideDate == null) {
        repository.startProgramWorkoutDraft(program, day)
    } else {
        repository.startProgramWorkoutDraftForDate(program, day, overrideDate)
    }

    suspend fun startQuickWorkoutDraft(overrideDate: String?): WorkoutSession =
        repository.startQuickWorkoutDraft(overrideDate = overrideDate)

    suspend fun repeatWorkoutSession(sourceSession: WorkoutSession): WorkoutSession =
        repository.repeatWorkoutSession(sourceSession)

    suspend fun completeWorkoutSession(
        draft: WorkoutSession,
        notes: String?,
        sessionRpe: Int?,
        nowMs: Long,
    ): Result<WorkoutSession> = repository.completeWorkoutSession(
        draft = draft,
        notes = notes,
        sessionRpe = sessionRpe,
        nowMs = nowMs,
    )

    suspend fun cancelActiveWorkoutDraft(draftId: String?) {
        repository.cancelActiveWorkoutDraft(draftId)
    }

    suspend fun recordPostWorkoutWellbeing(
        sessionId: String,
        rating: Int?,
        skipped: Boolean,
    ) {
        repository.recordPostWorkoutWellbeing(
            sessionId = sessionId,
            rating = rating,
            skipped = skipped,
        )
    }

    fun enqueueSaveActiveDraft(draft: WorkoutSession) {
        repository.enqueueSaveActiveDraft(draft)
    }

    fun enqueueSaveRestTimerState(timer: RestTimerState?) {
        repository.enqueueSaveRestTimerState(timer)
    }

    suspend fun setRestTimerSoundEnabled(enabled: Boolean) {
        repository.setRestTimerSoundEnabled(enabled)
    }
}
