package com.formcore.feature.overview

import androidx.compose.runtime.Immutable
import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.HeatmapDayStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import java.time.LocalDate

@Immutable
sealed interface OverviewSheetState {
    data class SportSessionSheet(
        val defaultDateIso: String,
        val editingSession: SportSession? = null,
    ) : OverviewSheetState

    data object WeeklyScheduleSheet : OverviewSheetState

    data class DayDetailsSheet(
        val dateIso: String,
    ) : OverviewSheetState

    data class EditStrengthSessionSheet(
        val session: WorkoutSession,
    ) : OverviewSheetState
}

@Immutable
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
    val weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val userProfile: UserProfile? = null,
    val adaptiveLoadAnalysis: AdaptiveLoadAnalysis? = null,
    val activeProgram: WorkoutProgram? = null,
    val nextWorkout: ProgramWorkoutDay? = null,
    val inspectingDay: AnnualCalendarSquare? = null,
    val activeSheet: OverviewSheetState? = null,
    val sportSheetError: String? = null,
    val editStrengthError: String? = null,
    val statusMessage: String? = null,
    val isMotionReduced: Boolean = false,
) {
    val primaryTodayActivity: DayActivityItem?
        get() = todaySchedule.firstOrNull()

    val nextWorkoutSetsCount: Int
        get() = nextWorkout?.exercises?.sumOf { it.sets.coerceAtLeast(1) } ?: 0

    val hasAnyLoadedCalendar: Boolean
        get() = annualCalendarData.squares.any { it.status != HeatmapDayStatus.NONE }

    fun statusForDate(dateIso: String): CalendarDayStatus =
        annualCalendarData.squares
            .firstOrNull { it.dateStr == dateIso }
            ?.status
            ?.toCalendarDayStatus()
            ?: CalendarDayStatus.NONE
}
