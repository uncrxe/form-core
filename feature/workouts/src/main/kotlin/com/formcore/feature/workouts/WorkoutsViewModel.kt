package com.formcore.feature.workouts

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.WorkoutsRepository
import com.formcore.core.data.WorkoutsSnapshot
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.ExerciseSafetyDecision
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.LocalProgramGenerator
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.RemoveSetOutcome
import com.formcore.core.domain.RestTimerEngine
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.SetToggleOutcome
import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.StartingWeightRecommendation
import com.formcore.core.domain.StartingWeightRecommender
import com.formcore.core.domain.StartingWeightRequest
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SportType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Collections
import javax.inject.Inject
import kotlin.math.round

private data class WorkoutsLocalUiControls(
    val activeSubTab: WorkoutsMainSubTab = WorkoutsMainSubTab.PROGRAMS,
    val programFilter: ProgramFilterStatus = ProgramFilterStatus.ALL,
    val selectedProgramId: String? = null,
    val catalogFilter: CatalogFilterState = CatalogFilterState(),
    val expandedExerciseId: String? = null,
    val showCustomExerciseSheet: Boolean = false,
    val editingCustomExercise: ExerciseLibraryItem? = null,
    val showDirectionsSheet: Boolean = false,
    val showGeneratorSheet: Boolean = false,
    val editingProgram: WorkoutProgram? = null,
    val showEquipmentSheet: Boolean = false,
    val showParametersSheet: Boolean = false,
    val managementProgramId: String? = null,
    val showChangeGoalDialog: Boolean = false,
    val showConfirmDeleteProgram: Boolean = false,
    val launchPreviewRequest: Pair<String, String>? = null, // programId to dayId
    val launchPreviewOverrideDate: String? = null,
    val showStalePainDialog: Boolean = false,
    val pendingReplaceDraftRequest: Pair<WorkoutProgram, ProgramWorkoutDay>? = null,
    val pendingReplaceDraftOverrideDate: String? = null,
    val pendingReplaceQuickStartDate: String? = null,
    val completedSummarySession: WorkoutSession? = null,
    val isGenerating: Boolean = false,
    val generatorErrorMessage: String? = null,
    val noticeBanner: String? = null,
)

private data class PlayerLocalControls(
    val isPlayerOpen: Boolean = false,
    val selectedExerciseIndex: Int = 0,
    val safetyVetoBanner: String? = null,
    val pendingWeightConfirmation: PendingWeightJumpConfirmation? = null,
    val deletedSetUndo: DeletedSetUndoState? = null,
    val showExerciseJumpSheet: Boolean = false,
    val showAddExerciseSheet: Boolean = false,
    val showFinishSummaryModal: Boolean = false,
    val showCancelConfirmDialog: Boolean = false,
    val finishErrorMessage: String? = null,
    val isSavingFinish: Boolean = false,
)

private sealed interface RestTimerLocalState {
    data object Unhydrated : RestTimerLocalState
    data object Cleared : RestTimerLocalState
    data class Active(
        val timer: RestTimerState,
        val monotonicEndMs: Long?,
    ) : RestTimerLocalState
}

private data class BaseWorkoutsComputedState(
    val baseUiState: WorkoutsUiState,
    val effectiveDraft: WorkoutSession?,
    val effectiveRestTimer: RestTimerState?,
    val restMonotonicEndMs: Long?,
)

@HiltViewModel
class WorkoutsViewModel internal constructor(
    private val repository: WorkoutsRepository,
    private val savedStateHandle: SavedStateHandle,
    private val computeDispatcher: CoroutineDispatcher,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val elapsedRealtimeProvider: () -> Long = nowProvider,
) : ViewModel() {

    @Inject
    constructor(
        repository: WorkoutsRepository,
        savedStateHandle: SavedStateHandle,
    ) : this(
        repository = repository,
        savedStateHandle = savedStateHandle,
        computeDispatcher = Dispatchers.Default,
        nowProvider = { System.currentTimeMillis() },
        elapsedRealtimeProvider = { SystemClock.elapsedRealtime() },
    )

    private companion object {
        const val KEY_PLAYER_OPEN = "active_player_open"
        const val KEY_SELECTED_EXERCISE_INDEX = "selected_exercise_index"
        const val AUTOSAVE_DEBOUNCE_MS = 350L
    }

    private val controls = MutableStateFlow(WorkoutsLocalUiControls())
    private val playerControls = MutableStateFlow(
        PlayerLocalControls(
            isPlayerOpen = savedStateHandle.get<Boolean>(KEY_PLAYER_OPEN) ?: false,
            selectedExerciseIndex = savedStateHandle.get<Int>(KEY_SELECTED_EXERCISE_INDEX) ?: 0,
        ),
    )
    private val localDraft = MutableStateFlow<WorkoutSession?>(null)
    private val localRestTimerState = MutableStateFlow<RestTimerLocalState>(RestTimerLocalState.Unhydrated)
    private val clockNowMs = MutableStateFlow(nowProvider())
    private val monotonicNowMs = MutableStateFlow(elapsedRealtimeProvider())
    private val latestSnapshot = MutableStateFlow<WorkoutsSnapshot?>(null)
    private val _effects = MutableSharedFlow<ActiveWorkoutEffect>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val effects: Flow<ActiveWorkoutEffect> = _effects.asSharedFlow()

    private var autosaveJob: Job? = null
    private var hasHydratedFromStore = false
    @Volatile
    private var suppressedDraftId: String? = null
    private var pendingLaunchDraftId: String? = null
    private var isLaunchingWorkout = false
    private var isCancellingWorkout = false
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    private val lastValidWeightBySetKey = mutableMapOf<String, Double?>()
    private val knownBaseWeightBySetKey = mutableMapOf<String, Double>()
    private val confirmedWeightBySetKey = mutableMapOf<String, Double>()
    private var lastVetoedSetKey: String? = null

    init {
        viewModelScope.launch {
            repository.ensureInitialDataSeeded()
        }

        viewModelScope.launch {
            repository.observeWorkoutsSnapshot().collect { snapshot ->
                latestSnapshot.value = snapshot
                val storeDraft = snapshot.activeDraft?.let { draft ->
                    draft.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(draft.exercises))
                }
                if (!hasHydratedFromStore) {
                    hasHydratedFromStore = true
                    if (localDraft.value == null && storeDraft != null && storeDraft.id != suppressedDraftId) {
                        localDraft.value = storeDraft
                        hydrateWeightTrackingFromDraft(storeDraft)
                    }
                    if (localRestTimerState.value is RestTimerLocalState.Unhydrated) {
                        val storeTimer = snapshot.activeRestTimer
                        if (storeTimer != null) {
                            val now = nowProvider()
                            val monoNow = elapsedRealtimeProvider()
                            monotonicNowMs.value = monoNow
                            if (RestTimerEngine.isExpired(storeTimer, now)) {
                                localRestTimerState.value = RestTimerLocalState.Cleared
                                repository.enqueueSaveRestTimerState(null)
                            } else {
                                val monoEnd = if (RestTimerEngine.isPaused(storeTimer)) {
                                    null
                                } else {
                                    storeTimer.endTimestampMs?.let { wallEnd ->
                                        monoNow + (wallEnd - now).coerceAtLeast(0L)
                                    }
                                }
                                localRestTimerState.value = RestTimerLocalState.Active(
                                    timer = storeTimer,
                                    monotonicEndMs = monoEnd,
                                )
                            }
                        } else {
                            localRestTimerState.value = RestTimerLocalState.Cleared
                        }
                    }
                } else {
                    if (storeDraft == null && localDraft.value != null) {
                        val localId = localDraft.value?.id
                        if (localId != pendingLaunchDraftId) {
                            autosaveJob?.cancel()
                            localDraft.value = null
                            localRestTimerState.value = RestTimerLocalState.Cleared
                            suppressedDraftId = null
                            clearWeightTracking()
                            setSelectedExerciseIndex(0)
                            setPlayerOpenState(false)
                            playerControls.value = PlayerLocalControls(
                                isPlayerOpen = false,
                                selectedExerciseIndex = 0,
                            )
                        }
                    } else if (storeDraft != null) {
                        if (pendingLaunchDraftId == storeDraft.id) {
                            pendingLaunchDraftId = null
                        }
                        if (localDraft.value == null && storeDraft.id != suppressedDraftId) {
                            localDraft.value = storeDraft
                            hydrateWeightTrackingFromDraft(storeDraft)
                        }
                        if (suppressedDraftId != null && suppressedDraftId != storeDraft.id) {
                            suppressedDraftId = null
                        }
                    } else {
                        suppressedDraftId = null
                    }
                }
                if (localDraft.value == null && playerControls.value.isPlayerOpen) {
                    setPlayerOpenState(false)
                }
            }
        }

        viewModelScope.launch {
            combine(localDraft, localRestTimerState) { draft, restState ->
                val needsWorkoutTick = draft != null && draft.pausedAtTimestamp == null
                val needsRestTick = restState is RestTimerLocalState.Active &&
                    !RestTimerEngine.isPaused(restState.timer)
                needsWorkoutTick || needsRestTick
            }
                .distinctUntilChanged()
                .collectLatest { shouldTick ->
                    if (!shouldTick) return@collectLatest
                    clockNowMs.value = nowProvider()
                    monotonicNowMs.value = elapsedRealtimeProvider()
                    while (isActive) {
                        delay(1_000L)
                        val wallNow = nowProvider()
                        val monoNow = elapsedRealtimeProvider()
                        clockNowMs.value = wallNow
                        monotonicNowMs.value = monoNow
                        val currentRest = localRestTimerState.value
                        if (currentRest is RestTimerLocalState.Active &&
                            RestTimerEngine.isExpired(currentRest.asMonotonicTimer(), monoNow)
                        ) {
                            localRestTimerState.value = RestTimerLocalState.Cleared
                            repository.enqueueSaveRestTimerState(null)
                            _effects.tryEmit(ActiveWorkoutEffect.RestTimerFinished)
                        }
                    }
                }
        }
    }

    private val localDateFlow: Flow<LocalDate> = flow {
        while (true) {
            emit(LocalDate.now())
            val waitMs = DateUtils.millisUntilNextLocalMidnight(nowProvider()).coerceAtLeast(1_000L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    val uiState: StateFlow<WorkoutsUiState> = combine(
        repository.observeWorkoutsSnapshot(),
        controls,
        playerControls,
        combine(localDraft, localRestTimerState, localDateFlow) { d, r, today -> Triple(d, r, today) },
    ) { snapshot, ui, playerUi, (draftOverride, restState, today) ->
        mapToBaseState(
            snapshot = snapshot,
            ui = ui,
            playerUi = playerUi,
            draftOverride = draftOverride,
            restState = restState,
            today = today,
        ).baseUiState
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WorkoutsUiState(),
        )

    val timersState: StateFlow<WorkoutTimersUiState> = combine(
        localDraft,
        localRestTimerState,
        latestSnapshot,
        clockNowMs,
        monotonicNowMs,
    ) { draftOverride, restState, snapshot, nowMs, monoNowMs ->
        val effectiveDraft = draftOverride ?: snapshot?.activeDraft?.takeIf { it.id != suppressedDraftId }
        val draftElapsed = effectiveDraft?.let { draft ->
            WorkoutDurationCalculator.calculateElapsedSeconds(
                startTimestampMs = draft.startTimestamp,
                accumulatedPausedMs = draft.accumulatedPausedMs ?: 0L,
                pausedAtTimestampMs = draft.pausedAtTimestamp,
                durationSecondsFallback = draft.durationSeconds,
                durationMinutesFallback = draft.durationMinutes,
                nowMs = nowMs,
            )
        } ?: 0
        val effectiveRestTimer = when (restState) {
            is RestTimerLocalState.Active -> restState.timer
            RestTimerLocalState.Cleared -> null
            RestTimerLocalState.Unhydrated -> snapshot?.activeRestTimer?.takeUnless {
                RestTimerEngine.isExpired(it, nowMs)
            }
        }
        val restMonotonicEndMs = (restState as? RestTimerLocalState.Active)?.monotonicEndMs
        val effectiveRestForCountdown = effectiveRestTimer?.let { timer ->
            if (restMonotonicEndMs != null) timer.copy(endTimestampMs = restMonotonicEndMs) else timer
        }
        val evalNowMs = if (restMonotonicEndMs != null) monoNowMs else nowMs
        val restRemaining = RestTimerEngine.remainingSeconds(effectiveRestForCountdown, evalNowMs)
        WorkoutTimersUiState(
            activeDraftElapsedSeconds = draftElapsed,
            restRemainingSeconds = restRemaining,
        )
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WorkoutTimersUiState(),
        )

    val rootOverlayState: StateFlow<WorkoutsRootOverlayState> = combine(
        repository.observeWorkoutsSnapshot(),
        controls,
        playerControls,
        localDraft,
    ) { snapshot, ui, playerUi, draftOverride ->
        val effectiveDraft = draftOverride ?: snapshot.activeDraft?.takeIf { it.id != suppressedDraftId }
        WorkoutsRootOverlayState(
            isPlayerOpen = playerUi.isPlayerOpen && effectiveDraft != null,
            isCompletionDialogOpen = ui.completedSummarySession != null,
            vibrateOnTimerEnd = snapshot.appSettings.vibrateOnTimerEnd,
        )
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WorkoutsRootOverlayState(),
        )

    private fun mapToBaseState(
        snapshot: WorkoutsSnapshot,
        ui: WorkoutsLocalUiControls,
        playerUi: PlayerLocalControls,
        draftOverride: WorkoutSession?,
        restState: RestTimerLocalState,
        today: LocalDate,
    ): BaseWorkoutsComputedState {
        val programs = snapshot.programs
        val statusCounts = mapOf(
            ProgramFilterStatus.ALL to programs.size,
            ProgramFilterStatus.ACTIVE to programs.count { it.status == ProgramStatus.ACTIVE },
            ProgramFilterStatus.PAUSED to programs.count { it.status == ProgramStatus.PAUSED },
            ProgramFilterStatus.COMPLETED to programs.count { it.status == ProgramStatus.COMPLETED },
            ProgramFilterStatus.ARCHIVED to programs.count { it.status == ProgramStatus.ARCHIVED },
        )

        val filteredPrograms = when (ui.programFilter) {
            ProgramFilterStatus.ALL -> programs
            ProgramFilterStatus.ACTIVE -> programs.filter { it.status == ProgramStatus.ACTIVE }
            ProgramFilterStatus.PAUSED -> programs.filter { it.status == ProgramStatus.PAUSED }
            ProgramFilterStatus.COMPLETED -> programs.filter { it.status == ProgramStatus.COMPLETED }
            ProgramFilterStatus.ARCHIVED -> programs.filter { it.status == ProgramStatus.ARCHIVED }
        }

        val selectedProgram = filteredPrograms.firstOrNull { it.id == ui.selectedProgramId }
            ?: filteredPrograms.firstOrNull()

        val activeProgram = programs.firstOrNull { it.status == ProgramStatus.ACTIVE }
        val completedSessions = snapshot.workoutSessions.filter { it.status == WorkoutSessionStatus.COMPLETED }
        val todayPlan = resolveTodayPlan(
            snapshot = snapshot,
            activeProgram = activeProgram,
            completedSessions = completedSessions,
            today = today,
        )

        val allExercises = UnifiedExerciseCatalog.getAllLibraryItems(snapshot.customExercises)
        val availableSubCategories = computeSubCategories(allExercises, ui.catalogFilter.selectedCategoryRaw)
        val filteredExercises = filterExercises(allExercises, ui.catalogFilter, snapshot.favoriteExerciseIds)

        val managementProgram = ui.managementProgramId?.let { id -> programs.firstOrNull { it.id == id } }
        val managementSheet = managementProgram?.let { prog ->
            ProgramManagementSheetState(
                program = prog,
                showChangeGoalDialog = ui.showChangeGoalDialog,
                showConfirmDelete = ui.showConfirmDeleteProgram,
            )
        }

        val launchPreview = ui.launchPreviewRequest?.let { (programId, dayId) ->
            val prog = programs.firstOrNull { it.id == programId }
            val day = prog?.workouts?.firstOrNull { it.id == dayId }
            if (prog != null && day != null) {
                val safetyEval = repository.evaluateWorkoutLaunchSafety(snapshot, day)
                val startingSnapshot = snapshot.toStartingWeightSnapshot()
                val activePlan = snapshot.programPlans[prog.id]
                val programType = activePlan?.programType
                    ?: ProgramPeriodizationEngine.inferProgramTypeFromGoal(prog.goal, prog.direction)
                val progressionCfg = activePlan?.progression
                    ?: ProgramPeriodizationEngine.defaultProgressionFor(programType).copy(
                        defaultWeightStepKg = snapshot.appSettings.compoundWeightStepKg,
                    )
                val previewDate = ui.launchPreviewOverrideDate
                    ?.takeIf { DateUtils.isValidIsoDateString(it) }
                    ?.let { DateUtils.parseIsoDateLocal(it) }
                    ?: today
                val weekPrescription = activePlan?.let { plan ->
                    val cycleState = ProgramPeriodizationEngine.evaluateCycleState(
                        program = prog,
                        plan = plan,
                        sessions = snapshot.workoutSessions,
                        globalWeeklySchedule = snapshot.weeklySchedule,
                        today = previewDate,
                    )
                    ProgramPeriodizationEngine.computeMesocycleWeeks(plan = plan)
                        .firstOrNull { it.weekNumber == cycleState.suggestedNextWeek }
                }

                val recs = day.exercises.mapIndexed { idx, ex ->
                    idx to StartingWeightRecommender.recommendStartingWeight(
                        request = StartingWeightRequest(
                            exerciseId = ex.exerciseId,
                            exerciseName = ex.name,
                            targetMuscle = ex.targetMuscle.rawKey,
                            secondaryMuscles = ex.secondaryMuscles,
                            requiredEquipment = ex.requiredEquipment?.rawKey,
                            isBodyweight = ex.isBodyweight,
                            setsCount = ex.sets.coerceAtLeast(1),
                            targetReps = ex.reps.coerceAtLeast(1),
                            explicitTargetWeight = ex.targetWeight.takeIf { it > 0.0 },
                            explicitTargetWeightOrigin = ex.targetWeightOrigin,
                            goal = prog.goal,
                            experience = snapshot.userParameters.level,
                            trainingExperienceMonths = snapshot.userParameters.trainingExperienceMonths,
                            priorSports = snapshot.userParameters.priorSports,
                        ),
                        snapshot = startingSnapshot,
                    )
                }.toMap()

                val progRecs = day.exercises.mapIndexed { idx, ex ->
                    idx to ProgressionEngine.recommendExercise(
                        dayId = day.id,
                        dayName = day.dayName,
                        exerciseIndex = idx,
                        exercise = ex,
                        programType = programType,
                        progression = progressionCfg,
                        compoundStepKg = snapshot.appSettings.compoundWeightStepKg,
                        isolationStepKg = snapshot.appSettings.isolationWeightStepKg,
                        weekPrescription = weekPrescription,
                        snapshot = startingSnapshot,
                        now = previewDate,
                    )
                }.toMap()

                WorkoutLaunchPreviewState(
                    program = prog,
                    day = day,
                    safetyEvaluation = safetyEval,
                    weightRecommendations = recs,
                    showStalePainDialog = ui.showStalePainDialog,
                    overrideDate = ui.launchPreviewOverrideDate,
                    progressionRecommendations = progRecs,
                )
            } else {
                null
            }
        }

        val rawEffectiveDraft = draftOverride ?: snapshot.activeDraft?.takeIf { it.id != suppressedDraftId }
        val effectiveDraft = rawEffectiveDraft?.let {
            it.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(it.exercises))
        }
        val effectiveRestTimer = when (restState) {
            is RestTimerLocalState.Active -> restState.timer
            RestTimerLocalState.Cleared -> null
            RestTimerLocalState.Unhydrated -> snapshot.activeRestTimer?.takeUnless {
                RestTimerEngine.isExpired(it, nowProvider())
            }
        }
        val restMonotonicEndMs = (restState as? RestTimerLocalState.Active)?.monotonicEndMs

        val playerState = if (effectiveDraft != null && playerUi.isPlayerOpen) {
            val safeIndex = if (effectiveDraft.exercises.isEmpty()) {
                0
            } else {
                playerUi.selectedExerciseIndex.coerceIn(0, effectiveDraft.exercises.lastIndex)
            }
            val safetyContext = SafetyGuard.buildSafetyContextFromData(snapshot.toSafetySnapshot())
            val previousSetsMap = effectiveDraft.exercises.mapIndexedNotNull { idx, ex ->
                ActiveWorkoutEngine.findPreviousExerciseSets(
                    exercise = ex,
                    historicalSessions = completedSessions,
                    customExercises = snapshot.customExercises,
                )?.let { idx to it }
            }.toMap()
            val previewPrs = if (playerUi.showFinishSummaryModal) {
                ActiveWorkoutEngine.detectPersonalRecords(
                    exercises = effectiveDraft.exercises,
                    historicalSessions = completedSessions,
                    workoutDate = effectiveDraft.date,
                    currentSessionId = effectiveDraft.id,
                    customExercises = snapshot.customExercises,
                )
            } else {
                emptyList()
            }

            val draftProgram = effectiveDraft.programId?.let { pid -> programs.firstOrNull { it.id == pid } }
            val draftPlan = effectiveDraft.programId?.let { snapshot.programPlans[it] }
            val draftProgramType = draftPlan?.programType
                ?: ProgramPeriodizationEngine.inferProgramTypeFromGoal(
                    draftProgram?.goal ?: snapshot.userParameters.goal,
                    draftProgram?.direction,
                )
            val fallbackRecommendations = effectiveDraft.exercises.mapIndexedNotNull { idx, ex ->
                if (!ex.progressionRecommendationRu.isNullOrBlank()) return@mapIndexedNotNull null
                val firstSet = ex.sets.firstOrNull()
                val baseReps = firstSet?.reps?.takeIf { it > 0 } ?: 10
                val isTimed = ex.isTimed || ProgressionEngine.isTimedExercise(ex.exerciseId, ex.name)
                val template = ProgramExerciseTemplate(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle,
                    secondaryMuscles = ex.secondaryMuscles,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment,
                    sets = ex.sets.size.coerceAtLeast(1),
                    reps = baseReps,
                    repsMin = ex.targetRepsMin,
                    repsMax = ex.targetRepsMax,
                    isTimed = isTimed,
                    restSeconds = ex.restSeconds,
                )
                idx to ProgressionEngine.recommendExercise(
                    dayId = effectiveDraft.programDayId ?: "active_day",
                    dayName = effectiveDraft.programDayName ?: effectiveDraft.name,
                    exerciseIndex = idx,
                    exercise = template,
                    programType = draftProgramType,
                    progression = draftPlan?.progression ?: ProgressionConfig(
                        defaultWeightStepKg = snapshot.appSettings.compoundWeightStepKg,
                    ),
                    compoundStepKg = snapshot.appSettings.compoundWeightStepKg,
                    isolationStepKg = snapshot.appSettings.isolationWeightStepKg,
                    snapshot = snapshot.toStartingWeightSnapshot(),
                )
            }.toMap()

            ActiveWorkoutPlayerUiState(
                session = effectiveDraft,
                selectedExerciseIndex = safeIndex,
                isWorkoutTimerPaused = effectiveDraft.pausedAtTimestamp != null,
                restTimer = effectiveRestTimer,
                isRestTimerPaused = RestTimerEngine.isPaused(effectiveRestTimer),
                previousSetsByExerciseIndex = previousSetsMap,
                previewPersonalRecords = previewPrs,
                conservativeMode = com.formcore.core.domain.CoreMath.isConservativeAgeMode(safetyContext.age),
                safetyAdvisories = buildList {
                    val generalPainLevel = safetyContext.generalPainLevel
                    if (generalPainLevel != null && generalPainLevel > 0) {
                        add("Учтён дискомфорт в суставах (${generalPainLevel}/10) — повышайте веса аккуратно.")
                    }
                },
                safetyVetoBanner = playerUi.safetyVetoBanner,
                pendingWeightConfirmation = playerUi.pendingWeightConfirmation,
                deletedSetUndo = playerUi.deletedSetUndo,
                showExerciseJumpSheet = playerUi.showExerciseJumpSheet,
                showAddExerciseSheet = playerUi.showAddExerciseSheet,
                showFinishSummaryModal = playerUi.showFinishSummaryModal,
                showCancelConfirmDialog = playerUi.showCancelConfirmDialog,
                finishErrorMessage = playerUi.finishErrorMessage,
                isSavingFinish = playerUi.isSavingFinish,
                recommendationsByExerciseIndex = fallbackRecommendations,
            )
        } else {
            null
        }

        return BaseWorkoutsComputedState(
            baseUiState = WorkoutsUiState(
                isLoading = false,
                activeSubTab = ui.activeSubTab,
                programFilter = ui.programFilter,
                programs = programs,
                filteredPrograms = filteredPrograms,
                selectedProgram = selectedProgram,
                activeProgram = activeProgram,
                statusCounts = statusCounts,
                todayPlan = todayPlan,
                completedSessions = completedSessions,
                allSessions = snapshot.workoutSessions,
                weeklySchedule = snapshot.weeklySchedule,
                equipmentList = snapshot.equipmentList,
                userParameters = snapshot.userParameters,
                profile = snapshot.profile,
                activeDraft = effectiveDraft,
                activeDirection = snapshot.activeDirection,
                allCatalogExercises = allExercises,
                filteredCatalogExercises = filteredExercises,
                availableSubCategories = availableSubCategories,
                catalogFilter = ui.catalogFilter,
                favoriteExerciseIds = snapshot.favoriteExerciseIds,
                expandedExerciseId = ui.expandedExerciseId,
                showCustomExerciseSheet = ui.showCustomExerciseSheet,
                editingCustomExercise = ui.editingCustomExercise,
                showDirectionsSheet = ui.showDirectionsSheet,
                showGeneratorSheet = ui.showGeneratorSheet,
                editingProgram = ui.editingProgram,
                showEquipmentSheet = ui.showEquipmentSheet,
                showParametersSheet = ui.showParametersSheet,
                managementSheet = managementSheet,
                launchPreview = launchPreview,
                appSettings = snapshot.appSettings,
                isPlayerOpen = playerState != null,
                activePlayerState = playerState,
                pendingReplaceDraftRequest = ui.pendingReplaceDraftRequest,
                pendingReplaceDraftOverrideDate = ui.pendingReplaceDraftOverrideDate,
                pendingReplaceQuickStartDate = ui.pendingReplaceQuickStartDate,
                completedSummarySession = ui.completedSummarySession,
                isGenerating = ui.isGenerating,
                generatorErrorMessage = ui.generatorErrorMessage,
                noticeBanner = ui.noticeBanner,
                storageWarning = snapshot.storageWarning,
            ),
            effectiveDraft = effectiveDraft,
            effectiveRestTimer = effectiveRestTimer,
            restMonotonicEndMs = restMonotonicEndMs,
        )
    }

    private fun resolveTodayPlan(
        snapshot: WorkoutsSnapshot,
        activeProgram: WorkoutProgram?,
        completedSessions: List<com.formcore.core.model.WorkoutSession>,
        today: LocalDate,
    ): TodayPlanResolved? {
        val todayIso = DateUtils.formatLocalIsoDate(today)
        val dayOfWeek = DateUtils.getMondayBasedDayOfWeek(today)
        val hasCompletedToday = completedSessions.any { it.date == todayIso }

        val effectiveSchedule = if (snapshot.weeklySchedule.any { it.activities.isNotEmpty() }) {
            snapshot.weeklySchedule
        } else {
            activeProgram?.weeklySchedule?.takeIf { s -> s.any { it.activities.isNotEmpty() } }
                ?: snapshot.weeklySchedule
        }

        val todayEntry = effectiveSchedule.firstOrNull { it.dayOfWeek == dayOfWeek }
        val strengthActivity = todayEntry?.activities?.firstOrNull { it.sportType == SportType.STRENGTH }
        val isRestDay = todayEntry?.activities?.any { it.sportType == SportType.REST } == true
        val otherActivities = todayEntry?.activities
            ?.filter { it.sportType != SportType.STRENGTH && it.sportType != SportType.REST }
            ?.map { it.title }
            .orEmpty()

        val matchedDay = if (activeProgram != null) {
            strengthActivity?.strengthWorkoutDayId?.let { dayId ->
                activeProgram.workouts.firstOrNull { it.id == dayId }
            } ?: if (strengthActivity != null) {
                activeProgram.workouts.firstOrNull()
            } else {
                null
            }
        } else {
            null
        }

        if (activeProgram == null && todayEntry == null) return null

        return TodayPlanResolved(
            dayName = matchedDay?.dayName ?: strengthActivity?.title ?: (todayEntry?.fullDayName ?: "Сегодня"),
            programName = activeProgram?.name,
            programId = activeProgram?.id,
            matchingWorkoutDay = matchedDay ?: activeProgram?.workouts?.firstOrNull(),
            hasCompletedToday = hasCompletedToday,
            isRestDay = isRestDay,
            otherActivityTitles = otherActivities,
        )
    }

    private fun computeSubCategories(
        allExercises: List<ExerciseLibraryItem>,
        categoryRaw: String,
    ): List<String> {
        val pool = if (categoryRaw == "all") {
            allExercises
        } else {
            allExercises.filter { it.categoryKey?.rawKey == categoryRaw }
        }
        return pool.mapNotNull { it.subCategory?.takeIf(String::isNotBlank) }.distinct()
    }

    private fun filterExercises(
        allExercises: List<ExerciseLibraryItem>,
        filter: CatalogFilterState,
        favoriteIds: Set<String>,
    ): List<ExerciseLibraryItem> {
        val q = filter.searchQuery.trim().lowercase()
        return allExercises.filter { item ->
            if (q.isNotEmpty()) {
                val matchNameRu = item.name.lowercase().contains(q)
                val matchNameEn = item.nameEn.lowercase().contains(q)
                val matchTech = item.technique.lowercase().contains(q)
                val matchSub = item.subCategory?.lowercase()?.contains(q) == true
                val matchCat = item.categoryNameRu.lowercase().contains(q)
                if (!matchNameRu && !matchNameEn && !matchTech && !matchSub && !matchCat) {
                    return@filter false
                }
            }
            if (filter.onlyFavorites && item.id !in favoriteIds) return@filter false
            if (filter.selectedCategoryRaw != "all" && item.categoryKey?.rawKey != filter.selectedCategoryRaw) {
                return@filter false
            }
            if (filter.selectedSubCategory != "all" && item.subCategory != filter.selectedSubCategory) {
                return@filter false
            }
            when (filter.selectedLocation) {
                CatalogLocationFilter.ALL -> {}
                CatalogLocationFilter.HOME -> {
                    if (item.location != ExerciseLocation.HOME &&
                        item.location != ExerciseLocation.BOTH &&
                        !item.homeFriendly
                    ) {
                        return@filter false
                    }
                }
                CatalogLocationFilter.GYM -> {
                    if (item.location != ExerciseLocation.GYM && item.location != ExerciseLocation.BOTH) {
                        return@filter false
                    }
                }
            }
            if (filter.selectedDifficulty != "all" && item.difficulty != filter.selectedDifficulty) {
                return@filter false
            }
            if (filter.selectedEquipmentKey != "all") {
                val eqMatch = when (filter.selectedEquipmentKey) {
                    "bodyweight" -> item.requiredEquipment == EquipmentCategory.BODYWEIGHT || item.isBodyweight
                    "dumbbells" -> item.requiredEquipment == EquipmentCategory.DUMBBELLS_ADJUSTABLE ||
                        item.requiredEquipment == EquipmentCategory.DUMBBELLS_FIXED
                    "barbell" -> item.requiredEquipment == EquipmentCategory.BARBELL
                    "ez_bar" -> item.requiredEquipment == EquipmentCategory.BARBELL && (
                        item.equipmentNameRu.contains("ez", ignoreCase = true) ||
                            item.name.contains("ez", ignoreCase = true) ||
                            item.id.contains("ez", ignoreCase = true)
                        )
                    "bands" -> item.requiredEquipment == EquipmentCategory.RESISTANCE_BANDS
                    "kettlebell" -> item.requiredEquipment == EquipmentCategory.KETTLEBELLS
                    else -> item.requiredEquipment.rawKey == filter.selectedEquipmentKey
                }
                if (!eqMatch) return@filter false
            }
            true
        }
    }

    // Sub-tab & Filter Actions
    fun onSelectSubTab(tab: WorkoutsMainSubTab) {
        controls.update { it.copy(activeSubTab = tab) }
    }

    fun onSelectProgramFilter(filter: ProgramFilterStatus) {
        controls.update { it.copy(programFilter = filter) }
    }

    fun onSelectProgram(programId: String) {
        controls.update { it.copy(selectedProgramId = programId) }
    }

    // Catalog Filter Actions
    fun onSearchQueryChanged(query: String) {
        controls.update { it.copy(catalogFilter = it.catalogFilter.copy(searchQuery = query)) }
    }

    fun onSelectCatalogCategory(categoryRaw: String) {
        controls.update {
            it.copy(
                catalogFilter = it.catalogFilter.copy(
                    selectedCategoryRaw = categoryRaw,
                    selectedSubCategory = "all",
                )
            )
        }
    }

    fun onSelectSubCategory(subCategory: String) {
        controls.update { it.copy(catalogFilter = it.catalogFilter.copy(selectedSubCategory = subCategory)) }
    }

    fun onSelectEquipmentFilter(equipmentKey: String) {
        controls.update { it.copy(catalogFilter = it.catalogFilter.copy(selectedEquipmentKey = equipmentKey)) }
    }

    fun onSelectLocationFilter(location: CatalogLocationFilter) {
        controls.update { it.copy(catalogFilter = it.catalogFilter.copy(selectedLocation = location)) }
    }

    fun onSelectDifficultyFilter(difficulty: String) {
        controls.update { it.copy(catalogFilter = it.catalogFilter.copy(selectedDifficulty = difficulty)) }
    }

    fun onToggleFavoritesOnly() {
        controls.update {
            it.copy(catalogFilter = it.catalogFilter.copy(onlyFavorites = !it.catalogFilter.onlyFavorites))
        }
    }

    fun onToggleAdvancedFilters() {
        controls.update {
            it.copy(catalogFilter = it.catalogFilter.copy(showAdvancedFilters = !it.catalogFilter.showAdvancedFilters))
        }
    }

    fun onResetCatalogFilters() {
        controls.update { it.copy(catalogFilter = CatalogFilterState()) }
    }

    fun onToggleExpandExercise(exerciseId: String) {
        controls.update {
            it.copy(expandedExerciseId = if (it.expandedExerciseId == exerciseId) null else exerciseId)
        }
    }

    private fun launchGuarded(key: String, block: suspend () -> Unit) {
        if (!inFlightKeys.add(key)) return
        viewModelScope.launch {
            try {
                block()
            } finally {
                inFlightKeys.remove(key)
            }
        }
    }

    fun onToggleFavorite(exerciseId: String) {
        launchGuarded("fav_$exerciseId") {
            val isFav = exerciseId in (latestSnapshot.value?.favoriteExerciseIds ?: emptySet())
            repository.toggleFavorite(exerciseId, isFav)
        }
    }

    fun onOpenCustomExerciseSheet(editItem: ExerciseLibraryItem? = null) {
        controls.update { it.copy(showCustomExerciseSheet = true, editingCustomExercise = editItem) }
    }

    fun onDismissCustomExerciseSheet() {
        controls.update { it.copy(showCustomExerciseSheet = false, editingCustomExercise = null) }
    }

    fun onSaveCustomExercise(item: ExerciseLibraryItem) {
        launchGuarded("save_custom_ex_${item.id}") {
            repository.saveCustomExercise(item)
            controls.update {
                it.copy(
                    showCustomExerciseSheet = false,
                    editingCustomExercise = null,
                    noticeBanner = "Упражнение «${item.name}» сохранено в каталог",
                )
            }
        }
    }

    fun onDeleteCustomExercise(exerciseId: String) {
        launchGuarded("delete_custom_$exerciseId") {
            repository.deleteCustomExercise(exerciseId)
            controls.update {
                it.copy(
                    expandedExerciseId = null,
                    noticeBanner = "Пользовательское упражнение удалено",
                )
            }
        }
    }

    // Directions Catalog
    fun onOpenDirectionsSheet() {
        controls.update { it.copy(showDirectionsSheet = true) }
    }

    fun onDismissDirectionsSheet() {
        controls.update { it.copy(showDirectionsSheet = false) }
    }

    fun onAdoptDirectionProgram(
        template: WorkoutProgram,
        syncToSchedule: Boolean,
        selectedDayIndices: List<Int>?,
    ) {
        launchGuarded("adopt_program") {
            val adopted = repository.adoptDirectionProgram(
                template = template,
                syncToSchedule = syncToSchedule,
                selectedDayIndices = selectedDayIndices,
            )
            controls.update {
                it.copy(
                    showDirectionsSheet = false,
                    selectedProgramId = adopted.id,
                    programFilter = ProgramFilterStatus.ALL,
                    noticeBanner = "Программа «${adopted.name}» активирована",
                )
            }
        }
    }

    // Local Program Generator
    fun onOpenGeneratorSheet() {
        controls.update { it.copy(showGeneratorSheet = true, generatorErrorMessage = null) }
    }

    fun onDismissGeneratorSheet() {
        controls.update { it.copy(showGeneratorSheet = false, generatorErrorMessage = null) }
    }

    fun onGenerateLocalProgram(params: GeneratorParams, syncToSchedule: Boolean) {
        if (controls.value.isGenerating) return
        launchGuarded("generate_program") {
            controls.update { it.copy(isGenerating = true, generatorErrorMessage = null) }
            val result = repository.generateLocalProgram(params, saveImmediately = true)
            result.onSuccess { generated ->
                if (syncToSchedule) {
                    val preferredIndices = ProgramStatsCalculator.pickRecommendedScheduleSlots(
                        daysCount = generated.workouts.size,
                        preferredDays = params.preferredDays,
                    )
                    repository.syncProgramToSchedule(generated.id, preferredIndices)
                }
                controls.update {
                    it.copy(
                        isGenerating = false,
                        showGeneratorSheet = false,
                        selectedProgramId = generated.id,
                        programFilter = ProgramFilterStatus.ALL,
                        noticeBanner = "Программа «${generated.name}» создана алгоритмом под ваш инвентарь и Safety Guard",
                    )
                }
            }.onFailure { err ->
                controls.update {
                    it.copy(
                        isGenerating = false,
                        generatorErrorMessage = err.message ?: "Не удалось сгенерировать программу",
                    )
                }
            }
        }
    }

    // Program Editor
    fun onOpenCreateNewProgram() {
        val nowMs = nowProvider()
        val blank = WorkoutProgram(
            id = "prog_custom_$nowMs",
            name = "Моя программа",
            description = "Персональная тренировочная программа",
            goal = latestSnapshot.value?.userParameters?.goal?.ifBlank { "Развитие мышц" } ?: "Развитие мышц",
            daysPerWeek = 1,
            workouts = listOf(
                ProgramWorkoutDay(
                    id = "w_custom_${nowMs}_0",
                    dayName = "День 1: Тренировка А",
                    targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                    estimatedDuration = 55,
                    exercises = emptyList(),
                )
            ),
            isCustom = true,
            createdAt = DateUtils.formatLocalIsoDate(LocalDate.now()),
            status = ProgramStatus.ACTIVE,
            direction = ActiveDirection.PROGRAMS,
        )
        controls.update { it.copy(editingProgram = blank) }
    }

    fun onOpenEditProgram(program: WorkoutProgram) {
        controls.update { it.copy(editingProgram = program, managementProgramId = null) }
    }

    fun onDismissEditProgram() {
        controls.update { it.copy(editingProgram = null) }
    }

    fun onSaveEditedProgram(program: WorkoutProgram, syncToSchedule: Boolean) {
        launchGuarded("save_program_${program.id}") {
            val normalized = program.copy(daysPerWeek = program.workouts.size.coerceAtLeast(1))
            repository.saveProgram(normalized, makePrimaryActive = (normalized.status == ProgramStatus.ACTIVE))
            if (syncToSchedule) {
                repository.syncProgramToSchedule(normalized.id, null)
            }
            controls.update {
                it.copy(
                    editingProgram = null,
                    selectedProgramId = normalized.id,
                    noticeBanner = "Программа «${normalized.name}» сохранена",
                )
            }
        }
    }

    fun evaluateCandidateForEditor(exercise: ExerciseLibraryItem, targetWeight: Double?): ExerciseSafetyBannerInfo {
        val snap = latestSnapshot.value
        val safetyDecision = if (snap != null) {
            val ctx = SafetyGuard.buildSafetyContextFromData(snap.toSafetySnapshot())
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
                goal = snap?.userParameters?.goal,
                experience = snap?.userParameters?.level,
            ),
            snapshot = snap?.toStartingWeightSnapshot() ?: com.formcore.core.domain.StartingWeightSnapshot(),
        )
        return ExerciseSafetyBannerInfo(decision = safetyDecision, startingWeight = weightRec)
    }

    // Program Management
    fun onOpenManageProgram(programId: String) {
        controls.update {
            it.copy(
                managementProgramId = programId,
                showChangeGoalDialog = false,
                showConfirmDeleteProgram = false,
            )
        }
    }

    fun onDismissManageProgram() {
        controls.update {
            it.copy(
                managementProgramId = null,
                showChangeGoalDialog = false,
                showConfirmDeleteProgram = false,
            )
        }
    }

    fun onOpenChangeGoalDialog() {
        controls.update { it.copy(showChangeGoalDialog = true) }
    }

    fun onUpdateProgramGoal(programId: String, goal: String) {
        launchGuarded("update_goal_$programId") {
            repository.updateProgramGoal(programId, goal)
            controls.update {
                it.copy(
                    showChangeGoalDialog = false,
                    managementProgramId = null,
                    noticeBanner = "Цель программы обновлена",
                )
            }
        }
    }

    fun onRequestDeleteProgram() {
        controls.update { it.copy(showConfirmDeleteProgram = true) }
    }

    fun onConfirmDeleteProgram(programId: String) {
        launchGuarded("delete_program_$programId") {
            repository.deleteProgram(programId)
            controls.update {
                it.copy(
                    showConfirmDeleteProgram = false,
                    managementProgramId = null,
                    noticeBanner = "Программа удалена",
                )
            }
        }
    }

    fun onSetProgramStatus(programId: String, status: ProgramStatus) {
        launchGuarded("set_status_$programId") {
            repository.setProgramStatus(programId, status)
            controls.update {
                it.copy(
                    managementProgramId = null,
                    noticeBanner = when (status) {
                        ProgramStatus.ACTIVE -> "Программа активирована"
                        ProgramStatus.PAUSED -> "Программа поставлена на паузу"
                        ProgramStatus.COMPLETED -> "Программа отмечена как завершённая"
                        ProgramStatus.ARCHIVED -> "Программа перенесена в архив"
                    },
                )
            }
        }
    }

    fun onDuplicateProgram(programId: String) {
        launchGuarded("duplicate_program_$programId") {
            val copy = repository.duplicateProgram(programId)
            controls.update {
                it.copy(
                    managementProgramId = null,
                    selectedProgramId = copy?.id ?: it.selectedProgramId,
                    noticeBanner = copy?.let { "Создана копия «${it.name}»" },
                )
            }
        }
    }

    fun onSyncProgramToSchedule(programId: String) {
        launchGuarded("sync_schedule_$programId") {
            repository.syncProgramToSchedule(programId)
            controls.update {
                it.copy(
                    managementProgramId = null,
                    noticeBanner = "Тренировки синхронизированы с недельным расписанием",
                )
            }
        }
    }

    // Stats helper for UI
    fun computeLiveStatsFor(program: WorkoutProgram): ProgramCompletionStats =
        ProgramStatsCalculator.computeLiveStats(
            program = program,
            sessions = latestSnapshot.value?.workoutSessions.orEmpty(),
        )

    // Equipment & Fitness Parameters Quick Sheets
    fun onOpenEquipmentSheet() {
        controls.update { it.copy(showEquipmentSheet = true) }
    }

    fun onDismissEquipmentSheet() {
        controls.update { it.copy(showEquipmentSheet = false) }
    }

    fun onSaveEquipmentList(items: List<EquipmentItem>) {
        launchGuarded("save_equipment") {
            repository.saveEquipmentList(items)
            controls.update {
                it.copy(
                    showEquipmentSheet = false,
                    noticeBanner = "Инвентарь обновлён",
                )
            }
        }
    }

    fun onResetEquipment() {
        launchGuarded("reset_equipment") {
            repository.resetEquipmentToDefaults()
            controls.update {
                it.copy(noticeBanner = "Набор инвентаря сброшен к значениям по умолчанию")
            }
        }
    }

    fun onOpenParametersSheet() {
        controls.update { it.copy(showParametersSheet = true) }
    }

    fun onDismissParametersSheet() {
        controls.update { it.copy(showParametersSheet = false) }
    }

    fun onSaveUserParameters(params: UserFitnessParameters) {
        launchGuarded("save_params") {
            repository.saveUserFitnessParameters(params)
            controls.update {
                it.copy(
                    showParametersSheet = false,
                    noticeBanner = "Мои параметры сохранены",
                )
            }
        }
    }

    // Workout Preview & Pre-Launch Safety Guard Check
    fun onOpenWorkoutPreview(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
        overrideDate: String? = null,
    ) {
        controls.update {
            it.copy(
                launchPreviewRequest = program.id to day.id,
                launchPreviewOverrideDate = overrideDate,
                showStalePainDialog = false,
            )
        }
    }

    fun onDismissWorkoutPreview() {
        controls.update {
            it.copy(
                launchPreviewRequest = null,
                launchPreviewOverrideDate = null,
                showStalePainDialog = false,
            )
        }
    }

    fun onAttemptLaunchWorkout(preview: WorkoutLaunchPreviewState) {
        if (preview.safetyEvaluation.requiresWellbeingUpdate && preview.safetyEvaluation.stalePainAreas.isNotEmpty()) {
            controls.update { it.copy(showStalePainDialog = true) }
            return
        }
        if (!preview.safetyEvaluation.allowed) {
            return
        }
        launchConfirmedWorkout(preview.program, preview.day, replaceExisting = false, overrideDate = preview.overrideDate)
    }

    fun onConfirmStalePainAction(
        preview: WorkoutLaunchPreviewState,
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
    ) {
        launchGuarded("confirm_stale_pain") {
            repository.recordStalePainConfirmationCheckin(staleAreas, keepPain)
            controls.update { it.copy(showStalePainDialog = false) }
            // Re-evaluate immediately using updated snapshot; if allowed, start draft directly when pain cleared
            val updatedSnap = repository.observeWorkoutsSnapshot().first()
            val reEval = repository.evaluateWorkoutLaunchSafety(updatedSnap, preview.day)
            if (reEval.allowed && !keepPain) {
                launchConfirmedWorkout(
                    program = preview.program,
                    day = preview.day,
                    replaceExisting = false,
                    overrideDate = preview.overrideDate,
                )
            }
        }
    }

    fun onDismissStalePainDialog() {
        controls.update { it.copy(showStalePainDialog = false) }
    }

    fun handleExternalRequest(request: WorkoutsExternalRequest) {
        viewModelScope.launch {
            val snap = latestSnapshot.value ?: repository.observeWorkoutsSnapshot().first()
            when (request) {
                is WorkoutsExternalRequest.CreateProgram -> {
                    controls.update { it.copy(activeSubTab = WorkoutsMainSubTab.PROGRAMS) }
                    onOpenCreateNewProgram()
                }
                is WorkoutsExternalRequest.QuickStart -> {
                    controls.update { it.copy(activeSubTab = WorkoutsMainSubTab.PROGRAMS) }
                    launchQuickStartWorkout(overrideDate = request.dateIso, replaceExisting = false)
                }
                is WorkoutsExternalRequest.StartPlannedWorkout -> {
                    val program = snap.programs.firstOrNull { it.id == request.programId }
                        ?: snap.programs.firstOrNull { it.status == ProgramStatus.ACTIVE }
                    val day = program?.workouts?.firstOrNull { it.id == request.dayId }
                        ?: program?.workouts?.firstOrNull()
                    if (program != null && day != null) {
                        controls.update {
                            it.copy(
                                activeSubTab = WorkoutsMainSubTab.PROGRAMS,
                                selectedProgramId = program.id,
                                launchPreviewRequest = program.id to day.id,
                                launchPreviewOverrideDate = request.dateIso,
                                showStalePainDialog = false,
                            )
                        }
                    } else {
                        controls.update { it.copy(activeSubTab = WorkoutsMainSubTab.PROGRAMS) }
                        launchQuickStartWorkout(overrideDate = request.dateIso, replaceExisting = false)
                    }
                }
            }
        }
    }

    private fun launchConfirmedWorkout(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
        replaceExisting: Boolean = false,
        overrideDate: String? = null,
    ) {
        if (isLaunchingWorkout || isCancellingWorkout) return
        val existingDraft = localDraft.value ?: latestSnapshot.value?.activeDraft?.takeIf { it.id != suppressedDraftId }
        if (existingDraft != null && !replaceExisting) {
            controls.update {
                it.copy(
                    launchPreviewRequest = null,
                    launchPreviewOverrideDate = null,
                    showStalePainDialog = false,
                    pendingReplaceDraftRequest = program to day,
                    pendingReplaceDraftOverrideDate = overrideDate,
                )
            }
            return
        }

        isLaunchingWorkout = true
        autosaveJob?.cancel()
        autosaveJob = null
        val oldDraftId = existingDraft?.id
        val previousLocalDraft = localDraft.value
        val previousRestState = localRestTimerState.value
        controls.update {
            it.copy(
                launchPreviewRequest = null,
                launchPreviewOverrideDate = null,
                showStalePainDialog = false,
                pendingReplaceDraftRequest = null,
                pendingReplaceDraftOverrideDate = null,
            )
        }

        viewModelScope.launch {
            var cancelSucceeded = false
            try {
                if (oldDraftId != null && replaceExisting) {
                    suppressedDraftId = oldDraftId
                    repository.cancelActiveWorkoutDraft(oldDraftId)
                    cancelSucceeded = true
                    localDraft.value = null
                    localRestTimerState.value = RestTimerLocalState.Cleared
                    clearWeightTracking()
                }
                val rawDraft = if (overrideDate == null) {
                    repository.startProgramWorkoutDraft(program, day)
                } else {
                    repository.startProgramWorkoutDraftForDate(program, day, overrideDate)
                }
                val draft = rawDraft.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(rawDraft.exercises))
                pendingLaunchDraftId = draft.id
                suppressedDraftId = null
                hydrateWeightTrackingFromDraft(draft)
                localDraft.value = draft
                localRestTimerState.value = RestTimerLocalState.Cleared
                clockNowMs.value = nowProvider()
                setSelectedExerciseIndex(0)
                playerControls.value = PlayerLocalControls(
                    isPlayerOpen = true,
                    selectedExerciseIndex = 0,
                )
                savedStateHandle[KEY_PLAYER_OPEN] = true
                controls.update {
                    it.copy(
                        launchPreviewRequest = null,
                        launchPreviewOverrideDate = null,
                        showStalePainDialog = false,
                        pendingReplaceDraftRequest = null,
                        pendingReplaceDraftOverrideDate = null,
                        completedSummarySession = null,
                    )
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                suppressedDraftId = null
                if (!cancelSucceeded && previousLocalDraft != null) {
                    localDraft.value = previousLocalDraft
                    localRestTimerState.value = previousRestState
                    hydrateWeightTrackingFromDraft(previousLocalDraft)
                } else if (cancelSucceeded) {
                    clearWeightTracking()
                    localDraft.value = null
                    localRestTimerState.value = RestTimerLocalState.Cleared
                    setPlayerOpenState(false)
                    setSelectedExerciseIndex(0)
                    playerControls.value = PlayerLocalControls(
                        isPlayerOpen = false,
                        selectedExerciseIndex = 0,
                    )
                }
                controls.update {
                    it.copy(
                        noticeBanner = t.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Не удалось запустить тренировку",
                    )
                }
            } finally {
                isLaunchingWorkout = false
            }
        }
    }

    private fun launchQuickStartWorkout(
        overrideDate: String? = null,
        replaceExisting: Boolean = false,
    ) {
        if (isLaunchingWorkout || isCancellingWorkout) return
        val existingDraft = localDraft.value ?: latestSnapshot.value?.activeDraft?.takeIf { it.id != suppressedDraftId }
        if (existingDraft != null && !replaceExisting) {
            controls.update {
                it.copy(
                    launchPreviewRequest = null,
                    launchPreviewOverrideDate = null,
                    showStalePainDialog = false,
                    pendingReplaceQuickStartDate = overrideDate ?: DateUtils.formatLocalIsoDate(LocalDate.now()),
                )
            }
            return
        }

        isLaunchingWorkout = true
        autosaveJob?.cancel()
        autosaveJob = null
        val oldDraftId = existingDraft?.id
        val previousLocalDraft = localDraft.value
        val previousRestState = localRestTimerState.value
        controls.update {
            it.copy(
                launchPreviewRequest = null,
                launchPreviewOverrideDate = null,
                showStalePainDialog = false,
                pendingReplaceQuickStartDate = null,
            )
        }

        viewModelScope.launch {
            var cancelSucceeded = false
            try {
                if (oldDraftId != null && replaceExisting) {
                    suppressedDraftId = oldDraftId
                    repository.cancelActiveWorkoutDraft(oldDraftId)
                    cancelSucceeded = true
                    localDraft.value = null
                    localRestTimerState.value = RestTimerLocalState.Cleared
                    clearWeightTracking()
                }
                val draft = repository.startQuickWorkoutDraft(overrideDate = overrideDate)
                    .let { it.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(it.exercises)) }
                pendingLaunchDraftId = draft.id
                suppressedDraftId = null
                hydrateWeightTrackingFromDraft(draft)
                localDraft.value = draft
                localRestTimerState.value = RestTimerLocalState.Cleared
                clockNowMs.value = nowProvider()
                setSelectedExerciseIndex(0)
                playerControls.value = PlayerLocalControls(
                    isPlayerOpen = true,
                    selectedExerciseIndex = 0,
                )
                savedStateHandle[KEY_PLAYER_OPEN] = true
                controls.update {
                    it.copy(
                        pendingReplaceQuickStartDate = null,
                        completedSummarySession = null,
                    )
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                suppressedDraftId = null
                if (!cancelSucceeded && previousLocalDraft != null) {
                    localDraft.value = previousLocalDraft
                    localRestTimerState.value = previousRestState
                    hydrateWeightTrackingFromDraft(previousLocalDraft)
                } else if (cancelSucceeded) {
                    clearWeightTracking()
                    localDraft.value = null
                    localRestTimerState.value = RestTimerLocalState.Cleared
                    setPlayerOpenState(false)
                    setSelectedExerciseIndex(0)
                    playerControls.value = PlayerLocalControls(
                        isPlayerOpen = false,
                        selectedExerciseIndex = 0,
                    )
                }
                controls.update {
                    it.copy(
                        noticeBanner = t.message?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Не удалось запустить свободную тренировку",
                    )
                }
            } finally {
                isLaunchingWorkout = false
            }
        }
    }

    fun onContinueExistingDraftInsteadOfReplace() {
        controls.update {
            it.copy(
                pendingReplaceDraftRequest = null,
                pendingReplaceDraftOverrideDate = null,
                pendingReplaceQuickStartDate = null,
            )
        }
        onResumeActiveDraft()
    }

    fun onConfirmReplaceDraftAndStartNew() {
        if (isLaunchingWorkout || isCancellingWorkout) return
        val (prog, day) = controls.value.pendingReplaceDraftRequest ?: return
        val overrideDate = controls.value.pendingReplaceDraftOverrideDate
        controls.update {
            it.copy(
                pendingReplaceDraftRequest = null,
                pendingReplaceDraftOverrideDate = null,
            )
        }
        launchConfirmedWorkout(prog, day, replaceExisting = true, overrideDate = overrideDate)
    }

    fun onDismissReplaceDraftDialog() {
        controls.update {
            it.copy(
                pendingReplaceDraftRequest = null,
                pendingReplaceDraftOverrideDate = null,
            )
        }
    }

    fun onConfirmReplaceDraftAndQuickStart() {
        if (isLaunchingWorkout || isCancellingWorkout) return
        val dateIso = controls.value.pendingReplaceQuickStartDate ?: return
        controls.update { it.copy(pendingReplaceQuickStartDate = null) }
        launchQuickStartWorkout(overrideDate = dateIso, replaceExisting = true)
    }

    fun onDismissReplaceQuickStartDialog() {
        controls.update { it.copy(pendingReplaceQuickStartDate = null) }
    }

    // Active Workout Player Actions
    fun onResumeActiveDraft() {
        val draft = localDraft.value
            ?: latestSnapshot.value?.activeDraft?.takeIf { it.id != suppressedDraftId }
            ?: return
        if (draft.id == suppressedDraftId) return
        if (localDraft.value == null) {
            localDraft.value = draft
            hydrateWeightTrackingFromDraft(draft)
        }
        val safeIdx = playerControls.value.selectedExerciseIndex.coerceIn(
            0,
            (draft.exercises.size - 1).coerceAtLeast(0),
        )
        setSelectedExerciseIndex(safeIdx)
        setPlayerOpenState(true)
        controls.update { it.copy(completedSummarySession = null) }
    }

    fun onCollapseWorkoutPlayer() {
        if (playerControls.value.pendingWeightConfirmation != null) {
            onDismissPendingWeightJump()
        }
        flushDraftImmediately()
        setPlayerOpenState(false)
        playerControls.update {
            it.copy(
                showExerciseJumpSheet = false,
                showAddExerciseSheet = false,
                showFinishSummaryModal = false,
                showCancelConfirmDialog = false,
                pendingWeightConfirmation = null,
            )
        }
    }

    fun onSelectExerciseIndex(index: Int) {
        val exercises = localDraft.value?.exercises.orEmpty()
        if (exercises.isEmpty()) return
        lastVetoedSetKey = null
        val clamped = index.coerceIn(0, exercises.lastIndex)
        setSelectedExerciseIndex(clamped)
        playerControls.update {
            it.copy(
                selectedExerciseIndex = clamped,
                showExerciseJumpSheet = false,
                safetyVetoBanner = null,
            )
        }
    }

    fun onPreviousExercise() {
        onSelectExerciseIndex(playerControls.value.selectedExerciseIndex - 1)
    }

    fun onNextExercise() {
        onSelectExerciseIndex(playerControls.value.selectedExerciseIndex + 1)
    }

    fun onToggleWorkoutTimerPause() {
        val draft = localDraft.value ?: return
        val now = nowProvider()
        clockNowMs.value = now
        val timing = if (draft.pausedAtTimestamp != null) {
            WorkoutDurationCalculator.resumeWorkoutTiming(
                startTimestampMs = draft.startTimestamp,
                accumulatedPausedMs = draft.accumulatedPausedMs,
                pausedAtTimestampMs = draft.pausedAtTimestamp,
                nowMs = now,
            )
        } else {
            WorkoutDurationCalculator.pauseWorkoutTiming(
                startTimestampMs = draft.startTimestamp,
                accumulatedPausedMs = draft.accumulatedPausedMs,
                pausedAtTimestampMs = draft.pausedAtTimestamp,
                durationMinutesFallback = draft.durationMinutes,
                nowMs = now,
            )
        }
        updateDraft(flushImmediately = true) {
            it.copy(
                startTimestamp = timing.startTimestampMs,
                accumulatedPausedMs = timing.accumulatedPausedMs,
                pausedAtTimestamp = timing.pausedAtTimestampMs,
            )
        }
    }

    fun onWeightInputChanged(exerciseIndex: Int, setIndex: Int, newWeightKg: Double?) {
        val draft = localDraft.value ?: return
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return
        val currentSet = ex.sets.getOrNull(setIndex) ?: return
        val key = setKey(ex, setIndex)
        if (!lastValidWeightBySetKey.containsKey(key)) {
            lastValidWeightBySetKey[key] = currentSet.weightKg
        }
        if (!knownBaseWeightBySetKey.containsKey(key)) {
            val base = currentSet.weightKg?.takeIf { it > 0.0 }
                ?: currentSet.previousWeightKg?.takeIf { it > 0.0 }
            if (base != null) {
                knownBaseWeightBySetKey[key] = base
            }
        }
        confirmedWeightBySetKey.remove(key)
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
        }

        val customExercises = latestSnapshot.value?.customExercises.orEmpty()
        updateDraft(flushImmediately = false) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetWeight(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    newWeightKg = newWeightKg,
                    customExercises = customExercises,
                ),
            )
        }
        playerControls.update { it.copy(safetyVetoBanner = null) }
    }

    fun onCommitSetWeight(exerciseIndex: Int, setIndex: Int): WeightCommitResult {
        val draft = localDraft.value ?: return WeightCommitResult.PASSED
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return WeightCommitResult.PASSED
        val set = ex.sets.getOrNull(setIndex) ?: return WeightCommitResult.PASSED
        val key = setKey(ex, setIndex)
        val proposed = set.weightKg
        if (proposed == null) {
            // Keep knownBaseWeightBySetKey intact so clearing to null cannot bypass SafetyGuard
            lastValidWeightBySetKey[key] = null
            confirmedWeightBySetKey.remove(key)
            if (lastVetoedSetKey == key) {
                lastVetoedSetKey = null
            }
            return WeightCommitResult.PASSED
        }
        val snapshot = latestSnapshot.value ?: return WeightCommitResult.PASSED
        if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, snapshot.customExercises)) {
            return WeightCommitResult.PASSED
        }

        val currentBase = lastValidWeightBySetKey[key]?.takeIf { it != proposed }
            ?: knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
            ?: set.previousWeightKg
        val baselineCheck = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
            exercise = ExerciseSafetyCandidate(
                exerciseId = ex.exerciseId,
                name = ex.name,
                targetMuscle = ex.targetMuscle.rawKey,
                secondaryMuscles = ex.secondaryMuscles,
                requiredEquipment = ex.requiredEquipment?.rawKey,
                isBodyweight = ex.isBodyweight,
                targetWeight = proposed,
            ),
            proposedWeightKg = proposed,
            currentSetWeightKg = currentBase,
            data = snapshot.toSafetySnapshot(),
        )

        if (baselineCheck.allowed) {
            lastValidWeightBySetKey[key] = proposed
            if (proposed > 0.0) {
                knownBaseWeightBySetKey[key] = proposed
            }
            if (lastVetoedSetKey == key) {
                lastVetoedSetKey = null
            }
            return WeightCommitResult.PASSED
        }

        val safeFallback = if (lastValidWeightBySetKey.containsKey(key)) {
            lastValidWeightBySetKey[key]?.takeIf { it != proposed }
        } else {
            knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
                ?: set.previousWeightKg
                ?: baselineCheck.comparisonBaseWeightKg.takeIf { it > 0.0 }
        }

        return if (baselineCheck.requiresUserConfirmation && baselineCheck.canOverrideWithConfirmation) {
            if (confirmedWeightBySetKey[key] == proposed) {
                lastValidWeightBySetKey[key] = proposed
                if (proposed > 0.0) {
                    knownBaseWeightBySetKey[key] = proposed
                }
                if (lastVetoedSetKey == key) {
                    lastVetoedSetKey = null
                }
                WeightCommitResult.PASSED
            } else {
                playerControls.update {
                    it.copy(
                        pendingWeightConfirmation = PendingWeightJumpConfirmation(
                            exerciseIndex = exerciseIndex,
                            setIndex = setIndex,
                            exerciseName = ex.name,
                            newWeightKg = proposed,
                            baselineWeightKg = baselineCheck.baselineBestWeightKg,
                            fallbackWeightKg = safeFallback,
                            reasons = baselineCheck.vetoReasons,
                            advisories = baselineCheck.advisories,
                        ),
                    )
                }
                WeightCommitResult.REQUIRES_CONFIRMATION
            }
        } else {
            confirmedWeightBySetKey.remove(key)
            lastVetoedSetKey = key
            if (proposed != safeFallback) {
                updateDraft(flushImmediately = true) { session ->
                    session.copy(
                        exercises = ActiveWorkoutEngine.updateSetWeight(
                            exercises = session.exercises,
                            exerciseIndex = exerciseIndex,
                            setIndex = setIndex,
                            newWeightKg = safeFallback,
                            customExercises = snapshot.customExercises,
                        ),
                    )
                }
            }
            playerControls.update {
                it.copy(
                    safetyVetoBanner = baselineCheck.vetoReasons.firstOrNull()
                        ?: "Повышение веса заблокировано правилами Safety Guard.",
                )
            }
            WeightCommitResult.VETOED
        }
    }

    fun onAdjustSetWeight(exerciseIndex: Int, setIndex: Int, deltaKg: Double) {
        val draft = localDraft.value ?: return
        val snapshot = latestSnapshot.value ?: return
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return
        if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, snapshot.customExercises)) return
        val set = ex.sets.getOrNull(setIndex) ?: return
        val key = setKey(ex, setIndex)
        if (!lastValidWeightBySetKey.containsKey(key)) {
            lastValidWeightBySetKey[key] = set.weightKg
        }
        if (!knownBaseWeightBySetKey.containsKey(key)) {
            val base = set.weightKg?.takeIf { it > 0.0 } ?: set.previousWeightKg?.takeIf { it > 0.0 }
            if (base != null) {
                knownBaseWeightBySetKey[key] = base
            }
        }
        val current = set.weightKg ?: 0.0
        val next = (round(((current + deltaKg).coerceIn(0.0, 999.0)) * 10.0) / 10.0)
        val nextWeight: Double? = if (next == 0.0 && deltaKg < 0.0 && set.weightKg == null) null else next

        if (deltaKg > 0.0 && next > current) {
            val safety = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                exercise = ExerciseSafetyCandidate(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    secondaryMuscles = ex.secondaryMuscles,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    isBodyweight = ex.isBodyweight,
                    targetWeight = next,
                ),
                proposedWeightKg = next,
                currentSetWeightKg = set.weightKg
                    ?: lastValidWeightBySetKey[key]
                    ?: knownBaseWeightBySetKey[key]
                    ?: set.previousWeightKg,
                data = snapshot.toSafetySnapshot(),
            )
            if (!safety.allowed) {
                val safeFallback = if (lastValidWeightBySetKey.containsKey(key)) {
                    lastValidWeightBySetKey[key]
                } else {
                    set.weightKg
                        ?: knownBaseWeightBySetKey[key]
                        ?: set.previousWeightKg
                        ?: safety.comparisonBaseWeightKg.takeIf { it > 0.0 }
                }
                if (safety.requiresUserConfirmation && safety.canOverrideWithConfirmation) {
                    if (confirmedWeightBySetKey[key] != next) {
                        playerControls.update {
                            it.copy(
                                pendingWeightConfirmation = PendingWeightJumpConfirmation(
                                    exerciseIndex = exerciseIndex,
                                    setIndex = setIndex,
                                    exerciseName = ex.name,
                                    newWeightKg = next,
                                    baselineWeightKg = safety.baselineBestWeightKg,
                                    fallbackWeightKg = safeFallback,
                                    reasons = safety.vetoReasons,
                                    advisories = safety.advisories,
                                ),
                            )
                        }
                        return
                    }
                } else {
                    lastVetoedSetKey = key
                    playerControls.update {
                        it.copy(
                            safetyVetoBanner = safety.vetoReasons.firstOrNull()
                                ?: "Повышение веса ограничено Safety Guard.",
                        )
                    }
                    return
                }
            }
        }

        lastValidWeightBySetKey[key] = nextWeight
        if (nextWeight != null && nextWeight > 0.0) {
            knownBaseWeightBySetKey[key] = nextWeight
        }
        if (confirmedWeightBySetKey[key] != nextWeight) {
            confirmedWeightBySetKey.remove(key)
        }
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
        }
        updateDraft(flushImmediately = false) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetWeight(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    newWeightKg = nextWeight,
                    customExercises = snapshot.customExercises,
                ),
            )
        }
        playerControls.update { it.copy(safetyVetoBanner = null) }
    }

    fun onConfirmPendingWeightJump() {
        val pending = playerControls.value.pendingWeightConfirmation ?: return
        val customExercises = latestSnapshot.value?.customExercises.orEmpty()
        val key = localDraft.value?.exercises?.getOrNull(pending.exerciseIndex)?.let {
            setKey(it, pending.setIndex)
        }
        if (key != null) {
            confirmedWeightBySetKey[key] = pending.newWeightKg
            lastValidWeightBySetKey[key] = pending.newWeightKg
            if (pending.newWeightKg > 0.0) {
                knownBaseWeightBySetKey[key] = pending.newWeightKg
            }
            if (lastVetoedSetKey == key) {
                lastVetoedSetKey = null
            }
        }
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetWeight(
                    exercises = session.exercises,
                    exerciseIndex = pending.exerciseIndex,
                    setIndex = pending.setIndex,
                    newWeightKg = pending.newWeightKg,
                    customExercises = customExercises,
                ),
            )
        }
        playerControls.update { it.copy(pendingWeightConfirmation = null, safetyVetoBanner = null) }
    }

    fun onDismissPendingWeightJump() {
        val pending = playerControls.value.pendingWeightConfirmation ?: return
        val customExercises = latestSnapshot.value?.customExercises.orEmpty()
        val draft = localDraft.value
        val targetEx = draft?.exercises?.getOrNull(pending.exerciseIndex)
        val currentSet = targetEx?.sets?.getOrNull(pending.setIndex)
        if (targetEx != null && currentSet != null) {
            val key = setKey(targetEx, pending.setIndex)
            val safeFallback = pending.fallbackWeightKg
                ?: if (lastValidWeightBySetKey.containsKey(key)) {
                    lastValidWeightBySetKey[key]
                } else {
                    currentSet.previousWeightKg
                        ?: knownBaseWeightBySetKey[key]
                        ?: pending.baselineWeightKg.takeIf { it > 0.0 }
                }
            if (currentSet.weightKg == pending.newWeightKg) {
                updateDraft(flushImmediately = true) { session ->
                    session.copy(
                        exercises = ActiveWorkoutEngine.updateSetWeight(
                            exercises = session.exercises,
                            exerciseIndex = pending.exerciseIndex,
                            setIndex = pending.setIndex,
                            newWeightKg = safeFallback,
                            customExercises = customExercises,
                        ),
                    )
                }
            }
            lastValidWeightBySetKey[key] = safeFallback
            confirmedWeightBySetKey.remove(key)
        }
        playerControls.update { it.copy(pendingWeightConfirmation = null) }
    }

    fun onRepsInputChanged(exerciseIndex: Int, setIndex: Int, newReps: Int) {
        updateDraft(flushImmediately = false) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetReps(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    newReps = newReps,
                ),
            )
        }
    }

    fun onAdjustSetReps(exerciseIndex: Int, setIndex: Int, deltaReps: Int) {
        val currentReps = localDraft.value?.exercises
            ?.getOrNull(exerciseIndex)
            ?.sets?.getOrNull(setIndex)
            ?.reps ?: 0
        onRepsInputChanged(exerciseIndex, setIndex, (currentReps + deltaReps).coerceIn(0, 999))
    }

    fun onSetNoteChanged(exerciseIndex: Int, setIndex: Int, note: String) {
        updateDraft(flushImmediately = false) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetNote(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    note = note.trim().takeIf { it.isNotEmpty() },
                ),
            )
        }
    }

    fun onToggleSetComplete(exerciseIndex: Int, setIndex: Int) {
        val draft = localDraft.value ?: return
        val targetEx = draft.exercises.getOrNull(exerciseIndex) ?: return
        val targetSet = targetEx.sets.getOrNull(setIndex) ?: return
        val key = setKey(targetEx, setIndex)

        if (playerControls.value.pendingWeightConfirmation != null) {
            return
        }
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
            return
        }

        if (!targetSet.completed && targetSet.weightKg != null) {
            val commitResult = onCommitSetWeight(exerciseIndex, setIndex)
            if (commitResult != WeightCommitResult.PASSED) {
                if (commitResult == WeightCommitResult.VETOED && lastVetoedSetKey == key) {
                    lastVetoedSetKey = null
                }
                return
            }
        }

        val latestDraft = localDraft.value ?: return
        when (val outcome = ActiveWorkoutEngine.toggleSetCompleted(latestDraft.exercises, exerciseIndex, setIndex)) {
            is SetToggleOutcome.ValidationError -> {
                _effects.tryEmit(
                    ActiveWorkoutEffect.ValidationError(
                        exerciseIndex = outcome.exerciseIndex,
                        setIndex = outcome.setIndex,
                        message = outcome.message,
                    ),
                )
                playerControls.update { it.copy(safetyVetoBanner = outcome.message) }
            }
            is SetToggleOutcome.Updated -> {
                updateDraft(flushImmediately = true) { it.copy(exercises = outcome.exercises) }
                playerControls.update { it.copy(safetyVetoBanner = null) }
                if (outcome.markedCompleted) {
                    _effects.tryEmit(ActiveWorkoutEffect.SetCompletedHaptic)
                    val settings = latestSnapshot.value?.appSettings
                    if (settings?.autoRestTimer != false) {
                        val restSec = targetEx.restSeconds.takeIf { it > 0 }
                            ?: settings?.defaultRestSeconds
                            ?: 90
                        startRestTimerInternal(
                            durationSeconds = restSec,
                            exerciseId = targetEx.exerciseId,
                            exerciseName = targetEx.name,
                        )
                    }
                }
            }
        }
    }

    fun onAddSet(exerciseIndex: Int) {
        val draft = localDraft.value ?: return
        val targetEx = draft.exercises.getOrNull(exerciseIndex) ?: return
        if (playerControls.value.pendingWeightConfirmation != null) return

        // Validate/commit existing sets first so unconfirmed or vetoed weights cannot be copied or persisted
        for (setIdx in targetEx.sets.indices) {
            val st = targetEx.sets[setIdx]
            if (st.weightKg != null) {
                val commitRes = onCommitSetWeight(exerciseIndex, setIdx)
                if (commitRes != WeightCommitResult.PASSED) {
                    return
                }
            }
        }

        val customExercises = latestSnapshot.value?.customExercises.orEmpty()
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.addSet(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    customExercises = customExercises,
                ),
            )
        }
        // Track baseline for the newly added set without propagating user confirmation
        localDraft.value?.exercises?.getOrNull(exerciseIndex)?.let { updatedEx ->
            val newIdx = updatedEx.sets.lastIndex
            val newSet = updatedEx.sets.getOrNull(newIdx)
            if (newIdx >= 0 && newSet != null) {
                val newKey = setKey(updatedEx, newIdx)
                lastValidWeightBySetKey[newKey] = newSet.weightKg
                val base = newSet.weightKg?.takeIf { it > 0.0 }
                    ?: newSet.previousWeightKg?.takeIf { it > 0.0 }
                if (base != null) {
                    knownBaseWeightBySetKey[newKey] = base
                }
            }
        }
    }

    fun onDeleteSet(exerciseIndex: Int, setIndex: Int) {
        val draft = localDraft.value ?: return
        val outcome: RemoveSetOutcome = ActiveWorkoutEngine.removeSet(draft.exercises, exerciseIndex, setIndex)
        val removed = outcome.removedSet ?: return
        draft.exercises.getOrNull(exerciseIndex)?.let { ex ->
            val key = setKey(ex, setIndex)
            lastValidWeightBySetKey.remove(key)
            knownBaseWeightBySetKey.remove(key)
            confirmedWeightBySetKey.remove(key)
            if (lastVetoedSetKey == key) {
                lastVetoedSetKey = null
            }
        }
        updateDraft(flushImmediately = true) { it.copy(exercises = outcome.exercises) }
        playerControls.update {
            it.copy(
                deletedSetUndo = DeletedSetUndoState(
                    exerciseIndex = exerciseIndex,
                    removedSet = removed,
                    originalIndex = outcome.removedIndex,
                ),
            )
        }
    }

    fun onUndoDeleteSet() {
        val undo = playerControls.value.deletedSetUndo ?: return
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.restoreSet(
                    exercises = session.exercises,
                    exerciseIndex = undo.exerciseIndex,
                    deletedSet = undo.removedSet,
                    originalIndex = undo.originalIndex,
                ),
            )
        }
        localDraft.value?.exercises?.getOrNull(undo.exerciseIndex)?.let { ex ->
            val restoredIdx = undo.originalIndex.coerceIn(0, (ex.sets.size - 1).coerceAtLeast(0))
            val restoredSet = ex.sets.getOrNull(restoredIdx)
            if (restoredSet != null) {
                val key = setKey(ex, restoredIdx)
                lastValidWeightBySetKey[key] = restoredSet.weightKg
                val base = restoredSet.weightKg?.takeIf { it > 0.0 }
                    ?: restoredSet.previousWeightKg?.takeIf { it > 0.0 }
                if (base != null) {
                    knownBaseWeightBySetKey[key] = base
                }
            }
        }
        playerControls.update { it.copy(deletedSetUndo = null) }
    }

    fun onDismissUndoDeleteSet() {
        playerControls.update { it.copy(deletedSetUndo = null) }
    }

    fun onDismissSafetyVeto() {
        lastVetoedSetKey = null
        playerControls.update { it.copy(safetyVetoBanner = null) }
    }

    fun onToggleSkipExercise(exerciseIndex: Int) {
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.toggleSkipExercise(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                ),
            )
        }
    }

    fun onUpdateExerciseRestSeconds(exerciseIndex: Int, restSeconds: Int) {
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateExerciseRestSeconds(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    restSeconds = restSeconds,
                ),
            )
        }
    }

    fun onStartExerciseRestTimerWithDuration(exerciseIndex: Int, restSeconds: Int) {
        val targetEx = localDraft.value?.exercises?.getOrNull(exerciseIndex) ?: return
        val clamped = restSeconds.coerceIn(RestTimerEngine.MIN_REST_SECONDS, RestTimerEngine.MAX_REST_SECONDS)
        onUpdateExerciseRestSeconds(exerciseIndex, clamped)
        startRestTimerInternal(
            durationSeconds = clamped,
            exerciseId = targetEx.exerciseId,
            exerciseName = targetEx.name,
        )
    }

    fun onOpenExerciseJumpSheet() {
        playerControls.update { it.copy(showExerciseJumpSheet = true) }
    }

    fun onDismissExerciseJumpSheet() {
        playerControls.update { it.copy(showExerciseJumpSheet = false) }
    }

    fun onOpenAddExerciseSheet() {
        playerControls.update { it.copy(showAddExerciseSheet = true, showExerciseJumpSheet = false) }
    }

    fun onDismissAddExerciseSheet() {
        playerControls.update { it.copy(showAddExerciseSheet = false) }
    }

    fun onAddExerciseToActiveWorkout(item: ExerciseLibraryItem) {
        val snapshot = latestSnapshot.value ?: return
        val draft = localDraft.value ?: return
        val activeProgramGoal = snapshot.programs.firstOrNull { it.id == draft.programId }?.goal
            ?: snapshot.userParameters.goal
        val newEx = ActiveWorkoutEngine.buildWorkoutExerciseFromCatalogItem(
            item = item,
            snapshot = snapshot.toStartingWeightSnapshot(),
            goal = activeProgramGoal,
            experience = snapshot.userParameters.level,
            compoundStepKg = snapshot.appSettings.compoundWeightStepKg,
            isolationStepKg = snapshot.appSettings.isolationWeightStepKg,
            nowMs = nowProvider(),
        )
        val newIndex = draft.exercises.size
        updateDraft(flushImmediately = true) { session ->
            session.copy(exercises = session.exercises + newEx)
        }
        newEx.sets.forEachIndexed { setIdx, st ->
            val key = setKey(newEx, setIdx)
            lastValidWeightBySetKey[key] = st.weightKg
            val base = st.weightKg?.takeIf { it > 0.0 } ?: st.previousWeightKg?.takeIf { it > 0.0 }
            if (base != null) {
                knownBaseWeightBySetKey[key] = base
            }
        }
        setSelectedExerciseIndex(newIndex)
        playerControls.update {
            it.copy(
                selectedExerciseIndex = newIndex,
                showAddExerciseSheet = false,
                showExerciseJumpSheet = false,
            )
        }
    }

    fun onRemoveExerciseFromActiveWorkout(exerciseIndex: Int) {
        val draft = localDraft.value ?: return
        if (draft.exercises.size <= 1) return
        val removedEx = draft.exercises.getOrNull(exerciseIndex)
        val nextList = ActiveWorkoutEngine.removeExercise(draft.exercises, exerciseIndex)
        if (removedEx != null) {
            val prefix = "${removedEx.id}_"
            lastValidWeightBySetKey.keys.removeAll { it.startsWith(prefix) }
            knownBaseWeightBySetKey.keys.removeAll { it.startsWith(prefix) }
            confirmedWeightBySetKey.keys.removeAll { it.startsWith(prefix) }
            if (lastVetoedSetKey?.startsWith(prefix) == true) {
                lastVetoedSetKey = null
            }
        }
        updateDraft(flushImmediately = true) { it.copy(exercises = nextList) }
        val safeIdx = playerControls.value.selectedExerciseIndex.coerceIn(0, (nextList.size - 1).coerceAtLeast(0))
        setSelectedExerciseIndex(safeIdx)
        playerControls.update {
            it.copy(
                selectedExerciseIndex = safeIdx,
                deletedSetUndo = null,
                pendingWeightConfirmation = null,
                safetyVetoBanner = null,
            )
        }
    }

    // Rest Timer Controls (strictly single active timer)
    fun onStartRestTimer(exerciseIndex: Int) {
        val draft = localDraft.value ?: return
        val targetEx = draft.exercises.getOrNull(exerciseIndex) ?: return
        val defaultSec = latestSnapshot.value?.appSettings?.defaultRestSeconds ?: 90
        startRestTimerInternal(
            durationSeconds = targetEx.restSeconds.takeIf { it > 0 } ?: defaultSec,
            exerciseId = targetEx.exerciseId,
            exerciseName = targetEx.name,
        )
    }

    fun onToggleRestTimerPause() {
        val currentState = localRestTimerState.value as? RestTimerLocalState.Active ?: return
        val monoNow = elapsedRealtimeProvider()
        val wallNow = nowProvider()
        clockNowMs.value = wallNow
        monotonicNowMs.value = monoNow
        val monoTimer = currentState.asMonotonicTimer()
        if (RestTimerEngine.isExpired(monoTimer, monoNow)) {
            setRestTimerState(timer = null, monotonicEndMs = null)
            _effects.tryEmit(ActiveWorkoutEffect.RestTimerFinished)
            return
        }
        val nextMono = if (RestTimerEngine.isPaused(monoTimer)) {
            RestTimerEngine.resume(monoTimer, monoNow)
        } else {
            RestTimerEngine.pause(monoTimer, monoNow)
        }
        setRestTimerFromMonotonic(nextMono, monoNow = monoNow, wallNow = wallNow)
    }

    fun onAdjustRestTimer(deltaSeconds: Int) {
        val currentState = localRestTimerState.value as? RestTimerLocalState.Active ?: return
        val monoNow = elapsedRealtimeProvider()
        val wallNow = nowProvider()
        clockNowMs.value = wallNow
        monotonicNowMs.value = monoNow
        val nextMono = RestTimerEngine.adjustRemaining(currentState.asMonotonicTimer(), deltaSeconds, monoNow)
        setRestTimerFromMonotonic(nextMono, monoNow = monoNow, wallNow = wallNow)
    }

    fun onSetRestTimerPreset(seconds: Int, exerciseIndex: Int? = null) {
        val monoNow = elapsedRealtimeProvider()
        val wallNow = nowProvider()
        clockNowMs.value = wallNow
        monotonicNowMs.value = monoNow
        val currentState = localRestTimerState.value as? RestTimerLocalState.Active
        val targetEx = exerciseIndex?.let { localDraft.value?.exercises?.getOrNull(it) }
        val nextMono = if (currentState != null) {
            RestTimerEngine.setDurationPreset(currentState.asMonotonicTimer(), seconds, monoNow)
        } else {
            RestTimerEngine.start(
                durationSeconds = seconds,
                exerciseId = targetEx?.exerciseId,
                exerciseName = targetEx?.name.orEmpty(),
                nowMs = monoNow,
            )
        }
        setRestTimerFromMonotonic(nextMono, monoNow = monoNow, wallNow = wallNow)
    }

    fun onSkipRestTimer() {
        setRestTimerState(timer = null, monotonicEndMs = null)
    }

    // Notes, RPE, Finish & Cancel Workout
    fun onUpdateWorkoutNotes(notes: String) {
        updateDraft(flushImmediately = false) { it.copy(notes = notes) }
    }

    fun onUpdateWorkoutSessionRpe(sessionRpe: Int?) {
        updateDraft(flushImmediately = false) { it.copy(sessionRpe = sessionRpe) }
    }

    fun onRequestFinishWorkout() {
        flushDraftImmediately()
        clockNowMs.value = nowProvider()
        playerControls.update {
            it.copy(
                showFinishSummaryModal = true,
                finishErrorMessage = null,
            )
        }
    }

    fun onDismissFinishWorkout() {
        playerControls.update { it.copy(showFinishSummaryModal = false, finishErrorMessage = null) }
    }

    fun onConfirmFinishWorkout(notes: String?, sessionRpe: Int? = null) {
        if (playerControls.value.isSavingFinish || isCancellingWorkout) return
        val rawDraft = localDraft.value ?: return
        autosaveJob?.cancel()
        autosaveJob = null
        val draftToComplete = sanitizeDraftWeightsForPersistence(rawDraft)
        suppressedDraftId = draftToComplete.id
        playerControls.update { it.copy(isSavingFinish = true, finishErrorMessage = null) }

        viewModelScope.launch {
            val result = repository.completeWorkoutSession(
                draft = draftToComplete,
                notes = notes,
                sessionRpe = sessionRpe,
                nowMs = nowProvider(),
            )
            result.onSuccess { completed ->
                autosaveJob?.cancel()
                autosaveJob = null
                suppressedDraftId = completed.id
                pendingLaunchDraftId = null
                clearWeightTracking()
                localDraft.value = null
                localRestTimerState.value = RestTimerLocalState.Cleared
                setPlayerOpenState(false)
                setSelectedExerciseIndex(0)
                playerControls.value = PlayerLocalControls(isPlayerOpen = false, selectedExerciseIndex = 0)
                controls.update {
                    it.copy(
                        completedSummarySession = completed,
                        noticeBanner = "Тренировка «${completed.name}» сохранена в историю",
                    )
                }
            }.onFailure { err ->
                if (err is CancellationException) throw err
                suppressedDraftId = null
                playerControls.update {
                    it.copy(
                        isSavingFinish = false,
                        finishErrorMessage = err.message ?: "Не удалось завершить тренировку",
                    )
                }
            }
        }
    }

    fun onRequestCancelWorkout() {
        if (playerControls.value.isSavingFinish || isCancellingWorkout) return
        playerControls.update { it.copy(showCancelConfirmDialog = true) }
    }

    fun onDismissCancelWorkout() {
        playerControls.update { it.copy(showCancelConfirmDialog = false) }
    }

    fun onConfirmCancelWorkout() {
        if (playerControls.value.isSavingFinish || isCancellingWorkout) return
        val draftId = localDraft.value?.id ?: latestSnapshot.value?.activeDraft?.id
        autosaveJob?.cancel()
        autosaveJob = null
        isCancellingWorkout = true
        playerControls.update { it.copy(showCancelConfirmDialog = false) }

        viewModelScope.launch {
            try {
                repository.cancelActiveWorkoutDraft(draftId)
                suppressedDraftId = draftId
                pendingLaunchDraftId = null
                clearWeightTracking()
                localDraft.value = null
                localRestTimerState.value = RestTimerLocalState.Cleared
                setPlayerOpenState(false)
                setSelectedExerciseIndex(0)
                playerControls.value = PlayerLocalControls(isPlayerOpen = false, selectedExerciseIndex = 0)
                controls.update { it.copy(noticeBanner = "Активная тренировка отменена") }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                suppressedDraftId = null
                val errorMsg = t.message?.takeIf { it.isNotBlank() } ?: "Не удалось отменить тренировку"
                controls.update { it.copy(noticeBanner = errorMsg) }
                playerControls.update {
                    it.copy(
                        showCancelConfirmDialog = false,
                        safetyVetoBanner = if (it.isPlayerOpen) errorMsg else it.safetyVetoBanner,
                        finishErrorMessage = if (it.showFinishSummaryModal) errorMsg else it.finishErrorMessage,
                    )
                }
            } finally {
                isCancellingWorkout = false
            }
        }
    }

    fun onRecordPostWorkoutWellbeing(rating: Int?, skipped: Boolean) {
        val session = controls.value.completedSummarySession ?: return
        controls.update { it.copy(completedSummarySession = null) }
        launchGuarded("post_wellbeing_${session.id}") {
            repository.recordPostWorkoutWellbeing(
                sessionId = session.id,
                rating = rating,
                skipped = skipped,
            )
        }
    }

    fun onDismissCompletionScreen() {
        val session = controls.value.completedSummarySession
        controls.update { it.copy(completedSummarySession = null) }
        if (session != null && session.postWorkoutWellbeingStatus == null) {
            launchGuarded("post_wellbeing_${session.id}") {
                repository.recordPostWorkoutWellbeing(
                    sessionId = session.id,
                    rating = null,
                    skipped = true,
                )
            }
        }
    }

    fun onFlushPlayerState() {
        flushDraftImmediately()
    }

    fun onDismissNotice() {
        controls.update { it.copy(noticeBanner = null) }
    }

    override fun onCleared() {
        super.onCleared()
        autosaveJob?.cancel()
        autosaveJob = null
        val draft = localDraft.value
        if (draft != null && !playerControls.value.isSavingFinish && !isCancellingWorkout && draft.id != suppressedDraftId) {
            repository.enqueueSaveActiveDraft(sanitizeDraftWeightsForPersistence(draft))
        }
    }

    private fun startRestTimerInternal(
        durationSeconds: Int,
        exerciseId: String?,
        exerciseName: String,
    ) {
        val monoNow = elapsedRealtimeProvider()
        val wallNow = nowProvider()
        clockNowMs.value = wallNow
        monotonicNowMs.value = monoNow
        val nextMono = RestTimerEngine.start(
            durationSeconds = durationSeconds,
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            nowMs = monoNow,
        )
        setRestTimerFromMonotonic(nextMono, monoNow = monoNow, wallNow = wallNow)
    }

    private fun RestTimerLocalState.Active.asMonotonicTimer(): RestTimerState =
        if (monotonicEndMs != null) timer.copy(endTimestampMs = monotonicEndMs) else timer

    private fun setRestTimerFromMonotonic(
        monotonicTimer: RestTimerState?,
        monoNow: Long,
        wallNow: Long,
    ) {
        if (monotonicTimer == null) {
            setRestTimerState(timer = null, monotonicEndMs = null)
            return
        }
        val monoEnd = monotonicTimer.endTimestampMs
        val persistedTimer = if (monoEnd != null) {
            val remainingMs = (monoEnd - monoNow).coerceAtLeast(0L)
            monotonicTimer.copy(endTimestampMs = wallNow + remainingMs)
        } else {
            monotonicTimer
        }
        setRestTimerState(timer = persistedTimer, monotonicEndMs = monoEnd)
    }

    private fun setRestTimerState(
        timer: RestTimerState?,
        monotonicEndMs: Long?,
    ) {
        localRestTimerState.value = if (timer == null) {
            RestTimerLocalState.Cleared
        } else {
            RestTimerLocalState.Active(timer = timer, monotonicEndMs = monotonicEndMs)
        }
        repository.enqueueSaveRestTimerState(timer)
    }

    private fun setPlayerOpenState(open: Boolean) {
        savedStateHandle[KEY_PLAYER_OPEN] = open
        playerControls.update { it.copy(isPlayerOpen = open) }
    }

    private fun setSelectedExerciseIndex(index: Int) {
        savedStateHandle[KEY_SELECTED_EXERCISE_INDEX] = index
        playerControls.update { it.copy(selectedExerciseIndex = index) }
    }

    private fun setKey(exercise: WorkoutExercise, setIndex: Int): String {
        val setToken = exercise.sets.getOrNull(setIndex)?.setId ?: "idx_$setIndex"
        return "${exercise.id}_$setToken"
    }

    private fun clearWeightTracking() {
        lastValidWeightBySetKey.clear()
        knownBaseWeightBySetKey.clear()
        confirmedWeightBySetKey.clear()
        lastVetoedSetKey = null
    }

    private fun hydrateWeightTrackingFromDraft(draft: WorkoutSession?) {
        clearWeightTracking()
        draft?.exercises?.forEach { ex ->
            ex.sets.forEachIndexed { idx, set ->
                val key = setKey(ex, idx)
                lastValidWeightBySetKey[key] = set.weightKg
                val known = set.weightKg?.takeIf { it > 0.0 } ?: set.previousWeightKg?.takeIf { it > 0.0 }
                if (known != null) {
                    knownBaseWeightBySetKey[key] = known
                }
            }
        }
    }

    private fun sanitizeDraftWeightsForPersistence(draft: WorkoutSession): WorkoutSession {
        val snapshot = latestSnapshot.value ?: return draft
        val safetySnapshot = snapshot.toSafetySnapshot()
        var modified = false
        val updatedExercises = draft.exercises.map { ex ->
            if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, snapshot.customExercises)) {
                ex
            } else {
                var exModified = false
                val updatedSets = ex.sets.mapIndexed { setIndex, set ->
                    val setToken = set.setId ?: "idx_$setIndex"
                    val key = "${ex.id}_$setToken"
                    val proposed = set.weightKg
                    val hasValidTracking = lastValidWeightBySetKey.containsKey(key)
                    val trackedValid = lastValidWeightBySetKey[key]
                    val matchesAcceptedWeight = hasValidTracking && trackedValid == proposed
                    val isExplicitlyConfirmed = confirmedWeightBySetKey[key] == proposed

                    if (proposed != null && !matchesAcceptedWeight && !isExplicitlyConfirmed) {
                        val currentBase = trackedValid?.takeIf { it != proposed }
                            ?: knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
                            ?: set.previousWeightKg
                        val check = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                            exercise = ExerciseSafetyCandidate(
                                exerciseId = ex.exerciseId,
                                name = ex.name,
                                targetMuscle = ex.targetMuscle.rawKey,
                                secondaryMuscles = ex.secondaryMuscles,
                                requiredEquipment = ex.requiredEquipment?.rawKey,
                                isBodyweight = ex.isBodyweight,
                                targetWeight = proposed,
                            ),
                            proposedWeightKg = proposed,
                            currentSetWeightKg = currentBase,
                            data = safetySnapshot,
                        )
                        if (!check.allowed) {
                            exModified = true
                            modified = true
                            val fallback = if (hasValidTracking) {
                                trackedValid?.takeIf { it != proposed }
                            } else {
                                knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
                                    ?: set.previousWeightKg
                                    ?: check.comparisonBaseWeightKg.takeIf { it > 0.0 }
                            }
                            set.copy(weightKg = fallback)
                        } else {
                            set
                        }
                    } else {
                        set
                    }
                }
                if (exModified) ex.copy(sets = updatedSets) else ex
            }
        }
        return if (modified) draft.copy(exercises = updatedExercises) else draft
    }

    private fun updateDraft(
        flushImmediately: Boolean,
        transform: (WorkoutSession) -> WorkoutSession,
    ) {
        if (playerControls.value.isSavingFinish || isCancellingWorkout) return
        val current = localDraft.value ?: return
        if (current.id == suppressedDraftId) return
        val updated = transform(current)
        localDraft.value = updated
        if (flushImmediately) {
            autosaveJob?.cancel()
            autosaveJob = null
            repository.enqueueSaveActiveDraft(sanitizeDraftWeightsForPersistence(updated))
        } else {
            autosaveJob?.cancel()
            autosaveJob = viewModelScope.launch {
                delay(AUTOSAVE_DEBOUNCE_MS)
                val latest = localDraft.value ?: return@launch
                if (playerControls.value.isSavingFinish || isCancellingWorkout || latest.id == suppressedDraftId) {
                    return@launch
                }
                repository.enqueueSaveActiveDraft(sanitizeDraftWeightsForPersistence(latest))
            }
        }
    }

    private fun flushDraftImmediately() {
        autosaveJob?.cancel()
        autosaveJob = null
        if (playerControls.value.isSavingFinish || isCancellingWorkout) return
        val draft = localDraft.value ?: return
        if (draft.id == suppressedDraftId) return
        repository.enqueueSaveActiveDraft(sanitizeDraftWeightsForPersistence(draft))
    }
}
