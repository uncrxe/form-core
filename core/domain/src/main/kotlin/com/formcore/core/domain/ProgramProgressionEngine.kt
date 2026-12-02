package com.formcore.core.domain

import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.SetType
import com.formcore.core.model.WeekLoadTier
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class ProgressionActionType(val labelRu: String) {
    INCREASE_WEIGHT("Увеличить вес"),
    INCREASE_ADDED_WEIGHT("Добавить отягощение"),
    INCREASE_REPS("Добавить повторения"),
    HOLD_CONSOLIDATE("Закрепить результат"),
    DELOAD_REDUCE("Разгрузочное снижение"),
    SET_STARTING_WEIGHT("Подобрать стартовый вес"),
    SAFETY_HOLD("Удержать (Safety Guard)"),
}

data class ExerciseProgressionRecommendation(
    val dayId: String,
    val dayName: String,
    val exerciseIndex: Int,
    val exerciseId: String?,
    val exerciseName: String,
    val isBodyweight: Boolean,
    val isBodyweightOnly: Boolean,
    val currentWeightKg: Double,
    val recommendedWeightKg: Double,
    val currentReps: Int,
    val recommendedReps: Int,
    val currentSets: Int,
    val recommendedSets: Int,
    val effectiveTotalLoadKg: Double,
    val lastSessionDate: String?,
    val lastAvgReps: Double?,
    val lastWorkingWeightKg: Double?,
    val lastAvgRir: Double?,
    val actionType: ProgressionActionType,
    val rationaleRu: String,
    val safetyBlocked: Boolean = false,
)

data class DayProgressionPlan(
    val dayId: String,
    val dayName: String,
    val recommendations: List<ExerciseProgressionRecommendation>,
)

object ProgramProgressionEngine {

    fun computeProgramProgressionPlan(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        snapshot: StartingWeightSnapshot,
        targetWeekNumber: Int = plan.periodization.currentWeek,
        now: LocalDate = LocalDate.now(),
    ): List<DayProgressionPlan> {
        val userContext = UndulatingUserContext(
            age = snapshot.profile?.age?.takeIf { it > 0 },
            experience = snapshot.userParameters?.level ?: snapshot.profile?.experienceLevel,
            trainingExperienceMonths = snapshot.userParameters?.trainingExperienceMonths
                ?: snapshot.profile?.trainingExperienceMonths,
            workoutSessions = snapshot.sessions,
            sportSessions = snapshot.sportSessions,
            checkins = snapshot.checkins,
            now = now,
        )
        val mesocycleWeeks = ProgramPeriodizationEngine.computeMesocycleWeeks(plan, userContext)
        val weekPrescription = mesocycleWeeks.firstOrNull { it.weekNumber == targetWeekNumber }
            ?: mesocycleWeeks.firstOrNull()

        return program.workouts.map { day ->
            val recs = day.exercises.mapIndexed { idx, ex ->
                recommendExerciseProgression(
                    dayId = day.id,
                    dayName = day.dayName,
                    exerciseIndex = idx,
                    exercise = ex,
                    programType = plan.programType,
                    progression = plan.progression,
                    weekPrescription = weekPrescription,
                    snapshot = snapshot,
                    now = now,
                )
            }
            DayProgressionPlan(
                dayId = day.id,
                dayName = day.dayName,
                recommendations = recs,
            )
        }
    }

    fun recommendExerciseProgression(
        dayId: String,
        dayName: String,
        exerciseIndex: Int,
        exercise: ProgramExerciseTemplate,
        programType: ProgramType,
        progression: ProgressionConfig,
        weekPrescription: MesocycleWeekPrescription? = null,
        snapshot: StartingWeightSnapshot,
        now: LocalDate = LocalDate.now(),
    ): ExerciseProgressionRecommendation {
        val customExercises = snapshot.customExercises
        val userBodyWeightKg = snapshot.profile?.weightKg
        val bwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
            exerciseId = exercise.exerciseId,
            name = exercise.name,
            targetMuscle = exercise.targetMuscle.rawKey,
            isBodyweight = exercise.isBodyweight,
            requiredEquipment = exercise.requiredEquipment?.rawKey,
            customExercises = customExercises,
        )

        val repMin = (exercise.repsMin ?: max(1, exercise.reps - 2)).coerceAtLeast(1)
        val repMax = (exercise.repsMax ?: max(repMin, exercise.reps + 2)).coerceAtLeast(repMin)

        val lastMatch = findLatestCompletedExerciseLog(
            exercise = exercise,
            sessions = snapshot.workoutSessionsOrSessions(),
        )

        // Deload week overrides positive progression to facilitate recovery
        if (weekPrescription?.isDeload == true) {
            val deloadSets = (exercise.sets * weekPrescription.volumeMultiplier)
                .roundToInt()
                .coerceIn(1, max(1, exercise.sets))
            val deloadWeight = if (bwOnly || exercise.targetWeight <= 0.0) {
                0.0
            } else {
                ProgramPeriodizationEngine.quantizeEquipmentWeight(
                    rawWeightKg = (lastMatch?.workingWeightKg ?: exercise.targetWeight) * weekPrescription.intensityMultiplier,
                    requiredEquipment = exercise.requiredEquipment,
                    equipmentList = snapshot.equipmentList,
                    defaultStepKg = progression.defaultWeightStepKg,
                )
            }
            val deloadReps = if (bwOnly) {
                max(3, (exercise.reps * 0.7).roundToInt())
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
                isBodyweightOnly = bwOnly,
                currentWeightKg = exercise.targetWeight,
                recommendedWeightKg = deloadWeight,
                currentReps = exercise.reps,
                recommendedReps = deloadReps,
                currentSets = exercise.sets,
                recommendedSets = deloadSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = lastMatch?.sessionDate,
                lastAvgReps = lastMatch?.avgReps,
                lastWorkingWeightKg = lastMatch?.workingWeightKg,
                lastAvgRir = lastMatch?.avgRir,
                actionType = ProgressionActionType.DELOAD_REDUCE,
                rationaleRu = "Неделя разгрузки (${weekPrescription.weekNumber}): снижение объёма и интенсивности для восстановления.",
            )
        }

        // Strict bodyweight-only exercises: progress via reps & sets, never add kg
        if (bwOnly) {
            val baseReps = lastMatch?.avgReps?.roundToInt() ?: exercise.reps
            val rirOk = lastMatch?.avgRir == null || lastMatch.avgRir >= progression.targetRirMin
            val hitTarget = lastMatch != null && lastMatch.completedWorkingSets >= exercise.sets && baseReps >= exercise.reps && rirOk

            val recReps = when {
                hitTarget -> min(40, baseReps + progression.repsStep.coerceAtLeast(1))
                else -> exercise.reps
            }
            val recSets = if (hitTarget && recReps >= repMax + 3 && exercise.sets < 5) {
                exercise.sets + 1
            } else {
                exercise.sets
            }
            val finalReps = if (recSets > exercise.sets) repMin else recReps
            val load = CoreMath.calculateSetLoad(
                isBodyweight = true,
                weightKg = 0.0,
                reps = finalReps,
                userBodyWeightKg = userBodyWeightKg,
            )

            return ExerciseProgressionRecommendation(
                dayId = dayId,
                dayName = dayName,
                exerciseIndex = exerciseIndex,
                exerciseId = exercise.exerciseId,
                exerciseName = exercise.name,
                isBodyweight = true,
                isBodyweightOnly = true,
                currentWeightKg = 0.0,
                recommendedWeightKg = 0.0,
                currentReps = exercise.reps,
                recommendedReps = finalReps,
                currentSets = exercise.sets,
                recommendedSets = recSets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = lastMatch?.sessionDate,
                lastAvgReps = lastMatch?.avgReps,
                lastWorkingWeightKg = 0.0,
                lastAvgRir = lastMatch?.avgRir,
                actionType = if (hitTarget) ProgressionActionType.INCREASE_REPS else ProgressionActionType.HOLD_CONSOLIDATE,
                rationaleRu = when {
                    lastMatch == null ->
                        "Упражнение с собственным весом (${load.bodyweightEquivalentKg} кг экв.): начните с ${exercise.sets}×${exercise.reps}."
                    hitTarget && recSets > exercise.sets ->
                        "Достигнут верх диапазона повторений: добавляем рабочий подход ($recSets×$finalReps)."
                    hitTarget ->
                        "Все подходы выполнены уверенно (ср. ${baseReps} повт.): цель +${finalReps - baseReps} повт."
                    else ->
                        "Закрепляем ${exercise.sets}×${exercise.reps} до уверенного выполнения с запасом RIR ≥ ${progression.targetRirMin}."
                },
            )
        }

        // Loaded exercises OR Weighted Bodyweight (e.g., Pull-ups / Dips with optional belt weight)
        val effectiveBaseWeight = when {
            lastMatch != null && lastMatch.workingWeightKg >= 0.0 -> lastMatch.workingWeightKg
            exercise.targetWeight > 0.0 -> exercise.targetWeight
            else -> {
                val rec = StartingWeightRecommender.recommendStartingWeight(
                    request = StartingWeightRequest(
                        exerciseName = exercise.name,
                        exerciseId = exercise.exerciseId,
                        targetMuscle = exercise.targetMuscle.rawKey,
                        secondaryMuscles = exercise.secondaryMuscles,
                        requiredEquipment = exercise.requiredEquipment?.rawKey,
                        isBodyweight = exercise.isBodyweight,
                        setsCount = exercise.sets.coerceAtLeast(1),
                        targetReps = exercise.reps.coerceAtLeast(1),
                        goal = programType.goalQueryRu,
                        now = now,
                    ),
                    snapshot = snapshot,
                )
                rec.workingWeightKg ?: 0.0
            }
        }

        val weightStep = resolveExerciseStepKg(
            exercise = exercise,
            progression = progression,
            equipmentList = snapshot.equipmentList,
        )

        if (lastMatch == null) {
            val load = CoreMath.calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = effectiveBaseWeight,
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
                recommendedWeightKg = effectiveBaseWeight,
                currentReps = exercise.reps,
                recommendedReps = exercise.reps,
                currentSets = exercise.sets,
                recommendedSets = exercise.sets,
                effectiveTotalLoadKg = load.effectiveWeightKg,
                lastSessionDate = null,
                lastAvgReps = null,
                lastWorkingWeightKg = null,
                lastAvgRir = null,
                actionType = if (exercise.targetWeight <= 0.0 && effectiveBaseWeight > 0.0) {
                    ProgressionActionType.SET_STARTING_WEIGHT
                } else {
                    ProgressionActionType.HOLD_CONSOLIDATE
                },
                rationaleRu = if (effectiveBaseWeight > 0.0) {
                    "Стартовый вес подобран из профиля/истории: ${formatKg(effectiveBaseWeight)} кг" +
                        if (exercise.isBodyweight) " (доп. вес к ${load.bodyweightEquivalentKg} кг веса тела)." else "."
                } else if (exercise.isBodyweight) {
                    "Начните с собственного веса (${load.bodyweightEquivalentKg} кг экв.); при достижении $repMax повторов добавим отягощение."
                } else {
                    "Нет истории подходов: выберите комфортный стартовый вес в первой сессии."
                },
            )
        }

        val completedSets = lastMatch.completedWorkingSets
        val avgReps = lastMatch.avgReps
        val avgRir = lastMatch.avgRir
        val hasEnoughSets = completedSets >= exercise.sets
        val rirReady = avgRir == null || avgRir >= progression.targetRirMin
        val extraEasy = avgRir != null && avgRir > progression.targetRirMax + 1

        var candidateWeight = effectiveBaseWeight
        var candidateReps = exercise.reps
        var candidateSets = if (weekPrescription != null && absVolumeDiff(weekPrescription.volumeMultiplier) >= 0.08) {
            (exercise.sets * weekPrescription.volumeMultiplier).roundToInt().coerceIn(1, 7)
        } else {
            exercise.sets
        }
        var action = ProgressionActionType.HOLD_CONSOLIDATE
        var reasonRu = "Закрепите ${formatKg(effectiveBaseWeight)} кг × ${exercise.reps} до выполнения всех подходов с контролем техники."

        val isLightWaveWeek = weekPrescription != null &&
            !weekPrescription.isDeload &&
            weekPrescription.loadTier == WeekLoadTier.LIGHT &&
            weekPrescription.intensityMultiplier <= 0.93

        val strategy = if (exercise.isBodyweight && progression.strategy == ProgressionStrategy.DOUBLE_PROGRESSION) {
            ProgressionStrategy.DOUBLE_PROGRESSION
        } else {
            progression.strategy
        }

        if (isLightWaveWeek) {
            val lightRaw = max(effectiveBaseWeight, exercise.targetWeight) * weekPrescription!!.intensityMultiplier
            candidateWeight = quantizeForExercise(lightRaw, exercise, snapshot.equipmentList, weightStep)
            candidateReps = (exercise.reps + weekPrescription.repShift).coerceIn(2, 35)
            action = if (weekPrescription.repShift > 0) {
                ProgressionActionType.INCREASE_REPS
            } else {
                ProgressionActionType.HOLD_CONSOLIDATE
            }
            reasonRu = "Лёгкая неделя волны (${(weekPrescription.intensityMultiplier * 100).roundToInt()}% от базы): ${formatKg(candidateWeight)} кг × $candidateReps (RIR ${weekPrescription.targetRir})."
        } else {
            when (strategy) {
                ProgressionStrategy.DOUBLE_PROGRESSION -> {
                    val reachedRepCeiling = hasEnoughSets && avgReps >= repMax && rirReady
                    val readyForRepBump = hasEnoughSets && avgReps >= exercise.reps && avgReps < repMax && rirReady
                    if (reachedRepCeiling || extraEasy) {
                        val bump = if (exercise.isBodyweight && !progression.autoApplyBodyweightExternalLoad) 0.0 else weightStep
                        if (bump > 0.0) {
                            candidateWeight = quantizeForExercise(effectiveBaseWeight + bump, exercise, snapshot.equipmentList, weightStep)
                            candidateReps = repMin
                            action = if (exercise.isBodyweight) {
                                ProgressionActionType.INCREASE_ADDED_WEIGHT
                            } else {
                                ProgressionActionType.INCREASE_WEIGHT
                            }
                            reasonRu = "Закрыто $completedSets/${exercise.sets} подх. по ${avgReps.roundToInt()} повт. (верх $repMax): повышаем вес до ${formatKg(candidateWeight)} кг и сбрасываем к $repMin повт."
                        } else {
                            candidateReps = min(30, avgReps.roundToInt() + progression.repsStep)
                            action = ProgressionActionType.INCREASE_REPS
                            reasonRu = "Собственный вес: добавляем повторения до $candidateReps."
                        }
                    } else if (readyForRepBump) {
                        candidateReps = min(repMax, max(exercise.reps + progression.repsStep, avgReps.roundToInt() + progression.repsStep))
                        action = ProgressionActionType.INCREASE_REPS
                        reasonRu = "Двойная прогрессия: удерживаем ${formatKg(effectiveBaseWeight)} кг и поднимаем цель до $candidateReps повт. (диапазон $repMin–$repMax)."
                    }
                }

                ProgressionStrategy.LINEAR_WEIGHT -> {
                    if (hasEnoughSets && avgReps >= exercise.reps && rirReady) {
                        val bump = if (exercise.isBodyweight && !progression.autoApplyBodyweightExternalLoad) 0.0 else weightStep
                        if (bump > 0.0) {
                            candidateWeight = quantizeForExercise(effectiveBaseWeight + bump, exercise, snapshot.equipmentList, weightStep)
                            action = if (exercise.isBodyweight) {
                                ProgressionActionType.INCREASE_ADDED_WEIGHT
                            } else {
                                ProgressionActionType.INCREASE_WEIGHT
                            }
                            reasonRu = "Линейный шаг: все ${exercise.sets} подх. по ${avgReps.roundToInt()} повт. выполнены → +${formatKg(candidateWeight - effectiveBaseWeight)} кг."
                        } else {
                            candidateReps = min(30, exercise.reps + progression.repsStep)
                            action = ProgressionActionType.INCREASE_REPS
                            reasonRu = "Линейный прирост повторов без доп. отягощения → $candidateReps повт."
                        }
                    }
                }

                ProgressionStrategy.WAVE_PERCENT -> {
                    val mult = weekPrescription?.intensityMultiplier ?: 1.025
                    val targetRaw = max(effectiveBaseWeight, exercise.targetWeight) * mult
                    val snapped = quantizeForExercise(targetRaw, exercise, snapshot.equipmentList, weightStep)
                    if (hasEnoughSets && avgReps >= repMin && rirReady && snapped > effectiveBaseWeight) {
                        candidateWeight = snapped
                        candidateReps = (exercise.reps + (weekPrescription?.repShift ?: 0)).coerceIn(2, 30)
                        action = if (exercise.isBodyweight) ProgressionActionType.INCREASE_ADDED_WEIGHT else ProgressionActionType.INCREASE_WEIGHT
                        reasonRu = "Волновая коррекция недели (${(mult * 100).roundToInt()}%): ${formatKg(candidateWeight)} кг × $candidateReps."
                    } else if (hasEnoughSets && avgReps < repMax && rirReady) {
                        candidateReps = min(repMax, exercise.reps + progression.repsStep)
                        action = ProgressionActionType.INCREASE_REPS
                        reasonRu = "Плавный волновой набор повторов до $candidateReps при ${formatKg(effectiveBaseWeight)} кг."
                    }
                }

                ProgressionStrategy.BODYWEIGHT_REP_PR -> {
                    if (hasEnoughSets && rirReady && avgReps >= exercise.reps) {
                        if (exercise.isBodyweight && avgReps >= repMax + 2 && progression.autoApplyBodyweightExternalLoad) {
                            candidateWeight = quantizeForExercise(effectiveBaseWeight + weightStep, exercise, snapshot.equipmentList, weightStep)
                            candidateReps = repMin
                            action = ProgressionActionType.INCREASE_ADDED_WEIGHT
                            reasonRu = "Превышен порог повторений ($repMax+): добавляем отягощение +${formatKg(candidateWeight)} кг к весу тела."
                        } else {
                            candidateReps = min(35, max(exercise.reps, avgReps.roundToInt()) + progression.repsStep)
                            action = ProgressionActionType.INCREASE_REPS
                            reasonRu = "Прогрессия повторений: новая цель $candidateReps повт."
                        }
                    }
                }
            }
        }

        // Safety Guard check if recommending weight increase
        var safetyBlocked = false
        if (candidateWeight > effectiveBaseWeight && candidateWeight > 0.0) {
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
                currentSetWeightKg = effectiveBaseWeight,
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
                candidateWeight = effectiveBaseWeight
                candidateReps = min(repMax + 1, exercise.reps + 1)
                action = ProgressionActionType.SAFETY_HOLD
                val veto = safetyCheck.vetoReasons.firstOrNull() ?: "ограничение безопасности"
                reasonRu = "Вес удержан на ${formatKg(effectiveBaseWeight)} кг (Safety Guard: $veto). Рекомендуем плавно добрать повторения."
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
            isBodyweightOnly = false,
            currentWeightKg = exercise.targetWeight,
            recommendedWeightKg = candidateWeight,
            currentReps = exercise.reps,
            recommendedReps = candidateReps,
            currentSets = exercise.sets,
            recommendedSets = candidateSets,
            effectiveTotalLoadKg = load.effectiveWeightKg,
            lastSessionDate = lastMatch.sessionDate,
            lastAvgReps = avgReps,
            lastWorkingWeightKg = lastMatch.workingWeightKg,
            lastAvgRir = avgRir,
            actionType = action,
            rationaleRu = reasonRu,
            safetyBlocked = safetyBlocked,
        )
    }

    fun applyProgressionToProgram(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        snapshot: StartingWeightSnapshot,
        targetWeekNumber: Int = plan.periodization.currentWeek,
        now: LocalDate = LocalDate.now(),
    ): WorkoutProgram {
        val dayPlans = computeProgramProgressionPlan(
            program = program,
            plan = plan,
            snapshot = snapshot,
            targetWeekNumber = targetWeekNumber,
            now = now,
        ).associateBy { it.dayId }

        val updatedDays = program.workouts.map { day ->
            val recs = dayPlans[day.id]?.recommendations.orEmpty()
            day.copy(
                exercises = day.exercises.mapIndexed { idx, ex ->
                    val rec = recs.getOrNull(idx) ?: return@mapIndexed ex
                    ex.copy(
                        sets = rec.recommendedSets.coerceAtLeast(1),
                        reps = rec.recommendedReps.coerceAtLeast(1),
                        targetWeight = if (rec.isBodyweightOnly) 0.0 else rec.recommendedWeightKg,
                        targetWeightOrigin = if (rec.isBodyweightOnly) "none" else "auto",
                        weightRecommendationReason = rec.rationaleRu,
                    )
                },
            )
        }
        return program.copy(workouts = updatedDays)
    }

    private data class CompletedExerciseLog(
        val sessionDate: String,
        val workingWeightKg: Double,
        val completedWorkingSets: Int,
        val avgReps: Double,
        val avgRir: Double?,
    )

    private fun findLatestCompletedExerciseLog(
        exercise: ProgramExerciseTemplate,
        sessions: List<WorkoutSession>,
    ): CompletedExerciseLog? {
        val targetNameNorm = normalizeName(exercise.name)
        val sorted = sessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED }
            .sortedWith(compareByDescending<WorkoutSession> { it.date }.thenByDescending { it.completedAt ?: 0L })

        for (session in sorted) {
            val matched = session.exercises.firstOrNull { ex ->
                ex.skipped != true && (
                    (!exercise.exerciseId.isNullOrBlank() && ex.exerciseId == exercise.exerciseId) ||
                        normalizeName(ex.name) == targetNameNorm
                    )
            } ?: continue

            val workingSets = matched.sets.filter { set ->
                set.completed && set.setType != SetType.WARMUP && set.reps > 0
            }
            if (workingSets.isEmpty()) continue

            val weights = workingSets.mapNotNull { it.weightKg?.takeIf { w -> w.isFinite() && w >= 0.0 } }
            val topOrMedianWeight = if (weights.isEmpty()) 0.0 else weights.maxOrNull() ?: 0.0
            val avgReps = workingSets.map { it.reps }.average()
            val rirs = workingSets.mapNotNull { it.rir }
            val avgRir = if (rirs.isNotEmpty()) rirs.average() else null

            return CompletedExerciseLog(
                sessionDate = session.date,
                workingWeightKg = topOrMedianWeight,
                completedWorkingSets = workingSets.size,
                avgReps = avgReps,
                avgRir = avgRir,
            )
        }
        return null
    }

    private fun resolveExerciseStepKg(
        exercise: ProgramExerciseTemplate,
        progression: ProgressionConfig,
        equipmentList: List<EquipmentItem>,
    ): Double {
        if (exercise.isBodyweight) {
            return progression.bodyweightAddStepKg.takeIf { it > 0.0 } ?: 2.5
        }
        val eqStep = equipmentList.firstOrNull {
            it.id == exercise.requiredEquipment && (it.selected || it.owned == true)
        }?.weightStepKg
        return (eqStep ?: progression.defaultWeightStepKg).takeIf { it > 0.0 } ?: 2.5
    }

    private fun quantizeForExercise(
        rawWeightKg: Double,
        exercise: ProgramExerciseTemplate,
        equipmentList: List<EquipmentItem>,
        fallbackStepKg: Double,
    ): Double {
        return ProgramPeriodizationEngine.quantizeEquipmentWeight(
            rawWeightKg = rawWeightKg,
            requiredEquipment = exercise.requiredEquipment,
            equipmentList = equipmentList,
            defaultStepKg = fallbackStepKg,
        )
    }

    private fun StartingWeightSnapshot.workoutSessionsOrSessions(): List<WorkoutSession> = sessions

    private fun normalizeName(raw: String): String =
        raw.trim().lowercase().replace('ё', 'е')

    private fun absVolumeDiff(mult: Double): Double = kotlin.math.abs(mult - 1.0)

    private fun formatKg(value: Double): String =
        if (value % 1.0 == 0.0) value.toInt().toString() else String.format("%.1f", value)
}
