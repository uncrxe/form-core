package com.formcore.core.domain

import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.isWorkingSetType
import kotlin.math.roundToInt

enum class SetClassificationStatus {
    COUNTED,
    TOO_EASY_WORKING,
    WARMUP,
    UNRATED_LEGACY,
    INVALID_RIR,
    INCOMPLETE,
}

data class SetClassificationResult(
    val status: SetClassificationStatus,
    val isCounted: Boolean,
    val isFailure: Boolean,
    val reason: String,
)

sealed interface EpleyEstimateResult {
    val valueKg: Double?
    val isEstimate: Boolean
    val note: String

    data class Estimated(
        override val valueKg: Double,
        override val note: String,
    ) : EpleyEstimateResult {
        override val isEstimate: Boolean = true
    }

    data class OutOfRange(
        override val note: String,
    ) : EpleyEstimateResult {
        override val valueKg: Double? = null
        override val isEstimate: Boolean = false
    }

    data class InsufficientData(
        override val note: String,
    ) : EpleyEstimateResult {
        override val valueKg: Double? = null
        override val isEstimate: Boolean = false
    }
}

data class SportLoadResult(
    val loadUnits: Int,
    val usedRpe: Int?,
    val isLegacyMapping: Boolean,
    val isValid: Boolean,
    val error: String? = null,
)

data class SetLoadCalculationResult(
    val effectiveWeightKg: Double,
    val bodyweightEquivalentKg: Int,
    val additionalWeightKg: Double,
    val reps: Double,
    val volumeKg: Double,
)

data class WorkoutLoadMetrics(
    val totalVolumeKg: Int,
    val completedSets: Int,
    val totalReps: Int,
)

object CoreMath {
    fun isSetCompletedPure(set: ExerciseSet): Boolean = set.completed

    fun isWorkingSet(set: ExerciseSet): Boolean = set.setType.isWorkingSetType()

    fun classifySet(set: ExerciseSet): SetClassificationResult {
        if (!isSetCompletedPure(set)) {
            return SetClassificationResult(
                status = SetClassificationStatus.INCOMPLETE,
                isCounted = false,
                isFailure = false,
                reason = "Подход не отмечен выполненным",
            )
        }

        if (set.setType == SetType.WARMUP) {
            return SetClassificationResult(
                status = SetClassificationStatus.WARMUP,
                isCounted = false,
                isFailure = false,
                reason = "Разминочный подход не учитывается в рабочем объёме",
            )
        }

        if (!SetEffortMath.isValidRir(set.rir) || !SetEffortMath.isValidRpe(set.rpe)) {
            return SetClassificationResult(
                status = SetClassificationStatus.INVALID_RIR,
                isCounted = false,
                isFailure = false,
                reason = "Некорректное значение RIR (0–10) или RPE (1–10)",
            )
        }

        val effectiveRir = SetEffortMath.resolveEffectiveRir(set.rir, set.rpe)
            ?: if (set.setType == SetType.FAILURE) 0 else null
            ?: return SetClassificationResult(
                status = SetClassificationStatus.UNRATED_LEGACY,
                isCounted = false,
                isFailure = false,
                reason = "Без оценки запаса повторений (RIR/RPE не указаны)",
            )

        if (effectiveRir > TrainingEngineConfig.CountedSet.MAX_RIR_INCLUDED) {
            return SetClassificationResult(
                status = SetClassificationStatus.TOO_EASY_WORKING,
                isCounted = false,
                isFailure = false,
                reason = "Запас $effectiveRir+ повторений слишком велик для зачётного стимула",
            )
        }

        val isFailure = effectiveRir == TrainingEngineConfig.CountedSet.WARN_ON_FAILURE_RIR ||
            set.setType == SetType.FAILURE ||
            set.rpe == SetEffortMath.MAX_RPE

        return SetClassificationResult(
            status = SetClassificationStatus.COUNTED,
            isCounted = true,
            isFailure = isFailure,
            reason = if (isFailure) {
                "Зачётный рабочий подход (отказ / RIR 0 — учитывается с осторожностью)"
            } else {
                "Зачётный рабочий подход (запас $effectiveRir)"
            },
        )
    }

    fun estimateEpley1RM(weightKg: Double, reps: Int): EpleyEstimateResult {
        if (!weightKg.isFinite() || weightKg <= 0.0 || reps < TrainingEngineConfig.Epley.MIN_REPS) {
            return EpleyEstimateResult.InsufficientData(
                note = "Недостаточно данных (нужен вес > 0 и повторения >= 1)",
            )
        }

        if (reps > TrainingEngineConfig.Epley.MAX_RELIABLE_REPS) {
            return EpleyEstimateResult.OutOfRange(
                note = "Подход длиннее ${TrainingEngineConfig.Epley.MAX_RELIABLE_REPS} повторений — формула Эпли не применяется, оценивается прогресс повторений",
            )
        }

        if (reps == 1) {
            return EpleyEstimateResult.Estimated(
                valueKg = kotlin.math.round(weightKg * 10.0) / 10.0,
                note = "Оценка 1ПМ по Эпли (1 повторение = рабочий вес)",
            )
        }

        val raw = weightKg * (1.0 + reps / 30.0)
        return EpleyEstimateResult.Estimated(
            valueKg = kotlin.math.round(raw * 10.0) / 10.0,
            note = "Оценка 1ПМ по формуле Эпли (надёжна в диапазоне 1–10 повторений)",
        )
    }

    fun isConservativeAgeMode(age: Int?): Boolean {
        if (age == null || age <= 0) return true
        return age < TrainingEngineConfig.Safety.ADULT_MIN_AGE
    }

    fun mapLegacySportIntensityToRpe(legacyIntensity: ActivityIntensity?): Int = when (legacyIntensity) {
        ActivityIntensity.HIGH -> TrainingEngineConfig.Sport.LEGACY_HIGH_RPE
        ActivityIntensity.LOW -> TrainingEngineConfig.Sport.LEGACY_LOW_RPE
        ActivityIntensity.MEDIUM, null -> TrainingEngineConfig.Sport.LEGACY_MEDIUM_RPE
    }

    fun calculateSportLoad(
        durationMinutes: Int,
        rpe: Int? = null,
        legacyIntensity: ActivityIntensity? = null,
    ): SportLoadResult {
        if (durationMinutes < 0) {
            return SportLoadResult(
                loadUnits = 0,
                usedRpe = null,
                isLegacyMapping = false,
                isValid = false,
                error = "Некорректная длительность спортивной сессии (ожидается число >= 0)",
            )
        }

        if (rpe != null) {
            if (rpe < TrainingEngineConfig.Sport.MIN_RPE || rpe > TrainingEngineConfig.Sport.MAX_RPE) {
                return SportLoadResult(
                    loadUnits = 0,
                    usedRpe = null,
                    isLegacyMapping = false,
                    isValid = false,
                    error = "Некорректное значение RPE (ожидается число от ${TrainingEngineConfig.Sport.MIN_RPE} до ${TrainingEngineConfig.Sport.MAX_RPE})",
                )
            }
            return SportLoadResult(
                loadUnits = durationMinutes * rpe,
                usedRpe = rpe,
                isLegacyMapping = false,
                isValid = true,
            )
        }

        val fallbackRpe = mapLegacySportIntensityToRpe(legacyIntensity)
        return SportLoadResult(
            loadUnits = durationMinutes * fallbackRpe,
            usedRpe = fallbackRpe,
            isLegacyMapping = true,
            isValid = true,
        )
    }

    private fun toSafeNonNegative(value: Double?): Double {
        if (value == null || !value.isFinite() || value <= 0.0) return 0.0
        return value
    }

    fun getBodyweightEquivalentKg(userWeightKg: Double?): Int {
        val parsed = toSafeNonNegative(userWeightKg)
        if (parsed <= 0.0) return 0
        return (parsed * 0.5).roundToInt()
    }

    fun calculateSetLoad(
        isBodyweight: Boolean,
        weightKg: Double? = null,
        reps: Int = 0,
        userBodyWeightKg: Double? = null,
        additionalWeightKg: Double? = null,
    ): SetLoadCalculationResult {
        val safeReps = reps.coerceAtLeast(0).toDouble()
        if (!isBodyweight) {
            val workingWeight = toSafeNonNegative(weightKg)
            val rawVolume = workingWeight * safeReps
            return SetLoadCalculationResult(
                effectiveWeightKg = workingWeight,
                bodyweightEquivalentKg = 0,
                additionalWeightKg = 0.0,
                reps = safeReps,
                volumeKg = if (rawVolume.isFinite()) rawVolume else 0.0,
            )
        }

        val bwEq = getBodyweightEquivalentKg(userBodyWeightKg)
        val addWeight = if (additionalWeightKg != null) {
            toSafeNonNegative(additionalWeightKg)
        } else {
            toSafeNonNegative(weightKg)
        }
        val effectiveWeight = bwEq + addWeight
        val rawVolume = effectiveWeight * safeReps
        return SetLoadCalculationResult(
            effectiveWeightKg = effectiveWeight,
            bodyweightEquivalentKg = bwEq,
            additionalWeightKg = addWeight,
            reps = safeReps,
            volumeKg = if (rawVolume.isFinite()) rawVolume else 0.0,
        )
    }

    fun calculateExerciseVolumeKg(
        exercise: WorkoutExercise,
        userBodyWeightKg: Double? = null,
        includeSkipped: Boolean = false,
    ): Int {
        if (!includeSkipped && exercise.skipped == true) return 0
        if (exercise.sets.isEmpty()) return 0

        var total = 0.0
        for (st in exercise.sets) {
            if (!isSetCompletedPure(st) || !isWorkingSet(st)) continue
            total += calculateSetLoad(
                isBodyweight = exercise.isBodyweight,
                weightKg = st.weightKg,
                reps = st.reps,
                userBodyWeightKg = userBodyWeightKg,
            ).volumeKg
        }
        return if (total.isFinite()) total.roundToInt() else 0
    }

    fun calculateWorkoutMetrics(
        exercises: List<WorkoutExercise>,
        userBodyWeightKg: Double? = null,
    ): WorkoutLoadMetrics {
        if (exercises.isEmpty()) {
            return WorkoutLoadMetrics(totalVolumeKg = 0, completedSets = 0, totalReps = 0)
        }

        var rawVolume = 0.0
        var completedSets = 0
        var totalReps = 0

        for (ex in exercises) {
            if (ex.skipped == true) continue
            for (st in ex.sets) {
                if (!isSetCompletedPure(st) || !isWorkingSet(st)) continue
                completedSets += 1
                val load = calculateSetLoad(
                    isBodyweight = ex.isBodyweight,
                    weightKg = st.weightKg,
                    reps = st.reps,
                    userBodyWeightKg = userBodyWeightKg,
                )
                rawVolume += load.volumeKg
                totalReps += load.reps.roundToInt()
            }
        }

        return WorkoutLoadMetrics(
            totalVolumeKg = if (rawVolume.isFinite()) rawVolume.roundToInt() else 0,
            completedSets = completedSets,
            totalReps = totalReps,
        )
    }
}
