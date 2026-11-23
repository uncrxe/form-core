package com.formcore.feature.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.OverviewRepository
import com.formcore.core.data.SettingsRepository
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AnnualCalendarSquare
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

@HiltViewModel
class OverviewViewModel @Inject constructor(
    private val overviewRepository: OverviewRepository,
    settingsRepository: SettingsRepository,
) : ViewModel() {

    private val selectedYear = MutableStateFlow(LocalDate.now().year)
    private val inspectingDateStr = MutableStateFlow<String?>(null)
    private val pendingAction = MutableStateFlow<OverviewPendingAction?>(null)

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
                inspectingDateStr,
                pendingAction,
            ) { snapshot, settings, selectedDate, modalAction ->
                val todayIso = DateUtils.formatLocalIsoDate(today)
                val todayDow = DateUtils.getMondayBasedDayOfWeek(today)
                val todayActivities = snapshot.weeklySchedule.getOrNull(todayDow)?.activities.orEmpty()
                val activeProgram = snapshot.programs.firstOrNull()
                val nextWorkout = activeProgram?.workouts?.firstOrNull()
                val inspectingSquare = selectedDate?.let { targetDate ->
                    snapshot.annualCalendarData.squares.firstOrNull { it.dateStr == targetDate }
                }

                OverviewUiState(
                    year = year,
                    capitalizedToday = DateUtils.formatTodayHeaderRu(today),
                    todayIso = todayIso,
                    completedSessionsTotal = snapshot.totalActivityStats.totalSessionsCount,
                    formattedActiveTime = WorkoutDurationCalculator.formatActiveDurationRu(
                        snapshot.totalActivityStats.totalActiveMinutes
                    ),
                    streakDays = snapshot.yearStats.streakDays,
                    annualCalendarData = snapshot.annualCalendarData,
                    monthStartColumns = CalendarCalculator.computeMonthStartColumns(year),
                    todaySchedule = todayActivities,
                    activeProgram = activeProgram,
                    nextWorkout = nextWorkout,
                    inspectingDay = inspectingSquare,
                    pendingAction = modalAction,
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
        inspectingDateStr.value = square.dateStr
    }

    fun onDismissInspector() {
        inspectingDateStr.value = null
    }

    fun onRequestAction(action: OverviewPendingAction) {
        pendingAction.value = action
    }

    fun onDismissActionSheet() {
        pendingAction.value = null
    }
}
