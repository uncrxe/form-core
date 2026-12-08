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
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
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

private data class OverviewLocalControls(
    val inspectingDateStr: String? = null,
    val activeSheet: OverviewSheetState? = null,
    val sportSheetError: String? = null,
    val editStrengthError: String? = null,
    val statusMessage: String? = null,
)

private data class OverviewDomainComputed(
    val year: Int,
    val today: LocalDate,
    val todayIso: String,
    val capitalizedToday: String,
    val completedSessionsTotal: Int,
    val formattedActiveTime: String,
    val streakDays: Int,
    val annualCalendarData: AnnualCalendarData,
    val squareByDateStr: Map<String, AnnualCalendarSquare>,
    val monthStartColumns: Map<Int, String>,
    val todaySchedule: List<DayActivityItem>,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val customExercises: List<com.formcore.core.model.ExerciseLibraryItem>,
    val userProfile: com.formcore.core.model.UserProfile?,
    val adaptiveLoadAnalysis: com.formcore.core.domain.AdaptiveLoadAnalysis?,
    val activeProgram: WorkoutProgram?,
    val nextWorkout: ProgramWorkoutDay?,
    val isMotionReduced: Boolean,
)

@HiltViewModel
class OverviewViewModel internal constructor(
    private val overviewRepository: OverviewRepository,
    settingsRepository: SettingsRepository,
    private val computeDispatcher: CoroutineDispatcher,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    @Inject
    constructor(
        overviewRepository: OverviewRepository,
        settingsRepository: SettingsRepository,
    ) : this(
        overviewRepository = overviewRepository,
        settingsRepository = settingsRepository,
        computeDispatcher = Dispatchers.Default,
        nowProvider = { System.currentTimeMillis() },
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
            overviewRepository.ensureDefaultScheduleInitialized()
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
                overviewRepository.observeOverview(year = year, today = today),
                settingsRepository.observeSettings(),
            ) { snapshot, settings ->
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
                OverviewDomainComputed(
                    year = year,
                    today = today,
                    todayIso = todayIso,
                    capitalizedToday = DateUtils.formatTodayHeaderRu(today),
                    completedSessionsTotal = snapshot.totalActivityStats.totalSessionsCount,
                    formattedActiveTime = WorkoutDurationCalculator.formatActiveDurationRu(
                        snapshot.totalActivityStats.totalActiveMinutes,
                    ),
                    streakDays = snapshot.yearStats.streakDays,
                    annualCalendarData = snapshot.annualCalendarData,
                    squareByDateStr = snapshot.annualCalendarData.squares.associateBy { it.dateStr },
                    monthStartColumns = monthCols,
                    todaySchedule = todayActivities,
                    weeklySchedule = snapshot.weeklySchedule,
                    workoutSessions = snapshot.workoutSessions,
                    sportSessions = snapshot.sportSessions,
                    customExercises = snapshot.customExercises,
                    userProfile = snapshot.userProfile,
                    adaptiveLoadAnalysis = adaptiveLoadAnalysis,
                    activeProgram = activeProgram,
                    nextWorkout = nextWorkout,
                    isMotionReduced = settings.reducedMotion || settings.animationMode != AnimationMode.FULL,
                )
            }
        }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<OverviewUiState> = combine(
        domainComputedFlow,
        localControls,
    ) { domain, controls ->
        val inspectingSquare = controls.inspectingDateStr?.let { domain.squareByDateStr[it] }
        OverviewUiState(
            year = domain.year,
            capitalizedToday = domain.capitalizedToday,
            todayIso = domain.todayIso,
            completedSessionsTotal = domain.completedSessionsTotal,
            formattedActiveTime = domain.formattedActiveTime,
            streakDays = domain.streakDays,
            annualCalendarData = domain.annualCalendarData,
            monthStartColumns = domain.monthStartColumns,
            todaySchedule = domain.todaySchedule,
            weeklySchedule = domain.weeklySchedule,
            workoutSessions = domain.workoutSessions,
            sportSessions = domain.sportSessions,
            customExercises = domain.customExercises,
            userProfile = domain.userProfile,
            adaptiveLoadAnalysis = domain.adaptiveLoadAnalysis,
            activeProgram = domain.activeProgram,
            nextWorkout = domain.nextWorkout,
            inspectingDay = inspectingSquare,
            activeSheet = controls.activeSheet,
            sportSheetError = controls.sportSheetError,
            editStrengthError = controls.editStrengthError,
            statusMessage = controls.statusMessage,
            isMotionReduced = domain.isMotionReduced,
        )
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
        launchGuarded("save_sport") {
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
        launchGuarded("del_sport_$sessionId") {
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
        launchGuarded("save_schedule") {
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
        launchGuarded("day_status_$dateStr") {
            overviewRepository.setCustomDayStatus(dateStr, status)
        }
    }

    fun onDeleteStrengthSession(sessionId: String) {
        launchGuarded("del_strength_$sessionId") {
            overviewRepository.deleteStrengthSession(sessionId)
            localControls.update {
                it.copy(statusMessage = "Силовая тренировка удалена из истории.")
            }
        }
    }

    fun onAcceptAdaptiveRecommendation(recommendation: AdaptiveRecommendation) {
        launchGuarded("accept_rec_${recommendation.signature}") {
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
        launchGuarded("dismiss_rec_${recommendation.signature}") {
            overviewRepository.dismissAdaptiveRecommendation(recommendation)
                .onSuccess {
                    localControls.update { it.copy(statusMessage = "Рекомендация отклонена.") }
                }
        }
    }
}
