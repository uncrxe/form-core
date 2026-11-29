package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MesocyclePhase
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.WorkoutProgram
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MesocycleWeekPrescription(
    val weekNumber: Int,
    val phase: MesocyclePhase,
    val volumeMultiplier: Double,
    val intensityMultiplier: Double,
    val repShift: Int,
    val restMultiplier: Double,
    val targetRir: Int,
    val isDeload: Boolean,
    val headlineRu: String,
    val notesRu: String,
)

object ProgramPeriodizationEngine {

    fun inferProgramTypeFromGoal(
        goal: String?,
        direction: ActiveDirection? = null,
    ): ProgramType {
        if (direction == ActiveDirection.MOBILITY) return ProgramType.GPP
        val norm = (goal ?: "").trim().lowercase().replace('ё', 'е')
        return when {
            norm.contains("сил") || norm.contains("баз") -> ProgramType.STRENGTH
            norm.contains("выносл") || norm.contains("жиросж") || norm.contains("рельеф") || norm.contains("кардио") ->
                ProgramType.ENDURANCE
            norm.contains("офп") || norm.contains("функц") || norm.contains("мобил") || norm.contains("здоров") ->
                ProgramType.GPP
            else -> ProgramType.HYPERTROPHY
        }
    }

    fun defaultPeriodizationFor(
        programType: ProgramType,
        startDateIso: String? = null,
    ): PeriodizationConfig = when (programType) {
        ProgramType.STRENGTH -> PeriodizationConfig(
            type = PeriodizationType.BLOCK,
            cycleWeeks = 6,
            deloadEveryWeeks = 4,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 6,
        )
        ProgramType.HYPERTROPHY -> PeriodizationConfig(
            type = PeriodizationType.LINEAR,
            cycleWeeks = 6,
            deloadEveryWeeks = 4,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 5,
        )
        ProgramType.ENDURANCE -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 6,
            deloadEveryWeeks = 5,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 4,
        )
        ProgramType.GPP -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 4,
            deloadEveryWeeks = 4,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 4,
        )
    }

    fun defaultProgressionFor(programType: ProgramType): ProgressionConfig = when (programType) {
        ProgramType.STRENGTH -> ProgressionConfig(
            strategy = ProgressionStrategy.LINEAR_WEIGHT,
            defaultWeightStepKg = 2.5,
            bodyweightAddStepKg = 2.5,
            repsStep = 1,
            targetRirMin = 1,
            targetRirMax = 2,
            autoApplyBodyweightExternalLoad = true,
        )
        ProgramType.HYPERTROPHY -> ProgressionConfig(
            strategy = ProgressionStrategy.DOUBLE_PROGRESSION,
            defaultWeightStepKg = 2.5,
            bodyweightAddStepKg = 2.5,
            repsStep = 1,
            targetRirMin = 1,
            targetRirMax = 3,
            autoApplyBodyweightExternalLoad = true,
        )
        ProgramType.ENDURANCE -> ProgressionConfig(
            strategy = ProgressionStrategy.DOUBLE_PROGRESSION,
            defaultWeightStepKg = 1.25,
            bodyweightAddStepKg = 1.25,
            repsStep = 2,
            targetRirMin = 2,
            targetRirMax = 4,
            autoApplyBodyweightExternalLoad = true,
        )
        ProgramType.GPP -> ProgressionConfig(
            strategy = ProgressionStrategy.BODYWEIGHT_REP_PR,
            defaultWeightStepKg = 2.0,
            bodyweightAddStepKg = 2.0,
            repsStep = 1,
            targetRirMin = 2,
            targetRirMax = 3,
            autoApplyBodyweightExternalLoad = true,
        )
    }

    fun createDefaultPlan(
        program: WorkoutProgram,
        preferredDays: List<String> = emptyList(),
        nowMs: Long = System.currentTimeMillis(),
    ): ProgramEnginePlan {
        val type = inferProgramTypeFromGoal(program.goal, program.direction)
        val scheduledSlots = extractProgramScheduleSlots(program, preferredDays)
        return ProgramEnginePlan(
            programId = program.id,
            programType = type,
            periodization = defaultPeriodizationFor(type, startDateIso = program.createdAt),
            progression = defaultProgressionFor(type),
            scheduledWeekdays = scheduledSlots,
            lastAppliedWeek = null,
            updatedAtMs = nowMs,
        )
    }

    fun extractProgramScheduleSlots(
        program: WorkoutProgram,
        preferredDays: List<String> = emptyList(),
    ): List<Int> {
        val programDayIds = program.workouts.map { it.id }.toSet()
        val fromWeekly = program.weeklySchedule.orEmpty()
            .filter { day ->
                day.activities.any { act ->
                    act.strengthWorkoutDayId != null && act.strengthWorkoutDayId in programDayIds
                }
            }
            .map { it.dayOfWeek }
            .distinct()
            .sorted()
        if (fromWeekly.isNotEmpty()) return fromWeekly
        val daysCount = max(1, program.workouts.size.takeIf { it > 0 } ?: program.daysPerWeek)
        return ProgramStatsCalculator.pickRecommendedScheduleSlots(daysCount, preferredDays)
    }

    fun computeMesocycleWeeks(plan: ProgramEnginePlan): List<MesocycleWeekPrescription> {
        val cfg = plan.periodization
        val totalWeeks = cfg.cycleWeeks.coerceIn(3, 12)
        val deloadEvery = cfg.deloadEveryWeeks.coerceIn(0, 8)
        val waveFrac = cfg.intensityWavePercent.coerceIn(2, 12) / 100.0
        val baseRir = ((plan.progression.targetRirMin + plan.progression.targetRirMax) / 2.0)
            .roundToInt()
            .coerceIn(1, 4)

        return (1..totalWeeks).map { week ->
            val isPeriodicDeload = deloadEvery >= 3 && (
                week % deloadEvery == 0 ||
                    (week == totalWeeks && totalWeeks >= 4 && cfg.type != PeriodizationType.NONE)
                )

            if (cfg.type == PeriodizationType.NONE) {
                return@map MesocycleWeekPrescription(
                    weekNumber = week,
                    phase = MesocyclePhase.STEADY,
                    volumeMultiplier = 1.0,
                    intensityMultiplier = 1.0,
                    repShift = 0,
                    restMultiplier = 1.0,
                    targetRir = baseRir,
                    isDeload = false,
                    headlineRu = "Неделя $week • База",
                    notesRu = "Ровный объём и интенсивность без периодизационных волн.",
                )
            }

            if (isPeriodicDeload) {
                return@map MesocycleWeekPrescription(
                    weekNumber = week,
                    phase = MesocyclePhase.DELOAD,
                    volumeMultiplier = 0.65,
                    intensityMultiplier = 0.85,
                    repShift = 0,
                    restMultiplier = 0.90,
                    targetRir = 4,
                    isDeload = true,
                    headlineRu = "Неделя $week • Разгрузка",
                    notesRu = "Снижение рабочих подходов на 35% и веса на 15% для суперкомпенсации и восстановления ЦНС.",
                )
            }

            val nonDeloadProgress = if (totalWeeks > 1) {
                (week - 1).toDouble() / (totalWeeks - 1).toDouble()
            } else {
                0.0
            }

            when (cfg.type) {
                PeriodizationType.LINEAR -> {
                    val intensityMult = 0.95 + nonDeloadProgress * (waveFrac * 2.2)
                    val volumeMult = 1.05 - nonDeloadProgress * 0.15
                    val repShift = if (nonDeloadProgress >= 0.65) -2 else if (nonDeloadProgress >= 0.35) -1 else 0
                    val phase = when {
                        nonDeloadProgress < 0.4 -> MesocyclePhase.ACCUMULATION
                        nonDeloadProgress < 0.8 -> MesocyclePhase.INTENSIFICATION
                        else -> MesocyclePhase.REALIZATION
                    }
                    MesocycleWeekPrescription(
                        weekNumber = week,
                        phase = phase,
                        volumeMultiplier = round2(volumeMult),
                        intensityMultiplier = round3(intensityMult),
                        repShift = repShift,
                        restMultiplier = if (repShift < 0) 1.1 else 1.0,
                        targetRir = max(1, baseRir - (if (phase == MesocyclePhase.REALIZATION) 1 else 0)),
                        isDeload = false,
                        headlineRu = "Неделя $week • ${phase.labelRu}",
                        notesRu = "Интенсивность ${(intensityMult * 100).roundToInt()}% от базы, плавный рост рабочего веса.",
                    )
                }

                PeriodizationType.UNDULATING -> {
                    when ((week - 1) % 3) {
                        0 -> MesocycleWeekPrescription(
                            weekNumber = week,
                            phase = MesocyclePhase.ACCUMULATION,
                            volumeMultiplier = 1.12,
                            intensityMultiplier = 0.94,
                            repShift = 2,
                            restMultiplier = 0.9,
                            targetRir = min(4, baseRir + 1),
                            isDeload = false,
                            headlineRu = "Неделя $week • Объёмная",
                            notesRu = "Повышенный объём (+12% подходов, +2 повтора) при умеренной интенсивности.",
                        )
                        1 -> MesocycleWeekPrescription(
                            weekNumber = week,
                            phase = MesocyclePhase.INTENSIFICATION,
                            volumeMultiplier = 1.0,
                            intensityMultiplier = 1.0 + waveFrac,
                            repShift = 0,
                            restMultiplier = 1.0,
                            targetRir = baseRir,
                            isDeload = false,
                            headlineRu = "Неделя $week • Силовая",
                            notesRu = "Целевой рабочий диапазон и повышение интенсивности на +${(waveFrac * 100).roundToInt()}%.",
                        )
                        else -> MesocycleWeekPrescription(
                            weekNumber = week,
                            phase = MesocyclePhase.REALIZATION,
                            volumeMultiplier = 0.90,
                            intensityMultiplier = 1.0 + waveFrac * 1.6,
                            repShift = -2,
                            restMultiplier = 1.15,
                            targetRir = 1,
                            isDeload = false,
                            headlineRu = "Неделя $week • Тяжёлая",
                            notesRu = "Максимальная плотность стимула: меньше повторов, увеличенный отдых и тяжелый вес.",
                        )
                    }
                }

                PeriodizationType.BLOCK -> {
                    when {
                        nonDeloadProgress < 0.45 -> MesocycleWeekPrescription(
                            weekNumber = week,
                            phase = MesocyclePhase.ACCUMULATION,
                            volumeMultiplier = 1.15,
                            intensityMultiplier = 0.92 + nonDeloadProgress * 0.12,
                            repShift = 2,
                            restMultiplier = 0.9,
                            targetRir = min(3, baseRir + 1),
                            isDeload = false,
                            headlineRu = "Неделя $week • Блок накопления",
                            notesRu = "Фокус на объём и технику: расширенный диапазон повторений и запас сил (RIR ${min(3, baseRir + 1)}).",
                        )
                        nonDeloadProgress < 0.80 -> MesocycleWeekPrescription(
                            weekNumber = week,
                            phase = MesocyclePhase.INTENSIFICATION,
                            volumeMultiplier = 1.0,
                            intensityMultiplier = 1.0 + waveFrac,
                            repShift = 0,
                            restMultiplier = 1.05,
                            targetRir = baseRir,
                            isDeload = false,
                            headlineRu = "Неделя $week • Блок интенсификации",
                            notesRu = "Переход от объёма к росту рабочих весов при RIR $baseRir.",
                        )
                        else -> MesocycleWeekPrescription(
                            weekNumber = week,
                            phase = MesocyclePhase.REALIZATION,
                            volumeMultiplier = 0.85,
                            intensityMultiplier = 1.0 + waveFrac * 1.8,
                            repShift = -2,
                            restMultiplier = 1.2,
                            targetRir = 1,
                            isDeload = false,
                            headlineRu = "Неделя $week • Блок реализации",
                            notesRu = "Реализация пиковой силы: низкие повторы, полный отдых и целевой субмаксимальный вес.",
                        )
                    }
                }

                PeriodizationType.NONE -> error("Handled above")
            }
        }
    }

    fun adaptDaysToProgramType(
        days: List<ProgramWorkoutDay>,
        programType: ProgramType,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<ProgramWorkoutDay> {
        return days.map { day ->
            val updatedExercises = day.exercises.map { ex ->
                val catalogEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                    exerciseId = ex.exerciseId,
                    exerciseName = ex.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = ex.targetMuscle.rawKey,
                )
                val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    customExercises = customExercises,
                )
                val isCompound = catalogEntry?.type?.lowercase()?.let {
                    it.contains("силов") || it.contains("баз")
                } ?: (ex.requiredEquipment == EquipmentCategory.BARBELL)

                val targetRange = defaultRepRangeFor(programType, isCompound, bwOnly)
                val targetRest = defaultRestSecondsFor(programType, isCompound)
                val targetSets = when (programType) {
                    ProgramType.STRENGTH -> if (isCompound) max(4, ex.sets) else ex.sets.coerceIn(2, 4)
                    ProgramType.HYPERTROPHY -> ex.sets.coerceIn(3, 5)
                    ProgramType.ENDURANCE -> ex.sets.coerceIn(2, 4)
                    ProgramType.GPP -> ex.sets.coerceIn(3, 4)
                }
                val midReps = ((targetRange.first + targetRange.last) / 2.0).roundToInt()

                ex.copy(
                    sets = targetSets,
                    reps = midReps,
                    repsMin = targetRange.first,
                    repsMax = targetRange.last,
                    restSeconds = targetRest,
                    targetWeight = if (bwOnly) 0.0 else ex.targetWeight,
                )
            }
            val estimatedMinutes = max(
                25,
                updatedExercises.sumOf { it.sets * (it.restSeconds / 60.0 + 0.85) }.roundToInt(),
            )
            day.copy(
                exercises = updatedExercises,
                estimatedDuration = estimatedMinutes,
            )
        }
    }

    fun applyWeekPeriodizationToDays(
        days: List<ProgramWorkoutDay>,
        plan: ProgramEnginePlan,
        weekNumber: Int,
        equipmentList: List<EquipmentItem> = emptyList(),
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<ProgramWorkoutDay> {
        val weeks = computeMesocycleWeeks(plan)
        val prescription = weeks.firstOrNull { it.weekNumber == weekNumber }
            ?: weeks.firstOrNull()
            ?: return days

        return days.map { day ->
            val updatedExercises = day.exercises.map { ex ->
                val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    customExercises = customExercises,
                )
                val scaledSets = (ex.sets * prescription.volumeMultiplier)
                    .roundToInt()
                    .coerceIn(1, 7)

                val baseMin = ex.repsMin ?: max(1, ex.reps - 2)
                val baseMax = ex.repsMax ?: max(baseMin, ex.reps + 2)
                val nextReps = if (bwOnly && prescription.isDeload) {
                    max(3, (ex.reps * 0.7).roundToInt())
                } else {
                    (ex.reps + prescription.repShift).coerceIn(2, 35)
                }
                val nextMin = (baseMin + prescription.repShift).coerceIn(2, nextReps)
                val nextMax = max(nextReps, (baseMax + prescription.repShift).coerceIn(nextMin, 40))

                val nextRest = ((ex.restSeconds * prescription.restMultiplier) / 15.0)
                    .roundToInt() * 15
                val boundedRest = nextRest.coerceIn(30, 240)

                val nextWeight = if (bwOnly || ex.targetWeight <= 0.0) {
                    if (bwOnly) 0.0 else ex.targetWeight
                } else {
                    quantizeEquipmentWeight(
                        rawWeightKg = ex.targetWeight * prescription.intensityMultiplier,
                        requiredEquipment = ex.requiredEquipment,
                        equipmentList = equipmentList,
                        defaultStepKg = plan.progression.defaultWeightStepKg,
                    )
                }

                val phaseNote = if (prescription.isDeload) {
                    "Разгрузка (нед. ${prescription.weekNumber}): 65% объёма, RIR ${prescription.targetRir}"
                } else {
                    "${prescription.phase.labelRu} (нед. ${prescription.weekNumber}): целевой RIR ${prescription.targetRir}"
                }

                ex.copy(
                    sets = scaledSets,
                    reps = nextReps,
                    repsMin = nextMin,
                    repsMax = nextMax,
                    restSeconds = boundedRest,
                    targetWeight = nextWeight,
                    weightRecommendationReason = phaseNote,
                )
            }
            val estimatedMinutes = max(
                20,
                updatedExercises.sumOf { it.sets * (it.restSeconds / 60.0 + 0.85) }.roundToInt(),
            )
            day.copy(
                exercises = updatedExercises,
                estimatedDuration = estimatedMinutes,
            )
        }
    }

    fun defaultRepRangeFor(
        programType: ProgramType,
        isCompound: Boolean,
        isBodyweightOnly: Boolean,
    ): IntRange {
        if (isBodyweightOnly) {
            return when (programType) {
                ProgramType.STRENGTH -> 6..10
                ProgramType.HYPERTROPHY -> 10..15
                ProgramType.ENDURANCE -> 15..25
                ProgramType.GPP -> 12..18
            }
        }
        return when (programType) {
            ProgramType.STRENGTH -> if (isCompound) 3..6 else 6..8
            ProgramType.HYPERTROPHY -> if (isCompound) 6..10 else 10..14
            ProgramType.ENDURANCE -> if (isCompound) 12..16 else 15..20
            ProgramType.GPP -> if (isCompound) 8..12 else 12..16
        }
    }

    fun defaultRestSecondsFor(programType: ProgramType, isCompound: Boolean): Int = when (programType) {
        ProgramType.STRENGTH -> if (isCompound) 180 else 120
        ProgramType.HYPERTROPHY -> if (isCompound) 105 else 75
        ProgramType.ENDURANCE -> if (isCompound) 60 else 45
        ProgramType.GPP -> if (isCompound) 90 else 60
    }

    internal fun quantizeEquipmentWeight(
        rawWeightKg: Double,
        requiredEquipment: EquipmentCategory?,
        equipmentList: List<EquipmentItem>,
        defaultStepKg: Double,
    ): Double {
        if (!rawWeightKg.isFinite() || rawWeightKg <= 0.0) return 0.0
        val matchingEq = equipmentList.firstOrNull {
            it.id == requiredEquipment && (it.selected || it.owned == true)
        }
        val step = (matchingEq?.weightStepKg ?: defaultStepKg).takeIf { it > 0.0 } ?: 2.5
        val minKg = (matchingEq?.minWeightKg ?: step).coerceAtLeast(0.5)
        val maxKg = matchingEq?.maxWeightKg
        val snapped = ((rawWeightKg / step).roundToInt() * step).coerceAtLeast(minKg)
        val bounded = if (maxKg != null && maxKg >= minKg) min(snapped, maxKg) else snapped
        return (bounded * 100.0).roundToInt() / 100.0
    }

    private fun round2(v: Double): Double = (v * 100.0).roundToInt() / 100.0
    private fun round3(v: Double): Double = (v * 1000.0).roundToInt() / 1000.0
}
