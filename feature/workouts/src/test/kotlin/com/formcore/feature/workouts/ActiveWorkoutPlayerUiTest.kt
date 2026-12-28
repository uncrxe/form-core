package com.formcore.feature.workouts

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.GeneratorParams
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
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ActiveWorkoutPlayerUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var activeVm: WorkoutsViewModel? = null

    @After
    fun tearDown() {
        activeVm?.viewModelScope?.cancel()
        activeVm = null
    }

    private class FakePlayerRepository(initialDraft: WorkoutSession) : WorkoutsRepository {
        val snapshotFlow = MutableStateFlow(
            WorkoutsSnapshot(
                programs = emptyList(),
                workoutSessions = emptyList(),
                sportSessions = emptyList(),
                weeklySchedule = DEFAULT_WEEKLY_SCHEDULE,
                equipmentList = DEFAULT_EQUIPMENT_LIST,
                userParameters = EMPTY_USER_FITNESS_PARAMETERS,
                profile = UserProfile(name = "Атлет", age = 27, weightKg = 78.0),
                checkins = emptyList(),
                activeDraft = initialDraft,
                customExercises = emptyList(),
                favoriteExerciseIds = emptySet(),
                activeDirection = ActiveDirection.PROGRAMS,
                activeRestTimer = null,
                appSettings = AppSettings(
                    compoundWeightStepKg = 2.5,
                    autoRestTimer = true,
                    vibrateOnTimerEnd = false,
                ),
            ),
        )

        override fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot> = snapshotFlow
        override suspend fun ensureInitialDataSeeded() = Unit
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
        override suspend fun startProgramWorkoutDraft(program: WorkoutProgram, day: ProgramWorkoutDay): WorkoutSession =
            snapshotFlow.value.activeDraft!!
        override suspend fun startProgramWorkoutDraftForDate(
            program: WorkoutProgram,
            day: ProgramWorkoutDay,
            overrideDate: String?,
        ): WorkoutSession = snapshotFlow.value.activeDraft!!
        override suspend fun startQuickWorkoutDraft(overrideDate: String?, customName: String): WorkoutSession =
            snapshotFlow.value.activeDraft!!
        override suspend fun repeatWorkoutSession(sourceSession: WorkoutSession): WorkoutSession =
            ActiveWorkoutEngine.createRepeatedWorkoutSession(
                source = sourceSession,
                todayDateIso = "2026-11-25",
                startTimeHHmm = "10:00",
                nowMs = 2_000_000L,
            ).also { repeated ->
                snapshotFlow.value = snapshotFlow.value.copy(activeDraft = repeated, activeRestTimer = null)
            }
        override suspend fun saveActiveDraft(draft: WorkoutSession) {
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = draft)
        }
        override fun enqueueSaveActiveDraft(draft: WorkoutSession) {
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = draft)
        }
        override suspend fun saveRestTimerState(timer: RestTimerState?) {
            snapshotFlow.value = snapshotFlow.value.copy(activeRestTimer = timer)
        }
        override fun enqueueSaveRestTimerState(timer: RestTimerState?) {
            snapshotFlow.value = snapshotFlow.value.copy(activeRestTimer = timer)
        }
        override suspend fun completeWorkoutSession(
            draft: WorkoutSession,
            notes: String?,
            sessionRpe: Int?,
            nowMs: Long,
        ): Result<WorkoutSession> = ActiveWorkoutEngine.finalizeCompletedSession(
            draft = draft,
            historicalSessions = snapshotFlow.value.workoutSessions,
            profileWeightKg = 78.0,
            endTimestampMs = nowMs,
            endTimeFormatted = "11:00",
        )
        override suspend fun cancelActiveWorkoutDraft(draftId: String?) {
            snapshotFlow.value = snapshotFlow.value.copy(activeDraft = null, activeRestTimer = null)
        }
        override suspend fun recordPostWorkoutWellbeing(
            sessionId: String,
            rating: Int?,
            skipped: Boolean,
        ): Result<WorkoutSession> = Result.failure(UnsupportedOperationException())
    }

    @Test
    fun adjustWeightReps_completeSetStartsRestTimer_andSkipDismissesTimer() {
        val initialDraft = WorkoutSession(
            id = "draft_ui_1",
            name = "Грудь и спина",
            date = "2026-11-24",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            pausedAtTimestamp = 1_060_000L, // paused stopwatch keeps clock deterministic in UI test
            durationMinutes = 0,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_0",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    restSeconds = 90,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 10, completed = false, setId = "s1"),
                        ExerciseSet(setNumber = 2, weightKg = 60.0, reps = 10, completed = false, setId = "s2"),
                    ),
                ),
            ),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val repo = FakePlayerRepository(initialDraft)
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(mapOf("active_player_open" to true)),
            computeDispatcher = Dispatchers.Unconfined,
        )
        activeVm = vm

        composeRule.setContent {
            FormTheme {
                ActiveWorkoutPlayerOverlay(
                    viewModel = vm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.activePlayerState != null
        }

        composeRule.onNodeWithTag("workout_ex_0_weight_value")
            .assertTextEquals("60")
        composeRule.onNodeWithTag("workout_ex_0_reps_value")
            .assertTextEquals("10")

        // Increase weight (+2.5 kg) and reps (+1)
        composeRule.onNodeWithTag("workout_ex_0_weight_plus").performClick()
        composeRule.onNodeWithTag("workout_ex_0_reps_plus").performClick()
        composeRule.waitForIdle()

        val updatedSet = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets?.first()
        assertEquals(62.5, updatedSet?.weightKg ?: 0.0, 0.01)
        assertEquals(11, updatedSet?.reps)

        // Complete set 1 -> verifies completed flag & rest timer card appears
        composeRule.onNodeWithTag("workout_ex_0_set_0_toggle").performClick()
        composeRule.waitForIdle()

        val completedSet = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets?.first()
        assertTrue(completedSet?.completed == true)
        assertNotNull(vm.uiState.value.activePlayerState?.restTimer)
        composeRule.onNodeWithTag("active_rest_timer_card").assertIsDisplayed()

        // Skip rest timer -> rest timer card disappears
        composeRule.onNodeWithTag("active_rest_timer_skip").performClick()
        composeRule.waitForIdle()

        assertNull(vm.uiState.value.activePlayerState?.restTimer)
        composeRule.onNodeWithTag("active_rest_timer_card").assertDoesNotExist()
    }

    @Test
    fun emptyHistoryInlineEntry_addSetCopiesPrevious_andPrimaryCompleteStartsRestTimer() {
        val initialDraft = WorkoutSession(
            id = "draft_ui_2",
            name = "Свободная",
            date = "2026-11-24",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            pausedAtTimestamp = 1_060_000L,
            durationMinutes = 0,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_0",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    restSeconds = 90,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = null, reps = 0, completed = false, setId = "s1"),
                    ),
                ),
            ),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val repo = FakePlayerRepository(initialDraft)
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(mapOf("active_player_open" to true)),
            computeDispatcher = Dispatchers.Unconfined,
        )
        activeVm = vm

        composeRule.setContent {
            FormTheme {
                ActiveWorkoutPlayerOverlay(
                    viewModel = vm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.activePlayerState != null
        }

        // No history -> fields stay empty (no invented defaults)
        composeRule.onNodeWithTag("workout_ex_0_weight_value").assertTextEquals("")
        composeRule.onNodeWithTag("workout_ex_0_reps_value").assertTextEquals("")

        // Direct inline input without opening any dialog
        composeRule.onNodeWithTag("workout_ex_0_weight_value").performTextInput("52,5")
        composeRule.onNodeWithTag("workout_ex_0_reps_value").performTextInput("8")
        composeRule.waitForIdle()

        val editedSet = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets?.first()
        assertEquals(52.5, editedSet?.weightKg ?: 0.0, 0.01)
        assertEquals(8, editedSet?.reps)

        // "+" adds a new set copying weight and reps of the previous set
        composeRule.onNodeWithTag("workout_ex_0_add_set").performClick()
        composeRule.waitForIdle()

        val setsAfterAdd = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets.orEmpty()
        assertEquals(2, setsAfterAdd.size)
        assertEquals(52.5, setsAfterAdd[1].weightKg ?: 0.0, 0.01)
        assertEquals(8, setsAfterAdd[1].reps)

        // Primary 1-tap complete button saves set and starts rest timer
        composeRule.onNodeWithTag("workout_ex_0_complete_active_set").performClick()
        composeRule.waitForIdle()

        val firstSetAfterDone = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets?.first()
        assertTrue(firstSetAfterDone?.completed == true)
        assertEquals(90, vm.uiState.value.activePlayerState?.restTimer?.totalSeconds)
        composeRule.onNodeWithTag("active_rest_timer_card").assertIsDisplayed()
    }

    @Test
    fun pickWeightRecommendation_showsHintAndEmptyWeight_andClearsAutoFillOnInput() {
        val initialDraft = WorkoutSession(
            id = "draft_ui_pick",
            name = "Силовая",
            date = "2026-11-24",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            pausedAtTimestamp = 1_060_000L,
            durationMinutes = 0,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_pick",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    restSeconds = 90,
                    sets = listOf(
                        ExerciseSet(
                            setNumber = 1,
                            weightKg = null,
                            reps = 10,
                            completed = false,
                            isAutoFilled = true,
                            setId = "s_pick",
                        ),
                    ),
                ),
            ),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val repo = FakePlayerRepository(initialDraft)
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(mapOf("active_player_open" to true)),
            computeDispatcher = Dispatchers.Unconfined,
        )
        activeVm = vm

        composeRule.setContent {
            FormTheme {
                ActiveWorkoutPlayerOverlay(
                    viewModel = vm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.activePlayerState != null
        }

        composeRule.onNodeWithTag("workout_ex_0_weight_value").assertTextEquals("")
        composeRule.onNodeWithTag("workout_ex_0_reps_value").assertTextEquals("10")
        composeRule.onNodeWithTag("workout_ex_0_weight_hint")
            .assertIsDisplayed()
            .assertTextEquals("Подберите вес один раз, он запомнится")

        composeRule.onNodeWithTag("workout_ex_0_weight_value").performTextInput("50")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workout_ex_0_weight_hint").assertDoesNotExist()
        val editedPickSet = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets?.first()
        assertEquals(50.0, editedPickSet?.weightKg ?: 0.0, 0.01)
        assertFalse(editedPickSet?.isAutoFilled == true)
    }

    @Test
    fun recommendedValues_clearAutoFillFlagOnOneTapComplete() {
        val initialDraft = WorkoutSession(
            id = "draft_ui_rec",
            name = "Силовая",
            date = "2026-11-24",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            pausedAtTimestamp = 1_060_000L,
            durationMinutes = 0,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_rec",
                    exerciseId = "barbell_row_bent_over",
                    name = "Тяга штанги в наклоне",
                    targetMuscle = MuscleGroup.LATS,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    restSeconds = 90,
                    sets = listOf(
                        ExerciseSet(
                            setNumber = 1,
                            weightKg = 55.0,
                            reps = 10,
                            completed = false,
                            isAutoFilled = true,
                            setId = "s_rec",
                        ),
                    ),
                ),
            ),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val repo = FakePlayerRepository(initialDraft)
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(mapOf("active_player_open" to true)),
            computeDispatcher = Dispatchers.Unconfined,
        )
        activeVm = vm

        composeRule.setContent {
            FormTheme {
                ActiveWorkoutPlayerOverlay(
                    viewModel = vm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.activePlayerState != null
        }

        composeRule.onNodeWithTag("workout_ex_0_weight_value").assertTextEquals("55")
        composeRule.onNodeWithTag("workout_ex_0_reps_value").assertTextEquals("10")
        composeRule.onNodeWithTag("workout_ex_0_weight_hint").assertDoesNotExist()

        composeRule.onNodeWithTag("workout_ex_0_complete_active_set").performClick()
        composeRule.waitForIdle()

        val confirmedRecSet = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets?.first()
        assertTrue(confirmedRecSet?.completed == true)
        assertFalse(confirmedRecSet?.isAutoFilled == true)
    }

    @Test
    fun setTypeRirRpe_andEditingCompletedSet_persistInDraftWithoutInventingValues() {
        val initialDraft = WorkoutSession(
            id = "draft_ui_effort",
            name = "Силовая RIR/RPE",
            date = "2026-11-25",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            pausedAtTimestamp = 1_060_000L,
            durationMinutes = 0,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_effort",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    restSeconds = 90,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 10, completed = false, setId = "s1"),
                        ExerciseSet(setNumber = 2, weightKg = 80.0, reps = 8, completed = false, setId = "s2"),
                    ),
                ),
            ),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val repo = FakePlayerRepository(initialDraft)
        val vm = WorkoutsViewModel(
            repository = repo,
            savedStateHandle = SavedStateHandle(mapOf("active_player_open" to true)),
            computeDispatcher = Dispatchers.Unconfined,
        )
        activeVm = vm

        composeRule.setContent {
            FormTheme {
                ActiveWorkoutPlayerOverlay(
                    viewModel = vm,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            vm.uiState.value.activePlayerState != null
        }

        // Select WARMUP, RIR 9, RPE 9 -> mismatch hint must show without overwriting values
        composeRule.onNodeWithTag("workout_ex_0_set_type_pill").performClick()
        composeRule.onNodeWithTag("workout_ex_0_set_type_option_WARMUP").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rir_pill").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rir_option_9").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rpe_pill").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rpe_option_9").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("workout_ex_0_effort_hint").assertIsDisplayed()

        // Complete set 0 -> advances selection automatically to set 1
        composeRule.onNodeWithTag("workout_ex_0_set_0_toggle").performClick()
        composeRule.waitForIdle()

        // Tap completed set 0 in selector strip to edit weight, reps, SetType, RIR, RPE AFTER completion
        composeRule.onNodeWithTag("workout_ex_0_select_set_0").performClick()
        composeRule.onNodeWithTag("workout_ex_0_weight_plus").performClick()
        composeRule.onNodeWithTag("workout_ex_0_reps_plus").performClick()
        composeRule.onNodeWithTag("workout_ex_0_set_type_pill").performClick()
        composeRule.onNodeWithTag("workout_ex_0_set_type_option_FAILURE").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rir_pill").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rir_option_0").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rpe_pill").performClick()
        composeRule.onNodeWithTag("workout_ex_0_rpe_option_10").performClick()
        composeRule.waitForIdle()

        val sets = vm.uiState.value.activePlayerState?.session?.exercises?.first()?.sets.orEmpty()
        assertEquals(2, sets.size)
        assertTrue(sets[0].completed)
        assertEquals(62.5, sets[0].weightKg ?: 0.0, 0.01)
        assertEquals(11, sets[0].reps)
        assertEquals(SetType.FAILURE, sets[0].setType)
        assertEquals(0, sets[0].rir)
        assertEquals(10, sets[0].rpe)

        // Set 1 must keep nullable RIR/RPE uninvented
        assertNull(sets[1].rir)
        assertNull(sets[1].rpe)
        assertEquals(SetType.WORKING, sets[1].setType)
    }
}

