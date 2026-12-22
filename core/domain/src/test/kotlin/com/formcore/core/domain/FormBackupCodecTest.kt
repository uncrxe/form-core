package com.formcore.core.domain

import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormBackupCodecTest {

    private fun samplePayload(): FormBackupPayload = FormBackupPayload(
        userProfile = UserProfile(name = "Максим", age = 31, heightCm = 182, weightKg = 83.5),
        equipmentList = listOf(
            EquipmentItem(
                id = EquipmentCategory.BARBELL,
                name = "Штанга",
                categoryName = "Свободные веса",
                iconName = "barbell",
                selected = true,
                owned = true,
            ),
        ),
        workoutPrograms = listOf(
            WorkoutProgram(
                id = "prog_1",
                name = "Верх / Низ",
                description = "Силовая",
                goal = "Сила",
                daysPerWeek = 4,
                workouts = listOf(
                    ProgramWorkoutDay(
                        id = "d1",
                        dayName = "Верх А",
                        exercises = listOf(
                            ProgramExerciseTemplate(
                                exerciseId = "bench_press",
                                name = "Жим лёжа",
                                targetMuscle = MuscleGroup.CHEST,
                                sets = 4,
                                reps = 6,
                                targetWeight = 90.0,
                            ),
                        ),
                    ),
                ),
                createdAt = "2026-11-20",
            ),
        ),
        workoutSessions = listOf(
            WorkoutSession(
                id = "ws_1",
                name = "Верх А",
                date = "2026-11-24",
                startTime = "18:00",
                durationMinutes = 55,
                status = WorkoutSessionStatus.COMPLETED,
                completedAt = 1_700_000_000_000L,
                exercises = listOf(
                    WorkoutExercise(
                        id = "we_1",
                        exerciseId = "bench_press",
                        name = "Жим лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        sets = listOf(ExerciseSet(1, weightKg = 90.0, reps = 6, completed = true)),
                    ),
                ),
            ),
        ),
        activeDraft = WorkoutSession(
            id = "draft_active",
            name = "Черновик",
            date = "2026-11-25",
            startTime = "19:00",
            durationMinutes = 5,
            status = WorkoutSessionStatus.IN_PROGRESS,
        ),
        activeRestTimer = RestTimerState(
            totalSeconds = 90,
            endTimestampMs = 1_700_000_090_000L,
            exerciseId = "bench_press",
            exerciseName = "Жим лёжа",
        ),
        sportSessions = listOf(
            SportSession(
                id = "sp_1",
                sportType = SportType.RUNNING,
                title = "Пробежка",
                date = "2026-11-23",
                plannedDurationMinutes = 35,
                status = SportSessionStatus.COMPLETED,
            ),
        ),
        customActivityDays = mapOf("2026-11-22" to CalendarDayStatus.COMPLETED),
        wellbeingCheckins = listOf(
            WellbeingCheckin(id = "wb_1", date = "2026-11-24", sleepHours = 7.5, createdAt = 100L),
        ),
        bodyMeasurements = listOf(
            BodyMeasurement(id = "bm_1", date = "2026-11-24", weightKg = 83.2, waistCm = 81.0, createdAt = 100L),
        ),
        appSettings = AppSettings(
            theme = ThemeMode.LIGHT,
            accentColor = AccentColorMode.MINT,
            refreshRateHz = 120,
        ),
        programPlans = mapOf(
            "prog_1" to ProgramEnginePlan(
                programId = "prog_1",
                programType = ProgramType.STRENGTH,
                periodization = PeriodizationConfig(type = PeriodizationType.UNDULATING, cycleWeeks = 4),
                progression = ProgressionConfig(),
            ),
        ),
        activeDirection = ActiveDirection.PROGRAMS,
        anatomyResetTimeMs = 1_699_000_000_000L,
    )

    @Test
    fun `encode and decodeAndValidate preserve payload, summary counts and checksum`() {
        val raw = FormBackupCodec.encode(
            payload = samplePayload(),
            dbSchemaVersion = 4,
            exportedAtMs = 1_700_000_500_000L,
        )

        val decoded = FormBackupCodec.decodeAndValidate(
            rawJson = raw,
            maxSupportedDbSchemaVersion = 4,
        )

        assertTrue(decoded.isSuccess)
        val result = decoded.getOrThrow()
        assertEquals(4, result.summary.dbSchemaVersion)
        assertEquals(1_700_000_500_000L, result.summary.exportedAtMs)
        assertEquals(1, result.summary.workoutSessionsCount)
        assertEquals(1, result.summary.sportSessionsCount)
        assertEquals(1, result.summary.programsCount)
        assertEquals(1, result.summary.measurementsCount)
        assertEquals(1, result.summary.checkinsCount)
        assertTrue(result.summary.hasActiveDraft)

        val payload = result.envelope.payload
        assertEquals("Максим", payload.userProfile?.name)
        assertEquals(ThemeMode.LIGHT, payload.appSettings.theme)
        assertEquals(120, payload.appSettings.refreshRateHz)
        assertNotNull(payload.activeRestTimer)
        assertEquals(ActiveDirection.PROGRAMS, payload.activeDirection)
    }

    @Test
    fun `tampered payload fails SHA-256 verification`() {
        val raw = FormBackupCodec.encode(
            payload = samplePayload(),
            dbSchemaVersion = 4,
            exportedAtMs = 1_700_000_500_000L,
        )
        val tampered = raw.replace("\"Максим\"", "\"Пётр\"")

        val decoded = FormBackupCodec.decodeAndValidate(
            rawJson = tampered,
            maxSupportedDbSchemaVersion = 4,
        )

        assertFalse(decoded.isSuccess)
        assertTrue(decoded.exceptionOrNull()?.message?.contains("SHA-256") == true)
    }

    @Test
    fun `invalid json, wrong format id, and newer schema version are rejected`() {
        val blankRes = FormBackupCodec.decodeAndValidate("   ", maxSupportedDbSchemaVersion = 4)
        assertTrue(blankRes.isFailure)

        val brokenJson = FormBackupCodec.decodeAndValidate("{not-json", maxSupportedDbSchemaVersion = 4)
        assertTrue(brokenJson.isFailure)

        val newerSchema = FormBackupCodec.encode(
            payload = samplePayload(),
            dbSchemaVersion = 99,
            exportedAtMs = 1_700_000_500_000L,
        )
        val schemaRejected = FormBackupCodec.decodeAndValidate(newerSchema, maxSupportedDbSchemaVersion = 4)
        assertTrue(schemaRejected.isFailure)

        val zeroSchema = FormBackupCodec.encode(
            payload = samplePayload(),
            dbSchemaVersion = 0,
            exportedAtMs = 1_700_000_500_000L,
        )
        assertTrue(FormBackupCodec.decodeAndValidate(zeroSchema, maxSupportedDbSchemaVersion = 4).isFailure)

        val negativeTimestamp = FormBackupCodec.encode(
            payload = samplePayload(),
            dbSchemaVersion = 4,
            exportedAtMs = -1L,
        )
        assertTrue(FormBackupCodec.decodeAndValidate(negativeTimestamp, maxSupportedDbSchemaVersion = 4).isFailure)
    }

    @Test
    fun `structurally corrupted payload with valid checksum and oversized json are rejected`() {
        val badProfileJson = FormBackupCodec.encode(
            payload = samplePayload().copy(
                userProfile = UserProfile(name = "Test", age = -5, heightCm = 180, weightKg = 80.0),
            ),
            dbSchemaVersion = 4,
            exportedAtMs = 1_700_000_500_000L,
        )
        assertTrue(FormBackupCodec.decodeAndValidate(badProfileJson, maxSupportedDbSchemaVersion = 4).isFailure)

        val badSessionJson = FormBackupCodec.encode(
            payload = samplePayload().copy(
                workoutSessions = listOf(
                    WorkoutSession(
                        id = "",
                        name = "Broken",
                        date = "2026-11-24",
                        startTime = "18:00",
                        durationMinutes = 30,
                    ),
                ),
            ),
            dbSchemaVersion = 4,
            exportedAtMs = 1_700_000_500_000L,
        )
        assertTrue(FormBackupCodec.decodeAndValidate(badSessionJson, maxSupportedDbSchemaVersion = 4).isFailure)

        val badSettingsJson = FormBackupCodec.encode(
            payload = samplePayload().copy(
                appSettings = AppSettings(compoundWeightStepKg = 0.0),
            ),
            dbSchemaVersion = 4,
            exportedAtMs = 1_700_000_500_000L,
        )
        assertTrue(FormBackupCodec.decodeAndValidate(badSettingsJson, maxSupportedDbSchemaVersion = 4).isFailure)

        val oversized = " ".repeat(FormBackupCodec.MAX_BACKUP_JSON_CHARS + 1)
        assertTrue(FormBackupCodec.decodeAndValidate(oversized, maxSupportedDbSchemaVersion = 4).isFailure)
    }

    @Test
    fun `onboardingCompleted and soundOnTimerEnd survive backup round trip`() {
        val encoded = FormBackupCodec.encode(
            payload = samplePayload().copy(
                appSettings = AppSettings(soundOnTimerEnd = false),
                onboardingCompleted = true,
            ),
            dbSchemaVersion = 5,
            exportedAtMs = 1_700_000_500_000L,
        )
        val decoded = FormBackupCodec.decodeAndValidate(encoded, maxSupportedDbSchemaVersion = 5).getOrThrow()
        assertEquals(false, decoded.envelope.payload.appSettings.soundOnTimerEnd)
        assertEquals(true, decoded.envelope.payload.onboardingCompleted)
    }
}
