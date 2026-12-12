package com.formcore.feature.statistics

import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.StatisticsRepository
import com.formcore.core.domain.StatisticsSnapshot
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.AdaptiveProposedActionKind
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationCategory
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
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
class StatisticsMainDispatcherRule(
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
class StatisticsViewModelTest {

    @get:Rule
    val mainDispatcherRule = StatisticsMainDispatcherRule()

    private class FakeStatisticsRepository(
        initial: StatisticsSnapshot = StatisticsSnapshot(),
    ) : StatisticsRepository {
        val flow = MutableStateFlow(initial)
        val deletedStrengthIds = mutableListOf<String>()
        val deletedSportIds = mutableListOf<String>()

        override fun observeStatisticsData(): Flow<StatisticsSnapshot> = flow

        override suspend fun updateCompletedStrengthSession(session: WorkoutSession): Result<WorkoutSession> {
            val current = flow.value.workoutSessions.firstOrNull { it.id == session.id }
                ?: return Result.failure(IllegalStateException("Запись тренировки не найдена."))
            if (current.status != WorkoutSessionStatus.COMPLETED) {
                return Result.failure(IllegalStateException("Редактирование доступно только для завершённых тренировок."))
            }
            flow.value = flow.value.copy(
                workoutSessions = flow.value.workoutSessions.map { if (it.id == session.id) session else it },
            )
            return Result.success(session)
        }

        override suspend fun saveSportSession(session: SportSession): Result<SportSession> {
            if (session.title.isBlank()) {
                return Result.failure(IllegalArgumentException("Укажите название активности."))
            }
            flow.value = flow.value.copy(
                sportSessions = flow.value.sportSessions.filterNot { it.id == session.id } + session,
            )
            return Result.success(session)
        }

        override suspend fun deleteStrengthSession(sessionId: String) {
            deletedStrengthIds.add(sessionId)
            flow.value = flow.value.copy(
                workoutSessions = flow.value.workoutSessions.filterNot { it.id == sessionId },
            )
        }

        override suspend fun deleteSportSession(sessionId: String) {
            deletedSportIds.add(sessionId)
            flow.value = flow.value.copy(
                sportSessions = flow.value.sportSessions.filterNot { it.id == sessionId },
            )
        }

        override suspend fun acceptAdaptiveRecommendation(
            recommendation: AdaptiveRecommendation,
            now: LocalDate,
            nowMs: Long,
        ): Result<List<String>> {
            flow.value = flow.value.copy(
                adaptiveHistory = flow.value.adaptiveHistory + AdaptiveRecommendationHistoryEntry(
                    id = "hist_${recommendation.id}",
                    recommendationId = recommendation.id,
                    signature = recommendation.signature,
                    category = recommendation.category,
                    severity = recommendation.severity,
                    title = recommendation.title,
                    explanation = recommendation.explanation,
                    evidence = recommendation.evidence,
                    proposedChange = recommendation.proposedChange,
                    status = AdaptiveRecommendationDecisionStatus.ACCEPTED,
                    decidedAt = nowMs,
                    decidedDate = now.toString(),
                    appliedDetails = "Снижены целевые веса",
                ),
            )
            return Result.success(listOf("Жим лёжа: 100 -> 90 кг"))
        }

        override suspend fun dismissAdaptiveRecommendation(
            recommendation: AdaptiveRecommendation,
            now: LocalDate,
            nowMs: Long,
        ): Result<Unit> {
            flow.value = flow.value.copy(
                adaptiveHistory = flow.value.adaptiveHistory + AdaptiveRecommendationHistoryEntry(
                    id = "hist_${recommendation.id}",
                    recommendationId = recommendation.id,
                    signature = recommendation.signature,
                    category = recommendation.category,
                    severity = recommendation.severity,
                    title = recommendation.title,
                    explanation = recommendation.explanation,
                    evidence = recommendation.evidence,
                    proposedChange = recommendation.proposedChange,
                    status = AdaptiveRecommendationDecisionStatus.DISMISSED,
                    decidedAt = nowMs,
                    decidedDate = now.toString(),
                ),
            )
            return Result.success(Unit)
        }
    }

    private class FakeSettingsRepository : SettingsRepository {
        val flow = MutableStateFlow(AppSettings())
        override fun observeSettings(): Flow<AppSettings> = flow
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
            flow.value = transform(flow.value)
        }
    }

    private val today = LocalDate.of(2026, 11, 25)
    private val nowMs = today.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun sampleSnapshot(): StatisticsSnapshot {
        val sRecent = WorkoutSession(
            id = "s_recent",
            name = "Грудь и руки",
            date = "2026-11-24",
            startTime = "18:00",
            durationMinutes = 50,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = nowMs - 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1",
                    exerciseId = "bench_press",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, rir = 2, completed = true),
                    ),
                ),
                WorkoutExercise(
                    id = "ex_2",
                    exerciseId = "pushups",
                    name = "Отжимания от пола",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    isBodyweight = true,
                    requiredEquipment = EquipmentCategory.BODYWEIGHT,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = null, reps = 20, completed = true),
                    ),
                ),
            ),
        )
        val sOlder = WorkoutSession(
            id = "s_older",
            name = "Грудь (прошлый месяц)",
            date = "2026-10-15",
            startTime = "18:00",
            durationMinutes = 45,
            bodyWeightKgAtWorkout = 80.0,
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = nowMs - 41L * 86_400_000L,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_1_old",
                    exerciseId = "bench_press",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 90.0, reps = 10, rir = 2, completed = true),
                    ),
                ),
            ),
        )
        val draftSession = WorkoutSession(
            id = "s_draft",
            name = "Незавершённый черновик",
            date = "2026-11-25",
            startTime = "19:00",
            durationMinutes = 10,
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        val sportRun = SportSession(
            id = "sp_run",
            sportType = SportType.RUNNING,
            title = "Пробежка",
            date = "2026-11-23",
            plannedDurationMinutes = 30,
            actualDurationMinutes = 30,
            intensity = ActivityIntensity.MEDIUM,
            status = SportSessionStatus.COMPLETED,
            completedAt = nowMs - 2L * 86_400_000L,
        )
        return StatisticsSnapshot(
            workoutSessions = listOf(sRecent, sOlder, draftSession),
            sportSessions = listOf(sportRun),
            userProfile = UserProfile(weightKg = 80.0),
        )
    }

    @Test
    fun `initial state loads real completed stats and filters periods accurately`() = runTest {
        val repo = FakeStatisticsRepository(sampleSnapshot())
        val vm = StatisticsViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val state30d = vm.uiState.value
        assertFalse(state30d.isLoading)
        assertTrue(state30d.hasAnyCompletedData)
        assertEquals(StatisticsPeriod.DAYS_30, state30d.selectedPeriod)
        assertEquals(1, state30d.snapshot.strengthSummary.completedWorkoutsCount)
        assertEquals("Жим лёжа", state30d.selectedExerciseName)
        assertEquals(2, state30d.exerciseProgression.size)
        assertEquals(3, state30d.historyEntries.size) // s_recent, sp_run, s_older (s_draft excluded!)

        vm.onSelectPeriod(StatisticsPeriod.ALL)
        runCurrent()
        val stateAll = vm.uiState.value
        assertEquals(2, stateAll.snapshot.strengthSummary.completedWorkoutsCount)

        job.cancel()
    }

    @Test
    fun `selecting bodyweight-only exercise switches progression metric away from weight`() = runTest {
        val repo = FakeStatisticsRepository(sampleSnapshot())
        val vm = StatisticsViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertEquals(ExerciseProgressMetric.WEIGHT, vm.uiState.value.selectedProgressMetric)
        assertFalse(vm.uiState.value.selectedExerciseBodyweightOnly)

        vm.onSelectExercise("Отжимания от пола")
        runCurrent()

        assertEquals("Отжимания от пола", vm.uiState.value.selectedExerciseName)
        assertTrue(vm.uiState.value.selectedExerciseBodyweightOnly)
        assertEquals(ExerciseProgressMetric.REPS, vm.uiState.value.selectedProgressMetric)

        job.cancel()
    }

    @Test
    fun `history filtering, session inspection and delete confirmation update repository`() = runTest {
        val repo = FakeStatisticsRepository(sampleSnapshot())
        val vm = StatisticsViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onSelectSubTab(StatisticsSubTab.HISTORY)
        vm.onSelectHistoryActivityFilter(HistoryActivityFilter.SPORT)
        runCurrent()
        assertEquals(1, vm.uiState.value.historyEntries.size)
        assertTrue(vm.uiState.value.historyEntries[0] is HistoryEntryItem.Sport)

        vm.onResetHistoryFilters()
        vm.onInspectStrengthSession("s_recent")
        runCurrent()
        assertNotNull(vm.uiState.value.inspectingStrengthEntry)
        assertEquals("s_recent", vm.uiState.value.inspectingStrengthEntry?.session?.id)

        val targetEntry = vm.uiState.value.inspectingStrengthEntry!!
        vm.onRequestDeleteEntry(targetEntry)
        vm.onConfirmDeleteEntry()
        runCurrent()

        assertEquals(listOf("s_recent"), repo.deletedStrengthIds)
        assertNull(vm.uiState.value.inspectingStrengthEntry)
        assertEquals(2, vm.uiState.value.historyEntries.size)

        job.cancel()
    }

    @Test
    fun `accepting adaptive recommendation records decision and sets status message`() = runTest {
        val repo = FakeStatisticsRepository(sampleSnapshot())
        val vm = StatisticsViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val rec = AdaptiveRecommendation(
            id = "rec_1",
            signature = "sig_1",
            category = AdaptiveRecommendationCategory.CONSECUTIVE_LOW_WELLBEING,
            severity = AdaptiveRecommendationSeverity.WARNING,
            title = "Снизить рабочие веса",
            explanation = "Снижение тонуса",
            proposedChange = "Уменьшить веса на 10%",
            proposedActionKind = AdaptiveProposedActionKind.REDUCE_PROGRAM_WEIGHTS,
            weightReductionRatio = 0.1,
            createdAt = nowMs,
        )

        vm.onAcceptAdaptiveRecommendation(rec)
        runCurrent()

        assertEquals(1, vm.uiState.value.adaptiveHistory.size)
        assertTrue(vm.uiState.value.statusMessage?.contains("Жим лёжа") == true)

        job.cancel()
    }

    @Test
    fun `editing completed strength and sport sessions updates state while rejecting in-progress drafts`() = runTest {
        val repo = FakeStatisticsRepository(sampleSnapshot())
        val vm = StatisticsViewModel(repo, FakeSettingsRepository(), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { today }
            nowMsProvider = { nowMs }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        val draft = repo.flow.value.workoutSessions.first { it.id == "s_draft" }
        vm.onOpenEditStrengthSession(draft)
        runCurrent()
        assertNull(vm.uiState.value.editingStrengthSession)
        assertNotNull(vm.uiState.value.sessionEditError)

        val completed = repo.flow.value.workoutSessions.first { it.id == "s_recent" }
        vm.onOpenEditStrengthSession(completed)
        runCurrent()
        assertEquals("s_recent", vm.uiState.value.editingStrengthSession?.id)

        vm.onSaveEditedStrengthSession(completed.copy(name = "Грудь и трицепс (обновлено)"))
        runCurrent()
        assertNull(vm.uiState.value.editingStrengthSession)
        assertEquals(
            "Грудь и трицепс (обновлено)",
            repo.flow.value.workoutSessions.first { it.id == "s_recent" }.name,
        )

        val sport = repo.flow.value.sportSessions.first { it.id == "sp_run" }
        vm.onOpenEditSportSession(sport)
        runCurrent()
        assertEquals("sp_run", vm.uiState.value.editingSportSession?.id)

        vm.onSaveEditedSportSession(sport.copy(title = "Интервальный бег", actualDurationMinutes = 40))
        runCurrent()
        assertNull(vm.uiState.value.editingSportSession)
        assertEquals(
            "Интервальный бег",
            repo.flow.value.sportSessions.first { it.id == "sp_run" }.title,
        )

        job.cancel()
    }
}
