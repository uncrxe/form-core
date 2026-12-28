package com.formcore.core.domain

import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import kotlin.math.roundToInt

enum class WellbeingFreshnessStatus {
    NONE,
    FRESH,
    STALE,
}

data class StalePainArea(
    val areaType: String, // "general" | "muscle"
    val zoneKey: String,
    val rawKey: String,
    val level: Int,
    val recordedDate: String,
    val daysAgo: Int,
    val isUnknownZone: Boolean = false,
)

data class SafetyCheckInput(
    val age: Int? = null,
    val targetMuscle: String? = null,
    val painByMuscle: Map<String, Int>? = null,
    val generalPainLevel: Int? = null,
    val daysSinceLastSession: Int? = null,
    val hadRepDropRecently: Boolean = false,
    val proposedWeightKg: Double? = null,
    val previousBestWeightKg: Double? = null,
    val hasInvalidWellbeingInput: Boolean = false,
    val minPlateStepKg: Double = 0.0,
)

data class SafetyEvaluation(
    val allowWeightIncrease: Boolean,
    val allowFailureSets: Boolean = false,
    val conservativeMode: Boolean,
    val requiresUserConfirmation: Boolean,
    val vetoReasons: List<String>,
    val advisories: List<String>,
    val wellbeingFreshnessStatus: WellbeingFreshnessStatus = WellbeingFreshnessStatus.NONE,
    val requiresWellbeingUpdate: Boolean = false,
    val stalePainAreas: List<StalePainArea> = emptyList(),
)

object HealthRestrictionPresets {
    const val NO_AXIAL_SPINE_LOAD = "Без осевой нагрузки на позвоночник"
    const val PROTECT_KNEES = "Беречь коленные суставы"
    const val PROTECT_SHOULDERS = "Беречь плечевые суставы"
    const val NO_DEEP_BENDS_OR_ARCHES = "Без глубоких наклонов и прогибов"
    const val AVOID_SHARP_JUMPS = "Избегать резких прыжков"

    val ALL: List<String> = listOf(
        NO_AXIAL_SPINE_LOAD,
        PROTECT_KNEES,
        PROTECT_SHOULDERS,
        NO_DEEP_BENDS_OR_ARCHES,
        AVOID_SHARP_JUMPS,
    )
}

data class SafetyUserContext(
    val age: Int? = null,
    val excludedExercises: List<String> = emptyList(),
    val healthRestrictions: List<String> = emptyList(),
    val painByMuscle: Map<String, Int>? = null,
    val generalPainLevel: Int? = null,
    val daysSinceLastSession: Int? = null,
    val hadRepDropRecently: Boolean = false,
    val wellbeingFreshnessStatus: WellbeingFreshnessStatus = WellbeingFreshnessStatus.NONE,
    val requiresWellbeingUpdate: Boolean = false,
    val stalePainAreas: List<StalePainArea> = emptyList(),
    val hasInvalidWellbeingInput: Boolean = false,
)

data class ExerciseSafetyCandidate(
    val exerciseId: String? = null,
    val name: String,
    val targetMuscle: String? = null,
    val secondaryMuscles: List<String> = emptyList(),
    val requiredEquipment: String? = null,
    val isBodyweight: Boolean? = null,
    val targetWeight: Double? = null,
)

data class ExerciseSafetyDecision(
    val allowed: Boolean,
    val blockedByExclusion: Boolean,
    val blockedByHealthRestriction: Boolean,
    val blockedByPain: Boolean,
    val blockedByAge: Boolean,
    val blockedByWeight: Boolean = false,
    val matchedRestrictions: List<String>,
    val vetoReasons: List<String>,
    val advisories: List<String>,
    val conservativeMode: Boolean,
    val allowFailureSets: Boolean = false,
    val wellbeingFreshnessStatus: WellbeingFreshnessStatus = WellbeingFreshnessStatus.NONE,
    val requiresWellbeingUpdate: Boolean = false,
    val stalePainAreas: List<StalePainArea> = emptyList(),
)

data class BlockedExerciseSafetyItem(
    val index: Int,
    val exercise: ExerciseSafetyCandidate,
    val decision: ExerciseSafetyDecision,
)

data class WorkoutLaunchSafetyEvaluation(
    val allowed: Boolean,
    val conservativeMode: Boolean,
    val allowFailureSets: Boolean = false,
    val blockedExercises: List<BlockedExerciseSafetyItem>,
    val safeExercises: List<ExerciseSafetyCandidate>,
    val vetoReasons: List<String>,
    val advisories: List<String>,
    val wellbeingFreshnessStatus: WellbeingFreshnessStatus = WellbeingFreshnessStatus.NONE,
    val requiresWellbeingUpdate: Boolean = false,
    val stalePainAreas: List<StalePainArea> = emptyList(),
)

data class SafetyStorageSnapshot(
    val profile: UserProfile? = null,
    val userParameters: UserFitnessParameters? = null,
    val checkins: List<WellbeingCheckin> = emptyList(),
    val sessions: List<WorkoutSession> = emptyList(),
    val activeDraft: WorkoutSession? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
)

data class ExerciseWeightCheckResult(
    val evaluation: SafetyEvaluation,
    val allowed: Boolean,
    val requiresUserConfirmation: Boolean,
    val canOverrideWithConfirmation: Boolean,
    val baselineBestWeightKg: Double,
    val vetoReasons: List<String>,
    val advisories: List<String>,
    val conservativeMode: Boolean,
    val comparisonBaseWeightKg: Double = baselineBestWeightKg,
)

private data class ResolvedPainZoneState(
    val level: Int,
    val recordedDate: String,
    val createdAt: Long,
    val daysAgo: Int,
    val rawKey: String,
    val zoneKey: String,
    val isUnknownZone: Boolean,
    val invalid: Boolean,
)

data class ResolvedWellbeingPainState(
    val generalPainLevel: Int?,
    val painByMuscle: Map<String, Int>?,
    val wellbeingFreshnessStatus: WellbeingFreshnessStatus,
    val requiresWellbeingUpdate: Boolean,
    val stalePainAreas: List<StalePainArea>,
    val hasInvalidWellbeingInput: Boolean,
)

data class ExerciseProgressionStats(
    val previousBestWeightKg: Double,
    val inProgressBestWeightKg: Double,
    val hadRepDropRecently: Boolean,
    val daysSinceLastExerciseSession: Int?,
)

object SafetyGuard {
    private val POSITIONAL_ID_REGEX = Regex("^ex_\\d+(_\\d+)?$", RegexOption.IGNORE_CASE)

    fun normalizeSafetyToken(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().lowercase().replace('ё', 'е').replace(Regex("\\s+"), " ")
    }

    private fun isPositionalIdPure(rawId: String?): Boolean {
        if (rawId.isNullOrBlank()) return true
        return POSITIONAL_ID_REGEX.matches(rawId.trim())
    }

    fun evaluateSafetyGuard(input: SafetyCheckInput): SafetyEvaluation {
        val vetoReasons = mutableListOf<String>()
        val advisories = mutableListOf<String>()
        var requiresUserConfirmation = false

        val isInvalidAge = input.age != null && input.age < 0
        val conservativeMode = CoreMath.isConservativeAgeMode(input.age)
        if (isInvalidAge) {
            vetoReasons.add(
                "Некорректное значение возраста во входных данных — автоматическое повышение нагрузки заблокировано.",
            )
        } else if (conservativeMode) {
            if (input.age == null || input.age <= 0) {
                advisories.add(
                    "Возраст в профиле не указан — включён консервативный режим: без проверки максимума, без подходов до отказа и без быстрого роста веса.",
                )
            } else {
                advisories.add(
                    "Возраст ${input.age} лет (< 18) — действует консервативный режим безопасности: приоритет техники, без проверки максимума и без отказных подходов.",
                )
            }
        }

        val minPain = TrainingEngineConfig.Safety.MIN_PAIN_TO_VETO_INCREASE
        var hasPainVeto = false
        var hasInvalidPainInput = input.hasInvalidWellbeingInput

        if (input.generalPainLevel != null) {
            if (input.generalPainLevel < 0) {
                hasInvalidPainInput = true
            } else if (input.generalPainLevel >= minPain) {
                hasPainVeto = true
            }
        }

        val hasRawTarget = !input.targetMuscle.isNullOrBlank()
        val normTargetMuscle = if (hasRawTarget) MuscleNormalizer.normalizeMuscleKeyPure(input.targetMuscle) else null
        val isTargetUnknown = hasRawTarget && normTargetMuscle == null

        if (isTargetUnknown) {
            advisories.add(
                "Целевая группа мышц \"${input.targetMuscle}\" не распознана — применяется усиленная проверка боли по всем зонам.",
            )
        }

        var hasOtherAreaPainAdvisory = false
        input.painByMuscle?.forEach { (rawKey, rawVal) ->
            if (rawVal < 0) {
                hasInvalidPainInput = true
            } else if (rawVal >= minPain) {
                val normKey = MuscleNormalizer.normalizeMuscleKeyPure(rawKey)
                if (normTargetMuscle == null || normKey == null || normKey == normTargetMuscle) {
                    hasPainVeto = true
                } else {
                    hasOtherAreaPainAdvisory = true
                }
            }
        }

        if (hasInvalidPainInput) {
            vetoReasons.add(
                "Некорректное значение уровня боли во входных данных — автоматическое повышение нагрузки заблокировано.",
            )
        }

        if (hasPainVeto) {
            vetoReasons.add(
                "Отмечена боль — повышение нагрузки заблокировано. Тренировки при дискомфорте или боли не рекомендуются.",
            )
        } else if (hasOtherAreaPainAdvisory) {
            advisories.add(
                "Отмечена боль в другой мышечной группе — соблюдайте осторожность и снижайте нагрузку при дискомфорте.",
            )
        }

        if (input.daysSinceLastSession != null) {
            if (input.daysSinceLastSession < 0) {
                vetoReasons.add(
                    "Некорректное количество дней с последней тренировки — автоматическое повышение веса заблокировано.",
                )
            } else if (input.daysSinceLastSession > TrainingEngineConfig.Progression.BREAK_DAYS_THRESHOLD) {
                vetoReasons.add(
                    "Перерыв составил ${input.daysSinceLastSession} дн. (> ${TrainingEngineConfig.Progression.BREAK_DAYS_THRESHOLD} дн.) — повышение веса заблокировано до плавного возвращения в режим.",
                )
            }
        }

        if (input.hadRepDropRecently) {
            vetoReasons.add(
                "Зафиксировано снижение повторений — повышение веса временно заблокировано, приоритет восстановлению и стабилизации результата.",
            )
        }

        val hasProposed = input.proposedWeightKg != null
        val hasPrevBest = input.previousBestWeightKg != null
        val proposedInvalid = hasProposed && (!input.proposedWeightKg!!.isFinite() || input.proposedWeightKg <= 0.0)
        val prevInvalid = hasPrevBest && (!input.previousBestWeightKg!!.isFinite() || input.previousBestWeightKg <= 0.0)

        if (proposedInvalid || prevInvalid) {
            vetoReasons.add(
                "Некорректное значение рабочего веса (ожидается конечное положительное число) — повышение веса заблокировано.",
            )
        } else if (hasProposed != hasPrevBest) {
            vetoReasons.add(
                "Недостаточно данных о базовом и предлагаемом весе для проверки шага прогрессии — автоматическое повышение заблокировано.",
            )
        } else if (hasProposed && hasPrevBest && input.proposedWeightKg!! > input.previousBestWeightKg!!) {
            val ratio = input.proposedWeightKg / input.previousBestWeightKg
            if (ratio >= TrainingEngineConfig.Progression.ANOMALOUS_WEIGHT_JUMP_RATIO) {
                requiresUserConfirmation = true
                vetoReasons.add(
                    "Введён аномально высокий скачок веса (${input.previousBestWeightKg} → ${input.proposedWeightKg} кг) — требуется ручное подтверждение пользователя.",
                )
            } else if (ratio - 1.0 > TrainingEngineConfig.Progression.MAX_WEIGHT_STEP_RATIO) {
                val deltaKg = input.proposedWeightKg - input.previousBestWeightKg
                val isSingleMinimalStep = input.minPlateStepKg > 0.0 &&
                    deltaKg <= input.minPlateStepKg + 1e-6 &&
                    ratio - 1.0 <= 0.08
                if (!isSingleMinimalStep) {
                    val pct = ((ratio - 1.0) * 100.0).roundToInt()
                    vetoReasons.add(
                        if (conservativeMode) {
                            "Консервативный режим: повышение веса на $pct% превышает безопасный шаг (~5%) — автоматическое повышение заблокировано."
                        } else {
                            "Повышение веса на $pct% превышает безопасный шаг (~5%) — автоматическое повышение заблокировано."
                        },
                    )
                }
            }
        }

        return SafetyEvaluation(
            allowWeightIncrease = vetoReasons.isEmpty(),
            allowFailureSets = false,
            conservativeMode = conservativeMode,
            requiresUserConfirmation = requiresUserConfirmation,
            vetoReasons = vetoReasons,
            advisories = advisories,
        )
    }

    fun matchesExcludedExercise(exercise: ExerciseSafetyCandidate, excludedExercises: List<String>?): Boolean {
        if (excludedExercises.isNullOrEmpty()) return false
        val normName = normalizeSafetyToken(exercise.name)
        val normId = normalizeSafetyToken(exercise.exerciseId)
        return excludedExercises.any { rawExcluded ->
            val token = normalizeSafetyToken(rawExcluded)
            if (token.isEmpty()) return@any false
            if (normName.isNotEmpty() && normName == token) return@any true
            if (normId.isNotEmpty() && normId == token) return@any true
            token.length >= 4 && normName.isNotEmpty() && normName.contains(token)
        }
    }

    private fun isBarbellOrLoadedAxialExercise(
        normName: String,
        normId: String,
        requiredEquipment: String?,
    ): Boolean {
        val eq = requiredEquipment?.trim()?.lowercase()
        val isBarbell = eq == "barbell"
        val isMachine = eq == "gym_machines"

        if (
            normName.contains("становая тяга") ||
            normName.contains("deadlift") ||
            normName.contains("румынская тяга") ||
            normName.contains("good morning") ||
            normName.contains("армейский жим") ||
            normName.contains("приседания со штангой") ||
            normName.contains("фронтальные приседания") ||
            normName.contains("приседания с паузой") ||
            normName.contains("приседания в смите") ||
            normName.contains("гакк-приседания") ||
            normName.contains("жим штанги стоя") ||
            normName.contains("жим гантелей стоя") ||
            normName.contains("тяга штанги в наклоне") ||
            normName.contains("шраги со штангой") ||
            normId.contains("barbell_back_squats") ||
            normId.contains("barbell_front_squats") ||
            normId.contains("smith_machine_squats") ||
            normId.contains("pause_squats") ||
            normId.contains("hack_squats") ||
            normId.contains("romanian_deadlift") ||
            normId.contains("good_morning") ||
            normId.contains("barbell_overhead_press_standing") ||
            normId.contains("dumbbell_shoulder_press_standing") ||
            normId.contains("barbell_row_bent_over") ||
            normId.contains("shrugs_barbell")
        ) {
            return true
        }

        if (isBarbell && (normName.contains("присед") || normName.contains("тяга") || normName.contains("стоя"))) {
            if (!normName.contains("лежа") && !normName.contains("наклонной скамье") && !normName.contains("сгибания")) {
                return true
            }
        }

        if (isMachine && normName.contains("присед")) {
            return true
        }

        return false
    }

    private fun isPlyometricJumpExercise(normName: String, normId: String): Boolean {
        if (normName.contains("без прыжка") || normId.contains("no_jump")) {
            return false
        }
        return normName.contains("прыж") ||
            normName.contains("выпрыгиван") ||
            normName.contains("скакалк") ||
            normName.contains("джампинг") ||
            normName.contains("jumping") ||
            normName.contains("бёрпи") ||
            normName.contains("берпи") ||
            normName.contains("бег на месте") ||
            normName.contains("высокое поднятие коленей") ||
            normId.contains("jump") ||
            normId.contains("burpee") ||
            normId.contains("jogging") ||
            normId.contains("high_knees")
    }

    private fun isKneeLoadingExercise(normName: String, normId: String): Boolean {
        if (
            normName.contains("присед") ||
            normName.contains("squat") ||
            normName.contains("выпад") ||
            normName.contains("lunge") ||
            normName.contains("болгарск") ||
            normName.contains("жим ногами") ||
            normName.contains("leg press") ||
            normName.contains("разгибание ног") ||
            normName.contains("шаги на платформу") ||
            normName.contains("step_ups") ||
            normName.contains("стульчик у стены") ||
            normName.contains("выпрыгиван") ||
            normId.contains("squat") ||
            normId.contains("lunge") ||
            normId.contains("leg_press") ||
            normId.contains("leg_extensions") ||
            normId.contains("step_ups")
        ) {
            return true
        }
        return isPlyometricJumpExercise(normName, normId)
    }

    private fun isShoulderLoadingExercise(
        normName: String,
        normId: String,
        normPrimaryMuscle: MuscleGroup?,
    ): Boolean {
        if (
            normPrimaryMuscle == MuscleGroup.SHOULDERS ||
            normPrimaryMuscle == MuscleGroup.FRONT_DELTS ||
            normPrimaryMuscle == MuscleGroup.SIDE_DELTS
        ) {
            return true
        }
        return normName.contains("армейский жим") ||
            normName.contains("жим гантелей сидя") ||
            normName.contains("жим гантелей стоя") ||
            normName.contains("жим штанги стоя") ||
            normName.contains("жим штанги сидя") ||
            normName.contains("тяга штанги к подбородку") ||
            normName.contains("махи гантелями") ||
            normName.contains("подъем гантелей перед собой") ||
            normName.contains("подъем диска перед собой") ||
            normName.contains("отжимания на брусьях") ||
            normName.contains("обратные отжимания") ||
            normName.contains("отжимания уголком") ||
            normName.contains("pike") ||
            normName.contains("из-за головы") ||
            normName.contains("французский жим") ||
            normName.contains("пуловер") ||
            normId.contains("shoulder_press") ||
            normId.contains("overhead_press") ||
            normId.contains("upright_row") ||
            normId.contains("dips") ||
            normId.contains("overhead_dumbbell_tricep") ||
            normId.contains("skull_crusher") ||
            normId.contains("french_press") ||
            normId.contains("pullover")
    }

    private fun isDeepBendOrArchExercise(normName: String, normId: String): Boolean {
        val hasTorsoBend = normName.contains("в наклоне") ||
            normName.contains("боковые наклоны") ||
            normName.contains("наклоны на одной ноге") ||
            normName.contains("наклон корпуса")

        return hasTorsoBend ||
            normName.contains("гиперэкстенз") ||
            normName.contains("становая тяга") ||
            normName.contains("румынская тяга") ||
            normName.contains("good morning") ||
            normName.contains("супермен") ||
            normName.contains("лодочка") ||
            normName.contains("hollow body") ||
            normName.contains("прогиб") ||
            normName.contains("кошка-корова") ||
            normName.contains("кошки-коровы") ||
            normName.contains("собака мордой вниз") ||
            normName.contains("величайшая растяжка") ||
            normName.contains("поза сфинкса") ||
            normId.contains("hyperextension") ||
            normId.contains("romanian_deadlift") ||
            normId.contains("good_morning") ||
            normId.contains("bent_over") ||
            normId.contains("side_bends") ||
            normId.contains("superman") ||
            normId.contains("boat_exercise")
    }

    fun matchesHealthRestrictions(
        exercise: ExerciseSafetyCandidate,
        healthRestrictions: List<String>?,
    ): List<String> {
        if (healthRestrictions.isNullOrEmpty()) return emptyList()
        val normName = normalizeSafetyToken(exercise.name)
        val normId = normalizeSafetyToken(exercise.exerciseId)
        val normPrimary = MuscleNormalizer.normalizeMuscleKeyPure(exercise.targetMuscle)
        val matched = mutableListOf<String>()

        for (rawRestriction in healthRestrictions) {
            val restNorm = normalizeSafetyToken(rawRestriction)
            if (restNorm.isEmpty()) continue

            if ((restNorm.contains("осев") || restNorm.contains("позвоночник")) &&
                isBarbellOrLoadedAxialExercise(normName, normId, exercise.requiredEquipment)
            ) {
                matched.add(rawRestriction)
                continue
            }
            if (restNorm.contains("колен") && isKneeLoadingExercise(normName, normId)) {
                matched.add(rawRestriction)
                continue
            }
            if (restNorm.contains("плеч") && isShoulderLoadingExercise(normName, normId, normPrimary)) {
                matched.add(rawRestriction)
                continue
            }
            if ((restNorm.contains("наклон") || restNorm.contains("прогиб")) &&
                isDeepBendOrArchExercise(normName, normId)
            ) {
                matched.add(rawRestriction)
                continue
            }
            if ((restNorm.contains("прыж") || restNorm.contains("ударн")) &&
                isPlyometricJumpExercise(normName, normId)
            ) {
                matched.add(rawRestriction)
            }
        }
        return matched
    }

    fun evaluateExerciseSafety(
        exercise: ExerciseSafetyCandidate,
        context: SafetyUserContext,
    ): ExerciseSafetyDecision {
        val vetoReasons = mutableListOf<String>()
        val advisories = mutableListOf<String>()

        val baseEval = evaluateSafetyGuard(
            SafetyCheckInput(
                age = context.age,
                targetMuscle = exercise.targetMuscle,
                painByMuscle = context.painByMuscle,
                generalPainLevel = context.generalPainLevel,
                daysSinceLastSession = context.daysSinceLastSession,
                hadRepDropRecently = context.hadRepDropRecently,
                hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
            ),
        )
        advisories.addAll(baseEval.advisories)

        val blockedByAge = context.age != null && context.age < 0
        if (blockedByAge) {
            vetoReasons.add(
                "Некорректное значение возраста в профиле — выполнение упражнений заблокировано до исправления данных.",
            )
        }

        val blockedByExclusion = matchesExcludedExercise(exercise, context.excludedExercises)
        if (blockedByExclusion) {
            vetoReasons.add("Упражнение «${exercise.name}» находится в списке исключённых.")
        }

        val matchedRestrictions = matchesHealthRestrictions(exercise, context.healthRestrictions)
        val blockedByHealthRestriction = matchedRestrictions.isNotEmpty()
        if (blockedByHealthRestriction) {
            vetoReasons.add(
                "Упражнение «${exercise.name}» противоречит ограничению: ${matchedRestrictions.joinToString(", ")}.",
            )
        }

        var blockedByPain = false
        if (context.hasInvalidWellbeingInput) {
            blockedByPain = true
            vetoReasons.add(
                "Обнаружено некорректное значение уровня боли в истории самочувствия — выполнение упражнения заблокировано до подтверждения.",
            )
        }

        val generalPain = context.generalPainLevel
        if (generalPain != null && generalPain >= 3) {
            blockedByPain = true
            vetoReasons.add(
                "Отмечена боль в суставах/связках ($generalPain/10) — упражнение «${exercise.name}» заблокировано Safety Guard.",
            )
        } else if (!context.painByMuscle.isNullOrEmpty()) {
            val normPrimary = MuscleNormalizer.normalizeMuscleKeyPure(exercise.targetMuscle)
            val normSecondaries = exercise.secondaryMuscles.mapNotNull { MuscleNormalizer.normalizeMuscleKeyPure(it) }
            val affectedMuscles = buildSet {
                if (normPrimary != null) add(normPrimary)
                addAll(normSecondaries)
            }
            for ((rawZone, rawLevel) in context.painByMuscle) {
                if (rawLevel < 2) continue
                val normZone = MuscleNormalizer.normalizeMuscleKeyPure(rawZone)
                if (normZone == null || affectedMuscles.isEmpty() || affectedMuscles.contains(normZone)) {
                    blockedByPain = true
                    vetoReasons.add(
                        "Отмечена боль в задействованной группе мышц ($rawLevel/10) — упражнение «${exercise.name}» заблокировано Safety Guard.",
                    )
                    break
                }
            }
        }

        val staleAreas = context.stalePainAreas
        val hasStaleUpdate = context.requiresWellbeingUpdate && staleAreas.isNotEmpty()
        if (hasStaleUpdate) {
            val staleMsg =
                "Отметка о боли не обновлялась более 2 дн. — подтвердите текущее состояние отмеченных областей."
            if (!advisories.contains(staleMsg)) advisories.add(staleMsg)
            if (blockedByPain && !vetoReasons.contains(staleMsg)) vetoReasons.add(staleMsg)
        }

        if (!blockedByPain && baseEval.vetoReasons.isNotEmpty() && !blockedByAge) {
            for (reason in baseEval.vetoReasons) {
                if (!advisories.contains(reason)) advisories.add(reason)
            }
        }

        return ExerciseSafetyDecision(
            allowed = vetoReasons.isEmpty(),
            blockedByExclusion = blockedByExclusion,
            blockedByHealthRestriction = blockedByHealthRestriction,
            blockedByPain = blockedByPain,
            blockedByAge = blockedByAge,
            matchedRestrictions = matchedRestrictions,
            vetoReasons = vetoReasons,
            advisories = advisories,
            conservativeMode = baseEval.conservativeMode,
            allowFailureSets = false,
            wellbeingFreshnessStatus = context.wellbeingFreshnessStatus,
            requiresWellbeingUpdate = hasStaleUpdate,
            stalePainAreas = staleAreas,
        )
    }

    fun evaluateWorkoutLaunchSafety(
        exercises: List<ExerciseSafetyCandidate>,
        context: SafetyUserContext,
    ): WorkoutLaunchSafetyEvaluation {
        val baseEval = evaluateSafetyGuard(
            SafetyCheckInput(
                age = context.age,
                painByMuscle = context.painByMuscle,
                generalPainLevel = context.generalPainLevel,
                daysSinceLastSession = context.daysSinceLastSession,
                hadRepDropRecently = context.hadRepDropRecently,
                hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
            ),
        )

        val vetoSet = LinkedHashSet<String>()
        val advisorySet = LinkedHashSet<String>(baseEval.advisories)
        val blockedExercises = mutableListOf<BlockedExerciseSafetyItem>()
        val safeExercises = mutableListOf<ExerciseSafetyCandidate>()

        if (context.age != null && context.age < 0) {
            vetoSet.add(
                "Некорректное значение возраста в профиле — запуск тренировки заблокирован до исправления данных.",
            )
        }
        if (context.hasInvalidWellbeingInput) {
            vetoSet.add(
                "Обнаружено некорректное значение уровня боли в истории самочувствия — запуск тренировки заблокирован до подтверждения.",
            )
        }
        if (context.generalPainLevel != null && context.generalPainLevel >= 3) {
            vetoSet.add(
                "Отмечена выраженная боль в суставах/связках (${context.generalPainLevel}/10) — тренировка заблокирована Safety Guard.",
            )
        }

        val staleAreas = context.stalePainAreas
        val hasStaleUpdate = context.requiresWellbeingUpdate && staleAreas.isNotEmpty()
        if (hasStaleUpdate) {
            advisorySet.add(
                "Отметка о боли не обновлялась более 2 дн. — подтвердите текущее состояние отмеченных областей.",
            )
        }

        exercises.forEachIndexed { index, ex ->
            val decision = evaluateExerciseSafety(ex, context)
            advisorySet.addAll(decision.advisories)
            if (!decision.allowed) {
                vetoSet.addAll(decision.vetoReasons)
                blockedExercises.add(BlockedExerciseSafetyItem(index, ex, decision))
            } else {
                safeExercises.add(ex)
            }
        }

        if (vetoSet.isNotEmpty() && hasStaleUpdate) {
            vetoSet.add(
                "Отметка о боли не обновлялась более 2 дн. — подтвердите текущее состояние отмеченных областей.",
            )
        }

        return WorkoutLaunchSafetyEvaluation(
            allowed = vetoSet.isEmpty() && blockedExercises.isEmpty(),
            conservativeMode = baseEval.conservativeMode,
            allowFailureSets = false,
            blockedExercises = blockedExercises,
            safeExercises = safeExercises,
            vetoReasons = vetoSet.toList(),
            advisories = advisorySet.toList(),
            wellbeingFreshnessStatus = context.wellbeingFreshnessStatus,
            requiresWellbeingUpdate = hasStaleUpdate,
            stalePainAreas = staleAreas,
        )
    }

    fun resolveWellbeingPainStatePure(
        checkins: List<WellbeingCheckin>,
        now: LocalDate = LocalDate.now(),
    ): ResolvedWellbeingPainState {
        if (checkins.isEmpty()) {
            return ResolvedWellbeingPainState(
                generalPainLevel = null,
                painByMuscle = null,
                wellbeingFreshnessStatus = WellbeingFreshnessStatus.NONE,
                requiresWellbeingUpdate = false,
                stalePainAreas = emptyList(),
                hasInvalidWellbeingInput = false,
            )
        }

        val minPain = TrainingEngineConfig.Safety.MIN_PAIN_TO_VETO_INCREASE
        val freshnessDays = TrainingEngineConfig.Safety.PAIN_CHECKIN_FRESHNESS_DAYS

        data class IndexedCheckin(val checkin: WellbeingCheckin, val origIdx: Int, val daysAgo: Int)

        val sorted = checkins.mapIndexedNotNull { origIdx, checkin ->
            val daysAgo = DateUtils.getCalendarDaysAgo(checkin.date, now)
            if (daysAgo == null || daysAgo < 0L) null else IndexedCheckin(checkin, origIdx, daysAgo.toInt())
        }.sortedWith { a, b ->
            if (a.daysAgo != b.daysAgo) return@sortedWith b.daysAgo - a.daysAgo
            val dateCmp = a.checkin.date.compareTo(b.checkin.date)
            if (dateCmp != 0) return@sortedWith dateCmp
            val createdCmp = a.checkin.createdAt.compareTo(b.checkin.createdAt)
            if (createdCmp != 0) return@sortedWith createdCmp
            a.origIdx - b.origIdx
        }

        if (sorted.isEmpty()) {
            return ResolvedWellbeingPainState(
                generalPainLevel = null,
                painByMuscle = null,
                wellbeingFreshnessStatus = WellbeingFreshnessStatus.NONE,
                requiresWellbeingUpdate = false,
                stalePainAreas = emptyList(),
                hasInvalidWellbeingInput = false,
            )
        }

        var generalState: ResolvedPainZoneState? = null
        val muscleStates = LinkedHashMap<String, ResolvedPainZoneState>()

        for ((checkin, _, daysAgo) in sorted) {
            val jp = checkin.jointPain
            if (jp != null) {
                if (jp < 0) {
                    generalState = generalState?.copy(invalid = true) ?: ResolvedPainZoneState(
                        level = 0,
                        recordedDate = checkin.date,
                        createdAt = checkin.createdAt,
                        daysAgo = daysAgo,
                        rawKey = "jointPain",
                        zoneKey = "general",
                        isUnknownZone = false,
                        invalid = true,
                    )
                } else {
                    generalState = ResolvedPainZoneState(
                        level = jp,
                        recordedDate = checkin.date,
                        createdAt = checkin.createdAt,
                        daysAgo = daysAgo,
                        rawKey = "jointPain",
                        zoneKey = "general",
                        isUnknownZone = false,
                        invalid = false,
                    )
                }
            }

            for ((muscleKey, rawLevel) in checkin.painByMuscle) {
                val rawZone = muscleKey.rawKey
                val normKey = MuscleNormalizer.normalizeMuscleKeyPure(muscleKey)
                val zoneKey = normKey?.rawKey ?: "raw:${normalizeSafetyToken(rawZone)}"
                val isUnknownZone = normKey == null
                if (rawLevel < 0) {
                    val prev = muscleStates[zoneKey]
                    muscleStates[zoneKey] = prev?.copy(invalid = true) ?: ResolvedPainZoneState(
                        level = 0,
                        recordedDate = checkin.date,
                        createdAt = checkin.createdAt,
                        daysAgo = daysAgo,
                        rawKey = rawZone,
                        zoneKey = zoneKey,
                        isUnknownZone = isUnknownZone,
                        invalid = true,
                    )
                } else {
                    muscleStates[zoneKey] = ResolvedPainZoneState(
                        level = rawLevel,
                        recordedDate = checkin.date,
                        createdAt = checkin.createdAt,
                        daysAgo = daysAgo,
                        rawKey = rawZone,
                        zoneKey = zoneKey,
                        isUnknownZone = isUnknownZone,
                        invalid = false,
                    )
                }
            }
        }

        val activePainByMuscle = LinkedHashMap<String, Int>()
        val stalePainAreas = mutableListOf<StalePainArea>()
        var hasActivePain = false
        var hasInvalidWellbeingInput = generalState?.invalid == true

        if (generalState != null && generalState.level >= minPain) {
            hasActivePain = true
            if (generalState.daysAgo > freshnessDays) {
                stalePainAreas.add(
                    StalePainArea(
                        areaType = "general",
                        zoneKey = "general",
                        rawKey = "jointPain",
                        level = generalState.level,
                        recordedDate = generalState.recordedDate,
                        daysAgo = generalState.daysAgo,
                        isUnknownZone = false,
                    ),
                )
            }
        }

        for (state in muscleStates.values) {
            if (state.invalid) hasInvalidWellbeingInput = true
            if (state.level >= minPain) {
                hasActivePain = true
                val outputKey = if (state.isUnknownZone) state.rawKey else state.zoneKey
                activePainByMuscle[outputKey] = state.level
                if (state.daysAgo > freshnessDays) {
                    stalePainAreas.add(
                        StalePainArea(
                            areaType = "muscle",
                            zoneKey = state.zoneKey,
                            rawKey = state.rawKey,
                            level = state.level,
                            recordedDate = state.recordedDate,
                            daysAgo = state.daysAgo,
                            isUnknownZone = state.isUnknownZone,
                        ),
                    )
                }
            }
        }

        val requiresWellbeingUpdate = stalePainAreas.isNotEmpty()
        val freshnessStatus = when {
            requiresWellbeingUpdate -> WellbeingFreshnessStatus.STALE
            hasActivePain -> WellbeingFreshnessStatus.FRESH
            else -> WellbeingFreshnessStatus.NONE
        }

        return ResolvedWellbeingPainState(
            generalPainLevel = generalState?.level,
            painByMuscle = activePainByMuscle.ifEmpty { null },
            wellbeingFreshnessStatus = freshnessStatus,
            requiresWellbeingUpdate = requiresWellbeingUpdate,
            stalePainAreas = stalePainAreas,
            hasInvalidWellbeingInput = hasInvalidWellbeingInput,
        )
    }

    fun buildSafetyContextFromData(
        data: SafetyStorageSnapshot,
        now: LocalDate = LocalDate.now(),
    ): SafetyUserContext {
        val resolvedPain = resolveWellbeingPainStatePure(data.checkins, now)
        val completedDates = data.sessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED && it.date.isNotBlank() }
            .map { it.date }
            .sortedDescending()
        val daysSinceLast = completedDates.firstOrNull()?.let { DateUtils.getCalendarDaysAgo(it, now) }?.toInt()

        return SafetyUserContext(
            age = data.profile?.age,
            excludedExercises = data.userParameters?.excludedExercises.orEmpty(),
            healthRestrictions = data.userParameters?.healthRestrictions.orEmpty(),
            generalPainLevel = resolvedPain.generalPainLevel,
            painByMuscle = resolvedPain.painByMuscle,
            wellbeingFreshnessStatus = resolvedPain.wellbeingFreshnessStatus,
            requiresWellbeingUpdate = resolvedPain.requiresWellbeingUpdate,
            stalePainAreas = resolvedPain.stalePainAreas,
            hasInvalidWellbeingInput = resolvedPain.hasInvalidWellbeingInput,
            daysSinceLastSession = if (daysSinceLast != null && daysSinceLast >= 0) daysSinceLast else null,
        )
    }

    fun getExerciseProgressionStatsFromData(
        exercise: ExerciseSafetyCandidate,
        data: SafetyStorageSnapshot,
        now: LocalDate = LocalDate.now(),
    ): ExerciseProgressionStats {
        val customExercises = data.customExercises
        val targetRawId = if (isPositionalIdPure(exercise.exerciseId)) null else exercise.exerciseId?.trim()
        val targetNormName = normalizeSafetyToken(exercise.name)
        val targetLookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseId = targetRawId,
            exerciseName = exercise.name,
            customExercises = customExercises,
            preferredPrimaryMuscle = exercise.targetMuscle,
        )
        val targetNormMuscle = MuscleNormalizer.normalizeMuscleKeyPure(
            exercise.targetMuscle ?: targetLookup.entry?.primaryMuscle?.rawKey,
        )
        val isAmbiguous = targetRawId == null &&
            targetNormName.isNotEmpty() &&
            UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                exerciseId = null,
                exerciseName = exercise.name,
                customExercises = customExercises,
                preferredPrimaryMuscle = null,
            ).status == ExerciseLookupStatus.AMBIGUOUS_NAME

        fun matchesExerciseRecord(exId: String?, exName: String?, exMuscle: String?): Boolean {
            val cleanExId = if (isPositionalIdPure(exId)) null else exId?.trim()
            val exLookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                exerciseId = cleanExId,
                exerciseName = exName,
                customExercises = customExercises,
                preferredPrimaryMuscle = exMuscle,
            )
            val exNormName = normalizeSafetyToken(exName)
            val exNormMuscle = MuscleNormalizer.normalizeMuscleKeyPure(
                exMuscle ?: exLookup.entry?.primaryMuscle?.rawKey,
            )
            if (targetRawId != null && cleanExId != null) return targetRawId == cleanExId
            if (targetLookup.entry != null && exLookup.entry != null) {
                return targetLookup.entry.id == exLookup.entry.id
            }
            val nameMatch = targetNormName.isNotEmpty() && exNormName == targetNormName
            if (nameMatch && isAmbiguous && targetNormMuscle != null && exNormMuscle != null) {
                return targetNormMuscle == exNormMuscle
            }
            return nameMatch
        }

        val completedSessions = data.sessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED && it.exercises.isNotEmpty() }
            .sortedWith { a, b ->
                val dateCmp = b.date.compareTo(a.date)
                if (dateCmp != 0) dateCmp else (b.completedAt ?: 0L).compareTo(a.completedAt ?: 0L)
            }

        var previousBestWeightKg = 0.0
        var lastExerciseDate: String? = null
        data class Perf(val bestWeight: Double, val totalReps: Int, val bestRepsAtTopWeight: Int)
        val sessionPerformances = mutableListOf<Perf>()

        for (s in completedSessions) {
            var matchedBestWeight = -1.0
            var matchedTotalReps = 0
            var matchedBestRepsAtTop = 0
            var foundInSession = false

            for (ex in s.exercises) {
                if (ex.skipped == true || ex.sets.isEmpty()) continue
                if (!matchesExerciseRecord(ex.exerciseId, ex.name, ex.targetMuscle.rawKey)) continue

                val completedSets = ex.sets.filter {
                    val w = it.weightKg
                    it.completed && CoreMath.isWorkingSet(it) && w != null && w.isFinite() && w >= 0.0
                }
                if (completedSets.isEmpty()) continue
                foundInSession = true
                for (st in completedSets) {
                    val w = st.weightKg ?: 0.0
                    val r = st.reps.coerceAtLeast(0)
                    if (w > previousBestWeightKg) previousBestWeightKg = w
                    if (w > matchedBestWeight) {
                        matchedBestWeight = w
                        matchedBestRepsAtTop = r
                    } else if (w == matchedBestWeight && r > matchedBestRepsAtTop) {
                        matchedBestRepsAtTop = r
                    }
                    matchedTotalReps += r
                }
            }

            if (foundInSession) {
                if (lastExerciseDate == null && s.date.isNotBlank()) {
                    lastExerciseDate = s.date
                }
                sessionPerformances.add(
                    Perf(
                        bestWeight = matchedBestWeight.coerceAtLeast(0.0),
                        totalReps = matchedTotalReps,
                        bestRepsAtTopWeight = matchedBestRepsAtTop,
                    ),
                )
            }
        }

        var hadRepDropRecently = false
        if (sessionPerformances.size >= 2) {
            val latest = sessionPerformances[0]
            val prior = sessionPerformances[1]
            if (latest.bestWeight <= prior.bestWeight &&
                (latest.bestRepsAtTopWeight < prior.bestRepsAtTopWeight || latest.totalReps < prior.totalReps)
            ) {
                hadRepDropRecently = true
            }
        }

        var inProgressBestWeightKg = 0.0
        val inProgressSessions = mutableListOf<WorkoutSession>()
        data.activeDraft?.let { inProgressSessions.add(it) }
        for (s in data.sessions) {
            if (s.status == WorkoutSessionStatus.IN_PROGRESS && s.id != data.activeDraft?.id) {
                inProgressSessions.add(s)
            }
        }
        for (s in inProgressSessions) {
            for (ex in s.exercises) {
                if (ex.skipped == true) continue
                if (!matchesExerciseRecord(ex.exerciseId, ex.name, ex.targetMuscle.rawKey)) continue
                for (st in ex.sets) {
                    val w = st.weightKg
                    if (w != null && w.isFinite() && w > inProgressBestWeightKg) {
                        inProgressBestWeightKg = w
                    }
                }
            }
        }

        val rawDaysAgo = lastExerciseDate?.let { DateUtils.getCalendarDaysAgo(it, now) }?.toInt()
        return ExerciseProgressionStats(
            previousBestWeightKg = previousBestWeightKg,
            inProgressBestWeightKg = inProgressBestWeightKg,
            hadRepDropRecently = hadRepDropRecently,
            daysSinceLastExerciseSession = if (rawDaysAgo != null && rawDaysAgo >= 0) rawDaysAgo else null,
        )
    }

    private fun enrichCandidateForSafety(
        exercise: ExerciseSafetyCandidate,
        customExercises: List<ExerciseLibraryItem>,
    ): ExerciseSafetyCandidate {
        val needsLookup = exercise.targetMuscle.isNullOrBlank() ||
            exercise.requiredEquipment.isNullOrBlank() ||
            exercise.secondaryMuscles.isEmpty()
        if (!needsLookup) return exercise

        val lookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseId = if (isPositionalIdPure(exercise.exerciseId)) null else exercise.exerciseId,
            exerciseName = exercise.name,
            customExercises = customExercises,
            preferredPrimaryMuscle = exercise.targetMuscle,
        ).entry ?: return exercise

        return exercise.copy(
            exerciseId = exercise.exerciseId ?: lookup.id,
            targetMuscle = exercise.targetMuscle ?: lookup.primaryMuscle.rawKey,
            secondaryMuscles = exercise.secondaryMuscles.ifEmpty {
                lookup.secondaryMuscles.map { it.rawKey }
            },
            requiredEquipment = exercise.requiredEquipment ?: lookup.requiredEquipment.rawKey,
            isBodyweight = exercise.isBodyweight ?: lookup.isBodyweight,
        )
    }

    fun evaluateWeightIncreaseSafetyFromData(
        exercise: ExerciseSafetyCandidate,
        proposedWeightKg: Double,
        currentSetWeightKg: Double?,
        data: SafetyStorageSnapshot,
        now: LocalDate = LocalDate.now(),
    ): ExerciseWeightCheckResult {
        val enriched = enrichCandidateForSafety(exercise, data.customExercises)
        val context = buildSafetyContextFromData(data, now)
        val stats = getExerciseProgressionStatsFromData(enriched, data, now)

        val baselineBest = stats.previousBestWeightKg.coerceAtLeast(0.0)
        val effectiveCurrent = if (currentSetWeightKg != null && currentSetWeightKg.isFinite() && currentSetWeightKg > 0.0) {
            currentSetWeightKg
        } else {
            0.0
        }
        val comparisonBase = if (baselineBest > 0.0) baselineBest else maxOf(effectiveCurrent, stats.inProgressBestWeightKg)
        val effectiveBreakDays = if (baselineBest > 0.0) (stats.daysSinceLastExerciseSession ?: context.daysSinceLastSession) else null
        val effectiveRepDrop = baselineBest > 0.0 && stats.hadRepDropRecently

        fun attachFreshness(ev: SafetyEvaluation): SafetyEvaluation = ev.copy(
            wellbeingFreshnessStatus = context.wellbeingFreshnessStatus,
            requiresWellbeingUpdate = context.requiresWellbeingUpdate,
            stalePainAreas = context.stalePainAreas,
        )

        if (!proposedWeightKg.isFinite() || proposedWeightKg < 0.0) {
            val evalBad = attachFreshness(
                evaluateSafetyGuard(
                    SafetyCheckInput(
                        age = context.age,
                        targetMuscle = enriched.targetMuscle,
                        painByMuscle = context.painByMuscle,
                        generalPainLevel = context.generalPainLevel,
                        daysSinceLastSession = effectiveBreakDays,
                        hadRepDropRecently = effectiveRepDrop,
                        proposedWeightKg = proposedWeightKg,
                        previousBestWeightKg = if (comparisonBase > 0.0) comparisonBase else 1.0,
                        hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
                    ),
                ),
            )
            return ExerciseWeightCheckResult(
                evaluation = evalBad,
                allowed = false,
                requiresUserConfirmation = false,
                canOverrideWithConfirmation = false,
                baselineBestWeightKg = baselineBest,
                vetoReasons = evalBad.vetoReasons,
                advisories = evalBad.advisories,
                conservativeMode = evalBad.conservativeMode,
            )
        }

        val exerciseDecision = evaluateExerciseSafety(
            enriched,
            context.copy(
                daysSinceLastSession = effectiveBreakDays,
                hadRepDropRecently = effectiveRepDrop,
            ),
        )

        if (!exerciseDecision.allowed) {
            val passiveEval = attachFreshness(
                evaluateSafetyGuard(
                    SafetyCheckInput(
                        age = context.age,
                        targetMuscle = enriched.targetMuscle,
                        painByMuscle = context.painByMuscle,
                        generalPainLevel = context.generalPainLevel,
                        daysSinceLastSession = effectiveBreakDays,
                        hadRepDropRecently = effectiveRepDrop,
                        hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
                    ),
                ),
            )
            val mergedVetos = (exerciseDecision.vetoReasons + passiveEval.vetoReasons).distinct()
            val mergedAdvisories = (exerciseDecision.advisories + passiveEval.advisories).distinct()
            return ExerciseWeightCheckResult(
                evaluation = passiveEval.copy(
                    allowWeightIncrease = false,
                    requiresUserConfirmation = false,
                    vetoReasons = mergedVetos,
                ),
                allowed = false,
                requiresUserConfirmation = false,
                canOverrideWithConfirmation = false,
                baselineBestWeightKg = baselineBest,
                vetoReasons = mergedVetos,
                advisories = mergedAdvisories,
                conservativeMode = passiveEval.conservativeMode,
            )
        }

        val isSettingInitialWeight = comparisonBase == 0.0 && proposedWeightKg > 0.0
        val isIncreasingTargetSet = proposedWeightKg > effectiveCurrent
        val isIncreasingAboveBaseline = comparisonBase > 0.0 && proposedWeightKg > comparisonBase

        if (!isSettingInitialWeight && !isIncreasingTargetSet && !isIncreasingAboveBaseline) {
            val passiveEval = attachFreshness(
                evaluateSafetyGuard(
                    SafetyCheckInput(
                        age = context.age,
                        targetMuscle = enriched.targetMuscle,
                        painByMuscle = context.painByMuscle,
                        generalPainLevel = context.generalPainLevel,
                        hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
                    ),
                ),
            )
            return ExerciseWeightCheckResult(
                evaluation = passiveEval,
                allowed = !context.hasInvalidWellbeingInput,
                requiresUserConfirmation = false,
                canOverrideWithConfirmation = false,
                baselineBestWeightKg = baselineBest,
                vetoReasons = if (context.hasInvalidWellbeingInput) passiveEval.vetoReasons else emptyList(),
                advisories = passiveEval.advisories,
                conservativeMode = passiveEval.conservativeMode,
            )
        }

        if (isSettingInitialWeight) {
            val firstWeightEval = attachFreshness(
                evaluateSafetyGuard(
                    SafetyCheckInput(
                        age = context.age,
                        targetMuscle = enriched.targetMuscle,
                        painByMuscle = context.painByMuscle,
                        generalPainLevel = context.generalPainLevel,
                        daysSinceLastSession = null,
                        hadRepDropRecently = false,
                        hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
                    ),
                ),
            )
            return ExerciseWeightCheckResult(
                evaluation = firstWeightEval,
                allowed = firstWeightEval.allowWeightIncrease,
                requiresUserConfirmation = false,
                canOverrideWithConfirmation = false,
                baselineBestWeightKg = 0.0,
                vetoReasons = firstWeightEval.vetoReasons,
                advisories = firstWeightEval.advisories,
                conservativeMode = firstWeightEval.conservativeMode,
            )
        }

        val nonJumpConditionEval = attachFreshness(
            evaluateSafetyGuard(
                SafetyCheckInput(
                    age = context.age,
                    targetMuscle = enriched.targetMuscle,
                    painByMuscle = context.painByMuscle,
                    generalPainLevel = context.generalPainLevel,
                    daysSinceLastSession = effectiveBreakDays,
                    hadRepDropRecently = effectiveRepDrop,
                    hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
                ),
            ),
        )

        val bwEquivalentKg = if (enriched.isBodyweight == true) {
            CoreMath.getBodyweightEquivalentKg(data.profile?.weightKg).coerceAtLeast(0).toDouble()
        } else {
            0.0
        }
        val effectiveProposedForCheck = proposedWeightKg + bwEquivalentKg
        val effectiveBaseForCheck = comparisonBase + bwEquivalentKg
        val minPlateStep = if (bwEquivalentKg > 0.0) {
            TrainingEngineConfig.Progression.DEFAULT_MIN_WEIGHT_STEP_KG
        } else {
            0.0
        }

        val evaluation = if (isIncreasingAboveBaseline) {
            attachFreshness(
                evaluateSafetyGuard(
                    SafetyCheckInput(
                        age = context.age,
                        targetMuscle = enriched.targetMuscle,
                        painByMuscle = context.painByMuscle,
                        generalPainLevel = context.generalPainLevel,
                        daysSinceLastSession = effectiveBreakDays,
                        hadRepDropRecently = effectiveRepDrop,
                        proposedWeightKg = effectiveProposedForCheck,
                        previousBestWeightKg = effectiveBaseForCheck,
                        hasInvalidWellbeingInput = context.hasInvalidWellbeingInput,
                        minPlateStepKg = minPlateStep,
                    ),
                ),
            )
        } else {
            nonJumpConditionEval
        }

        val canOverride = evaluation.requiresUserConfirmation && nonJumpConditionEval.vetoReasons.isEmpty()

        return ExerciseWeightCheckResult(
            evaluation = evaluation,
            allowed = evaluation.allowWeightIncrease,
            requiresUserConfirmation = evaluation.requiresUserConfirmation,
            canOverrideWithConfirmation = canOverride,
            baselineBestWeightKg = baselineBest,
            vetoReasons = evaluation.vetoReasons,
            advisories = evaluation.advisories,
            conservativeMode = evaluation.conservativeMode,
            comparisonBaseWeightKg = comparisonBase,
        )
    }

    fun evaluateWorkoutLaunchSafetyWithData(
        exercises: List<ExerciseSafetyCandidate>,
        data: SafetyStorageSnapshot,
        now: LocalDate = LocalDate.now(),
    ): WorkoutLaunchSafetyEvaluation {
        val enrichedList = exercises.map { enrichCandidateForSafety(it, data.customExercises) }
        val context = buildSafetyContextFromData(data, now)
        val baseEval = evaluateWorkoutLaunchSafety(enrichedList, context)

        val vetoSet = LinkedHashSet<String>(baseEval.vetoReasons)
        val advisorySet = LinkedHashSet<String>(baseEval.advisories)
        val blockedMap = LinkedHashMap<Int, BlockedExerciseSafetyItem>()
        baseEval.blockedExercises.forEach { blockedMap[it.index] = it }
        val safeExercises = mutableListOf<ExerciseSafetyCandidate>()

        enrichedList.forEachIndexed { index, ex ->
            val existingBlocked = blockedMap[index]
            val rawTargetW = ex.targetWeight
            val hasInvalidTargetW = rawTargetW != null && (!rawTargetW.isFinite() || rawTargetW < 0.0)
            val hasPositiveLoadedTargetW = ex.isBodyweight != true &&
                rawTargetW != null &&
                rawTargetW.isFinite() &&
                rawTargetW > 0.0

            val weightCheck = if (hasInvalidTargetW || hasPositiveLoadedTargetW) {
                evaluateWeightIncreaseSafetyFromData(
                    exercise = ex,
                    proposedWeightKg = rawTargetW ?: 0.0,
                    currentSetWeightKg = null,
                    data = data,
                    now = now,
                ).also { advisorySet.addAll(it.advisories) }
            } else {
                null
            }

            if (weightCheck != null && !weightCheck.allowed) {
                val prevDecision = existingBlocked?.decision ?: evaluateExerciseSafety(ex, context)
                val mergedVetos = (prevDecision.vetoReasons + weightCheck.vetoReasons).distinct()
                vetoSet.addAll(mergedVetos)
                blockedMap[index] = BlockedExerciseSafetyItem(
                    index = index,
                    exercise = ex,
                    decision = prevDecision.copy(
                        allowed = false,
                        blockedByWeight = true,
                        vetoReasons = mergedVetos,
                        advisories = (prevDecision.advisories + weightCheck.advisories).distinct(),
                    ),
                )
            } else if (existingBlocked == null) {
                safeExercises.add(ex)
            }
        }

        val blockedExercises = blockedMap.values.sortedBy { it.index }
        return WorkoutLaunchSafetyEvaluation(
            allowed = vetoSet.isEmpty() && blockedExercises.isEmpty(),
            conservativeMode = baseEval.conservativeMode,
            allowFailureSets = false,
            blockedExercises = blockedExercises,
            safeExercises = safeExercises,
            vetoReasons = vetoSet.toList(),
            advisories = advisorySet.toList(),
            wellbeingFreshnessStatus = baseEval.wellbeingFreshnessStatus,
            requiresWellbeingUpdate = baseEval.requiresWellbeingUpdate,
            stalePainAreas = baseEval.stalePainAreas,
        )
    }
}
