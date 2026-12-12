package com.formcore.feature.overview

import com.formcore.core.domain.AdaptiveLoadEngine
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.OverviewRepository
import com.formcore.core.domain.OverviewSnapshot
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationCategory
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AppSettings
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.OverviewYearStats
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.TotalActivityStats
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class OverviewMainDispatcherRule(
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
class OverviewViewModelTest {

    @get:Rule
    val mainDispatcherRule = OverviewMainDispatcherRule()

    private class FakeOverviewRepository(
        programs: List<WorkoutProgram>,
        schedule: List<WeeklyScheduleDay> = DEFAULT_WEEKLY_SCHEDULE,
        workoutSessions: List<WorkoutSession> = emptyList(),
        sportSessions: List<SportSession> = emptyList(),
        wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
        adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
    ) : OverviewRepository {
        val customStatuses = mutableMapOf<String, CalendarDayStatus>()

        val snapshotFlow = MutableStateFlow(
            OverviewSnapshot(
                year = LocalDate.now().year,
                yearStats = OverviewYearStats(
                    total = 0,
                    completed = 0,
                    skipped = 0,
                    streakDays = 0,
                ),
                totalActivityStats = TotalActivityStats(
                    completedWorkoutsCount = 0,
                    completedSportsCount = 0,
                    totalSessionsCount = 0,
                    totalActiveMinutes = 0,
                    totalLoadScore = 0,
                    sportCounts = emptyMap(),
                ),
                annualCalendarData = CalendarCalculator.buildAnnualCalendarData(
                    year = LocalDate.now().year,
                    workoutSessions = workoutSessions,
                    sportSessions = sportSessions,
                    weeklySchedule = schedule,
                ),
                weeklySchedule = schedule,
                programs = programs,
                workoutSessions = workoutSessions,
                sportSessions = sportSessions,
                wellbeingCheckins = wellbeingCheckins,
                adaptiveHistory = adaptiveHistory,
            ),
        )

        override fun observeOverview(year: Int, today: LocalDate): Flow<OverviewSnapshot> = snapshotFlow

        override suspend fun ensureDefaultScheduleInitialized() = Unit

        override suspend fun setCustomDayStatus(dateStr: String, status: CalendarDayStatus) {
            customStatuses[dateStr] = status
            val cur = snapshotFlow.value
            snapshotFlow.value = cur.copy(
                annualCalendarData = CalendarCalculator.buildAnnualCalendarData(
                    year = cur.year,
                    workoutSessions = cur.workoutSessions,
                    sportSessions = cur.sportSessions,
                    weeklySchedule = cur.weeklySchedule,
                    rawActivityMap = customStatuses,
                ),
            )
        }

        override suspend fun saveSportSession(session: SportSession): Result<SportSession> {
            if (session.title.isBlank()) {
                return Result.failure(IllegalArgumentException("Укажите название активности."))
            }
            val cur = snapshotFlow.value
            val nextSports = cur.sportSessions.filterNot { it.id == session.id } + session
            snapshotFlow.value = cur.copy(
                sportSessions = nextSports,
                annualCalendarData = CalendarCalculator.buildAnnualCalendarData(
                    year = cur.year,
                    workoutSessions = cur.workoutSessions,
                    sportSessions = nextSports,
                    weeklySchedule = cur.weeklySchedule,
                    rawActivityMap = customStatuses,
                ),
            )
            return Result.success(session)
        }

        override suspend fun deleteSportSession(sessionId: String) {
            val cur = snapshotFlow.value
            val nextSports = cur.sportSessions.filterNot { it.id == sessionId }
            snapshotFlow.value = cur.copy(sportSessions = nextSports)
        }

        override suspend fun saveWeeklySchedule(schedule: List<WeeklyScheduleDay>) {
            snapshotFlow.value = snapshotFlow.value.copy(weeklySchedule = schedule)
        }

        override suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession> {
            val cur = snapshotFlow.value
            val existing = cur.workoutSessions.firstOrNull { it.id == session.id }
                ?: return Result.failure(IllegalStateException("Запись тренировки не найдена."))
            if (existing.status != WorkoutSessionStatus.COMPLETED) {
                return Result.failure(IllegalStateException("Редактирование доступно только для завершённых тренировок."))
            }
            snapshotFlow.value = cur.copy(
                workoutSessions = cur.workoutSessions.map { if (it.id == session.id) session else it },
            )
            return Result.success(session)
        }

        override suspend fun deleteStrengthSession(sessionId: String) {
            val cur = snapshotFlow.value
            snapshotFlow.value = cur.copy(
                workoutSessions = cur.workoutSessions.filterNot { it.id == sessionId },
            )
        }

        override suspend fun acceptAdaptiveRecommendation(
            recommendation: AdaptiveRecommendation,
            now: LocalDate,
            nowMs: Long,
        ): Result<List<String>> {
            val cur = snapshotFlow.value
            val applied = AdaptiveLoadEngine.applyRecommendationDiffsToPrograms(cur.programs, recommendation)
            val entry = AdaptiveLoadEngine.buildRecommendationHistoryEntry(
                recommendation = recommendation,
                status = AdaptiveRecommendationDecisionStatus.ACCEPTED,
                appliedDetails = applied.appliedChangesSummary.joinToString("; "),
                now = now,
                nowMs = nowMs,
            )
            snapshotFlow.value = cur.copy(
                programs = applied.updatedPrograms,
                adaptiveHistory = listOf(entry) + cur.adaptiveHistory,
            )
            return Result.success(applied.appliedChangesSummary)
        }

        override suspend fun dismissAdaptiveRecommendation(
            recommendation: AdaptiveRecommendation,
            now: LocalDate,
            nowMs: Long,
        ): Result<Unit> {
            val cur = snapshotFlow.value
            val entry = AdaptiveLoadEngine.buildRecommendationHistoryEntry(
                recommendation = recommendation,
                status = AdaptiveRecommendationDecisionStatus.DISMISSED,
                appliedDetails = null,
                now = now,
                nowMs = nowMs,
            )
            snapshotFlow.value = cur.copy(
                adaptiveHistory = listOf(entry) + cur.adaptiveHistory,
            )
            return Result.success(Unit)
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        val settingsFlow = MutableStateFlow(AppSettings())
        override fun observeSettings(): Flow<AppSettings> = settingsFlow
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
            settingsFlow.value = transform(settingsFlow.value)
        }
    }

    private fun program(id: String, status: ProgramStatus, targetWeight: Double = 80.0): WorkoutProgram = WorkoutProgram(
        id = id,
        name = "Программа $id",
        description = "Описание",
        goal = "Сила",
        daysPerWeek = 2,
        workouts = listOf(
            ProgramWorkoutDay(
                id = "${id}_day_1",
                dayName = "День 1",
                exercises = listOf(
                    ProgramExerciseTemplate(
                        exerciseId = "bench_press",
                        name = "Жим штанги лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        sets = 3,
                        reps = 8,
                        targetWeight = targetWeight,
                    ),
                ),
            ),
            ProgramWorkoutDay(id = "${id}_day_2", dayName = "День 2"),
        ),
        createdAt = "2026-11-24",
        status = status,
    )

    @Test
    fun `selects only ProgramStatus ACTIVE even when paused or archived programs come first`() = runTest {
        val paused = program("paused", ProgramStatus.PAUSED)
        val archived = program("archived", ProgramStatus.ARCHIVED)
        val active = program("active", ProgramStatus.ACTIVE)

        val vm = OverviewViewModel(
            overviewRepository = FakeOverviewRepository(programs = listOf(paused, archived, active)),
            settingsRepository = FakeSettingsRepository(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
        )
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertEquals("active", vm.uiState.value.activeProgram?.id)
        assertEquals("active_day_1", vm.uiState.value.nextWorkout?.id)
        collector.cancel()
    }

    @Test
    fun `returns null activeProgram and nextWorkout when no ACTIVE program exists`() = runTest {
        val paused = program("paused", ProgramStatus.PAUSED)
        val completed = program("completed", ProgramStatus.COMPLETED)

        val vm = OverviewViewModel(
            overviewRepository = FakeOverviewRepository(programs = listOf(paused, completed)),
            settingsRepository = FakeSettingsRepository(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
        )
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertNull(vm.uiState.value.activeProgram)
        assertNull(vm.uiState.value.nextWorkout)
        collector.cancel()
    }

    @Test
    fun `matches scheduled strengthWorkoutDayId for today when active program is present`() = runTest {
        val active = program("active", ProgramStatus.ACTIVE)
        val todayDow = DateUtils.getMondayBasedDayOfWeek(LocalDate.now())
        val customSchedule = DEFAULT_WEEKLY_SCHEDULE.map { day ->
            if (day.dayOfWeek == todayDow) {
                day.copy(
                    activities = listOf(
                        DayActivityItem(
                            id = "act_today",
                            sportType = SportType.STRENGTH,
                            title = "Силовая",
                            startTime = "18:00",
                            durationMinutes = 60,
                            intensity = ActivityIntensity.MEDIUM,
                            strengthWorkoutDayId = "active_day_2",
                        ),
                    ),
                )
            } else {
                day
            }
        }

        val vm = OverviewViewModel(
            overviewRepository = FakeOverviewRepository(programs = listOf(active), schedule = customSchedule),
            settingsRepository = FakeSettingsRepository(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
        )
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertEquals("active", vm.uiState.value.activeProgram?.id)
        assertEquals("active_day_2", vm.uiState.value.nextWorkout?.id)
        collector.cancel()
    }

    @Test
    fun `computes adaptive load banner and accepts recommendation reducing active program weight`() = runTest {
        val today = LocalDate.now()
        val todayIso = DateUtils.formatLocalIsoDate(today)
        val yesterdayIso = DateUtils.formatLocalIsoDate(today.minusDays(1))
        val active = program("active", ProgramStatus.ACTIVE, targetWeight = 100.0)

        val sessions = listOf(
            WorkoutSession(
                id = "ws_1",
                name = "Силовая 1",
                date = yesterdayIso,
                startTime = "18:00",
                durationMinutes = 60,
                status = WorkoutSessionStatus.COMPLETED,
                postWorkoutWellbeing = 1,
                postWorkoutWellbeingAt = 1_000L,
            ),
            WorkoutSession(
                id = "ws_2",
                name = "Силовая 2",
                date = todayIso,
                startTime = "18:00",
                durationMinutes = 60,
                status = WorkoutSessionStatus.COMPLETED,
                postWorkoutWellbeing = 1,
                postWorkoutWellbeingAt = 2_000L,
            ),
        )
        val checkins = listOf(
            WellbeingCheckin(
                id = "chk_1",
                date = todayIso,
                jointPain = 7,
                createdAt = 3_000L,
            ),
        )

        val repo = FakeOverviewRepository(
            programs = listOf(active),
            workoutSessions = sessions,
            wellbeingCheckins = checkins,
        )
        val vm = OverviewViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val rec = vm.uiState.value.adaptiveLoadAnalysis?.activeRecommendation
        assertNotNull(rec)
        assertEquals(AdaptiveRecommendationCategory.PAIN_OR_SEVERE_FATIGUE, rec?.category)

        vm.onAcceptAdaptiveRecommendation(rec!!)
        runCurrent()

        val updatedWeight = repo.snapshotFlow.value.programs.first().workouts.first().exercises.first().targetWeight
        assertTrue(updatedWeight < 100.0)
        assertNull(vm.uiState.value.adaptiveLoadAnalysis?.activeRecommendation)
        assertNotNull(vm.uiState.value.statusMessage)
        collector.cancel()
    }

    @Test
    fun `dismissing adaptive recommendation suppresses active banner`() = runTest {
        val today = LocalDate.now()
        val todayIso = DateUtils.formatLocalIsoDate(today)
        val yesterdayIso = DateUtils.formatLocalIsoDate(today.minusDays(1))
        val active = program("active", ProgramStatus.ACTIVE, targetWeight = 80.0)
        val sessions = listOf(
            WorkoutSession(
                id = "ws_1",
                name = "Силовая 1",
                date = yesterdayIso,
                startTime = "18:00",
                durationMinutes = 60,
                status = WorkoutSessionStatus.COMPLETED,
                postWorkoutWellbeing = 1,
                postWorkoutWellbeingAt = 1_000L,
            ),
            WorkoutSession(
                id = "ws_2",
                name = "Силовая 2",
                date = todayIso,
                startTime = "18:00",
                durationMinutes = 60,
                status = WorkoutSessionStatus.COMPLETED,
                postWorkoutWellbeing = 1,
                postWorkoutWellbeingAt = 2_000L,
            ),
        )
        val repo = FakeOverviewRepository(programs = listOf(active), workoutSessions = sessions)
        val vm = OverviewViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val rec = vm.uiState.value.adaptiveLoadAnalysis?.activeRecommendation
        assertNotNull(rec)

        vm.onDismissAdaptiveRecommendation(rec!!)
        runCurrent()

        assertNull(vm.uiState.value.adaptiveLoadAnalysis?.activeRecommendation)
        collector.cancel()
    }

    @Test
    fun `saving sport session updates calendar state and validation failure keeps sheet open`() = runTest {
        val todayIso = DateUtils.formatLocalIsoDate(LocalDate.now())
        val repo = FakeOverviewRepository(programs = emptyList())
        val vm = OverviewViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onOpenSportSheet(todayIso)
        runCurrent()
        assertTrue(vm.uiState.value.activeSheet is OverviewSheetState.SportSessionSheet)

        // Invalid blank title
        vm.onSaveSportSession(
            SportSession(
                id = "sp_bad",
                sportType = SportType.BOXING,
                title = " ",
                date = todayIso,
                plannedDurationMinutes = 60,
                status = SportSessionStatus.COMPLETED,
            ),
        )
        runCurrent()
        assertTrue(vm.uiState.value.activeSheet is OverviewSheetState.SportSessionSheet)
        assertNotNull(vm.uiState.value.sportSheetError)

        // Valid sport session
        vm.onSaveSportSession(
            SportSession(
                id = "sp_ok",
                sportType = SportType.BOXING,
                title = "Бокс: спарринг",
                date = todayIso,
                plannedDurationMinutes = 60,
                rpe = 8,
                status = SportSessionStatus.COMPLETED,
            ),
        )
        runCurrent()
        assertNull(vm.uiState.value.activeSheet)
        assertNull(vm.uiState.value.sportSheetError)
        assertEquals(1, vm.uiState.value.sportSessions.size)
        collector.cancel()
    }

    @Test
    fun `editing completed strength session from overview updates state and rejects in-progress draft`() = runTest {
        val todayIso = DateUtils.formatLocalIsoDate(LocalDate.now())
        val completed = WorkoutSession(
            id = "ws_done",
            name = "Ноги",
            date = todayIso,
            startTime = "18:00",
            durationMinutes = 50,
            status = WorkoutSessionStatus.COMPLETED,
        )
        val inProgress = WorkoutSession(
            id = "ws_draft",
            name = "Черновик",
            date = todayIso,
            startTime = "19:00",
            durationMinutes = 10,
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val repo = FakeOverviewRepository(
            programs = emptyList(),
            workoutSessions = listOf(completed, inProgress),
        )
        val vm = OverviewViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher)
        val collector = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onOpenEditStrengthSession(inProgress)
        runCurrent()
        assertTrue(vm.uiState.value.activeSheet !is OverviewSheetState.EditStrengthSessionSheet)
        assertNotNull(vm.uiState.value.editStrengthError)

        vm.onOpenEditStrengthSession(completed)
        runCurrent()
        assertTrue(vm.uiState.value.activeSheet is OverviewSheetState.EditStrengthSessionSheet)

        vm.onSaveEditedStrengthSession(completed.copy(name = "Ноги и кор (ред.)"))
        runCurrent()
        assertNull(vm.uiState.value.activeSheet)
        assertEquals("Ноги и кор (ред.)", repo.snapshotFlow.value.workoutSessions.first { it.id == "ws_done" }.name)
        collector.cancel()
    }
}
