package com.formcore.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.SettingsRepository
import com.formcore.core.data.StatisticsRepository
import com.formcore.core.domain.AdaptiveLoadAnalysisInput
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.StatisticsEngine
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private data class StatisticsControls(
    val activeSubTab: StatisticsSubTab = StatisticsSubTab.ANALYTICS,
    val selectedPeriod: StatisticsPeriod = StatisticsPeriod.DAYS_30,
    val showDetailedMuscles: Boolean = false,
    val showAllPersonalRecords: Boolean = false,
    val selectedWeeklyBarIndex: Int? = null,
    val selectedMonthlyBarIndex: Int? = null,
    val selectedExerciseName: String? = null,
    val selectedProgressMetric: ExerciseProgressMetric? = null,
    val selectedChartPointIndex: Int? = null,
    val isExerciseSelectorSheetOpen: Boolean = false,
    val historyPeriod: StatisticsPeriod = StatisticsPeriod.ALL,
    val historyActivityFilter: HistoryActivityFilter = HistoryActivityFilter.ALL,
    val historySportTypeFilter: SportType? = null,
    val historySortOrder: HistorySortOrder = HistorySortOrder.DATE_DESC,
    val historySearchQuery: String = "",
    val inspectingStrengthId: String? = null,
    val inspectingSportId: String? = null,
    val pendingDeleteEntry: HistoryEntryItem? = null,
    val editingStrengthSession: WorkoutSession? = null,
    val editingSportSession: SportSession? = null,
    val sessionEditError: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val statisticsRepository: StatisticsRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    internal var nowProvider: () -> LocalDate = { LocalDate.now() }
    internal var nowMsProvider: () -> Long = { System.currentTimeMillis() }

    private val controls = MutableStateFlow(StatisticsControls())

    val uiState: StateFlow<StatisticsUiState> = combine(
        statisticsRepository.observeStatisticsData(),
        settingsRepository.observeSettings(),
        controls,
    ) { repoSnapshot, settings, ctrl ->
        val today = nowProvider()
        val nowMs = nowMsProvider()

        val statsSnapshot = StatisticsEngine.computeStatistics(
            workoutSessions = repoSnapshot.workoutSessions,
            sportSessions = repoSnapshot.sportSessions,
            userProfile = repoSnapshot.userProfile,
            customExercises = repoSnapshot.customExercises,
            period = ctrl.selectedPeriod,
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

        val resolvedExerciseName = ctrl.selectedExerciseName
            ?.takeIf { candidate -> statsSnapshot.availableExercises.any { it.equals(candidate, ignoreCase = true) } }
            ?: statsSnapshot.availableExercises.firstOrNull()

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

        val resolvedMetric = when (val requested = ctrl.selectedProgressMetric) {
            null -> if (isBwOnly) ExerciseProgressMetric.REPS else ExerciseProgressMetric.WEIGHT
            ExerciseProgressMetric.WEIGHT, ExerciseProgressMetric.ESTIMATED_1RM ->
                if (isBwOnly) ExerciseProgressMetric.REPS else requested
            else -> requested
        }

        val resolvedChartIndex = when {
            progression.isEmpty() -> null
            ctrl.selectedChartPointIndex != null && ctrl.selectedChartPointIndex in progression.indices ->
                ctrl.selectedChartPointIndex
            else -> progression.lastIndex
        }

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

        val historyEntries = StatisticsEngine.buildHistoryFeed(
            workoutSessions = repoSnapshot.workoutSessions,
            sportSessions = repoSnapshot.sportSessions,
            userProfile = repoSnapshot.userProfile,
            customExercises = repoSnapshot.customExercises,
            period = ctrl.historyPeriod,
            activityFilter = ctrl.historyActivityFilter,
            selectedSportType = ctrl.historySportTypeFilter,
            sortOrder = ctrl.historySortOrder,
            searchQuery = ctrl.historySearchQuery,
            today = today,
        )

        val availableSportTypes = repoSnapshot.sportSessions
            .asSequence()
            .filter { it.status == SportSessionStatus.COMPLETED && it.sportType != SportType.REST }
            .map { it.sportType }
            .distinct()
            .toList()

        val inspectingStrength = ctrl.inspectingStrengthId?.let { targetId ->
            allCompletedHistory.filterIsInstance<HistoryEntryItem.Strength>()
                .firstOrNull { it.session.id == targetId }
        }
        val inspectingSport = ctrl.inspectingSportId?.let { targetId ->
            allCompletedHistory.filterIsInstance<HistoryEntryItem.Sport>()
                .firstOrNull { it.session.id == targetId }
        }

        val isMotionReduced = settings.reducedMotion || settings.animationMode == AnimationMode.OFF

        StatisticsUiState(
            isLoading = false,
            activeSubTab = ctrl.activeSubTab,
            selectedPeriod = ctrl.selectedPeriod,
            snapshot = statsSnapshot,
            adaptiveAnalysis = adaptiveAnalysis,
            adaptiveHistory = repoSnapshot.adaptiveHistory,
            showDetailedMuscles = ctrl.showDetailedMuscles,
            showAllPersonalRecords = ctrl.showAllPersonalRecords,
            selectedWeeklyBarIndex = ctrl.selectedWeeklyBarIndex,
            selectedMonthlyBarIndex = ctrl.selectedMonthlyBarIndex,
            selectedExerciseName = resolvedExerciseName,
            selectedExerciseBodyweightOnly = isBwOnly,
            selectedProgressMetric = resolvedMetric,
            exerciseProgression = progression,
            selectedChartPointIndex = resolvedChartIndex,
            isExerciseSelectorSheetOpen = ctrl.isExerciseSelectorSheetOpen,
            historyPeriod = ctrl.historyPeriod,
            historyActivityFilter = ctrl.historyActivityFilter,
            historySportTypeFilter = ctrl.historySportTypeFilter,
            historySortOrder = ctrl.historySortOrder,
            historySearchQuery = ctrl.historySearchQuery,
            historyEntries = historyEntries,
            availableSportTypesInHistory = availableSportTypes,
            inspectingStrengthEntry = inspectingStrength,
            inspectingSportEntry = inspectingSport,
            pendingDeleteEntry = ctrl.pendingDeleteEntry,
            customExercises = repoSnapshot.customExercises,
            userProfile = repoSnapshot.userProfile,
            allWorkoutSessions = repoSnapshot.workoutSessions,
            editingStrengthSession = ctrl.editingStrengthSession,
            editingSportSession = ctrl.editingSportSession,
            sessionEditError = ctrl.sessionEditError,
            statusMessage = ctrl.statusMessage,
            isMotionReduced = isMotionReduced,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = StatisticsUiState(),
    )

    fun onSelectSubTab(tab: StatisticsSubTab) {
        controls.update { it.copy(activeSubTab = tab) }
    }

    fun onSelectPeriod(period: StatisticsPeriod) {
        controls.update {
            it.copy(
                selectedPeriod = period,
                selectedWeeklyBarIndex = null,
                selectedMonthlyBarIndex = null,
            )
        }
    }

    fun onToggleDetailedMuscles() {
        controls.update { it.copy(showDetailedMuscles = !it.showDetailedMuscles) }
    }

    fun onToggleAllPersonalRecords() {
        controls.update { it.copy(showAllPersonalRecords = !it.showAllPersonalRecords) }
    }

    fun onSelectWeeklyBar(index: Int?) {
        controls.update { cur ->
            cur.copy(selectedWeeklyBarIndex = if (cur.selectedWeeklyBarIndex == index) null else index)
        }
    }

    fun onSelectMonthlyBar(index: Int?) {
        controls.update { cur ->
            cur.copy(selectedMonthlyBarIndex = if (cur.selectedMonthlyBarIndex == index) null else index)
        }
    }

    fun onSelectExercise(exerciseName: String) {
        controls.update {
            it.copy(
                selectedExerciseName = exerciseName,
                selectedProgressMetric = null,
                selectedChartPointIndex = null,
                isExerciseSelectorSheetOpen = false,
            )
        }
    }

    fun onInspectExerciseProgression(exerciseName: String) {
        controls.update {
            it.copy(
                activeSubTab = StatisticsSubTab.ANALYTICS,
                selectedExerciseName = exerciseName,
                selectedProgressMetric = null,
                selectedChartPointIndex = null,
                inspectingStrengthId = null,
                inspectingSportId = null,
            )
        }
    }

    fun onOpenExerciseSelector() {
        controls.update { it.copy(isExerciseSelectorSheetOpen = true) }
    }

    fun onDismissExerciseSelector() {
        controls.update { it.copy(isExerciseSelectorSheetOpen = false) }
    }

    fun onSelectProgressMetric(metric: ExerciseProgressMetric) {
        controls.update { it.copy(selectedProgressMetric = metric) }
    }

    fun onSelectChartPoint(index: Int) {
        controls.update { it.copy(selectedChartPointIndex = index) }
    }

    fun onSelectHistoryPeriod(period: StatisticsPeriod) {
        controls.update { it.copy(historyPeriod = period) }
    }

    fun onSelectHistoryActivityFilter(filter: HistoryActivityFilter) {
        controls.update {
            it.copy(
                historyActivityFilter = filter,
                historySportTypeFilter = if (filter == HistoryActivityFilter.STRENGTH) null else it.historySportTypeFilter,
            )
        }
    }

    fun onSelectHistorySportType(sportType: SportType?) {
        controls.update { cur ->
            val nextType = if (cur.historySportTypeFilter == sportType) null else sportType
            cur.copy(
                historyActivityFilter = if (nextType != null) HistoryActivityFilter.SPORT else cur.historyActivityFilter,
                historySportTypeFilter = nextType,
            )
        }
    }

    fun onSelectHistorySortOrder(order: HistorySortOrder) {
        controls.update { it.copy(historySortOrder = order) }
    }

    fun onUpdateHistorySearch(query: String) {
        controls.update { it.copy(historySearchQuery = query) }
    }

    fun onResetHistoryFilters() {
        controls.update {
            it.copy(
                historyPeriod = StatisticsPeriod.ALL,
                historyActivityFilter = HistoryActivityFilter.ALL,
                historySportTypeFilter = null,
                historySortOrder = HistorySortOrder.DATE_DESC,
                historySearchQuery = "",
            )
        }
    }

    fun onInspectStrengthSession(sessionId: String) {
        controls.update { it.copy(inspectingStrengthId = sessionId, inspectingSportId = null) }
    }

    fun onInspectSportSession(sessionId: String) {
        controls.update { it.copy(inspectingSportId = sessionId, inspectingStrengthId = null) }
    }

    fun onDismissSessionDetails() {
        controls.update { it.copy(inspectingStrengthId = null, inspectingSportId = null) }
    }

    fun onOpenEditStrengthSession(session: WorkoutSession) {
        if (session.status != WorkoutSessionStatus.COMPLETED) {
            val msg = "Редактировать можно только завершённые тренировки."
            controls.update {
                it.copy(
                    statusMessage = msg,
                    sessionEditError = msg,
                )
            }
            return
        }
        controls.update {
            it.copy(
                inspectingStrengthId = null,
                inspectingSportId = null,
                editingStrengthSession = session,
                editingSportSession = null,
                sessionEditError = null,
            )
        }
    }

    fun onDismissEditStrengthSession() {
        controls.update { it.copy(editingStrengthSession = null, sessionEditError = null) }
    }

    fun onSaveEditedStrengthSession(session: WorkoutSession) {
        viewModelScope.launch {
            statisticsRepository.updateCompletedStrengthSession(session)
                .onSuccess { updated ->
                    controls.update {
                        it.copy(
                            editingStrengthSession = null,
                            sessionEditError = null,
                            statusMessage = "Тренировка «${updated.name}» обновлена.",
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            sessionEditError = err.message ?: "Не удалось сохранить изменения тренировки.",
                        )
                    }
                }
        }
    }

    fun onOpenEditSportSession(session: SportSession) {
        controls.update {
            it.copy(
                inspectingStrengthId = null,
                inspectingSportId = null,
                editingStrengthSession = null,
                editingSportSession = session,
                sessionEditError = null,
            )
        }
    }

    fun onDismissEditSportSession() {
        controls.update { it.copy(editingSportSession = null, sessionEditError = null) }
    }

    fun onSaveEditedSportSession(session: SportSession) {
        viewModelScope.launch {
            statisticsRepository.saveSportSession(session)
                .onSuccess { updated ->
                    controls.update {
                        it.copy(
                            editingSportSession = null,
                            sessionEditError = null,
                            statusMessage = "Занятие «${updated.title}» обновлено.",
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            sessionEditError = err.message ?: "Не удалось обновить спортивное занятие.",
                        )
                    }
                }
        }
    }

    fun onRequestDeleteEntry(entry: HistoryEntryItem) {
        controls.update { it.copy(pendingDeleteEntry = entry) }
    }

    fun onDismissDeleteEntry() {
        controls.update { it.copy(pendingDeleteEntry = null) }
    }

    fun onConfirmDeleteEntry() {
        val target = controls.value.pendingDeleteEntry ?: return
        viewModelScope.launch {
            when (target) {
                is HistoryEntryItem.Strength -> {
                    statisticsRepository.deleteStrengthSession(target.session.id)
                }
                is HistoryEntryItem.Sport -> {
                    statisticsRepository.deleteSportSession(target.session.id)
                }
            }
            controls.update { cur ->
                cur.copy(
                    pendingDeleteEntry = null,
                    inspectingStrengthId = if (target is HistoryEntryItem.Strength &&
                        cur.inspectingStrengthId == target.session.id
                    ) {
                        null
                    } else {
                        cur.inspectingStrengthId
                    },
                    inspectingSportId = if (target is HistoryEntryItem.Sport &&
                        cur.inspectingSportId == target.session.id
                    ) {
                        null
                    } else {
                        cur.inspectingSportId
                    },
                    statusMessage = "Запись удалена из истории.",
                )
            }
        }
    }

    fun onAcceptAdaptiveRecommendation(recommendation: AdaptiveRecommendation) {
        val today = nowProvider()
        val nowMs = nowMsProvider()
        viewModelScope.launch {
            statisticsRepository.acceptAdaptiveRecommendation(
                recommendation = recommendation,
                now = today,
                nowMs = nowMs,
            ).onSuccess { changes ->
                val summary = if (changes.isNotEmpty()) {
                    "Рекомендация применена: ${changes.joinToString(", ")}"
                } else {
                    "Рекомендация принята и сохранена в истории."
                }
                controls.update { it.copy(statusMessage = summary) }
            }.onFailure { err ->
                controls.update {
                    it.copy(statusMessage = err.message ?: "Не удалось применить рекомендацию.")
                }
            }
        }
    }

    fun onDismissAdaptiveRecommendation(recommendation: AdaptiveRecommendation) {
        val today = nowProvider()
        val nowMs = nowMsProvider()
        viewModelScope.launch {
            statisticsRepository.dismissAdaptiveRecommendation(
                recommendation = recommendation,
                now = today,
                nowMs = nowMs,
            ).onSuccess {
                controls.update { it.copy(statusMessage = "Рекомендация отклонена.") }
            }
        }
    }

    fun onDismissStatusMessage() {
        controls.update { it.copy(statusMessage = null) }
    }
}
