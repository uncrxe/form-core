package com.formcore.feature.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.StatisticsRepository
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportType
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

@HiltViewModel
class StatisticsViewModel private constructor(
    private val useCases: StatisticsUseCases,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        useCases: StatisticsUseCases,
    ) : this(
        useCases = useCases,
        computeDispatcher = Dispatchers.Default,
    )

    internal constructor(
        statisticsRepository: StatisticsRepository,
        settingsRepository: SettingsRepository,
        computeDispatcher: CoroutineDispatcher,
    ) : this(
        useCases = StatisticsUseCases(statisticsRepository, settingsRepository),
        computeDispatcher = computeDispatcher,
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
        useCases.observeStatisticsData(),
        useCases.observeSettings(),
        selectedPeriod,
        localDateFlow,
    ) { repoSnapshot, settings, period, today ->
        useCases.computeAnalytics(
            repoSnapshot = repoSnapshot,
            settings = settings,
            period = period,
            today = today,
            nowMs = nowMsProvider(),
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    private val progressionComputedFlow: Flow<StatisticsProgressionComputed> = combine(
        useCases.observeStatisticsData(),
        selectedExerciseName,
        analyticsComputedFlow,
    ) { repoSnapshot, requestedName, analytics ->
        useCases.computeProgression(
            repoSnapshot = repoSnapshot,
            requestedName = requestedName,
            analytics = analytics,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    private val historyComputedFlow: Flow<StatisticsHistoryComputed> = combine(
        useCases.observeStatisticsData(),
        historyFilterControls,
        localDateFlow,
    ) { repoSnapshot, filter, today ->
        useCases.computeHistory(
            repoSnapshot = repoSnapshot,
            filter = filter,
            today = today,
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
        useCases.assembleUiState(analytics, prog, hist, ctrl)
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
            useCases.updateCompletedStrengthSession(session)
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
            useCases.saveSportSession(session)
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
            useCases.deleteHistoryEntry(target)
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
            useCases.acceptAdaptiveRecommendation(
                recommendation = recommendation,
                today = today,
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
            useCases.dismissAdaptiveRecommendation(
                recommendation = recommendation,
                today = today,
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
