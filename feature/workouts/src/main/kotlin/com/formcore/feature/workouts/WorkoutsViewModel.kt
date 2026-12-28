package com.formcore.feature.workouts

import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.RemoveSetOutcome
import com.formcore.core.domain.RestTimerEngine
import com.formcore.core.domain.SetToggleOutcome
import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.domain.WorkoutsRepository
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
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
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Collections
import javax.inject.Inject

@HiltViewModel
class WorkoutsViewModel private constructor(
    private val stateAssembler: WorkoutsStateAssembler,
    private val programUseCases: WorkoutProgramUseCases,
    private val sessionUseCases: WorkoutSessionUseCases,
    private val savedStateHandle: SavedStateHandle,
    private val computeDispatcher: CoroutineDispatcher,
    private val nowProvider: () -> Long,
    private val elapsedRealtimeProvider: () -> Long,
) : ViewModel() {

    @Inject
    constructor(
        stateAssembler: WorkoutsStateAssembler,
        programUseCases: WorkoutProgramUseCases,
        sessionUseCases: WorkoutSessionUseCases,
        savedStateHandle: SavedStateHandle,
    ) : this(
        stateAssembler = stateAssembler,
        programUseCases = programUseCases,
        sessionUseCases = sessionUseCases,
        savedStateHandle = savedStateHandle,
        computeDispatcher = Dispatchers.Default,
        nowProvider = { System.currentTimeMillis() },
        elapsedRealtimeProvider = { SystemClock.elapsedRealtime() },
    )

    internal constructor(
        repository: WorkoutsRepository,
        savedStateHandle: SavedStateHandle,
        computeDispatcher: CoroutineDispatcher,
        nowProvider: () -> Long = { System.currentTimeMillis() },
        elapsedRealtimeProvider: () -> Long = nowProvider,
    ) : this(
        stateAssembler = WorkoutsStateAssembler(repository),
        programUseCases = WorkoutProgramUseCases(repository),
        sessionUseCases = WorkoutSessionUseCases(repository),
        savedStateHandle = savedStateHandle,
        computeDispatcher = computeDispatcher,
        nowProvider = nowProvider,
        elapsedRealtimeProvider = elapsedRealtimeProvider,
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

    private val weightGuard = WorkoutPlayerWeightGuard()
    private var autosaveJob: Job? = null
    private var hasHydratedFromStore = false
    @Volatile
    private var suppressedDraftId: String? = null
    private var pendingLaunchDraftId: String? = null
    private var isLaunchingWorkout = false
    private var isCancellingWorkout = false
    private val isAppInForeground = MutableStateFlow(true)
    private var lastEmittedExpiredEndMs: Long? = null
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    init {
        viewModelScope.launch {
            programUseCases.ensureInitialDataSeeded()
        }

        viewModelScope.launch {
            programUseCases.observeWorkoutsSnapshot().collect { snapshot ->
                onSnapshotReceived(snapshot)
            }
        }

        viewModelScope.launch {
            combine(localDraft, localRestTimerState, isAppInForeground) { draft, restState, inForeground ->
                if (!inForeground) return@combine false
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
                            expireRestTimerOnce(
                                timer = currentRest.timer,
                                emitEffect = isAppInForeground.value,
                            )
                        }
                    }
                }
        }
    }

    private fun expireRestTimerOnce(timer: RestTimerState, emitEffect: Boolean) {
        val endKey = timer.endTimestampMs ?: -1L
        localRestTimerState.value = RestTimerLocalState.Cleared
        sessionUseCases.enqueueSaveRestTimerState(null)
        if (emitEffect && (endKey <= 0L || lastEmittedExpiredEndMs != endKey)) {
            if (endKey > 0L) {
                lastEmittedExpiredEndMs = endKey
            }
            _effects.tryEmit(ActiveWorkoutEffect.RestTimerFinished)
        }
    }

    fun onAppForegroundChanged(inForeground: Boolean) {
        isAppInForeground.value = inForeground
        if (inForeground) {
            val wallNow = nowProvider()
            val monoNow = elapsedRealtimeProvider()
            clockNowMs.value = wallNow
            monotonicNowMs.value = monoNow
            val currentRest = localRestTimerState.value
            if (currentRest is RestTimerLocalState.Active &&
                RestTimerEngine.isExpired(currentRest.asMonotonicTimer(), monoNow)
            ) {
                // Timer expired while backgrounded: background AlarmReceiver owns the alert,
                // so clear silently to avoid duplicate chime/vibration.
                expireRestTimerOnce(timer = currentRest.timer, emitEffect = false)
            }
        }
    }

    fun onToggleRestTimerSound() {
        val currentEnabled = latestSnapshot.value?.appSettings?.soundOnTimerEnd ?: true
        val nextEnabled = !currentEnabled
        viewModelScope.launch {
            sessionUseCases.setRestTimerSoundEnabled(nextEnabled)
        }
    }

    private fun onSnapshotReceived(snapshot: WorkoutsSnapshot) {
        latestSnapshot.value = snapshot
        val storeDraft = snapshot.activeDraft?.let { draft ->
            draft.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(draft.exercises))
        }
        if (!hasHydratedFromStore) {
            hasHydratedFromStore = true
            if (localDraft.value == null && storeDraft != null && storeDraft.id != suppressedDraftId) {
                localDraft.value = storeDraft
                weightGuard.hydrateFromDraft(storeDraft)
            }
            if (localRestTimerState.value is RestTimerLocalState.Unhydrated) {
                val storeTimer = snapshot.activeRestTimer
                if (storeTimer != null) {
                    val now = nowProvider()
                    val monoNow = elapsedRealtimeProvider()
                    monotonicNowMs.value = monoNow
                    if (RestTimerEngine.isExpired(storeTimer, now)) {
                        localRestTimerState.value = RestTimerLocalState.Cleared
                        sessionUseCases.enqueueSaveRestTimerState(null)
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
                    weightGuard.clear()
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
                    weightGuard.hydrateFromDraft(storeDraft)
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

    private val localDateFlow: Flow<LocalDate> = flow {
        while (true) {
            emit(LocalDate.now())
            val waitMs = DateUtils.millisUntilNextLocalMidnight(nowProvider()).coerceAtLeast(1_000L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    val uiState: StateFlow<WorkoutsUiState> = combine(
        programUseCases.observeWorkoutsSnapshot(),
        controls,
        playerControls,
        combine(localDraft, localRestTimerState, localDateFlow) { d, r, today -> Triple(d, r, today) },
    ) { snapshot, ui, playerUi, (draftOverride, restState, today) ->
        stateAssembler.mapToBaseState(
            snapshot = snapshot,
            ui = ui,
            playerUi = playerUi,
            draftOverride = draftOverride,
            restState = restState,
            suppressedDraftId = suppressedDraftId,
            nowMs = nowProvider(),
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
        stateAssembler.computeTimersState(
            draftOverride = draftOverride,
            restState = restState,
            snapshot = snapshot,
            suppressedDraftId = suppressedDraftId,
            nowMs = nowMs,
            monoNowMs = monoNowMs,
        )
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WorkoutTimersUiState(),
        )

    val rootOverlayState: StateFlow<WorkoutsRootOverlayState> = combine(
        programUseCases.observeWorkoutsSnapshot(),
        controls,
        playerControls,
        localDraft,
    ) { snapshot, ui, playerUi, draftOverride ->
        stateAssembler.computeRootOverlayState(
            snapshot = snapshot,
            ui = ui,
            playerUi = playerUi,
            draftOverride = draftOverride,
            suppressedDraftId = suppressedDraftId,
        )
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WorkoutsRootOverlayState(),
        )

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
                ),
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

    fun onToggleFavorite(exerciseId: String) {
        launchGuarded("fav_$exerciseId") {
            val isFav = exerciseId in (latestSnapshot.value?.favoriteExerciseIds ?: emptySet())
            programUseCases.toggleFavorite(exerciseId, isFav)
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
            programUseCases.saveCustomExercise(item)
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
            programUseCases.deleteCustomExercise(exerciseId)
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
            val adopted = programUseCases.adoptDirectionProgram(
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

    fun onGenerateLocalProgram(
        params: GeneratorParams,
        syncToSchedule: Boolean,
        updatedEquipment: List<EquipmentItem>? = null,
    ) {
        if (controls.value.isGenerating) return
        launchGuarded("generate_program") {
            controls.update { it.copy(isGenerating = true, generatorErrorMessage = null) }
            if (updatedEquipment != null) {
                programUseCases.saveEquipmentList(updatedEquipment)
            }
            programUseCases.generateLocalProgram(params, syncToSchedule)
                .onSuccess { generated ->
                    controls.update {
                        it.copy(
                            isGenerating = false,
                            showGeneratorSheet = false,
                            selectedProgramId = generated.id,
                            programFilter = ProgramFilterStatus.ALL,
                            noticeBanner = "Программа «${generated.name}» создана алгоритмом под ваш инвентарь и Safety Guard",
                        )
                    }
                }
                .onFailure { err ->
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
        val blank = programUseCases.createBlankProgramTemplate(
            defaultGoal = latestSnapshot.value?.userParameters?.goal,
            nowMs = nowProvider(),
            today = LocalDate.now(),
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
            val normalized = programUseCases.saveEditedProgram(program, syncToSchedule)
            controls.update {
                it.copy(
                    editingProgram = null,
                    selectedProgramId = normalized.id,
                    noticeBanner = "Программа «${normalized.name}» сохранена",
                )
            }
        }
    }

    fun evaluateCandidateForEditor(exercise: ExerciseLibraryItem, targetWeight: Double?): ExerciseSafetyBannerInfo =
        programUseCases.evaluateCandidateForEditor(
            snapshot = latestSnapshot.value,
            exercise = exercise,
            targetWeight = targetWeight,
        )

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
            programUseCases.updateProgramGoal(programId, goal)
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
            programUseCases.deleteProgram(programId)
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
            programUseCases.setProgramStatus(programId, status)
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
            val copy = programUseCases.duplicateProgram(programId)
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
            programUseCases.syncProgramToSchedule(programId)
            controls.update {
                it.copy(
                    managementProgramId = null,
                    noticeBanner = "Тренировки синхронизированы с недельным расписанием",
                )
            }
        }
    }

    fun computeLiveStatsFor(program: WorkoutProgram): ProgramCompletionStats =
        programUseCases.computeLiveStatsFor(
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
            programUseCases.saveEquipmentList(items)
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
            programUseCases.resetEquipmentToDefaults()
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
            programUseCases.saveUserFitnessParameters(params)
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
        if (!preview.safetyEvaluation.allowed) return
        launchConfirmedWorkout(preview.program, preview.day, replaceExisting = false, overrideDate = preview.overrideDate)
    }

    fun onConfirmStalePainAction(
        preview: WorkoutLaunchPreviewState,
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
    ) {
        launchGuarded("confirm_stale_pain") {
            controls.update { it.copy(showStalePainDialog = false) }
            val reEval = sessionUseCases.recordStalePainAndReEvaluate(
                staleAreas = staleAreas,
                keepPain = keepPain,
                day = preview.day,
            )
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
            val snap = latestSnapshot.value ?: sessionUseCases.getLatestSnapshot()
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
                    when (val target = sessionUseCases.resolveExternalStartTarget(snap, request)) {
                        is ExternalStartTargetResolution.OpenPreview -> {
                            controls.update {
                                it.copy(
                                    activeSubTab = WorkoutsMainSubTab.PROGRAMS,
                                    selectedProgramId = target.program.id,
                                    launchPreviewRequest = target.program.id to target.day.id,
                                    launchPreviewOverrideDate = request.dateIso,
                                    showStalePainDialog = false,
                                )
                            }
                        }
                        ExternalStartTargetResolution.FallbackQuickStart -> {
                            controls.update { it.copy(activeSubTab = WorkoutsMainSubTab.PROGRAMS) }
                            launchQuickStartWorkout(overrideDate = request.dateIso, replaceExisting = false)
                        }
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
        launchDraftInternal(
            replaceExisting = replaceExisting,
            onConflictWithExisting = {
                controls.update {
                    it.copy(
                        launchPreviewRequest = null,
                        launchPreviewOverrideDate = null,
                        showStalePainDialog = false,
                        pendingReplaceDraftRequest = program to day,
                        pendingReplaceDraftOverrideDate = overrideDate,
                    )
                }
            },
            fallbackErrorMessage = "Не удалось запустить тренировку",
        ) {
            sessionUseCases.startProgramWorkoutDraft(program, day, overrideDate)
        }
    }

    private fun launchQuickStartWorkout(
        overrideDate: String? = null,
        replaceExisting: Boolean = false,
    ) {
        launchDraftInternal(
            replaceExisting = replaceExisting,
            onConflictWithExisting = {
                controls.update {
                    it.copy(
                        launchPreviewRequest = null,
                        launchPreviewOverrideDate = null,
                        showStalePainDialog = false,
                        pendingReplaceQuickStartDate = overrideDate ?: DateUtils.formatLocalIsoDate(LocalDate.now()),
                    )
                }
            },
            fallbackErrorMessage = "Не удалось запустить свободную тренировку",
        ) {
            sessionUseCases.startQuickWorkoutDraft(overrideDate)
        }
    }

    private fun launchDraftInternal(
        replaceExisting: Boolean,
        onConflictWithExisting: () -> Unit,
        fallbackErrorMessage: String,
        createDraft: suspend () -> WorkoutSession,
    ) {
        if (isLaunchingWorkout || isCancellingWorkout) return
        val existingDraft = localDraft.value ?: latestSnapshot.value?.activeDraft?.takeIf { it.id != suppressedDraftId }
        if (existingDraft != null && !replaceExisting) {
            onConflictWithExisting()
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
                pendingReplaceQuickStartDate = null,
                pendingReplaceRepeatSession = null,
            )
        }

        viewModelScope.launch {
            var cancelSucceeded = false
            try {
                if (oldDraftId != null && replaceExisting) {
                    suppressedDraftId = oldDraftId
                    sessionUseCases.cancelActiveWorkoutDraft(oldDraftId)
                    cancelSucceeded = true
                    localDraft.value = null
                    localRestTimerState.value = RestTimerLocalState.Cleared
                    weightGuard.clear()
                }
                val rawDraft = createDraft()
                val draft = rawDraft.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(rawDraft.exercises))
                pendingLaunchDraftId = draft.id
                suppressedDraftId = null
                weightGuard.hydrateFromDraft(draft)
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
                        pendingReplaceQuickStartDate = null,
                        pendingReplaceRepeatSession = null,
                        completedSummarySession = null,
                    )
                }
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                suppressedDraftId = null
                if (!cancelSucceeded && previousLocalDraft != null) {
                    localDraft.value = previousLocalDraft
                    localRestTimerState.value = previousRestState
                    weightGuard.hydrateFromDraft(previousLocalDraft)
                } else if (cancelSucceeded) {
                    weightGuard.clear()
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
                        noticeBanner = t.message?.takeIf { msg -> msg.isNotBlank() } ?: fallbackErrorMessage,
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
                pendingReplaceRepeatSession = null,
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

    fun onRepeatWorkout(sourceSession: WorkoutSession, replaceExisting: Boolean = false) {
        launchDraftInternal(
            replaceExisting = replaceExisting,
            onConflictWithExisting = {
                controls.update {
                    it.copy(
                        launchPreviewRequest = null,
                        launchPreviewOverrideDate = null,
                        showStalePainDialog = false,
                        pendingReplaceRepeatSession = sourceSession,
                    )
                }
            },
            fallbackErrorMessage = "Не удалось повторить тренировку",
        ) {
            sessionUseCases.repeatWorkoutSession(sourceSession)
        }
    }

    fun onConfirmReplaceDraftAndRepeat() {
        if (isLaunchingWorkout || isCancellingWorkout) return
        val source = controls.value.pendingReplaceRepeatSession ?: return
        controls.update { it.copy(pendingReplaceRepeatSession = null) }
        onRepeatWorkout(sourceSession = source, replaceExisting = true)
    }

    fun onDismissReplaceRepeatDialog() {
        controls.update { it.copy(pendingReplaceRepeatSession = null) }
    }

    // Active Workout Player Actions
    fun onResumeActiveDraft() {
        val draft = localDraft.value
            ?: latestSnapshot.value?.activeDraft?.takeIf { it.id != suppressedDraftId }
            ?: return
        if (draft.id == suppressedDraftId) return
        if (localDraft.value == null) {
            localDraft.value = draft
            weightGuard.hydrateFromDraft(draft)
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
        weightGuard.clearLastVetoed()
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
        weightGuard.trackWeightInputChanged(ex, setIndex)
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
        val snapshot = latestSnapshot.value
        return when (val outcome = weightGuard.commitSetWeight(draft, snapshot, exerciseIndex, setIndex)) {
            WeightCommitOutcome.Passed -> WeightCommitResult.PASSED
            is WeightCommitOutcome.RequiresConfirmation -> {
                playerControls.update { it.copy(pendingWeightConfirmation = outcome.confirmation) }
                WeightCommitResult.REQUIRES_CONFIRMATION
            }
            is WeightCommitOutcome.Vetoed -> {
                if (outcome.shouldRewriteDraftWeight) {
                    val customExercises = snapshot?.customExercises.orEmpty()
                    updateDraft(flushImmediately = true) { session ->
                        session.copy(
                            exercises = ActiveWorkoutEngine.updateSetWeight(
                                exercises = session.exercises,
                                exerciseIndex = exerciseIndex,
                                setIndex = setIndex,
                                newWeightKg = outcome.fallbackWeightKg,
                                customExercises = customExercises,
                            ),
                        )
                    }
                }
                playerControls.update { it.copy(safetyVetoBanner = outcome.reason) }
                WeightCommitResult.VETOED
            }
        }
    }

    fun onAdjustSetWeight(exerciseIndex: Int, setIndex: Int, deltaKg: Double) {
        val draft = localDraft.value ?: return
        val snapshot = latestSnapshot.value ?: return
        when (val outcome = weightGuard.evaluateAdjustSetWeight(draft, snapshot, exerciseIndex, setIndex, deltaKg)) {
            WeightAdjustOutcome.NoOp -> Unit
            is WeightAdjustOutcome.RequiresConfirmation -> {
                playerControls.update { it.copy(pendingWeightConfirmation = outcome.confirmation) }
            }
            is WeightAdjustOutcome.Vetoed -> {
                playerControls.update { it.copy(safetyVetoBanner = outcome.reason) }
            }
            is WeightAdjustOutcome.Updated -> {
                updateDraft(flushImmediately = false) { session ->
                    session.copy(
                        exercises = ActiveWorkoutEngine.updateSetWeight(
                            exercises = session.exercises,
                            exerciseIndex = exerciseIndex,
                            setIndex = setIndex,
                            newWeightKg = outcome.nextWeightKg,
                            customExercises = snapshot.customExercises,
                        ),
                    )
                }
                playerControls.update { it.copy(safetyVetoBanner = null) }
            }
        }
    }

    fun onConfirmPendingWeightJump() {
        val pending = playerControls.value.pendingWeightConfirmation ?: return
        val customExercises = latestSnapshot.value?.customExercises.orEmpty()
        weightGuard.confirmPendingWeightJump(localDraft.value, pending)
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
        val currentSet = draft?.exercises?.getOrNull(pending.exerciseIndex)?.sets?.getOrNull(pending.setIndex)
        if (currentSet != null) {
            val safeFallback = weightGuard.resolveDismissFallback(draft, pending)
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

    fun onSetRirChanged(exerciseIndex: Int, setIndex: Int, newRir: Int?) {
        val sanitized = SetEffortMath.sanitizeRir(newRir)
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetRir(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    newRir = sanitized,
                ),
            )
        }
    }

    fun onSetRpeChanged(exerciseIndex: Int, setIndex: Int, newRpe: Int?) {
        val sanitized = SetEffortMath.sanitizeRpe(newRpe)
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetRpe(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    newRpe = sanitized,
                ),
            )
        }
    }

    fun onSetTypeChanged(exerciseIndex: Int, setIndex: Int, setType: SetType) {
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.updateSetType(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    setIndex = setIndex,
                    setType = setType,
                ),
            )
        }
    }

    fun onToggleSetComplete(exerciseIndex: Int, setIndex: Int) {
        val draft = localDraft.value ?: return
        val targetEx = draft.exercises.getOrNull(exerciseIndex) ?: return
        val targetSet = targetEx.sets.getOrNull(setIndex) ?: return

        if (playerControls.value.pendingWeightConfirmation != null) return
        if (weightGuard.consumeLastVetoedIfMatches(targetEx, setIndex)) return

        if (!targetSet.completed && targetSet.weightKg != null) {
            val commitResult = onCommitSetWeight(exerciseIndex, setIndex)
            if (commitResult != WeightCommitResult.PASSED) {
                if (commitResult == WeightCommitResult.VETOED) {
                    weightGuard.consumeLastVetoedIfMatches(targetEx, setIndex)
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

        for (setIdx in targetEx.sets.indices) {
            if (targetEx.sets[setIdx].weightKg != null) {
                if (onCommitSetWeight(exerciseIndex, setIdx) != WeightCommitResult.PASSED) {
                    return
                }
            }
        }

        val customExercises = latestSnapshot.value?.customExercises.orEmpty()
        val previousSets = latestSnapshot.value?.let { snap ->
            ActiveWorkoutEngine.findPreviousExerciseSets(
                exercise = targetEx,
                historicalSessions = snap.workoutSessions,
                customExercises = customExercises,
            )
        }
        updateDraft(flushImmediately = true) { session ->
            session.copy(
                exercises = ActiveWorkoutEngine.addSet(
                    exercises = session.exercises,
                    exerciseIndex = exerciseIndex,
                    customExercises = customExercises,
                    previousWorkoutSets = previousSets,
                ),
            )
        }
        localDraft.value?.exercises?.getOrNull(exerciseIndex)?.let { updatedEx ->
            weightGuard.trackAddedSet(updatedEx)
        }
    }

    fun onDeleteSet(exerciseIndex: Int, setIndex: Int) {
        val draft = localDraft.value ?: return
        val outcome: RemoveSetOutcome = ActiveWorkoutEngine.removeSet(draft.exercises, exerciseIndex, setIndex)
        val removed = outcome.removedSet ?: return
        draft.exercises.getOrNull(exerciseIndex)?.let { ex ->
            weightGuard.trackRemovedSet(ex, setIndex)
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
            weightGuard.trackRestoredSet(ex, undo.originalIndex)
        }
        playerControls.update { it.copy(deletedSetUndo = null) }
    }

    fun onDismissUndoDeleteSet() {
        playerControls.update { it.copy(deletedSetUndo = null) }
    }

    fun onDismissSafetyVeto() {
        weightGuard.clearLastVetoed()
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
            prefillFromHistoryOnly = true,
        )
        val newIndex = draft.exercises.size
        updateDraft(flushImmediately = true) { session ->
            session.copy(exercises = session.exercises + newEx)
        }
        weightGuard.trackExerciseAdded(newEx)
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
            weightGuard.trackExerciseRemoved(removedEx)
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
            expireRestTimerOnce(timer = currentState.timer, emitEffect = isAppInForeground.value)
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
        val draftToComplete = weightGuard.sanitizeDraftWeightsForPersistence(rawDraft, latestSnapshot.value)
        suppressedDraftId = draftToComplete.id
        playerControls.update { it.copy(isSavingFinish = true, finishErrorMessage = null) }

        viewModelScope.launch {
            val result = sessionUseCases.completeWorkoutSession(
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
                weightGuard.clear()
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
                sessionUseCases.cancelActiveWorkoutDraft(draftId)
                suppressedDraftId = draftId
                pendingLaunchDraftId = null
                weightGuard.clear()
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
            sessionUseCases.recordPostWorkoutWellbeing(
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
                sessionUseCases.recordPostWorkoutWellbeing(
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
            sessionUseCases.enqueueSaveActiveDraft(
                weightGuard.sanitizeDraftWeightsForPersistence(draft, latestSnapshot.value),
            )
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
        sessionUseCases.enqueueSaveRestTimerState(timer)
    }

    private fun setPlayerOpenState(open: Boolean) {
        savedStateHandle[KEY_PLAYER_OPEN] = open
        playerControls.update { it.copy(isPlayerOpen = open) }
    }

    private fun setSelectedExerciseIndex(index: Int) {
        savedStateHandle[KEY_SELECTED_EXERCISE_INDEX] = index
        playerControls.update { it.copy(selectedExerciseIndex = index) }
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
            sessionUseCases.enqueueSaveActiveDraft(
                weightGuard.sanitizeDraftWeightsForPersistence(updated, latestSnapshot.value),
            )
        } else {
            autosaveJob?.cancel()
            autosaveJob = viewModelScope.launch {
                delay(AUTOSAVE_DEBOUNCE_MS)
                val latest = localDraft.value ?: return@launch
                if (playerControls.value.isSavingFinish || isCancellingWorkout || latest.id == suppressedDraftId) {
                    return@launch
                }
                sessionUseCases.enqueueSaveActiveDraft(
                    weightGuard.sanitizeDraftWeightsForPersistence(latest, latestSnapshot.value),
                )
            }
        }
    }

    private fun flushDraftImmediately() {
        autosaveJob?.cancel()
        autosaveJob = null
        if (playerControls.value.isSavingFinish || isCancellingWorkout) return
        val draft = localDraft.value ?: return
        if (draft.id == suppressedDraftId) return
        sessionUseCases.enqueueSaveActiveDraft(
            weightGuard.sanitizeDraftWeightsForPersistence(draft, latestSnapshot.value),
        )
    }
}
