package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class CalendarDayStatus {
    @SerialName("completed") COMPLETED,
    @SerialName("skipped") SKIPPED,
    @SerialName("none") NONE,
}

@Serializable
enum class HeatmapDayStatus {
    @SerialName("completed") COMPLETED,
    @SerialName("skipped") SKIPPED,
    @SerialName("none") NONE,
    @SerialName("future") FUTURE;

    fun toCalendarDayStatus(): CalendarDayStatus = when (this) {
        COMPLETED -> CalendarDayStatus.COMPLETED
        SKIPPED -> CalendarDayStatus.SKIPPED
        NONE, FUTURE -> CalendarDayStatus.NONE
    }
}

data class AnnualCalendarSquare(
    val dateStr: String,
    val dayOfYear: Int,
    val weekIndex: Int,
    val dayOfWeekIndex: Int, // 0 = Mon, 6 = Sun
    val status: HeatmapDayStatus,
    val isToday: Boolean,
    val completedWorkouts: List<WorkoutSession>,
)

data class AnnualCalendarData(
    val year: Int,
    val squares: List<AnnualCalendarSquare>,
    val completedDaysCount: Int,
    val completedWorkoutsCount: Int,
    val missedCount: Int,
    val totalDays: Int,
)

data class OverviewYearStats(
    val total: Int,
    val completed: Int,
    val skipped: Int,
    val streakDays: Int,
)

data class TotalActivityStats(
    val completedWorkoutsCount: Int,
    val completedSportsCount: Int,
    val totalSessionsCount: Int,
    val totalActiveMinutes: Int,
    val totalLoadScore: Int,
    val sportCounts: Map<SportType, Int>,
)
