package com.formcore.feature.workouts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.RestTimerEngine
import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.WorkoutLaunchSafetyEvaluation
import com.formcore.core.domain.WorkoutsRepository
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkoutsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeWorkoutsRepository(
        initialDraft: WorkoutSession? = null,
        initialRestTimer: RestTimerState? = null,
        initialPrograms: List<WorkoutProgram> = emptyList(),
        initialCheckins: List<WellbeingCheckin> = emptyList(),
    ) : WorkoutsRepository {
        val snapshotFlow = MutableStateFlow(
            WorkoutsSnapshot(
                programs = initialPrograms,
                workoutSessions = emptyList(),
                sportSessions = emptyList(),
                weeklySchedule = DEFAULT_WEEKLY_SCHEDULE,
                equipmentList = DEFAULT_EQUIPMENT_LIST,
                userParameters = EMPTY_USER_FITNESS_PARAMETERS,
                profile = UserProfile(name = "Test", age = 27, weightKg = 76.0),
                checkins = initialCheckins,
                activeDraft = initialDraft,
                customExercises = emptyList(),
                favoriteExerciseIds = emptySet(),
                activeDirection = ActiveDirection.PROGRAMS,
                activeRestTimer = initialRestTimer,
                appSettings = AppSettings(),
            ),
        )

        val savedDrafts = mutableListOf<WorkoutSession>()
        val savedRestTimers = mutableListOf<RestTimerState?>()
        var completeCallCount = 0
        var completeGate: CompletableDeferred<Unit>? = null
        var startDraftCallCount = 0
        var cancelCallCount = 0
        val soundUpdates = mutableListOf<Boolean>()

        override fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot> = snapshotFlow
        override suspend fun ensureInitialDataSeeded() = Unit
        override suspend fun setRestTimerSoundEnabled(enabled: Boolean) {
            soundUpdates.add(enabled)
            snapshotFlow.value = snapshotFlow.value.copy(
                appSettings = snapshotFlow.value.appSettings.copy(soundOnTimerEnd = enabled),
            )
        }
        override suspend fun saveProgram(program: WorkoutProgram, makePrimaryActive: Boolean) = Unit
        override suspend fun adoptDirectionProgram(
            template: WorkoutProgram,
            syncToSchedule: Boolean,
            selectedDayIndices: List<Int>?,
        ): WorkoutProgram = template
        override suspend fun setProgramStatus(programId: String, newStatus: ProgramStatus) = Unit
        override suspend fun makeProgramPrimary(programId: String) = Unit
        override suspend fun duplicateProgram(programId: String): WorkoutProgram? = null
        override suspend fun updateProgramGoal(programId: String, newGoal: String) = Unit
        override suspend fun deleteProgram(programId: String) = Unit
        override suspend fun syncProgramToSchedule(programId: String, selectedDayIndices: List<Int>?) = Unit
        override suspend fun generateLocalProgram(params: GeneratorParams, saveImmediately: Boolean): Result<WorkoutProgram> =
            Result.failure(UnsupportedOperationException())
        override suspend fun toggleFavorite(exerciseId: String, isCurrentlyFavorite: Boolean) = Unit
        override suspend fun saveCustomExercise(exercise: ExerciseLibraryItem) = Unit
        override suspend fun deleteCustomExercise(exerciseId: String) = Unit
        override suspend fun saveEquipmentList(items: List<EquipmentItem>) = Unit
        override suspend fun resetEquipmentToDefaults() = Unit
        override suspend fun saveUserFitnessParameters(params: UserFitnessParameters) = Unit
        override fun evaluateWorkoutLaunchSafety(
            snapshot: WorkoutsSnapshot,
            day: ProgramWorkoutDay,
        ): WorkoutLaunchSafetyEvaluation = WorkoutLaunchSafetyEvaluation(
            allowed = true,
            conservativeMode = false,
            blockedExercises = emptyList(),
            safeExercises = emptyList(),
            vetoReasons = emptyList(),
            advisories = emptyList(),
        )
        override suspend fun recordStalePainConfirmationCheckin(staleAreas: List<StalePainArea>, keepPain: Boolean) = Unit

        override suspend fun startProgramWorkoutDraft(
            program: WorkoutProgram,
            day: ProgramWorkoutDay,
        ): WorkoutSession = startProgramWorkoutDraftForDate(program, day, overrideDate = null)

        override suspend fun startProgramWorkoutDraftForDate(
            program: WorkoutProgram,
            day: ProgramWorkoutDay,
            overrideDate: String?,
        ): WorkoutSession {
            startDraftCallCount += 1
            val created = WorkoutSession(
                id = "draft_new_$startDraftCallCount",
                programId = program.id,
                programName = program.name,
                programDayId = day.id,
                programDayName = day.dayName,
                name = day.dayName,
                date = overrideDate ?: "2026-11-24",
                startTime = "10:00",
                startTimestamp = 1_000_000L,
                durationMinutes = 0,
                exercises = listOf(
                    WorkoutExercise(
                        id = "ex_0",
                        exerciseId = "bench_press",
                        name = "Жим штанги лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        sets = listOf(
                            ExerciseSet(setNumber = 1, weightKg = 40.0, reps = 10, setId = "s1"),
                        ),
                    ),
                ),
                status = WorkoutSessionStatus.IN_PROGRESS,
            )
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = created, activeRestTimer = null)
            return created
        }

        override suspend fun startQuickWorkoutDraft(
            overrideDate: String?,
            customName: String,
        ): WorkoutSession {
            startDraftCallCount += 1
            val created = WorkoutSession(
                id = "draft_quick_$startDraftCallCount",
                name = customName,
                date = overrideDate ?: "2026-11-24",
                startTime = "10:00",
                startTimestamp = 1_000_000L,
                durationMinutes = 0,
                exercises = emptyList(),
                status = WorkoutSessionStatus.IN_PROGRESS,
            )
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = created, activeRestTimer = null)
            return created
        }

        override suspend fun repeatWorkoutSession(sourceSession: WorkoutSession): WorkoutSession {
            startDraftCallCount += 1
            val created = ActiveWorkoutEngine.createRepeatedWorkoutSession(
                source = sourceSession,
                todayDateIso = "2026-11-24",
                startTimeHHmm = "11:00",
                nowMs = 2_000_000L + startDraftCallCount,
            )
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = created, activeRestTimer = null)
            return created
        }

        override suspend fun saveActiveDraft(draft: WorkoutSession) {
            savedDrafts.add(draft)
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = draft)
        }

        override fun enqueueSaveActiveDraft(draft: WorkoutSession) {
            savedDrafts.add(draft)
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = draft)
        }

        override suspend fun saveRestTimerState(timer: RestTimerState?) {
            savedRestTimers.add(timer)
            snapshotFlow.value = snapshotFlow.value.copy(activeRestTimer = timer)
        }

        override fun enqueueSaveRestTimerState(timer: RestTimerState?) {
            savedRestTimers.add(timer)
            snapshotFlow.value = snapshotFlow.value.copy(activeRestTimer = timer)
        }

        override suspend fun completeWorkoutSession(
            draft: WorkoutSession,
            notes: String?,
            sessionRpe: Int?,
            nowMs: Long,
        ): Result<WorkoutSession> {
            completeCallCount += 1
            completeGate?.await()
            val completed = ActiveWorkoutEngine.finalizeCompletedSession(
                draft = draft.copy(notes = notes ?: draft.notes, sessionRpe = sessionRpe ?: draft.sessionRpe),
                historicalSessions = snapshotFlow.value.workoutSessions,
                profileWeightKg = snapshotFlow.value.profile?.weightKg,
                endTimestampMs = nowMs,
                endTimeFormatted = "10:30",
            )
            completed.onSuccess { session ->
                snapshotFlow.value = snapshotFlow.value.copy(
                    workoutSessions = listOf(session) + snapshotFlow.value.workoutSessions,
                    activeDraft = null,
                    activeRestTimer = null,
                )
            }
            return completed
        }

        var cancelGate: CompletableDeferred<Unit>? = null

        override suspend fun cancelActiveWorkoutDraft(draftId: String?) {
            cancelCallCount += 1
            cancelGate?.await()
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = null, activeRestTimer = null)
        }

        override suspend fun recordPostWorkoutWellbeing(
            sessionId: String,
            rating: Int?,
            skipped: Boolean,
        ): Result<WorkoutSession> = Result.failure(UnsupportedOperationException())
    }

    private fun sampleDraft(
        completed: Boolean = true,
        weightKg: Double? = 40.0,
        reps: Int = 10,
        startTimestamp: Long? = System.currentTimeMillis() - 60_000L,
        pausedAt: Long? = null,
    ): WorkoutSession = WorkoutSession(
        id = "draft_1",
        name = "Тренировка груди",
        date = "2026-11-24",
        startTime = "10:00",
        startTimestamp = startTimestamp,
        pausedAtTimestamp = pausedAt,
        durationMinutes = 0,
        exercises = listOf(
            WorkoutExercise(
                id = "ex_0",
                exerciseId = "bench_press",
                name = "Жим штанги лёжа",
                targetMuscle = MuscleGroup.CHEST,
                requiredEquipment = EquipmentCategory.BARBELL,
                restSeconds = 90,
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = weightKg, reps = reps, completed = completed, setId = "set_a"),
                ),
            ),
            WorkoutExercise(
                id = "ex_1",
                exerciseId = "barbell_row",
                name = "Тяга штанги в наклоне",
                targetMuscle = MuscleGroup.LATS,
                requiredEquipment = EquipmentCategory.BARBELL,
                restSeconds = 60,
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = 50.0, reps = 10, completed = false, setId = "set_b"),
                ),
            ),
        ),
        status = WorkoutSessionStatus.IN_PROGRESS,
    )

    private fun sampleProgram(): WorkoutProgram {
        val day = ProgramWorkoutDay(
            id = "day_1",
            dayName = "Новая тренировка",
            exercises = listOf(
                ProgramExerciseTemplate(
                    exerciseId = "bench_press",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = 1,
                    reps = 10,
                ),
            ),
        )
        return WorkoutProgram(
            id = "prog_1",
            name = "Силовая",
            description = "Тест",
            goal = "Сила",
            daysPerWeek = 3,
            workouts = listOf(day),
            createdAt = "2026-11-24",
        )
    }

    @Test
    fun `notes edit followed immediately by finish cancels debounced autosave and double-finish is blocked`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeWorkoutsRepository(initialDraft = sampleDraft(pausedAt = 1_000_000L))
        repo.completeGate = gate
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onResumeActiveDraft()
        runCurrent()
        vm.onUpdateWorkoutNotes("Черновая заметка")
        vm.onConfirmFinishWorkout("Финальная заметка", sessionRpe = 8)
        // Second rapid tap while finish is saving
        vm.onConfirmFinishWorkout("Повторная заметка", sessionRpe = 9)
        runCurrent()

        assertTrue(vm.uiState.value.activePlayerState?.isSavingFinish == true)
        // Advance past AUTOSAVE_DEBOUNCE_MS while completion is in flight
        advanceTimeBy(500L)
        runCurrent()
        assertEquals(0, repo.savedDrafts.size)

        gate.complete(Unit)
        runCurrent()

        assertEquals(1, repo.completeCallCount)
        assertNull(vm.uiState.value.activeDraft)
        assertFalse(vm.uiState.value.isPlayerOpen)
        assertNotNull(vm.uiState.value.completedSummarySession)
        assertEquals(0, repo.savedDrafts.size)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `cancel workout cancels debounced autosave and prevents late restoration`() = runTest {
        val repo = FakeWorkoutsRepository(initialDraft = sampleDraft(pausedAt = 1_000_000L))
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onUpdateWorkoutNotes("Несохранённая заметка")
        vm.onConfirmCancelWorkout()
        advanceTimeBy(500L)
        runCurrent()

        assertEquals(1, repo.cancelCallCount)
        assertEquals(0, repo.savedDrafts.size)
        assertNull(vm.uiState.value.activeDraft)
        assertFalse(vm.uiState.value.isPlayerOpen)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `process death SavedStateHandle restores open player at saved exercise index`() = runTest {
        val repo = FakeWorkoutsRepository(initialDraft = sampleDraft(pausedAt = 1_000_000L))
        val savedState = SavedStateHandle(
            mapOf(
                "active_player_open" to true,
                "selected_exercise_index" to 1,
            ),
        )
        val vm = WorkoutsViewModel(repo, savedState, mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertTrue(vm.uiState.value.isPlayerOpen)
        assertEquals(1, vm.uiState.value.activePlayerState?.selectedExerciseIndex)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `skip and expiration of rest timer clear timer without resurrection and emit RestTimerFinished`() = runTest {
        val now = System.currentTimeMillis()
        val activeTimer = RestTimerState(
            totalSeconds = 60,
            endTimestampMs = now + 60_000L,
            exerciseId = "bench_press",
            exerciseName = "Жим",
        )
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(pausedAt = now),
            initialRestTimer = activeTimer,
        )
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val effects = mutableListOf<ActiveWorkoutEffect>()
        val uiCollector = backgroundScope.launch { vm.uiState.collect {} }
        val timersCollector = backgroundScope.launch { vm.timersState.collect {} }
        val fxCollector = backgroundScope.launch { vm.effects.collect { effects.add(it) } }
        runCurrent()

        vm.onResumeActiveDraft()
        runCurrent()
        assertNotNull(vm.uiState.value.activePlayerState?.restTimer)

        vm.onSkipRestTimer()
        runCurrent()
        assertNull(vm.uiState.value.activePlayerState?.restTimer)

        // Because localRestTimerState is Cleared, stale snapshot emission does NOT resurrect restTimer
        repo.snapshotFlow.value = repo.snapshotFlow.value.copy(activeRestTimer = activeTimer)
        runCurrent()
        assertNull(vm.uiState.value.activePlayerState?.restTimer)

        // Hydrating an already-expired rest timer clears it immediately and does not show stale timer
        val expiredTimer = RestTimerState(
            totalSeconds = 30,
            endTimestampMs = now - 5_000L,
            exerciseId = "bench_press",
            exerciseName = "Жим",
        )
        val expiredRepo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(pausedAt = now),
            initialRestTimer = expiredTimer,
        )
        val expiredVm = WorkoutsViewModel(expiredRepo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val expiredCollector = backgroundScope.launch { expiredVm.uiState.collect {} }
        val expiredTimersCollector = backgroundScope.launch { expiredVm.timersState.collect {} }
        runCurrent()
        expiredVm.onResumeActiveDraft()
        runCurrent()
        assertNull(expiredVm.uiState.value.activePlayerState?.restTimer)
        assertEquals(listOf<RestTimerState?>(null), expiredRepo.savedRestTimers)
        expiredCollector.cancel()
        expiredTimersCollector.cancel()
        expiredVm.viewModelScope.cancel()

        uiCollector.cancel()
        timersCollector.cancel()
        fxCollector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `double confirm replace draft launches only a single workout`() = runTest {
        val prog = sampleProgram()
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(pausedAt = 1_000_000L),
            initialPrograms = listOf(prog),
        )
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onAttemptLaunchWorkout(
            WorkoutLaunchPreviewState(
                program = prog,
                day = prog.workouts.first(),
                safetyEvaluation = repo.evaluateWorkoutLaunchSafety(repo.snapshotFlow.value, prog.workouts.first()),
                weightRecommendations = emptyMap(),
            ),
        )
        runCurrent()
        assertNotNull(vm.uiState.value.pendingReplaceDraftRequest)

        vm.onConfirmReplaceDraftAndStartNew()
        vm.onConfirmReplaceDraftAndStartNew()
        runCurrent()

        assertEquals(1, repo.cancelCallCount)
        assertEquals(1, repo.startDraftCallCount)
        assertNull(vm.uiState.value.pendingReplaceDraftRequest)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `SafetyGuard rollback works even when baselineBestWeightKg is zero`() = runTest {
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(completed = false, weightKg = null, reps = 10, pausedAt = 1_000_000L),
            initialCheckins = listOf(
                WellbeingCheckin(
                    id = "chk_pain",
                    date = "2026-11-24",
                    painByMuscle = mapOf(MuscleGroup.CHEST to 8),
                    createdAt = 1_000_000L,
                ),
            ),
        )
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        // No history -> baselineBestWeightKg == 0.0, chest pain 8 -> hard veto (cannot override)
        vm.onResumeActiveDraft()
        vm.onWeightInputChanged(0, 0, 50.0)
        vm.onCommitSetWeight(0, 0)
        runCurrent()

        val rolledBackWeight = vm.uiState.value.activeDraft!!.exercises[0].sets[0].weightKg
        assertNull(rolledBackWeight)
        assertNotNull(vm.uiState.value.activePlayerState?.safetyVetoBanner)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `confirming weight jump allows completing the set immediately without re-prompting`() = runTest {
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(completed = false, weightKg = 20.0, reps = 10, pausedAt = 1_000_000L),
        )
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onResumeActiveDraft()
        vm.onWeightInputChanged(0, 0, 60.0) // +200% over 20kg -> confirmation required
        vm.onCommitSetWeight(0, 0)
        runCurrent()

        assertNotNull(vm.uiState.value.activePlayerState?.pendingWeightConfirmation)
        vm.onConfirmPendingWeightJump()
        runCurrent()
        assertNull(vm.uiState.value.activePlayerState?.pendingWeightConfirmation)

        vm.onToggleSetComplete(0, 0)
        runCurrent()

        assertNull(vm.uiState.value.activePlayerState?.pendingWeightConfirmation)
        assertTrue(vm.uiState.value.activeDraft!!.exercises[0].sets[0].completed)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `updating active rest timer preset does not overwrite exercise restSeconds`() = runTest {
        val repo = FakeWorkoutsRepository(initialDraft = sampleDraft(pausedAt = 1_000_000L))
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        val timersCollector = backgroundScope.launch { vm.timersState.collect {} }
        runCurrent()

        vm.onResumeActiveDraft()
        vm.onStartRestTimer(1) // Exercise 1 restSeconds = 60
        vm.onSetRestTimerPreset(180, null)
        runCurrent()

        assertEquals(180, vm.uiState.value.activePlayerState?.restTimer?.totalSeconds)
        assertEquals(90, vm.uiState.value.activeDraft!!.exercises[0].restSeconds)
        assertEquals(60, vm.uiState.value.activeDraft!!.exercises[1].restSeconds)

        vm.onStartExerciseRestTimerWithDuration(0, 120)
        runCurrent()
        assertEquals(120, vm.uiState.value.activeDraft!!.exercises[0].restSeconds)
        assertEquals(120, vm.uiState.value.activePlayerState?.restTimer?.totalSeconds)
        collector.cancel()
        timersCollector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `removing exercise resets deletedSetUndo and RPE updates persist in draft`() = runTest {
        val draftWithTwoSets = sampleDraft(pausedAt = 1_000_000L).let { d ->
            val ex0 = d.exercises[0].copy(
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = 40.0, reps = 10, setId = "s1"),
                    ExerciseSet(setNumber = 2, weightKg = 40.0, reps = 10, setId = "s2"),
                ),
            )
            d.copy(exercises = listOf(ex0, d.exercises[1]))
        }
        val repo = FakeWorkoutsRepository(initialDraft = draftWithTwoSets)
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onResumeActiveDraft()
        vm.onDeleteSet(0, 0)
        runCurrent()
        assertNotNull(vm.uiState.value.activePlayerState?.deletedSetUndo)

        vm.onRemoveExerciseFromActiveWorkout(0)
        runCurrent()
        assertNull(vm.uiState.value.activePlayerState?.deletedSetUndo)

        vm.onUpdateWorkoutSessionRpe(9)
        runCurrent()
        assertEquals(9, vm.uiState.value.activeDraft?.sessionRpe)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `clearing weight to null preserves knownBaseWeightBySetKey so SafetyGuard cannot be bypassed`() = runTest {
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(completed = false, weightKg = 20.0, reps = 10, pausedAt = 1_000_000L),
        )
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onResumeActiveDraft()
        vm.onWeightInputChanged(0, 0, null)
        assertEquals(WeightCommitResult.PASSED, vm.onCommitSetWeight(0, 0))

        vm.onWeightInputChanged(0, 0, 80.0)
        val commitResult = vm.onCommitSetWeight(0, 0)
        runCurrent()

        assertEquals(WeightCommitResult.REQUIRES_CONFIRMATION, commitResult)
        assertNotNull(vm.uiState.value.activePlayerState?.pendingWeightConfirmation)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `rest timer ticker uses nowProvider and emits RestTimerFinished upon expiration`() = runTest {
        var fakeNow = 1_000_000L
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(pausedAt = 1_000_000L),
            initialRestTimer = RestTimerState(
                totalSeconds = 10,
                endTimestampMs = 1_010_000L,
                exerciseId = "bench_press",
                exerciseName = "Жим",
            ),
        )
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            nowProvider = { fakeNow },
        )
        val effects = mutableListOf<ActiveWorkoutEffect>()
        val uiCollector = backgroundScope.launch { vm.uiState.collect {} }
        val timersCollector = backgroundScope.launch { vm.timersState.collect {} }
        val fxCollector = backgroundScope.launch { vm.effects.collect { effects.add(it) } }
        try {
            runCurrent()

            vm.onResumeActiveDraft()
            runCurrent()
            assertNotNull(vm.uiState.value.activePlayerState?.restTimer)

            fakeNow = 1_010_500L
            advanceTimeBy(1_000L)
            runCurrent()

            assertNull(vm.uiState.value.activePlayerState?.restTimer)
            assertTrue(effects.contains(ActiveWorkoutEffect.RestTimerFinished))
        } finally {
            uiCollector.cancel()
            timersCollector.cancel()
            fxCollector.cancel()
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `active rest timer tracks monotonic elapsedRealtimeProvider even when wall clock shifts and does not spam uiState`() = runTest {
        var fakeWallNow = 2_000_000L
        var fakeMonoNow = 10_000L
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(startTimestamp = fakeWallNow - 60_000L, pausedAt = null),
        )
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            nowProvider = { fakeWallNow },
            elapsedRealtimeProvider = { fakeMonoNow },
        )
        val effects = mutableListOf<ActiveWorkoutEffect>()
        var uiEmissions = 0
        val uiCollector = backgroundScope.launch { vm.uiState.collect { uiEmissions++ } }
        val timersCollector = backgroundScope.launch { vm.timersState.collect {} }
        val fxCollector = backgroundScope.launch { vm.effects.collect { effects.add(it) } }
        try {
            runCurrent()

            vm.onResumeActiveDraft()
            vm.onSetRestTimerPreset(seconds = 30)
            runCurrent()
            assertEquals(30, vm.timersState.value.restRemainingSeconds)
            val emissionsBeforeTicks = uiEmissions

            // Jump wall clock ahead by 1 hour while monotonic uptime advances only 5 seconds
            fakeWallNow += 3_600_000L
            fakeMonoNow += 5_000L
            advanceTimeBy(1_000L)
            runCurrent()

            assertEquals(25, vm.timersState.value.restRemainingSeconds)
            assertEquals(emissionsBeforeTicks, uiEmissions)
            assertTrue(effects.isEmpty())

            // Advance monotonic uptime past remaining 25s
            fakeMonoNow += 25_000L
            advanceTimeBy(1_000L)
            runCurrent()

            assertNull(vm.uiState.value.activePlayerState?.restTimer)
            assertTrue(effects.contains(ActiveWorkoutEffect.RestTimerFinished))
        } finally {
            uiCollector.cancel()
            timersCollector.cancel()
            fxCollector.cancel()
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `in-flight cancel blocks concurrent finish workout`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val repo = FakeWorkoutsRepository(initialDraft = sampleDraft(pausedAt = 1_000_000L))
        repo.cancelGate = gate
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onResumeActiveDraft()
        vm.onConfirmCancelWorkout()
        vm.onConfirmFinishWorkout("Не должно сохраниться", sessionRpe = 7)
        runCurrent()

        assertEquals(0, repo.completeCallCount)
        gate.complete(Unit)
        runCurrent()

        assertEquals(1, repo.cancelCallCount)
        assertEquals(0, repo.completeCallCount)
        assertNull(vm.uiState.value.activeDraft)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `external QuickStart launches active player for specified date`() = runTest {
        val repo = FakeWorkoutsRepository()
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.handleExternalRequest(
            WorkoutsExternalRequest.QuickStart(
                requestId = 1L,
                dateIso = "2026-11-20",
            ),
        )
        runCurrent()

        assertTrue(vm.uiState.value.isPlayerOpen)
        assertEquals("2026-11-20", vm.uiState.value.activeDraft?.date)
        assertEquals("Свободная тренировка", vm.uiState.value.activeDraft?.name)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `external StartPlannedWorkout opens preview with override date for selected program day`() = runTest {
        val program = WorkoutProgram(
            id = "prog_1",
            name = "База",
            description = "",
            goal = "Сила",
            daysPerWeek = 2,
            workouts = listOf(
                ProgramWorkoutDay(id = "day_1", dayName = "День 1"),
                ProgramWorkoutDay(id = "day_2", dayName = "День 2"),
            ),
            createdAt = "2026-11-20",
            status = ProgramStatus.ACTIVE,
        )
        val repo = FakeWorkoutsRepository(initialPrograms = listOf(program))
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.handleExternalRequest(
            WorkoutsExternalRequest.StartPlannedWorkout(
                requestId = 2L,
                programId = "prog_1",
                dayId = "day_2",
                dateIso = "2026-11-22",
            ),
        )
        runCurrent()

        val preview = vm.uiState.value.launchPreview
        assertNotNull(preview)
        assertEquals("prog_1", preview?.program?.id)
        assertEquals("day_2", preview?.day?.id)
        assertEquals("2026-11-22", preview?.overrideDate)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `rootOverlayState exposes default vibrate and sound timer settings`() = runTest {
        val repo = FakeWorkoutsRepository()
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.rootOverlayState.collect {} }
        runCurrent()

        assertTrue(vm.rootOverlayState.value.vibrateOnTimerEnd)
        assertTrue(vm.rootOverlayState.value.soundOnTimerEnd)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `onRepeatWorkout opens player with copied exercises and leaves source untouched`() = runTest {
        val source = WorkoutSession(
            id = "past_1",
            name = "Ноги",
            date = "2026-11-10",
            startTime = "18:00",
            durationMinutes = 55,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_old_1",
                    exerciseId = "squat",
                    name = "Приседания",
                    targetMuscle = MuscleGroup.QUADS,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 8, completed = true, setId = "s_old_1"),
                    ),
                ),
            ),
        )
        val repo = FakeWorkoutsRepository()
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onRepeatWorkout(source)
        runCurrent()

        val draft = vm.uiState.value.activeDraft
        assertNotNull(draft)
        assertTrue(vm.uiState.value.isPlayerOpen)
        assertEquals("2026-11-24", draft?.date)
        assertEquals("Ноги", draft?.name)
        assertEquals(100.0, draft?.exercises?.first()?.sets?.first()?.weightKg)
        assertEquals(8, draft?.exercises?.first()?.sets?.first()?.reps)
        assertTrue(draft?.exercises?.first()?.sets?.first()?.completed == false)
        assertTrue(source.exercises.first().sets.first().completed)
        assertEquals("2026-11-10", source.date)
        collector.cancel()
        vm.viewModelScope.cancel()
    }

    @Test
    fun `onToggleRestTimerSound persists through repository and updates rootOverlayState`() = runTest {
        val repo = FakeWorkoutsRepository()
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.rootOverlayState.collect {} }
        try {
            runCurrent()
            assertTrue(vm.rootOverlayState.value.soundOnTimerEnd)

            vm.onToggleRestTimerSound()
            runCurrent()
            assertFalse(vm.rootOverlayState.value.soundOnTimerEnd)
            assertEquals(listOf(false), repo.soundUpdates)

            vm.onToggleRestTimerSound()
            runCurrent()
            assertTrue(vm.rootOverlayState.value.soundOnTimerEnd)
            assertEquals(listOf(false, true), repo.soundUpdates)
        } finally {
            collector.cancel()
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `onAppForegroundChanged false pauses foreground expiry and true clears expired timer silently`() = runTest {
        var fakeWallNow = 5_000_000L
        var fakeMonoNow = 100_000L
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(startTimestamp = fakeWallNow - 60_000L, pausedAt = null),
        )
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            nowProvider = { fakeWallNow },
            elapsedRealtimeProvider = { fakeMonoNow },
        )
        val effects = mutableListOf<ActiveWorkoutEffect>()
        val uiCollector = backgroundScope.launch { vm.uiState.collect {} }
        val timersCollector = backgroundScope.launch { vm.timersState.collect {} }
        val fxCollector = backgroundScope.launch { vm.effects.collect { effects.add(it) } }
        try {
            runCurrent()
            vm.onResumeActiveDraft()
            vm.onSetRestTimerPreset(seconds = 10)
            runCurrent()
            assertNotNull(vm.uiState.value.activePlayerState?.restTimer)

            vm.onAppForegroundChanged(false)
            fakeWallNow += 15_000L
            fakeMonoNow += 15_000L
            advanceTimeBy(3_000L)
            runCurrent()

            // Ticker paused in background: foreground must not emit RestTimerFinished
            assertTrue(effects.isEmpty())

            // On return to foreground after expiry, clear silently so AlarmReceiver does not duplicate alert
            vm.onAppForegroundChanged(true)
            runCurrent()

            assertNull(vm.uiState.value.activePlayerState?.restTimer)
            assertTrue(effects.isEmpty())
            assertTrue(repo.savedRestTimers.contains(null))
        } finally {
            uiCollector.cancel()
            timersCollector.cancel()
            fxCollector.cancel()
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `repeated expiry ticks for same timer endTimestampMs emit RestTimerFinished only once`() = runTest {
        var fakeWallNow = 3_000_000L
        var fakeMonoNow = 50_000L
        val repo = FakeWorkoutsRepository(
            initialDraft = sampleDraft(startTimestamp = fakeWallNow - 60_000L, pausedAt = null),
        )
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            nowProvider = { fakeWallNow },
            elapsedRealtimeProvider = { fakeMonoNow },
        )
        val effects = mutableListOf<ActiveWorkoutEffect>()
        val uiCollector = backgroundScope.launch { vm.uiState.collect {} }
        val timersCollector = backgroundScope.launch { vm.timersState.collect {} }
        val fxCollector = backgroundScope.launch { vm.effects.collect { effects.add(it) } }
        try {
            runCurrent()
            vm.onResumeActiveDraft()
            vm.onSetRestTimerPreset(seconds = 5)
            runCurrent()

            fakeWallNow += 6_000L
            fakeMonoNow += 6_000L
            advanceTimeBy(1_000L)
            runCurrent()

            // Extra ticks and foreground resume after expiration must not re-emit RestTimerFinished
            advanceTimeBy(3_000L)
            vm.onAppForegroundChanged(true)
            runCurrent()

            assertEquals(1, effects.count { it == ActiveWorkoutEffect.RestTimerFinished })
        } finally {
            uiCollector.cancel()
            timersCollector.cancel()
            fxCollector.cancel()
            vm.viewModelScope.cancel()
        }
    }

    @Test
    fun `onSetRirChanged onSetRpeChanged and onSetTypeChanged update draft and sanitize out-of-range values to null`() = runTest {
        val repo = FakeWorkoutsRepository(initialDraft = sampleDraft())
        val vm = WorkoutsViewModel(repo, SavedStateHandle(), mainDispatcherRule.testDispatcher)
        val uiCollector = backgroundScope.launch { vm.uiState.collect {} }
        try {
            runCurrent()
            vm.onResumeActiveDraft()
            runCurrent()

            vm.onSetTypeChanged(0, 0, SetType.FAILURE)
            vm.onSetRirChanged(0, 0, 0)
            vm.onSetRpeChanged(0, 0, 1)
            runCurrent()

            val minValidSet = vm.uiState.value.activeDraft?.exercises?.firstOrNull()?.sets?.firstOrNull()
            assertNotNull(minValidSet)
            assertEquals(SetType.FAILURE, minValidSet?.setType)
            assertEquals(0, minValidSet?.rir)
            assertEquals(1, minValidSet?.rpe)

            vm.onSetRirChanged(0, 0, 10)
            vm.onSetRpeChanged(0, 0, 10)
            runCurrent()

            val maxValidSet = vm.uiState.value.activeDraft?.exercises?.firstOrNull()?.sets?.firstOrNull()
            assertEquals(10, maxValidSet?.rir)
            assertEquals(10, maxValidSet?.rpe)

            vm.onSetRirChanged(0, 0, -1)
            vm.onSetRpeChanged(0, 0, 11)
            runCurrent()

            val lowHighInvalidSet = vm.uiState.value.activeDraft?.exercises?.firstOrNull()?.sets?.firstOrNull()
            assertNull(lowHighInvalidSet?.rir)
            assertNull(lowHighInvalidSet?.rpe)

            vm.onSetRirChanged(0, 0, 2)
            vm.onSetRpeChanged(0, 0, 8)
            runCurrent()
            vm.onSetRirChanged(0, 0, 11)
            vm.onSetRpeChanged(0, 0, 0)
            runCurrent()

            val highLowInvalidSet = vm.uiState.value.activeDraft?.exercises?.firstOrNull()?.sets?.firstOrNull()
            assertNull(highLowInvalidSet?.rir)
            assertNull(highLowInvalidSet?.rpe)

            vm.onSetRirChanged(0, 0, 3)
            vm.onSetRpeChanged(0, 0, 7)
            runCurrent()
            vm.onSetRirChanged(0, 0, null)
            vm.onSetRpeChanged(0, 0, null)
            runCurrent()

            val clearedSet = vm.uiState.value.activeDraft?.exercises?.firstOrNull()?.sets?.firstOrNull()
            assertNull(clearedSet?.rir)
            assertNull(clearedSet?.rpe)
        } finally {
            uiCollector.cancel()
            vm.viewModelScope.cancel()
        }
    }
}
