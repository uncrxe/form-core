package com.formcore.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.OverviewRepository
import com.formcore.core.data.SettingsRepository
import com.formcore.core.domain.AdaptiveLoadAnalysisInput
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private data class OverviewLocalControls(
    val inspectingDateStr: String? = null,
    val activeSheet: OverviewSheetState? = null,
    val sportSheetError: String? = null,
    val editStrengthError: String? = null,
    val statusMessage: String? = null,
)

@HiltViewModel
class OverviewViewModel @Inject constructor(
    private val overviewRepository: OverviewRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val selectedYear = MutableStateFlow(LocalDate.now().year)
    private val localControls = MutableStateFlow(OverviewLocalControls())

    init {
        viewModelScope.launch {
            overviewRepository.ensureDefaultScheduleInitialized()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<OverviewUiState> = selectedYear
        .flatMapLatest { year ->
            val today = LocalDate.now()
            combine(
                overviewRepository.observeOverview(year = year, today = today),
                settingsRepository.observeSettings(),
                localControls,
            ) { snapshot, settings, controls ->
                val todayIso = DateUtils.formatLocalIsoDate(today)
                val todayDow = DateUtils.getMondayBasedDayOfWeek(today)
                val todayActivities = snapshot.weeklySchedule
                    .firstOrNull { it.dayOfWeek == todayDow }
                    ?.activities
                    .orEmpty()
                val activeProgram = snapshot.programs.firstOrNull { it.status == ProgramStatus.ACTIVE }
                val scheduledWorkoutDayId = todayActivities
                    .firstOrNull { it.sportType == SportType.STRENGTH }
                    ?.strengthWorkoutDayId
                val nextWorkout = activeProgram?.let { program ->
                    scheduledWorkoutDayId?.let { dayId ->
                        program.workouts.firstOrNull { it.id == dayId }
                    } ?: program.workouts.firstOrNull()
                }
                val inspectingSquare = controls.inspectingDateStr?.let { targetDate ->
                    snapshot.annualCalendarData.squares.firstOrNull { it.dateStr == targetDate }
                }
                val adaptiveLoadAnalysis = AdaptiveLoadEngine.analyzeAdaptiveLoad(
                    AdaptiveLoadAnalysisInput(
                        workouts = snapshot.workoutSessions,
                        sports = snapshot.sportSessions,
                        checkins = snapshot.wellbeingCheckins,
                        programs = snapshot.programs,
                        recommendationHistory = snapshot.adaptiveHistory,
                        now = today,
                    ),
                )

                OverviewUiState(
                    year = year,
                    capitalizedToday = DateUtils.formatTodayHeaderRu(today),
                    todayIso = todayIso,
                    completedSessionsTotal = snapshot.totalActivityStats.totalSessionsCount,
                    formattedActiveTime = WorkoutDurationCalculator.formatActiveDurationRu(
                        snapshot.totalActivityStats.totalActiveMinutes,
                    ),
                    streakDays = snapshot.yearStats.streakDays,
                    annualCalendarData = snapshot.annualCalendarData,
                    monthStartColumns = CalendarCalculator.computeMonthStartColumns(year),
                    todaySchedule = todayActivities,
                    weeklySchedule = snapshot.weeklySchedule,
                    workoutSessions = snapshot.workoutSessions,
                    sportSessions = snapshot.sportSessions,
                    customExercises = snapshot.customExercises,
                    userProfile = snapshot.userProfile,
                    adaptiveLoadAnalysis = adaptiveLoadAnalysis,
                    activeProgram = activeProgram,
                    nextWorkout = nextWorkout,
                    inspectingDay = inspectingSquare,
                    activeSheet = controls.activeSheet,
                    sportSheetError = controls.sportSheetError,
                    editStrengthError = controls.editStrengthError,
                    statusMessage = controls.statusMessage,
                    isMotionReduced = settings.reducedMotion || settings.animationMode != AnimationMode.FULL,
                )
            }
        }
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
        viewModelScope.launch {
            overviewRepository.updateCompletedStrengthSession(session)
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
        viewModelScope.launch {
            overviewRepository.saveSportSession(session)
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
        viewModelScope.launch {
            overviewRepository.deleteSportSession(sessionId)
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
        viewModelScope.launch {
            overviewRepository.saveWeeklySchedule(schedule)
            localControls.update {
                it.copy(
                    activeSheet = null,
                    statusMessage = "Расписание недели обновлено.",
                )
            }
        }
    }

    fun onSetDayStatus(dateStr: String, status: CalendarDayStatus) {
        viewModelScope.launch {
            overviewRepository.setCustomDayStatus(dateStr, status)
        }
    }

    fun onDeleteStrengthSession(sessionId: String) {
        viewModelScope.launch {
            overviewRepository.deleteStrengthSession(sessionId)
            localControls.update {
                it.copy(statusMessage = "Силовая тренировка удалена из истории.")
            }
        }
    }

    fun onAcceptAdaptiveRecommendation(recommendation: AdaptiveRecommendation) {
        viewModelScope.launch {
            overviewRepository.acceptAdaptiveRecommendation(recommendation)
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
        viewModelScope.launch {
            overviewRepository.dismissAdaptiveRecommendation(recommendation)
                .onSuccess {
                    localControls.update { it.copy(statusMessage = "Рекомендация отклонена.") }
                }
        }
    }
}
