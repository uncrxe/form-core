package com.formcore.feature.workouts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.WorkoutsRepository
import com.formcore.core.data.WorkoutsSnapshot
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.ExerciseSafetyDecision
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.LocalProgramGenerator
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.StartingWeightRecommendation
import com.formcore.core.domain.StartingWeightRecommender
import com.formcore.core.domain.StartingWeightRequest
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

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
    val showStalePainDialog: Boolean = false,
    val isGenerating: Boolean = false,
    val generatorErrorMessage: String? = null,
    val noticeBanner: String? = null,
)

@HiltViewModel
class WorkoutsViewModel @Inject constructor(
    private val repository: WorkoutsRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(WorkoutsLocalUiControls())
    private val latestSnapshot = MutableStateFlow<WorkoutsSnapshot?>(null)

    init {
        viewModelScope.launch {
            repository.ensureInitialDataSeeded()
        }
    }

    val uiState: StateFlow<WorkoutsUiState> = combine(
        repository.observeWorkoutsSnapshot(),
        controls,
    ) { snapshot, ui ->
        latestSnapshot.value = snapshot
        mapToUiState(snapshot, ui)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WorkoutsUiState(),
    )

    private fun mapToUiState(
        snapshot: WorkoutsSnapshot,
        ui: WorkoutsLocalUiControls,
    ): WorkoutsUiState {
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

                WorkoutLaunchPreviewState(
                    program = prog,
                    day = day,
                    safetyEvaluation = safetyEval,
                    weightRecommendations = recs,
                    showStalePainDialog = ui.showStalePainDialog,
                )
            } else {
                null
            }
        }

        return WorkoutsUiState(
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
            activeDraft = snapshot.activeDraft,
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
            isGenerating = ui.isGenerating,
            generatorErrorMessage = ui.generatorErrorMessage,
            noticeBanner = ui.noticeBanner,
        )
    }

    private fun resolveTodayPlan(
        snapshot: WorkoutsSnapshot,
        activeProgram: WorkoutProgram?,
        completedSessions: List<com.formcore.core.model.WorkoutSession>,
    ): TodayPlanResolved? {
        val today = LocalDate.now()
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

    fun onToggleFavorite(exerciseId: String) {
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        val nowMs = System.currentTimeMillis()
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
        viewModelScope.launch {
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
    fun onOpenWorkoutPreview(program: WorkoutProgram, day: ProgramWorkoutDay) {
        controls.update {
            it.copy(
                launchPreviewRequest = program.id to day.id,
                showStalePainDialog = false,
            )
        }
    }

    fun onDismissWorkoutPreview() {
        controls.update { it.copy(launchPreviewRequest = null, showStalePainDialog = false) }
    }

    fun onAttemptLaunchWorkout(preview: WorkoutLaunchPreviewState) {
        if (preview.safetyEvaluation.requiresWellbeingUpdate && preview.safetyEvaluation.stalePainAreas.isNotEmpty()) {
            controls.update { it.copy(showStalePainDialog = true) }
            return
        }
        if (!preview.safetyEvaluation.allowed) {
            return
        }
        launchConfirmedWorkout(preview.program, preview.day)
    }

    fun onConfirmStalePainAction(
        preview: WorkoutLaunchPreviewState,
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
    ) {
        viewModelScope.launch {
            repository.recordStalePainConfirmationCheckin(staleAreas, keepPain)
            controls.update { it.copy(showStalePainDialog = false) }
            // Re-evaluate immediately using updated snapshot; if allowed, start draft directly when pain cleared
            val updatedSnap = repository.observeWorkoutsSnapshot().first()
            val reEval = repository.evaluateWorkoutLaunchSafety(updatedSnap, preview.day)
            if (reEval.allowed && !keepPain) {
                launchConfirmedWorkout(preview.program, preview.day)
            }
        }
    }

    fun onDismissStalePainDialog() {
        controls.update { it.copy(showStalePainDialog = false) }
    }

    private fun launchConfirmedWorkout(program: WorkoutProgram, day: ProgramWorkoutDay) {
        viewModelScope.launch {
            val draft = repository.startProgramWorkoutDraft(program, day)
            controls.update {
                it.copy(
                    launchPreviewRequest = null,
                    showStalePainDialog = false,
                    noticeBanner = "Тренировочная сессия «${draft.name}» создана со стартовыми весами (готова для Плеера Этапа 2)",
                )
            }
        }
    }

    fun onDismissNotice() {
        controls.update { it.copy(noticeBanner = null) }
    }
}
