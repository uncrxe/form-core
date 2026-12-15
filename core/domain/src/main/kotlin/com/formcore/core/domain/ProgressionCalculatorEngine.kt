package com.formcore.core.domain

import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SetType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * Детерминированный чистый движок калькулятора прогрессии (Пауэрлифтинг / Бодибилдинг).
 * Не использует системное время, Random и Android API: одинаковые входы всегда дают идентичный план.
 */
object ProgressionCalculatorEngine {

    private val WEIGHT_STEP_GRID = BigDecimal.valueOf(ProgressionCalculatorConfig.Bounds.WEIGHT_STEP_GRANULARITY_KG)

    fun resolveExperienceLevel(raw: String?): ExperienceLevel {
        val normalized = raw.orEmpty().trim().lowercase().replace('ё', 'е')
        return when {
            normalized.contains("нов") || normalized.contains("нач") || normalized.contains("begin") ->
                ExperienceLevel.BEGINNER
            normalized.contains("продвин") || normalized.contains("опыт") || normalized.contains("adv") || normalized.contains("эксп") ->
                ExperienceLevel.ADVANCED
            else -> ExperienceLevel.INTERMEDIATE
        }
    }

    fun buildSeedFromHistory(
        workoutSessions: List<WorkoutSession>,
        userProfile: UserProfile,
        userParameters: UserFitnessParameters,
        settings: AppSettings,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): ProgressionCalculatorSeed {
        val completedOrdered = workoutSessions
            .asSequence()
            .filter { it.status == WorkoutSessionStatus.COMPLETED }
            .sortedWith(
                compareByDescending<WorkoutSession> { it.occurredAtEpochMs ?: it.completedAt ?: 0L }
                    .thenByDescending { it.date },
            )
            .toList()

        var seededExercise: CalculatorExerciseInput? = null
        for (session in completedOrdered) {
            for (ex in session.exercises) {
                if (ex.skipped == true) continue
                val completedWeighted = ex.sets.filter {
                    it.completed && (it.weightKg ?: 0.0) > 0.0 && it.reps > 0
                }
                val workingSets = completedWeighted
                    .filter { it.setType != SetType.WARMUP }
                    .ifEmpty { completedWeighted }
                val bestSet = workingSets.maxByOrNull { it.weightKg ?: 0.0 } ?: continue
                val weightKg = bestSet.weightKg ?: continue
                val catalogMatch = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                    exerciseId = ex.exerciseId,
                    exerciseName = ex.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = ex.targetMuscle.rawKey,
                ).entry
                val isCompound = catalogMatch?.let {
                    it.type.lowercase().contains("баз") ||
                        it.requiredEquipment == EquipmentCategory.BARBELL
                } ?: (ex.requiredEquipment == EquipmentCategory.BARBELL)

                seededExercise = CalculatorExerciseInput(
                    id = catalogMatch?.id ?: ex.exerciseId.ifBlank { ex.id },
                    name = ex.name.ifBlank { catalogMatch?.name.orEmpty() },
                    primaryMuscle = catalogMatch?.primaryMuscle ?: ex.targetMuscle,
                    secondaryMuscles = catalogMatch?.secondaryMuscles
                        ?: ex.secondaryMuscles.mapNotNull(MuscleNormalizer::normalizeMuscleKeyPure),
                    role = CalculatorExerciseRole.PRIMARY,
                    workingWeightKg = weightKg,
                    sets = workingSets.size.coerceIn(1, ProgressionCalculatorConfig.Bounds.MAX_SETS),
                    reps = bestSet.reps.coerceIn(1, ProgressionCalculatorConfig.Bounds.MAX_REPS),
                    isCompound = isCompound,
                )
                break
            }
            if (seededExercise != null) break
        }

        val safeStep = when (val validation = validateAndNormalizeWeightStep(settings.compoundWeightStepKg)) {
            is WeightStepValidation.Valid -> validation.normalizedStepKg
            is WeightStepValidation.Normalized -> validation.normalizedStepKg
            is WeightStepValidation.Invalid -> ProgressionCalculatorConfig.Bounds.DEFAULT_WEIGHT_STEP_KG
        }
        val freq = userParameters.daysPerWeek.coerceIn(
            ProgressionCalculatorConfig.Bounds.MIN_WORKOUTS_PER_WEEK,
            ProgressionCalculatorConfig.Bounds.MAX_WORKOUTS_PER_WEEK,
        )
        val suggested1Rm = seededExercise?.let { ex ->
            estimate1Rm(ex.workingWeightKg, ex.reps).takeIf { it > 0.0 }
        }

        return ProgressionCalculatorSeed(
            exercises = listOfNotNull(seededExercise),
            suggestedCurrent1RmKg = suggested1Rm,
            experienceLevel = resolveExperienceLevel(userProfile.experienceLevel),
            workoutsPerWeek = freq,
            weightStepKg = safeStep,
            hasWorkoutHistory = seededExercise != null,
        )
    }

    /**
     * Явная проверка и нормализация шага веса оборудования:
     * - Отклоняет NaN, Infinity, <= 0, < MIN_WEIGHT_STEP_KG (0.25) и > MAX_WEIGHT_STEP_KG (20.0).
     * - Шаги кратные 0.25 кг принимаются без изменений.
     * - Промежуточные шаги (например, 0.3 или 1.7 кг) нормализуются к ближайшему шагу сетки 0.25 кг
     *   с явным пояснением причины.
     */
    fun validateAndNormalizeWeightStep(stepKg: Double): WeightStepValidation {
        if (!stepKg.isFinite()) {
            return WeightStepValidation.Invalid("Шаг веса должен быть конечным числом.")
        }
        if (stepKg <= 0.0) {
            return WeightStepValidation.Invalid(
                "Шаг веса должен быть больше 0 кг (допустимо от ${formatKg(ProgressionCalculatorConfig.Bounds.MIN_WEIGHT_STEP_KG)} до ${formatKg(ProgressionCalculatorConfig.Bounds.MAX_WEIGHT_STEP_KG)} кг).",
            )
        }
        if (stepKg < ProgressionCalculatorConfig.Bounds.MIN_WEIGHT_STEP_KG) {
            return WeightStepValidation.Invalid(
                "Минимальный допустимый шаг веса — ${formatKg(ProgressionCalculatorConfig.Bounds.MIN_WEIGHT_STEP_KG)} кг (указано ${formatKg(stepKg)} кг).",
            )
        }
        if (stepKg > ProgressionCalculatorConfig.Bounds.MAX_WEIGHT_STEP_KG) {
            return WeightStepValidation.Invalid(
                "Максимальный допустимый шаг веса — ${formatKg(ProgressionCalculatorConfig.Bounds.MAX_WEIGHT_STEP_KG)} кг (указано ${formatKg(stepKg)} кг).",
            )
        }

        val stepDec = BigDecimal.valueOf(stepKg)
        val gridUnits = stepDec.divide(WEIGHT_STEP_GRID, 0, RoundingMode.HALF_UP)
            .max(BigDecimal.ONE)
        val snappedDec = gridUnits.multiply(WEIGHT_STEP_GRID)
            .setScale(2, RoundingMode.HALF_UP)
        val snapped = snappedDec.toDouble().coerceIn(
            ProgressionCalculatorConfig.Bounds.MIN_WEIGHT_STEP_KG,
            ProgressionCalculatorConfig.Bounds.MAX_WEIGHT_STEP_KG,
        )
        val diff = abs(stepDec.subtract(BigDecimal.valueOf(snapped)).toDouble())
        return if (diff < 1e-6) {
            WeightStepValidation.Valid(snapped)
        } else {
            WeightStepValidation.Normalized(
                normalizedStepKg = snapped,
                reason = "Нестандартный шаг веса (${formatKg(stepKg)} кг) нормализован до стандартного шага ${formatKg(snapped)} кг.",
            )
        }
    }

    /** Точное округление веса до шага доступного оборудования без накопления погрешности Double. */
    fun quantize(weightKg: Double, stepKg: Double): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0) return 0.0
        val effectiveStep = when (val validation = validateAndNormalizeWeightStep(stepKg)) {
            is WeightStepValidation.Valid -> validation.normalizedStepKg
            is WeightStepValidation.Normalized -> validation.normalizedStepKg
            is WeightStepValidation.Invalid -> throw IllegalArgumentException(validation.errorMessage)
        }
        val weightDec = BigDecimal.valueOf(weightKg)
        val stepDec = BigDecimal.valueOf(effectiveStep)
        val steps = weightDec.divide(stepDec, 0, RoundingMode.HALF_UP)
        return steps.multiply(stepDec).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    /** Точное прибавление одного шага веса без дрейфа Double. */
    fun addExactStep(weightKg: Double, stepKg: Double): Double {
        if (!weightKg.isFinite() || weightKg < 0.0) return 0.0
        val effectiveStep = when (val validation = validateAndNormalizeWeightStep(stepKg)) {
            is WeightStepValidation.Valid -> validation.normalizedStepKg
            is WeightStepValidation.Normalized -> validation.normalizedStepKg
            is WeightStepValidation.Invalid -> throw IllegalArgumentException(validation.errorMessage)
        }
        val sum = BigDecimal.valueOf(weightKg).add(BigDecimal.valueOf(effectiveStep)).toDouble()
        return quantize(sum, effectiveStep)
    }

    /**
     * Оценка 1ПМ по весу и повторениям.
     * Для 1..10 повторений переиспользует [CoreMath.estimateEpley1RM] (формула Эпли, оценка).
     * Для >10 повторений использует формулу Бжицки (11..15) или сглаженную оценку (>15).
     */
    fun estimate1Rm(weightKg: Double, reps: Int, rpe: Double? = null): Double {
        if (!weightKg.isFinite() || weightKg <= 0.0 || reps < 1) return 0.0
        if (reps == 1 && (rpe == null || rpe >= 9.8)) {
            return round1(weightKg)
        }

        if (rpe != null && rpe in 5.0..10.0) {
            val pct = lookupPercentOf1Rm(reps = reps, rpe = rpe)
            return round1(weightKg / pct)
        }

        val epley = CoreMath.estimateEpley1RM(weightKg, reps)
        if (epley is EpleyEstimateResult.Estimated) {
            return epley.valueKg
        }

        return if (reps <= ProgressionCalculatorConfig.OneRmEstimation.BRZYCKI_MAX_SAFE_REPS) {
            val denom = (ProgressionCalculatorConfig.OneRmEstimation.BRZYCKI_BASE - reps).coerceAtLeast(1.0)
            round1(weightKg * ProgressionCalculatorConfig.OneRmEstimation.BRZYCKI_NUMERATOR / denom)
        } else {
            round1(weightKg * (1.0 + reps * ProgressionCalculatorConfig.OneRmEstimation.HIGH_REP_DAMPING_FACTOR))
        }
    }

    /**
     * Табличная оценка % от 1ПМ (шкала Tuchscherer / Helms) по числу повторений и RPE.
     * Помечена как настраиваемая оценка из [ProgressionCalculatorConfig.RpePercentTable].
     */
    fun lookupPercentOf1Rm(reps: Int, rpe: Double): Double {
        val safeReps = reps.coerceIn(1, ProgressionCalculatorConfig.Bounds.MAX_REPS)
        val safeRpe = rpe.coerceIn(5.0, 10.0)
        val maxPct = ProgressionCalculatorConfig.RpePercentTable.MAX_PERCENT_BY_REPS[safeReps]
            ?: run {
                val base12 = ProgressionCalculatorConfig.RpePercentTable.MAX_PERCENT_BY_REPS[12] ?: 0.695
                (base12 - (safeReps - 12) * ProgressionCalculatorConfig.RpePercentTable.PERCENT_DROP_PER_EXTRA_REP)
            }
        val rir = (10.0 - safeRpe).coerceAtLeast(0.0)
        val adjusted = maxPct - rir * ProgressionCalculatorConfig.RpePercentTable.PERCENT_DROP_PER_RIR
        return adjusted.coerceIn(
            ProgressionCalculatorConfig.RpePercentTable.MIN_INTENSITY_RATIO,
            ProgressionCalculatorConfig.RpePercentTable.MAX_INTENSITY_RATIO,
        )
    }

    /** Обратная оценка RPE по фактической доле 1ПМ и числу повторений. */
    fun estimateRpeFromPercent(reps: Int, intensityRatio: Double): Double {
        val safeReps = reps.coerceIn(1, ProgressionCalculatorConfig.Bounds.MAX_REPS)
        val maxPct = ProgressionCalculatorConfig.RpePercentTable.MAX_PERCENT_BY_REPS[safeReps]
            ?: run {
                val base12 = ProgressionCalculatorConfig.RpePercentTable.MAX_PERCENT_BY_REPS[12] ?: 0.695
                base12 - (safeReps - 12) * ProgressionCalculatorConfig.RpePercentTable.PERCENT_DROP_PER_EXTRA_REP
            }
        val rir = ((maxPct - intensityRatio) / ProgressionCalculatorConfig.RpePercentTable.PERCENT_DROP_PER_RIR)
            .coerceIn(0.0, 5.0)
        val rawRpe = 10.0 - rir
        return (round(rawRpe * 2.0) / 2.0).coerceIn(5.0, 10.0)
    }

    fun evaluate1RmDetails(
        workingWeightKg: Double,
        workingReps: Int,
        explicit1RmKg: Double?,
    ): OneRmEvaluation {
        val estimatedFromWorking = if (workingWeightKg > 0.0 && workingReps >= 1) {
            estimate1Rm(workingWeightKg, workingReps)
        } else {
            null
        }
        val hasExplicit = explicit1RmKg != null && explicit1RmKg.isFinite() && explicit1RmKg > 0.0
        val effective1Rm = if (hasExplicit) {
            round1(explicit1RmKg!!)
        } else {
            estimatedFromWorking ?: round1(workingWeightKg.coerceAtLeast(20.0))
        }
        val formulaName = when {
            hasExplicit -> "Указан пользователем"
            workingReps <= ProgressionCalculatorConfig.OneRmEstimation.MAX_RELIABLE_REPS_FOR_1RM ->
                "Формула Эпли (оценка)"
            else -> "Формула Бжицки / демпфер (оценка)"
        }
        val impliedIntensity = if (effective1Rm > 0.0 && workingWeightKg > 0.0) {
            round1((workingWeightKg / effective1Rm) * 100.0)
        } else {
            null
        }
        val note = if (hasExplicit) {
            "Базовый 1ПМ: ${formatKg(effective1Rm)} кг (указан вручную)."
        } else {
            "Расчётный 1ПМ: ~${formatKg(effective1Rm)} кг ($formulaName по ${formatKg(workingWeightKg)} кг × $workingReps повт.)."
        }
        return OneRmEvaluation(
            effective1RmKg = effective1Rm,
            isEstimated = !hasExplicit,
            formulaName = formulaName,
            estimatedFromWorkingWeightKg = estimatedFromWorking,
            impliedWorkingIntensityPercent = impliedIntensity,
            note = note,
        )
    }

    fun validateInputs(
        input: CalculatorInput,
        oneRmEval: OneRmEvaluation?,
    ): List<String> {
        val warnings = mutableListOf<String>()

        if (input.durationWeeks !in ProgressionCalculatorConfig.Bounds.MIN_DURATION_WEEKS..ProgressionCalculatorConfig.Bounds.MAX_DURATION_WEEKS) {
            warnings += "Срок цикла должен быть в диапазоне " +
                "${ProgressionCalculatorConfig.Bounds.MIN_DURATION_WEEKS}–${ProgressionCalculatorConfig.Bounds.MAX_DURATION_WEEKS} недель."
        }
        if (input.workoutsPerWeek !in ProgressionCalculatorConfig.Bounds.MIN_WORKOUTS_PER_WEEK..ProgressionCalculatorConfig.Bounds.MAX_WORKOUTS_PER_WEEK) {
            warnings += "Частота тренировок должна быть в диапазоне " +
                "${ProgressionCalculatorConfig.Bounds.MIN_WORKOUTS_PER_WEEK}–${ProgressionCalculatorConfig.Bounds.MAX_WORKOUTS_PER_WEEK} в неделю."
        }
        when (val stepValidation = validateAndNormalizeWeightStep(input.weightStepKg)) {
            is WeightStepValidation.Valid -> Unit
            is WeightStepValidation.Normalized -> warnings += stepValidation.reason
            is WeightStepValidation.Invalid -> warnings += stepValidation.errorMessage
        }
        if (input.workingWeightKg <= 0.0 || !input.workingWeightKg.isFinite()) {
            warnings += "Рабочий вес должен быть больше 0 кг."
        }

        if (input.mode == CalculatorMode.POWERLIFTING && oneRmEval != null && input.workingWeightKg > 0.0 && input.workingReps >= 1) {
            val effective1Rm = oneRmEval.effective1RmKg
            val estFromWork = oneRmEval.estimatedFromWorkingWeightKg
            val workingRatio = if (effective1Rm > 0.0) input.workingWeightKg / effective1Rm else 0.0
            val expectedRpe10 = lookupPercentOf1Rm(input.workingReps, 10.0)
            val expectedRpe6 = lookupPercentOf1Rm(input.workingReps, 6.0)

            if (!oneRmEval.isEstimated && effective1Rm > 0.0 && estFromWork != null) {
                val relDiff = abs(effective1Rm - estFromWork) / effective1Rm
                if (workingRatio < expectedRpe6 - ProgressionCalculatorConfig.ValidationThresholds.MIN_EXPECTED_WORKING_RATIO_TOLERANCE &&
                    relDiff > ProgressionCalculatorConfig.ValidationThresholds.ONE_RM_DISCREPANCY_WARNING_RATIO
                ) {
                    warnings += "Несоответствие рабочего веса и 1ПМ: ${formatKg(input.workingWeightKg)} кг × ${input.workingReps} " +
                        "соответствует ~${(workingRatio * 100.0).roundToInt()}% от 1ПМ ${formatKg(effective1Rm)} кг " +
                        "(оценка 1ПМ по весу ≈ ${formatKg(estFromWork)} кг). Для ${input.workingReps} повт. рабочий диапазон обычно " +
                        "${(expectedRpe6 * 100).roundToInt()}–${(expectedRpe10 * 100).roundToInt()}%. Проверьте актуальность 1ПМ или веса."
                } else if (workingRatio > expectedRpe10 + ProgressionCalculatorConfig.ValidationThresholds.MAX_EXPECTED_WORKING_RATIO_EXCESS) {
                    warnings += "Несоответствие рабочего веса и 1ПМ: ${formatKg(input.workingWeightKg)} кг × ${input.workingReps} " +
                        "(${(workingRatio * 100).roundToInt()}% от указанных ${formatKg(effective1Rm)} кг) физически выше предела для 1ПМ; " +
                        "реальный 1ПМ ближе к ~${formatKg(estFromWork)} кг."
                }
            }

            if (oneRmEval.isEstimated && input.workingReps > ProgressionCalculatorConfig.ValidationThresholds.HIGH_REPS_1RM_UNCERTAINTY_THRESHOLD) {
                warnings += "1ПМ оценён по подходу на ${input.workingReps} повторений (>10 повт.): погрешность формул 1ПМ на высоком повторе повышена."
            }

            if (input.targetGoalWeightKg <= effective1Rm) {
                warnings += "Целевой вес (${formatKg(input.targetGoalWeightKg)} кг) не превышает текущий 1ПМ (${formatKg(effective1Rm)} кг): план построен на удержание и реализацию текущей силы."
            }
        } else if (input.mode == CalculatorMode.BODYBUILDING) {
            if (input.targetGoalWeightKg <= input.workingWeightKg) {
                warnings += "Целевой рабочий вес (${formatKg(input.targetGoalWeightKg)} кг) не выше текущего (${formatKg(input.workingWeightKg)} кг): прогрессия сфокусирована на объёме и повторениях."
            }
        }

        // Проверка объёма добавленных подсобных / дополнительных упражнений
        val accessories = input.extraExercises.filter { it.role == CalculatorExerciseRole.ACCESSORY }
        accessories.forEach { acc ->
            val singleSessionReps = acc.sets * acc.reps
            if (input.mode == CalculatorMode.POWERLIFTING &&
                singleSessionReps > ProgressionCalculatorConfig.ValidationThresholds.HIGH_ACCESSORY_REPS_VOLUME_THRESHOLD
            ) {
                warnings += "Большой объём подсобки «${acc.name}» (${acc.sets}×${acc.reps} = $singleSessionReps повт.): " +
                    "в тяжёлые и подводящие недели число подходов будет ограничено для защиты восстановления."
            }
        }

        val totalWeeklyPrimarySets = input.workingSets * input.workoutsPerWeek.coerceIn(
            ProgressionCalculatorConfig.Bounds.MIN_WORKOUTS_PER_WEEK,
            ProgressionCalculatorConfig.Bounds.MAX_WORKOUTS_PER_WEEK,
        )
        if (totalWeeklyPrimarySets > ProgressionCalculatorConfig.ValidationThresholds.HIGH_WEEKLY_SETS_THRESHOLD) {
            warnings += "Высокая недельная нагрузка основного упражнения ($totalWeeklyPrimarySets подх./нед.): возможен риск недовосстановления."
        }

        return warnings.distinct()
    }

    /**
     * Подбирает до [ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_EXERCISES] подсобных упражнений
     * из реального каталога [UnifiedExerciseCatalog] под основное движение (без выдуманных упражнений).
     */
    fun suggestAccessoryExercises(
        primaryName: String,
        primaryMuscle: MuscleGroup,
        workingWeightKg: Double,
        stepKg: Double,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<CalculatorExerciseInput> {
        val catalog = UnifiedExerciseCatalog.getUnifiedCatalog(customExercises)
        val normName = primaryName.trim().lowercase().replace('ё', 'е')
        val isBenchPattern = normName.contains("жим") || primaryMuscle in setOf(MuscleGroup.CHEST, MuscleGroup.CHEST_MID, MuscleGroup.CHEST_UPPER, MuscleGroup.CHEST_LOWER)
        val isSquatPattern = normName.contains("присед") || primaryMuscle in setOf(MuscleGroup.QUADS, MuscleGroup.QUADS_RECTUS, MuscleGroup.QUADS_LATERALIS, MuscleGroup.QUADS_MEDIALIS)
        val isDeadliftPattern = normName.contains("становая") || normName.contains("тяга") || primaryMuscle in setOf(MuscleGroup.LOWERBACK, MuscleGroup.HAMSTRINGS, MuscleGroup.LATS)

        val targetIds = when {
            isBenchPattern -> listOf("dumbbell_bench_press_flat", "french_press_seated", "barbell_row_bent_over")
            isSquatPattern -> listOf("romanian_deadlift_barbell", "leg_press_machine", "plank_classic")
            isDeadliftPattern -> listOf("romanian_deadlift_barbell", "lat_pulldown_wide", "hyperextension_classic")
            else -> listOf("dumbbell_bench_press_flat", "lat_pulldown_wide")
        }

        val picked = targetIds.mapNotNull { id ->
            catalog.firstOrNull { it.id == id && !it.name.equals(primaryName, ignoreCase = true) }
        }.ifEmpty {
            catalog.filter {
                !it.name.equals(primaryName, ignoreCase = true) &&
                    (it.primaryMuscle == primaryMuscle || primaryMuscle in it.secondaryMuscles)
            }.take(2)
        }.take(ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_EXERCISES)

        val resolvedStep = validateAndNormalizeWeightStep(stepKg).normalizedStepKg
            ?: ProgressionCalculatorConfig.Bounds.DEFAULT_WEIGHT_STEP_KG

        return picked.map { entry ->
            val estWeight = if (entry.isBodyweight && entry.requiredEquipment == EquipmentCategory.BODYWEIGHT) {
                0.0
            } else {
                val ratio = if (entry.type.lowercase().contains("изол")) 0.25 else 0.45
                val raw = if (workingWeightKg.isFinite() && workingWeightKg > 0.0) workingWeightKg * ratio else entry.defaultWeight
                quantize(raw.coerceAtLeast(resolvedStep), resolvedStep)
            }
            CalculatorExerciseInput(
                id = entry.id,
                name = entry.name,
                primaryMuscle = entry.primaryMuscle,
                secondaryMuscles = entry.secondaryMuscles,
                role = CalculatorExerciseRole.ACCESSORY,
                workingWeightKg = estWeight,
                sets = 3,
                reps = entry.defaultReps.coerceIn(8, 12),
                repRangeMin = 8,
                repRangeMax = 12,
                isCompound = !entry.type.lowercase().contains("изол"),
            )
        }
    }

    /** Возвращает список критических ошибок входных данных, при наличии которых расчёт невозможен. */
    fun validateErrors(input: CalculatorInput): List<String> = buildList {
        if (input.exerciseName.isBlank()) {
            add("Выберите основное упражнение.")
        }
        if (!input.workingWeightKg.isFinite() || input.workingWeightKg <= 0.0) {
            add("Укажите рабочий вес больше 0 кг.")
        }
        if (input.workingSets !in ProgressionCalculatorConfig.Bounds.MIN_SETS..ProgressionCalculatorConfig.Bounds.MAX_SETS) {
            add("Количество подходов должно быть от ${ProgressionCalculatorConfig.Bounds.MIN_SETS} до ${ProgressionCalculatorConfig.Bounds.MAX_SETS}.")
        }
        if (input.workingReps !in ProgressionCalculatorConfig.Bounds.MIN_REPS..ProgressionCalculatorConfig.Bounds.MAX_REPS) {
            add("Количество повторений должно быть от ${ProgressionCalculatorConfig.Bounds.MIN_REPS} до ${ProgressionCalculatorConfig.Bounds.MAX_REPS}.")
        }
        input.current1RmKg?.let { oneRm ->
            if (!oneRm.isFinite() || oneRm <= 0.0) {
                add("Текущий 1ПМ должен быть положительным конечным числом.")
            }
        }
        if (!input.targetGoalWeightKg.isFinite() || input.targetGoalWeightKg <= 0.0) {
            add("Укажите целевой вес больше 0 кг.")
        }
        if (input.durationWeeks !in ProgressionCalculatorConfig.Bounds.MIN_DURATION_WEEKS..ProgressionCalculatorConfig.Bounds.MAX_DURATION_WEEKS) {
            add("Срок цикла должен быть от ${ProgressionCalculatorConfig.Bounds.MIN_DURATION_WEEKS} до ${ProgressionCalculatorConfig.Bounds.MAX_DURATION_WEEKS} недель.")
        }
        if (input.workoutsPerWeek !in ProgressionCalculatorConfig.Bounds.MIN_WORKOUTS_PER_WEEK..ProgressionCalculatorConfig.Bounds.MAX_WORKOUTS_PER_WEEK) {
            add("Частота тренировок должна быть от ${ProgressionCalculatorConfig.Bounds.MIN_WORKOUTS_PER_WEEK} до ${ProgressionCalculatorConfig.Bounds.MAX_WORKOUTS_PER_WEEK} в неделю.")
        }
        val stepValidation = validateAndNormalizeWeightStep(input.weightStepKg)
        if (stepValidation is WeightStepValidation.Invalid) {
            add(stepValidation.errorMessage)
        }
        input.extraExercises.forEach { ex ->
            if (!ex.workingWeightKg.isFinite() || ex.workingWeightKg < 0.0) {
                add("Вес упражнения «${ex.name}» должен быть неотрицательным конечным числом.")
            }
        }
    }

    fun calculateResult(input: CalculatorInput): Result<ProgressionCalculatorResult> {
        val errors = validateErrors(input)
        if (errors.isNotEmpty()) {
            return Result.failure(IllegalArgumentException(errors.first()))
        }
        val stepCheck = validateAndNormalizeWeightStep(input.weightStepKg)
        val normalizedStep = stepCheck.normalizedStepKg
            ?: return Result.failure(IllegalArgumentException("Некорректный шаг веса."))
        val stepWarning = (stepCheck as? WeightStepValidation.Normalized)?.reason

        val normalizedInput = input.copy(
            weightStepKg = normalizedStep,
        )

        val result = when (normalizedInput.mode) {
            CalculatorMode.POWERLIFTING -> calculatePowerlifting(normalizedInput, extraStepWarning = stepWarning)
            CalculatorMode.BODYBUILDING -> calculateBodybuilding(normalizedInput, extraStepWarning = stepWarning)
        }
        return Result.success(result)
    }

    fun calculate(input: CalculatorInput): ProgressionCalculatorResult =
        calculateResult(input).getOrThrow()

    private fun calculatePowerlifting(
        input: CalculatorInput,
        extraStepWarning: String? = null,
    ): ProgressionCalculatorResult {
        val oneRmEval = evaluate1RmDetails(
            workingWeightKg = input.workingWeightKg,
            workingReps = input.workingReps,
            explicit1RmKg = input.current1RmKg,
        )
        val warnings = (listOfNotNull(extraStepWarning) + validateInputs(input, oneRmEval)).distinct()

        val resolvedPeriodization = when (input.periodizationType) {
            PeriodizationType.LINEAR -> PeriodizationType.LINEAR
            PeriodizationType.UNDULATING -> PeriodizationType.UNDULATING
            PeriodizationType.AUTO, PeriodizationType.DOUBLE_PROGRESSION -> {
                if (input.experienceLevel != ExperienceLevel.BEGINNER ||
                    input.durationWeeks >= ProgressionCalculatorConfig.PowerliftingRates.AUTO_UNDULATING_MIN_WEEKS
                ) {
                    PeriodizationType.UNDULATING
                } else {
                    PeriodizationType.LINEAR
                }
            }
        }

        val baseline1Rm = oneRmEval.effective1RmKg
        val feasibility = assessPowerliftingFeasibility(
            baseline1RmKg = baseline1Rm,
            requestedGoalKg = input.targetGoalWeightKg,
            durationWeeks = input.durationWeeks,
            experienceLevel = input.experienceLevel,
            workoutsPerWeek = input.workoutsPerWeek,
            weightStepKg = input.weightStepKg,
        )

        // Строим подсобные упражнения (ручные + авто-подбор, если разрешён и не хватает подсобки)
        val explicitExtras = input.extraExercises
        val accessories = if (explicitExtras.any { it.role == CalculatorExerciseRole.ACCESSORY }) {
            explicitExtras.filter { it.role == CalculatorExerciseRole.ACCESSORY }
                .take(ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_EXERCISES)
        } else if (input.includeAutoAccessories) {
            suggestAccessoryExercises(
                primaryName = input.exerciseName,
                primaryMuscle = input.primaryMuscle,
                workingWeightKg = input.workingWeightKg,
                stepKg = input.weightStepKg,
            )
        } else {
            emptyList()
        }
        val extraPrimaries = explicitExtras.filter { it.role == CalculatorExerciseRole.PRIMARY }

        val deloadEvery = when (input.experienceLevel) {
            ExperienceLevel.BEGINNER -> ProgressionCalculatorConfig.PowerliftingPeriodization.DELOAD_EVERY_BEGINNER
            ExperienceLevel.INTERMEDIATE -> ProgressionCalculatorConfig.PowerliftingPeriodization.DELOAD_EVERY_INTERMEDIATE
            ExperienceLevel.ADVANCED -> ProgressionCalculatorConfig.PowerliftingPeriodization.DELOAD_EVERY_ADVANCED
        }
        val gainExponent = when (input.experienceLevel) {
            ExperienceLevel.BEGINNER -> ProgressionCalculatorConfig.PowerliftingPeriodization.GAIN_CURVE_EXPONENT_BEGINNER
            ExperienceLevel.INTERMEDIATE -> ProgressionCalculatorConfig.PowerliftingPeriodization.GAIN_CURVE_EXPONENT_INTERMEDIATE
            ExperienceLevel.ADVANCED -> ProgressionCalculatorConfig.PowerliftingPeriodization.GAIN_CURVE_EXPONENT_ADVANCED
        }

        // Определяем реальную цель тренда на конец цикла (не выше разумного потолка при нереальной цели)
        val effectivePeak1Rm = when (feasibility.status) {
            FeasibilityStatus.REALISTIC -> max(baseline1Rm, input.targetGoalWeightKg)
            FeasibilityStatus.AMBITIOUS -> max(baseline1Rm, input.targetGoalWeightKg)
            FeasibilityStatus.UNLIKELY -> feasibility.achievableEstimateKg
        }
        val totalPlannedDelta = (effectivePeak1Rm - baseline1Rm).coerceAtLeast(0.0)

        val hasFullTaper = input.durationWeeks >= ProgressionCalculatorConfig.PowerliftingPeriodization.MIN_WEEKS_FOR_FULL_TAPER
        val taperStartWeek = if (hasFullTaper) input.durationWeeks - 1 else input.durationWeeks
        var nonDeloadWaveIdx = 0

        val rows = (1..input.durationWeeks).map { week ->
            val progressLinear = if (input.durationWeeks > 1) {
                (week - 1).toDouble() / (input.durationWeeks - 1).toDouble()
            } else {
                1.0
            }
            // Неравномерная кривая прироста (степенная зависимость от стажа и срока)
            val nonlinearProgress = progressLinear.pow(gainExponent)
            val currentProjected1Rm = baseline1Rm + totalPlannedDelta * nonlinearProgress

            val isFinalCheckpoint = week == input.durationWeeks
            val isPrePeakTaper = hasFullTaper && week == taperStartWeek
            val isDeload = !isFinalCheckpoint &&
                !isPrePeakTaper &&
                (week < input.durationWeeks - 1) &&
                (week % deloadEvery == 0)

            val isMidCheckpoint = !isFinalCheckpoint && !isDeload && !isPrePeakTaper &&
                input.durationWeeks >= 10 && week == (input.durationWeeks / 2)

            val phaseTitle: String
            val intensityRatio: Double
            val sets: Int
            val reps: Int
            val rpe: Double
            val rationale: String
            val accessorySetsCap: Int

            when {
                isFinalCheckpoint -> {
                    phaseTitle = "Неделя $week • Проходка (Контрольная точка)"
                    intensityRatio = 1.00
                    sets = 1
                    reps = 1
                    rpe = ProgressionCalculatorConfig.PowerliftingPeriodization.CHECKPOINT_TEST_RPE
                    accessorySetsCap = 0
                    val peakTarget = quantize(effectivePeak1Rm, input.weightStepKg)
                    rationale = "Контрольная проверка пика силы 1×1 (~${formatKg(peakTarget)} кг) после подводки; подсобка убрана."
                }
                isPrePeakTaper -> {
                    phaseTitle = "Неделя $week • Подводка (Taper)"
                    intensityRatio = ProgressionCalculatorConfig.PowerliftingPeriodization.TAPER_PRE_PEAK_INTENSITY_RATIO
                    sets = max(2, input.workingSets - 2)
                    reps = 2
                    rpe = estimateRpeFromPercent(reps, intensityRatio)
                    accessorySetsCap = ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_TAPER
                    rationale = "Снижение объёма при высокой интенсивности (${(intensityRatio * 100).roundToInt()}%) для сброса утомления ЦНС перед проходкой."
                }
                isDeload -> {
                    phaseTitle = "Неделя $week • Разгрузка (Deload)"
                    intensityRatio = ProgressionCalculatorConfig.PowerliftingPeriodization.DELOAD_INTENSITY_FACTOR * 0.85
                    sets = max(2, (input.workingSets * ProgressionCalculatorConfig.PowerliftingPeriodization.DELOAD_VOLUME_FACTOR).roundToInt())
                    reps = input.workingReps.coerceIn(3, 5)
                    rpe = ProgressionCalculatorConfig.PowerliftingPeriodization.DELOAD_RPE
                    accessorySetsCap = ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_DELOAD
                    rationale = "Плановая разгрузка каждые $deloadEvery нед.: объём снижен до $sets подх., вес облегчён для суперкомпенсации."
                }
                resolvedPeriodization == PeriodizationType.LINEAR -> {
                    val startI = ProgressionCalculatorConfig.PowerliftingPeriodization.LINEAR_START_INTENSITY
                    val endI = ProgressionCalculatorConfig.PowerliftingPeriodization.LINEAR_END_INTENSITY
                    intensityRatio = (startI + (endI - startI) * nonlinearProgress).coerceIn(0.68, 0.95)
                    reps = when {
                        progressLinear < 0.35 -> 6
                        progressLinear < 0.65 -> 4
                        progressLinear < 0.85 -> 3
                        else -> 2
                    }
                    sets = when {
                        progressLinear < 0.40 -> input.workingSets.coerceIn(4, 5)
                        progressLinear < 0.75 -> input.workingSets.coerceIn(3, 4)
                        else -> max(3, input.workingSets - 1)
                    }
                    rpe = estimateRpeFromPercent(reps, intensityRatio)
                    val phaseLabel = when {
                        isMidCheckpoint -> "Контрольная неделя"
                        progressLinear < 0.40 -> "Накопление"
                        progressLinear < 0.75 -> "Интенсификация"
                        else -> "Реализация"
                    }
                    accessorySetsCap = if (progressLinear < 0.50) {
                        ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_ACCUMULATION
                    } else {
                        ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_INTENSIFICATION
                    }
                    phaseTitle = "Неделя $week • Линейная ($phaseLabel)"
                    rationale = "Неравномерная линейная прогрессия (экспонента ${gainExponent}): " +
                        "${(intensityRatio * 100).roundToInt()}% от расч. 1ПМ (~${formatKg(currentProjected1Rm)} кг), RPE ${formatRpe(rpe)}."
                }
                else -> {
                    // Волновая периодизация (DUP-цикл по неделям: Средняя -> Тяжёлая -> Лёгкая/Скорость)
                    val waveSlot = nonDeloadWaveIdx % 3
                    nonDeloadWaveIdx += 1
                    val baseTrend = 0.78 + 0.11 * nonlinearProgress
                    val waveOffset: Double
                    val waveName: String
                    when (waveSlot) {
                        0 -> {
                            waveOffset = ProgressionCalculatorConfig.PowerliftingPeriodization.WAVE_MEDIUM_INTENSITY_OFFSET
                            waveName = "Средняя (База)"
                            reps = 5
                            sets = input.workingSets.coerceIn(3, 5)
                        }
                        1 -> {
                            waveOffset = ProgressionCalculatorConfig.PowerliftingPeriodization.WAVE_HEAVY_INTENSITY_OFFSET
                            waveName = "Тяжёлая (Сила)"
                            reps = if (progressLinear > 0.6) 2 else 3
                            sets = max(3, input.workingSets - 1)
                        }
                        else -> {
                            waveOffset = ProgressionCalculatorConfig.PowerliftingPeriodization.WAVE_LIGHT_INTENSITY_OFFSET
                            waveName = "Лёгкая (Скорость)"
                            reps = 5
                            sets = max(3, input.workingSets - 1)
                        }
                    }
                    intensityRatio = (baseTrend + waveOffset).coerceIn(0.68, 0.94)
                    rpe = estimateRpeFromPercent(reps, intensityRatio)
                    accessorySetsCap = when {
                        waveSlot == 1 || progressLinear > 0.7 -> ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_INTENSIFICATION
                        else -> ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_ACCUMULATION
                    }
                    val cpSuffix = if (isMidCheckpoint) " • Контроль" else ""
                    phaseTitle = "Неделя $week • Волновая: $waveName$cpSuffix"
                    rationale = "Волна интенсивности ${(intensityRatio * 100).roundToInt()}% от 1ПМ (~${formatKg(currentProjected1Rm)} кг), " +
                        "RPE ${formatRpe(rpe)} / RIR ${max(0, (10.0 - rpe).roundToInt())}, подсобка ограничена до $accessorySetsCap подх."
                }
            }

            val rawTargetWeight = if (isFinalCheckpoint) effectivePeak1Rm else currentProjected1Rm * intensityRatio
            val quantizedWeight = quantize(rawTargetWeight, input.weightStepKg)
            val targetRir = max(0, (10.0 - rpe).roundToInt())

            val weekPrescriptions = mutableListOf<WeeklyExercisePrescription>()
            weekPrescriptions += WeeklyExercisePrescription(
                exerciseName = input.exerciseName,
                role = CalculatorExerciseRole.PRIMARY,
                targetWeightKg = quantizedWeight,
                sets = sets,
                reps = reps,
                intensityPercentOf1Rm = round1(intensityRatio * 100.0),
                targetRpe = rpe,
                targetRir = targetRir,
            )

            extraPrimaries.forEach { ex ->
                val exBase1Rm = ex.explicit1RmKg?.takeIf { it > 0.0 } ?: estimate1Rm(ex.workingWeightKg, ex.reps)
                val exTargetW = quantize(exBase1Rm * (1.0 + (totalPlannedDelta / max(1.0, baseline1Rm)) * nonlinearProgress) * intensityRatio, input.weightStepKg)
                weekPrescriptions += WeeklyExercisePrescription(
                    exerciseName = ex.name,
                    role = CalculatorExerciseRole.PRIMARY,
                    targetWeightKg = exTargetW,
                    sets = sets,
                    reps = reps,
                    intensityPercentOf1Rm = round1(intensityRatio * 100.0),
                    targetRpe = rpe,
                    targetRir = targetRir,
                )
            }

            if (accessorySetsCap > 0) {
                accessories.forEach { acc ->
                    val accSets = min(acc.sets, accessorySetsCap).coerceAtLeast(1)
                    val accWeight = if (acc.workingWeightKg <= 0.0) {
                        0.0
                    } else if (isDeload) {
                        quantize(acc.workingWeightKg * ProgressionCalculatorConfig.PowerliftingPeriodization.ACCESSORY_DELOAD_WEIGHT_FACTOR, input.weightStepKg)
                    } else {
                        if (progressLinear >= 0.5 && acc.workingWeightKg > 0.0) {
                            addExactStep(acc.workingWeightKg, input.weightStepKg)
                        } else {
                            quantize(acc.workingWeightKg, input.weightStepKg)
                        }
                    }
                    weekPrescriptions += WeeklyExercisePrescription(
                        exerciseName = acc.name,
                        role = CalculatorExerciseRole.ACCESSORY,
                        targetWeightKg = accWeight,
                        sets = accSets,
                        reps = acc.reps,
                        targetRpe = if (isDeload) 6.0 else ProgressionCalculatorConfig.PowerliftingPeriodization.ACCESSORY_BASE_RPE,
                        targetRir = if (isDeload) 4 else 2,
                        volumeNote = if (accSets < acc.sets) "Ограничено с ${acc.sets} до $accSets подх. для восстановления" else null,
                    )
                }
            }

            WeeklyPlanRow(
                weekNumber = week,
                phaseTitle = phaseTitle,
                targetWeightKg = quantizedWeight,
                sets = sets,
                reps = reps,
                intensityPercentOf1Rm = round1(intensityRatio * 100.0),
                targetRpe = rpe,
                targetRir = targetRir,
                isDeload = isDeload,
                isCheckpoint = isFinalCheckpoint || isMidCheckpoint,
                rationale = rationale,
                exercisePrescriptions = weekPrescriptions,
            )
        }

        val keyDecisions = buildList {
            add("Схема: ${resolvedPeriodization.labelRu} (${input.durationWeeks} нед., ${input.workoutsPerWeek} трен./нед., стаж: ${input.experienceLevel.labelRu}).")
            add(oneRmEval.note)
            add("Разгрузка запланирована каждые $deloadEvery нед. (${if (hasFullTaper) "подводка на нед. $taperStartWeek, проходка на нед. ${input.durationWeeks}" else "выход на пик на нед. ${input.durationWeeks}"}).")
            if (accessories.isNotEmpty()) {
                add("Подсобные упражнения (${accessories.joinToString { it.name }}): объём ограничен по фазам (до ${ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_ACCUMULATION}→${ProgressionCalculatorConfig.PowerliftingPeriodization.MAX_ACCESSORY_SETS_TAPER} подх.), чтобы не перегружать ЦНС.")
            }
        }

        val plainText = buildPlainTextSummary(
            mode = CalculatorMode.POWERLIFTING,
            goalExerciseName = input.exerciseName,
            oneRmEvaluation = oneRmEval,
            feasibility = feasibility,
            warnings = warnings,
            keyDecisions = keyDecisions,
            rows = rows,
        )

        return ProgressionCalculatorResult(
            mode = CalculatorMode.POWERLIFTING,
            resolvedPeriodization = resolvedPeriodization,
            goalExerciseName = input.exerciseName,
            oneRmEvaluation = oneRmEval,
            feasibility = feasibility,
            warnings = warnings,
            keyDecisions = keyDecisions,
            weeklyPlan = rows,
            summaryPlainText = plainText,
        )
    }

    private fun assessPowerliftingFeasibility(
        baseline1RmKg: Double,
        requestedGoalKg: Double,
        durationWeeks: Int,
        experienceLevel: ExperienceLevel,
        workoutsPerWeek: Int,
        weightStepKg: Double,
    ): FeasibilityAssessment {
        val monthlyRate = when (experienceLevel) {
            ExperienceLevel.BEGINNER -> ProgressionCalculatorConfig.PowerliftingRates.BEGINNER_MONTHLY_GAIN_RATE
            ExperienceLevel.INTERMEDIATE -> ProgressionCalculatorConfig.PowerliftingRates.INTERMEDIATE_MONTHLY_GAIN_RATE
            ExperienceLevel.ADVANCED -> ProgressionCalculatorConfig.PowerliftingRates.ADVANCED_MONTHLY_GAIN_RATE
        }
        val freqMult = ProgressionCalculatorConfig.PowerliftingRates.FREQUENCY_MULTIPLIER[workoutsPerWeek] ?: 1.0
        val pivot = ProgressionCalculatorConfig.PowerliftingRates.DIMINISHING_RETURNS_WEEK_PIVOT
        val effectiveWeeks = if (durationWeeks <= pivot) {
            durationWeeks.toDouble()
        } else {
            pivot + (durationWeeks - pivot) * ProgressionCalculatorConfig.PowerliftingRates.DIMINISHING_RETURNS_TAIL_FACTOR
        }
        val expectedGainRatio = monthlyRate * freqMult * (effectiveWeeks / 4.0)
        val expectedGainKg = baseline1RmKg * expectedGainRatio
        val achievableEstimateKg = quantize(baseline1RmKg + expectedGainKg, weightStepKg).coerceAtLeast(baseline1RmKg)

        val requestedDelta = (requestedGoalKg - baseline1RmKg).coerceAtLeast(0.0)
        val requiredWeeklyGain = requestedDelta / durationWeeks.toDouble()
        val expectedWeeklyGain = expectedGainKg / durationWeeks.toDouble()

        val status = when {
            requestedDelta <= 0.0 -> FeasibilityStatus.REALISTIC
            expectedGainKg <= 0.0 -> FeasibilityStatus.UNLIKELY
            requestedDelta / expectedGainKg <= ProgressionCalculatorConfig.PowerliftingRates.FEASIBILITY_REALISTIC_MAX_RATIO ->
                FeasibilityStatus.REALISTIC
            requestedDelta / expectedGainKg <= ProgressionCalculatorConfig.PowerliftingRates.FEASIBILITY_AMBITIOUS_MAX_RATIO ->
                FeasibilityStatus.AMBITIOUS
            else -> FeasibilityStatus.UNLIKELY
        }

        val reasoning = when (status) {
            FeasibilityStatus.REALISTIC ->
                "Цель +${formatKg(requestedDelta)} кг за $durationWeeks нед. (~${formatKg(requiredWeeklyGain)} кг/нед.) " +
                    "соответствует расчётному темпу для уровня «${experienceLevel.labelRu}» при $workoutsPerWeek трен./нед. " +
                    "(ориентир ~${formatKg(achievableEstimateKg)} кг)."
            FeasibilityStatus.AMBITIOUS ->
                "Цель +${formatKg(requestedDelta)} кг за $durationWeeks нед. требует темпа ~${formatKg(requiredWeeklyGain)} кг/нед. " +
                    "выше среднего для стажа «${experienceLevel.labelRu}» (расчётный ориентир ~${formatKg(achievableEstimateKg)} кг, +${formatKg(expectedGainKg)} кг). Достижимо при идеальном сне, питании и технике."
            FeasibilityStatus.UNLIKELY ->
                "Цель ${formatKg(requestedGoalKg)} кг (+${formatKg(requestedDelta)} кг от ${formatKg(baseline1RmKg)} кг) за $durationWeeks нед. " +
                    "маловероятна для стажа «${experienceLevel.labelRu}» при $workoutsPerWeek трен./нед. (требуется ${formatKg(requiredWeeklyGain)} кг/нед. vs ожидаемых ${formatKg(expectedWeeklyGain)} кг/нед.). " +
                    "Реалистичный расчётный ориентир на этот срок: ~${formatKg(achievableEstimateKg)} кг."
        }

        return FeasibilityAssessment(
            status = status,
            currentBaselineKg = baseline1RmKg,
            requestedGoalKg = requestedGoalKg,
            achievableEstimateKg = achievableEstimateKg,
            expectedWeeklyGainKg = round2(expectedWeeklyGain),
            requiredWeeklyGainKg = round2(requiredWeeklyGain),
            reasoning = reasoning,
        )
    }

    private fun calculateBodybuilding(
        input: CalculatorInput,
        extraStepWarning: String? = null,
    ): ProgressionCalculatorResult {
        val warnings = (listOfNotNull(extraStepWarning) + validateInputs(input, oneRmEval = null)).distinct()

        val deloadEvery = when (input.experienceLevel) {
            ExperienceLevel.BEGINNER -> ProgressionCalculatorConfig.Bodybuilding.DELOAD_EVERY_BEGINNER
            ExperienceLevel.INTERMEDIATE -> ProgressionCalculatorConfig.Bodybuilding.DELOAD_EVERY_INTERMEDIATE
            ExperienceLevel.ADVANCED -> ProgressionCalculatorConfig.Bodybuilding.DELOAD_EVERY_ADVANCED
        }

        val maxBonusSets = when (input.experienceLevel) {
            ExperienceLevel.BEGINNER -> ProgressionCalculatorConfig.Bodybuilding.MAX_MESOCYCLE_BONUS_SETS_BEGINNER
            ExperienceLevel.INTERMEDIATE -> ProgressionCalculatorConfig.Bodybuilding.MAX_MESOCYCLE_BONUS_SETS_INTERMEDIATE
            ExperienceLevel.ADVANCED -> ProgressionCalculatorConfig.Bodybuilding.MAX_MESOCYCLE_BONUS_SETS_ADVANCED
        }

        val primaryRepMin = input.repRangeMin.coerceIn(4, 20)
        val primaryRepMax = input.repRangeMax.coerceAtLeast(primaryRepMin + 2).coerceAtMost(30)

        val primaryAsInput = CalculatorExerciseInput(
            id = input.primaryExerciseId,
            name = input.exerciseName,
            primaryMuscle = input.primaryMuscle,
            secondaryMuscles = input.secondaryMuscles,
            role = CalculatorExerciseRole.PRIMARY,
            workingWeightKg = quantize(input.workingWeightKg, input.weightStepKg),
            sets = input.workingSets,
            reps = input.workingReps.coerceIn(primaryRepMin, primaryRepMax),
            repRangeMin = primaryRepMin,
            repRangeMax = primaryRepMax,
            isCompound = true,
        )

        val extraList = if (input.extraExercises.isNotEmpty()) {
            input.extraExercises
        } else if (input.includeAutoAccessories) {
            suggestAccessoryExercises(
                primaryName = input.exerciseName,
                primaryMuscle = input.primaryMuscle,
                workingWeightKg = input.workingWeightKg,
                stepKg = input.weightStepKg,
            )
        } else {
            emptyList()
        }

        val allExercises = listOf(primaryAsInput) + extraList

        // Состояния двойной прогрессии для каждого упражнения (мутируются только локально в рамках чистого расчёта)
        data class DoubleProgState(
            var weightKg: Double,
            var reps: Int,
            val repMin: Int,
            val repMax: Int,
            val baseSets: Int,
        )

        val states = allExercises.map { ex ->
            val rMin = ex.repRangeMin.coerceIn(4, 20)
            val rMax = ex.repRangeMax.coerceAtLeast(rMin + 2).coerceAtMost(30)
            DoubleProgState(
                weightKg = quantize(ex.workingWeightKg, input.weightStepKg),
                reps = ex.reps.coerceIn(rMin, rMax),
                repMin = rMin,
                repMax = rMax,
                baseSets = ex.sets.coerceIn(1, 10),
            )
        }

        // Темп шага повторений: зависит от частоты на группу и стажа
        val freqOnGroup = input.muscleGroupFrequencyPerWeek.coerceIn(
            ProgressionCalculatorConfig.Bodybuilding.MIN_GROUP_FREQUENCY,
            ProgressionCalculatorConfig.Bodybuilding.MAX_GROUP_FREQUENCY,
        )
        val repStepIntervalWeeks = when {
            input.experienceLevel == ExperienceLevel.BEGINNER -> 1
            freqOnGroup >= 2 -> 1
            else -> 2
        }

        var workingWeeksInBlock = 0
        var totalWorkingWeeks = 0

        val rows = (1..input.durationWeeks).map { week ->
            val isDeload = (week % deloadEvery == 0) && week < input.durationWeeks
            val isFinalCheckpoint = week == input.durationWeeks

            val targetRir: Int
            val blockBonusSets: Int
            val phaseTitle: String
            val rationale: String

            if (isDeload) {
                targetRir = ProgressionCalculatorConfig.Bodybuilding.DELOAD_RIR
                blockBonusSets = 0
                workingWeeksInBlock = 0
                phaseTitle = "Неделя $week • Разгрузка (Deload)"
                rationale = "Плановая разгрузка каждые $deloadEvery нед.: объём подходов снижен (~55%), вес ~85%, запас RIR $targetRir для ресенситизации мышц."
            } else {
                workingWeeksInBlock += 1
                totalWorkingWeeks += 1
                val blockLen = (deloadEvery - 1).coerceAtLeast(2)
                val blockFrac = ((workingWeeksInBlock - 1).toDouble() / (blockLen - 1).coerceAtLeast(1).toDouble()).coerceIn(0.0, 1.0)

                targetRir = when {
                    blockFrac < 0.34 -> ProgressionCalculatorConfig.Bodybuilding.START_BLOCK_RIR
                    blockFrac < 0.72 -> ProgressionCalculatorConfig.Bodybuilding.MID_BLOCK_RIR
                    else -> ProgressionCalculatorConfig.Bodybuilding.PEAK_BLOCK_RIR
                }
                blockBonusSets = (blockFrac * maxBonusSets).roundToInt().coerceIn(0, maxBonusSets)

                // Продвижение по двойной прогрессии после 1-й недели
                if (totalWorkingWeeks > 1 && (totalWorkingWeeks - 1) % repStepIntervalWeeks == 0) {
                    states.forEachIndexed { idx, st ->
                        val repSpan = st.repMax - st.repMin
                        val stepReps = if (repSpan >= 5 && input.experienceLevel == ExperienceLevel.BEGINNER) 2 else 1
                        if (st.reps + stepReps <= st.repMax) {
                            st.reps += stepReps
                        } else {
                            // Достигли верхней границы диапазона -> повышаем вес на шаг и возвращаем повторы к нижней границе!
                            if (st.weightKg > 0.0) {
                                st.weightKg = addExactStep(st.weightKg, input.weightStepKg)
                            }
                            st.reps = st.repMin
                        }
                    }
                }

                val cpMark = if (isFinalCheckpoint) " • Итог цикла" else ""
                phaseTitle = "Неделя $week • Двойная прогрессия (RIR $targetRir)$cpMark"
                rationale = "Повторения растут в коридоре ${primaryRepMin}–${primaryRepMax}; при выходе на верхнюю границу вес увеличивается на ${formatKg(input.weightStepKg)} кг, а повторы сбрасываются к $primaryRepMin. Объём +$blockBonusSets подх., RIR $targetRir."
            }

            val weekPrescriptions = allExercises.mapIndexed { idx, ex ->
                val st = states[idx]
                val setsForWeek = if (isDeload) {
                    max(1, (st.baseSets * ProgressionCalculatorConfig.Bodybuilding.DELOAD_VOLUME_RATIO).roundToInt())
                } else {
                    val bonus = if (ex.role == CalculatorExerciseRole.PRIMARY) blockBonusSets else min(1, blockBonusSets)
                    (st.baseSets + bonus).coerceAtMost(8)
                }
                val weightForWeek = if (isDeload && st.weightKg > 0.0) {
                    quantize(st.weightKg * ProgressionCalculatorConfig.Bodybuilding.DELOAD_WEIGHT_RATIO, input.weightStepKg)
                } else {
                    st.weightKg
                }
                WeeklyExercisePrescription(
                    exerciseName = ex.name,
                    role = ex.role,
                    targetWeightKg = weightForWeek,
                    sets = setsForWeek,
                    reps = st.reps,
                    repRangeLabel = "${st.repMin}–${st.repMax}",
                    targetRpe = (10 - targetRir).toDouble(),
                    targetRir = targetRir,
                    volumeNote = if (isDeload) "Разгрузочный объём" else "Диапазон ${st.repMin}–${st.repMax}, RIR $targetRir",
                )
            }

            val muscleVolumes = computeWeeklyMuscleVolumes(
                exercises = allExercises,
                prescriptions = weekPrescriptions,
                frequencyPerWeek = freqOnGroup,
            )

            val primaryPrescription = weekPrescriptions.first()
            WeeklyPlanRow(
                weekNumber = week,
                phaseTitle = phaseTitle,
                targetWeightKg = primaryPrescription.targetWeightKg,
                sets = primaryPrescription.sets,
                reps = primaryPrescription.reps,
                targetRpe = primaryPrescription.targetRpe,
                targetRir = targetRir,
                isDeload = isDeload,
                isCheckpoint = isFinalCheckpoint,
                rationale = rationale,
                exercisePrescriptions = weekPrescriptions,
                muscleGroupVolumes = muscleVolumes,
            )
        }

        val endPrimaryWeight = rows.lastOrNull { !it.isDeload }?.targetWeightKg ?: primaryAsInput.workingWeightKg
        val feasibility = assessBodybuildingFeasibility(
            currentWeightKg = primaryAsInput.workingWeightKg,
            projectedWeightKg = endPrimaryWeight,
            requestedGoalKg = input.targetGoalWeightKg,
            durationWeeks = input.durationWeeks,
            experienceLevel = input.experienceLevel,
            weightStepKg = input.weightStepKg,
        )

        val keyDecisions = buildList {
            add("Двойная прогрессия в диапазоне $primaryRepMin–$primaryRepMax повт. с шагом ${formatKg(input.weightStepKg)} кг и частотой $freqOnGroup раз(а)/нед. на целевую группу.")
            add("Плавный рост недельного объёма по мышечным группам (+0..+$maxBonusSets подх.) и снижение RIR (${ProgressionCalculatorConfig.Bodybuilding.START_BLOCK_RIR} → ${ProgressionCalculatorConfig.Bodybuilding.PEAK_BLOCK_RIR}) к разгрузке.")
            add("Разгрузка каждые $deloadEvery недель для поддержания чувствительности к объёму.")
        }

        val plainText = buildPlainTextSummary(
            mode = CalculatorMode.BODYBUILDING,
            goalExerciseName = input.exerciseName,
            oneRmEvaluation = null,
            feasibility = feasibility,
            warnings = warnings,
            keyDecisions = keyDecisions,
            rows = rows,
        )

        return ProgressionCalculatorResult(
            mode = CalculatorMode.BODYBUILDING,
            resolvedPeriodization = PeriodizationType.DOUBLE_PROGRESSION,
            goalExerciseName = input.exerciseName,
            oneRmEvaluation = null,
            feasibility = feasibility,
            warnings = warnings,
            keyDecisions = keyDecisions,
            weeklyPlan = rows,
            summaryPlainText = plainText,
        )
    }

    private fun assessBodybuildingFeasibility(
        currentWeightKg: Double,
        projectedWeightKg: Double,
        requestedGoalKg: Double,
        durationWeeks: Int,
        experienceLevel: ExperienceLevel,
        weightStepKg: Double,
    ): FeasibilityAssessment {
        val pacePerWeek = when (experienceLevel) {
            ExperienceLevel.BEGINNER -> ProgressionCalculatorConfig.Bodybuilding.BEGINNER_WEEKLY_LOAD_PACE
            ExperienceLevel.INTERMEDIATE -> ProgressionCalculatorConfig.Bodybuilding.INTERMEDIATE_WEEKLY_LOAD_PACE
            ExperienceLevel.ADVANCED -> ProgressionCalculatorConfig.Bodybuilding.ADVANCED_WEEKLY_LOAD_PACE
        }
        val physiologicalMax = quantize(
            max(projectedWeightKg, currentWeightKg * (1.0 + pacePerWeek * durationWeeks)),
            weightStepKg,
        )
        val requestedDelta = (requestedGoalKg - currentWeightKg).coerceAtLeast(0.0)
        val achievableDelta = (physiologicalMax - currentWeightKg).coerceAtLeast(0.0)
        val status = when {
            requestedDelta <= 0.0 -> FeasibilityStatus.REALISTIC
            achievableDelta <= 0.0 -> FeasibilityStatus.UNLIKELY
            requestedDelta <= achievableDelta * 1.1 -> FeasibilityStatus.REALISTIC
            requestedDelta <= achievableDelta * 1.45 -> FeasibilityStatus.AMBITIOUS
            else -> FeasibilityStatus.UNLIKELY
        }
        val reasoning = when (status) {
            FeasibilityStatus.REALISTIC ->
                "Цель ${formatKg(requestedGoalKg)} кг в рабочем режиме достижима по двойной прогрессии за $durationWeeks нед. (расчётный выход ~${formatKg(projectedWeightKg)} кг)."
            FeasibilityStatus.AMBITIOUS ->
                "Цель ${formatKg(requestedGoalKg)} кг амбициозна для $durationWeeks нед.; расчётный ориентир двойной прогрессии: ~${formatKg(physiologicalMax)} кг."
            FeasibilityStatus.UNLIKELY ->
                "Прибавка +${formatKg(requestedDelta)} кг за $durationWeeks нед. для стажа «${experienceLevel.labelRu}» маловероятна без потери техники. Реалистичный рабочий ориентир: ~${formatKg(physiologicalMax)} кг."
        }
        return FeasibilityAssessment(
            status = status,
            currentBaselineKg = currentWeightKg,
            requestedGoalKg = requestedGoalKg,
            achievableEstimateKg = physiologicalMax,
            expectedWeeklyGainKg = round2(achievableDelta / durationWeeks.toDouble()),
            requiredWeeklyGainKg = round2(requestedDelta / durationWeeks.toDouble()),
            reasoning = reasoning,
        )
    }

    private fun computeWeeklyMuscleVolumes(
        exercises: List<CalculatorExerciseInput>,
        prescriptions: List<WeeklyExercisePrescription>,
        frequencyPerWeek: Int,
    ): List<MuscleGroupVolumeEntry> {
        val setsByMuscle = linkedMapOf<MuscleGroup, Double>()
        exercises.forEachIndexed { idx, ex ->
            val pres = prescriptions.getOrNull(idx) ?: return@forEachIndexed
            val weeklySets = pres.sets * frequencyPerWeek
            setsByMuscle[ex.primaryMuscle] = (setsByMuscle[ex.primaryMuscle] ?: 0.0) +
                weeklySets * TrainingEngineConfig.MuscleLoad.PRIMARY_WEIGHT
            ex.secondaryMuscles.forEach { sec ->
                setsByMuscle[sec] = (setsByMuscle[sec] ?: 0.0) +
                    weeklySets * TrainingEngineConfig.MuscleLoad.SECONDARY_WEIGHT
            }
        }
        return setsByMuscle.entries
            .sortedByDescending { it.value }
            .map { (muscle, rawSets) ->
                val nameRu = MuscleDefinitions.ALL[muscle]?.nameRu ?: muscle.rawKey
                val guideline = when (muscle) {
                    MuscleGroup.CHEST, MuscleGroup.CHEST_MID, MuscleGroup.CHEST_UPPER, MuscleGroup.CHEST_LOWER,
                    MuscleGroup.LATS, MuscleGroup.QUADS, MuscleGroup.QUADS_RECTUS, MuscleGroup.QUADS_LATERALIS,
                    MuscleGroup.QUADS_MEDIALIS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES,
                    -> TrainingEngineConfig.WeeklyVolumeGuidelines.LARGE_GROUPS
                    MuscleGroup.FOREARMS, MuscleGroup.CALVES, MuscleGroup.TIBIALIS, MuscleGroup.ABS, MuscleGroup.OBLIQUES ->
                        TrainingEngineConfig.WeeklyVolumeGuidelines.AUXILIARY_DETAIL_GROUPS
                    else -> TrainingEngineConfig.WeeklyVolumeGuidelines.MEDIUM_SMALL_GROUPS
                }
                MuscleGroupVolumeEntry(
                    muscle = muscle,
                    muscleNameRu = nameRu,
                    weeklySets = rawSets.roundToInt(),
                    frequencyPerWeek = frequencyPerWeek,
                    guidelineRangeLabel = "${guideline.typicalLow}–${guideline.typicalHigh} подх./нед.",
                )
            }
    }

    private fun buildPlainTextSummary(
        mode: CalculatorMode,
        goalExerciseName: String,
        oneRmEvaluation: OneRmEvaluation?,
        feasibility: FeasibilityAssessment,
        warnings: List<String>,
        keyDecisions: List<String>,
        rows: List<WeeklyPlanRow>,
    ): String = buildString {
        appendLine("FORM Core — План прогрессии ($goalExerciseName)")
        appendLine("Режим: ${mode.labelRu}")
        if (oneRmEvaluation != null) {
            appendLine(oneRmEvaluation.note)
        }
        appendLine("Оценка цели: ${feasibility.status.labelRu} — ${feasibility.reasoning}")
        if (warnings.isNotEmpty()) {
            appendLine()
            appendLine("Предупреждения:")
            warnings.forEach { appendLine("• $it") }
        }
        if (keyDecisions.isNotEmpty()) {
            appendLine()
            appendLine("Ключевые решения:")
            keyDecisions.forEach { appendLine("• $it") }
        }
        appendLine()
        appendLine("План по неделям:")
        rows.forEach { r ->
            val pctStr = r.intensityPercentOf1Rm?.let { " | ${it.roundToInt()}% 1ПМ" } ?: ""
            val rpeStr = r.targetRpe?.let { " | RPE ${formatRpe(it)}" } ?: ""
            val rirStr = r.targetRir?.let { " (RIR $it)" } ?: ""
            appendLine("Нед. ${r.weekNumber}: ${r.phaseTitle}")
            r.exercisePrescriptions.forEach { ex ->
                val exPct = ex.intensityPercentOf1Rm?.let { " (${it.roundToInt()}%)" } ?: ""
                val wLabel = if (ex.targetWeightKg > 0.0) "${formatKg(ex.targetWeightKg)} кг" else "Свой вес"
                appendLine("  - ${ex.exerciseName}: $wLabel × ${ex.sets}×${ex.reps}$exPct$rpeStr$rirStr")
            }
            if (r.exercisePrescriptions.isEmpty()) {
                appendLine("  - ${formatKg(r.targetWeightKg)} кг × ${r.sets}×${r.reps}$pctStr$rpeStr$rirStr")
            }
            appendLine("  Обоснование: ${r.rationale}")
        }
        appendLine()
        appendLine(feasibility.disclaimer)
    }

    private fun round1(v: Double): Double {
        if (!v.isFinite()) return 0.0
        return BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP).toDouble()
    }

    private fun round2(v: Double): Double {
        if (!v.isFinite()) return 0.0
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun formatKg(v: Double): String {
        if (!v.isFinite()) return "0"
        val dec = BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP)
        return if (dec.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            dec.stripTrailingZeros().toPlainString()
        }
    }

    fun formatRpe(v: Double): String {
        if (!v.isFinite()) return "0"
        val dec = BigDecimal.valueOf(v).setScale(1, RoundingMode.HALF_UP)
        return if (dec.compareTo(BigDecimal.ZERO) == 0) {
            "0"
        } else {
            dec.stripTrailingZeros().toPlainString()
        }
    }
}
