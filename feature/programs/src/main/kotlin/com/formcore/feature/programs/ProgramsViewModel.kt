package com.formcore.feature.programs

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.ProgramsSnapshot
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private data class ProgramsUiControls(
    val selectedProgramId: String? = null,
    val selectedDetailTab: ProgramsDetailTab = ProgramsDetailTab.OVERVIEW,
    val statusFilter: ProgramStatusFilter = ProgramStatusFilter.ALL,
    val typeFilter: ProgramTypeFilter = ProgramTypeFilter.ALL,
    val builderDraft: WeeklyBuilderDraft? = null,
    val generatorDraft: ProgramGeneratorDraft? = null,
    val isGenerating: Boolean = false,
    val isApplyingProgression: Boolean = false,
    val generatorErrorMessage: String? = null,
    val confirmDeleteProgramId: String? = null,
    val confirmDeleteProgramName: String? = null,
    val noticeBanner: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class ProgramsViewModel internal constructor(
    observeProgramsWorkspaceUseCase: ObserveProgramsWorkspaceUseCase,
    private val computeProgramAnalysisUseCase: ComputeProgramAnalysisUseCase,
    private val saveProgramPlanUseCase: SaveProgramPlanUseCase,
    private val duplicateProgramUseCase: DuplicateProgramUseCase,
    private val deleteProgramUseCase: DeleteProgramUseCase,
    private val updateProgramStatusUseCase: UpdateProgramStatusUseCase,
    private val generateAdaptiveProgramUseCase: GenerateAdaptiveProgramUseCase,
    private val applyPeriodizationAndProgressionUseCase: ApplyPeriodizationAndProgressionUseCase,
    private val recommendExerciseStartingWeightUseCase: RecommendExerciseStartingWeightUseCase,
    private val evaluateAutoCyclesUseCase: EvaluateAutoCyclesUseCase,
    private val advanceProgramCycleUseCase: AdvanceProgramCycleUseCase,
    savedStateHandle: SavedStateHandle,
    computeDispatcher: CoroutineDispatcher,
    private val nowProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    @Inject
    constructor(
        observeProgramsWorkspaceUseCase: ObserveProgramsWorkspaceUseCase,
        computeProgramAnalysisUseCase: ComputeProgramAnalysisUseCase,
        saveProgramPlanUseCase: SaveProgramPlanUseCase,
        duplicateProgramUseCase: DuplicateProgramUseCase,
        deleteProgramUseCase: DeleteProgramUseCase,
        updateProgramStatusUseCase: UpdateProgramStatusUseCase,
        generateAdaptiveProgramUseCase: GenerateAdaptiveProgramUseCase,
        applyPeriodizationAndProgressionUseCase: ApplyPeriodizationAndProgressionUseCase,
        recommendExerciseStartingWeightUseCase: RecommendExerciseStartingWeightUseCase,
        evaluateAutoCyclesUseCase: EvaluateAutoCyclesUseCase,
        advanceProgramCycleUseCase: AdvanceProgramCycleUseCase,
        savedStateHandle: SavedStateHandle,
    ) : this(
        observeProgramsWorkspaceUseCase = observeProgramsWorkspaceUseCase,
        computeProgramAnalysisUseCase = computeProgramAnalysisUseCase,
        saveProgramPlanUseCase = saveProgramPlanUseCase,
        duplicateProgramUseCase = duplicateProgramUseCase,
        deleteProgramUseCase = deleteProgramUseCase,
        updateProgramStatusUseCase = updateProgramStatusUseCase,
        generateAdaptiveProgramUseCase = generateAdaptiveProgramUseCase,
        applyPeriodizationAndProgressionUseCase = applyPeriodizationAndProgressionUseCase,
        recommendExerciseStartingWeightUseCase = recommendExerciseStartingWeightUseCase,
        evaluateAutoCyclesUseCase = evaluateAutoCyclesUseCase,
        advanceProgramCycleUseCase = advanceProgramCycleUseCase,
        savedStateHandle = savedStateHandle,
        computeDispatcher = Dispatchers.Default,
        nowProvider = { LocalDate.now() },
    )

    private val controls = MutableStateFlow(
        ProgramsUiControls(
            selectedProgramId = savedStateHandle.get<String>("programId"),
        ),
    )
    private val latestSnapshot = MutableStateFlow<ProgramsSnapshot?>(null)
    private val evaluatedCycleKeys = java.util.Collections.synchronizedSet(HashSet<String>())
    @Volatile
    private var isEvaluatingCycles = false

    val uiState: StateFlow<ProgramsUiState> = combine(
        observeProgramsWorkspaceUseCase(),
        controls,
    ) { snapshot, ctrl ->
        latestSnapshot.value = snapshot
        val today = nowProvider()
        val baseUserContext = snapshot.toUndulatingUserContext(today = today)

        val analyzedPrograms = snapshot.programs.map { program ->
            val plan = snapshot.plansByProgramId[program.id]
                ?: ProgramPeriodizationEngine.createDefaultPlan(
                    program = program,
                    preferredDays = snapshot.userParameters.availableDays,
                    userContext = baseUserContext,
                )
            computeProgramAnalysisUseCase(
                program = program,
                plan = plan,
                snapshot = snapshot,
                today = today,
            )
        }

        val pendingTransitionKeys = analyzedPrograms.mapNotNull { item ->
            val eval = item.cycleEvaluationState ?: return@mapNotNull null
            val needsCycle = eval.isCycleCompleted
            val needsWeek = eval.suggestedNextWeek > item.plan.periodization.currentWeek
            if (item.program.status == ProgramStatus.ACTIVE && item.plan.periodization.autoAdvanceCycles && (needsCycle || needsWeek)) {
                "${item.program.id}:${item.plan.periodization.cycleNumber}:${item.plan.periodization.currentWeek}:${eval.isCycleCompleted}:${eval.suggestedNextWeek}"
            } else {
                null
            }
        }
        val shouldTriggerAutoAdvance = pendingTransitionKeys.any { evaluatedCycleKeys.add(it) }
        if (shouldTriggerAutoAdvance && !isEvaluatingCycles) {
            isEvaluatingCycles = true
            viewModelScope.launch {
                try {
                    val events = evaluateAutoCyclesUseCase(today)
                    events.firstOrNull()?.let { first ->
                        val suffix = if (events.size > 1) " (+ ещё ${events.size - 1})" else ""
                        controls.update {
                            it.copy(
                                noticeBanner = "Цикл №${first.completedCycle} завершён → сформирован цикл №${first.newCycle} (${first.outcomeLabelRu}) для «${first.programName}»$suffix",
                            )
                        }
                    }
                } finally {
                    isEvaluatingCycles = false
                }
            }
        }

        val statusCounts = mapOf(
            ProgramStatusFilter.ALL to analyzedPrograms.size,
            ProgramStatusFilter.ACTIVE to analyzedPrograms.count { it.program.status == ProgramStatus.ACTIVE },
            ProgramStatusFilter.PAUSED to analyzedPrograms.count { it.program.status == ProgramStatus.PAUSED },
            ProgramStatusFilter.COMPLETED to analyzedPrograms.count { it.program.status == ProgramStatus.COMPLETED },
            ProgramStatusFilter.ARCHIVED to analyzedPrograms.count { it.program.status == ProgramStatus.ARCHIVED },
        )

        val filtered = analyzedPrograms.filter { item ->
            val matchesStatus = when (ctrl.statusFilter) {
                ProgramStatusFilter.ALL -> true
                ProgramStatusFilter.ACTIVE -> item.program.status == ProgramStatus.ACTIVE
                ProgramStatusFilter.PAUSED -> item.program.status == ProgramStatus.PAUSED
                ProgramStatusFilter.COMPLETED -> item.program.status == ProgramStatus.COMPLETED
                ProgramStatusFilter.ARCHIVED -> item.program.status == ProgramStatus.ARCHIVED
            }
            val matchesType = ctrl.typeFilter.type == null || item.plan.programType == ctrl.typeFilter.type
            matchesStatus && matchesType
        }

        val selected = filtered.firstOrNull { it.program.id == ctrl.selectedProgramId }
            ?: analyzedPrograms.firstOrNull { it.program.id == ctrl.selectedProgramId }
            ?: filtered.firstOrNull { it.program.status == ProgramStatus.ACTIVE }
            ?: filtered.firstOrNull()
            ?: analyzedPrograms.firstOrNull()

        val activeList = analyzedPrograms.filter { it.program.status == ProgramStatus.ACTIVE }
        val summary = ProgramsWorkspaceSummary(
            totalPrograms = analyzedPrograms.size,
            activePrograms = activeList.size,
            averageAdherencePercent = if (activeList.isNotEmpty()) {
                activeList.map { it.adherence.adherencePercent }.average().toInt()
            } else if (analyzedPrograms.isNotEmpty()) {
                analyzedPrograms.map { it.adherence.adherencePercent }.average().toInt()
            } else {
                0
            },
            totalMissedWorkouts = analyzedPrograms.sumOf { it.adherence.missedCount },
            totalCompletedWorkouts = analyzedPrograms.sumOf { it.adherence.liveStats.totalWorkoutsCompleted },
        )

        ProgramsUiState(
            isLoading = false,
            programs = analyzedPrograms,
            filteredPrograms = filtered,
            selectedProgram = selected,
            selectedDetailTab = ctrl.selectedDetailTab,
            statusFilter = ctrl.statusFilter,
            typeFilter = ctrl.typeFilter,
            summary = summary,
            statusCounts = statusCounts,
            allCatalogExercises = UnifiedExerciseCatalog.getAllLibraryItems(snapshot.customExercises),
            equipmentList = snapshot.equipmentList,
            userParameters = snapshot.userParameters,
            profile = snapshot.profile,
            weeklySchedule = snapshot.weeklySchedule,
            builderDraft = ctrl.builderDraft,
            generatorDraft = ctrl.generatorDraft,
            isGenerating = ctrl.isGenerating,
            isApplyingProgression = ctrl.isApplyingProgression,
            generatorErrorMessage = ctrl.generatorErrorMessage,
            confirmDeleteProgramId = ctrl.confirmDeleteProgramId,
            confirmDeleteProgramName = ctrl.confirmDeleteProgramName,
            noticeBanner = ctrl.noticeBanner,
            errorMessage = ctrl.errorMessage,
        )
    }
        .flowOn(computeDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ProgramsUiState(),
        )

    fun selectProgram(programId: String) {
        controls.update { it.copy(selectedProgramId = programId) }
    }

    fun selectDetailTab(tab: ProgramsDetailTab) {
        controls.update { it.copy(selectedDetailTab = tab) }
    }

    fun selectStatusFilter(filter: ProgramStatusFilter) {
        controls.update { it.copy(statusFilter = filter) }
    }

    fun selectTypeFilter(filter: ProgramTypeFilter) {
        controls.update { it.copy(typeFilter = filter) }
    }

    fun dismissNotice() {
        controls.update { it.copy(noticeBanner = null, errorMessage = null) }
    }

    // ==================== CRUD: Create, Edit, Duplicate, Delete, Status ====================

    fun openNewProgramBuilder(defaultType: ProgramType = ProgramType.HYPERTROPHY) {
        val todayIso = DateUtils.formatLocalIsoDate(nowProvider())
        val defaultDays = listOf(
            BuilderDayDraft(
                id = "w_day_${System.currentTimeMillis()}_0",
                dayName = "День 1: База и верх",
                targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                estimatedDuration = 55,
            ),
            BuilderDayDraft(
                id = "w_day_${System.currentTimeMillis()}_1",
                dayName = "День 2: Ноги и кор",
                targetMuscleGroups = listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.ABS),
                estimatedDuration = 55,
            ),
        )
        controls.update {
            it.copy(
                builderDraft = WeeklyBuilderDraft(
                    name = "",
                    description = "",
                    programType = defaultType,
                    periodization = ProgramPeriodizationEngine.defaultPeriodizationFor(defaultType, todayIso),
                    progression = ProgramPeriodizationEngine.defaultProgressionFor(defaultType),
                    scheduledWeekdays = listOf(0, 3),
                    days = defaultDays,
                    selectedDayIndex = 0,
                    syncToSchedule = true,
                    makePrimaryActive = true,
                ),
            )
        }
    }

    fun openEditProgramBuilder(analysis: ProgramItemAnalysis) {
        val snapshot = latestSnapshot.value
        val customExercises = snapshot?.customExercises.orEmpty()
        val draftDays = analysis.program.workouts.map { day ->
            BuilderDayDraft(
                id = day.id,
                dayName = day.dayName,
                targetMuscleGroups = day.targetMuscleGroups,
                estimatedDuration = day.estimatedDuration,
                exercises = day.exercises.mapIndexed { idx, ex ->
                    val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                        exerciseId = ex.exerciseId,
                        name = ex.name,
                        targetMuscle = ex.targetMuscle.rawKey,
                        isBodyweight = ex.isBodyweight,
                        requiredEquipment = ex.requiredEquipment?.rawKey,
                        customExercises = customExercises,
                    )
                    BuilderExerciseDraft(
                        uid = "${day.id}_${idx}_${ex.exerciseId ?: ex.name}",
                        exerciseId = ex.exerciseId,
                        name = ex.name,
                        targetMuscle = ex.targetMuscle,
                        secondaryMuscles = ex.secondaryMuscles,
                        isBodyweight = ex.isBodyweight,
                        isBodyweightOnly = bwOnly,
                        requiredEquipment = ex.requiredEquipment,
                        sets = ex.sets,
                        reps = ex.reps,
                        repsMin = ex.repsMin ?: (ex.reps - 2).coerceAtLeast(1),
                        repsMax = ex.repsMax ?: (ex.reps + 2),
                        targetWeight = if (bwOnly) 0.0 else ex.targetWeight,
                        restSeconds = ex.restSeconds,
                        notes = ex.notes,
                        weightHintRu = ex.weightRecommendationReason,
                    )
                },
            )
        }
        controls.update {
            it.copy(
                builderDraft = WeeklyBuilderDraft(
                    existingProgramId = analysis.program.id,
                    existingCreatedAt = analysis.program.createdAt,
                    existingStatus = analysis.program.status,
                    name = analysis.program.name,
                    description = analysis.program.description,
                    programType = analysis.plan.programType,
                    periodization = analysis.plan.periodization,
                    progression = analysis.plan.progression,
                    scheduledWeekdays = analysis.plan.scheduledWeekdays,
                    days = draftDays,
                    selectedDayIndex = 0,
                    syncToSchedule = false,
                    makePrimaryActive = analysis.program.status == ProgramStatus.ACTIVE,
                ),
            )
        }
    }

    fun dismissBuilder() {
        controls.update { it.copy(builderDraft = null) }
    }

    fun updateBuilderMeta(
        name: String? = null,
        description: String? = null,
        programType: ProgramType? = null,
        syncToSchedule: Boolean? = null,
        makePrimaryActive: Boolean? = null,
    ) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            val nextType = programType ?: draft.programType
            val typeChanged = programType != null && programType != draft.programType
            val nextPeriodization = if (typeChanged) {
                ProgramPeriodizationEngine.defaultPeriodizationFor(
                    programType = nextType,
                    startDateIso = draft.periodization.startDateIso,
                )
            } else {
                draft.periodization
            }
            val nextProgression = if (typeChanged) {
                ProgramPeriodizationEngine.defaultProgressionFor(nextType)
            } else {
                draft.progression
            }
            ctrl.copy(
                builderDraft = draft.copy(
                    name = name ?: draft.name,
                    description = description ?: draft.description,
                    programType = nextType,
                    periodization = nextPeriodization,
                    progression = nextProgression,
                    syncToSchedule = syncToSchedule ?: draft.syncToSchedule,
                    makePrimaryActive = makePrimaryActive ?: draft.makePrimaryActive,
                    validationError = null,
                ),
            )
        }
    }

    fun toggleBuilderWeekday(dayOfWeek: Int) {
        if (dayOfWeek !in 0..6) return
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            val updated = if (dayOfWeek in draft.scheduledWeekdays) {
                draft.scheduledWeekdays.filterNot { it == dayOfWeek }
            } else {
                (draft.scheduledWeekdays + dayOfWeek).distinct().sorted()
            }
            ctrl.copy(builderDraft = draft.copy(scheduledWeekdays = updated))
        }
    }

    fun selectBuilderDay(index: Int) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            val bounded = index.coerceIn(0, (draft.days.size - 1).coerceAtLeast(0))
            ctrl.copy(builderDraft = draft.copy(selectedDayIndex = bounded))
        }
    }

    fun addBuilderDay() {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            val nextIdx = draft.days.size + 1
            val newDay = BuilderDayDraft(
                id = "w_day_${System.currentTimeMillis()}_$nextIdx",
                dayName = "День $nextIdx",
                targetMuscleGroups = listOf(MuscleGroup.CHEST),
                estimatedDuration = 55,
            )
            val updatedDays = draft.days + newDay
            ctrl.copy(
                builderDraft = draft.copy(
                    days = updatedDays,
                    selectedDayIndex = updatedDays.lastIndex,
                    validationError = null,
                ),
            )
        }
    }

    fun removeBuilderDay(index: Int) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            if (draft.days.size <= 1 || index !in draft.days.indices) return@update ctrl
            val updated = draft.days.filterIndexed { i, _ -> i != index }
            val nextSelected = draft.selectedDayIndex.coerceIn(0, updated.lastIndex)
            ctrl.copy(builderDraft = draft.copy(days = updated, selectedDayIndex = nextSelected))
        }
    }

    fun renameBuilderDay(index: Int, newName: String) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            if (index !in draft.days.indices) return@update ctrl
            val updated = draft.days.mapIndexed { i, day ->
                if (i == index) day.copy(dayName = newName) else day
            }
            ctrl.copy(builderDraft = draft.copy(days = updated))
        }
    }

    fun addExerciseToBuilderDay(dayIndex: Int, item: ExerciseLibraryItem) {
        val snapshot = latestSnapshot.value ?: return
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            if (dayIndex !in draft.days.indices) return@update ctrl
            val exerciseDraft = recommendExerciseStartingWeightUseCase(
                item = item,
                programType = draft.programType,
                snapshot = snapshot,
                today = nowProvider(),
            )
            val updatedDays = draft.days.mapIndexed { i, day ->
                if (i == dayIndex) {
                    val nextExercises = day.exercises + exerciseDraft
                    day.copy(
                        exercises = nextExercises,
                        targetMuscleGroups = nextExercises.map { it.targetMuscle }.distinct(),
                    )
                } else {
                    day
                }
            }
            ctrl.copy(builderDraft = draft.copy(days = updatedDays, validationError = null))
        }
    }

    fun updateBuilderExercise(
        dayIndex: Int,
        exerciseIndex: Int,
        transform: (BuilderExerciseDraft) -> BuilderExerciseDraft,
    ) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            if (dayIndex !in draft.days.indices) return@update ctrl
            val day = draft.days[dayIndex]
            if (exerciseIndex !in day.exercises.indices) return@update ctrl
            val updatedExercises = day.exercises.mapIndexed { idx, ex ->
                if (idx == exerciseIndex) transform(ex) else ex
            }
            val updatedDays = draft.days.mapIndexed { i, d ->
                if (i == dayIndex) d.copy(exercises = updatedExercises) else d
            }
            ctrl.copy(builderDraft = draft.copy(days = updatedDays))
        }
    }

    fun removeExerciseFromBuilderDay(dayIndex: Int, exerciseIndex: Int) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            if (dayIndex !in draft.days.indices) return@update ctrl
            val day = draft.days[dayIndex]
            if (exerciseIndex !in day.exercises.indices) return@update ctrl
            val updatedExercises = day.exercises.filterIndexed { idx, _ -> idx != exerciseIndex }
            val updatedDays = draft.days.mapIndexed { i, d ->
                if (i == dayIndex) d.copy(exercises = updatedExercises) else d
            }
            ctrl.copy(builderDraft = draft.copy(days = updatedDays))
        }
    }

    fun moveExerciseInBuilderDay(dayIndex: Int, fromIndex: Int, toIndex: Int) {
        controls.update { ctrl ->
            val draft = ctrl.builderDraft ?: return@update ctrl
            if (dayIndex !in draft.days.indices) return@update ctrl
            val list = draft.days[dayIndex].exercises.toMutableList()
            if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
                return@update ctrl
            }
            val moved = list.removeAt(fromIndex)
            list.add(toIndex, moved)
            val updatedDays = draft.days.mapIndexed { i, d ->
                if (i == dayIndex) d.copy(exercises = list) else d
            }
            ctrl.copy(builderDraft = draft.copy(days = updatedDays))
        }
    }

    fun saveBuilderProgram() {
        val draft = controls.value.builderDraft ?: return
        val existingPrograms = latestSnapshot.value?.programs.orEmpty()
        val todayIso = DateUtils.formatLocalIsoDate(nowProvider())
        viewModelScope.launch {
            val result = saveProgramPlanUseCase(
                draft = draft,
                existingPrograms = existingPrograms,
                todayIso = todayIso,
            )
            result.onSuccess { saved ->
                controls.update {
                    it.copy(
                        builderDraft = null,
                        selectedProgramId = saved.id,
                        noticeBanner = "Программа «${saved.name}» сохранена",
                    )
                }
            }.onFailure { err ->
                controls.update {
                    it.copy(
                        builderDraft = draft.copy(
                            validationError = err.message ?: "Проверьте поля программы",
                        ),
                    )
                }
            }
        }
    }

    fun duplicateProgram(programId: String) {
        viewModelScope.launch {
            duplicateProgramUseCase(programId)
                .onSuccess { (copied, _) ->
                    controls.update {
                        it.copy(
                            selectedProgramId = copied.id,
                            noticeBanner = "Создана копия «${copied.name}»",
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(errorMessage = err.message ?: "Не удалось скопировать программу")
                    }
                }
        }
    }

    fun requestDeleteProgram(programId: String, programName: String) {
        controls.update {
            it.copy(
                confirmDeleteProgramId = programId,
                confirmDeleteProgramName = programName,
            )
        }
    }

    fun dismissDeleteDialog() {
        controls.update {
            it.copy(
                confirmDeleteProgramId = null,
                confirmDeleteProgramName = null,
            )
        }
    }

    fun confirmDeleteProgram() {
        val id = controls.value.confirmDeleteProgramId ?: return
        val name = controls.value.confirmDeleteProgramName.orEmpty()
        viewModelScope.launch {
            deleteProgramUseCase(id)
            controls.update {
                it.copy(
                    confirmDeleteProgramId = null,
                    confirmDeleteProgramName = null,
                    selectedProgramId = if (it.selectedProgramId == id) null else it.selectedProgramId,
                    noticeBanner = "Программа «$name» удалена",
                )
            }
        }
    }

    fun setProgramStatus(programId: String, status: ProgramStatus) {
        viewModelScope.launch {
            updateProgramStatusUseCase(programId, status)
            val statusLabel = when (status) {
                ProgramStatus.ACTIVE -> "активирована"
                ProgramStatus.PAUSED -> "поставлена на паузу"
                ProgramStatus.COMPLETED -> "завершена"
                ProgramStatus.ARCHIVED -> "перенесена в архив"
            }
            controls.update { it.copy(noticeBanner = "Программа $statusLabel") }
        }
    }

    // ==================== Periodization & Progression ====================

    fun updateProgramEngineConfig(
        analysis: ProgramItemAnalysis,
        programType: ProgramType = analysis.plan.programType,
        periodization: PeriodizationConfig = analysis.plan.periodization,
        progression: ProgressionConfig = analysis.plan.progression,
        scheduledWeekdays: List<Int> = analysis.plan.scheduledWeekdays,
        syncToSchedule: Boolean = false,
        adaptRepRangesToType: Boolean = false,
    ) {
        val snapshot = latestSnapshot.value ?: return
        viewModelScope.launch {
            applyPeriodizationAndProgressionUseCase.updatePlanConfig(
                program = analysis.program,
                programType = programType,
                periodization = periodization,
                progression = progression,
                scheduledWeekdays = scheduledWeekdays,
                syncToSchedule = syncToSchedule,
                adaptRepRangesToType = adaptRepRangesToType,
                snapshot = snapshot,
                existingPlan = analysis.plan,
            )
            controls.update {
                it.copy(
                    noticeBanner = if (syncToSchedule) {
                        "Настройки и недельное расписание обновлены"
                    } else {
                        "Параметры периодизации и прогрессии сохранены"
                    },
                )
            }
        }
    }

    fun toggleAutoAdvanceCycles(analysis: ProgramItemAnalysis) {
        val current = analysis.plan.periodization
        updateProgramEngineConfig(
            analysis = analysis,
            periodization = current.copy(autoAdvanceCycles = !current.autoAdvanceCycles),
        )
    }

    fun advanceToNextCycleNow(programId: String) {
        controls.update { it.copy(isApplyingProgression = true) }
        viewModelScope.launch {
            advanceProgramCycleUseCase(programId, nowProvider())
                .onSuccess { event ->
                    controls.update {
                        it.copy(
                            isApplyingProgression = false,
                            noticeBanner = event?.let { ev ->
                                "Сформирован цикл №${ev.newCycle} (${ev.outcomeLabelRu})"
                            } ?: "Следующий цикл сформирован",
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            isApplyingProgression = false,
                            errorMessage = err.message ?: "Не удалось сформировать следующий цикл",
                        )
                    }
                }
        }
    }

    fun applyMesocycleWeekAndProgression(
        analysis: ProgramItemAnalysis,
        targetWeek: Int,
        applyWeightProgression: Boolean = true,
    ) {
        val snapshot = latestSnapshot.value ?: return
        controls.update { it.copy(isApplyingProgression = true) }
        viewModelScope.launch {
            runCatching {
                applyPeriodizationAndProgressionUseCase.applyTargetWeekToProgram(
                    program = analysis.program,
                    plan = analysis.plan,
                    targetWeek = targetWeek,
                    applyWeightProgression = applyWeightProgression,
                    snapshot = snapshot,
                    today = nowProvider(),
                )
            }.onSuccess {
                controls.update {
                    it.copy(
                        isApplyingProgression = false,
                        noticeBanner = "Неделя $targetWeek и целевые веса применены к плану",
                    )
                }
            }.onFailure { err ->
                controls.update {
                    it.copy(
                        isApplyingProgression = false,
                        errorMessage = err.message ?: "Не удалось обновить неделю плана",
                    )
                }
            }
        }
    }

    // ==================== Adaptive Generator ====================

    fun openAdaptiveGenerator() {
        val snapshot = latestSnapshot.value
        val params = snapshot?.userParameters
        val inferredType = ProgramPeriodizationEngine.inferProgramTypeFromGoal(params?.goal)
        val daysCount = (params?.daysPerWeek ?: 3).coerceIn(2, 6)
        val weekdayLabels = mapOf(
            "пн" to 0, "понедельник" to 0,
            "вт" to 1, "вторник" to 1,
            "ср" to 2, "среда" to 2,
            "чт" to 3, "четверг" to 3,
            "пт" to 4, "пятница" to 4,
            "сб" to 5, "суббота" to 5,
            "вс" to 6, "воскресенье" to 6,
        )
        val parsedDays = params?.availableDays
            ?.mapNotNull { weekdayLabels[it.trim().lowercase()] }
            ?.distinct()
            ?.sorted()
            ?.takeIf { it.isNotEmpty() }
            ?: listOf(0, 2, 4)

        val defaultPer = if (snapshot != null) {
            ProgramPeriodizationEngine.personalizedPeriodizationFor(
                programType = inferredType,
                userContext = snapshot.toUndulatingUserContext(today = nowProvider()),
            )
        } else {
            ProgramPeriodizationEngine.defaultPeriodizationFor(inferredType)
        }
        val defaultProg = ProgramPeriodizationEngine.defaultProgressionFor(inferredType)

        controls.update {
            it.copy(
                generatorErrorMessage = null,
                generatorDraft = ProgramGeneratorDraft(
                    programType = inferredType,
                    daysPerWeek = daysCount,
                    durationMinutes = (params?.durationMinutes ?: 60).coerceIn(25, 120),
                    experience = params?.level?.ifBlank { "Средний" } ?: "Средний",
                    location = params?.location?.ifBlank { "В зале" } ?: "В зале",
                    preferredWeekdays = parsedDays,
                    preferredMuscles = params?.preferredMuscles.orEmpty(),
                    healthRestrictions = params?.healthRestrictions.orEmpty(),
                    excludedExercises = params?.excludedExercises.orEmpty(),
                    periodizationType = defaultPer.type,
                    cycleWeeks = defaultPer.cycleWeeks,
                    deloadEveryWeeks = defaultPer.deloadEveryWeeks,
                    progressionStrategy = defaultProg.strategy,
                    weightStepKg = defaultProg.defaultWeightStepKg,
                    autoApplyBodyweightExternalLoad = defaultProg.autoApplyBodyweightExternalLoad,
                    syncToSchedule = true,
                ),
            )
        }
    }

    fun dismissGenerator() {
        controls.update { it.copy(generatorDraft = null, generatorErrorMessage = null) }
    }

    fun updateGeneratorDraft(transform: (ProgramGeneratorDraft) -> ProgramGeneratorDraft) {
        val snapshot = latestSnapshot.value
        controls.update { ctrl ->
            val current = ctrl.generatorDraft ?: return@update ctrl
            val updated = transform(current)
            val synced = if (updated.programType != current.programType) {
                val per = if (snapshot != null) {
                    ProgramPeriodizationEngine.personalizedPeriodizationFor(
                        programType = updated.programType,
                        userContext = snapshot.toUndulatingUserContext(today = nowProvider())
                            .copy(experience = updated.experience),
                    )
                } else {
                    ProgramPeriodizationEngine.defaultPeriodizationFor(updated.programType)
                }
                val prog = ProgramPeriodizationEngine.defaultProgressionFor(updated.programType)
                updated.copy(
                    periodizationType = per.type,
                    cycleWeeks = per.cycleWeeks,
                    deloadEveryWeeks = per.deloadEveryWeeks,
                    progressionStrategy = prog.strategy,
                    weightStepKg = prog.defaultWeightStepKg,
                )
            } else {
                updated
            }
            ctrl.copy(generatorDraft = synced, generatorErrorMessage = null)
        }
    }

    fun generateProgram() {
        val draft = controls.value.generatorDraft ?: return
        controls.update { it.copy(isGenerating = true, generatorErrorMessage = null) }
        viewModelScope.launch {
            generateAdaptiveProgramUseCase(draft)
                .onSuccess { (program, _) ->
                    controls.update {
                        it.copy(
                            isGenerating = false,
                            generatorDraft = null,
                            selectedProgramId = program.id,
                            selectedDetailTab = ProgramsDetailTab.OVERVIEW,
                            noticeBanner = "Сгенерирована программа «${program.name}»",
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
}
