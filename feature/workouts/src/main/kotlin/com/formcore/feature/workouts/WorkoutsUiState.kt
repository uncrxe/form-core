package com.formcore.feature.workouts

import androidx.compose.runtime.Immutable
import com.formcore.core.domain.ExerciseProgressionRecommendation
import com.formcore.core.domain.ExerciseSafetyDecision
import com.formcore.core.domain.StartingWeightRecommendation
import com.formcore.core.domain.WorkoutLaunchSafetyEvaluation
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.PersonalRecordInfo
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession

enum class WorkoutsMainSubTab(val labelRu: String) {
    PROGRAMS("Программы"),
    CATALOG("Каталог упражнений"),
}

enum class ProgramFilterStatus(val labelRu: String) {
    ALL("Все"),
    ACTIVE("Активные"),
    PAUSED("На паузе"),
    COMPLETED("Завершённые"),
    ARCHIVED("Архив"),
}

enum class CatalogLocationFilter(val labelRu: String) {
    ALL("Все места"),
    HOME("Дома"),
    GYM("В зале"),
}

enum class WeightCommitResult {
    PASSED,
    REQUIRES_CONFIRMATION,
    VETOED,
}

@Immutable
data class CatalogFilterState(
    val searchQuery: String = "",
    val selectedCategoryRaw: String = "all",
    val selectedSubCategory: String = "all",
    val selectedEquipmentKey: String = "all",
    val selectedLocation: CatalogLocationFilter = CatalogLocationFilter.ALL,
    val selectedDifficulty: String = "all",
    val onlyFavorites: Boolean = false,
    val showAdvancedFilters: Boolean = false,
)

@Immutable
data class TodayPlanResolved(
    val dayName: String,
    val programName: String?,
    val programId: String?,
    val matchingWorkoutDay: ProgramWorkoutDay?,
    val hasCompletedToday: Boolean,
    val isRestDay: Boolean,
    val otherActivityTitles: List<String>,
)

sealed interface WorkoutsExternalRequest {
    val requestId: Long

    data class CreateProgram(override val requestId: Long) : WorkoutsExternalRequest

    data class QuickStart(
        override val requestId: Long,
        val dateIso: String? = null,
    ) : WorkoutsExternalRequest

    data class StartPlannedWorkout(
        override val requestId: Long,
        val programId: String,
        val dayId: String,
        val dateIso: String? = null,
    ) : WorkoutsExternalRequest
}

@Immutable
data class WorkoutLaunchPreviewState(
    val program: WorkoutProgram,
    val day: ProgramWorkoutDay,
    val safetyEvaluation: WorkoutLaunchSafetyEvaluation,
    val weightRecommendations: Map<Int, StartingWeightRecommendation>,
    val showStalePainDialog: Boolean = false,
    val overrideDate: String? = null,
    val progressionRecommendations: Map<Int, ExerciseProgressionRecommendation> = emptyMap(),
)

@Immutable
data class ProgramManagementSheetState(
    val program: WorkoutProgram,
    val showChangeGoalDialog: Boolean = false,
    val showConfirmDelete: Boolean = false,
)

@Immutable
data class WorkoutTimersUiState(
    val activeDraftElapsedSeconds: Int = 0,
    val restRemainingSeconds: Int = 0,
)

@Immutable
data class WorkoutsRootOverlayState(
    val isPlayerOpen: Boolean = false,
    val isCompletionDialogOpen: Boolean = false,
    val vibrateOnTimerEnd: Boolean = true,
    val soundOnTimerEnd: Boolean = true,
)

@Immutable
data class WorkoutsUiState(
    val isLoading: Boolean = true,
    val activeSubTab: WorkoutsMainSubTab = WorkoutsMainSubTab.PROGRAMS,
    val programFilter: ProgramFilterStatus = ProgramFilterStatus.ALL,
    val programs: List<WorkoutProgram> = emptyList(),
    val filteredPrograms: List<WorkoutProgram> = emptyList(),
    val selectedProgram: WorkoutProgram? = null,
    val activeProgram: WorkoutProgram? = null,
    val statusCounts: Map<ProgramFilterStatus, Int> = emptyMap(),
    val todayPlan: TodayPlanResolved? = null,
    val completedSessions: List<WorkoutSession> = emptyList(),
    val allSessions: List<WorkoutSession> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
    val equipmentList: List<EquipmentItem> = DEFAULT_EQUIPMENT_LIST,
    val userParameters: UserFitnessParameters = EMPTY_USER_FITNESS_PARAMETERS,
    val profile: UserProfile? = null,
    val activeDraft: WorkoutSession? = null,
    val activeDirection: ActiveDirection? = null,

    // Catalog state
    val allCatalogExercises: List<ExerciseLibraryItem> = emptyList(),
    val filteredCatalogExercises: List<ExerciseLibraryItem> = emptyList(),
    val availableSubCategories: List<String> = emptyList(),
    val catalogFilter: CatalogFilterState = CatalogFilterState(),
    val favoriteExerciseIds: Set<String> = emptySet(),
    val expandedExerciseId: String? = null,
    val showCustomExerciseSheet: Boolean = false,
    val editingCustomExercise: ExerciseLibraryItem? = null,

    // Modals & sheets
    val showDirectionsSheet: Boolean = false,
    val showGeneratorSheet: Boolean = false,
    val editingProgram: WorkoutProgram? = null,
    val showEquipmentSheet: Boolean = false,
    val showParametersSheet: Boolean = false,
    val managementSheet: ProgramManagementSheetState? = null,
    val launchPreview: WorkoutLaunchPreviewState? = null,

    // Active Workout Player (1 Hz timer ticks live separately in WorkoutTimersUiState)
    val appSettings: AppSettings = AppSettings(),
    val isPlayerOpen: Boolean = false,
    val activePlayerState: ActiveWorkoutPlayerUiState? = null,
    val pendingReplaceDraftRequest: Pair<WorkoutProgram, ProgramWorkoutDay>? = null,
    val pendingReplaceDraftOverrideDate: String? = null,
    val pendingReplaceQuickStartDate: String? = null,
    val pendingReplaceRepeatSession: WorkoutSession? = null,
    val completedSummarySession: WorkoutSession? = null,

    // Generator status
    val isGenerating: Boolean = false,
    val generatorErrorMessage: String? = null,
    val noticeBanner: String? = null,
    val storageWarning: String? = null,
) {
    val selectedEquipmentCount: Int
        get() = equipmentList.count { it.selected || it.owned == true }
}

@Immutable
data class PendingWeightJumpConfirmation(
    val exerciseIndex: Int,
    val setIndex: Int,
    val exerciseName: String,
    val newWeightKg: Double,
    val baselineWeightKg: Double,
    val fallbackWeightKg: Double? = null,
    val reasons: List<String>,
    val advisories: List<String>,
)

@Immutable
data class DeletedSetUndoState(
    val exerciseIndex: Int,
    val removedSet: ExerciseSet,
    val originalIndex: Int,
)

@Immutable
data class ActiveWorkoutPlayerUiState(
    val session: WorkoutSession,
    val selectedExerciseIndex: Int = 0,
    val isWorkoutTimerPaused: Boolean = false,
    val restTimer: RestTimerState? = null,
    val isRestTimerPaused: Boolean = false,
    val previousSetsByExerciseIndex: Map<Int, List<ExerciseSet>> = emptyMap(),
    val previewPersonalRecords: List<PersonalRecordInfo> = emptyList(),
    val conservativeMode: Boolean = false,
    val safetyAdvisories: List<String> = emptyList(),
    val safetyVetoBanner: String? = null,
    val pendingWeightConfirmation: PendingWeightJumpConfirmation? = null,
    val deletedSetUndo: DeletedSetUndoState? = null,
    val showExerciseJumpSheet: Boolean = false,
    val showAddExerciseSheet: Boolean = false,
    val showFinishSummaryModal: Boolean = false,
    val showCancelConfirmDialog: Boolean = false,
    val finishErrorMessage: String? = null,
    val isSavingFinish: Boolean = false,
    val recommendationsByExerciseIndex: Map<Int, ExerciseProgressionRecommendation> = emptyMap(),
)

sealed interface ActiveWorkoutEffect {
    data object SetCompletedHaptic : ActiveWorkoutEffect
    data object RestTimerFinished : ActiveWorkoutEffect
    data class ValidationError(
        val exerciseIndex: Int,
        val setIndex: Int,
        val message: String,
    ) : ActiveWorkoutEffect
}

@Immutable
data class ExerciseSafetyBannerInfo(
    val decision: ExerciseSafetyDecision,
    val startingWeight: StartingWeightRecommendation,
)
