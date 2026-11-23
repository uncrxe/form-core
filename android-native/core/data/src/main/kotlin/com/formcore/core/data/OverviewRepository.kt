package com.formcore.core.data

import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.CustomActivityDayEntity
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.FormPreferencesDataStore
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AppSettings
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.OverviewYearStats
import com.formcore.core.model.SportSession
import com.formcore.core.model.TotalActivityStats
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class OverviewSnapshot(
    val year: Int,
    val yearStats: OverviewYearStats,
    val totalActivityStats: TotalActivityStats,
    val annualCalendarData: AnnualCalendarData,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val programs: List<WorkoutProgram>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
)

interface OverviewRepository {
    fun observeOverview(year: Int, today: LocalDate = LocalDate.now()): Flow<OverviewSnapshot>
    suspend fun ensureDefaultScheduleInitialized()
    suspend fun setCustomDayStatus(dateStr: String, status: CalendarDayStatus)
}

interface SettingsRepository {
    fun observeSettings(): Flow<AppSettings>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
}

@Singleton
class DefaultOverviewRepository @Inject constructor(
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val workoutProgramDao: WorkoutProgramDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val activityDayDao: ActivityDayDao,
) : OverviewRepository {

    override fun observeOverview(year: Int, today: LocalDate): Flow<OverviewSnapshot> {
        return combine(
            workoutSessionDao.observeAllSessions(),
            sportSessionDao.observeAllSportSessions(),
            workoutProgramDao.observeProgramsWithDays(),
            weeklyScheduleDao.observeWeeklySchedule(),
            activityDayDao.observeCustomActivityDays(),
        ) { sessionEntities, sportEntities, programWithDaysList, scheduleEntities, customDays ->
            val workouts = sessionEntities.map { it.toDomain() }
            val sports = sportEntities.map { it.toDomain() }
            val programs = programWithDaysList.map { it.toDomain() }
            val schedule = if (scheduleEntities.isEmpty()) {
                DEFAULT_WEEKLY_SCHEDULE
            } else {
                scheduleEntities.map { it.toDomain() }
            }
            val rawSkipMap = customDays.associate { it.dateStr to it.status }

            val yearStats = CalendarCalculator.calculateYearStats(
                year = year,
                workoutSessions = workouts,
                sportSessions = sports,
                weeklySchedule = schedule,
                rawSkipMap = rawSkipMap,
                today = today,
            )
            val totalActivityStats = CalendarCalculator.calculateTotalActivityStats(
                workoutSessions = workouts,
                sportSessions = sports,
            )
            val annualCalendarData = CalendarCalculator.buildAnnualCalendarData(
                year = year,
                workoutSessions = workouts,
                sportSessions = sports,
                weeklySchedule = schedule,
                rawActivityMap = rawSkipMap,
                today = today,
            )

            OverviewSnapshot(
                year = year,
                yearStats = yearStats,
                totalActivityStats = totalActivityStats,
                annualCalendarData = annualCalendarData,
                weeklySchedule = schedule,
                programs = programs,
                workoutSessions = workouts,
                sportSessions = sports,
            )
        }
    }

    override suspend fun ensureDefaultScheduleInitialized() {
        if (weeklyScheduleDao.countDays() == 0) {
            weeklyScheduleDao.upsertSchedule(DEFAULT_WEEKLY_SCHEDULE.map { it.toEntity() })
        }
    }

    override suspend fun setCustomDayStatus(dateStr: String, status: CalendarDayStatus) {
        if (status == CalendarDayStatus.NONE) {
            activityDayDao.deleteDay(dateStr)
        } else {
            activityDayDao.upsertDay(CustomActivityDayEntity(dateStr = dateStr, status = status))
        }
    }
}

@Singleton
class DefaultSettingsRepository @Inject constructor(
    private val preferencesDataStore: FormPreferencesDataStore,
) : SettingsRepository {
    override fun observeSettings(): Flow<AppSettings> = preferencesDataStore.settingsFlow

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        preferencesDataStore.updateSettings(transform)
    }
}
