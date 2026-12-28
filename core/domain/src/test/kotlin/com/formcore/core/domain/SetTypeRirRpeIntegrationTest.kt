package com.formcore.core.domain

import com.formcore.core.model.AppSettings
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MesocyclePhase
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeekLoadTier
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class SetTypeRirRpeIntegrationTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `SetEffortMath validates bounds, preserves nullable fields, and surfaces non-blocking consistency hint`() {
        assertNull(SetEffortMath.sanitizeRir(null))
        assertNull(SetEffortMath.sanitizeRir(-1))
        assertNull(SetEffortMath.sanitizeRir(11))
        assertEquals(0, SetEffortMath.sanitizeRir(0))
        assertEquals(10, SetEffortMath.sanitizeRir(10))

        assertNull(SetEffortMath.sanitizeRpe(null))
        assertNull(SetEffortMath.sanitizeRpe(0))
        assertNull(SetEffortMath.sanitizeRpe(11))
        assertEquals(1, SetEffortMath.sanitizeRpe(1))
        assertEquals(10, SetEffortMath.sanitizeRpe(10))

        // Only entered fields stay populated; implied helpers never overwrite ExerciseSet
        val rirOnly = ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 8, rir = 2, rpe = null, completed = true)
        assertNull(rirOnly.rpe)
        assertEquals(8, SetEffortMath.impliedRpeFromRir(requireNotNull(rirOnly.rir)))
        assertEquals(2, SetEffortMath.resolveEffectiveRir(rirOnly.rir, rirOnly.rpe))
        assertEquals(8, SetEffortMath.resolveEffectiveRpe(rirOnly.rir, rirOnly.rpe))
        assertEquals(
            "Ориентир: RIR 2 ≈ RPE 8",
            SetEffortMath.consistencyHintRu(rirOnly.setType, rirOnly.rir, rirOnly.rpe),
        )
        assertEquals(
            "Ориентир: RPE 8 ≈ RIR 2",
            SetEffortMath.consistencyHintRu(SetType.WORKING, rir = null, rpe = 8),
        )
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = null, rpe = null))

        // Significant mismatch (RIR 9 -> implied RPE 1, entered RPE 9 => diff 8 >= 3)
        assertTrue(SetEffortMath.isSignificantMismatch(rir = 9, rpe = 9))
        assertNotNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = 9, rpe = 9))
        assertFalse(SetEffortMath.isSignificantMismatch(rir = 2, rpe = 8))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = 2, rpe = 8))

        // Boundary conversions
        assertEquals(10, SetEffortMath.impliedRpeFromRir(0))
        assertEquals(1, SetEffortMath.impliedRpeFromRir(10))
        assertEquals(9, SetEffortMath.impliedRirFromRpe(1))
        assertEquals(0, SetEffortMath.impliedRirFromRpe(10))

        // FAILURE warning must take priority over generic RIR/RPE mismatch hint
        assertEquals(
            "Подход до отказа обычно соответствует RIR 0 / RPE 9–10",
            SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 8, rpe = 10),
        )
        assertEquals(
            "Подход до отказа обычно соответствует RIR 0 / RPE 9–10",
            SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 0, rpe = 7),
        )
        assertEquals(
            "Подход до отказа обычно соответствует RIR 0 / RPE 9–10",
            SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = null, rpe = 8),
        )
        assertEquals(
            "Подход до отказа обычно соответствует RIR 0 / RPE 9–10",
            SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 1, rpe = null),
        )
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 0, rpe = 10))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 0, rpe = 9))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = null, rpe = 10))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = null, rpe = 9))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 0, rpe = null))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = -1, rpe = 10))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 11, rpe = 10))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 0, rpe = 0))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = 0, rpe = 11))
        assertNull(SetEffortMath.consistencyHintRu(SetType.FAILURE, rir = null, rpe = null))

        // Out-of-range values are ignored rather than coerced into spurious hints
        assertFalse(SetEffortMath.isSignificantMismatch(rir = -1, rpe = 10))
        assertFalse(SetEffortMath.isSignificantMismatch(rir = 11, rpe = 1))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = -1, rpe = null))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = -1, rpe = 10))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = 11, rpe = null))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = 11, rpe = 8))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = null, rpe = 0))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = 2, rpe = 0))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = null, rpe = 11))
        assertNull(SetEffortMath.consistencyHintRu(SetType.WORKING, rir = 2, rpe = 11))
    }

    @Test
    fun `ActiveWorkoutEngine and EditWorkoutSessionEngine allow editing RIR, RPE, SetType before and after completion`() {
        val initial = listOf(
            WorkoutExercise(
                id = "ex_1",
                exerciseId = "barbell_bench_press_flat",
                name = "Жим штанги лёжа",
                targetMuscle = MuscleGroup.CHEST,
                requiredEquipment = EquipmentCategory.BARBELL,
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = 40.0, reps = 10, completed = false),
                    ExerciseSet(setNumber = 2, weightKg = 80.0, reps = 8, completed = false),
                ),
            ),
        )

        var updated = ActiveWorkoutEngine.updateSetType(initial, 0, 0, SetType.WARMUP)
        updated = ActiveWorkoutEngine.updateSetRir(updated, 0, 0, 5)
        updated = ActiveWorkoutEngine.updateSetRpe(updated, 0, 0, 5)

        val completedOutcome = ActiveWorkoutEngine.toggleSetCompleted(updated, 0, 0) as SetToggleOutcome.Updated
        assertTrue(completedOutcome.exercises[0].sets[0].completed)

        // Edit completed set 0 directly (change to DROP_SET, weight 85, reps 9, rir 1, rpe 9)
        var editedAfterDone = ActiveWorkoutEngine.updateSetWeight(completedOutcome.exercises, 0, 0, 85.0)
        editedAfterDone = ActiveWorkoutEngine.updateSetReps(editedAfterDone, 0, 0, 9)
        editedAfterDone = ActiveWorkoutEngine.updateSetType(editedAfterDone, 0, 0, SetType.DROP_SET)
        editedAfterDone = ActiveWorkoutEngine.updateSetRir(editedAfterDone, 0, 0, 1)
        editedAfterDone = ActiveWorkoutEngine.updateSetRpe(editedAfterDone, 0, 0, 9)

        val set0 = editedAfterDone[0].sets[0]
        assertTrue(set0.completed)
        assertEquals(85.0, set0.weightKg!!, 0.01)
        assertEquals(9, set0.reps)
        assertEquals(SetType.DROP_SET, set0.setType)
        assertEquals(1, set0.rir)
        assertEquals(9, set0.rpe)
        // Untouched set 1 must remain empty
        assertNull(editedAfterDone[0].sets[1].rir)
        assertNull(editedAfterDone[0].sets[1].rpe)

        // Test EditWorkoutSessionEngine.isDirty & updateSetRir/updateSetRpe/updateSetType
        val completedSession = WorkoutSession(
            id = "sess_1",
            name = "Грудь",
            date = "2026-11-24",
            startTime = "10:00",
            durationMinutes = 40,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                editedAfterDone[0].copy(
                    sets = listOf(
                        set0,
                        editedAfterDone[0].sets[1].copy(completed = true, setType = SetType.FAILURE, rir = 0, rpe = 10),
                    ),
                ),
            ),
        )
        val draft = EditWorkoutSessionEngine.createDraft(completedSession).getOrThrow()
        assertFalse(EditWorkoutSessionEngine.isDirty(completedSession, draft))

        val rirChanged = EditWorkoutSessionEngine.updateSetRir(draft, 0, 1, 2)
        assertTrue(EditWorkoutSessionEngine.isDirty(completedSession, rirChanged))

        val rpeChanged = EditWorkoutSessionEngine.updateSetRpe(draft, 0, 1, 8)
        assertTrue(EditWorkoutSessionEngine.isDirty(completedSession, rpeChanged))

        val typeChanged = EditWorkoutSessionEngine.updateSetType(draft, 0, 1, SetType.AMRAP)
        assertTrue(EditWorkoutSessionEngine.isDirty(completedSession, typeChanged))
    }

    @Test
    fun `warmup sets are excluded while all working SetTypes count once without double counting across engines`() {
        val zone = ZoneId.of("UTC")
        val today = LocalDate.of(2026, 11, 25)
        val nowMs = today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

        // Heavy warmup (200kg) must NEVER pollute PRs, volume, muscle load, progression, or safety baseline
        val exercises = listOf(
            WorkoutExercise(
                id = "ex_bench",
                exerciseId = "barbell_bench_press_flat",
                name = "Жим штанги лёжа",
                targetMuscle = MuscleGroup.CHEST_MID,
                secondaryMuscles = listOf("triceps"),
                sets = listOf(
                    ExerciseSet(1, weightKg = 200.0, reps = 10, completed = true, setType = SetType.WARMUP, rir = 4, rpe = 6),
                    ExerciseSet(2, weightKg = 100.0, reps = 5, completed = true, setType = SetType.WORKING, rir = 2, rpe = 8),
                    ExerciseSet(3, weightKg = 90.0, reps = 6, completed = true, setType = SetType.DROP_SET, rir = 1, rpe = 9),
                    ExerciseSet(4, weightKg = 80.0, reps = 8, completed = true, setType = SetType.FAILURE, rir = 0, rpe = 10),
                    ExerciseSet(5, weightKg = 70.0, reps = 10, completed = true, setType = SetType.AMRAP, rir = 0, rpe = 10),
                    ExerciseSet(6, weightKg = 60.0, reps = 10, completed = true, setType = SetType.BACK_OFF, rir = 3, rpe = 7),
                    ExerciseSet(7, weightKg = 50.0, reps = 10, completed = true, setType = null), // legacy null counts as WORKING
                ),
            ),
        )

        val metrics = CoreMath.calculateWorkoutMetrics(exercises, userBodyWeightKg = 80.0)
        // Working sets = sets 2..7 => 6 sets, reps = 5+6+8+10+10+10 = 49
        // Working volume = 500 + 540 + 640 + 700 + 600 + 500 = 3480 kg
        assertEquals(6, metrics.completedSets)
        assertEquals(49, metrics.totalReps)
        assertEquals(3480, metrics.totalVolumeKg)

        val finalized = ActiveWorkoutEngine.finalizeCompletedSession(
            draft = WorkoutSession(
                id = "draft_all_types",
                name = "Типы подходов",
                date = "2026-11-25",
                startTime = "17:00",
                startTimestamp = nowMs - 3_600_000L,
                durationMinutes = 60,
                exercises = exercises,
                status = WorkoutSessionStatus.IN_PROGRESS,
            ),
            historicalSessions = emptyList(),
            profileWeightKg = 80.0,
            endTimestampMs = nowMs,
            endTimeFormatted = "18:00",
        ).getOrThrow()

        assertEquals(6, finalized.completedSets)
        assertEquals(49, finalized.totalReps)
        assertEquals(3480.0, finalized.totalVolumeKg, 0.01)
        // First session against empty history has 1 PR if best weight excluded warmup (100kg vs 200kg warmup)
        val prs = ActiveWorkoutEngine.detectPersonalRecords(
            exercises = exercises,
            historicalSessions = listOf(
                finalized.copy(
                    id = "prev",
                    date = "2026-11-20",
                    exercises = listOf(
                        exercises[0].copy(
                            sets = listOf(ExerciseSet(1, weightKg = 95.0, reps = 5, completed = true)),
                        ),
                    ),
                ),
            ),
            workoutDate = "2026-11-25",
        )
        assertEquals(100.0, prs.single().weightKg!!, 0.01)

        // StatisticsEngine PR & Progression exclude 200kg warmup
        val stats = StatisticsEngine.computeStatistics(
            workoutSessions = listOf(finalized),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 80.0),
            period = StatisticsPeriod.ALL,
            today = today,
            nowMs = nowMs,
        )
        assertEquals(6, stats.strengthSummary.completedSetsCount)
        assertEquals(3480, stats.strengthSummary.totalVolumeKg)
        assertEquals(100.0, stats.personalRecords.single().bestWeightKg!!, 0.01)

        val progression = StatisticsEngine.getExerciseProgression(
            exerciseName = "Жим штанги лёжа",
            workoutSessions = listOf(finalized),
            userProfile = UserProfile(weightKg = 80.0),
        )
        assertEquals(100.0, progression.single().maxWeightKg, 0.01)
        assertEquals(3480, progression.single().volumeKg)
        assertEquals(6, progression.single().setsCount)
        assertEquals(7, progression.single().setsDetails.size)

        // MuscleLoadEngine excludes warmup from tonnage and setsCount
        val muscleStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = listOf(finalized),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 80.0),
            period = MusclePeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
            zoneId = zone,
        )
        val chest = muscleStats.getValue(MuscleGroup.CHEST_MID)
        assertEquals(3480, chest.weeklyTonnageKg)
        assertEquals(6, chest.setsCount)

        // AdaptiveLoadEngine skips warmup (RPE 6) and averages working set RPEs (8,9,10,10,7 -> 8.8)
        val norm = AdaptiveLoadEngine.normalizeStrengthSessionLoad(finalized, today)
        assertNotNull(norm)
        assertEquals(8.8, norm!!.effectiveRpe!!, 0.01)
        assertFalse(norm.isEstimatedEffort)
        assertTrue(norm.isHighIntensity)
        assertTrue(norm.normalizedUnits > 0)
    }

    @Test
    fun `high RIR or low RPE alone does not auto-increase weight in ProgressionEngine`() {
        val now = LocalDate.of(2026, 4, 20)
        val historySession = WorkoutSession(
            id = "s1",
            programId = "prog_1",
            name = "Тренировка",
            date = "2026-04-17",
            startTime = "18:00",
            durationMinutes = 45,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = LocalDate.of(2026, 4, 17).toEpochDay() * 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1",
                    exerciseId = "chest_barbell_bench_press",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(
                        ExerciseSet(1, weightKg = 80.0, reps = 8, rir = 5, rpe = 5, completed = true, setType = SetType.WORKING),
                        ExerciseSet(2, weightKg = 80.0, reps = 8, rir = 5, rpe = 5, completed = true, setType = SetType.WORKING),
                        ExerciseSet(3, weightKg = 80.0, reps = 8, rir = 5, rpe = 5, completed = true, setType = SetType.WORKING),
                    ),
                ),
            ),
        )
        val template = ProgramExerciseTemplate(
            exerciseId = "chest_barbell_bench_press",
            name = "Жим штанги лёжа",
            targetMuscle = MuscleGroup.CHEST,
            requiredEquipment = EquipmentCategory.BARBELL,
            sets = 3,
            reps = 8,
            repsMin = 8,
            repsMax = 10,
            restSeconds = 120,
        )
        val snapshot = StartingWeightSnapshot(
            profile = UserProfile(weightKg = 80.0),
            userParameters = UserFitnessParameters(goal = "Набор мышечной массы", level = "Средний"),
            sessions = listOf(historySession),
            equipmentList = DEFAULT_EQUIPMENT_LIST,
        )

        val doubleRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = template,
            progression = ProgressionConfig(strategy = ProgressionStrategy.DOUBLE_PROGRESSION),
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = snapshot,
            now = now,
        )
        assertEquals(80.0, doubleRec.recommendedWeightKg, 0.001)
        assertFalse(doubleRec.actionType == ProgressionActionType.INCREASE_WEIGHT)

        val moderateWaveWeek = MesocycleWeekPrescription(
            weekNumber = 1,
            phase = MesocyclePhase.ACCUMULATION,
            intensityMultiplier = 1.0,
            volumeMultiplier = 1.0,
            repShift = 0,
            restMultiplier = 1.0,
            targetRir = 2,
            isDeload = false,
            headlineRu = "Волна 1",
            notesRu = "Накопление",
            loadTier = WeekLoadTier.MEDIUM,
        )
        val waveRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = template,
            progression = ProgressionConfig(strategy = ProgressionStrategy.WAVE_PERCENT),
            weekPrescription = moderateWaveWeek,
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = snapshot,
            now = now,
        )
        assertEquals(80.0, waveRec.recommendedWeightKg, 0.001)
        assertFalse(waveRec.actionType == ProgressionActionType.INCREASE_WEIGHT)

        val underRepMinSnapshot = snapshot.copy(
            sessions = listOf(
                historySession.copy(
                    id = "s2",
                    exercises = listOf(
                        historySession.exercises.single().copy(
                            sets = historySession.exercises.single().sets.map { it.copy(reps = 7) },
                        ),
                    ),
                ),
            ),
        )
        val waveUnderRepMinRec = ProgressionEngine.recommendExercise(
            dayId = "d1",
            dayName = "День 1",
            exerciseIndex = 0,
            exercise = template,
            progression = ProgressionConfig(strategy = ProgressionStrategy.WAVE_PERCENT),
            compoundStepKg = 2.5,
            isolationStepKg = 1.25,
            snapshot = underRepMinSnapshot,
            now = now,
        )
        assertEquals(80.0, waveUnderRepMinRec.recommendedWeightKg, 0.001)
        assertFalse(waveUnderRepMinRec.actionType == ProgressionActionType.INCREASE_WEIGHT)
    }

    @Test
    fun `legacy JSON decodes safely with nullable RIR and RPE and FormBackupCodec validates effort bounds`() {
        val legacyJson = """
            [
              {
                "setNumber": 1,
                "weightKg": 75.0,
                "reps": 8,
                "completed": true
              }
            ]
        """.trimIndent()
        val decodedSets = json.decodeFromString<List<ExerciseSet>>(legacyJson)
        assertEquals(1, decodedSets.size)
        assertNull(decodedSets[0].rir)
        assertNull(decodedSets[0].rpe)
        assertEquals(SetType.WORKING, decodedSets[0].setType)

        // Repeat workout clears RIR and RPE while retaining SetType
        val source = WorkoutSession(
            id = "src_1",
            name = "Спина",
            date = "2026-11-20",
            startTime = "10:00",
            durationMinutes = 40,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1",
                    exerciseId = "lat_pulldown",
                    name = "Тяга верхнего блока",
                    targetMuscle = MuscleGroup.LATS,
                    sets = listOf(
                        ExerciseSet(1, weightKg = 40.0, reps = 12, rir = 4, rpe = 6, setType = SetType.WARMUP, completed = true),
                        ExerciseSet(2, weightKg = 65.0, reps = 8, rir = 0, rpe = 10, setType = SetType.FAILURE, completed = true),
                    ),
                ),
            ),
        )
        val repeated = ActiveWorkoutEngine.createRepeatedWorkoutSession(
            source = source,
            todayDateIso = "2026-11-25",
            startTimeHHmm = "11:00",
            nowMs = 1_700_000_000_000L,
        )
        assertNull(repeated.exercises[0].sets[0].rir)
        assertNull(repeated.exercises[0].sets[0].rpe)
        assertEquals(SetType.WARMUP, repeated.exercises[0].sets[0].setType)
        assertNull(repeated.exercises[0].sets[1].rir)
        assertNull(repeated.exercises[0].sets[1].rpe)
        assertEquals(SetType.FAILURE, repeated.exercises[0].sets[1].setType)

        // Out-of-bounds RPE in backup rejected
        val invalidBackup = FormBackupCodec.encode(
            payload = FormBackupPayload(
                workoutSessions = listOf(
                    source.copy(
                        exercises = listOf(
                            source.exercises[0].copy(
                                sets = listOf(ExerciseSet(1, weightKg = 60.0, reps = 8, rir = 2, rpe = 11, completed = true)),
                            ),
                        ),
                    ),
                ),
                appSettings = AppSettings(),
            ),
            dbSchemaVersion = 5,
            exportedAtMs = 1_700_000_000_000L,
        )
        assertTrue(FormBackupCodec.decodeAndValidate(invalidBackup, maxSupportedDbSchemaVersion = 5).isFailure)
    }

    @Test
    fun `CsvWorkoutImporter parses all SetTypes, RIR, and RPE accurately`() {
        val csv = """
            title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,rir,rpe
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 10:00",,Barbell Bench Press,,,0,warmup,40,10,4,6
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 10:00",,Barbell Bench Press,,,1,normal,80,8,2,8
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 10:00",,Barbell Bench Press,,,2,dropset,60,10,1,9
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 10:00",,Barbell Bench Press,,,3,failure,60,12,0,10
        """.trimIndent()
        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csv,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = ZoneId.of("UTC"),
        ).getOrThrow()

        assertEquals(4, plan.addedSets)
        val session = plan.sessionsToInsert.single()
        // Warmup (40*10=400) excluded from session volume and completedSets:
        assertEquals(3, session.completedSets)
        assertEquals(1960.0, session.totalVolumeKg, 0.01)

        val sets = session.exercises.single().sets
        assertEquals(SetType.WARMUP, sets[0].setType)
        assertEquals(4, sets[0].rir)
        assertEquals(6, sets[0].rpe)
        assertEquals(SetType.WORKING, sets[1].setType)
        assertEquals(2, sets[1].rir)
        assertEquals(8, sets[1].rpe)
        assertEquals(SetType.DROP_SET, sets[2].setType)
        assertEquals(SetType.FAILURE, sets[3].setType)
    }

    @Test
    fun `out-of-range RIR and RPE sanitize to null across engines and CSV import`() {
        val exercises = listOf(
            WorkoutExercise(
                id = "ex_bounds",
                exerciseId = "barbell_bench_press_flat",
                name = "Жим штанги лёжа",
                targetMuscle = MuscleGroup.CHEST,
                sets = listOf(ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 8, completed = true)),
            ),
        )

        val activeOutOfBounds = ActiveWorkoutEngine.updateSetRpe(
            ActiveWorkoutEngine.updateSetRir(exercises, 0, 0, -1),
            0,
            0,
            0,
        )
        assertNull(activeOutOfBounds[0].sets[0].rir)
        assertNull(activeOutOfBounds[0].sets[0].rpe)

        val activeUpperOutOfBounds = ActiveWorkoutEngine.updateSetRpe(
            ActiveWorkoutEngine.updateSetRir(exercises, 0, 0, 11),
            0,
            0,
            11,
        )
        assertNull(activeUpperOutOfBounds[0].sets[0].rir)
        assertNull(activeUpperOutOfBounds[0].sets[0].rpe)

        val activeValidBounds = ActiveWorkoutEngine.updateSetRpe(
            ActiveWorkoutEngine.updateSetRir(exercises, 0, 0, 0),
            0,
            0,
            1,
        )
        assertEquals(0, activeValidBounds[0].sets[0].rir)
        assertEquals(1, activeValidBounds[0].sets[0].rpe)

        val completedSession = WorkoutSession(
            id = "sess_bounds",
            name = "Грудь",
            date = "2026-11-24",
            startTime = "10:00",
            durationMinutes = 30,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = exercises,
        )
        val draft = EditWorkoutSessionEngine.createDraft(completedSession).getOrThrow()
        val editedOutOfBounds = EditWorkoutSessionEngine.updateSetRpe(
            EditWorkoutSessionEngine.updateSetRir(draft, 0, 0, 11),
            0,
            0,
            11,
        )
        assertNull(editedOutOfBounds.exercises[0].sets[0].rir)
        assertNull(editedOutOfBounds.exercises[0].sets[0].rpe)

        val editedLowerOutOfBounds = EditWorkoutSessionEngine.updateSetRpe(
            EditWorkoutSessionEngine.updateSetRir(draft, 0, 0, -1),
            0,
            0,
            0,
        )
        assertNull(editedLowerOutOfBounds.exercises[0].sets[0].rir)
        assertNull(editedLowerOutOfBounds.exercises[0].sets[0].rpe)

        val csvWithInvalidAndBoundaryEffort = """
            title,start_time,end_time,description,exercise_title,superset_id,exercise_notes,set_index,set_type,weight_kg,reps,rir,rpe
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 09:40",,Barbell Bench Press,,,0,normal,80,8,-1,0
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 09:40",,Barbell Bench Press,,,1,normal,80,8,11,11
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 09:40",,Barbell Bench Press,,,2,normal,80,8,,
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 09:40",,Barbell Bench Press,,,3,failure,80,8,0,10
            Push,"14 Feb 2025, 09:00","14 Feb 2025, 09:40",,Barbell Bench Press,,,4,normal,80,8,10,1
        """.trimIndent()
        val plan = CsvWorkoutImporter.buildImportPlan(
            rawCsv = csvWithInvalidAndBoundaryEffort,
            existingSessions = emptyList(),
            existingCustomExercises = emptyList(),
            zoneId = ZoneId.of("UTC"),
        ).getOrThrow()
        val importedSets = plan.sessionsToInsert.single().exercises.single().sets
        assertEquals(5, importedSets.size)
        assertNull(importedSets[0].rir)
        assertNull(importedSets[0].rpe)
        assertNull(importedSets[1].rir)
        assertNull(importedSets[1].rpe)
        assertNull(importedSets[2].rir)
        assertNull(importedSets[2].rpe)
        assertEquals(SetType.FAILURE, importedSets[3].setType)
        assertEquals(0, importedSets[3].rir)
        assertEquals(10, importedSets[3].rpe)
        assertEquals(10, importedSets[4].rir)
        assertEquals(1, importedSets[4].rpe)
    }
}
