package com.formcore.feature.statistics

import androidx.compose.runtime.Immutable
import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.PeriodComparisonDelta
import com.formcore.core.domain.SportPeriodSummary
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.StrengthPeriodSummary
import com.formcore.core.domain.WorkoutStatisticsSnapshot
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession

enum class StatisticsSubTab(val labelRu: String) {
    ANALYTICS("Аналитика"),
    HISTORY("История"),
}

@Immutable
data class StatisticsUiState(
    val isLoading: Boolean = true,
    val activeSubTab: StatisticsSubTab = StatisticsSubTab.ANALYTICS,
    val selectedPeriod: StatisticsPeriod = StatisticsPeriod.DAYS_30,
    val snapshot: WorkoutStatisticsSnapshot = WorkoutStatisticsSnapshot(
        period = StatisticsPeriod.DAYS_30,
        strengthSummary = StrengthPeriodSummary(
            completedWorkoutsCount = 0,
            completedSetsCount = 0,
            completedRepsCount = 0,
            totalVolumeKg = 0,
            totalDurationMinutes = 0,
            avgDurationMinutes = 0,
            workoutsPerWeek = 0.0,
            personalRecordsEarnedCount = 0,
        ),
        previousPeriodComparison = null,
        weekComparison = PeriodComparisonDelta(0, 0, 0, 0, 0, 0, null),
        monthComparison = PeriodComparisonDelta(0, 0, 0, 0, 0, 0, null),
        sportSummary = SportPeriodSummary(0, 0, 0, emptyList()),
        weeklyDynamics = emptyList(),
        monthlyDynamics = emptyList(),
        muscleCategorySummaries = emptyList(),
        detailedMuscleStats = emptyList(),
        personalRecords = emptyList(),
        availableExercises = emptyList(),
        totalAllTimeCompletedCount = 0,
    ),
    val adaptiveAnalysis: AdaptiveLoadAnalysis? = null,
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
    val showDetailedMuscles: Boolean = false,
    val showAllPersonalRecords: Boolean = false,
    val selectedWeeklyBarIndex: Int? = null,
    val selectedMonthlyBarIndex: Int? = null,

    // Exercise working-weight / 1RM progression
    val selectedExerciseName: String? = null,
    val selectedExerciseBodyweightOnly: Boolean = false,
    val selectedProgressMetric: ExerciseProgressMetric = ExerciseProgressMetric.WEIGHT,
    val exerciseProgression: List<ExerciseProgressPoint> = emptyList(),
    val selectedChartPointIndex: Int? = null,
    val isExerciseSelectorSheetOpen: Boolean = false,

    // History state & filters
    val historyPeriod: StatisticsPeriod = StatisticsPeriod.ALL,
    val historyActivityFilter: HistoryActivityFilter = HistoryActivityFilter.ALL,
    val historySportTypeFilter: SportType? = null,
    val historySortOrder: HistorySortOrder = HistorySortOrder.DATE_DESC,
    val historySearchQuery: String = "",
    val historyEntries: List<HistoryEntryItem> = emptyList(),
    val availableSportTypesInHistory: List<SportType> = emptyList(),
    val inspectingStrengthEntry: HistoryEntryItem.Strength? = null,
    val inspectingSportEntry: HistoryEntryItem.Sport? = null,
    val pendingDeleteEntry: HistoryEntryItem? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val userProfile: UserProfile? = null,
    val allWorkoutSessions: List<WorkoutSession> = emptyList(),
    val editingStrengthSession: WorkoutSession? = null,
    val editingSportSession: SportSession? = null,
    val sessionEditError: String? = null,
    val statusMessage: String? = null,
    val isMotionReduced: Boolean = false,
) {
    val hasAnyCompletedData: Boolean
        get() = snapshot.totalAllTimeCompletedCount > 0 || adaptiveHistory.isNotEmpty()

    val hasActiveHistoryFilters: Boolean
        get() = historyPeriod != StatisticsPeriod.ALL ||
            historyActivityFilter != HistoryActivityFilter.ALL ||
            historySportTypeFilter != null ||
            historySearchQuery.isNotBlank()
}
