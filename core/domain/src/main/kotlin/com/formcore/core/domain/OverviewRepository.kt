package com.formcore.core.domain

import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AppSettings
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.OverviewYearStats
import com.formcore.core.model.SportSession
import com.formcore.core.model.TotalActivityStats
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class OverviewSnapshot(
    val year: Int,
    val yearStats: OverviewYearStats,
    val totalActivityStats: TotalActivityStats,
    val annualCalendarData: AnnualCalendarData,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val programs: List<WorkoutProgram>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val userProfile: UserProfile? = null,
)

interface OverviewRepository {
    fun observeOverview(year: Int, today: LocalDate = LocalDate.now()): Flow<OverviewSnapshot>
    suspend fun ensureDefaultScheduleInitialized()
    suspend fun setCustomDayStatus(dateStr: String, status: CalendarDayStatus)
    suspend fun saveSportSession(session: SportSession): Result<SportSession>
    suspend fun deleteSportSession(sessionId: String)
    suspend fun saveWeeklySchedule(schedule: List<WeeklyScheduleDay>)
    suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession>
    suspend fun deleteStrengthSession(sessionId: String)
    suspend fun acceptAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<List<String>>
    suspend fun dismissAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<Unit>
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
}
