package com.formcore.feature.overview

import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.domain.AdaptiveLoadAnalysisInput
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.OverviewRepository
import com.formcore.core.domain.OverviewSnapshot
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.AppSettings
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

internal data class OverviewLocalControls(
    val inspectingDateStr: String? = null,
    val activeSheet: OverviewSheetState? = null,
    val sportSheetError: String? = null,
    val editStrengthError: String? = null,
    val statusMessage: String? = null,
)

internal data class OverviewDomainComputed(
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
    val customExercises: List<ExerciseLibraryItem>,
    val userProfile: UserProfile?,
    val adaptiveLoadAnalysis: AdaptiveLoadAnalysis?,
    val activeProgram: WorkoutProgram?,
    val nextWorkout: ProgramWorkoutDay?,
    val isMotionReduced: Boolean,
)

class OverviewUseCases @Inject constructor(
    private val overviewRepository: OverviewRepository,
    private val settingsRepository: SettingsRepository,
) {
    fun observeOverview(year: Int, today: LocalDate): Flow<OverviewSnapshot> =
        overviewRepository.observeOverview(year = year, today = today)

    fun observeSettings(): Flow<AppSettings> = settingsRepository.observeSettings()

    suspend fun ensureDefaultScheduleInitialized() {
        overviewRepository.ensureDefaultScheduleInitialized()
    }

    internal fun computeDomainState(
        snapshot: OverviewSnapshot,
        settings: AppSettings,
        year: Int,
        today: LocalDate,
        monthCols: Map<Int, String>,
    ): OverviewDomainComputed {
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
        return OverviewDomainComputed(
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

    internal fun assembleUiState(
        domain: OverviewDomainComputed,
        controls: OverviewLocalControls,
    ): OverviewUiState {
        val inspectingSquare = controls.inspectingDateStr?.let { domain.squareByDateStr[it] }
        return OverviewUiState(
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

    suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession> =
        overviewRepository.updateCompletedStrengthSession(session)

    suspend fun saveSportSession(session: SportSession): Result<SportSession> =
        overviewRepository.saveSportSession(session)

    suspend fun deleteSportSession(sessionId: String) {
        overviewRepository.deleteSportSession(sessionId)
    }

    suspend fun saveWeeklySchedule(schedule: List<WeeklyScheduleDay>) {
        overviewRepository.saveWeeklySchedule(schedule)
    }

    suspend fun setCustomDayStatus(dateStr: String, status: CalendarDayStatus) {
        overviewRepository.setCustomDayStatus(dateStr, status)
    }

    suspend fun deleteStrengthSession(sessionId: String) {
        overviewRepository.deleteStrengthSession(sessionId)
    }

    suspend fun acceptAdaptiveRecommendation(recommendation: AdaptiveRecommendation): Result<List<String>> =
        overviewRepository.acceptAdaptiveRecommendation(recommendation)

    suspend fun dismissAdaptiveRecommendation(recommendation: AdaptiveRecommendation): Result<Unit> =
        overviewRepository.dismissAdaptiveRecommendation(recommendation)
}
