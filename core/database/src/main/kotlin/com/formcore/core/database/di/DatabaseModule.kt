package com.formcore.core.database.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.formcore.core.database.DatabaseResetGateway
import com.formcore.core.database.DatabaseSafetyBackupGateway
import com.formcore.core.database.DatabaseTransactionRunner
import com.formcore.core.database.FormDatabase
import com.formcore.core.database.FormDatabaseBackupManager
import com.formcore.core.database.FormTypeConverters
import com.formcore.core.database.RoomDatabaseResetGateway
import com.formcore.core.database.RoomDatabaseTransactionRunner
import com.formcore.core.database.dao.ActiveWorkoutDraftDao
import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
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

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "ALTER TABLE `workout_programs` ADD COLUMN `weeklyProgressionPlan` TEXT NOT NULL DEFAULT '[]'"
            )
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `workout_sessions` ADD COLUMN `occurredAtEpochMs` INTEGER")
            db.execSQL("ALTER TABLE `sport_sessions` ADD COLUMN `occurredAtEpochMs` INTEGER")

            db.execSQL(
                """
                UPDATE `workout_sessions`
                SET `occurredAtEpochMs` = COALESCE(`completedAt`, `startTimestamp`)
                WHERE `occurredAtEpochMs` IS NULL AND (`completedAt` IS NOT NULL OR `startTimestamp` IS NOT NULL)
                """.trimIndent()
            )
            db.execSQL(
                """
                UPDATE `sport_sessions`
                SET `occurredAtEpochMs` = `completedAt`
                WHERE `occurredAtEpochMs` IS NULL AND `completedAt` IS NOT NULL
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `active_workout_draft` (
                    `id` INTEGER NOT NULL,
                    `sessionId` TEXT NOT NULL,
                    `sessionJson` TEXT NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )

            val converters = FormTypeConverters()
            val migrationJson = Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }

            db.query(
                "SELECT * FROM `workout_sessions` WHERE `status` = 'IN_PROGRESS' ORDER BY `startTimestamp` DESC LIMIT 1"
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    fun getStringOrNull(col: String): String? {
                        val idx = cursor.getColumnIndex(col)
                        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
                    }
                    fun getLongOrNull(col: String): Long? {
                        val idx = cursor.getColumnIndex(col)
                        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx) else null
                    }
                    fun getIntOrNull(col: String): Int? {
                        val idx = cursor.getColumnIndex(col)
                        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getInt(idx) else null
                    }
                    fun getDoubleOrNull(col: String): Double? {
                        val idx = cursor.getColumnIndex(col)
                        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getDouble(idx) else null
                    }

                    val sessionId = getStringOrNull("id").orEmpty()
                    if (sessionId.isNotBlank()) {
                        val draft = WorkoutSession(
                            id = sessionId,
                            programId = getStringOrNull("programId"),
                            programName = getStringOrNull("programName"),
                            programDayId = getStringOrNull("programDayId"),
                            programDayName = getStringOrNull("programDayName"),
                            programSnapshot = converters.toProgramSnapshot(getStringOrNull("programSnapshot")),
                            name = getStringOrNull("name").orEmpty(),
                            date = getStringOrNull("date").orEmpty(),
                            startTime = getStringOrNull("startTime").orEmpty(),
                            endTime = getStringOrNull("endTime"),
                            startTimestamp = getLongOrNull("startTimestamp"),
                            endTimestamp = getLongOrNull("endTimestamp"),
                            durationSeconds = getIntOrNull("durationSeconds"),
                            pausedAtTimestamp = getLongOrNull("pausedAtTimestamp"),
                            accumulatedPausedMs = getLongOrNull("accumulatedPausedMs"),
                            durationMinutes = getIntOrNull("durationMinutes") ?: 0,
                            exercises = converters.toWorkoutExercises(getStringOrNull("exercises").orEmpty()),
                            totalVolumeKg = getDoubleOrNull("totalVolumeKg") ?: 0.0,
                            completedSets = getIntOrNull("completedSets") ?: 0,
                            totalReps = getIntOrNull("totalReps"),
                            bodyWeightKgAtWorkout = getDoubleOrNull("bodyWeightKgAtWorkout"),
                            notes = getStringOrNull("notes"),
                            status = WorkoutSessionStatus.IN_PROGRESS,
                            personalRecords = converters.toPersonalRecords(getStringOrNull("personalRecords").orEmpty()),
                            completedAt = getLongOrNull("completedAt"),
                            postWorkoutWellbeing = getIntOrNull("postWorkoutWellbeing"),
                            postWorkoutWellbeingAt = getLongOrNull("postWorkoutWellbeingAt"),
                            postWorkoutWellbeingStatus = converters.toPostWorkoutWellbeingStatus(
                                getStringOrNull("postWorkoutWellbeingStatus")
                            ),
                            sessionRpe = getIntOrNull("sessionRpe"),
                            occurredAtEpochMs = getLongOrNull("occurredAtEpochMs") ?: getLongOrNull("startTimestamp"),
                        )
                        val encoded = migrationJson.encodeToString(draft)
                        val updatedAt = draft.startTimestamp ?: System.currentTimeMillis()
                        db.execSQL(
                            "INSERT OR REPLACE INTO `active_workout_draft` (`id`, `sessionId`, `sessionJson`, `updatedAtMs`) VALUES (?, ?, ?, ?)",
                            arrayOf<Any>(0, sessionId, encoded, updatedAt)
                        )
                    }
                }
            }

            db.execSQL("DELETE FROM `workout_sessions` WHERE `status` = 'IN_PROGRESS'")

            db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_status_date` ON `workout_sessions` (`status`, `date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_workout_sessions_status_completedAt` ON `workout_sessions` (`status`, `completedAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_sport_sessions_status_date` ON `sport_sessions` (`status`, `date`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_wellbeing_checkins_createdAt` ON `wellbeing_checkins` (`createdAt`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_adaptive_recommendation_history_decidedAt` ON `adaptive_recommendation_history` (`decidedAt`)")
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `user_profile` ADD COLUMN `avatarPath` TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideFormDatabaseBackupManager(
        @ApplicationContext context: Context,
    ): FormDatabaseBackupManager = FormDatabaseBackupManager(context = context)

    @Provides
    @Singleton
    fun provideDatabaseSafetyBackupGateway(
        manager: FormDatabaseBackupManager,
    ): DatabaseSafetyBackupGateway = manager

    @Provides
    @Singleton
    fun provideFormDatabase(
        @ApplicationContext context: Context,
        backupManager: FormDatabaseBackupManager,
    ): FormDatabase {
        backupManager.capturePreMigrationBackupIfNeeded(FormDatabase.SCHEMA_VERSION)
        return Room.databaseBuilder(
            context,
            FormDatabase::class.java,
            "form_core.db",
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .build()
    }

    @Provides
    @Singleton
    fun provideDatabaseTransactionRunner(db: FormDatabase): DatabaseTransactionRunner =
        RoomDatabaseTransactionRunner(db)

    @Provides
    fun provideUserProfileDao(db: FormDatabase): UserProfileDao = db.userProfileDao()

    @Provides
    fun provideWorkoutProgramDao(db: FormDatabase): WorkoutProgramDao = db.workoutProgramDao()

    @Provides
    fun provideWorkoutSessionDao(db: FormDatabase): WorkoutSessionDao = db.workoutSessionDao()

    @Provides
    fun provideActiveWorkoutDraftDao(db: FormDatabase): ActiveWorkoutDraftDao = db.activeWorkoutDraftDao()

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
