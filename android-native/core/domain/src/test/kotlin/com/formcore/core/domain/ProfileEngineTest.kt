package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ProfileEngineTest {

    private val today = LocalDate.of(2026, 11, 25)

    @Test
    fun `equipment presets apply expected items and inferEquipmentPreset recognizes presets while keeping custom dumbbell weights`() {
        val customized = DEFAULT_EQUIPMENT_LIST.map { item ->
            if (item.id == EquipmentCategory.DUMBBELLS_ADJUSTABLE) {
                item.copy(minWeightKg = 4.0, maxWeightKg = 40.0, weightStepKg = 2.5)
            } else {
                item
            }
        }

        val bwOnly = ProfileEngine.applyEquipmentPreset(customized, EquipmentPreset.BODYWEIGHT_ONLY)
        assertEquals(EquipmentPreset.BODYWEIGHT_ONLY, ProfileEngine.inferEquipmentPreset(bwOnly))
        assertEquals(listOf(EquipmentCategory.BODYWEIGHT), bwOnly.filter { it.selected }.map { it.id })

        val homeDumbbells = ProfileEngine.applyEquipmentPreset(customized, EquipmentPreset.HOME_DUMBBELLS)
        assertEquals(EquipmentPreset.HOME_DUMBBELLS, ProfileEngine.inferEquipmentPreset(homeDumbbells))
        val adj = homeDumbbells.first { it.id == EquipmentCategory.DUMBBELLS_ADJUSTABLE }
        assertTrue(adj.selected)
        assertEquals(4.0, adj.minWeightKg!!, 0.01)
        assertEquals(40.0, adj.maxWeightKg!!, 0.01)
        assertEquals(2.5, adj.weightStepKg!!, 0.01)

        val fullGym = ProfileEngine.applyEquipmentPreset(customized, EquipmentPreset.FULL_GYM)
        assertEquals(EquipmentPreset.FULL_GYM, ProfileEngine.inferEquipmentPreset(fullGym))
        assertEquals(DEFAULT_EQUIPMENT_LIST.size, fullGym.count { it.selected })

        val customTweaked = fullGym.map {
            if (it.id == EquipmentCategory.KETTLEBELLS) it.copy(selected = false, owned = false) else it
        }
        assertEquals(EquipmentPreset.CUSTOM, ProfileEngine.inferEquipmentPreset(customTweaked))
    }

    @Test
    fun `computeLifetimeStats ignores IN_PROGRESS, SKIPPED, and REST sessions and formats tonnage`() {
        val completed = WorkoutSession(
            id = "w1",
            name = "Сила грудь",
            date = "2026-11-24",
            startTime = "18:00",
            durationMinutes = 50,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_bench",
                    exerciseId = "bench_press",
                    name = "Жим штанги лежа",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true),
                        ExerciseSet(setNumber = 2, weightKg = 100.0, reps = 5, completed = true),
                        ExerciseSet(setNumber = 3, weightKg = 120.0, reps = 10, completed = false),
                    ),
                ),
            ),
        )
        val draft = completed.copy(
            id = "w_draft",
            date = "2026-11-25",
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val skipped = completed.copy(
            id = "w_skip",
            date = "2026-11-23",
            status = WorkoutSessionStatus.SKIPPED,
        )
        val run = SportSession(
            id = "sp_1",
            sportType = SportType.RUNNING,
            title = "Пробежка",
            date = "2026-11-25",
            plannedDurationMinutes = 30,
            actualDurationMinutes = 30,
            intensity = ActivityIntensity.MEDIUM,
            status = SportSessionStatus.COMPLETED,
        )
        val rest = SportSession(
            id = "sp_rest",
            sportType = SportType.REST,
            title = "Восстановление",
            date = "2026-11-22",
            plannedDurationMinutes = 0,
            status = SportSessionStatus.COMPLETED,
        )

        val stats = ProfileEngine.computeLifetimeStats(
            workoutSessions = listOf(completed, draft, skipped),
            sportSessions = listOf(run, rest),
            weeklySchedule = listOf(WeeklyScheduleDay(dayOfWeek = 1, dayName = "Вт", fullDayName = "Вторник")),
            rawActivityMap = emptyMap<String, CalendarDayStatus>(),
            userProfile = UserProfile(weightKg = 80.0),
            today = today,
        )

        assertEquals(1, stats.totalCompletedStrength)
        assertEquals(1, stats.totalCompletedSport)
        assertEquals(1500, stats.totalTonnageKg)
        assertEquals("1.5", stats.totalTonsFormatted)
        assertEquals(50, stats.avgDurationMinutes)
    }

    @Test
    fun `computeLiftProgression distinguishes bodyweight pullups from weighted pullups and barbell bench`() {
        val bwPullupsSession = WorkoutSession(
            id = "w_pu_bw",
            name = "Спина",
            date = "2026-11-18",
            startTime = "18:00",
            durationMinutes = 40,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_pu1",
                    exerciseId = "pullups",
                    name = "Подтягивания",
                    targetMuscle = MuscleGroup.LATS,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.PULLUP_BAR,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = null, reps = 12, completed = true),
                    ),
                ),
            ),
        )
        val weightedPullupsSession = bwPullupsSession.copy(
            id = "w_pu_weighted",
            date = "2026-11-24",
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_pu2",
                    exerciseId = "pullups",
                    name = "Подтягивания",
                    targetMuscle = MuscleGroup.LATS,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.PULLUP_BAR,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 15.0, reps = 8, completed = true),
                    ),
                ),
            ),
        )

        val bwOnlySummary = ProfileEngine.computeLiftProgression(
            lift = ProfileLiftKey.PULLUPS,
            workoutSessions = listOf(bwPullupsSession),
            userProfile = UserProfile(weightKg = 80.0),
        )
        assertTrue(bwOnlySummary.hasData)
        assertTrue(bwOnlySummary.useRepsChart)
        assertNull(bwOnlySummary.bestWeightKg)
        assertEquals(12, bwOnlySummary.bestReps)

        val weightedSummary = ProfileEngine.computeLiftProgression(
            lift = ProfileLiftKey.PULLUPS,
            workoutSessions = listOf(bwPullupsSession, weightedPullupsSession),
            userProfile = UserProfile(weightKg = 80.0),
        )
        assertTrue(weightedSummary.hasData)
        assertFalse(weightedSummary.useRepsChart)
        assertEquals(15.0, weightedSummary.bestWeightKg!!, 0.01)

        val emptySquat = ProfileEngine.computeLiftProgression(
            lift = ProfileLiftKey.SQUAT,
            workoutSessions = listOf(bwPullupsSession),
            userProfile = UserProfile(weightKg = 80.0),
        )
        assertFalse(emptySquat.hasData)
        assertNull(emptySquat.bestWeightKg)
    }

    @Test
    fun `computeExerciseProgressKpi, formatWeight, and matchesSettingsSearch behave accurately`() {
        val pts = listOf(
            ExerciseProgressPoint(
                sessionId = "s1",
                shortDate = "10 ноя",
                fullDate = "2026-11-10",
                sessionName = "День А",
                maxWeightKg = 80.0,
                maxReps = 8,
                volumeKg = 1920,
                setsCount = 3,
                totalReps = 24,
                estimated1RMKg = 101.3,
                setsDetails = emptyList(),
            ),
            ExerciseProgressPoint(
                sessionId = "s2",
                shortDate = "24 ноя",
                fullDate = "2026-11-24",
                sessionName = "День А",
                maxWeightKg = 100.0,
                maxReps = 6,
                volumeKg = 1800,
                setsCount = 3,
                totalReps = 18,
                estimated1RMKg = 120.0,
                setsDetails = emptyList(),
            ),
        )

        val weightKpi = ProfileEngine.computeExerciseProgressKpi(pts, ExerciseProgressMetric.WEIGHT)
        assertNotNull(weightKpi)
        assertEquals(100.0, weightKpi!!.bestValue, 0.01)
        assertEquals(100.0, weightKpi.lastValue, 0.01)
        assertEquals(20.0, weightKpi.delta!!, 0.01)
        assertEquals(25, weightKpi.deltaPercent)
        assertEquals(2, weightKpi.totalSessions)

        assertEquals("100", ProfileEngine.formatWeight(100.0, WeightUnit.KG))
        assertEquals("82.5", ProfileEngine.formatWeight(82.5, WeightUnit.KG))
        assertEquals("220.5", ProfileEngine.formatWeight(100.0, WeightUnit.LBS))

        assertTrue(ProfileEngine.matchesSettingsSearch("", "тема", "таймер"))
        assertTrue(ProfileEngine.matchesSettingsSearch("ТайМ", "отдых", "таймер"))
        assertFalse(ProfileEngine.matchesSettingsSearch("синхронизация", "отдых", "таймер"))
    }
}
