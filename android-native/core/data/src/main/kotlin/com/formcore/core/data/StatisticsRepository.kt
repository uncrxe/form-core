package com.formcore.core.data

import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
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
) : StatisticsRepository {

    override fun observeStatisticsData(): Flow<StatisticsSnapshot> {
        val sessionsBundleFlow = combine(
            workoutSessionDao.observeAllSessions(),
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

    override suspend fun deleteStrengthSession(sessionId: String) {
        val existing = workoutSessionDao.getSessionById(sessionId) ?: return
        if (existing.status != WorkoutSessionStatus.IN_PROGRESS) {
            workoutSessionDao.deleteSession(sessionId)
        }
    }

    override suspend fun deleteSportSession(sessionId: String) {
        sportSessionDao.deleteSportSession(sessionId)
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
