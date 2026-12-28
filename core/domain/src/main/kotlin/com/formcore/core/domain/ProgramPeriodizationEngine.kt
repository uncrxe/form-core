package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.CycleResultSummary
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MesocyclePhase
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationContextFactors
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.ProgressionStrategy
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.SportSession
import com.formcore.core.model.WeekLoadTier
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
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
    val loadTier: WeekLoadTier = if (isDeload) WeekLoadTier.DELOAD else WeekLoadTier.MEDIUM,
    val adaptationNoteRu: String? = null,
)

data class UndulatingUserContext(
    val age: Int? = null,
    val experience: String? = null,
    val trainingExperienceMonths: Int? = null,
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val checkins: List<WellbeingCheckin> = emptyList(),
    val adherencePercent: Int? = null,
    val progressedExercisesCount: Int = 0,
    val heldExercisesCount: Int = 0,
    val now: LocalDate = LocalDate.now(),
)

data class CycleEvaluationState(
    val cycleNumber: Int,
    val currentWeek: Int,
    val totalWeeks: Int,
    val daysElapsed: Int,
    val cycleCompletedSessions: Int,
    val cycleScheduledExpected: Int,
    val isCycleCompleted: Boolean,
    val suggestedNextWeek: Int,
    val completionReasonRu: String? = null,
)

data class NextCycleBuildResult(
    val updatedProgram: WorkoutProgram,
    val updatedPlan: ProgramEnginePlan,
    val summary: CycleResultSummary,
)

private data class UndulatingWeekBaseSpec(
    val tier: WeekLoadTier,
    val phase: MesocyclePhase,
    val volumeMultiplier: Double,
    val intensityOffsetScale: Double, // scales waveFrac around 1.0 (e.g. +1.4 -> 1.0 + waveFrac * 1.4, -1.2 -> 1.0 - waveFrac * 1.2)
    val repShift: Int,
    val restMultiplier: Double,
    val targetRirDelta: Int,
    val titleSuffixRu: String,
    val notesRu: String,
)

private data class ContextModulationResult(
    val factors: PeriodizationContextFactors,
    val intensityScale: Double,
    val volumeScale: Double,
    val waveAmplitudeScale: Double,
    val restShift: Double,
    val rirShift: Int,
    val maxDeloadIntervalWeeks: Int?,
    val softenHeavyToMedium: Boolean,
    val forceCurrentWeekDeload: Boolean,
)

object ProgramPeriodizationEngine {

    fun inferProgramTypeFromGoal(
        goal: String?,
        direction: ActiveDirection? = null,
    ): ProgramType {
        if (direction == ActiveDirection.MOBILITY) return ProgramType.GPP
        val norm = (goal ?: "").trim().lowercase().replace('ё', 'е')
        return when {
            norm == "athletic_performance" ||
                norm.contains("спорт") ||
                norm.contains("результ") ||
                norm.contains("взрыв") ||
                norm.contains("мощн") ||
                norm.contains("плиометр") ||
                norm.contains("скорост") ->
                ProgramType.EXPLOSIVE_POWER
            norm == "strength" || norm.contains("сил") || norm.contains("баз") -> ProgramType.STRENGTH
            norm == "endurance" || norm.contains("выносл") || norm.contains("жиросж") || norm.contains("рельеф") || norm.contains("кардио") ->
                ProgramType.ENDURANCE
            norm == "general_fitness" || norm.contains("общ") || norm.contains("офп") || norm.contains("форм") || norm.contains("функц") || norm.contains("мобил") || norm.contains("здоров") ->
                ProgramType.GPP
            else -> ProgramType.HYPERTROPHY
        }
    }

    fun defaultPeriodizationFor(
        programType: ProgramType,
        startDateIso: String? = null,
    ): PeriodizationConfig = when (programType) {
        ProgramType.STRENGTH -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 6,
            deloadEveryWeeks = 6,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 6,
            cycleNumber = 1,
            autoAdvanceCycles = true,
        )
        ProgramType.HYPERTROPHY -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 6,
            deloadEveryWeeks = 6,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 5,
            cycleNumber = 1,
            autoAdvanceCycles = true,
        )
        ProgramType.ENDURANCE -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 6,
            deloadEveryWeeks = 6,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 4,
            cycleNumber = 1,
            autoAdvanceCycles = true,
        )
        ProgramType.GPP -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 4,
            deloadEveryWeeks = 4,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 4,
            cycleNumber = 1,
            autoAdvanceCycles = true,
        )
        ProgramType.EXPLOSIVE_POWER -> PeriodizationConfig(
            type = PeriodizationType.UNDULATING,
            cycleWeeks = 4,
            deloadEveryWeeks = 4,
            currentWeek = 1,
            startDateIso = startDateIso,
            intensityWavePercent = 6,
            cycleNumber = 1,
            autoAdvanceCycles = true,
        )
    }

    fun personalizedPeriodizationFor(
        programType: ProgramType,
        userContext: UndulatingUserContext,
        startDateIso: String? = null,
    ): PeriodizationConfig {
        val base = defaultPeriodizationFor(programType, startDateIso)
        val mod = evaluateContextModulation(userContext, program = null)
        val age = userContext.age
        val needsCompactCycle = (age != null && age >= 50) ||
            mod.factors.earlyDeloadRecommended ||
            mod.factors.sportLoad7dUnits >= 900
        val cycleWeeks = if (needsCompactCycle) 4 else base.cycleWeeks
        val deloadEvery = when {
            mod.maxDeloadIntervalWeeks != null -> min(cycleWeeks, mod.maxDeloadIntervalWeeks)
            else -> cycleWeeks
        }
        val wavePct = (base.intensityWavePercent * mod.waveAmplitudeScale)
            .roundToInt()
            .coerceIn(3, 9)
        return base.copy(
            cycleWeeks = cycleWeeks,
            deloadEveryWeeks = deloadEvery,
            intensityWavePercent = wavePct,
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
        ProgramType.EXPLOSIVE_POWER -> ProgressionConfig(
            strategy = ProgressionStrategy.WAVE_PERCENT,
            defaultWeightStepKg = 2.5,
            bodyweightAddStepKg = 2.5,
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
        userContext: UndulatingUserContext? = null,
    ): ProgramEnginePlan {
        val type = inferProgramTypeFromGoal(program.goal, program.direction)
        val scheduledSlots = extractProgramScheduleSlots(program, preferredDays)
        val periodization = if (userContext != null) {
            personalizedPeriodizationFor(type, userContext, startDateIso = program.createdAt)
        } else {
            defaultPeriodizationFor(type, startDateIso = program.createdAt)
        }
        val factors = userContext?.let { buildPeriodizationContextFactors(it, program) }
        return ProgramEnginePlan(
            programId = program.id,
            programType = type,
            periodization = periodization,
            progression = defaultProgressionFor(type),
            scheduledWeekdays = scheduledSlots,
            lastAppliedWeek = null,
            updatedAtMs = nowMs,
            lastAdaptationFactors = factors,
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

    fun buildPeriodizationContextFactors(
        context: UndulatingUserContext,
        program: WorkoutProgram? = null,
    ): PeriodizationContextFactors = evaluateContextModulation(context, program).factors

    private fun evaluateContextModulation(
        context: UndulatingUserContext,
        program: WorkoutProgram?,
    ): ContextModulationResult {
        val now = context.now
        val reasons = mutableListOf<String>()

        var intensityScale = 1.0
        var volumeScale = 1.0
        var waveAmplitudeScale = 1.0
        var restShift = 0.0
        var rirShift = 0
        var maxDeloadInterval: Int? = null
        var softenHeavyToMedium = false
        var forceCurrentWeekDeload = false

        // 1. Age factor
        val age = context.age?.takeIf { it in 12..100 }
        when {
            age != null && age >= 55 -> {
                intensityScale *= 0.91
                volumeScale *= 0.86
                waveAmplitudeScale *= 0.85
                restShift += 0.15
                rirShift += 1
                maxDeloadInterval = 3
                reasons.add("Возраст $age лет: щадящие пики, увеличенный отдых и разгрузка каждые 3 нед.")
            }
            age != null && age in 45..54 -> {
                intensityScale *= 0.95
                volumeScale *= 0.92
                restShift += 0.10
                rirShift += 1
                maxDeloadInterval = 4
                reasons.add("Возраст $age лет: адаптация объёма и разгрузка не реже 1 раза в 4 нед.")
            }
            age != null && age in 35..44 -> {
                intensityScale *= 0.98
                volumeScale *= 0.97
                restShift += 0.05
            }
        }

        // 2. Experience factor
        val parsedExp = StartingWeightRecommender.resolveLevelFromText(context.experience)
        val completedStrengthCount = context.workoutSessions.count {
            it.status == WorkoutSessionStatus.COMPLETED
        }
        val effectiveMonths = context.trainingExperienceMonths ?: parsedExp.parsedMonths
        val resolvedTier = when {
            parsedExp.tier != ResolvedLevelTier.UNKNOWN -> parsedExp.tier
            effectiveMonths != null && effectiveMonths < 6 -> ResolvedLevelTier.BEGINNER
            effectiveMonths != null && effectiveMonths >= 36 -> ResolvedLevelTier.ADVANCED
            completedStrengthCount >= 40 -> ResolvedLevelTier.ADVANCED
            completedStrengthCount >= 12 -> ResolvedLevelTier.INTERMEDIATE
            else -> ResolvedLevelTier.INTERMEDIATE
        }
        val expLabelRu = when (resolvedTier) {
            ResolvedLevelTier.BEGINNER -> "Новичок"
            ResolvedLevelTier.ADVANCED -> "Продвинутый"
            ResolvedLevelTier.INTERMEDIATE, ResolvedLevelTier.UNKNOWN -> "Средний"
        }
        when (resolvedTier) {
            ResolvedLevelTier.BEGINNER -> {
                waveAmplitudeScale *= 0.72
                intensityScale *= 0.96
                volumeScale *= 0.92
                rirShift += 1
                reasons.add("Начальный опыт: сглаженная амплитуда волны и запас по RIR (+1).")
            }
            ResolvedLevelTier.ADVANCED -> {
                waveAmplitudeScale *= 1.15
                volumeScale *= 1.04
                reasons.add("Продвинутый опыт: расширенный волновой контраст тяжёлых и лёгких недель.")
            }
            ResolvedLevelTier.INTERMEDIATE, ResolvedLevelTier.UNKNOWN -> Unit
        }

        // 3. Multi-sport load factor (7-day & 14-day sport sessions)
        val normalizedSports = context.sportSessions.mapNotNull {
            AdaptiveLoadEngine.normalizeSportSessionLoad(it, now)
        }
        val sports7d = normalizedSports.filter { it.daysAgo in 0 until 7 }
        val sportLoad7dUnits = sports7d.sumOf { it.normalizedUnits }
        val highIntensitySports7d = sports7d.count { it.isHighIntensity }
        val sportLoadLevelRu = when {
            sportLoad7dUnits >= 900 || highIntensitySports7d >= 3 -> "Высокая"
            sportLoad7dUnits >= 450 || highIntensitySports7d >= 2 -> "Повышенная"
            sportLoad7dUnits > 0 -> "Умеренная"
            else -> "Низкая"
        }
        when {
            sportLoad7dUnits >= 900 || highIntensitySports7d >= 3 -> {
                volumeScale *= 0.85
                intensityScale *= 0.94
                softenHeavyToMedium = true
                maxDeloadInterval = min(maxDeloadInterval ?: 4, 3)
                reasons.add("Высокая спорт-нагрузка (${sportLoad7dUnits} у.е./7д): силовой объём -15%, пики смягчены.")
            }
            sportLoad7dUnits >= 450 || highIntensitySports7d >= 2 -> {
                volumeScale *= 0.93
                intensityScale *= 0.98
                maxDeloadInterval = min(maxDeloadInterval ?: 5, 4)
                reasons.add("Повышенная спорт-нагрузка (${sportLoad7dUnits} у.е./7д): лёгкое снижение объёма.")
            }
        }

        // 4. Recovery score (wellbeing checkins + post-workout wellbeing + SafetyGuard pain)
        val freshCheckin = context.checkins
            .filter { c ->
                val dAgo = DateUtils.getCalendarDaysAgo(c.date, now)
                dAgo != null && dAgo in 0L..4L
            }
            .sortedWith(compareByDescending<WellbeingCheckin> { it.date }.thenByDescending { it.createdAt })
            .firstOrNull()

        val painState = SafetyGuard.resolveWellbeingPainStatePure(context.checkins, now)
        val maxPain = maxOf(
            painState.generalPainLevel ?: 0,
            painState.painByMuscle?.values?.maxOrNull() ?: 0,
        )
        val hasFreshPain = painState.wellbeingFreshnessStatus == WellbeingFreshnessStatus.FRESH && maxPain >= 1

        val recentRatedWellbeing = context.workoutSessions
            .asSequence()
            .filter { it.status == WorkoutSessionStatus.COMPLETED }
            .sortedWith(compareByDescending<WorkoutSession> { it.date }.thenByDescending { it.completedAt ?: 0L })
            .mapNotNull { AdaptiveLoadEngine.resolveSessionWellbeing(it).score }
            .take(3)
            .toList()
        val avgWellbeing = recentRatedWellbeing.takeIf { it.isNotEmpty() }?.average()

        var recoveryScore = 80
        if (freshCheckin != null) {
            freshCheckin.sleepHours?.let { sleep ->
                recoveryScore += when {
                    sleep < 5.5 -> -22
                    sleep < 6.5 -> -12
                    sleep >= 7.5 -> 6
                    else -> 0
                }
            }
            freshCheckin.fatigue?.let { fat ->
                recoveryScore += when {
                    fat >= 4 -> -18
                    fat == 3 -> -6
                    fat <= 2 -> 5
                    else -> 0
                }
            }
            freshCheckin.soreness?.let { sor ->
                recoveryScore += when {
                    sor >= 4 -> -14
                    sor == 3 -> -5
                    else -> 0
                }
            }
        }
        if (hasFreshPain) {
            recoveryScore -= if (maxPain >= 3) 32 else 14
        }
        if (avgWellbeing != null) {
            recoveryScore += when {
                avgWellbeing <= 2.0 -> -22
                avgWellbeing <= 2.8 -> -10
                avgWellbeing >= 4.2 -> 8
                else -> 0
            }
        }
        recoveryScore = recoveryScore.coerceIn(10, 100)

        val recoveryStatusRu = when {
            recoveryScore < 45 -> "Требуется разгрузка"
            recoveryScore < 65 -> "Сниженное"
            recoveryScore >= 82 -> "Отличное"
            else -> "Рабочее"
        }
        when {
            recoveryScore < 45 -> {
                volumeScale *= 0.76
                intensityScale *= 0.88
                rirShift += 1
                softenHeavyToMedium = true
                forceCurrentWeekDeload = true
                maxDeloadInterval = min(maxDeloadInterval ?: 4, 3)
                reasons.add("Низкое восстановление ($recoveryScore/100): активирован защитный режим и ранняя разгрузка.")
            }
            recoveryScore < 65 -> {
                volumeScale *= 0.90
                intensityScale *= 0.95
                restShift += 0.08
                softenHeavyToMedium = true
                reasons.add("Восстановление снижено ($recoveryScore/100): пики тяжёлых недель сглажены.")
            }
            recoveryScore >= 84 && !hasFreshPain -> {
                intensityScale *= 1.02
                volumeScale *= 1.02
            }
        }

        // 5. User progress & adherence
        val programSessions = context.workoutSessions
            .asSequence()
            .filter { sess ->
                sess.status == WorkoutSessionStatus.COMPLETED && (
                    program == null ||
                        sess.programId == program.id ||
                        sess.programSnapshot?.programId == program.id ||
                        (!program.name.isBlank() && sess.programName == program.name)
                    )
            }
            .sortedWith(compareByDescending<WorkoutSession> { it.date }.thenByDescending { it.completedAt ?: 0L })
            .take(12)
            .toList()

        val adherencePercent = (context.adherencePercent ?: run {
            if (programSessions.isEmpty()) 80 else min(100, 65 + programSessions.size * 5)
        }).coerceIn(0, 100)

        val avgRir = programSessions
            .flatMap { it.exercises }
            .flatMap { it.sets }
            .filter { it.completed && it.setType != SetType.WARMUP }
            .mapNotNull { SetEffortMath.resolveEffectiveRir(it.rir, it.rpe) }
            .takeIf { it.isNotEmpty() }
            ?.average()

        val progCount = context.progressedExercisesCount
        val heldCount = context.heldExercisesCount
        val totalEval = progCount + heldCount
        val progRatio = if (totalEval > 0) progCount.toDouble() / totalEval else 0.55

        var progressScore = (adherencePercent * 0.55 + progRatio * 45.0).roundToInt().coerceIn(0, 100)
        if (avgRir != null) {
            progressScore = when {
                avgRir in 1.0..2.8 -> min(100, progressScore + 6)
                avgRir < 0.8 -> max(0, progressScore - 6) // grinding near failure
                else -> progressScore
            }
        }
        when {
            progressScore >= 78 && adherencePercent >= 75 && recoveryScore >= 65 -> {
                intensityScale *= 1.025
                reasons.add("Стабильный прогресс ($adherencePercent% выполнения): волна усилена (+2.5% к интенсивности).")
            }
            adherencePercent < 55 -> {
                intensityScale *= 0.95
                volumeScale *= 0.90
                reasons.add("Низкая регулярность ($adherencePercent%): мягкий закрепляющий объём.")
            }
            totalEval >= 2 && progCount == 0 && adherencePercent >= 70 && recoveryScore >= 70 -> {
                waveAmplitudeScale *= 1.15
                reasons.add("Застой по весам: усилен контраст между тяжёлыми и лёгкими неделями.")
            }
        }

        val earlyDeloadRecommended = forceCurrentWeekDeload ||
            (recoveryScore < 60 && sportLoad7dUnits >= 700) ||
            (age != null && age >= 55)

        val factors = PeriodizationContextFactors(
            ageYears = age,
            experienceTierLabelRu = expLabelRu,
            experienceMonths = effectiveMonths,
            sportLoad7dUnits = sportLoad7dUnits,
            sportLoadLevelRu = sportLoadLevelRu,
            recoveryScore = recoveryScore,
            recoveryStatusRu = recoveryStatusRu,
            progressScore = progressScore,
            adherencePercent = adherencePercent,
            adaptiveIntensityDelta = round3(intensityScale - 1.0),
            adaptiveVolumeDelta = round2(volumeScale - 1.0),
            earlyDeloadRecommended = earlyDeloadRecommended,
            summaryReasonsRu = reasons.distinct(),
        )

        return ContextModulationResult(
            factors = factors,
            intensityScale = intensityScale.coerceIn(0.80, 1.08),
            volumeScale = volumeScale.coerceIn(0.68, 1.10),
            waveAmplitudeScale = waveAmplitudeScale.coerceIn(0.65, 1.25),
            restShift = restShift.coerceIn(0.0, 0.25),
            rirShift = rirShift.coerceIn(0, 2),
            maxDeloadIntervalWeeks = maxDeloadInterval,
            softenHeavyToMedium = softenHeavyToMedium,
            forceCurrentWeekDeload = forceCurrentWeekDeload,
        )
    }

    private fun goalUndulatingWaveSequence(programType: ProgramType): List<UndulatingWeekBaseSpec> =
        when (programType) {
            ProgramType.STRENGTH -> listOf(
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.MEDIUM,
                    phase = MesocyclePhase.ACCUMULATION,
                    volumeMultiplier = 1.0,
                    intensityOffsetScale = 0.0,
                    repShift = 0,
                    restMultiplier = 1.0,
                    targetRirDelta = 0,
                    titleSuffixRu = "Средняя (Силовая база)",
                    notesRu = "Целевой рабочий диапазон 3–6 повт., отработка техники с полным контролем.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.HEAVY,
                    phase = MesocyclePhase.REALIZATION,
                    volumeMultiplier = 0.85,
                    intensityOffsetScale = 1.5,
                    repShift = -1,
                    restMultiplier = 1.20,
                    targetRirDelta = -1,
                    titleSuffixRu = "Тяжёлая (Пик силы)",
                    notesRu = "Субмаксимальные веса 85–92%, меньше повторений и длинный отдых для ЦНС.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.LIGHT,
                    phase = MesocyclePhase.STEADY,
                    volumeMultiplier = 0.90,
                    intensityOffsetScale = -1.8,
                    repShift = 2,
                    restMultiplier = 0.90,
                    targetRirDelta = 1,
                    titleSuffixRu = "Лёгкая (Скорость и восстановление)",
                    notesRu = "Взрывная концентрическая фаза с лёгким весом для снятия осевой усталости.",
                ),
            )

            ProgramType.HYPERTROPHY -> listOf(
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.MEDIUM,
                    phase = MesocyclePhase.INTENSIFICATION,
                    volumeMultiplier = 1.02,
                    intensityOffsetScale = 0.0,
                    repShift = 0,
                    restMultiplier = 1.0,
                    targetRirDelta = 0,
                    titleSuffixRu = "Средняя (Рабочий объём)",
                    notesRu = "Базовый гипертрофийный диапазон 8–12 повт. с контролируемым RIR.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.HEAVY,
                    phase = MesocyclePhase.REALIZATION,
                    volumeMultiplier = 0.94,
                    intensityOffsetScale = 1.2,
                    repShift = -2,
                    restMultiplier = 1.15,
                    targetRirDelta = -1,
                    titleSuffixRu = "Тяжёлая (Механический натяг)",
                    notesRu = "Повышенный рабочий вес и плотный силовой стимул (6–9 повт.).",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.LIGHT,
                    phase = MesocyclePhase.ACCUMULATION,
                    volumeMultiplier = 1.12,
                    intensityOffsetScale = -1.8,
                    repShift = 3,
                    restMultiplier = 0.85,
                    targetRirDelta = 1,
                    titleSuffixRu = "Лёгкая (Метаболический памп)",
                    notesRu = "Лёгкие веса с увеличенным числом повторов (+3) и коротким отдыхом.",
                ),
            )

            ProgramType.ENDURANCE -> listOf(
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.LIGHT,
                    phase = MesocyclePhase.STEADY,
                    volumeMultiplier = 0.86,
                    intensityOffsetScale = -2.0,
                    repShift = 0,
                    restMultiplier = 1.10,
                    targetRirDelta = 1,
                    titleSuffixRu = "Лёгкая (Аэробная база)",
                    notesRu = "Щадящая плотность для адаптации связок и дыхательного ритма.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.MEDIUM,
                    phase = MesocyclePhase.ACCUMULATION,
                    volumeMultiplier = 1.0,
                    intensityOffsetScale = 0.0,
                    repShift = 1,
                    restMultiplier = 0.95,
                    targetRirDelta = 0,
                    titleSuffixRu = "Средняя (Рабочая плотность)",
                    notesRu = "Устойчивая силовая выносливость с контролируемыми паузами отдыха.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.HEAVY,
                    phase = MesocyclePhase.INTENSIFICATION,
                    volumeMultiplier = 1.16,
                    intensityOffsetScale = 0.9,
                    repShift = 2,
                    restMultiplier = 0.80,
                    targetRirDelta = -1,
                    titleSuffixRu = "Тяжёлая (Высокая плотность)",
                    notesRu = "Максимальный объём и сокращённый отдых для порога выносливости.",
                ),
            )

            ProgramType.GPP -> listOf(
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.MEDIUM,
                    phase = MesocyclePhase.INTENSIFICATION,
                    volumeMultiplier = 1.0,
                    intensityOffsetScale = 0.0,
                    repShift = 0,
                    restMultiplier = 1.0,
                    targetRirDelta = 0,
                    titleSuffixRu = "Средняя (Функциональный тонус)",
                    notesRu = "Сбалансированная работа всего тела, кора и базовых движений.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.LIGHT,
                    phase = MesocyclePhase.ACCUMULATION,
                    volumeMultiplier = 0.90,
                    intensityOffsetScale = -1.8,
                    repShift = 2,
                    restMultiplier = 0.90,
                    targetRirDelta = 1,
                    titleSuffixRu = "Лёгкая (Техника и мобильность)",
                    notesRu = "Сниженная нагрузка на суставы, акцент на амплитуду и стабильность.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.HEAVY,
                    phase = MesocyclePhase.REALIZATION,
                    volumeMultiplier = 1.06,
                    intensityOffsetScale = 1.1,
                    repShift = -1,
                    restMultiplier = 1.05,
                    targetRirDelta = 0,
                    titleSuffixRu = "Тяжёлая (Силовой ОФП-стимул)",
                    notesRu = "Повышение рабочего отягощения в базовых многосуставных движениях.",
                ),
            )

            ProgramType.EXPLOSIVE_POWER -> listOf(
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.MEDIUM,
                    phase = MesocyclePhase.ACCUMULATION,
                    volumeMultiplier = 1.0,
                    intensityOffsetScale = -0.4,
                    repShift = 0,
                    restMultiplier = 1.10,
                    targetRirDelta = 0,
                    titleSuffixRu = "Средняя (Скоростно-силовая)",
                    notesRu = "Контрастная мощность: резкий срыв, свежая нервная система (RIR 2–3).",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.HEAVY,
                    phase = MesocyclePhase.REALIZATION,
                    volumeMultiplier = 0.88,
                    intensityOffsetScale = 1.3,
                    repShift = -1,
                    restMultiplier = 1.25,
                    targetRirDelta = 0,
                    titleSuffixRu = "Тяжёлая (Силовая мощность)",
                    notesRu = "Тяжёлая база для рекрутирования быстрых волокон без закисления и отказа.",
                ),
                UndulatingWeekBaseSpec(
                    tier = WeekLoadTier.LIGHT,
                    phase = MesocyclePhase.STEADY,
                    volumeMultiplier = 0.90,
                    intensityOffsetScale = -3.0,
                    repShift = 0,
                    restMultiplier = 1.15,
                    targetRirDelta = 1,
                    titleSuffixRu = "Лёгкая (Баллистика и скорость)",
                    notesRu = "Лёгкие веса (70–75%) с максимальным взрывным ускорением в каждом повторе.",
                ),
            )
        }

    fun computeMesocycleWeeks(
        plan: ProgramEnginePlan,
        userContext: UndulatingUserContext? = null,
    ): List<MesocycleWeekPrescription> {
        val cfg = plan.periodization
        val totalWeeks = cfg.cycleWeeks.coerceIn(3, 12)
        val modulation = userContext?.let { evaluateContextModulation(it, program = null) }
        val configuredDeload = cfg.deloadEveryWeeks.coerceIn(0, 8)
        val deloadEvery = when {
            configuredDeload == 0 -> 0
            modulation?.maxDeloadIntervalWeeks != null -> min(configuredDeload, modulation.maxDeloadIntervalWeeks)
            else -> configuredDeload
        }
        val baseWaveFrac = cfg.intensityWavePercent.coerceIn(2, 12) / 100.0
        val waveFrac = baseWaveFrac * (modulation?.waveAmplitudeScale ?: 1.0)
        val baseRir = ((plan.progression.targetRirMin + plan.progression.targetRirMax) / 2.0)
            .roundToInt()
            .coerceIn(1, 4)

        val waveSequence = goalUndulatingWaveSequence(plan.programType)
        var nonDeloadIdx = 0
        var lastDeloadWeek = -10

        return (1..totalWeeks).map { week ->
            val isPeriodicDeload = when {
                cfg.type == PeriodizationType.NONE -> false
                cfg.type == PeriodizationType.UNDULATING -> {
                    val forcedNow = modulation?.forceCurrentWeekDeload == true && week == cfg.currentWeek
                    val periodicHit = deloadEvery >= 3 && week % deloadEvery == 0
                    val endCycleHit = totalWeeks >= 4 && week == totalWeeks && (week - lastDeloadWeek) >= 2
                    forcedNow || periodicHit || endCycleHit
                }
                else -> deloadEvery >= 3 && (
                    week % deloadEvery == 0 ||
                        (week == totalWeeks && totalWeeks >= 4)
                    )
            }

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
                    loadTier = WeekLoadTier.MEDIUM,
                )
            }

            if (isPeriodicDeload) {
                lastDeloadWeek = week
                val deloadVol = when (plan.programType) {
                    ProgramType.EXPLOSIVE_POWER -> 0.58
                    ProgramType.STRENGTH -> 0.60
                    else -> 0.65
                }
                val deloadInt = when (plan.programType) {
                    ProgramType.EXPLOSIVE_POWER -> 0.74
                    ProgramType.ENDURANCE -> 0.80
                    else -> 0.85
                }
                val adaptNote = if (modulation?.forceCurrentWeekDeload == true && week == cfg.currentWeek) {
                    "Досрочная разгрузка по текущему восстановлению и нагрузке"
                } else {
                    modulation?.factors?.summaryReasonsRu?.firstOrNull()
                }
                return@map MesocycleWeekPrescription(
                    weekNumber = week,
                    phase = MesocyclePhase.DELOAD,
                    volumeMultiplier = deloadVol,
                    intensityMultiplier = deloadInt,
                    repShift = 0,
                    restMultiplier = 0.90,
                    targetRir = 4,
                    isDeload = true,
                    headlineRu = "Неделя $week • Разгрузка",
                    notesRu = "Снижение рабочих подходов на ${((1.0 - deloadVol) * 100).roundToInt()}% и веса до ${(deloadInt * 100).roundToInt()}% для суперкомпенсации и восстановления ЦНС.",
                    loadTier = WeekLoadTier.DELOAD,
                    adaptationNoteRu = adaptNote,
                )
            }

            val nonDeloadProgress = if (totalWeeks > 1) {
                (week - 1).toDouble() / (totalWeeks - 1).toDouble()
            } else {
                0.0
            }

            when (cfg.type) {
                PeriodizationType.LINEAR -> {
                    val intensityMult = (0.95 + nonDeloadProgress * (waveFrac * 2.2)) * (modulation?.intensityScale ?: 1.0)
                    val volumeMult = (1.05 - nonDeloadProgress * 0.15) * (modulation?.volumeScale ?: 1.0)
                    val repShift = if (nonDeloadProgress >= 0.65) -2 else if (nonDeloadProgress >= 0.35) -1 else 0
                    val phase = when {
                        nonDeloadProgress < 0.4 -> MesocyclePhase.ACCUMULATION
                        nonDeloadProgress < 0.8 -> MesocyclePhase.INTENSIFICATION
                        else -> MesocyclePhase.REALIZATION
                    }
                    val tier = when (phase) {
                        MesocyclePhase.REALIZATION -> WeekLoadTier.HEAVY
                        MesocyclePhase.INTENSIFICATION -> WeekLoadTier.MEDIUM
                        else -> WeekLoadTier.LIGHT
                    }
                    MesocycleWeekPrescription(
                        weekNumber = week,
                        phase = phase,
                        volumeMultiplier = round2(volumeMult),
                        intensityMultiplier = round3(intensityMult),
                        repShift = repShift,
                        restMultiplier = (if (repShift < 0) 1.1 else 1.0) + (modulation?.restShift ?: 0.0),
                        targetRir = (max(1, baseRir - (if (phase == MesocyclePhase.REALIZATION) 1 else 0)) + (modulation?.rirShift ?: 0)).coerceIn(1, 4),
                        isDeload = false,
                        headlineRu = "Неделя $week • ${phase.labelRu}",
                        notesRu = "Интенсивность ${(intensityMult * 100).roundToInt()}% от базы, плавный рост рабочего веса.",
                        loadTier = tier,
                    )
                }

                PeriodizationType.UNDULATING -> {
                    var spec = waveSequence[nonDeloadIdx % waveSequence.size]
                    nonDeloadIdx += 1

                    var softenedNote: String? = null
                    if (modulation?.softenHeavyToMedium == true && spec.tier == WeekLoadTier.HEAVY) {
                        spec = waveSequence.firstOrNull { it.tier == WeekLoadTier.MEDIUM } ?: spec
                        softenedNote = "Тяжёлая неделя смягчена до Средней с учётом восстановления/спорт-нагрузки"
                    }

                    val rawIntensity = (1.0 + waveFrac * spec.intensityOffsetScale) * (modulation?.intensityScale ?: 1.0)
                    val rawVolume = spec.volumeMultiplier * (modulation?.volumeScale ?: 1.0)
                    val boundedIntensity = rawIntensity.coerceIn(0.72, 1.15)
                    val boundedVolume = rawVolume.coerceIn(0.65, 1.25)
                    val restMult = (spec.restMultiplier + (modulation?.restShift ?: 0.0)).coerceIn(0.75, 1.45)
                    val rir = (baseRir + spec.targetRirDelta + (modulation?.rirShift ?: 0)).coerceIn(1, 4)

                    val adaptSummary = softenedNote ?: modulation?.factors?.summaryReasonsRu?.firstOrNull()

                    MesocycleWeekPrescription(
                        weekNumber = week,
                        phase = spec.phase,
                        volumeMultiplier = round2(boundedVolume),
                        intensityMultiplier = round3(boundedIntensity),
                        repShift = spec.repShift,
                        restMultiplier = round2(restMult),
                        targetRir = rir,
                        isDeload = false,
                        headlineRu = "Неделя $week • ${spec.titleSuffixRu}",
                        notesRu = spec.notesRu,
                        loadTier = spec.tier,
                        adaptationNoteRu = adaptSummary,
                    )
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
                            loadTier = WeekLoadTier.LIGHT,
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
                            loadTier = WeekLoadTier.MEDIUM,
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
                            loadTier = WeekLoadTier.HEAVY,
                        )
                    }
                }

                PeriodizationType.NONE -> error("Handled above")
            }
        }
    }

    fun evaluateCycleState(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        sessions: List<WorkoutSession>,
        customDayStatuses: Map<String, CalendarDayStatus> = emptyMap(),
        globalWeeklySchedule: List<WeeklyScheduleDay> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): CycleEvaluationState {
        val totalWeeks = plan.periodization.cycleWeeks.coerceIn(3, 12)
        val currentWeek = plan.periodization.currentWeek.coerceIn(1, totalWeeks)
        val cycleNumber = plan.periodization.cycleNumber.coerceAtLeast(1)

        val cycleStartDate = DateUtils.parseIsoDateLocal(plan.periodization.startDateIso)
            ?: DateUtils.parseIsoDateLocal(program.createdAt)
            ?: today

        val daysElapsed = max(0L, ChronoUnit.DAYS.between(cycleStartDate, today)).toInt()
        val scheduledPerWeek = max(
            1,
            ProgramAdherenceEngine.resolveScheduledWeekdays(program, plan, globalWeeklySchedule).size,
        )
        val expectedCycleSessions = totalWeeks * scheduledPerWeek

        val cycleCompletedSessions = sessions.count { session ->
            if (session.status != WorkoutSessionStatus.COMPLETED) return@count false
            val matchesProgram = session.programId == program.id ||
                session.programSnapshot?.programId == program.id ||
                (!program.name.isBlank() && (session.programName == program.name || session.programSnapshot?.programName == program.name))
            if (!matchesProgram) return@count false
            val sessDate = DateUtils.parseIsoDateLocal(session.date) ?: return@count false
            !sessDate.isBefore(cycleStartDate) && !sessDate.isAfter(today)
        }

        val minSessionsForTimeCompletion = max(2, (expectedCycleSessions * 0.5).roundToInt())
        val timeElapsedCompleted = daysElapsed >= totalWeeks * 7 && cycleCompletedSessions >= minSessionsForTimeCompletion
        val finalWeekSessionsDone = currentWeek >= totalWeeks &&
            cycleCompletedSessions >= max(1, (expectedCycleSessions * 0.75).roundToInt())
        val allCycleSessionsDone = cycleCompletedSessions >= expectedCycleSessions

        val isCycleCompleted = program.status == ProgramStatus.ACTIVE &&
            plan.periodization.autoAdvanceCycles &&
            (timeElapsedCompleted || finalWeekSessionsDone || allCycleSessionsDone)

        // Advance mesocycle week strictly based on actually completed sessions so missed days/vacations
        // never push the user blindly into a heavier week or premature deload.
        val weekBySessions = if (scheduledPerWeek > 0) {
            ((cycleCompletedSessions / scheduledPerWeek) + 1).coerceIn(1, totalWeeks)
        } else {
            1
        }
        val suggestedNextWeek = max(currentWeek, weekBySessions).coerceIn(1, totalWeeks)

        val completionReason = when {
            !isCycleCompleted -> null
            allCycleSessionsDone -> "Выполнены все $expectedCycleSessions запланированных тренировок цикла №$cycleNumber"
            finalWeekSessionsDone -> "Завершена финальная неделя цикла №$cycleNumber ($cycleCompletedSessions/$expectedCycleSessions тр.)"
            else -> "Истёк срок $totalWeeks-недельного цикла №$cycleNumber ($cycleCompletedSessions завершённых тр.)"
        }

        return CycleEvaluationState(
            cycleNumber = cycleNumber,
            currentWeek = currentWeek,
            totalWeeks = totalWeeks,
            daysElapsed = daysElapsed,
            cycleCompletedSessions = cycleCompletedSessions,
            cycleScheduledExpected = expectedCycleSessions,
            isCycleCompleted = isCycleCompleted,
            suggestedNextWeek = suggestedNextWeek,
            completionReasonRu = completionReason,
        )
    }

    fun buildNextCycle(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        snapshot: StartingWeightSnapshot,
        customDayStatuses: Map<String, CalendarDayStatus> = emptyMap(),
        today: LocalDate = LocalDate.now(),
    ): NextCycleBuildResult {
        val currentCycleNumber = plan.periodization.cycleNumber.coerceAtLeast(1)
        val cycleStartIso = plan.periodization.startDateIso
            ?: program.createdAt.takeIf { it.isNotBlank() }
            ?: DateUtils.formatLocalIsoDate(today)
        val todayIso = DateUtils.formatLocalIsoDate(today)

        val adherence = ProgramAdherenceEngine.computeProgramAdherence(
            program = program,
            plan = plan,
            sessions = snapshot.sessions,
            customDayStatuses = customDayStatuses,
            globalWeeklySchedule = snapshot.weeklySchedule,
            today = today,
        )

        val progressionDays = ProgramProgressionEngine.computeProgramProgressionPlan(
            program = program,
            plan = plan,
            snapshot = snapshot,
            targetWeekNumber = plan.periodization.currentWeek,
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

        val cycleStartLocal = DateUtils.parseIsoDateLocal(cycleStartIso) ?: today
        val cycleSessions = snapshot.sessions.filter { sess ->
            if (sess.status != WorkoutSessionStatus.COMPLETED) return@filter false
            val matches = sess.programId == program.id ||
                sess.programSnapshot?.programId == program.id ||
                (!program.name.isBlank() && (sess.programName == program.name || sess.programSnapshot?.programName == program.name))
            val d = DateUtils.parseIsoDateLocal(sess.date)
            matches && d != null && !d.isBefore(cycleStartLocal) && !d.isAfter(today)
        }
        val totalVolume = cycleSessions.sumOf { it.totalVolumeKg }
        val prCount = cycleSessions.sumOf { it.personalRecords.size }
        val avgRir = cycleSessions
            .flatMap { it.exercises }
            .flatMap { it.sets }
            .filter { it.completed && it.setType != SetType.WARMUP }
            .mapNotNull { SetEffortMath.resolveEffectiveRir(it.rir, it.rpe) }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.let { (it * 10.0).roundToInt() / 10.0 }
        val avgWellbeing = cycleSessions
            .mapNotNull { AdaptiveLoadEngine.resolveSessionWellbeing(it).score }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.let { (it * 10.0).roundToInt() / 10.0 }

        val userContext = UndulatingUserContext(
            age = snapshot.profile?.age?.takeIf { it > 0 },
            experience = snapshot.userParameters?.level ?: snapshot.profile?.experienceLevel,
            trainingExperienceMonths = snapshot.userParameters?.trainingExperienceMonths
                ?: snapshot.profile?.trainingExperienceMonths,
            workoutSessions = snapshot.sessions,
            sportSessions = snapshot.sportSessions,
            checkins = snapshot.checkins,
            adherencePercent = adherence.adherencePercent,
            progressedExercisesCount = progressedCount,
            heldExercisesCount = heldCount,
            now = today,
        )
        val modulation = evaluateContextModulation(userContext, program)
        val factors = modulation.factors

        val sportLoadTotalInCycle = snapshot.sportSessions.mapNotNull {
            val item = AdaptiveLoadEngine.normalizeSportSessionLoad(it, today) ?: return@mapNotNull null
            val d = DateUtils.parseIsoDateLocal(item.date) ?: return@mapNotNull null
            if (!d.isBefore(cycleStartLocal) && !d.isAfter(today)) item.normalizedUnits else null
        }.sum()

        // Decide next cycle structure
        val adjustments = mutableListOf<String>()
        val prevCycleWeeks = plan.periodization.cycleWeeks.coerceIn(3, 12)
        val prevWave = plan.periodization.intensityWavePercent.coerceIn(3, 10)
        val age = factors.ageYears

        val nextCycleWeeks: Int
        val nextDeloadEvery: Int
        val nextWavePercent: Int
        val outcomeLabelRu: String

        when {
            factors.recoveryScore < 55 || (age != null && age >= 55) || factors.sportLoad7dUnits >= 900 -> {
                nextCycleWeeks = 4
                nextDeloadEvery = if (factors.recoveryScore < 45 || (age != null && age >= 55)) 3 else 4
                nextWavePercent = max(3, prevWave - 1)
                outcomeLabelRu = "Восстановительный переход"
                adjustments.add("Сформирован 4-недельный цикл с ранней разгрузкой (восст. ${factors.recoveryScore}/100)")
            }
            adherence.adherencePercent >= 80 && progressedCount >= heldCount && factors.recoveryScore >= 68 -> {
                nextCycleWeeks = prevCycleWeeks.coerceIn(4, 6)
                nextDeloadEvery = nextCycleWeeks
                nextWavePercent = min(8, prevWave + 1)
                outcomeLabelRu = "Успешный прогресс"
                adjustments.add("Веса и ориентиры обновлены по результатам ($progressedCount упр. с прогрессом)")
                adjustments.add("Амплитуда волны повышена до ±$nextWavePercent%")
            }
            adherence.adherencePercent < 60 -> {
                nextCycleWeeks = 4
                nextDeloadEvery = 4
                nextWavePercent = 4
                outcomeLabelRu = "Стабилизация ритма"
                adjustments.add("Компактный 4-недельный цикл для выравнивания регулярности (${adherence.adherencePercent}%)")
            }
            else -> {
                nextCycleWeeks = prevCycleWeeks.coerceIn(4, 6)
                nextDeloadEvery = if (age != null && age >= 45) min(nextCycleWeeks, 4) else nextCycleWeeks
                nextWavePercent = prevWave
                outcomeLabelRu = "Плановый переход"
                adjustments.add("Волновая структура сохранена с перерасчётом целевых весов на Неделю 1")
            }
        }
        factors.summaryReasonsRu.forEach { reason ->
            if (reason !in adjustments) adjustments.add(reason)
        }

        val summary = CycleResultSummary(
            cycleNumber = currentCycleNumber,
            startDateIso = cycleStartIso,
            endDateIso = todayIso,
            programType = plan.programType,
            plannedWeeks = prevCycleWeeks,
            completedWorkouts = cycleSessions.size,
            scheduledWorkouts = max(1, adherence.scheduledCount),
            adherencePercent = adherence.adherencePercent,
            totalVolumeKg = totalVolume,
            personalRecordsCount = prCount,
            progressedExercisesCount = progressedCount,
            heldExercisesCount = heldCount,
            avgSessionRir = avgRir,
            avgWellbeingScore = avgWellbeing,
            sportLoadUnitsTotal = sportLoadTotalInCycle,
            recoveryScore = factors.recoveryScore,
            outcomeLabelRu = outcomeLabelRu,
            nextCycleAdjustmentsRu = adjustments,
        )

        val nextPeriodizationType = if (plan.periodization.type == PeriodizationType.NONE) {
            PeriodizationType.NONE
        } else {
            PeriodizationType.UNDULATING
        }

        val nextPlan = plan.copy(
            periodization = plan.periodization.copy(
                type = nextPeriodizationType,
                cycleWeeks = nextCycleWeeks,
                deloadEveryWeeks = nextDeloadEvery,
                currentWeek = 1,
                startDateIso = todayIso,
                intensityWavePercent = nextWavePercent,
                cycleNumber = currentCycleNumber + 1,
            ),
            lastAppliedWeek = 1,
            updatedAtMs = System.currentTimeMillis(),
            lastCycleEvaluation = summary,
            cycleHistory = (plan.cycleHistory + summary).takeLast(12),
            lastAdaptationFactors = factors,
        )

        // Update baseline weights safely if athlete recovered & adhered well; otherwise hold/soften slightly
        val progressedBaseline = if (adherence.adherencePercent >= 65 && factors.recoveryScore >= 55) {
            ProgramProgressionEngine.applyProgressionToProgram(
                program = program,
                plan = nextPlan.copy(
                    periodization = nextPlan.periodization.copy(currentWeek = 1),
                ),
                snapshot = snapshot,
                targetWeekNumber = 1,
                now = today,
            )
        } else {
            program
        }

        val week1AppliedDays = applyWeekPeriodizationToDays(
            days = progressedBaseline.workouts,
            plan = nextPlan,
            weekNumber = 1,
            equipmentList = snapshot.equipmentList,
            customExercises = snapshot.customExercises,
            userContext = userContext,
        )

        val nextProgram = progressedBaseline.copy(
            workouts = week1AppliedDays,
            iterationCount = program.iterationCount + 1,
        )

        return NextCycleBuildResult(
            updatedProgram = nextProgram,
            updatedPlan = nextPlan,
            summary = summary,
        )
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
                    ProgramType.EXPLOSIVE_POWER -> if (isCompound) ex.sets.coerceIn(3, 5) else ex.sets.coerceIn(2, 4)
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
        userContext: UndulatingUserContext? = null,
    ): List<ProgramWorkoutDay> {
        val weeks = computeMesocycleWeeks(plan, userContext)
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
                    "Разгрузка (нед. ${prescription.weekNumber}): ${(prescription.volumeMultiplier * 100).roundToInt()}% объёма, RIR ${prescription.targetRir}"
                } else {
                    "${prescription.loadTier.labelRu} неделя (${prescription.weekNumber}): RIR ${prescription.targetRir}"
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
                ProgramType.EXPLOSIVE_POWER -> 5..8
            }
        }
        return when (programType) {
            ProgramType.STRENGTH -> if (isCompound) 3..6 else 6..8
            ProgramType.HYPERTROPHY -> if (isCompound) 6..10 else 10..14
            ProgramType.ENDURANCE -> if (isCompound) 12..16 else 15..20
            ProgramType.GPP -> if (isCompound) 8..12 else 12..16
            ProgramType.EXPLOSIVE_POWER -> if (isCompound) 3..5 else 5..8
        }
    }

    fun defaultRestSecondsFor(programType: ProgramType, isCompound: Boolean): Int = when (programType) {
        ProgramType.STRENGTH -> if (isCompound) 180 else 120
        ProgramType.HYPERTROPHY -> if (isCompound) 105 else 75
        ProgramType.ENDURANCE -> if (isCompound) 60 else 45
        ProgramType.GPP -> if (isCompound) 90 else 60
        ProgramType.EXPLOSIVE_POWER -> if (isCompound) 150 else 90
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
