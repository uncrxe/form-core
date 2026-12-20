package com.formcore.feature.anatomy

import com.formcore.core.domain.AnatomyRepository
import com.formcore.core.domain.AnatomySnapshot
import com.formcore.core.domain.FixedTimeProvider
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.AppSettings
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStage
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class AnatomyMainDispatcherRule(
    val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AnatomyViewModelTest {

    @get:Rule
    val mainDispatcherRule = AnatomyMainDispatcherRule()

    private class FakeAnatomyRepository(
        initial: AnatomySnapshot = AnatomySnapshot(),
    ) : AnatomyRepository {
        val snapshotFlow = MutableStateFlow(initial)
        var lastResetTimestamp: Long? = null

        override fun observeAnatomyData(): Flow<AnatomySnapshot> = snapshotFlow

        override suspend fun resetMuscleStats(nowMs: Long) {
            lastResetTimestamp = nowMs
            snapshotFlow.value = snapshotFlow.value.copy(anatomyResetTimeMs = nowMs)
        }

        override suspend fun clearAnatomyReset() {
            lastResetTimestamp = null
            snapshotFlow.value = snapshotFlow.value.copy(anatomyResetTimeMs = null)
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        val settingsFlow = MutableStateFlow(AppSettings())
        override fun observeSettings(): Flow<AppSettings> = settingsFlow
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
            settingsFlow.value = transform(settingsFlow.value)
        }
    }

    private val today = LocalDate.of(2026, 11, 25)
    private val nowMs = today.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun sampleSnapshot(): AnatomySnapshot {
        val recentWorkout = WorkoutSession(
            id = "session_${nowMs - 3_600_000L}",
            name = "Жимы и тяги",
            date = "2026-11-25",
            startTime = "17:00",
            durationMinutes = 50,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = nowMs - 3_600_000L,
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
            ),
        )
        val oldWorkout = WorkoutSession(
            id = "session_${nowMs - 40L * 86_400_000L}",
            name = "День ног (архив)",
            date = "2026-10-10",
            startTime = "12:00",
            durationMinutes = 45,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = nowMs - 40L * 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_squat",
                    exerciseId = "squat",
                    name = "Приседания",
                    targetMuscle = MuscleGroup.QUADS_RECTUS,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 120.0, reps = 10, completed = true),
                    ),
                ),
            ),
        )
        val runSport = SportSession(
            id = "sport_${nowMs - 86_400_000L}",
            sportType = SportType.RUNNING,
            title = "Пробежка",
            date = "2026-11-24",
            plannedDurationMinutes = 30,
            actualDurationMinutes = 30,
            intensity = ActivityIntensity.MEDIUM,
            status = SportSessionStatus.COMPLETED,
            completedAt = nowMs - 86_400_000L,
        )
        return AnatomySnapshot(
            workoutSessions = listOf(recentWorkout, oldWorkout),
            sportSessions = listOf(runSport),
            userProfile = UserProfile(weightKg = 80.0),
        )
    }

    @Test
    fun `periods 7d vs all time reflect recent vs archived workouts and topTwo is sorted`() = runTest {
        val repo = FakeAnatomyRepository(sampleSnapshot())
        val vm = AnatomyViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertEquals(MusclePeriod.DAYS_30, vm.uiState.value.period)
        vm.onSelectPeriod(MusclePeriod.DAYS_7)
        runCurrent()

        val state7d = vm.uiState.value
        assertEquals(MusclePeriod.DAYS_7, state7d.period)
        assertEquals(2, state7d.topTwoMuscles.size)
        assertEquals(MuscleGroup.CHEST_MID, state7d.topTwoMuscles[0].key)
        assertEquals(0, state7d.musclesList.first { it.key == MuscleGroup.QUADS_RECTUS }.percent)

        vm.onSelectPeriod(MusclePeriod.ALL)
        runCurrent()

        val stateAll = vm.uiState.value
        assertEquals(MusclePeriod.ALL, stateAll.period)
        val quadsAll = stateAll.musclesList.first { it.key == MuscleGroup.QUADS_RECTUS }
        assertTrue(quadsAll.percent > 0)
        assertEquals(1200, quadsAll.weeklyTonnageKg)

        collectJob.cancel()
    }

    @Test
    fun `selecting atlas region and directory search filter work accurately`() = runTest {
        val repo = FakeAnatomyRepository(sampleSnapshot())
        val vm = AnatomyViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val region = AtlasRegion(
            id = 1,
            assignedMuscle = "chest_mid",
            center = AtlasPoint(295, 242),
            projection = "front",
        )
        vm.onAtlasRegionTapped(region = region, mappingData = null, clickX = 295, clickY = 242)
        runCurrent()

        assertEquals(MuscleGroup.CHEST_MID, vm.uiState.value.selectedMuscle)
        assertNotNull(vm.uiState.value.selectedMuscleData)
        assertEquals(AtlasProjection.FRONT, vm.uiState.value.activeAnchor?.projection)

        vm.onToggleDetailsExpanded()
        runCurrent()
        assertTrue(vm.uiState.value.isDetailsExpanded)

        // Tapping same muscle again deselects
        vm.onAtlasRegionTapped(region = region, mappingData = null, clickX = 295, clickY = 242)
        runCurrent()
        assertNull(vm.uiState.value.selectedMuscle)

        // Open directory & search
        vm.onOpenDirectory()
        vm.onUpdateDirectorySearch("груд")
        runCurrent()
        assertTrue(vm.uiState.value.isDirectoryOpen)
        assertTrue(vm.uiState.value.filteredDirectoryMuscles.isNotEmpty())
        assertTrue(vm.uiState.value.filteredDirectoryMuscles.all {
            it.nameRu.contains("груд", ignoreCase = true) || it.categoryGroup.contains("груд", ignoreCase = true)
        })

        // Select from directory closes drawer & selects muscle
        vm.onSelectMuscleFromDirectory(MuscleGroup.CHEST_UPPER)
        runCurrent()
        assertFalse(vm.uiState.value.isDirectoryOpen)
        assertEquals(MuscleGroup.CHEST_UPPER, vm.uiState.value.selectedMuscle)

        // Bilateral side_delts regions (#120 left, #121 right) switch anchor cleanly
        val leftSideDelt = AtlasRegion(
            id = 120,
            assignedMuscle = "side_delts",
            center = AtlasPoint(124, 275),
            projection = "front",
        )
        val rightSideDelt = AtlasRegion(
            id = 121,
            assignedMuscle = "side_delts",
            center = AtlasPoint(492, 275),
            projection = "front",
        )
        vm.onAtlasRegionTapped(region = leftSideDelt, mappingData = null, clickX = 124, clickY = 275)
        runCurrent()
        assertEquals(MuscleGroup.SIDE_DELTS, vm.uiState.value.selectedMuscle)
        assertEquals(124f, vm.uiState.value.activeAnchor?.x)

        vm.onAtlasRegionTapped(region = rightSideDelt, mappingData = null, clickX = 492, clickY = 275)
        runCurrent()
        assertEquals(MuscleGroup.SIDE_DELTS, vm.uiState.value.selectedMuscle)
        assertEquals(492f, vm.uiState.value.activeAnchor?.x)

        val rightTrapUpper = AtlasRegion(
            id = 119,
            assignedMuscle = "traps_upper",
            center = AtlasPoint(1001, 253),
            projection = "back",
        )
        vm.onAtlasRegionTapped(region = rightTrapUpper, mappingData = null, clickX = 1001, clickY = 253)
        runCurrent()
        assertEquals(MuscleGroup.TRAPS_UPPER, vm.uiState.value.selectedMuscle)
        assertEquals(AtlasProjection.BACK, vm.uiState.value.activeAnchor?.projection)
        assertEquals(1001f, vm.uiState.value.activeAnchor?.x)

        collectJob.cancel()
    }

    @Test
    fun `resetting heatmap clears active loads and selection while keeping sessions in repo`() = runTest {
        val repo = FakeAnatomyRepository(sampleSnapshot())
        val vm = AnatomyViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onSelectMuscle(MuscleGroup.CHEST_MID)
        vm.onOpenResetDialog()
        runCurrent()
        assertTrue(vm.uiState.value.showResetDialog)

        vm.onConfirmResetHeatmap()
        runCurrent()

        val afterReset = vm.uiState.value
        assertFalse(afterReset.showResetDialog)
        assertNull(afterReset.selectedMuscle)
        assertTrue(afterReset.hasActiveReset)
        assertTrue(afterReset.musclesList.all { it.percent == 0 })
        assertEquals(nowMs, repo.lastResetTimestamp)
        assertEquals(2, repo.snapshotFlow.value.workoutSessions.size)

        collectJob.cancel()
    }

    @Test
    fun `tapping empty space on atlas preserves current selection and switching period keeps valid selection`() = runTest {
        val repo = FakeAnatomyRepository(sampleSnapshot())
        val vm = AnatomyViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onSelectMuscle(MuscleGroup.CHEST_MID)
        runCurrent()
        assertEquals("chest_mid", vm.uiState.value.selectedMuscleId)

        // Tapping empty space (region == null) must NOT change selection
        vm.onAtlasRegionTapped(region = null, mappingData = null, clickX = 10, clickY = 10)
        runCurrent()
        assertEquals("chest_mid", vm.uiState.value.selectedMuscleId)

        // Changing period preserves selection when muscle exists in dataset
        vm.onSelectPeriod(MusclePeriod.ALL)
        runCurrent()
        assertEquals(MusclePeriod.ALL, vm.uiState.value.period)
        assertEquals("chest_mid", vm.uiState.value.selectedMuscleId)

        // Tapping the same card muscle again clears selection
        vm.onSelectMuscle(MuscleGroup.CHEST_MID)
        runCurrent()
        assertNull(vm.uiState.value.selectedMuscleId)
        assertNull(vm.uiState.value.selectedMuscle)

        collectJob.cancel()
    }

    @Test
    fun `live recovery updates muscle color stage and countdown automatically while active and pauses in background`() = runTest {
        val zone = ZoneId.of("UTC")
        val initialNowMs = today.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()
        val timeProvider = FixedTimeProvider(nowMs = initialNowMs, zoneId = zone)

        // Forearms recoveryHours = 24h; 600kg -> volumeMultiplier = 0.75 -> totalNeededHours = 18h
        val forearmsWorkout = WorkoutSession(
            id = "session_live",
            name = "Хват",
            date = "2026-11-25",
            startTime = "17:00",
            durationMinutes = 20,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = initialNowMs - 30 * 60_000L, // 30 minutes ago -> 17h 30m remaining
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_forearm",
                    exerciseId = "wrist_curl",
                    name = "Сгибания запястий",
                    targetMuscle = MuscleGroup.FOREARMS,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 30.0, reps = 20, completed = true),
                    ),
                ),
            ),
        )

        val repo = FakeAnatomyRepository(
            AnatomySnapshot(
                workoutSessions = listOf(forearmsWorkout),
                userProfile = UserProfile(weightKg = 80.0),
            ),
        )
        val vm = AnatomyViewModel(
            anatomyRepository = repo,
            settingsRepository = FakeSettingsRepository(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            timeProvider = timeProvider,
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        vm.setScreenActive(true)
        runCurrent()

        val initialState = vm.uiState.value
        val initialItem = initialState.musclesList.first { it.key == MuscleGroup.FOREARMS }
        val initialTint = initialState.effectiveTintArgbByRawKey[MuscleGroup.FOREARMS.rawKey]
        val expectedLoadTint = MuscleLoadEngine.getMuscleColorPackedArgb(initialItem.percent)
        assertEquals(MuscleRecoveryStage.FATIGUED, initialItem.recoveryStage)
        assertEquals(MuscleStateTone.DANGER, initialItem.stateTone)
        assertEquals("~17 ч. 30 мин.", initialItem.recoveryTime)
        assertNotNull(initialTint)
        assertEquals(expectedLoadTint, initialTint)

        // Advance wall clock and coroutine virtual time by 10 hours (total 10h30m elapsed / 18h -> RECOVERING)
        val tenHoursMs = 10L * 3_600_000L
        timeProvider.nowMs += tenHoursMs
        advanceTimeBy(tenHoursMs + 1_000L)
        runCurrent()

        val midState = vm.uiState.value
        val midItem = midState.musclesList.first { it.key == MuscleGroup.FOREARMS }
        val midTint = midState.effectiveTintArgbByRawKey[MuscleGroup.FOREARMS.rawKey]
        assertEquals(MuscleRecoveryStage.RECOVERING, midItem.recoveryStage)
        assertEquals(MuscleStateTone.AMBER, midItem.stateTone)
        assertEquals("~7 ч. 30 мин.", midItem.recoveryTime)
        assertNotNull(midTint)
        // Map tint follows load percent, not recovery stage
        assertEquals(expectedLoadTint, midTint)

        // Background screen (ON_STOP): clock moves +10h, ticker stays paused until resumed
        vm.setScreenActive(false)
        runCurrent()
        timeProvider.nowMs += tenHoursMs
        advanceTimeBy(tenHoursMs)
        runCurrent()
        assertEquals(
            MuscleRecoveryStage.RECOVERING,
            vm.uiState.value.musclesList.first { it.key == MuscleGroup.FOREARMS }.recoveryStage,
        )

        // Returning to screen (ON_START / ON_RESUME) recalculates immediately to RECOVERED
        vm.setScreenActive(true)
        vm.refreshRecoveryNow()
        runCurrent()

        val recoveredState = vm.uiState.value
        val recoveredItem = recoveredState.musclesList.first { it.key == MuscleGroup.FOREARMS }
        val recoveredTint = recoveredState.effectiveTintArgbByRawKey[MuscleGroup.FOREARMS.rawKey]
        assertEquals(MuscleRecoveryStage.RECOVERED, recoveredItem.recoveryStage)
        assertEquals(MuscleStateTone.POSITIVE, recoveredItem.stateTone)
        assertEquals("Восстановлена", recoveredItem.recoveryTime)
        assertNotNull(recoveredTint)
        assertEquals(expectedLoadTint, recoveredTint)

        collectJob.cancel()
    }

    @Test
    fun `switching across all four periods updates tint map cleanly without stale values`() = runTest {
        val zone = ZoneId.of("UTC")
        val testToday = LocalDate.of(2026, 11, 25)
        val testNowMs = testToday.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

        val todaySession = WorkoutSession(
            id = "s_today",
            name = "Сегодняшняя грудь",
            date = "2026-11-25",
            startTime = "17:00",
            durationMinutes = 40,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = testNowMs - 3_600_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_chest",
                    exerciseId = "bench_press",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true)),
                ),
            ),
        )
        val weekSession = WorkoutSession(
            id = "s_week",
            name = "Спина 4 дня назад",
            date = "2026-11-21",
            startTime = "12:00",
            durationMinutes = 40,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = testNowMs - 4L * 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_lats",
                    exerciseId = "pullups",
                    name = "Тяга верхнего блока",
                    targetMuscle = MuscleGroup.LATS,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 70.0, reps = 12, completed = true)),
                ),
            ),
        )
        val monthSession = WorkoutSession(
            id = "s_month",
            name = "Ягодицы 20 дней назад",
            date = "2026-11-05",
            startTime = "12:00",
            durationMinutes = 40,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = testNowMs - 20L * 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_glutes",
                    exerciseId = "hip_thrust",
                    name = "Ягодичный мост",
                    targetMuscle = MuscleGroup.GLUTES,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true)),
                ),
            ),
        )
        val archiveSession = WorkoutSession(
            id = "s_archive",
            name = "Икры 60 дней назад",
            date = "2026-09-26",
            startTime = "12:00",
            durationMinutes = 30,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = testNowMs - 60L * 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_calves",
                    exerciseId = "calf_raise",
                    name = "Подъём на носки",
                    targetMuscle = MuscleGroup.CALVES,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 60.0, reps = 15, completed = true)),
                ),
            ),
        )

        val repo = FakeAnatomyRepository(
            AnatomySnapshot(
                workoutSessions = listOf(todaySession, weekSession, monthSession, archiveSession),
                userProfile = UserProfile(weightKg = 80.0),
            ),
        )
        val vm = AnatomyViewModel(
            anatomyRepository = repo,
            settingsRepository = FakeSettingsRepository(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            timeProvider = FixedTimeProvider(nowMs = testNowMs, zoneId = zone),
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        // SESSION: only today's chest has tint
        vm.onSelectPeriod(MusclePeriod.SESSION)
        runCurrent()
        val sessionTints = vm.uiState.value.effectiveTintArgbByRawKey
        assertNotNull(sessionTints[MuscleGroup.CHEST_MID.rawKey])
        assertNull(sessionTints[MuscleGroup.LATS.rawKey])
        assertNull(sessionTints[MuscleGroup.GLUTES.rawKey])
        assertNull(sessionTints[MuscleGroup.CALVES.rawKey])

        // DAYS_7: chest + lats
        vm.onSelectPeriod(MusclePeriod.DAYS_7)
        runCurrent()
        val weekTints = vm.uiState.value.effectiveTintArgbByRawKey
        assertNotNull(weekTints[MuscleGroup.CHEST_MID.rawKey])
        assertNotNull(weekTints[MuscleGroup.LATS.rawKey])
        assertNull(weekTints[MuscleGroup.GLUTES.rawKey])
        assertNull(weekTints[MuscleGroup.CALVES.rawKey])

        // DAYS_30: chest + lats + glutes
        vm.onSelectPeriod(MusclePeriod.DAYS_30)
        runCurrent()
        val monthTints = vm.uiState.value.effectiveTintArgbByRawKey
        assertNotNull(monthTints[MuscleGroup.CHEST_MID.rawKey])
        assertNotNull(monthTints[MuscleGroup.LATS.rawKey])
        assertNotNull(monthTints[MuscleGroup.GLUTES.rawKey])
        assertNull(monthTints[MuscleGroup.CALVES.rawKey])

        // ALL: includes archived calves too
        vm.onSelectPeriod(MusclePeriod.ALL)
        runCurrent()
        val allTints = vm.uiState.value.effectiveTintArgbByRawKey
        assertNotNull(allTints[MuscleGroup.CHEST_MID.rawKey])
        assertNotNull(allTints[MuscleGroup.LATS.rawKey])
        assertNotNull(allTints[MuscleGroup.GLUTES.rawKey])
        assertNotNull(allTints[MuscleGroup.CALVES.rawKey])

        // Rapid switch back to SESSION leaves no stale tints from ALL
        vm.onSelectPeriod(MusclePeriod.ALL)
        vm.onSelectPeriod(MusclePeriod.DAYS_30)
        vm.onSelectPeriod(MusclePeriod.DAYS_7)
        vm.onSelectPeriod(MusclePeriod.SESSION)
        runCurrent()
        val backToSessionTints = vm.uiState.value.effectiveTintArgbByRawKey
        assertNotNull(backToSessionTints[MuscleGroup.CHEST_MID.rawKey])
        assertNull(backToSessionTints[MuscleGroup.LATS.rawKey])
        assertNull(backToSessionTints[MuscleGroup.GLUTES.rawKey])
        assertNull(backToSessionTints[MuscleGroup.CALVES.rawKey])

        collectJob.cancel()
    }

    @Test
    fun `front and back projections share identical tint color for the same muscle state`() = runTest {
        val zone = ZoneId.of("UTC")
        val testToday = LocalDate.of(2026, 11, 25)
        val testNowMs = testToday.atTime(18, 0).atZone(zone).toInstant().toEpochMilli()

        val sharedMusclesWorkout = WorkoutSession(
            id = "s_shared",
            name = "Предплечья, икры, верх трапеции",
            date = "2026-11-25",
            startTime = "16:00",
            durationMinutes = 35,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = testNowMs - 2L * 3_600_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_calves",
                    exerciseId = "calf_raise",
                    name = "Подъём на носки",
                    targetMuscle = MuscleGroup.CALVES,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 80.0, reps = 15, completed = true)),
                ),
                WorkoutExercise(
                    id = "ex_forearms",
                    exerciseId = "wrist_curl",
                    name = "Сгибания запястий",
                    targetMuscle = MuscleGroup.FOREARMS,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 30.0, reps = 15, completed = true)),
                ),
                WorkoutExercise(
                    id = "ex_traps",
                    exerciseId = "shrugs",
                    name = "Шраги",
                    targetMuscle = MuscleGroup.TRAPS_UPPER,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 12, completed = true)),
                ),
            ),
        )

        val repo = FakeAnatomyRepository(
            AnatomySnapshot(
                workoutSessions = listOf(sharedMusclesWorkout),
                userProfile = UserProfile(weightKg = 80.0),
            ),
        )
        val vm = AnatomyViewModel(
            anatomyRepository = repo,
            settingsRepository = FakeSettingsRepository(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            timeProvider = FixedTimeProvider(nowMs = testNowMs, zoneId = zone),
        )
        val collectJob = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val tints = vm.uiState.value.effectiveTintArgbByRawKey
        val mapping = AtlasMappingData(
            regions = listOf(
                AtlasRegion(id = 1, assignedMuscle = "calves", projection = "front", center = AtlasPoint(250, 960)),
                AtlasRegion(id = 2, assignedMuscle = "calves", projection = "back", center = AtlasPoint(900, 960)),
                AtlasRegion(id = 3, assignedMuscle = "forearms", projection = "front", center = AtlasPoint(132, 415)),
                AtlasRegion(id = 4, assignedMuscle = "forearms", projection = "back", center = AtlasPoint(1100, 415)),
                AtlasRegion(id = 5, assignedMuscle = "traps_upper", projection = "front", center = AtlasPoint(290, 200)),
                AtlasRegion(id = 6, assignedMuscle = "traps_upper", projection = "back", center = AtlasPoint(960, 220)),
                AtlasRegion(id = 7, assignedMuscle = "rear_delts", projection = "back", center = AtlasPoint(826, 244)),
            ),
        )

        val frontCalves = mapping.regions.first { it.id == 1 }
        val backCalves = mapping.regions.first { it.id == 2 }
        assertEquals(tints[frontCalves.assignedMuscle], tints[backCalves.assignedMuscle])
        assertNotNull(tints[frontCalves.assignedMuscle])

        val frontForearms = mapping.regions.first { it.id == 3 }
        val backForearms = mapping.regions.first { it.id == 4 }
        assertEquals(tints[frontForearms.assignedMuscle], tints[backForearms.assignedMuscle])
        assertNotNull(tints[frontForearms.assignedMuscle])

        val frontTraps = mapping.regions.first { it.id == 5 }
        val backTraps = mapping.regions.first { it.id == 6 }
        assertEquals(tints[frontTraps.assignedMuscle], tints[backTraps.assignedMuscle])
        assertNotNull(tints[frontTraps.assignedMuscle])

        // Alias REAR_DELTS and REAR_DELTS_CAMEL resolve identically
        assertEquals(
            tints[MuscleGroup.REAR_DELTS.rawKey],
            tints[MuscleGroup.REAR_DELTS_CAMEL.rawKey],
        )

        collectJob.cancel()
    }
}
