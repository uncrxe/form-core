package com.formcore.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.SettingsRepository
import com.formcore.core.data.StatisticsRepository
import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.domain.AdaptiveLoadAnalysisInput
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.StatisticsEngine
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.WorkoutStatisticsSnapshot
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Collections
import javax.inject.Inject

private data class HistoryFilterControls(
    val historyPeriod: StatisticsPeriod = StatisticsPeriod.ALL,
    val historyActivityFilter: HistoryActivityFilter = HistoryActivityFilter.ALL,
    val historySportTypeFilter: SportType? = null,
    val historySortOrder: HistorySortOrder = HistorySortOrder.DATE_DESC,
    val historySearchQuery: String = "",
)

private data class StatisticsControls(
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

private data class StatisticsAnalyticsComputed(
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

private data class StatisticsProgressionComputed(
    val resolvedExerciseName: String?,
    val progression: List<ExerciseProgressPoint>,
    val isBodyweightOnly: Boolean,
)

private data class StatisticsHistoryComputed(
    val filter: HistoryFilterControls,
    val entries: List<HistoryEntryItem>,
)

@HiltViewModel
class StatisticsViewModel internal constructor(
    private val statisticsRepository: StatisticsRepository,
    settingsRepository: SettingsRepository,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        statisticsRepository: StatisticsRepository,
        settingsRepository: SettingsRepository,
    ) : this(
        statisticsRepository = statisticsRepository,
        settingsRepository = settingsRepository,
        computeDispatcher = Dispatchers.Default,
    )

    internal var nowProvider: () -> LocalDate = { LocalDate.now() }
    internal var nowMsProvider: () -> Long = { System.currentTimeMillis() }

    private val localDateFlow: Flow<LocalDate> = flow {
        while (true) {
            emit(nowProvider())
            val waitMs = DateUtils.millisUntilNextLocalMidnight(nowMsProvider()).coerceAtLeast(1_000L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    private val selectedPeriod = MutableStateFlow(StatisticsPeriod.DAYS_30)
    private val selectedExerciseName = MutableStateFlow<String?>(null)
    private val historyFilterControls = MutableStateFlow(HistoryFilterControls())
    private val controls = MutableStateFlow(StatisticsControls())
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    private fun launchGuarded(key: String, block: suspend () -> Unit) {
        if (!inFlightKeys.add(key)) return
        viewModelScope.launch {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                inFlightKeys.remove(key)
            }
        }
    }

    private val analyticsComputedFlow: Flow<StatisticsAnalyticsComputed> = combine(
        statisticsRepository.observeStatisticsData(),
        settingsRepository.observeSettings(),
        selectedPeriod,
        localDateFlow,
    ) { repoSnapshot, settings, period, today ->
        val nowMs = nowMsProvider()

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

        StatisticsAnalyticsComputed(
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
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    private val progressionComputedFlow: Flow<StatisticsProgressionComputed> = combine(
        statisticsRepository.observeStatisticsData(),
        selectedExerciseName,
        analyticsComputedFlow,
    ) { repoSnapshot, requestedName, analytics ->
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

        StatisticsProgressionComputed(
            resolvedExerciseName = resolvedExerciseName,
            progression = progression,
            isBodyweightOnly = isBwOnly,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    private val historyComputedFlow: Flow<StatisticsHistoryComputed> = combine(
        statisticsRepository.observeStatisticsData(),
        historyFilterControls,
        localDateFlow,
    ) { repoSnapshot, filter, today ->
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
        StatisticsHistoryComputed(
            filter = filter,
            entries = historyEntries,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<StatisticsUiState> = combine(
        analyticsComputedFlow,
        progressionComputedFlow,
        historyComputedFlow,
        controls,
    ) { analytics, prog, hist, ctrl ->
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

        StatisticsUiState(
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
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = StatisticsUiState(),
        )

    fun onSelectSubTab(tab: StatisticsSubTab) {
        controls.update { it.copy(activeSubTab = tab) }
    }

    fun onSelectPeriod(period: StatisticsPeriod) {
        selectedPeriod.value = period
        controls.update {
            it.copy(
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
        selectedExerciseName.value = exerciseName
        controls.update {
            it.copy(
                selectedProgressMetric = null,
                selectedChartPointIndex = null,
                isExerciseSelectorSheetOpen = false,
            )
        }
    }

    fun onInspectExerciseProgression(exerciseName: String) {
        selectedExerciseName.value = exerciseName
        controls.update {
            it.copy(
                activeSubTab = StatisticsSubTab.ANALYTICS,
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
        historyFilterControls.update { it.copy(historyPeriod = period) }
    }

    fun onSelectHistoryActivityFilter(filter: HistoryActivityFilter) {
        historyFilterControls.update {
            it.copy(
                historyActivityFilter = filter,
                historySportTypeFilter = if (filter == HistoryActivityFilter.STRENGTH) null else it.historySportTypeFilter,
            )
        }
    }

    fun onSelectHistorySportType(sportType: SportType?) {
        historyFilterControls.update { cur ->
            val nextType = if (cur.historySportTypeFilter == sportType) null else sportType
            cur.copy(
                historyActivityFilter = if (nextType != null) HistoryActivityFilter.SPORT else cur.historyActivityFilter,
                historySportTypeFilter = nextType,
            )
        }
    }

    fun onSelectHistorySortOrder(order: HistorySortOrder) {
        historyFilterControls.update { it.copy(historySortOrder = order) }
    }

    fun onUpdateHistorySearch(query: String) {
        historyFilterControls.update { it.copy(historySearchQuery = query) }
    }

    fun onResetHistoryFilters() {
        historyFilterControls.value = HistoryFilterControls()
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
        launchGuarded("save_strength_${session.id}") {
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
        launchGuarded("save_sport_${session.id}") {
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
        launchGuarded("confirm_delete_${target.id}") {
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
        launchGuarded("accept_rec_${recommendation.signature}") {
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
        launchGuarded("dismiss_rec_${recommendation.signature}") {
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
