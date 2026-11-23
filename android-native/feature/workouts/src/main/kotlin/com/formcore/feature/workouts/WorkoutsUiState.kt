package com.formcore.feature.workouts

import com.formcore.core.domain.ExerciseSafetyDecision
import com.formcore.core.domain.StartingWeightRecommendation
import com.formcore.core.domain.WorkoutLaunchSafetyEvaluation
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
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

data class TodayPlanResolved(
    val dayName: String,
    val programName: String?,
    val programId: String?,
    val matchingWorkoutDay: ProgramWorkoutDay?,
    val hasCompletedToday: Boolean,
    val isRestDay: Boolean,
    val otherActivityTitles: List<String>,
)

data class WorkoutLaunchPreviewState(
    val program: WorkoutProgram,
    val day: ProgramWorkoutDay,
    val safetyEvaluation: WorkoutLaunchSafetyEvaluation,
    val weightRecommendations: Map<Int, StartingWeightRecommendation>,
    val showStalePainDialog: Boolean = false,
)

data class ProgramManagementSheetState(
    val program: WorkoutProgram,
    val showChangeGoalDialog: Boolean = false,
    val showConfirmDelete: Boolean = false,
)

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

    // Generator status
    val isGenerating: Boolean = false,
    val generatorErrorMessage: String? = null,
    val noticeBanner: String? = null,
) {
    val selectedEquipmentCount: Int
        get() = equipmentList.count { it.selected || it.owned == true }
}

data class ExerciseSafetyBannerInfo(
    val decision: ExerciseSafetyDecision,
    val startingWeight: StartingWeightRecommendation,
)
