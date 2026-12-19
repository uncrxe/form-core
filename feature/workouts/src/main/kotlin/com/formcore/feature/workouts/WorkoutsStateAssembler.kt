package com.formcore.feature.workouts

import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.RestTimerEngine
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.StartingWeightRecommender
import com.formcore.core.domain.StartingWeightRequest
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.domain.WorkoutsRepository
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SportType
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import javax.inject.Inject

internal data class WorkoutsLocalUiControls(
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
    val launchPreviewRequest: Pair<String, String>? = null,
    val launchPreviewOverrideDate: String? = null,
    val showStalePainDialog: Boolean = false,
    val pendingReplaceDraftRequest: Pair<WorkoutProgram, ProgramWorkoutDay>? = null,
    val pendingReplaceDraftOverrideDate: String? = null,
    val pendingReplaceQuickStartDate: String? = null,
    val pendingReplaceRepeatSession: WorkoutSession? = null,
    val completedSummarySession: WorkoutSession? = null,
    val isGenerating: Boolean = false,
    val generatorErrorMessage: String? = null,
    val noticeBanner: String? = null,
)

internal data class PlayerLocalControls(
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

internal sealed interface RestTimerLocalState {
    data object Unhydrated : RestTimerLocalState
    data object Cleared : RestTimerLocalState
    data class Active(
        val timer: RestTimerState,
        val monotonicEndMs: Long?,
    ) : RestTimerLocalState
}

internal fun RestTimerLocalState.Active.asMonotonicTimer(): RestTimerState =
    if (monotonicEndMs != null) timer.copy(endTimestampMs = monotonicEndMs) else timer

internal data class BaseWorkoutsComputedState(
    val baseUiState: WorkoutsUiState,
    val effectiveDraft: WorkoutSession?,
    val effectiveRestTimer: RestTimerState?,
    val restMonotonicEndMs: Long?,
)

class WorkoutsStateAssembler @Inject constructor(
    private val repository: WorkoutsRepository,
) {
    internal fun mapToBaseState(
        snapshot: WorkoutsSnapshot,
        ui: WorkoutsLocalUiControls,
        playerUi: PlayerLocalControls,
        draftOverride: WorkoutSession?,
        restState: RestTimerLocalState,
        suppressedDraftId: String?,
        nowMs: Long,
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

        val managementSheet = ui.managementProgramId
            ?.let { id -> programs.firstOrNull { it.id == id } }
            ?.let { prog ->
                ProgramManagementSheetState(
                    program = prog,
                    showChangeGoalDialog = ui.showChangeGoalDialog,
                    showConfirmDelete = ui.showConfirmDeleteProgram,
                )
            }

        val launchPreview = ui.launchPreviewRequest?.let { (programId, dayId) ->
            buildLaunchPreview(
                snapshot = snapshot,
                programs = programs,
                programId = programId,
                dayId = dayId,
                showStalePainDialog = ui.showStalePainDialog,
                overrideDate = ui.launchPreviewOverrideDate,
                today = today,
            )
        }

        val rawEffectiveDraft = draftOverride ?: snapshot.activeDraft?.takeIf { it.id != suppressedDraftId }
        val effectiveDraft = rawEffectiveDraft?.let {
            it.copy(exercises = ActiveWorkoutEngine.ensureStableSetIds(it.exercises))
        }
        val effectiveRestTimer = when (restState) {
            is RestTimerLocalState.Active -> restState.timer
            RestTimerLocalState.Cleared -> null
            RestTimerLocalState.Unhydrated -> snapshot.activeRestTimer?.takeUnless {
                RestTimerEngine.isExpired(it, nowMs)
            }
        }
        val restMonotonicEndMs = (restState as? RestTimerLocalState.Active)?.monotonicEndMs

        val playerState = if (effectiveDraft != null && playerUi.isPlayerOpen) {
            buildActivePlayerState(
                snapshot = snapshot,
                programs = programs,
                completedSessions = completedSessions,
                effectiveDraft = effectiveDraft,
                effectiveRestTimer = effectiveRestTimer,
                playerUi = playerUi,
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
                pendingReplaceRepeatSession = ui.pendingReplaceRepeatSession,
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

    internal fun computeTimersState(
        draftOverride: WorkoutSession?,
        restState: RestTimerLocalState,
        snapshot: WorkoutsSnapshot?,
        suppressedDraftId: String?,
        nowMs: Long,
        monoNowMs: Long,
    ): WorkoutTimersUiState {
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
        return WorkoutTimersUiState(
            activeDraftElapsedSeconds = draftElapsed,
            restRemainingSeconds = restRemaining,
        )
    }

    internal fun computeRootOverlayState(
        snapshot: WorkoutsSnapshot,
        ui: WorkoutsLocalUiControls,
        playerUi: PlayerLocalControls,
        draftOverride: WorkoutSession?,
        suppressedDraftId: String?,
    ): WorkoutsRootOverlayState {
        val effectiveDraft = draftOverride ?: snapshot.activeDraft?.takeIf { it.id != suppressedDraftId }
        return WorkoutsRootOverlayState(
            isPlayerOpen = playerUi.isPlayerOpen && effectiveDraft != null,
            isCompletionDialogOpen = ui.completedSummarySession != null,
            vibrateOnTimerEnd = snapshot.appSettings.vibrateOnTimerEnd,
            soundOnTimerEnd = snapshot.appSettings.soundOnTimerEnd,
        )
    }

    private fun buildLaunchPreview(
        snapshot: WorkoutsSnapshot,
        programs: List<WorkoutProgram>,
        programId: String,
        dayId: String,
        showStalePainDialog: Boolean,
        overrideDate: String?,
        today: LocalDate,
    ): WorkoutLaunchPreviewState? {
        val prog = programs.firstOrNull { it.id == programId } ?: return null
        val day = prog.workouts.firstOrNull { it.id == dayId } ?: return null
        val safetyEval = repository.evaluateWorkoutLaunchSafety(snapshot, day)
        val startingSnapshot = snapshot.toStartingWeightSnapshot()
        val activePlan = snapshot.programPlans[prog.id]
        val programType = activePlan?.programType
            ?: ProgramPeriodizationEngine.inferProgramTypeFromGoal(prog.goal, prog.direction)
        val progressionCfg = activePlan?.progression
            ?: ProgramPeriodizationEngine.defaultProgressionFor(programType).copy(
                defaultWeightStepKg = snapshot.appSettings.compoundWeightStepKg,
            )
        val previewDate = overrideDate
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

        return WorkoutLaunchPreviewState(
            program = prog,
            day = day,
            safetyEvaluation = safetyEval,
            weightRecommendations = recs,
            showStalePainDialog = showStalePainDialog,
            overrideDate = overrideDate,
            progressionRecommendations = progRecs,
        )
    }

    private fun buildActivePlayerState(
        snapshot: WorkoutsSnapshot,
        programs: List<WorkoutProgram>,
        completedSessions: List<WorkoutSession>,
        effectiveDraft: WorkoutSession,
        effectiveRestTimer: RestTimerState?,
        playerUi: PlayerLocalControls,
    ): ActiveWorkoutPlayerUiState {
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

        return ActiveWorkoutPlayerUiState(
            session = effectiveDraft,
            selectedExerciseIndex = safeIndex,
            isWorkoutTimerPaused = effectiveDraft.pausedAtTimestamp != null,
            restTimer = effectiveRestTimer,
            isRestTimerPaused = RestTimerEngine.isPaused(effectiveRestTimer),
            previousSetsByExerciseIndex = previousSetsMap,
            previewPersonalRecords = previewPrs,
            conservativeMode = CoreMath.isConservativeAgeMode(safetyContext.age),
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
    }

    internal fun resolveTodayPlan(
        snapshot: WorkoutsSnapshot,
        activeProgram: WorkoutProgram?,
        completedSessions: List<WorkoutSession>,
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

    internal fun computeSubCategories(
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

    internal fun filterExercises(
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
}
