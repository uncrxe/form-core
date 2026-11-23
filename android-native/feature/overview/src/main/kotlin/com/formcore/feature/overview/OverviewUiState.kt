package com.formcore.feature.overview

import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.HeatmapDayStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.WorkoutProgram
import java.time.LocalDate

sealed interface OverviewPendingAction {
    data class OpenSportModal(val dateIso: String) : OverviewPendingAction
    data object OpenWeeklySchedule : OverviewPendingAction
    data object CreateProgram : OverviewPendingAction
    data object QuickStartWorkout : OverviewPendingAction
    data class StartPlannedWorkout(val programName: String, val dayName: String) : OverviewPendingAction
}

data class OverviewUiState(
    val year: Int = LocalDate.now().year,
    val capitalizedToday: String = "",
    val todayIso: String = "",
    val completedSessionsTotal: Int = 0,
    val formattedActiveTime: String = "0 мин",
    val streakDays: Int = 0,
    val annualCalendarData: AnnualCalendarData = AnnualCalendarData(
        year = LocalDate.now().year,
        squares = emptyList(),
        completedDaysCount = 0,
        completedWorkoutsCount = 0,
        missedCount = 0,
        totalDays = 365,
    ),
    val monthStartColumns: Map<Int, String> = emptyMap(),
    val todaySchedule: List<DayActivityItem> = emptyList(),
    val activeProgram: WorkoutProgram? = null,
    val nextWorkout: ProgramWorkoutDay? = null,
    val inspectingDay: AnnualCalendarSquare? = null,
    val pendingAction: OverviewPendingAction? = null,
    val isMotionReduced: Boolean = false,
) {
    val primaryTodayActivity: DayActivityItem?
        get() = todaySchedule.firstOrNull()

    val nextWorkoutSetsCount: Int
        get() = nextWorkout?.exercises?.sumOf { it.sets.coerceAtLeast(1) } ?: 0

    val hasAnyLoadedCalendar: Boolean
        get() = annualCalendarData.squares.any { it.status != HeatmapDayStatus.NONE }
}
