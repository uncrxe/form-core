package com.formcore.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.formcore.core.database.dao.ActiveWorkoutDraftDao
import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.ActiveWorkoutDraftEntity
import com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity
import com.formcore.core.database.entity.BodyMeasurementEntity
import com.formcore.core.database.entity.CustomActivityDayEntity
import com.formcore.core.database.entity.CustomExerciseEntity
import com.formcore.core.database.entity.EquipmentEntity
import com.formcore.core.database.entity.FavoriteExerciseEntity
import com.formcore.core.database.entity.ProgramDayEntity
import com.formcore.core.database.entity.SportSessionEntity
import com.formcore.core.database.entity.UserFitnessParametersEntity
import com.formcore.core.database.entity.UserProfileEntity
import com.formcore.core.database.entity.WeeklyScheduleEntity
import com.formcore.core.database.entity.WellbeingCheckinEntity
import com.formcore.core.database.entity.WorkoutProgramEntity
import com.formcore.core.database.entity.WorkoutSessionEntity

@Database(
    entities = [
        UserProfileEntity::class,
        UserFitnessParametersEntity::class,
        EquipmentEntity::class,
        WorkoutProgramEntity::class,
        ProgramDayEntity::class,
        WorkoutSessionEntity::class,
        SportSessionEntity::class,
        WeeklyScheduleEntity::class,
        CustomActivityDayEntity::class,
        WellbeingCheckinEntity::class,
        BodyMeasurementEntity::class,
        AdaptiveRecommendationHistoryEntity::class,
        CustomExerciseEntity::class,
        FavoriteExerciseEntity::class,
        ActiveWorkoutDraftEntity::class,
    ],
    version = FormDatabase.SCHEMA_VERSION,
    exportSchema = true,
)
@TypeConverters(FormTypeConverters::class)
abstract class FormDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun workoutProgramDao(): WorkoutProgramDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
    abstract fun activeWorkoutDraftDao(): ActiveWorkoutDraftDao
    abstract fun sportSessionDao(): SportSessionDao
    abstract fun weeklyScheduleDao(): WeeklyScheduleDao
    abstract fun activityDayDao(): ActivityDayDao
    abstract fun profileDetailsDao(): ProfileDetailsDao
    abstract fun exerciseCatalogDao(): ExerciseCatalogDao

    companion object {
        const val SCHEMA_VERSION = 5
    }
}
