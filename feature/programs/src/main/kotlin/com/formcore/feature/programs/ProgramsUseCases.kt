package com.formcore.feature.programs

import com.formcore.core.data.AdaptiveProgramGenerationRequest
import com.formcore.core.data.CycleTransitionEvent
import com.formcore.core.data.ProgramsRepository
import com.formcore.core.data.ProgramsSnapshot
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.ProgramAdherenceEngine
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.ProgramProgressionEngine
import com.formcore.core.domain.ProgressionActionType
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.SafetyStorageSnapshot
import com.formcore.core.domain.StartingWeightRecommender
import com.formcore.core.domain.StartingWeightRequest
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.WorkoutProgram
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject
import kotlin.math.roundToInt

class ObserveProgramsWorkspaceUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    operator fun invoke(): Flow<ProgramsSnapshot> = repository.observeProgramsSnapshot()
}

class ComputeProgramAnalysisUseCase @Inject constructor() {
    operator fun invoke(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        snapshot: ProgramsSnapshot,
        today: LocalDate = LocalDate.now(),
    ): ProgramItemAnalysis {
        val adherence = ProgramAdherenceEngine.computeProgramAdherence(
            program = program,
            plan = plan,
            sessions = snapshot.workoutSessions,
            customDayStatuses = snapshot.customDayStatuses,
            globalWeeklySchedule = snapshot.weeklySchedule,
            today = today,
        )
        val activeWeek = plan.periodization.currentWeek.coerceIn(1, plan.periodization.cycleWeeks.coerceIn(3, 12))
        val progressionDays = ProgramProgressionEngine.computeProgramProgressionPlan(
            program = program,
            plan = plan,
            snapshot = snapshot.toStartingWeightSnapshot(),
            targetWeekNumber = activeWeek,
            now = today,
        )
        val allRecs = progressionDays.flatMap { it.recommendations }
        val progressedCount = allRecs.count {
            it.actionType == ProgressionActionType.INCREASE_WEIGHT ||
                it.actionType == ProgressionActionType.INCREASE_ADDED_WEIGHT ||
                it.actionType == ProgressionActionType.INCREASE_REPS
        }
        val heldCount = allRecs.count {
            it.actionType == ProgressionActionType.HOLD_CONSOLIDATE ||
                it.actionType == ProgressionActionType.SAFETY_HOLD
        }
        val userContext = snapshot.toUndulatingUserContext(
            today = today,
            adherencePercent = adherence.adherencePercent,
            progressedCount = progressedCount,
            heldCount = heldCount,
        )
        val mesocycleWeeks = ProgramPeriodizationEngine.computeMesocycleWeeks(plan, userContext)
        val currentPrescription = mesocycleWeeks.firstOrNull { it.weekNumber == activeWeek }
            ?: mesocycleWeeks.firstOrNull()
        val contextFactors = ProgramPeriodizationEngine.buildPeriodizationContextFactors(
            context = userContext,
            program = program,
        )
        val cycleEvalState = ProgramPeriodizationEngine.evaluateCycleState(
            program = program,
            plan = plan,
            sessions = snapshot.workoutSessions,
            customDayStatuses = snapshot.customDayStatuses,
            globalWeeklySchedule = snapshot.weeklySchedule,
            today = today,
        )
        return ProgramItemAnalysis(
            program = program,
            plan = plan,
            mesocycleWeeks = mesocycleWeeks,
            currentWeekPrescription = currentPrescription,
            progressionDays = progressionDays,
            adherence = adherence,
            contextFactors = contextFactors,
            cycleEvaluationState = cycleEvalState,
        )
    }
}

class SaveProgramPlanUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(
        draft: WeeklyBuilderDraft,
        existingPrograms: List<WorkoutProgram>,
        todayIso: String,
    ): Result<WorkoutProgram> = runCatching {
        val cleanName = draft.name.trim()
        require(cleanName.isNotEmpty()) { "Введите название программы" }
        require(draft.days.isNotEmpty()) { "Добавьте хотя бы один тренировочный день" }
        require(draft.days.any { it.exercises.isNotEmpty() }) { "Добавьте хотя бы одно упражнение в план недели" }

        val programId = draft.existingProgramId ?: "prog_${System.currentTimeMillis()}"
        val existing = existingPrograms.firstOrNull { it.id == programId }
        val builtDays = draft.days.map { it.toProgramWorkoutDay() }

        val program = WorkoutProgram(
            id = programId,
            name = cleanName,
            description = draft.description.trim().ifEmpty {
                "${draft.programType.labelRu}: ${builtDays.size} трен./нед."
            },
            goal = draft.programType.goalQueryRu,
            daysPerWeek = builtDays.size,
            workouts = builtDays,
            weeklySchedule = existing?.weeklySchedule,
            isCustom = true,
            createdAt = draft.existingCreatedAt ?: existing?.createdAt ?: todayIso,
            status = if (draft.makePrimaryActive) ProgramStatus.ACTIVE else draft.existingStatus,
            pausedAt = existing?.pausedAt,
            completedAt = existing?.completedAt,
            archivedAt = existing?.archivedAt,
            completionStats = existing?.completionStats,
            iterationCount = existing?.iterationCount ?: 1,
            direction = existing?.direction,
        )

        val cleanSlots = draft.scheduledWeekdays
            .filter { it in 0..6 }
            .distinct()
            .sorted()

        val plan = ProgramEnginePlan(
            programId = programId,
            programType = draft.programType,
            periodization = draft.periodization.copy(
                startDateIso = draft.periodization.startDateIso ?: program.createdAt,
                cycleWeeks = draft.periodization.cycleWeeks.coerceIn(3, 12),
                currentWeek = draft.periodization.currentWeek.coerceIn(1, draft.periodization.cycleWeeks.coerceIn(3, 12)),
            ),
            progression = draft.progression,
            scheduledWeekdays = cleanSlots,
            updatedAtMs = System.currentTimeMillis(),
        )

        repository.saveProgramWithPlan(
            program = program,
            plan = plan,
            makePrimaryActive = draft.makePrimaryActive,
            syncToSchedule = draft.syncToSchedule,
        )
    }
}

class DuplicateProgramUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(programId: String): Result<Pair<WorkoutProgram, ProgramEnginePlan>> =
        repository.duplicateProgramWithPlan(programId)
}

class DeleteProgramUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(programId: String) {
        repository.deleteProgramWithPlan(programId)
    }
}

class UpdateProgramStatusUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(programId: String, newStatus: ProgramStatus) {
        repository.setProgramStatus(programId, newStatus)
    }
}

class GenerateAdaptiveProgramUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(draft: ProgramGeneratorDraft): Result<Pair<WorkoutProgram, ProgramEnginePlan>> {
        val periodization = ProgramPeriodizationEngine.defaultPeriodizationFor(draft.programType).copy(
            type = draft.periodizationType,
            cycleWeeks = draft.cycleWeeks.coerceIn(3, 12),
            deloadEveryWeeks = draft.deloadEveryWeeks.coerceIn(0, 8),
            currentWeek = 1,
        )
        val progression = ProgramPeriodizationEngine.defaultProgressionFor(draft.programType).copy(
            strategy = draft.progressionStrategy,
            defaultWeightStepKg = draft.weightStepKg.coerceIn(0.5, 10.0),
            bodyweightAddStepKg = draft.weightStepKg.coerceIn(0.5, 10.0),
            autoApplyBodyweightExternalLoad = draft.autoApplyBodyweightExternalLoad,
        )
        return repository.generateAdaptiveProgram(
            request = AdaptiveProgramGenerationRequest(
                customName = draft.customName.trim().takeIf { it.isNotEmpty() },
                programType = draft.programType,
                daysPerWeek = draft.daysPerWeek.coerceIn(2, 6),
                durationMinutes = draft.durationMinutes.coerceIn(25, 120),
                experience = draft.experience,
                location = draft.location,
                preferredWeekdays = draft.preferredWeekdays,
                preferredMuscles = draft.preferredMuscles,
                healthRestrictions = draft.healthRestrictions,
                excludedExercises = draft.excludedExercises,
                periodization = periodization,
                progression = progression,
                syncToSchedule = draft.syncToSchedule,
            ),
            saveImmediately = true,
        )
    }
}

class ApplyPeriodizationAndProgressionUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend fun updatePlanConfig(
        program: WorkoutProgram,
        programType: ProgramType,
        periodization: PeriodizationConfig,
        progression: ProgressionConfig,
        scheduledWeekdays: List<Int>,
        syncToSchedule: Boolean,
        adaptRepRangesToType: Boolean,
        snapshot: ProgramsSnapshot,
        existingPlan: ProgramEnginePlan? = snapshot.plansByProgramId[program.id],
    ): WorkoutProgram {
        val cycleWeeks = periodization.cycleWeeks.coerceIn(3, 12)
        val userContext = snapshot.toUndulatingUserContext()
        val updatedPlan = ProgramEnginePlan(
            programId = program.id,
            programType = programType,
            periodization = periodization.copy(
                cycleWeeks = cycleWeeks,
                currentWeek = periodization.currentWeek.coerceIn(1, cycleWeeks),
                startDateIso = periodization.startDateIso ?: program.createdAt,
            ),
            progression = progression,
            scheduledWeekdays = scheduledWeekdays.filter { it in 0..6 }.distinct().sorted(),
            lastAppliedWeek = existingPlan?.lastAppliedWeek,
            updatedAtMs = System.currentTimeMillis(),
            lastCycleEvaluation = existingPlan?.lastCycleEvaluation,
            cycleHistory = existingPlan?.cycleHistory.orEmpty(),
            lastAdaptationFactors = ProgramPeriodizationEngine.buildPeriodizationContextFactors(
                context = userContext,
                program = program,
            ),
        )
        val updatedDays = if (adaptRepRangesToType) {
            ProgramPeriodizationEngine.adaptDaysToProgramType(
                days = program.workouts,
                programType = programType,
                customExercises = snapshot.customExercises,
            )
        } else {
            program.workouts
        }
        val updatedProgram = program.copy(
            goal = programType.goalQueryRu,
            workouts = updatedDays,
        )
        return repository.saveProgramWithPlan(
            program = updatedProgram,
            plan = updatedPlan,
            makePrimaryActive = false,
            syncToSchedule = syncToSchedule,
        )
    }

    suspend fun applyTargetWeekToProgram(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        targetWeek: Int,
        applyWeightProgression: Boolean,
        snapshot: ProgramsSnapshot,
        today: LocalDate = LocalDate.now(),
    ): WorkoutProgram {
        val cycleWeeks = plan.periodization.cycleWeeks.coerceIn(3, 12)
        val clampedWeek = targetWeek.coerceIn(1, cycleWeeks)
        val userContext = snapshot.toUndulatingUserContext(today = today)
        val updatedPlan = plan.copy(
            periodization = plan.periodization.copy(currentWeek = clampedWeek),
            lastAppliedWeek = clampedWeek,
            updatedAtMs = System.currentTimeMillis(),
            lastAdaptationFactors = ProgramPeriodizationEngine.buildPeriodizationContextFactors(
                context = userContext,
                program = program,
            ),
        )

        val startingSnapshot = snapshot.toStartingWeightSnapshot()
        val withProgression = if (applyWeightProgression) {
            ProgramProgressionEngine.applyProgressionToProgram(
                program = program,
                plan = updatedPlan,
                snapshot = startingSnapshot,
                targetWeekNumber = clampedWeek,
                now = today,
            )
        } else {
            program
        }

        val weeks = ProgramPeriodizationEngine.computeMesocycleWeeks(updatedPlan, userContext)
        val prescription = weeks.firstOrNull { it.weekNumber == clampedWeek }
        val finalProgram = if (prescription != null && !applyWeightProgression) {
            withProgression.copy(
                workouts = ProgramPeriodizationEngine.applyWeekPeriodizationToDays(
                    days = withProgression.workouts,
                    plan = updatedPlan,
                    weekNumber = clampedWeek,
                    equipmentList = snapshot.equipmentList,
                    customExercises = snapshot.customExercises,
                    userContext = userContext,
                ),
            )
        } else {
            withProgression
        }

        return repository.saveProgramWithPlan(
            program = finalProgram,
            plan = updatedPlan,
            makePrimaryActive = false,
            syncToSchedule = false,
        )
    }
}

class EvaluateAutoCyclesUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(today: LocalDate = LocalDate.now()): List<CycleTransitionEvent> =
        repository.evaluateAndAutoAdvanceCycles(today)
}

class AdvanceProgramCycleUseCase @Inject constructor(
    private val repository: ProgramsRepository,
) {
    suspend operator fun invoke(
        programId: String,
        today: LocalDate = LocalDate.now(),
    ): Result<CycleTransitionEvent?> = repository.advanceProgramCycleNow(programId, today)
}

class RecommendExerciseStartingWeightUseCase @Inject constructor() {
    operator fun invoke(
        item: ExerciseLibraryItem,
        programType: ProgramType,
        snapshot: ProgramsSnapshot,
        today: LocalDate = LocalDate.now(),
    ): BuilderExerciseDraft {
        val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
            exerciseId = item.id,
            name = item.name,
            targetMuscle = item.primaryMuscle.rawKey,
            isBodyweight = item.isBodyweight,
            requiredEquipment = item.requiredEquipment.rawKey,
            customExercises = snapshot.customExercises,
        )
        val catalogEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
            exerciseId = item.id,
            exerciseName = item.name,
            customExercises = snapshot.customExercises,
        )
        val isCompound = catalogEntry?.type?.lowercase()?.let {
            it.contains("силов") || it.contains("баз")
        } ?: false

        val range = ProgramPeriodizationEngine.defaultRepRangeFor(
            programType = programType,
            isCompound = isCompound,
            isBodyweightOnly = bwOnly,
        )
        val midReps = ((range.first + range.last) / 2.0).roundToInt()
        val rest = ProgramPeriodizationEngine.defaultRestSecondsFor(programType, isCompound)

        val startingRec = if (bwOnly) {
            null
        } else {
            StartingWeightRecommender.recommendStartingWeight(
                request = StartingWeightRequest(
                    exerciseName = item.name,
                    exerciseId = item.id,
                    targetMuscle = item.primaryMuscle.rawKey,
                    secondaryMuscles = item.secondaryMuscles,
                    requiredEquipment = item.requiredEquipment.rawKey,
                    isBodyweight = item.isBodyweight,
                    setsCount = item.defaultSets.coerceAtLeast(3),
                    targetReps = midReps,
                    goal = programType.goalQueryRu,
                    experience = snapshot.userParameters.level,
                    trainingExperienceMonths = snapshot.userParameters.trainingExperienceMonths,
                    priorSports = snapshot.userParameters.priorSports,
                    now = today,
                ),
                snapshot = snapshot.toStartingWeightSnapshot(),
            )
        }

        val safetySnapshot = SafetyStorageSnapshot(
            profile = snapshot.profile,
            userParameters = snapshot.userParameters,
            checkins = snapshot.checkins,
            sessions = snapshot.workoutSessions,
            customExercises = snapshot.customExercises,
        )
        val safetyContext = SafetyGuard.buildSafetyContextFromData(safetySnapshot, today)
        val safetyDecision = SafetyGuard.evaluateExerciseSafety(
            exercise = ExerciseSafetyCandidate(
                exerciseId = item.id,
                name = item.name,
                targetMuscle = item.primaryMuscle.rawKey,
                secondaryMuscles = item.secondaryMuscles,
                requiredEquipment = item.requiredEquipment.rawKey,
                isBodyweight = item.isBodyweight,
                targetWeight = startingRec?.workingWeightKg,
            ),
            context = safetyContext,
        )

        return BuilderExerciseDraft(
            uid = "${item.id}_${System.nanoTime()}",
            exerciseId = item.id,
            name = item.name,
            targetMuscle = item.primaryMuscle,
            secondaryMuscles = item.secondaryMuscles,
            isBodyweight = item.isBodyweight,
            isBodyweightOnly = bwOnly,
            requiredEquipment = item.requiredEquipment,
            sets = item.defaultSets.coerceIn(2, 6),
            reps = midReps,
            repsMin = range.first,
            repsMax = range.last,
            targetWeight = if (bwOnly) 0.0 else (startingRec?.workingWeightKg ?: 0.0),
            restSeconds = rest,
            weightHintRu = if (bwOnly) {
                "Упражнение с собственным весом"
            } else {
                startingRec?.reason
            },
            safetyWarningRu = if (!safetyDecision.allowed) {
                safetyDecision.vetoReasons.firstOrNull()
            } else {
                safetyDecision.advisories.firstOrNull()
            },
        )
    }
}
