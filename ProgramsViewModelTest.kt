package com.formcore.feature.programs

import androidx.lifecycle.SavedStateHandle
import com.formcore.core.data.AdaptiveProgramGenerationRequest
import com.formcore.core.data.ProgramsRepository
import com.formcore.core.data.ProgramsSnapshot
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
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
class ProgramsMainDispatcherRule(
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
class ProgramsViewModelTest {

    @get:Rule
    val mainDispatcherRule = ProgramsMainDispatcherRule()

    private class FakeProgramsRepository(
        initial: ProgramsSnapshot,
    ) : ProgramsRepository {
        val flow = MutableStateFlow(initial)
        val savedCalls = mutableListOf<Pair<WorkoutProgram, ProgramEnginePlan>>()
        val deletedIds = mutableListOf<String>()

        override fun observeProgramsSnapshot(): Flow<ProgramsSnapshot> = flow

        override suspend fun saveProgramWithPlan(
            program: WorkoutProgram,
            plan: ProgramEnginePlan,
            makePrimaryActive: Boolean,
            syncToSchedule: Boolean,
        ): WorkoutProgram {
            savedCalls.add(program to plan)
            val cur = flow.value
            val updatedPrograms = cur.programs.filterNot { it.id == program.id } + program
            val updatedPlans = cur.plansByProgramId + (program.id to plan)
            flow.value = cur.copy(
                programs = updatedPrograms,
                plansByProgramId = updatedPlans,
            )
            return program
        }

        override suspend fun duplicateProgramWithPlan(
            programId: String,
        ): Result<Pair<WorkoutProgram, ProgramEnginePlan>> = runCatching {
            val cur = flow.value
            val source = cur.programs.first { it.id == programId }
            val sourcePlan = cur.plansByProgramId.getValue(programId)
            val copied = source.copy(
                id = "${source.id}_copy",
                name = "${source.name} (копия)",
            )
            val copiedPlan = sourcePlan.copy(programId = copied.id)
            saveProgramWithPlan(copied, copiedPlan, makePrimaryActive = true, syncToSchedule = false)
            copied to copiedPlan
        }

        override suspend fun deleteProgramWithPlan(programId: String) {
            deletedIds.add(programId)
            val cur = flow.value
            flow.value = cur.copy(
                programs = cur.programs.filterNot { it.id == programId },
                plansByProgramId = cur.plansByProgramId - programId,
            )
        }

        override suspend fun setProgramStatus(programId: String, newStatus: ProgramStatus) {
            val cur = flow.value
            val updated = cur.programs.map {
                if (it.id == programId) it.copy(status = newStatus) else it
            }
            flow.value = cur.copy(programs = updated)
        }

        override suspend fun saveProgramPlanConfig(plan: ProgramEnginePlan, syncToSchedule: Boolean) {
            val cur = flow.value
            flow.value = cur.copy(plansByProgramId = cur.plansByProgramId + (plan.programId to plan))
        }

        override suspend fun generateAdaptiveProgram(
            request: AdaptiveProgramGenerationRequest,
            saveImmediately: Boolean,
        ): Result<Pair<WorkoutProgram, ProgramEnginePlan>> = runCatching {
            val generated = WorkoutProgram(
                id = "prog_generated_1",
                name = request.customName ?: "${request.programType.labelRu}: ${request.daysPerWeek} дня",
                description = "Сгенерировано",
                goal = request.programType.goalQueryRu,
                daysPerWeek = request.daysPerWeek,
                createdAt = "2026-04-12",
                status = ProgramStatus.ACTIVE,
                workouts = listOf(
                    ProgramWorkoutDay(
                        id = "gen_day_1",
                        dayName = "День 1",
                        targetMuscleGroups = listOf(MuscleGroup.CHEST),
                        exercises = listOf(
                            ProgramExerciseTemplate(
                                exerciseId = "barbell_bench_press_flat",
                                name = "Жим штанги лежа",
                                targetMuscle = MuscleGroup.CHEST,
                                sets = 4,
                                reps = 6,
                                targetWeight = 75.0,
                            ),
                        ),
                    ),
                ),
            )
            val plan = ProgramEnginePlan(
                programId = generated.id,
                programType = request.programType,
                periodization = request.periodization,
                progression = request.progression,
                scheduledWeekdays = request.preferredWeekdays,
            )
            if (saveImmediately) {
                saveProgramWithPlan(generated, plan, makePrimaryActive = true, syncToSchedule = request.syncToSchedule)
            }
            generated to plan
        }
    }

    private fun initialSnapshot(): ProgramsSnapshot {
        val program = WorkoutProgram(
            id = "prog_1",
            name = "Гипертрофия 3x",
            description = "Базовый сплит",
            goal = "Развитие мышц",
            daysPerWeek = 3,
            createdAt = "2026-04-06",
            status = ProgramStatus.ACTIVE,
            workouts = listOf(
                ProgramWorkoutDay(
                    id = "d_1",
                    dayName = "День 1",
                    targetMuscleGroups = listOf(MuscleGroup.CHEST),
                    exercises = listOf(
                        ProgramExerciseTemplate(
                            exerciseId = "barbell_bench_press_flat",
                            name = "Жим штанги лежа",
                            targetMuscle = MuscleGroup.CHEST,
                            requiredEquipment = EquipmentCategory.BARBELL,
                            sets = 3,
                            reps = 10,
                            repsMin = 8,
                            repsMax = 12,
                            targetWeight = 70.0,
                            restSeconds = 90,
                        ),
                    ),
                ),
            ),
        )
        val plan = ProgramPeriodizationEngine.createDefaultPlan(program)
        return ProgramsSnapshot(
            programs = listOf(program),
            plansByProgramId = mapOf(program.id to plan),
            workoutSessions = listOf(
                WorkoutSession(
                    id = "sess_done_1",
                    programId = program.id,
                    name = "День 1",
                    date = "2026-04-06",
                    startTime = "18:00",
                    durationMinutes = 50,
                    totalVolumeKg = 2100.0,
                    status = WorkoutSessionStatus.COMPLETED,
                ),
            ),
            sportSessions = emptyList(),
            weeklySchedule = DEFAULT_WEEKLY_SCHEDULE,
            customDayStatuses = emptyMap(),
            equipmentList = DEFAULT_EQUIPMENT_LIST,
            userParameters = UserFitnessParameters(),
            profile = UserProfile(name = "Test", age = 27, weightKg = 78.0),
            checkins = emptyList(),
            customExercises = emptyList(),
        )
    }

    private fun createViewModel(repo: FakeProgramsRepository): ProgramsViewModel =
        ProgramsViewModel(
            observeProgramsWorkspaceUseCase = ObserveProgramsWorkspaceUseCase(repo),
            computeProgramAnalysisUseCase = ComputeProgramAnalysisUseCase(),
            saveProgramPlanUseCase = SaveProgramPlanUseCase(repo),
            duplicateProgramUseCase = DuplicateProgramUseCase(repo),
            deleteProgramUseCase = DeleteProgramUseCase(repo),
            updateProgramStatusUseCase = UpdateProgramStatusUseCase(repo),
            generateAdaptiveProgramUseCase = GenerateAdaptiveProgramUseCase(repo),
            applyPeriodizationAndProgressionUseCase = ApplyPeriodizationAndProgressionUseCase(repo),
            recommendExerciseStartingWeightUseCase = RecommendExerciseStartingWeightUseCase(),
            evaluateAutoCyclesUseCase = EvaluateAutoCyclesUseCase(repo),
            advanceProgramCycleUseCase = AdvanceProgramCycleUseCase(repo),
            savedStateHandle = SavedStateHandle(),
            computeDispatcher = mainDispatcherRule.testDispatcher,
            nowProvider = { LocalDate.of(2026, 4, 12) },
        )

    @Test
    fun createEditDuplicateAndDeleteProgramWorkflow() = runTest {
        val repo = FakeProgramsRepository(initialSnapshot())
        val vm = createViewModel(repo)
        val collectJob = launch { vm.uiState.collect {} }
        runCurrent()

        assertEquals(1, vm.uiState.value.programs.size)

        // Create a new program via Weekly Builder
        vm.openNewProgramBuilder(ProgramType.STRENGTH)
        vm.updateBuilderMeta(name = "Силовой цикл", description = "База 3 дня")
        val benchItem = UnifiedExerciseCatalog.COMPREHENSIVE_FULL_CATALOG.first {
            it.id == "barbell_bench_press_flat"
        }
        vm.addExerciseToBuilderDay(0, benchItem)
        vm.updateBuilderExercise(0, 0) { it.copy(sets = 4, reps = 5, targetWeight = 90.0) }
        vm.saveBuilderProgram()
        runCurrent()

        assertNull(vm.uiState.value.builderDraft)
        assertEquals(2, vm.uiState.value.programs.size)
        val created = vm.uiState.value.programs.first { it.program.name == "Силовой цикл" }
        assertEquals(ProgramType.STRENGTH, created.plan.programType)
        assertEquals(90.0, created.program.workouts.first().exercises.first().targetWeight, 0.01)

        // Duplicate program
        vm.duplicateProgram(created.program.id)
        runCurrent()
        assertEquals(3, vm.uiState.value.programs.size)
        assertTrue(vm.uiState.value.programs.any { it.program.name == "Силовой цикл (копия)" })

        // Delete duplicated program
        val copyId = vm.uiState.value.programs.first { it.program.name == "Силовой цикл (копия)" }.program.id
        vm.requestDeleteProgram(copyId, "Силовой цикл (копия)")
        runCurrent()
        assertEquals(copyId, vm.uiState.value.confirmDeleteProgramId)

        vm.confirmDeleteProgram()
        runCurrent()
        assertNull(vm.uiState.value.confirmDeleteProgramId)
        assertEquals(2, vm.uiState.value.programs.size)
        assertTrue(copyId in repo.deletedIds)

        collectJob.cancel()
    }

    @Test
    fun generateProgramAndApplyPeriodizationProgressionWorkflow() = runTest {
        val repo = FakeProgramsRepository(initialSnapshot())
        val vm = createViewModel(repo)
        val collectJob = launch { vm.uiState.collect {} }
        runCurrent()

        vm.openAdaptiveGenerator()
        vm.updateGeneratorDraft {
            it.copy(
                customName = "ОФП Атлет",
                programType = ProgramType.GPP,
                daysPerWeek = 3,
                periodizationType = PeriodizationType.UNDULATING,
                progressionStrategy = ProgressionStrategy.BODYWEIGHT_REP_PR,
            )
        }
        vm.generateProgram()
        runCurrent()

        assertNull(vm.uiState.value.generatorDraft)
        val selected = vm.uiState.value.selectedProgram
        assertNotNull(selected)
        assertEquals("ОФП Атлет", selected!!.program.name)
        assertEquals(ProgramType.GPP, selected.plan.programType)
        assertEquals(PeriodizationType.UNDULATING, selected.plan.periodization.type)

        // Apply week 2 periodization + progression
        vm.applyMesocycleWeekAndProgression(selected, targetWeek = 2, applyWeightProgression = true)
        runCurrent()
        assertEquals(2, vm.uiState.value.selectedProgram?.plan?.periodization?.currentWeek)
        assertEquals(2, vm.uiState.value.selectedProgram?.plan?.lastAppliedWeek)

        collectJob.cancel()
    }
}
