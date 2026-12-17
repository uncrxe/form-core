package com.formcore.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.formcore.core.database.di.DatabaseModule
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SportType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FormDatabaseMigrationTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        FormDatabase::class.java,
    )

    private val converters = FormTypeConverters()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun migrate1To2_createsExerciseTablesAndPreservesUserRecords() {
        val dbName = "migration_1_2.db"
        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO user_profile (
                    id, name, age, heightCm, weightKg, fitnessGoal, experienceLevel,
                    streakDays, trainingExperienceMonths, priorSports
                ) VALUES (0, 'Алексей', 28, 180, 82.5, 'HYPERTROPHY', 'INTERMEDIATE', 5, 18, '[]')
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO workout_programs (
                    id, name, description, goal, daysPerWeek, weeklySchedule, isCustom,
                    createdAt, status, pausedAt, completedAt, archivedAt, completionStats,
                    iterationCount, direction, sortOrder
                ) VALUES (
                    'prog-1', 'Силовая база', 'Базовый цикл', 'STRENGTH', 3, NULL, 0,
                    '2025-01-10', 'ACTIVE', NULL, NULL, NULL, NULL, 1, NULL, 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO workout_sessions (
                    id, programId, programName, programDayId, programDayName, programSnapshot,
                    name, date, startTime, endTime, startTimestamp, endTimestamp,
                    durationSeconds, pausedAtTimestamp, accumulatedPausedMs, durationMinutes,
                    exercises, totalVolumeKg, completedSets, totalReps, bodyWeightKgAtWorkout,
                    notes, status, personalRecords, completedAt, postWorkoutWellbeing,
                    postWorkoutWellbeingAt, postWorkoutWellbeingStatus, sessionRpe
                ) VALUES (
                    'sess-1', 'prog-1', 'Силовая база', 'day-1', 'День 1', NULL,
                    'Тренировка А', '2025-01-15', '18:00', '19:00', 1736964000000, 1736967600000,
                    3600, NULL, 0, 60,
                    '[]', 3200.0, 12, 96, 82.5,
                    'Хороший темп', 'COMPLETED', '[]', 1736967600000, 4,
                    1736967700000, 'RATED', 8
                )
                """.trimIndent(),
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            2,
            true,
            DatabaseModule.MIGRATION_1_2,
        )

        migrated.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name IN ('custom_exercises', 'favorite_exercises') ORDER BY name").use { cursor ->
            val createdTables = buildList {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
            assertEquals(listOf("custom_exercises", "favorite_exercises"), createdTables)
        }

        migrated.query("SELECT name, weightKg FROM user_profile WHERE id = 0").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Алексей", cursor.getString(0))
            assertEquals(82.5, cursor.getDouble(1), 0.001)
        }

        migrated.query("SELECT id, totalVolumeKg FROM workout_sessions WHERE id = 'sess-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("sess-1", cursor.getString(0))
            assertEquals(3200.0, cursor.getDouble(1), 0.001)
        }
    }

    @Test
    fun migrate2To3_addsWeeklyProgressionPlanWithEmptyArrayDefault() {
        val dbName = "migration_2_3.db"
        helper.createDatabase(dbName, 2).use { db ->
            db.execSQL(
                """
                INSERT INTO workout_programs (
                    id, name, description, goal, daysPerWeek, weeklySchedule, isCustom,
                    createdAt, status, pausedAt, completedAt, archivedAt, completionStats,
                    iterationCount, direction, sortOrder
                ) VALUES (
                    'prog-2', 'Фулбоди', 'Домашний план', 'GENERAL_FITNESS', 3, NULL, 1,
                    '2025-02-01', 'ACTIVE', NULL, NULL, NULL, NULL, 2, NULL, 0
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO favorite_exercises (exerciseId, addedAt)
                VALUES ('bench_press', 1738400000000)
                """.trimIndent(),
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            3,
            true,
            DatabaseModule.MIGRATION_2_3,
        )

        migrated.query("SELECT name, weeklyProgressionPlan FROM workout_programs WHERE id = 'prog-2'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Фулбоди", cursor.getString(0))
            assertEquals("[]", cursor.getString(1))
        }

        migrated.query("SELECT exerciseId FROM favorite_exercises").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("bench_press", cursor.getString(0))
        }
    }

    @Test
    fun migrate3To4_backfillsTimestampsExtractsActiveDraftAndCreatesIndices() {
        val dbName = "migration_3_4.db"
        val exercisesJson = converters.fromWorkoutExercises(
            listOf(
                WorkoutExercise(
                    id = "we-1",
                    exerciseId = "bench_press",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(
                        ExerciseSet(
                            setNumber = 1,
                            weightKg = 80.0,
                            reps = 8,
                            completed = true,
                        ),
                    ),
                    restSeconds = 90,
                ),
            ),
        )
        val sportMusclesJson = converters.fromMuscleGroupList(listOf(MuscleGroup.QUADS))

        helper.createDatabase(dbName, 3).use { db ->
            db.execSQL(
                """
                INSERT INTO workout_sessions (
                    id, programId, programName, programDayId, programDayName, programSnapshot,
                    name, date, startTime, endTime, startTimestamp, endTimestamp,
                    durationSeconds, pausedAtTimestamp, accumulatedPausedMs, durationMinutes,
                    exercises, totalVolumeKg, completedSets, totalReps, bodyWeightKgAtWorkout,
                    notes, status, personalRecords, completedAt, postWorkoutWellbeing,
                    postWorkoutWellbeingAt, postWorkoutWellbeingStatus, sessionRpe
                ) VALUES (
                    'completed-1', 'prog-1', 'Программа', 'day-1', 'Верх', NULL,
                    'Верх 1', '2025-03-01', '10:00', '11:00', 1740823200000, 1740826800000,
                    3600, NULL, 0, 60,
                    ?, 640.0, 1, 8, 81.0,
                    NULL, 'COMPLETED', '[]', 1740826800000, NULL,
                    NULL, NULL, 7
                )
                """.trimIndent(),
                arrayOf(exercisesJson),
            )
            db.execSQL(
                """
                INSERT INTO workout_sessions (
                    id, programId, programName, programDayId, programDayName, programSnapshot,
                    name, date, startTime, endTime, startTimestamp, endTimestamp,
                    durationSeconds, pausedAtTimestamp, accumulatedPausedMs, durationMinutes,
                    exercises, totalVolumeKg, completedSets, totalReps, bodyWeightKgAtWorkout,
                    notes, status, personalRecords, completedAt, postWorkoutWellbeing,
                    postWorkoutWellbeingAt, postWorkoutWellbeingStatus, sessionRpe
                ) VALUES (
                    'draft-1', 'prog-1', 'Программа', 'day-2', 'Низ', NULL,
                    'Низ (в процессе)', '2025-03-02', '12:00', NULL, 1740916800000, NULL,
                    900, NULL, 0, 15,
                    ?, 640.0, 1, 8, 81.0,
                    'Черновик', 'IN_PROGRESS', '[]', NULL, NULL,
                    NULL, NULL, NULL
                )
                """.trimIndent(),
                arrayOf(exercisesJson),
            )
            db.execSQL(
                """
                INSERT INTO sport_sessions (
                    id, sportType, title, date, startTime, plannedDurationMinutes,
                    actualDurationMinutes, intensity, rpe, manualMuscles, status,
                    notes, loadScore, strengthSessionId, completedAt
                ) VALUES (
                    'sport-1', 'RUNNING', 'Лёгкий бег', '2025-03-01', '08:00', 40,
                    42, 'MEDIUM', 6, ?, 'COMPLETED',
                    NULL, 252, NULL, 1740818520000
                )
                """.trimIndent(),
                arrayOf(sportMusclesJson),
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            4,
            true,
            DatabaseModule.MIGRATION_3_4,
        )

        migrated.query("SELECT id, occurredAtEpochMs FROM workout_sessions").use { cursor ->
            val rows = mutableListOf<Pair<String, Long>>()
            while (cursor.moveToNext()) {
                rows += cursor.getString(0) to cursor.getLong(1)
            }
            assertEquals(listOf("completed-1" to 1740826800000L), rows)
        }

        migrated.query("SELECT occurredAtEpochMs FROM sport_sessions WHERE id = 'sport-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1740818520000L, cursor.getLong(0))
        }

        migrated.query("SELECT id, sessionId, sessionJson, updatedAtMs FROM active_workout_draft").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
            assertEquals("draft-1", cursor.getString(1))
            val decoded = json.decodeFromString<WorkoutSession>(cursor.getString(2))
            assertEquals("draft-1", decoded.id)
            assertEquals("Низ (в процессе)", decoded.name)
            assertEquals(WorkoutSessionStatus.IN_PROGRESS, decoded.status)
            assertEquals(1, decoded.exercises.size)
            assertEquals(1740916800000L, decoded.occurredAtEpochMs)
            assertEquals(1740916800000L, cursor.getLong(3))
        }

        val expectedIndices = setOf(
            "index_workout_sessions_status_date",
            "index_workout_sessions_status_completedAt",
            "index_sport_sessions_status_date",
            "index_wellbeing_checkins_createdAt",
            "index_adaptive_recommendation_history_decidedAt",
        )
        migrated.query("SELECT name FROM sqlite_master WHERE type = 'index'").use { cursor ->
            val actualIndices = buildSet {
                while (cursor.moveToNext()) add(cursor.getString(0))
            }
            expectedIndices.forEach { expected ->
                assertTrue("Missing index $expected", expected in actualIndices)
            }
        }
    }

    @Test
    fun migrate4To5_addsNullableAvatarPathWithoutDataLoss() {
        val dbName = "migration_4_5.db"
        helper.createDatabase(dbName, 4).use { db ->
            db.execSQL(
                """
                INSERT INTO user_profile (
                    id, name, age, heightCm, weightKg, fitnessGoal, experienceLevel,
                    streakDays, trainingExperienceMonths, priorSports
                ) VALUES (0, 'Дмитрий', 29, 182, 84.0, 'STRENGTH', 'INTERMEDIATE', 9, 24, '["RUNNING"]')
                """.trimIndent(),
            )
        }

        val migrated = helper.runMigrationsAndValidate(
            dbName,
            5,
            true,
            DatabaseModule.MIGRATION_4_5,
        )

        migrated.query(
            "SELECT name, age, heightCm, weightKg, fitnessGoal, experienceLevel, streakDays, avatarPath FROM user_profile WHERE id = 0",
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Дмитрий", cursor.getString(0))
            assertEquals(29, cursor.getInt(1))
            assertEquals(182, cursor.getInt(2))
            assertEquals(84.0, cursor.getDouble(3), 0.001)
            assertEquals("STRENGTH", cursor.getString(4))
            assertEquals("INTERMEDIATE", cursor.getString(5))
            assertEquals(9, cursor.getInt(6))
            assertTrue(cursor.isNull(7))
        }
    }

    @Test
    fun migrateAll_1To5_opensRealRoomDatabaseAndPreservesAllUserData() = runTest {
        val dbName = "migration_1_5_full.db"
        val priorSportsJson = converters.fromSportTypeList(listOf(SportType.RUNNING))
        val dayMusclesJson = converters.fromMuscleGroupList(listOf(MuscleGroup.QUADS, MuscleGroup.CHEST))
        val sportMusclesJson = converters.fromMuscleGroupList(listOf(MuscleGroup.LATS))

        helper.createDatabase(dbName, 1).use { db ->
            db.execSQL(
                """
                INSERT INTO user_profile (
                    id, name, age, heightCm, weightKg, fitnessGoal, experienceLevel,
                    streakDays, trainingExperienceMonths, priorSports
                ) VALUES (0, 'Мария', 31, 168, 63.0, 'STRENGTH', 'ADVANCED', 14, 36, ?)
                """.trimIndent(),
                arrayOf(priorSportsJson),
            )
            db.execSQL(
                """
                INSERT INTO workout_programs (
                    id, name, description, goal, daysPerWeek, weeklySchedule, isCustom,
                    createdAt, status, pausedAt, completedAt, archivedAt, completionStats,
                    iterationCount, direction, sortOrder
                ) VALUES (
                    'prog-full', 'Полная программа', 'Описание', 'STRENGTH', 4, NULL, 0,
                    '2025-01-01', 'ACTIVE', NULL, NULL, NULL, NULL, 0, NULL, 1
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO program_days (
                    id, programId, dayIndex, dayName, targetMuscleGroups, estimatedDuration, exercises
                ) VALUES (
                    'day-full-1', 'prog-full', 0, 'Присед и жим', ?, 55, '[]'
                )
                """.trimIndent(),
                arrayOf(dayMusclesJson),
            )
            db.execSQL(
                """
                INSERT INTO workout_sessions (
                    id, programId, programName, programDayId, programDayName, programSnapshot,
                    name, date, startTime, endTime, startTimestamp, endTimestamp,
                    durationSeconds, pausedAtTimestamp, accumulatedPausedMs, durationMinutes,
                    exercises, totalVolumeKg, completedSets, totalReps, bodyWeightKgAtWorkout,
                    notes, status, personalRecords, completedAt, postWorkoutWellbeing,
                    postWorkoutWellbeingAt, postWorkoutWellbeingStatus, sessionRpe
                ) VALUES (
                    'hist-1', 'prog-full', 'Полная программа', 'day-full-1', 'Присед и жим', NULL,
                    'Силовая 1', '2025-02-10', '17:00', '18:00', 1739206800000, 1739210400000,
                    3600, NULL, 0, 60,
                    '[]', 4500.0, 16, 110, 63.0,
                    'Стабильно', 'COMPLETED', '[]', 1739210400000, 5,
                    1739210500000, 'RATED', 8
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO workout_sessions (
                    id, programId, programName, programDayId, programDayName, programSnapshot,
                    name, date, startTime, endTime, startTimestamp, endTimestamp,
                    durationSeconds, pausedAtTimestamp, accumulatedPausedMs, durationMinutes,
                    exercises, totalVolumeKg, completedSets, totalReps, bodyWeightKgAtWorkout,
                    notes, status, personalRecords, completedAt, postWorkoutWellbeing,
                    postWorkoutWellbeingAt, postWorkoutWellbeingStatus, sessionRpe
                ) VALUES (
                    'active-1', 'prog-full', 'Полная программа', 'day-full-1', 'Присед и жим', NULL,
                    'Активная тренировка', '2025-02-12', '19:00', NULL, 1739386800000, NULL,
                    1200, NULL, 0, 20,
                    '[]', 1200.0, 4, 24, 63.0,
                    NULL, 'IN_PROGRESS', '[]', NULL, NULL,
                    NULL, NULL, NULL
                )
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO sport_sessions (
                    id, sportType, title, date, startTime, plannedDurationMinutes,
                    actualDurationMinutes, intensity, rpe, manualMuscles, status,
                    notes, loadScore, strengthSessionId, completedAt
                ) VALUES (
                    'sport-full-1', 'SWIMMING', 'Бассейн', '2025-02-11', '07:30', 45,
                    45, 'LOW', 4, ?, 'COMPLETED',
                    NULL, 180, NULL, 1739259000000
                )
                """.trimIndent(),
                arrayOf(sportMusclesJson),
            )
        }

        val context: Context = ApplicationProvider.getApplicationContext()
        val roomDb = Room.databaseBuilder(context, FormDatabase::class.java, dbName)
            .addMigrations(
                DatabaseModule.MIGRATION_1_2,
                DatabaseModule.MIGRATION_2_3,
                DatabaseModule.MIGRATION_3_4,
                DatabaseModule.MIGRATION_4_5,
            )
            .allowMainThreadQueries()
            .build()

        try {
            val profile = roomDb.userProfileDao().observeProfile().first()
            assertNotNull(profile)
            assertEquals("Мария", profile?.name)
            assertEquals(36, profile?.trainingExperienceMonths)
            assertNull(profile?.avatarPath)

            val programs = roomDb.workoutProgramDao().getProgramsWithDaysSnapshot()
            assertEquals(1, programs.size)
            assertEquals("Полная программа", programs.first().program.name)
            assertTrue(programs.first().program.weeklyProgressionPlan.isEmpty())
            assertEquals(1, programs.first().days.size)

            val completed = roomDb.workoutSessionDao().getCompletedSessionsSnapshot()
            assertEquals(1, completed.size)
            assertEquals("hist-1", completed.first().id)
            assertEquals(1739210400000L, completed.first().occurredAtEpochMs)

            assertNull(roomDb.workoutSessionDao().getSessionById("active-1"))

            val draft = roomDb.activeWorkoutDraftDao().getActiveDraftSnapshot()
            assertNotNull(draft)
            assertEquals("active-1", draft?.sessionId)

            val sports = roomDb.sportSessionDao().observeAllSportSessions().first()
            assertEquals(1, sports.size)
            assertEquals(1739259000000L, sports.first().occurredAtEpochMs)
        } finally {
            roomDb.close()
        }
    }
}
