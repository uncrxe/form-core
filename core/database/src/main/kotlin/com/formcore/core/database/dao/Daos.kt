package com.formcore.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.formcore.core.database.entity.ActiveWorkoutDraftEntity
import com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity
import com.formcore.core.database.entity.BodyMeasurementEntity
import com.formcore.core.database.entity.CustomActivityDayEntity
import com.formcore.core.database.entity.EquipmentEntity
import com.formcore.core.database.entity.ProgramDayEntity
import com.formcore.core.database.entity.ProgramWithDays
import com.formcore.core.database.entity.SportSessionEntity
import com.formcore.core.database.entity.UserFitnessParametersEntity
import com.formcore.core.database.entity.UserProfileEntity
import com.formcore.core.database.entity.WeeklyScheduleEntity
import com.formcore.core.database.entity.WellbeingCheckinEntity
import com.formcore.core.database.entity.WorkoutProgramEntity
import com.formcore.core.database.entity.WorkoutSessionEntity
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 0 LIMIT 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)
}

@Dao
interface WorkoutProgramDao {
    @Transaction
    @Query("SELECT * FROM workout_programs ORDER BY sortOrder ASC, createdAt DESC")
    fun observeProgramsWithDays(): Flow<List<ProgramWithDays>>

    @Transaction
    @Query("SELECT * FROM workout_programs ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getProgramsWithDaysSnapshot(): List<ProgramWithDays>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgram(program: WorkoutProgramEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrograms(programs: List<WorkoutProgramEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDays(days: List<ProgramDayEntity>)

    @Query("DELETE FROM program_days WHERE programId = :programId")
    suspend fun deleteDaysForProgram(programId: String)

    @Query("DELETE FROM workout_programs WHERE id = :programId")
    suspend fun deleteProgram(programId: String)

    @Transaction
    suspend fun saveProgramWithDays(program: WorkoutProgramEntity, days: List<ProgramDayEntity>) {
        upsertProgram(program)
        deleteDaysForProgram(program.id)
        if (days.isNotEmpty()) {
            upsertDays(days)
        }
    }
}

@Dao
interface WorkoutSessionDao {
    @Query("SELECT * FROM workout_sessions ORDER BY date DESC, completedAt DESC")
    fun observeAllSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE status = 'COMPLETED' ORDER BY date DESC, completedAt DESC")
    fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> = observeAllSessions()

    @Query("SELECT * FROM workout_sessions ORDER BY date DESC, completedAt DESC")
    suspend fun getSessionsSnapshot(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions WHERE status = 'COMPLETED' ORDER BY date DESC, completedAt DESC")
    suspend fun getCompletedSessionsSnapshot(): List<WorkoutSessionEntity> = getSessionsSnapshot()

    @Query("SELECT * FROM workout_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getSessionById(sessionId: String): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions WHERE status = :status ORDER BY startTimestamp DESC, date DESC")
    suspend fun getSessionsByStatus(status: WorkoutSessionStatus): List<WorkoutSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<WorkoutSessionEntity>) {
        sessions.forEach { upsertSession(it) }
    }

    @Query("DELETE FROM workout_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: String)

    @Query("DELETE FROM workout_sessions WHERE status = :status")
    suspend fun deleteSessionsByStatus(status: WorkoutSessionStatus)

    @Transaction
    suspend fun replaceInProgressSession(session: WorkoutSessionEntity) {
        deleteSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
        upsertSession(session)
    }
}

@Dao
interface ActiveWorkoutDraftDao {
    @Query("SELECT * FROM active_workout_draft WHERE id = 0 LIMIT 1")
    fun observeActiveDraft(): Flow<ActiveWorkoutDraftEntity?>

    @Query("SELECT * FROM active_workout_draft WHERE id = 0 LIMIT 1")
    suspend fun getActiveDraftSnapshot(): ActiveWorkoutDraftEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertActiveDraft(draft: ActiveWorkoutDraftEntity)

    @Query("DELETE FROM active_workout_draft")
    suspend fun clearActiveDraft()
}

@Dao
interface SportSessionDao {
    @Query("SELECT * FROM sport_sessions ORDER BY date DESC, completedAt DESC")
    fun observeAllSportSessions(): Flow<List<SportSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSportSession(session: SportSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSportSessions(sessions: List<SportSessionEntity>) {
        sessions.forEach { upsertSportSession(it) }
    }

    @Query("DELETE FROM sport_sessions WHERE id = :sessionId")
    suspend fun deleteSportSession(sessionId: String)
}

@Dao
interface WeeklyScheduleDao {
    @Query("SELECT * FROM weekly_schedule ORDER BY dayOfWeek ASC")
    fun observeWeeklySchedule(): Flow<List<WeeklyScheduleEntity>>

    @Query("SELECT COUNT(*) FROM weekly_schedule")
    suspend fun countDays(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSchedule(days: List<WeeklyScheduleEntity>)
}

@Dao
interface ActivityDayDao {
    @Query("SELECT * FROM custom_activity_days")
    fun observeCustomActivityDays(): Flow<List<CustomActivityDayEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(day: CustomActivityDayEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDays(days: List<CustomActivityDayEntity>) {
        days.forEach { upsertDay(it) }
    }

    @Query("DELETE FROM custom_activity_days WHERE dateStr = :dateStr")
    suspend fun deleteDay(dateStr: String)
}

@Dao
interface ProfileDetailsDao {
    @Query("SELECT * FROM equipment_items")
    fun observeEquipment(): Flow<List<EquipmentEntity>>

    @Query("SELECT COUNT(*) FROM equipment_items")
    suspend fun countEquipment(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEquipment(items: List<EquipmentEntity>)

    @Query("DELETE FROM equipment_items")
    suspend fun clearEquipment()

    @Transaction
    suspend fun replaceEquipmentTransactional(items: List<EquipmentEntity>) {
        clearEquipment()
        if (items.isNotEmpty()) {
            upsertEquipment(items)
        }
    }

    @Query("SELECT * FROM user_fitness_parameters WHERE id = 0 LIMIT 1")
    fun observeFitnessParameters(): Flow<UserFitnessParametersEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFitnessParameters(params: UserFitnessParametersEntity)

    @Query("SELECT * FROM wellbeing_checkins ORDER BY date DESC, createdAt DESC")
    fun observeWellbeingCheckins(): Flow<List<WellbeingCheckinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWellbeingCheckin(checkin: WellbeingCheckinEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWellbeingCheckins(checkins: List<WellbeingCheckinEntity>) {
        checkins.forEach { upsertWellbeingCheckin(it) }
    }

    @Query("SELECT * FROM body_measurements ORDER BY date DESC, createdAt DESC")
    fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyMeasurement(measurement: BodyMeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBodyMeasurements(measurements: List<BodyMeasurementEntity>) {
        measurements.forEach { upsertBodyMeasurement(it) }
    }

    @Query("SELECT * FROM adaptive_recommendation_history ORDER BY decidedAt DESC")
    fun observeAdaptiveHistory(): Flow<List<AdaptiveRecommendationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdaptiveHistory(entry: AdaptiveRecommendationHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdaptiveHistoryList(entries: List<AdaptiveRecommendationHistoryEntity>) {
        entries.forEach { upsertAdaptiveHistory(it) }
    }
}

@Dao
interface ExerciseCatalogDao {
    @Query("SELECT * FROM custom_exercises ORDER BY createdAt DESC")
    fun observeCustomExercises(): Flow<List<com.formcore.core.database.entity.CustomExerciseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomExercise(exercise: com.formcore.core.database.entity.CustomExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomExercises(exercises: List<com.formcore.core.database.entity.CustomExerciseEntity>) {
        exercises.forEach { upsertCustomExercise(it) }
    }

    @Query("DELETE FROM custom_exercises WHERE id = :exerciseId")
    suspend fun deleteCustomExercise(exerciseId: String)

    @Query("SELECT exerciseId FROM favorite_exercises ORDER BY addedAt DESC")
    fun observeFavoriteExerciseIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: com.formcore.core.database.entity.FavoriteExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorites(favorites: List<com.formcore.core.database.entity.FavoriteExerciseEntity>) {
        favorites.forEach { upsertFavorite(it) }
    }

    @Query("DELETE FROM favorite_exercises WHERE exerciseId = :exerciseId")
    suspend fun deleteFavorite(exerciseId: String)
}

