package com.formcore.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.OverviewRepository
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.SportSession
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Collections
import javax.inject.Inject

@HiltViewModel
class OverviewViewModel private constructor(
    private val useCases: OverviewUseCases,
    private val computeDispatcher: CoroutineDispatcher,
    private val nowProvider: () -> Long,
) : ViewModel() {

    @Inject
    constructor(
        useCases: OverviewUseCases,
    ) : this(
        useCases = useCases,
        computeDispatcher = Dispatchers.Default,
        nowProvider = { System.currentTimeMillis() },
    )

    internal constructor(
        overviewRepository: OverviewRepository,
        settingsRepository: SettingsRepository,
        computeDispatcher: CoroutineDispatcher,
        nowProvider: () -> Long = { System.currentTimeMillis() },
    ) : this(
        useCases = OverviewUseCases(overviewRepository, settingsRepository),
        computeDispatcher = computeDispatcher,
        nowProvider = nowProvider,
    )

    private val localDateFlow: Flow<LocalDate> = flow {
        while (true) {
            emit(LocalDate.now())
            val waitMs = DateUtils.millisUntilNextLocalMidnight(nowProvider()).coerceAtLeast(1_000L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    private val localControls = MutableStateFlow(OverviewLocalControls())
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    init {
        viewModelScope.launch {
            useCases.ensureDefaultScheduleInitialized()
        }
    }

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

    @OptIn(ExperimentalCoroutinesApi::class)
    private val domainComputedFlow: Flow<OverviewDomainComputed> = localDateFlow
        .flatMapLatest { today ->
            val year = today.year
            val monthCols = CalendarCalculator.computeMonthStartColumns(year)
            combine(
                useCases.observeOverview(year = year, today = today),
                useCases.observeSettings(),
            ) { snapshot, settings ->
                useCases.computeDomainState(
                    snapshot = snapshot,
                    settings = settings,
                    year = year,
                    today = today,
                    monthCols = monthCols,
                )
            }
        }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<OverviewUiState> = combine(
        domainComputedFlow,
        localControls,
    ) { domain, controls ->
        useCases.assembleUiState(domain, controls)
    }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = OverviewUiState(
                capitalizedToday = DateUtils.formatTodayHeaderRu(LocalDate.now()),
                todayIso = DateUtils.formatLocalIsoDate(LocalDate.now()),
                annualCalendarData = CalendarCalculator.buildAnnualCalendarData(
                    year = LocalDate.now().year,
                    workoutSessions = emptyList(),
                ),
                monthStartColumns = CalendarCalculator.computeMonthStartColumns(LocalDate.now().year),
            ),
        )

    fun onDayTapped(square: AnnualCalendarSquare) {
        localControls.update { it.copy(inspectingDateStr = square.dateStr) }
    }

    fun onDismissInspector() {
        localControls.update { it.copy(inspectingDateStr = null) }
    }

    fun onOpenSportSheet(dateIso: String, editing: SportSession? = null) {
        localControls.update {
            it.copy(
                activeSheet = OverviewSheetState.SportSessionSheet(
                    defaultDateIso = dateIso.ifBlank { uiState.value.todayIso },
                    editingSession = editing,
                ),
                sportSheetError = null,
            )
        }
    }

    fun onOpenWeeklyScheduleSheet() {
        localControls.update {
            it.copy(
                activeSheet = OverviewSheetState.WeeklyScheduleSheet,
                sportSheetError = null,
            )
        }
    }

    fun onOpenDayDetailsSheet(dateIso: String) {
        localControls.update {
            it.copy(
                activeSheet = OverviewSheetState.DayDetailsSheet(dateIso = dateIso),
                sportSheetError = null,
            )
        }
    }

    fun onDismissSheet() {
        localControls.update {
            it.copy(
                activeSheet = null,
                sportSheetError = null,
                editStrengthError = null,
            )
        }
    }

    fun onOpenEditStrengthSession(session: WorkoutSession) {
        if (session.status != WorkoutSessionStatus.COMPLETED) {
            val msg = "Редактировать можно только завершённые тренировки."
            localControls.update {
                it.copy(
                    statusMessage = msg,
                    editStrengthError = msg,
                )
            }
            return
        }
        localControls.update {
            it.copy(
                activeSheet = OverviewSheetState.EditStrengthSessionSheet(session = session),
                sportSheetError = null,
                editStrengthError = null,
            )
        }
    }

    fun onSaveEditedStrengthSession(session: WorkoutSession) {
        launchGuarded("save_strength_${session.id}") {
            useCases.updateCompletedStrengthSession(session)
                .onSuccess { updated ->
                    localControls.update {
                        it.copy(
                            activeSheet = null,
                            editStrengthError = null,
                            statusMessage = "Тренировка «${updated.name}» обновлена.",
                        )
                    }
                }
                .onFailure { err ->
                    localControls.update {
                        it.copy(
                            editStrengthError = err.message ?: "Не удалось сохранить изменения тренировки.",
                        )
                    }
                }
        }
    }

    fun onDismissStatusMessage() {
        localControls.update { it.copy(statusMessage = null) }
    }

    fun onSaveSportSession(session: SportSession) {
        launchGuarded("save_sport") {
            useCases.saveSportSession(session)
                .onSuccess { saved ->
                    localControls.update {
                        it.copy(
                            activeSheet = null,
                            sportSheetError = null,
                            statusMessage = "Занятие «${saved.title}» сохранено в календарь.",
                        )
                    }
                }
                .onFailure { err ->
                    localControls.update {
                        it.copy(
                            sportSheetError = err.message ?: "Не удалось сохранить спортивную сессию.",
                        )
                    }
                }
        }
    }

    fun onDeleteSportSession(sessionId: String) {
        launchGuarded("del_sport_$sessionId") {
            useCases.deleteSportSession(sessionId)
            localControls.update {
                val nextSheet = if (it.activeSheet is OverviewSheetState.SportSessionSheet) null else it.activeSheet
                it.copy(
                    activeSheet = nextSheet,
                    sportSheetError = null,
                    statusMessage = "Спортивное занятие удалено.",
                )
            }
        }
    }

    fun onSaveWeeklySchedule(schedule: List<WeeklyScheduleDay>) {
        launchGuarded("save_schedule") {
            useCases.saveWeeklySchedule(schedule)
            localControls.update {
                it.copy(
                    activeSheet = null,
                    statusMessage = "Расписание недели обновлено.",
                )
            }
        }
    }

    fun onSetDayStatus(dateStr: String, status: CalendarDayStatus) {
        launchGuarded("day_status_$dateStr") {
            useCases.setCustomDayStatus(dateStr, status)
        }
    }

    fun onDeleteStrengthSession(sessionId: String) {
        launchGuarded("del_strength_$sessionId") {
            useCases.deleteStrengthSession(sessionId)
            localControls.update {
                it.copy(statusMessage = "Силовая тренировка удалена из истории.")
            }
        }
    }

    fun onAcceptAdaptiveRecommendation(recommendation: AdaptiveRecommendation) {
        launchGuarded("accept_rec_${recommendation.signature}") {
            useCases.acceptAdaptiveRecommendation(recommendation)
                .onSuccess { changes ->
                    val summary = if (changes.isNotEmpty()) {
                        "Веса в программе скорректированы (${changes.size} изм.)."
                    } else {
                        "Рекомендация учтена и добавлена в историю."
                    }
                    localControls.update { it.copy(statusMessage = summary) }
                }
                .onFailure { err ->
                    localControls.update {
                        it.copy(statusMessage = err.message ?: "Не удалось применить рекомендацию.")
                    }
                }
        }
    }

    fun onDismissAdaptiveRecommendation(recommendation: AdaptiveRecommendation) {
        launchGuarded("dismiss_rec_${recommendation.signature}") {
            useCases.dismissAdaptiveRecommendation(recommendation)
                .onSuccess {
                    localControls.update { it.copy(statusMessage = "Рекомендация отклонена.") }
                }
        }
    }
}
