package com.formcore.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.formcore.core.database.DatabaseResetGateway
import com.formcore.core.database.FormDatabase
import com.formcore.core.database.RoomDatabaseResetGateway
import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `custom_exercises` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `nameEn` TEXT NOT NULL,
                    `categoryKey` TEXT,
                    `categoryNameRu` TEXT NOT NULL,
                    `subCategory` TEXT,
                    `primaryMuscle` TEXT NOT NULL,
                    `secondaryMuscles` TEXT NOT NULL,
                    `isBodyweight` INTEGER NOT NULL,
                    `requiredEquipment` TEXT NOT NULL,
                    `equipmentNameRu` TEXT NOT NULL,
                    `location` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `homeFriendly` INTEGER NOT NULL,
                    `defaultSets` INTEGER NOT NULL,
                    `defaultReps` INTEGER NOT NULL,
                    `defaultWeight` REAL NOT NULL,
                    `defaultRestSeconds` INTEGER NOT NULL,
                    `technique` TEXT NOT NULL,
                    `alternatives` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `favorite_exercises` (
                    `exerciseId` TEXT NOT NULL,
                    `addedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`exerciseId`)
                )
                """.trimIndent()
            )
        }
    }

    @Provides
    @Singleton
    fun provideFormDatabase(@ApplicationContext context: Context): FormDatabase =
        Room.databaseBuilder(
            context,
            FormDatabase::class.java,
            "form_core.db",
        )
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideUserProfileDao(db: FormDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideWorkoutProgramDao(db: FormDatabase): WorkoutProgramDao = db.workoutProgramDao()

    @Provides
    fun provideWorkoutSessionDao(db: FormDatabase): WorkoutSessionDao = db.workoutSessionDao()

    @Provides
    fun provideSportSessionDao(db: FormDatabase): SportSessionDao = db.sportSessionDao()

    @Provides
    fun provideWeeklyScheduleDao(db: FormDatabase): WeeklyScheduleDao = db.weeklyScheduleDao()

    @Provides
    fun provideActivityDayDao(db: FormDatabase): ActivityDayDao = db.activityDayDao()

    @Provides
    fun provideProfileDetailsDao(db: FormDatabase): ProfileDetailsDao = db.profileDetailsDao()

    @Provides
    fun provideExerciseCatalogDao(db: FormDatabase): ExerciseCatalogDao = db.exerciseCatalogDao()

    @Provides
    @Singleton
    fun provideDatabaseResetGateway(db: FormDatabase): DatabaseResetGateway =
        RoomDatabaseResetGateway(db)
}
