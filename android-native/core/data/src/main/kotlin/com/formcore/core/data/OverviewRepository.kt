package com.formcore.core.data

import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.CustomActivityDayEntity
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.FormPreferencesDataStore
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.DateUtils
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AppSettings
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.OverviewYearStats
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.TotalActivityStats
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.util.UUID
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
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
)

interface OverviewRepository {
    fun observeOverview(year: Int, today: LocalDate = LocalDate.now()): Flow<OverviewSnapshot>
    suspend fun ensureDefaultScheduleInitialized()
    suspend fun setCustomDayStatus(dateStr: String, status: CalendarDayStatus)
    suspend fun saveSportSession(session: SportSession): Result<SportSession>
    suspend fun deleteSportSession(sessionId: String)
    suspend fun saveWeeklySchedule(schedule: List<WeeklyScheduleDay>)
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

private data class OverviewCoreBundle(
    val workouts: List<WorkoutSession>,
    val sports: List<SportSession>,
    val programs: List<WorkoutProgram>,
    val schedule: List<WeeklyScheduleDay>,
    val rawSkipMap: Map<String, CalendarDayStatus>,
)

@Singleton
class DefaultOverviewRepository @Inject constructor(
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val workoutProgramDao: WorkoutProgramDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val activityDayDao: ActivityDayDao,
    private val profileDetailsDao: ProfileDetailsDao,
) : OverviewRepository {

    override fun observeOverview(year: Int, today: LocalDate): Flow<OverviewSnapshot> {
        val coreBundleFlow = combine(
            workoutSessionDao.observeAllSessions(),
            sportSessionDao.observeAllSportSessions(),
            workoutProgramDao.observeProgramsWithDays(),
            weeklyScheduleDao.observeWeeklySchedule(),
            activityDayDao.observeCustomActivityDays(),
        ) { sessionEntities, sportEntities, programWithDaysList, scheduleEntities, customDays ->
            OverviewCoreBundle(
                workouts = sessionEntities.map { it.toDomain() },
                sports = sportEntities.map { it.toDomain() },
                programs = programWithDaysList.map { it.toDomain() },
                schedule = if (scheduleEntities.isEmpty()) {
                    DEFAULT_WEEKLY_SCHEDULE
                } else {
                    scheduleEntities.map { it.toDomain() }
                },
                rawSkipMap = customDays.associate { it.dateStr to it.status },
            )
        }

        return combine(
            coreBundleFlow,
            profileDetailsDao.observeWellbeingCheckins(),
            profileDetailsDao.observeAdaptiveHistory(),
        ) { core, checkinEntities, historyEntities ->
            val yearStats = CalendarCalculator.calculateYearStats(
                year = year,
                workoutSessions = core.workouts,
                sportSessions = core.sports,
                weeklySchedule = core.schedule,
                rawSkipMap = core.rawSkipMap,
                today = today,
            )
            val totalActivityStats = CalendarCalculator.calculateTotalActivityStats(
                workoutSessions = core.workouts,
                sportSessions = core.sports,
            )
            val annualCalendarData = CalendarCalculator.buildAnnualCalendarData(
                year = year,
                workoutSessions = core.workouts,
                sportSessions = core.sports,
                weeklySchedule = core.schedule,
                rawActivityMap = core.rawSkipMap,
                today = today,
            )

            OverviewSnapshot(
                year = year,
                yearStats = yearStats,
                totalActivityStats = totalActivityStats,
                annualCalendarData = annualCalendarData,
                weeklySchedule = core.schedule,
                programs = core.programs,
                workoutSessions = core.workouts,
                sportSessions = core.sports,
                wellbeingCheckins = checkinEntities.map { it.toDomain() },
                adaptiveHistory = historyEntities.map { it.toDomain() },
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

    override suspend fun saveSportSession(session: SportSession): Result<SportSession> {
        val trimmedTitle = session.title.trim()
        if (trimmedTitle.isEmpty()) {
            return Result.failure(IllegalArgumentException("Укажите название активности."))
        }
        if (!DateUtils.isValidIsoDateString(session.date)) {
            return Result.failure(IllegalArgumentException("Укажите корректную дату (ГГГГ-ММ-ДД)."))
        }
        val duration = session.plannedDurationMinutes
        val loadResult = CoreMath.calculateSportLoad(
            durationMinutes = duration,
            rpe = session.rpe,
            legacyIntensity = session.intensity,
        )
        if (!loadResult.isValid) {
            return Result.failure(
                IllegalArgumentException(loadResult.error ?: "Проверьте корректность длительности и RPE (1–10)."),
            )
        }

        val nowMs = System.currentTimeMillis()
        val normalized = session.copy(
            id = session.id.ifBlank { "sport_${nowMs}_${UUID.randomUUID().toString().take(4)}" },
            title = trimmedTitle,
            plannedDurationMinutes = duration,
            actualDurationMinutes = if (session.status == SportSessionStatus.COMPLETED) {
                session.actualDurationMinutes ?: duration
            } else {
                null
            },
            rpe = loadResult.usedRpe ?: session.rpe,
            loadScore = loadResult.loadUnits,
            notes = session.notes?.trim()?.takeIf { it.isNotEmpty() },
            completedAt = if (session.status == SportSessionStatus.COMPLETED) {
                session.completedAt ?: nowMs
            } else {
                null
            },
        )
        sportSessionDao.upsertSportSession(normalized.toEntity())
        return Result.success(normalized)
    }

    override suspend fun deleteSportSession(sessionId: String) {
        sportSessionDao.deleteSportSession(sessionId)
    }

    override suspend fun saveWeeklySchedule(schedule: List<WeeklyScheduleDay>) {
        weeklyScheduleDao.upsertSchedule(schedule.map { it.toEntity() })
    }

    override suspend fun deleteStrengthSession(sessionId: String) {
        val existing = workoutSessionDao.getSessionById(sessionId) ?: return
        if (existing.status != WorkoutSessionStatus.IN_PROGRESS) {
            workoutSessionDao.deleteSession(sessionId)
        }
    }

    override suspend fun acceptAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate,
        nowMs: Long,
    ): Result<List<String>> = runCatching {
        val existingPwds = workoutProgramDao.getProgramsWithDaysSnapshot()
        val currentPrograms = existingPwds.map { it.toDomain() }
        val sortOrderById = existingPwds.associate { it.program.id to it.program.sortOrder }

        val applied = AdaptiveLoadEngine.applyRecommendationDiffsToPrograms(currentPrograms, recommendation)
        currentPrograms.zip(applied.updatedPrograms).forEach { (orig, updated) ->
            if (orig != updated) {
                val (progEntity, dayEntities) = updated.toEntity(sortOrder = sortOrderById[updated.id] ?: 0)
                workoutProgramDao.saveProgramWithDays(progEntity, dayEntities)
            }
        }

        val entry = AdaptiveLoadEngine.buildRecommendationHistoryEntry(
            recommendation = recommendation,
            status = AdaptiveRecommendationDecisionStatus.ACCEPTED,
            appliedDetails = applied.appliedChangesSummary.takeIf { it.isNotEmpty() }?.joinToString("; "),
            now = now,
            nowMs = nowMs,
        )
        profileDetailsDao.upsertAdaptiveHistory(entry.toEntity())
        applied.appliedChangesSummary
    }

    override suspend fun dismissAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate,
        nowMs: Long,
    ): Result<Unit> = runCatching {
        val entry = AdaptiveLoadEngine.buildRecommendationHistoryEntry(
            recommendation = recommendation,
            status = AdaptiveRecommendationDecisionStatus.DISMISSED,
            appliedDetails = null,
            now = now,
            nowMs = nowMs,
        )
        profileDetailsDao.upsertAdaptiveHistory(entry.toEntity())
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
