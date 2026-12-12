package com.formcore.feature.statistics

import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.domain.AdaptiveLoadAnalysisInput
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.domain.StatisticsEngine
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.StatisticsRepository
import com.formcore.core.domain.StatisticsSnapshot
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.WorkoutStatisticsSnapshot
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

internal data class HistoryFilterControls(
    val historyPeriod: StatisticsPeriod = StatisticsPeriod.ALL,
    val historyActivityFilter: HistoryActivityFilter = HistoryActivityFilter.ALL,
    val historySportTypeFilter: SportType? = null,
    val historySortOrder: HistorySortOrder = HistorySortOrder.DATE_DESC,
    val historySearchQuery: String = "",
)

internal data class StatisticsControls(
    val activeSubTab: StatisticsSubTab = StatisticsSubTab.ANALYTICS,
    val showDetailedMuscles: Boolean = false,
    val showAllPersonalRecords: Boolean = false,
    val selectedWeeklyBarIndex: Int? = null,
    val selectedMonthlyBarIndex: Int? = null,
    val selectedProgressMetric: ExerciseProgressMetric? = null,
    val selectedChartPointIndex: Int? = null,
    val isExerciseSelectorSheetOpen: Boolean = false,
    val inspectingStrengthId: String? = null,
    val inspectingSportId: String? = null,
    val pendingDeleteEntry: HistoryEntryItem? = null,
    val editingStrengthSession: WorkoutSession? = null,
    val editingSportSession: SportSession? = null,
    val sessionEditError: String? = null,
    val statusMessage: String? = null,
)

internal data class StatisticsAnalyticsComputed(
    val selectedPeriod: StatisticsPeriod,
    val statsSnapshot: WorkoutStatisticsSnapshot,
    val adaptiveAnalysis: AdaptiveLoadAnalysis,
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry>,
    val strengthById: Map<String, HistoryEntryItem.Strength>,
    val sportById: Map<String, HistoryEntryItem.Sport>,
    val availableSportTypes: List<SportType>,
    val customExercises: List<ExerciseLibraryItem>,
    val userProfile: UserProfile?,
    val allWorkoutSessions: List<WorkoutSession>,
    val isMotionReduced: Boolean,
)

internal data class StatisticsProgressionComputed(
    val resolvedExerciseName: String?,
    val progression: List<ExerciseProgressPoint>,
    val isBodyweightOnly: Boolean,
)

internal data class StatisticsHistoryComputed(
    val filter: HistoryFilterControls,
    val entries: List<HistoryEntryItem>,
)

class StatisticsUseCases @Inject constructor(
    private val statisticsRepository: StatisticsRepository,
    private val settingsRepository: SettingsRepository,
) {
    fun observeStatisticsData(): Flow<StatisticsSnapshot> = statisticsRepository.observeStatisticsData()

    fun observeSettings(): Flow<AppSettings> = settingsRepository.observeSettings()

    internal fun computeAnalytics(
        repoSnapshot: StatisticsSnapshot,
        settings: AppSettings,
        period: StatisticsPeriod,
        today: LocalDate,
        nowMs: Long,
    ): StatisticsAnalyticsComputed {
        val statsSnapshot = StatisticsEngine.computeStatistics(
            workoutSessions = repoSnapshot.workoutSessions,
            sportSessions = repoSnapshot.sportSessions,
            userProfile = repoSnapshot.userProfile,
            customExercises = repoSnapshot.customExercises,
            period = period,
            today = today,
            nowMs = nowMs,
        )

        val adaptiveAnalysis = AdaptiveLoadEngine.analyzeAdaptiveLoad(
            AdaptiveLoadAnalysisInput(
                workouts = repoSnapshot.workoutSessions,
                sports = repoSnapshot.sportSessions,
                checkins = repoSnapshot.wellbeingCheckins,
                programs = repoSnapshot.programs,
                recommendationHistory = repoSnapshot.adaptiveHistory,
                now = today,
                nowMs = nowMs,
            ),
        )

        val allCompletedHistory = StatisticsEngine.buildHistoryFeed(
            workoutSessions = repoSnapshot.workoutSessions,
            sportSessions = repoSnapshot.sportSessions,
            userProfile = repoSnapshot.userProfile,
            customExercises = repoSnapshot.customExercises,
            period = StatisticsPeriod.ALL,
            activityFilter = HistoryActivityFilter.ALL,
            selectedSportType = null,
            sortOrder = HistorySortOrder.DATE_DESC,
            searchQuery = "",
            today = today,
        )

        val strengthById = HashMap<String, HistoryEntryItem.Strength>()
        val sportById = HashMap<String, HistoryEntryItem.Sport>()
        allCompletedHistory.forEach { item ->
            when (item) {
                is HistoryEntryItem.Strength -> strengthById[item.session.id] = item
                is HistoryEntryItem.Sport -> sportById[item.session.id] = item
            }
        }

        val availableSportTypes = repoSnapshot.sportSessions
            .asSequence()
            .filter { it.status == SportSessionStatus.COMPLETED && it.sportType != SportType.REST }
            .map { it.sportType }
            .distinct()
            .toList()

        val isMotionReduced = settings.reducedMotion || settings.animationMode == AnimationMode.OFF

        return StatisticsAnalyticsComputed(
            selectedPeriod = period,
            statsSnapshot = statsSnapshot,
            adaptiveAnalysis = adaptiveAnalysis,
            adaptiveHistory = repoSnapshot.adaptiveHistory,
            strengthById = strengthById,
            sportById = sportById,
            availableSportTypes = availableSportTypes,
            customExercises = repoSnapshot.customExercises,
            userProfile = repoSnapshot.userProfile,
            allWorkoutSessions = repoSnapshot.workoutSessions,
            isMotionReduced = isMotionReduced,
        )
    }

    internal fun computeProgression(
        repoSnapshot: StatisticsSnapshot,
        requestedName: String?,
        analytics: StatisticsAnalyticsComputed,
    ): StatisticsProgressionComputed {
        val available = analytics.statsSnapshot.availableExercises
        val resolvedExerciseName = requestedName
            ?.takeIf { candidate -> available.any { it.equals(candidate, ignoreCase = true) } }
            ?: available.firstOrNull()

        val progression = if (resolvedExerciseName != null) {
            StatisticsEngine.getExerciseProgression(
                exerciseName = resolvedExerciseName,
                workoutSessions = repoSnapshot.workoutSessions,
                userProfile = repoSnapshot.userProfile,
                customExercises = repoSnapshot.customExercises,
            )
        } else {
            emptyList()
        }

        val isBwOnly = if (resolvedExerciseName != null) {
            UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                name = resolvedExerciseName,
                customExercises = repoSnapshot.customExercises,
            ) || (progression.isNotEmpty() && progression.all { it.maxWeightKg <= 0.0 })
        } else {
            false
        }

        return StatisticsProgressionComputed(
            resolvedExerciseName = resolvedExerciseName,
            progression = progression,
            isBodyweightOnly = isBwOnly,
        )
    }

    internal fun computeHistory(
        repoSnapshot: StatisticsSnapshot,
        filter: HistoryFilterControls,
        today: LocalDate,
    ): StatisticsHistoryComputed {
        val historyEntries = StatisticsEngine.buildHistoryFeed(
            workoutSessions = repoSnapshot.workoutSessions,
            sportSessions = repoSnapshot.sportSessions,
            userProfile = repoSnapshot.userProfile,
            customExercises = repoSnapshot.customExercises,
            period = filter.historyPeriod,
            activityFilter = filter.historyActivityFilter,
            selectedSportType = filter.historySportTypeFilter,
            sortOrder = filter.historySortOrder,
            searchQuery = filter.historySearchQuery,
            today = today,
        )
        return StatisticsHistoryComputed(
            filter = filter,
            entries = historyEntries,
        )
    }

    internal fun assembleUiState(
        analytics: StatisticsAnalyticsComputed,
        prog: StatisticsProgressionComputed,
        hist: StatisticsHistoryComputed,
        ctrl: StatisticsControls,
    ): StatisticsUiState {
        val resolvedMetric = when (val requested = ctrl.selectedProgressMetric) {
            null -> if (prog.isBodyweightOnly) ExerciseProgressMetric.REPS else ExerciseProgressMetric.WEIGHT
            ExerciseProgressMetric.WEIGHT, ExerciseProgressMetric.ESTIMATED_1RM ->
                if (prog.isBodyweightOnly) ExerciseProgressMetric.REPS else requested
            else -> requested
        }

        val resolvedChartIndex = when {
            prog.progression.isEmpty() -> null
            ctrl.selectedChartPointIndex != null && ctrl.selectedChartPointIndex in prog.progression.indices ->
                ctrl.selectedChartPointIndex
            else -> prog.progression.lastIndex
        }

        val inspectingStrength = ctrl.inspectingStrengthId?.let { analytics.strengthById[it] }
        val inspectingSport = ctrl.inspectingSportId?.let { analytics.sportById[it] }

        return StatisticsUiState(
            isLoading = false,
            activeSubTab = ctrl.activeSubTab,
            selectedPeriod = analytics.selectedPeriod,
            snapshot = analytics.statsSnapshot,
            adaptiveAnalysis = analytics.adaptiveAnalysis,
            adaptiveHistory = analytics.adaptiveHistory,
            showDetailedMuscles = ctrl.showDetailedMuscles,
            showAllPersonalRecords = ctrl.showAllPersonalRecords,
            selectedWeeklyBarIndex = ctrl.selectedWeeklyBarIndex,
            selectedMonthlyBarIndex = ctrl.selectedMonthlyBarIndex,
            selectedExerciseName = prog.resolvedExerciseName,
            selectedExerciseBodyweightOnly = prog.isBodyweightOnly,
            selectedProgressMetric = resolvedMetric,
            exerciseProgression = prog.progression,
            selectedChartPointIndex = resolvedChartIndex,
            isExerciseSelectorSheetOpen = ctrl.isExerciseSelectorSheetOpen,
            historyPeriod = hist.filter.historyPeriod,
            historyActivityFilter = hist.filter.historyActivityFilter,
            historySportTypeFilter = hist.filter.historySportTypeFilter,
            historySortOrder = hist.filter.historySortOrder,
            historySearchQuery = hist.filter.historySearchQuery,
            historyEntries = hist.entries,
            availableSportTypesInHistory = analytics.availableSportTypes,
            inspectingStrengthEntry = inspectingStrength,
            inspectingSportEntry = inspectingSport,
            pendingDeleteEntry = ctrl.pendingDeleteEntry,
            customExercises = analytics.customExercises,
            userProfile = analytics.userProfile,
            allWorkoutSessions = analytics.allWorkoutSessions,
            editingStrengthSession = ctrl.editingStrengthSession,
            editingSportSession = ctrl.editingSportSession,
            sessionEditError = ctrl.sessionEditError,
            statusMessage = ctrl.statusMessage,
            isMotionReduced = analytics.isMotionReduced,
        )
    }

    suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession> =
        statisticsRepository.updateCompletedStrengthSession(session)

    suspend fun saveSportSession(session: SportSession): Result<SportSession> =
        statisticsRepository.saveSportSession(session)

    suspend fun deleteHistoryEntry(entry: HistoryEntryItem) {
        when (entry) {
            is HistoryEntryItem.Strength -> statisticsRepository.deleteStrengthSession(entry.session.id)
            is HistoryEntryItem.Sport -> statisticsRepository.deleteSportSession(entry.session.id)
        }
    }

    suspend fun acceptAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        today: LocalDate,
        nowMs: Long,
    ): Result<List<String>> = statisticsRepository.acceptAdaptiveRecommendation(
        recommendation = recommendation,
        now = today,
        nowMs = nowMs,
    )

    suspend fun dismissAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        today: LocalDate,
        nowMs: Long,
    ): Result<Unit> = statisticsRepository.dismissAdaptiveRecommendation(
        recommendation = recommendation,
        now = today,
        nowMs = nowMs,
    )
}
