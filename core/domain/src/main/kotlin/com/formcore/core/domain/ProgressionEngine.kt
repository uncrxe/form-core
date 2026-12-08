package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWeekPhase
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.SetType
import com.formcore.core.model.WeekLoadTier
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.roundToInt

enum class ProgressionExerciseCategory {
    TIMED,
    BODYWEIGHT_ONLY,
    WEIGHTED_BODYWEIGHT,
    COMPOUND,
    ISOLATION,
}

data class HistoricalExerciseSessionLog(
    val sessionDate: String,
    val workingWeightKg: Double,
    val setReps: List<Int>,
    val avgReps: Double,
    val avgRir: Double?,
)

/**
 * Unified progressive overload engine shared by template programs, generated programs,
 * and active workout session preparation.
 */
object ProgressionEngine {

    private val TIMED_KEYWORDS = listOf(
        "планка",
        "планк",
        "вис на перекладине на время",
        "активный вис",
        "пассивный вис",
        "стульчик",
        "удержание",
        "изометрич",
        "plank",
        "dead hang",
        "wall sit",
        "l-sit",
        "на время",
    )

    private val UNILATERAL_KEYWORDS = listOf(
        "одной рукой",
        "одной ногой",
        "на одной ноге",
        "на одной руке",
        "поочеред",
        "болгарск",
        "выпад",
        "single arm",
        "single-arm",
        "single leg",
        "single-leg",
        "one arm",
        "one-arm",
    )

    private val COMPOUND_KEYWORDS = listOf(
        "жим штанги",
        "жим гантелей",
        "присед",
        "становая",
        "румынская тяга",
        "тяга штанги",
        "тяга т-грифа",
        "армейский жим",
        "выпады",
        "болгарские",
        "жим ногами",
        "отжимания на брусьях",
        "подтягивания",
        "ягодичный мост",
        "bench press",
        "squat",
        "deadlift",
        "overhead press",
        "barbell row",
    )

    fun isTimedExercise(
        exerciseId: String?,
        exerciseName: String,
        isTimedHint: Boolean = false,
    ): Boolean {
        if (isTimedHint) return true
        val idLower = (exerciseId ?: "").trim().lowercase()
        val nameLower = normalizeName(exerciseName)
        if (idLower.contains("plank") || idLower.contains("hang") || idLower.contains("wall_sit")) {
            return true
        }
        return TIMED_KEYWORDS.any { kw -> nameLower.contains(kw) }
    }

    fun isUnilateralExercise(
        exerciseId: String?,
        exerciseName: String,
    ): Boolean {
        val idLower = (exerciseId ?: "").trim().lowercase()
        val nameLower = normalizeName(exerciseName)
        if (idLower.contains("single_") || idLower.contains("one_arm") || idLower.contains("bulgarian")) {
            return true
        }
        return UNILATERAL_KEYWORDS.any { kw -> nameLower.contains(kw) }
    }

    fun classifyExerciseCategory(
        exercise: ProgramExerciseTemplate,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): ProgressionExerciseCategory {
        if (isTimedExercise(exercise.exerciseId, exercise.name, exercise.isTimed)) {
            return ProgressionExerciseCategory.TIMED
        }
        val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
            exerciseId = exercise.exerciseId,
            name = exercise.name,
            targetMuscle = exercise.targetMuscle.rawKey,
            isBodyweight = exercise.isBodyweight,
            requiredEquipment = exercise.requiredEquipment?.rawKey,
            customExercises = customExercises,
        )
        if (bwOnly) return ProgressionExerciseCategory.BODYWEIGHT_ONLY
        if (exercise.isBodyweight) return ProgressionExerciseCategory.WEIGHTED_BODYWEIGHT

        val catalogEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            customExercises = customExercises,
            preferredPrimaryMuscle = exercise.targetMuscle.rawKey,
        )
        val typeLower = (catalogEntry?.type ?: "").lowercase()
        val nameLower = normalizeName(exercise.name)
        val isCompound = typeLower.contains("базов") ||
            typeLower.contains("силов") ||
            exercise.requiredEquipment == EquipmentCategory.BARBELL ||
            COMPOUND_KEYWORDS.any { nameLower.contains(it) }
        val isIsolation = typeLower.contains("изол")
        return when {
            isIsolation -> ProgressionExerciseCategory.ISOLATION
            isCompound -> ProgressionExerciseCategory.COMPOUND
            else -> ProgressionExerciseCategory.ISOLATION
        }
    }

    fun resolveWeightStepKg(
        category: ProgressionExerciseCategory,
        requiredEquipment: EquipmentCategory?,
        equipmentList: List<EquipmentItem>,
        compoundStepKg: Double,
        isolationStepKg: Double,
    ): Double {
        val cleanCompound = compoundStepKg.takeIf { it.isFinite() && it > 0.0 } ?: 2.5
        val cleanIsolation = isolationStepKg.takeIf { it.isFinite() && it > 0.0 } ?: 1.25
        if (requiredEquipment == EquipmentCategory.KETTLEBELLS) {
            val kbStep = equipmentList.firstOrNull {
                it.id == EquipmentCategory.KETTLEBELLS && (it.selected || it.owned == true)
            }?.weightStepKg
            if (kbStep != null && kbStep > 0.0) return kbStep
        }
        return when (category) {
            ProgressionExerciseCategory.COMPOUND,
            ProgressionExerciseCategory.WEIGHTED_BODYWEIGHT,
            -> cleanCompound
            ProgressionExerciseCategory.ISOLATION -> cleanIsolation
            ProgressionExerciseCategory.BODYWEIGHT_ONLY,
            ProgressionExerciseCategory.TIMED,
            -> 0.0
        }
    }

    fun quantizeWeightKg(
        rawWeightKg: Double,
        stepKg: Double,
        requiredEquipment: EquipmentCategory?,
        equipmentList: List<EquipmentItem>,
        allowZero: Boolean = false,
    ): Double {
        if (!rawWeightKg.isFinite() || rawWeightKg <= 0.0) {
            return if (allowZero) 0.0 else 0.0
        }
        val effectiveStep = stepKg.takeIf { it.isFinite() && it > 0.0 } ?: 2.5
        val eqItem = equipmentList.firstOrNull {
            it.id == requiredEquipment && (it.selected || it.owned == true)
        }
        val minBound = eqItem?.minWeightKg?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
        val maxBound = eqItem?.maxWeightKg?.takeIf { it.isFinite() && it > 0.0 } ?: Double.MAX_VALUE
        val snapped = round(rawWeightKg / effectiveStep) * effectiveStep
        val bounded = snapped.coerceIn(minBound, maxBound)
        return (bounded * 100.0).roundToInt() / 100.0
    }

    fun extractRecentExerciseLogs(
        exerciseId: String?,
        exerciseName: String,
        sessions: List<WorkoutSession>,
        maxSessions: Int = 3,
    ): List<HistoricalExerciseSessionLog> {
        val targetNameNorm = normalizeName(exerciseName)
        val sorted = sessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED }
            .sortedWith(
                compareByDescending<WorkoutSession> { it.date }
                    .thenByDescending { it.completedAt ?: 0L },
            )

        val logs = mutableListOf<HistoricalExerciseSessionLog>()
        for (session in sorted) {
            val matched = session.exercises.firstOrNull { ex ->
                ex.skipped != true && (
                    (!exerciseId.isNullOrBlank() && ex.exerciseId == exerciseId) ||
                        normalizeName(ex.name) == targetNameNorm
                    )
            } ?: continue

            val workingSets = matched.sets.filter { set ->
                set.completed && set.setType != SetType.WARMUP && set.reps > 0
            }
            if (workingSets.isEmpty()) continue

            val weights = workingSets.mapNotNull { it.weightKg?.takeIf { w -> w.isFinite() && w >= 0.0 } }
            val topWeight = if (weights.isEmpty()) 0.0 else weights.maxOrNull() ?: 0.0
            val repsList = workingSets.map { it.reps }
            val avgReps = repsList.average()
            val rirs = workingSets.mapNotNull { it.rir }
            val avgRir = if (rirs.isNotEmpty()) rirs.average() else null

            logs += HistoricalExerciseSessionLog(
                sessionDate = session.date,
                workingWeightKg = topWeight,
                setReps = repsList,
                avgReps = avgReps,
                avgRir = avgRir,
            )
            if (logs.size >= maxSessions) break
        }
        return logs
    }

    fun buildWarmupSets(
        workingWeightKg: Double,
        category: ProgressionExerciseCategory,
        requiredEquipment: EquipmentCategory?,
        equipmentList: List<EquipmentItem>,
        stepKg: Double = 2.5,
    ): List<ExerciseSet> {
        if (category == ProgressionExerciseCategory.BODYWEIGHT_ONLY ||
            category == ProgressionExerciseCategory.TIMED ||
            !workingWeightKg.isFinite() ||
            workingWeightKg < 40.0
        ) {
            return emptyList()
        }
        val w50 = quantizeWeightKg(workingWeightKg * 0.5, stepKg, requiredEquipment, equipmentList)
        val w75 = quantizeWeightKg(workingWeightKg * 0.75, stepKg, requiredEquipment, equipmentList)
        val warmups = mutableListOf<ExerciseSet>()
        if (w50 > 0.0 && w50 < workingWeightKg) {
            warmups += ExerciseSet(
                setNumber = 1,
                weightKg = w50,
                reps = 8,
                completed = false,
                setType = SetType.WARMUP,
                isAutoFilled = true,
                note = "Разминка 50%",
            )
        }
        if (w75 > w50 && w75 < workingWeightKg) {
            warmups += ExerciseSet(
                setNumber = warmups.size + 1,
                weightKg = w75,
                reps = 4,
                completed = false,
                setType = SetType.WARMUP,
                isAutoFilled = true,
                note = "Подводящий 75%",
            )
        }
        return warmups
    }

    fun buildWeeklyProgressionPlan(
        totalWeeks: Int = 4,
        deloadEveryWeeks: Int = 4,
        isMobility: Boolean = false,
    ): List<ProgramWeekPhase> {
        val safeWeeks = totalWeeks.coerceIn(4, 6)
        val deloadWeek = deloadEveryWeeks.coerceIn(4, safeWeeks)
        if (isMobility) {
            return (1..safeWeeks).map { week ->
                if (week == deloadWeek || week == safeWeeks) {
                    ProgramWeekPhase(
                        weekNumber = week,
                        titleRu = "Неделя $week • Восстановление",
                        noteRu = "Мягкая амплитуда без натяжения, закрепление подвижности.",
                        isDeload = true,
                    )
                } else {
                    ProgramWeekPhase(
                        weekNumber = week,
                        titleRu = "Неделя $week • Контроль амплитуды",
                        noteRu = "Плавное увеличение времени удержания (+5 сек) и глубины движения.",
                        isDeload = false,
                    )
                }
            }
        }
        return (1..safeWeeks).map { week ->
            when {
                week == deloadWeek || (safeWeeks >= 6 && week == safeWeeks) -> ProgramWeekPhase(
                    weekNumber = week,
                    titleRu = "Неделя $week • Разгрузка (Deload)",
                    noteRu = "−35–40% подходов и 85% рабочего веса для восстановления ЦНС и суставов.",
                    isDeload = true,
                )
                week == 1 -> ProgramWeekPhase(
                    weekNumber = week,
                    titleRu = "Неделя 1 • База и калибровка",
                    noteRu = "Закрепление техники в нижней–средней зоне целевого диапазона повторений (RIR 2–3).",
                    isDeload = false,
                )
                week < deloadWeek - 1 -> ProgramWeekPhase(
                    weekNumber = week,
                    titleRu = "Неделя $week • Набор повторений",
                    noteRu = "Двойная прогрессия: добираем повторения в рабочих подходах при сохранении веса.",
                    isDeload = false,
                )
                else -> ProgramWeekPhase(
                    weekNumber = week,
                    titleRu = "Неделя $week • Реализация и шаг веса",
                    noteRu = "Выход на верх диапазона повторений и плановое повышение рабочего веса.",
                    isDeload = false,
                )
            }
        }
    }

    fun recommendExercise(
        dayId: String,
        dayName: String,
        exerciseIndex: Int,
        exercise: ProgramExerciseTemplate,
        programType: ProgramType = ProgramType.HYPERTROPHY,
        progression: ProgressionConfig = ProgressionConfig(),
        compoundStepKg: Double = progression.defaultWeightStepKg,
        isolationStepKg: Double = 1.25,
        weekPrescription: MesocycleWeekPrescription? = null,
        snapshot: StartingWeightSnapshot,
        now: LocalDate = LocalDate.now(),
    ): ExerciseProgressionRecommendation {
        val customExercises = snapshot.customExercises
        val userBodyWeightKg = snapshot.profile?.weightKg
        val category = classifyExerciseCategory(exercise, customExercises)
        val isTimed = category == ProgressionExerciseCategory.TIMED
        val isBodyweightOnly = category == ProgressionExerciseCategory.BODYWEIGHT_ONLY || isTimed
        val isUnilateral = isUnilateralExercise(exercise.exerciseId, exercise.name)
        val unitSuffix = if (isTimed) "сек" else "повт."

        val repMin = (exercise.repsMin ?: when {
            isTimed -> max(15, exercise.reps - 15)
            else -> max(1, exercise.reps - 2)
        }).coerceAtLeast(1)
        val repMax = (exercise.repsMax ?: when {
            isTimed -> max(repMin, exercise.reps + 15)
            else -> max(repMin, exercise.reps + 2)
        }).coerceAtLeast(repMin)
        val prescribedSets = exercise.sets.coerceAtLeast(1)
        val stepKg = resolveWeightStepKg(
            category = category,
            requiredEquipment = exercise.requiredEquipment,
            equipmentList = snapshot.equipmentList,
            compoundStepKg = compoundStepKg,
            isolationStepKg = isolationStepKg,
        )

        val historyLogs = extractRecentExerciseLogs(
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            sessions = snapshot.sessions,
            maxSessions = 3,
        )
        val latest = historyLogs.firstOrNull()

        // 1. Planned deload week overrides positive progression
        if (weekPrescription?.isDeload == true) {
            val deloadSets = (prescribedSets * weekPrescription.volumeMultiplier)
                .roundToInt()
                .coerceIn(1, prescribedSets)
            val referenceWeight = latest?.workingWeightKg?.takeIf { it > 0.0 } ?: exercise.targetWeight
            val deloadWeight = if (isBodyweightOnly || referenceWeight <= 0.0) {
                0.0
            } else {
                quantizeWeightKg(
                    rawWeightKg = referenceWeight * weekPrescription.intensityMultiplier,
                    stepKg = stepKg,
                    requiredEquipment = exercise.requiredEquipment,
                    equipmentList = snapshot.equipmentList,
                    allowZero = exercise.isBodyweight,
                )
            }
            val deloadReps = if (isBodyweightOnly) {
                max(if (isTimed) 15 else 3, (exercise.reps * 0.7).roundToInt())
            } else {
                exercise.reps
            }
            val load = CoreMath.calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = deloadWeight,
                reps = deloadReps,
                userBodyWeightKg = userBodyWeightKg,
            )
            return ExerciseProgressionRecommendation(
                dayId = dayId,
                dayName = dayName,
                exerciseIndex = exerciseIndex,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                isBodyweight = exercise.isBodyweight,
                isBodyweightOnly = isBodyweightOnly,
                currentWeightKg = exercise.targetWeight,
                recommendedWeightKg = deloadWeight,
                currentReps = exercise.reps,
                recommendedReps = deloadReps,
                currentSets = prescribedSets,
                recommendedSets = deloadSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = latest?.sessionDate,
                lastAvgReps = latest?.avgReps,
                lastWorkingWeightKg = latest?.workingWeightKg,
                lastAvgRir = latest?.avgRir,
                actionType = ProgressionActionType.DELOAD_REDUCE,
                rationaleRu = buildString {
                    append("Разгрузочная неделя (${weekPrescription.weekNumber}): $deloadSets подх.")
                    if (deloadWeight > 0.0) append(" × ${formatWeight(deloadWeight)} кг")
                    else append(" × $deloadReps $unitSuffix")
                    append(" для восстановления.")
                },
            )
        }

        // 2. Detraining break (> 14 days since last session for this exercise)
        val daysSinceLast = latest?.let {
            val parsed = DateUtils.parseIsoDateLocal(it.sessionDate) ?: return@let null
            ChronoUnit.DAYS.between(parsed, now).toInt().coerceAtLeast(0)
        }
        if (latest != null && daysSinceLast != null && daysSinceLast > TrainingEngineConfig.Progression.BREAK_DAYS_THRESHOLD) {
            val restartWeight = if (isBodyweightOnly || latest.workingWeightKg <= 0.0) {
                0.0
            } else {
                quantizeWeightKg(
                    rawWeightKg = latest.workingWeightKg * 0.875,
                    stepKg = stepKg,
                    requiredEquipment = exercise.requiredEquipment,
                    equipmentList = snapshot.equipmentList,
                    allowZero = exercise.isBodyweight,
                )
            }
            val restartReps = if (isBodyweightOnly) {
                max(repMin, (latest.avgReps * 0.85).roundToInt())
            } else {
                repMin
            }
            val load = CoreMath.calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = restartWeight,
                reps = restartReps,
                userBodyWeightKg = userBodyWeightKg,
            )
            return ExerciseProgressionRecommendation(
                dayId = dayId,
                dayName = dayName,
                exerciseIndex = exerciseIndex,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                isBodyweight = exercise.isBodyweight,
                isBodyweightOnly = isBodyweightOnly,
                currentWeightKg = exercise.targetWeight,
                recommendedWeightKg = restartWeight,
                currentReps = exercise.reps,
                recommendedReps = restartReps,
                currentSets = prescribedSets,
                recommendedSets = prescribedSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = latest.sessionDate,
                lastAvgReps = latest.avgReps,
                lastWorkingWeightKg = latest.workingWeightKg,
                lastAvgRir = latest.avgRir,
                actionType = ProgressionActionType.DELOAD_REDUCE,
                rationaleRu = if (restartWeight > 0.0) {
                    "Перерыв $daysSinceLast дн. (>14 дн.): мягкий возврат на ~88% — ${formatWeight(restartWeight)} кг × $restartReps $unitSuffix."
                } else {
                    "Перерыв $daysSinceLast дн. (>14 дн.): плавный возврат — начните с $restartReps $unitSuffix."
                },
            )
        }

        // 3. First session without history
        if (latest == null) {
            if (isBodyweightOnly) {
                val startReps = exercise.reps.coerceAtLeast(1)
                val load = CoreMath.calculateSetLoad(
                    isBodyweight = exercise.isBodyweight,
                    weightKg = 0.0,
                    reps = startReps,
                    userBodyWeightKg = userBodyWeightKg,
                )
                return ExerciseProgressionRecommendation(
                    dayId = dayId,
                    dayName = dayName,
                    exerciseIndex = exerciseIndex,
                    exerciseId = exercise.exerciseId,
                    exerciseName = exercise.name,
                    isBodyweight = exercise.isBodyweight,
                    isBodyweightOnly = true,
                    currentWeightKg = 0.0,
                    recommendedWeightKg = 0.0,
                    currentReps = exercise.reps,
                    recommendedReps = startReps,
                    currentSets = prescribedSets,
                    recommendedSets = prescribedSets,
                    effectiveTotalLoadKg = load.effectiveWeightKg,
                    lastSessionDate = null,
                    lastAvgReps = null,
                    lastWorkingWeightKg = null,
                    lastAvgRir = null,
                    actionType = ProgressionActionType.HOLD_CONSOLIDATE,
                    rationaleRu = if (isTimed) {
                        "Первая сессия: $prescribedSets×$startReps сек (цель $repMin–$repMax сек)."
                    } else {
                        "Собственный вес: начните с $prescribedSets×$startReps повт. (диапазон $repMin–$repMax)."
                    },
                )
            }

            val startRecWeight = if (exercise.targetWeight > 0.0) {
                exercise.targetWeight
            } else {
                StartingWeightRecommender.recommendStartingWeight(
                    request = StartingWeightRequest(
                        exerciseName = exercise.name,
                        exerciseId = exercise.exerciseId,
                        targetMuscle = exercise.targetMuscle.rawKey,
                        secondaryMuscles = exercise.secondaryMuscles,
                        requiredEquipment = exercise.requiredEquipment?.rawKey,
                        isBodyweight = exercise.isBodyweight,
                        setsCount = prescribedSets,
                        targetReps = exercise.reps.coerceAtLeast(1),
                        goal = programType.goalQueryRu,
                        experience = snapshot.userParameters?.level ?: snapshot.profile?.experienceLevel,
                        trainingExperienceMonths = snapshot.userParameters?.trainingExperienceMonths
                            ?: snapshot.profile?.trainingExperienceMonths,
                        priorSports = snapshot.userParameters?.priorSports ?: snapshot.profile?.priorSports,
                        now = now,
                    ),
                    snapshot = snapshot,
                ).workingWeightKg ?: 0.0
            }

            val load = CoreMath.calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = startRecWeight,
                reps = exercise.reps,
                userBodyWeightKg = userBodyWeightKg,
            )
            return ExerciseProgressionRecommendation(
                dayId = dayId,
                dayName = dayName,
                exerciseIndex = exerciseIndex,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                isBodyweight = exercise.isBodyweight,
                isBodyweightOnly = false,
                currentWeightKg = exercise.targetWeight,
                recommendedWeightKg = startRecWeight,
                currentReps = exercise.reps,
                recommendedReps = exercise.reps,
                currentSets = prescribedSets,
                recommendedSets = prescribedSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = null,
                lastAvgReps = null,
                lastWorkingWeightKg = null,
                lastAvgRir = null,
                actionType = if (exercise.targetWeight <= 0.0 && startRecWeight > 0.0) {
                    ProgressionActionType.SET_STARTING_WEIGHT
                } else {
                    ProgressionActionType.HOLD_CONSOLIDATE
                },
                rationaleRu = when {
                    startRecWeight > 0.0 && exercise.isBodyweight ->
                        "Стартовый ориентир: +${formatWeight(startRecWeight)} кг × $repMin–$repMax повт. (можно изменить вручную)."
                    startRecWeight > 0.0 ->
                        "Первая сессия: ориентир ${formatWeight(startRecWeight)} кг × $repMin–$repMax (можно изменить вручную)."
                    exercise.isBodyweight ->
                        "Начните с собственного веса × $repMin–$repMax; при закрытии $repMax повт. добавим отягощение."
                    else ->
                        "Первая сессия: подберите комфортный вес с запасом 2–3 повтора (можно изменить вручную)."
                },
            )
        }

        // 4. Stagnation check across last 2–3 completed sessions
        val baseWeight = when {
            latest.workingWeightKg >= 0.0 -> latest.workingWeightKg
            else -> exercise.targetWeight.coerceAtLeast(0.0)
        }
        val targetForComparison = exercise.reps.coerceIn(repMin, repMax)
        val consecutiveFailures = countConsecutiveUnderTargetSessions(
            logs = historyLogs,
            referenceWeightKg = baseWeight,
            prescribedSets = prescribedSets,
            repMin = repMin,
            targetReps = targetForComparison,
            targetRirMin = progression.targetRirMin,
        )

        val historyText = formatLastResultSummary(
            log = latest,
            isBodyweightOnly = isBodyweightOnly,
            isTimed = isTimed,
        )

        if (consecutiveFailures >= 3 && !isBodyweightOnly && baseWeight > 0.0) {
            val reducedRaw = baseWeight * 0.925 // ~7.5% reduction (within 5-10%)
            var reducedWeight = quantizeWeightKg(
                rawWeightKg = reducedRaw,
                stepKg = stepKg,
                requiredEquipment = exercise.requiredEquipment,
                equipmentList = snapshot.equipmentList,
                allowZero = exercise.isBodyweight,
            )
            if (reducedWeight >= baseWeight && baseWeight > stepKg) {
                reducedWeight = quantizeWeightKg(
                    rawWeightKg = baseWeight - stepKg,
                    stepKg = stepKg,
                    requiredEquipment = exercise.requiredEquipment,
                    equipmentList = snapshot.equipmentList,
                    allowZero = exercise.isBodyweight,
                )
            }
            val load = CoreMath.calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = reducedWeight,
                reps = repMin,
                userBodyWeightKg = userBodyWeightKg,
            )
            return ExerciseProgressionRecommendation(
                dayId = dayId,
                dayName = dayName,
                exerciseIndex = exerciseIndex,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                isBodyweight = exercise.isBodyweight,
                isBodyweightOnly = false,
                currentWeightKg = exercise.targetWeight,
                recommendedWeightKg = reducedWeight,
                currentReps = exercise.reps,
                recommendedReps = repMin,
                currentSets = prescribedSets,
                recommendedSets = prescribedSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = latest.sessionDate,
                lastAvgReps = latest.avgReps,
                lastWorkingWeightKg = latest.workingWeightKg,
                lastAvgRir = latest.avgRir,
                actionType = ProgressionActionType.DELOAD_REDUCE,
                rationaleRu = "3 сессии подряд ниже цели (прошлый раз $historyText). Снизь вес до ${formatWeight(reducedWeight)} кг × $repMin и набери форму заново.",
            )
        }

        if (consecutiveFailures == 2) {
            val holdReps = targetForComparison
            val load = CoreMath.calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = baseWeight,
                reps = holdReps,
                userBodyWeightKg = userBodyWeightKg,
            )
            return ExerciseProgressionRecommendation(
                dayId = dayId,
                dayName = dayName,
                exerciseIndex = exerciseIndex,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                isBodyweight = exercise.isBodyweight,
                isBodyweightOnly = isBodyweightOnly,
                currentWeightKg = exercise.targetWeight,
                recommendedWeightKg = baseWeight,
                currentReps = exercise.reps,
                recommendedReps = holdReps,
                currentSets = prescribedSets,
                recommendedSets = prescribedSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = latest.sessionDate,
                lastAvgReps = latest.avgReps,
                lastWorkingWeightKg = latest.workingWeightKg,
                lastAvgRir = latest.avgRir,
                actionType = ProgressionActionType.HOLD_CONSOLIDATE,
                rationaleRu = if (isBodyweightOnly) {
                    "2 сессии подряд без прогресса ($historyText). Повтори цель $holdReps $unitSuffix с чистой техникой."
                } else {
                    "2 сессии подряд ниже цели ($historyText). Повтори ${formatWeight(baseWeight)} кг и добей $holdReps во всех подходах."
                },
            )
        }

        // 5. Light wave week check (if undulating periodization prescribes lighter wave)
        val isLightWaveWeek = weekPrescription != null &&
            !weekPrescription.isDeload &&
            weekPrescription.loadTier == WeekLoadTier.LIGHT &&
            weekPrescription.intensityMultiplier <= 0.93

        var candidateWeight = if (isBodyweightOnly) 0.0 else baseWeight
        var candidateReps = targetForComparison
        var candidateSets = if (weekPrescription != null && abs(weekPrescription.volumeMultiplier - 1.0) >= 0.08) {
            (prescribedSets * weekPrescription.volumeMultiplier).roundToInt().coerceIn(1, 7)
        } else {
            prescribedSets
        }
        var action = ProgressionActionType.HOLD_CONSOLIDATE
        var reasonRu: String

        val setReps = latest.setReps
        val hasEnoughSets = setReps.size >= prescribedSets
        val allHitRepCeiling = hasEnoughSets && setReps.all { it >= repMax }
        val allHitTarget = hasEnoughSets && setReps.all { it >= targetForComparison }
        val minCompletedReps = setReps.minOrNull() ?: targetForComparison
        val rirReady = latest.avgRir == null || latest.avgRir >= progression.targetRirMin
        val extraEasy = latest.avgRir != null && latest.avgRir > progression.targetRirMax + 1

        if (isLightWaveWeek && !isBodyweightOnly && baseWeight > 0.0) {
            val lightRaw = max(baseWeight, exercise.targetWeight) * weekPrescription!!.intensityMultiplier
            candidateWeight = quantizeWeightKg(lightRaw, stepKg, exercise.requiredEquipment, snapshot.equipmentList, exercise.isBodyweight)
            candidateReps = (exercise.reps + weekPrescription.repShift).coerceIn(2, 35)
            action = if (weekPrescription.repShift > 0) ProgressionActionType.INCREASE_REPS else ProgressionActionType.HOLD_CONSOLIDATE
            reasonRu = "Прошлый раз $historyText. Лёгкая волна (${(weekPrescription.intensityMultiplier * 100).roundToInt()}%): ${formatWeight(candidateWeight)} кг × $candidateReps."
        } else if (isTimed) {
            val stepSec = 5
            if (allHitRepCeiling && rirReady) {
                candidateReps = min(180, max(repMax, minCompletedReps) + stepSec)
                action = ProgressionActionType.INCREASE_REPS
                reasonRu = "Прошлый раз $historyText. Все подходы закрыты на $repMax сек — увеличьте удержание до $candidateReps сек."
            } else if (allHitTarget && rirReady) {
                candidateReps = min(repMax, minCompletedReps + stepSec)
                action = ProgressionActionType.INCREASE_REPS
                reasonRu = "Прошлый раз $historyText. Все подходы выполнены — поднимите цель до $candidateReps сек."
            } else {
                candidateReps = targetForComparison
                action = ProgressionActionType.HOLD_CONSOLIDATE
                reasonRu = "Прошлый раз $historyText. Повтори цель $candidateReps сек во всех подходах."
            }
        } else if (isBodyweightOnly) {
            if ((allHitRepCeiling || (hasEnoughSets && minCompletedReps >= repMax)) && rirReady) {
                val nextReps = min(40, (latest.avgReps.roundToInt()) + progression.repsStep.coerceAtLeast(1))
                if (nextReps >= repMax + 3 && prescribedSets < 5) {
                    candidateSets = prescribedSets + 1
                    candidateReps = repMin
                    action = ProgressionActionType.INCREASE_REPS
                    reasonRu = "Прошлый раз $historyText. Достигнут верх диапазона — добавляем подход ($candidateSets×$candidateReps)."
                } else {
                    candidateReps = nextReps
                    action = ProgressionActionType.INCREASE_REPS
                    reasonRu = "Прошлый раз $historyText. Все подходы закрыты — цель $candidateReps повт."
                }
            } else if (allHitTarget && rirReady) {
                candidateReps = min(repMax, minCompletedReps + progression.repsStep.coerceAtLeast(1))
                action = ProgressionActionType.INCREASE_REPS
                reasonRu = "Прошлый раз $historyText. Удерживай технику и подними цель до $candidateReps повт."
            } else {
                candidateReps = targetForComparison
                action = ProgressionActionType.HOLD_CONSOLIDATE
                reasonRu = "Прошлый раз $historyText. Повтори и добей $candidateReps повт. во всех подходах."
            }
        } else {
            // Standard weighted or weighted bodyweight progression
            val effectiveStrategy = progression.strategy
            when (effectiveStrategy) {
                ProgressionStrategy.DOUBLE_PROGRESSION -> {
                    if ((allHitRepCeiling || extraEasy) && rirReady) {
                        val canBumpWeight = !exercise.isBodyweight || progression.autoApplyBodyweightExternalLoad
                        if (canBumpWeight && stepKg > 0.0) {
                            candidateWeight = quantizeWeightKg(
                                rawWeightKg = baseWeight + stepKg,
                                stepKg = stepKg,
                                requiredEquipment = exercise.requiredEquipment,
                                equipmentList = snapshot.equipmentList,
                                allowZero = exercise.isBodyweight,
                            )
                            candidateReps = repMin
                            action = if (exercise.isBodyweight) {
                                ProgressionActionType.INCREASE_ADDED_WEIGHT
                            } else {
                                ProgressionActionType.INCREASE_WEIGHT
                            }
                            val prefix = if (exercise.isBodyweight) "+" else ""
                            reasonRu = "Прошлый раз $historyText (верх $repMin–$repMax). Повышаем до $prefix${formatWeight(candidateWeight)} кг × $repMin."
                        } else {
                            candidateReps = min(30, minCompletedReps + progression.repsStep.coerceAtLeast(1))
                            action = ProgressionActionType.INCREASE_REPS
                            reasonRu = "Прошлый раз $historyText. Повышаем цель до $candidateReps повт."
                        }
                    } else if (allHitTarget && minCompletedReps < repMax && rirReady) {
                        candidateWeight = baseWeight
                        candidateReps = min(repMax, max(targetForComparison + progression.repsStep, minCompletedReps + progression.repsStep))
                        action = ProgressionActionType.INCREASE_REPS
                        reasonRu = "Прошлый раз $historyText. Повтори ${formatWeight(baseWeight)} кг и подними цель до $candidateReps повт."
                    } else {
                        candidateWeight = baseWeight
                        candidateReps = targetForComparison
                        action = ProgressionActionType.HOLD_CONSOLIDATE
                        reasonRu = if (baseWeight > 0.0) {
                            "Прошлый раз $historyText. Повтори ${formatWeight(baseWeight)} кг и добей $candidateReps во всех подходах."
                        } else {
                            "Прошлый раз $historyText. Добей $candidateReps повт. во всех подходах с контролем техники."
                        }
                    }
                }

                ProgressionStrategy.LINEAR_WEIGHT -> {
                    if (allHitTarget && rirReady) {
                        val canBumpWeight = !exercise.isBodyweight || progression.autoApplyBodyweightExternalLoad
                        if (canBumpWeight && stepKg > 0.0) {
                            candidateWeight = quantizeWeightKg(
                                rawWeightKg = baseWeight + stepKg,
                                stepKg = stepKg,
                                requiredEquipment = exercise.requiredEquipment,
                                equipmentList = snapshot.equipmentList,
                                allowZero = exercise.isBodyweight,
                            )
                            action = if (exercise.isBodyweight) ProgressionActionType.INCREASE_ADDED_WEIGHT else ProgressionActionType.INCREASE_WEIGHT
                            reasonRu = "Прошлый раз $historyText. Линейный шаг: повышаем до ${formatWeight(candidateWeight)} кг."
                        } else {
                            candidateReps = min(30, targetForComparison + progression.repsStep)
                            action = ProgressionActionType.INCREASE_REPS
                            reasonRu = "Прошлый раз $historyText. Цель: $candidateReps повт."
                        }
                    } else {
                        candidateWeight = baseWeight
                        candidateReps = targetForComparison
                        action = ProgressionActionType.HOLD_CONSOLIDATE
                        reasonRu = "Прошлый раз $historyText. Повтори ${formatWeight(baseWeight)} кг и добей $candidateReps во всех подходах."
                    }
                }

                ProgressionStrategy.WAVE_PERCENT -> {
                    val mult = weekPrescription?.intensityMultiplier ?: 1.025
                    val snapped = quantizeWeightKg(
                        rawWeightKg = max(baseWeight, exercise.targetWeight) * mult,
                        stepKg = stepKg,
                        requiredEquipment = exercise.requiredEquipment,
                        equipmentList = snapshot.equipmentList,
                        allowZero = exercise.isBodyweight,
                    )
                    if (hasEnoughSets && setReps.all { it >= repMin } && rirReady && snapped > baseWeight) {
                        candidateWeight = snapped
                        candidateReps = (exercise.reps + (weekPrescription?.repShift ?: 0)).coerceIn(2, 30)
                        action = if (exercise.isBodyweight) ProgressionActionType.INCREASE_ADDED_WEIGHT else ProgressionActionType.INCREASE_WEIGHT
                        reasonRu = "Прошлый раз $historyText. Волновая неделя (${(mult * 100).roundToInt()}%): ${formatWeight(candidateWeight)} кг × $candidateReps."
                    } else if ((allHitRepCeiling || extraEasy) && rirReady && stepKg > 0.0) {
                        candidateWeight = quantizeWeightKg(
                            rawWeightKg = baseWeight + stepKg,
                            stepKg = stepKg,
                            requiredEquipment = exercise.requiredEquipment,
                            equipmentList = snapshot.equipmentList,
                            allowZero = exercise.isBodyweight,
                        )
                        candidateReps = repMin
                        action = if (exercise.isBodyweight) ProgressionActionType.INCREASE_ADDED_WEIGHT else ProgressionActionType.INCREASE_WEIGHT
                        reasonRu = "Прошлый раз $historyText (верх $repMin–$repMax). Волна пройдена — шаг до ${formatWeight(candidateWeight)} кг × $repMin."
                    } else if (hasEnoughSets && minCompletedReps < repMax && rirReady) {
                        candidateReps = min(repMax, minCompletedReps + progression.repsStep)
                        action = ProgressionActionType.INCREASE_REPS
                        reasonRu = "Прошлый раз $historyText. Повтори ${formatWeight(baseWeight)} кг и добей $candidateReps во всех подходах."
                    } else {
                        reasonRu = "Прошлый раз $historyText. Закрепите ${formatWeight(baseWeight)} кг × $targetForComparison."
                    }
                }

                ProgressionStrategy.BODYWEIGHT_REP_PR -> {
                    if (allHitTarget && rirReady) {
                        if (exercise.isBodyweight && minCompletedReps >= repMax + 2 && progression.autoApplyBodyweightExternalLoad) {
                            candidateWeight = quantizeWeightKg(
                                rawWeightKg = baseWeight + stepKg,
                                stepKg = stepKg,
                                requiredEquipment = exercise.requiredEquipment,
                                equipmentList = snapshot.equipmentList,
                                allowZero = true,
                            )
                            candidateReps = repMin
                            action = ProgressionActionType.INCREASE_ADDED_WEIGHT
                            reasonRu = "Прошлый раз $historyText. Повышаем доп. вес до +${formatWeight(candidateWeight)} кг × $repMin."
                        } else {
                            candidateReps = min(35, minCompletedReps + progression.repsStep)
                            action = ProgressionActionType.INCREASE_REPS
                            reasonRu = "Прошлый раз $historyText. Новая цель: $candidateReps повт."
                        }
                    } else {
                        reasonRu = "Прошлый раз $historyText. Повтори и добей $targetForComparison во всех подходах."
                    }
                }
            }
        }

        if (isUnilateral && !reasonRu.contains("сторон")) {
            reasonRu = "$reasonRu (на каждую сторону)"
        }

        // 6. Safety Guard gate on weight increases
        var safetyBlocked = false
        if (candidateWeight > baseWeight && candidateWeight > 0.0) {
            val safetyCheck = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                exercise = ExerciseSafetyCandidate(
                    exerciseId = exercise.exerciseId,
                    name = exercise.name,
                    targetMuscle = exercise.targetMuscle.rawKey,
                    secondaryMuscles = exercise.secondaryMuscles,
                    requiredEquipment = exercise.requiredEquipment?.rawKey,
                    isBodyweight = exercise.isBodyweight,
                    targetWeight = candidateWeight,
                ),
                proposedWeightKg = candidateWeight,
                currentSetWeightKg = baseWeight,
                data = SafetyStorageSnapshot(
                    profile = snapshot.profile,
                    userParameters = snapshot.userParameters,
                    checkins = snapshot.checkins,
                    sessions = snapshot.sessions,
                    activeDraft = snapshot.activeDraft,
                    customExercises = snapshot.customExercises,
                ),
                now = now,
            )
            if (!safetyCheck.allowed) {
                safetyBlocked = true
                candidateWeight = baseWeight
                candidateReps = min(repMax + 1, targetForComparison + 1)
                action = ProgressionActionType.SAFETY_HOLD
                val veto = safetyCheck.vetoReasons.firstOrNull() ?: "ограничение безопасности"
                reasonRu = "Вес удержан на ${formatWeight(baseWeight)} кг (Safety Guard: $veto). Добирайте повторения."
            }
        }

        val load = CoreMath.calculateSetLoad(
            isBodyweight = exercise.isBodyweight,
            weightKg = candidateWeight,
            reps = candidateReps,
            userBodyWeightKg = userBodyWeightKg,
        )

        return ExerciseProgressionRecommendation(
            dayId = dayId,
            dayName = dayName,
            exerciseIndex = exerciseIndex,
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            isBodyweight = exercise.isBodyweight,
            isBodyweightOnly = isBodyweightOnly,
            currentWeightKg = exercise.targetWeight,
            recommendedWeightKg = candidateWeight,
            currentReps = exercise.reps,
            recommendedReps = candidateReps,
            currentSets = prescribedSets,
            recommendedSets = candidateSets,
            effectiveTotalLoadKg = load.effectiveWeightKg,
            lastSessionDate = latest.sessionDate,
            lastAvgReps = latest.avgReps,
            lastWorkingWeightKg = latest.workingWeightKg,
            lastAvgRir = latest.avgRir,
            actionType = action,
            rationaleRu = reasonRu,
            safetyBlocked = safetyBlocked,
        )
    }

    private fun countConsecutiveUnderTargetSessions(
        logs: List<HistoricalExerciseSessionLog>,
        referenceWeightKg: Double,
        prescribedSets: Int,
        repMin: Int,
        targetReps: Int,
        targetRirMin: Int,
    ): Int {
        var count = 0
        for (log in logs) {
            // Only compare sessions at comparable or heavier weight
            if (referenceWeightKg > 0.0 && log.workingWeightKg + 0.5 < referenceWeightKg) break
            val missedVolumeOrReps = log.setReps.size < prescribedSets ||
                log.setReps.any { it < repMin } ||
                (log.setReps.any { it < targetReps } && log.avgRir != null && log.avgRir < targetRirMin) ||
                (log.setReps.any { it < targetReps } && targetReps > repMin)
            if (missedVolumeOrReps) {
                count += 1
            } else {
                break
            }
        }
        return count
    }

    fun formatLastResultSummary(
        log: HistoricalExerciseSessionLog,
        isBodyweightOnly: Boolean,
        isTimed: Boolean,
    ): String {
        val repsJoined = log.setReps.take(6).joinToString(",")
        return when {
            isTimed -> "$repsJoined сек"
            isBodyweightOnly || log.workingWeightKg <= 0.0 -> "$repsJoined повт."
            else -> "${formatWeight(log.workingWeightKg)} кг × $repsJoined"
        }
    }

    private fun formatWeight(value: Double): String {
        val rounded = (value * 100.0).roundToInt() / 100.0
        return when {
            rounded % 1.0 == 0.0 -> rounded.toInt().toString()
            (rounded * 10.0) % 1.0 == 0.0 -> String.format(Locale.US, "%.1f", rounded)
            else -> String.format(Locale.US, "%.2f", rounded)
        }
    }

    private fun normalizeName(raw: String): String =
        raw.trim().lowercase().replace('ё', 'е')
}
