package com.formcore.core.data

import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.datastore.AnatomyPreferencesGateway
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

data class AnatomySnapshot(
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val userProfile: UserProfile? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val anatomyResetTimeMs: Long? = null,
)

interface AnatomyRepository {
    fun observeAnatomyData(): Flow<AnatomySnapshot>
    suspend fun resetMuscleStats(nowMs: Long = System.currentTimeMillis())
    suspend fun clearAnatomyReset()
}

@Singleton
class DefaultAnatomyRepository @Inject constructor(
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val userProfileDao: UserProfileDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val anatomyPreferencesGateway: AnatomyPreferencesGateway,
) : AnatomyRepository {

    override fun observeAnatomyData(): Flow<AnatomySnapshot> = combine(
        workoutSessionDao.observeCompletedSessions(),
        sportSessionDao.observeAllSportSessions(),
        userProfileDao.observeProfile(),
        exerciseCatalogDao.observeCustomExercises(),
        anatomyPreferencesGateway.anatomyResetTimeFlow,
    ) { sessionEntities, sportEntities, profileEntity, customExerciseEntities, resetTimeMs ->
        AnatomySnapshot(
            workoutSessions = sessionEntities.map { it.toDomain() },
            sportSessions = sportEntities.map { it.toDomain() },
            userProfile = profileEntity?.toDomain(),
            customExercises = customExerciseEntities.map { it.toDomain() },
            anatomyResetTimeMs = resetTimeMs,
        )
    }

    override suspend fun resetMuscleStats(nowMs: Long) {
        anatomyPreferencesGateway.setAnatomyResetTimeMs(nowMs)
    }

    override suspend fun clearAnatomyReset() {
        anatomyPreferencesGateway.setAnatomyResetTimeMs(null)
    }
}
