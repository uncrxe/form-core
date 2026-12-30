package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PersonalRecordInfo
import com.formcore.core.model.SetType
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class StatisticsEngineTest {

    private val today = LocalDate.of(2026, 11, 25)
    private val nowMs = today.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun benchSession(
        id: String,
        date: String,
        weightKg: Double,
        reps: Int,
        durationMinutes: Int = 50,
        status: WorkoutSessionStatus = WorkoutSessionStatus.COMPLETED,
        prs: List<PersonalRecordInfo> = emptyList(),
    ): WorkoutSession = WorkoutSession(
        id = id,
        programId = "prog_1",
        programName = "Силовая база",
        name = "Жим и спина",
        date = date,
        startTime = "18:00",
        durationMinutes = durationMinutes,
        durationSeconds = durationMinutes * 60,
        bodyWeightKgAtWorkout = 80.0,
        status = status,
        completedAt = nowMs - 1_000L,
        personalRecords = prs,
        exercises = listOf(
            WorkoutExercise(
                id = "${id}_ex_bench",
                exerciseId = "bench_press",
                name = "Жим лёжа",
                targetMuscle = MuscleGroup.CHEST_MID,
                secondaryMuscles = listOf("triceps", "front_delts"),
                sets = listOf(
                    ExerciseSet(setNumber = 1, weightKg = weightKg, reps = reps, rir = 2, completed = true),
                    ExerciseSet(setNumber = 2, weightKg = weightKg, reps = reps, rir = 1, completed = true),
                    // Incomplete set must not be counted
                    ExerciseSet(setNumber = 3, weightKg = weightKg, reps = reps, completed = false),
                ),
            ),
        ),
    )

    @Test
    fun `empty history produces zeroed metrics without crashing`() {
        val snapshot = StatisticsEngine.computeStatistics(
            workoutSessions = emptyList(),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 80.0),
            period = StatisticsPeriod.DAYS_30,
            today = today,
            nowMs = nowMs,
        )

        assertEquals(0, snapshot.strengthSummary.completedWorkoutsCount)
        assertEquals(0, snapshot.strengthSummary.completedSetsCount)
        assertEquals(0, snapshot.strengthSummary.completedRepsCount)
        assertEquals(0, snapshot.strengthSummary.totalVolumeKg)
        assertEquals(0, snapshot.strengthSummary.totalDurationMinutes)
        assertEquals(0, snapshot.strengthSummary.avgDurationMinutes)
        assertEquals(0, snapshot.sportSummary.completedSportCount)
        assertEquals(0, snapshot.sportSummary.totalLoadUnits)
        assertTrue(snapshot.personalRecords.isEmpty())
        assertTrue(snapshot.availableExercises.isEmpty())
        assertEquals(0, snapshot.totalAllTimeCompletedCount)
        assertEquals(8, snapshot.weeklyDynamics.size)
        assertEquals(6, snapshot.monthlyDynamics.size)
    }

    @Test
    fun `excludes IN_PROGRESS and SKIPPED strength sessions and non-completed or REST sport sessions`() {
        val completed = benchSession(id = "s_completed", date = "2026-11-24", weightKg = 100.0, reps = 10, durationMinutes = 40)
        val inProgress = benchSession(
            id = "s_draft",
            date = "2026-11-25",
            weightKg = 200.0,
            reps = 20,
            durationMinutes = 90,
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val skipped = benchSession(
            id = "s_skipped",
            date = "2026-11-23",
            weightKg = 150.0,
            reps = 15,
            durationMinutes = 60,
            status = WorkoutSessionStatus.SKIPPED,
        )

        val completedRun = SportSession(
            id = "sport_run",
            sportType = SportType.RUNNING,
            title = "Пробежка",
            date = "2026-11-24",
            plannedDurationMinutes = 30,
            actualDurationMinutes = 35,
            rpe = 6,
            status = SportSessionStatus.COMPLETED,
            completedAt = nowMs - 2_000L,
        )
        val plannedBox = SportSession(
            id = "sport_plan",
            sportType = SportType.BOXING,
            title = "Бокс план",
            date = "2026-11-25",
            plannedDurationMinutes = 60,
            status = SportSessionStatus.PLANNED,
        )
        val restDay = SportSession(
            id = "sport_rest",
            sportType = SportType.REST,
            title = "День отдыха",
            date = "2026-11-22",
            plannedDurationMinutes = 0,
            status = SportSessionStatus.COMPLETED,
        )

        val snap = StatisticsEngine.computeStatistics(
            workoutSessions = listOf(completed, inProgress, skipped),
            sportSessions = listOf(completedRun, plannedBox, restDay),
            userProfile = UserProfile(weightKg = 80.0),
            period = StatisticsPeriod.ALL,
            today = today,
            nowMs = nowMs,
        )

        // Strength totals must include ONLY `completed` (2 sets * 100kg * 10 = 2000kg)
        assertEquals(1, snap.strengthSummary.completedWorkoutsCount)
        assertEquals(2, snap.strengthSummary.completedSetsCount)
        assertEquals(20, snap.strengthSummary.completedRepsCount)
        assertEquals(2000, snap.strengthSummary.totalVolumeKg)
        assertEquals(40, snap.strengthSummary.totalDurationMinutes)

        // Sport load must NOT be mixed into totalVolumeKg, and only completedRun counts
        assertEquals(1, snap.sportSummary.completedSportCount)
        assertEquals(35, snap.sportSummary.totalDurationMinutes)
        assertTrue(snap.sportSummary.totalLoadUnits > 0)

        // History feed must also exclude IN_PROGRESS, SKIPPED, PLANNED, REST
        val feed = StatisticsEngine.buildHistoryFeed(
            workoutSessions = listOf(completed, inProgress, skipped),
            sportSessions = listOf(completedRun, plannedBox, restDay),
            userProfile = UserProfile(weightKg = 80.0),
            today = today,
        )
        assertEquals(2, feed.size)
        assertTrue(feed.any { it is HistoryEntryItem.Strength && it.session.id == "s_completed" })
        assertTrue(feed.any { it is HistoryEntryItem.Sport && it.session.id == "sport_run" })
    }

    @Test
    fun `bodyweight plus added weight computes CoreMath bodyweight equivalent plus extra weight`() {
        val weightedPullups = WorkoutSession(
            id = "s_bw_pullups",
            name = "Турник с доп. весом",
            date = "2026-11-24",
            startTime = "10:00",
            durationMinutes = 30,
            bodyWeightKgAtWorkout = 80.0, // CoreMath 0.5 * 80 = 40 kg BW equivalent
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_pu",
                    exerciseId = "pullups_weighted",
                    name = "Подтягивания с весом",
                    targetMuscle = MuscleGroup.LATS,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.PULLUP_BAR,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 10.0, reps = 10, completed = true),
                    ),
                ),
            ),
        )

        val snap = StatisticsEngine.computeStatistics(
            workoutSessions = listOf(weightedPullups),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 70.0), // session bodyWeightKgAtWorkout 80.0 takes precedence
            period = StatisticsPeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
        )

        // (40 + 10) * 10 = 500 kg
        assertEquals(500, snap.strengthSummary.totalVolumeKg)
        assertEquals(1, snap.strengthSummary.completedSetsCount)
        assertEquals(10, snap.strengthSummary.completedRepsCount)
    }

    @Test
    fun `period filtering separates 7d, 30d, 90d and all-time accurately`() {
        val w2d = benchSession("w_2d", "2026-11-23", weightKg = 80.0, reps = 10, durationMinutes = 40) // 1600 kg
        val w20d = benchSession("w_20d", "2026-11-05", weightKg = 90.0, reps = 10, durationMinutes = 50) // 1800 kg
        val w60d = benchSession("w_60d", "2026-09-26", weightKg = 100.0, reps = 10, durationMinutes = 60) // 2000 kg
        val w120d = benchSession("w_120d", "2026-07-28", weightKg = 70.0, reps = 10, durationMinutes = 30) // 1400 kg
        val all = listOf(w2d, w20d, w60d, w120d)

        val s7 = StatisticsEngine.computeStatistics(all, emptyList(), null, period = StatisticsPeriod.DAYS_7, today = today, nowMs = nowMs)
        assertEquals(1, s7.strengthSummary.completedWorkoutsCount)
        assertEquals(1600, s7.strengthSummary.totalVolumeKg)

        val s30 = StatisticsEngine.computeStatistics(all, emptyList(), null, period = StatisticsPeriod.DAYS_30, today = today, nowMs = nowMs)
        assertEquals(2, s30.strengthSummary.completedWorkoutsCount)
        assertEquals(3400, s30.strengthSummary.totalVolumeKg)

        val s90 = StatisticsEngine.computeStatistics(all, emptyList(), null, period = StatisticsPeriod.DAYS_90, today = today, nowMs = nowMs)
        assertEquals(3, s90.strengthSummary.completedWorkoutsCount)
        assertEquals(5400, s90.strengthSummary.totalVolumeKg)

        val sAll = StatisticsEngine.computeStatistics(all, emptyList(), null, period = StatisticsPeriod.ALL, today = today, nowMs = nowMs)
        assertEquals(4, sAll.strengthSummary.completedWorkoutsCount)
        assertEquals(6800, sAll.strengthSummary.totalVolumeKg)
        assertNull(sAll.previousPeriodComparison)
        assertNotNull(s30.previousPeriodComparison)
    }

    @Test
    fun `personal records and progression compute Epley 1RM and bodyweight-only reps properly`() {
        val s1 = benchSession(
            id = "s1",
            date = "2026-11-10",
            weightKg = 80.0,
            reps = 8,
        )
        val s2 = benchSession(
            id = "s2",
            date = "2026-11-24",
            weightKg = 100.0,
            reps = 5,
            prs = listOf(
                PersonalRecordInfo(
                    exerciseName = "Жим лёжа",
                    recordType = "weight",
                    weightKg = 100.0,
                    reps = 5,
                    date = "2026-11-24",
                    isNew = true,
                ),
            ),
        )
        val pushupSession = WorkoutSession(
            id = "s_push",
            name = "Отжимания",
            date = "2026-11-25",
            startTime = "09:00",
            durationMinutes = 20,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_push",
                    exerciseId = "pushups",
                    name = "Отжимания от пола",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.BODYWEIGHT,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = null, reps = 25, setType = SetType.WORKING, completed = true),
                    ),
                ),
            ),
        )

        val prs = StatisticsEngine.computePersonalRecords(
            workoutSessions = listOf(s1, s2, pushupSession),
            userProfile = UserProfile(weightKg = 80.0),
        )

        val benchPr = prs.first { it.exerciseName == "Жим лёжа" }
        assertEquals(100.0, benchPr.bestWeightKg!!, 0.01)
        assertEquals(5, benchPr.bestRepsAtWeight)
        // Epley(100, 5) = 100 * (1 + 5/30) = 116.7
        assertEquals(116.7, benchPr.estimated1RMKg!!, 0.1)
        assertEquals("2026-11-24", benchPr.recordDate)
        assertNotNull(benchPr.latestPrBadge)

        val pushPr = prs.first { it.exerciseName == "Отжимания от пола" }
        assertTrue(pushPr.isBodyweightOnly)
        assertNull(pushPr.bestWeightKg)
        assertEquals(25, pushPr.bestReps)
        assertNull(pushPr.estimated1RMKg)

        val progression = StatisticsEngine.getExerciseProgression(
            exerciseName = "Жим лёжа",
            workoutSessions = listOf(s2, s1), // unsorted input should still return chronological ASC
            userProfile = UserProfile(weightKg = 80.0),
        )
        assertEquals(2, progression.size)
        assertEquals("2026-11-10", progression[0].fullDate)
        assertEquals(80.0, progression[0].maxWeightKg, 0.01)
        assertEquals("2026-11-24", progression[1].fullDate)
        assertEquals(100.0, progression[1].maxWeightKg, 0.01)
    }

    @Test
    fun `history feed filters by activity type, sport type, search query and sorts reliably`() {
        val w1 = benchSession("w1", "2026-11-20", weightKg = 80.0, reps = 10, durationMinutes = 35) // 1600 kg
        val w2 = benchSession("w2", "2026-11-24", weightKg = 100.0, reps = 10, durationMinutes = 55) // 2000 kg
        val run = SportSession(
            id = "sp1",
            sportType = SportType.RUNNING,
            title = "Утренний кросс",
            date = "2026-11-23",
            plannedDurationMinutes = 40,
            actualDurationMinutes = 45,
            intensity = ActivityIntensity.MEDIUM,
            status = SportSessionStatus.COMPLETED,
            completedAt = nowMs - 5_000L,
        )
        val box = SportSession(
            id = "sp2",
            sportType = SportType.BOXING,
            title = "Спарринги",
            date = "2026-11-25",
            plannedDurationMinutes = 60,
            actualDurationMinutes = 60,
            rpe = 8,
            status = SportSessionStatus.COMPLETED,
            completedAt = nowMs - 1_000L,
        )

        // Default ALL, DATE_DESC
        val allDesc = StatisticsEngine.buildHistoryFeed(
            workoutSessions = listOf(w1, w2),
            sportSessions = listOf(run, box),
            userProfile = null,
            today = today,
        )
        assertEquals(listOf("sport_sp2", "strength_w2", "sport_sp1", "strength_w1"), allDesc.map { it.id })

        // Filter SPORT + RUNNING
        val onlyRunning = StatisticsEngine.buildHistoryFeed(
            workoutSessions = listOf(w1, w2),
            sportSessions = listOf(run, box),
            userProfile = null,
            activityFilter = HistoryActivityFilter.SPORT,
            selectedSportType = SportType.RUNNING,
            today = today,
        )
        assertEquals(1, onlyRunning.size)
        assertEquals("sport_sp1", onlyRunning[0].id)

        // Search by exercise name
        val searchBench = StatisticsEngine.buildHistoryFeed(
            workoutSessions = listOf(w1, w2),
            sportSessions = listOf(run, box),
            userProfile = null,
            searchQuery = "жим лёжа",
            sortOrder = HistorySortOrder.VOLUME_DESC,
            today = today,
        )
        assertEquals(listOf("strength_w2", "strength_w1"), searchBench.map { it.id })

        // Sort by DURATION_DESC
        val byDuration = StatisticsEngine.buildHistoryFeed(
            workoutSessions = listOf(w1, w2),
            sportSessions = listOf(run, box),
            userProfile = null,
            sortOrder = HistorySortOrder.DURATION_DESC,
            today = today,
        )
        assertEquals(listOf("sport_sp2", "strength_w2", "sport_sp1", "strength_w1"), byDuration.map { it.id })
    }

    @Test
    fun `exercise progression does not merge distinct custom exercises sharing substring`() {
        val shortName = WorkoutSession(
            id = "s_short",
            name = "Day 1",
            date = "2026-11-20",
            startTime = "10:00",
            durationMinutes = 40,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1",
                    exerciseId = "custom_press_flat",
                    name = "Custom Press",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 10, completed = true)),
                ),
            ),
        )
        val longerName = shortName.copy(
            id = "s_long",
            date = "2026-11-24",
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_2",
                    exerciseId = "custom_press_incline_machine",
                    name = "Custom Press Incline Machine",
                    targetMuscle = MuscleGroup.CHEST_UPPER,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 90.0, reps = 10, completed = true)),
                ),
            ),
        )

        val points = StatisticsEngine.getExerciseProgression(
            exerciseName = "Custom Press",
            workoutSessions = listOf(shortName, longerName),
            userProfile = null,
        )

        assertEquals(1, points.size)
        assertEquals("s_short", points.single().sessionId)
    }

    @Test
    fun `muscle category summaries do not double-count parent and child muscles or rear delt aliases`() {
        val session = WorkoutSession(
            id = "s_dedup",
            name = "Верх тела",
            date = "2026-11-24",
            startTime = "18:00",
            durationMinutes = 45,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = nowMs - 1_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_bench",
                    exerciseId = "bench_press",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    secondaryMuscles = listOf("triceps", "front_delts"),
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true),
                        ExerciseSet(setNumber = 2, weightKg = 100.0, reps = 10, completed = true),
                    ),
                ),
                WorkoutExercise(
                    id = "ex_face_pull",
                    exerciseId = "cable_face_pull",
                    name = "Тяга каната к лицу (Face Pull)",
                    targetMuscle = MuscleGroup.REAR_DELTS_CAMEL,
                    secondaryMuscles = listOf("traps", "shoulders"),
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 30.0, reps = 10, completed = true),
                    ),
                ),
            ),
        )

        val snap = StatisticsEngine.computeStatistics(
            workoutSessions = listOf(session),
            sportSessions = emptyList(),
            userProfile = UserProfile(weightKg = 80.0),
            period = StatisticsPeriod.DAYS_7,
            today = today,
            nowMs = nowMs,
        )

        val chest = snap.muscleCategorySummaries.first { it.id == "chest" }
        val shoulders = snap.muscleCategorySummaries.first { it.id == "shoulders" }
        val arms = snap.muscleCategorySummaries.first { it.id == "arms" }
        val back = snap.muscleCategorySummaries.first { it.id == "back" }

        // Bench press (2000 kg, 2 sets) must NOT be doubled by CHEST + CHEST_MID
        assertEquals(2000, chest.totalVolumeKg)
        assertEquals(2, chest.totalSets)

        // Shoulders: bench secondary (2000 * 0.45 = 900, 2 sets) + face pull primary (300, 1 set) = 1200, 3 sets
        // Previously inflated to ~2700+ due to SHOULDERS + REAR_DELTS + REAR_DELTS_CAMEL
        assertEquals(1200, shoulders.totalVolumeKg)
        assertEquals(3, shoulders.totalSets)

        // Arms: bench secondary triceps (2000 * 0.45 = 900, 2 sets)
        assertEquals(900, arms.totalVolumeKg)
        assertEquals(2, arms.totalSets)

        // Back: face pull secondary traps (300 * 0.45 = 135, 1 set) counted once
        assertEquals(135, back.totalVolumeKg)
        assertEquals(1, back.totalSets)
    }
}
