package com.formcore.core.data

import com.formcore.core.database.DatabaseTransactionRunner
import com.formcore.core.database.NoOpDatabaseTransactionRunner
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.EditWorkoutSessionDraft
import com.formcore.core.domain.EditWorkoutSessionEngine
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import java.time.LocalDate
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class StatisticsSnapshot(
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val userProfile: UserProfile? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val programs: List<WorkoutProgram> = emptyList(),
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
)

interface StatisticsRepository {
    fun observeStatisticsData(): Flow<StatisticsSnapshot>
    suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession>
    suspend fun saveSportSession(session: SportSession): Result<SportSession>
    suspend fun deleteStrengthSession(sessionId: String)
    suspend fun deleteSportSession(sessionId: String)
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

private data class StatisticsSessionsBundle(
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val userProfile: UserProfile?,
    val customExercises: List<ExerciseLibraryItem>,
)

private data class StatisticsContextBundle(
    val programs: List<WorkoutProgram>,
    val wellbeingCheckins: List<WellbeingCheckin>,
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry>,
)

@Singleton
class DefaultStatisticsRepository @Inject constructor(
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val userProfileDao: UserProfileDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val workoutProgramDao: WorkoutProgramDao,
    private val profileDetailsDao: ProfileDetailsDao,
    private val reminderCoordinator: ReminderCoordinator = NoOpReminderCoordinator,
    private val transactionRunner: DatabaseTransactionRunner = NoOpDatabaseTransactionRunner,
) : StatisticsRepository {

    override fun observeStatisticsData(): Flow<StatisticsSnapshot> {
        val sessionsBundleFlow = combine(
            workoutSessionDao.observeCompletedSessions(),
            sportSessionDao.observeAllSportSessions(),
            userProfileDao.observeProfile(),
            exerciseCatalogDao.observeCustomExercises(),
        ) { sessions, sports, profile, customExercises ->
            StatisticsSessionsBundle(
                workoutSessions = sessions.map { it.toDomain() },
                sportSessions = sports.map { it.toDomain() },
                userProfile = profile?.toDomain(),
                customExercises = customExercises.map { it.toDomain() },
            )
        }

        val contextBundleFlow = combine(
            workoutProgramDao.observeProgramsWithDays(),
            profileDetailsDao.observeWellbeingCheckins(),
            profileDetailsDao.observeAdaptiveHistory(),
        ) { programs, checkins, history ->
            StatisticsContextBundle(
                programs = programs.map { it.toDomain() },
                wellbeingCheckins = checkins.map { it.toDomain() },
                adaptiveHistory = history.map { it.toDomain() },
            )
        }

        return combine(sessionsBundleFlow, contextBundleFlow) { sessions, context ->
            StatisticsSnapshot(
                workoutSessions = sessions.workoutSessions,
                sportSessions = sessions.sportSessions,
                userProfile = sessions.userProfile,
                customExercises = sessions.customExercises,
                programs = context.programs,
                wellbeingCheckins = context.wellbeingCheckins,
                adaptiveHistory = context.adaptiveHistory,
            )
        }
    }

    override suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession> {
        val existingEntity = workoutSessionDao.getSessionById(session.id)
            ?: return Result.failure(IllegalStateException("Запись тренировки не найдена."))
        if (existingEntity.status != WorkoutSessionStatus.COMPLETED) {
            return Result.failure(
                IllegalStateException("Редактирование доступно только для завершённых тренировок."),
            )
        }

        val existing = existingEntity.toDomain()
        val historicalSessions = workoutSessionDao.getCompletedSessionsSnapshot().map { it.toDomain() }
        val userBodyWeightKg = userProfileDao.observeProfile().firstOrNull()?.toDomain()?.weightKg
        val customExercises = exerciseCatalogDao.observeCustomExercises()
            .firstOrNull()
            ?.map { it.toDomain() }
            .orEmpty()

        val origDurationMin = existing.durationMinutes.takeIf { it > 0 }
            ?: existing.durationSeconds?.takeIf { it > 0 }?.let { kotlin.math.max(1, (it / 60.0).toInt()) }
            ?: 45
        val draft = EditWorkoutSessionDraft(
            sessionId = existing.id,
            originalDurationMinutes = origDurationMin,
            name = session.name,
            date = session.date,
            durationMinutes = session.durationMinutes,
            notes = session.notes.orEmpty(),
            exercises = session.exercises,
            resolvedBodyWeightKg = MuscleLoadEngine.resolveSessionBodyWeightKg(existing, userBodyWeightKg),
        )
        val finalized = EditWorkoutSessionEngine.finalizeEditedSession(
            original = existing,
            draft = draft,
            historicalSessions = historicalSessions,
            fallbackUserBodyWeightKg = userBodyWeightKg,
            customExercises = customExercises,
        ).getOrElse { return Result.failure(it) }

        workoutSessionDao.upsertSession(finalized.toEntity())
        reminderCoordinator.syncScheduledReminders()
        return Result.success(finalized)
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
        val resolvedCompletedAt = if (session.status == SportSessionStatus.COMPLETED) {
            session.completedAt ?: nowMs
        } else {
            null
        }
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
            completedAt = resolvedCompletedAt,
            occurredAtEpochMs = DateUtils.resolveCanonicalEpochMs(session.date, resolvedCompletedAt),
        )
        sportSessionDao.upsertSportSession(normalized.toEntity())
        reminderCoordinator.syncScheduledReminders()
        return Result.success(normalized)
    }

    override suspend fun deleteStrengthSession(sessionId: String) {
        val existing = workoutSessionDao.getSessionById(sessionId) ?: return
        if (existing.status != WorkoutSessionStatus.IN_PROGRESS) {
            workoutSessionDao.deleteSession(sessionId)
            reminderCoordinator.syncScheduledReminders()
        }
    }

    override suspend fun deleteSportSession(sessionId: String) {
        sportSessionDao.deleteSportSession(sessionId)
        reminderCoordinator.syncScheduledReminders()
    }

    override suspend fun acceptAdaptiveRecommendation(
        recommendation: AdaptiveRecommendation,
        now: LocalDate,
        nowMs: Long,
    ): Result<List<String>> = runCatching {
        transactionRunner.runInTransaction {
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
