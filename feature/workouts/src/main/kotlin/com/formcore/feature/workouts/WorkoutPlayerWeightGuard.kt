package com.formcore.feature.workouts

import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import kotlin.math.round

internal sealed interface WeightAdjustOutcome {
    data object NoOp : WeightAdjustOutcome
    data class Updated(val nextWeightKg: Double?) : WeightAdjustOutcome
    data class RequiresConfirmation(val confirmation: PendingWeightJumpConfirmation) : WeightAdjustOutcome
    data class Vetoed(val reason: String) : WeightAdjustOutcome
}

internal sealed interface WeightCommitOutcome {
    data object Passed : WeightCommitOutcome
    data class RequiresConfirmation(val confirmation: PendingWeightJumpConfirmation) : WeightCommitOutcome
    data class Vetoed(
        val fallbackWeightKg: Double?,
        val shouldRewriteDraftWeight: Boolean,
        val reason: String,
    ) : WeightCommitOutcome
}

internal class WorkoutPlayerWeightGuard {
    private val lastValidWeightBySetKey = mutableMapOf<String, Double?>()
    private val knownBaseWeightBySetKey = mutableMapOf<String, Double>()
    private val confirmedWeightBySetKey = mutableMapOf<String, Double>()
    private var lastVetoedSetKey: String? = null

    fun setKey(exercise: WorkoutExercise, setIndex: Int): String {
        val setToken = exercise.sets.getOrNull(setIndex)?.setId ?: "idx_$setIndex"
        return "${exercise.id}_$setToken"
    }

    fun clear() {
        lastValidWeightBySetKey.clear()
        knownBaseWeightBySetKey.clear()
        confirmedWeightBySetKey.clear()
        lastVetoedSetKey = null
    }

    fun clearLastVetoed() {
        lastVetoedSetKey = null
    }

    fun consumeLastVetoedIfMatches(exercise: WorkoutExercise, setIndex: Int): Boolean {
        val key = setKey(exercise, setIndex)
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
            return true
        }
        return false
    }

    fun hydrateFromDraft(draft: WorkoutSession?) {
        clear()
        draft?.exercises?.forEach { ex ->
            ex.sets.forEachIndexed { idx, set ->
                val key = setKey(ex, idx)
                lastValidWeightBySetKey[key] = set.weightKg
                val known = set.weightKg?.takeIf { it > 0.0 } ?: set.previousWeightKg?.takeIf { it > 0.0 }
                if (known != null) {
                    knownBaseWeightBySetKey[key] = known
                }
            }
        }
    }

    fun trackWeightInputChanged(exercise: WorkoutExercise, setIndex: Int) {
        val currentSet = exercise.sets.getOrNull(setIndex) ?: return
        val key = setKey(exercise, setIndex)
        if (!lastValidWeightBySetKey.containsKey(key)) {
            lastValidWeightBySetKey[key] = currentSet.weightKg
        }
        if (!knownBaseWeightBySetKey.containsKey(key)) {
            val base = currentSet.weightKg?.takeIf { it > 0.0 }
                ?: currentSet.previousWeightKg?.takeIf { it > 0.0 }
            if (base != null) {
                knownBaseWeightBySetKey[key] = base
            }
        }
        confirmedWeightBySetKey.remove(key)
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
        }
    }

    fun commitSetWeight(
        draft: WorkoutSession,
        snapshot: WorkoutsSnapshot?,
        exerciseIndex: Int,
        setIndex: Int,
    ): WeightCommitOutcome {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return WeightCommitOutcome.Passed
        val set = ex.sets.getOrNull(setIndex) ?: return WeightCommitOutcome.Passed
        val key = setKey(ex, setIndex)
        val proposed = set.weightKg
        if (proposed == null) {
            // Keep knownBaseWeightBySetKey intact so clearing to null cannot bypass SafetyGuard
            lastValidWeightBySetKey[key] = null
            confirmedWeightBySetKey.remove(key)
            if (lastVetoedSetKey == key) {
                lastVetoedSetKey = null
            }
            return WeightCommitOutcome.Passed
        }
        if (snapshot == null) return WeightCommitOutcome.Passed
        if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, snapshot.customExercises)) {
            return WeightCommitOutcome.Passed
        }

        val currentBase = lastValidWeightBySetKey[key]?.takeIf { it != proposed }
            ?: knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
            ?: set.previousWeightKg
        val baselineCheck = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
            exercise = ExerciseSafetyCandidate(
                exerciseId = ex.exerciseId,
                name = ex.name,
                targetMuscle = ex.targetMuscle.rawKey,
                secondaryMuscles = ex.secondaryMuscles,
                requiredEquipment = ex.requiredEquipment?.rawKey,
                isBodyweight = ex.isBodyweight,
                targetWeight = proposed,
            ),
            proposedWeightKg = proposed,
            currentSetWeightKg = currentBase,
            data = snapshot.toSafetySnapshot(),
        )

        if (baselineCheck.allowed) {
            lastValidWeightBySetKey[key] = proposed
            if (proposed > 0.0) {
                knownBaseWeightBySetKey[key] = proposed
            }
            if (lastVetoedSetKey == key) {
                lastVetoedSetKey = null
            }
            return WeightCommitOutcome.Passed
        }

        val safeFallback = if (lastValidWeightBySetKey.containsKey(key)) {
            lastValidWeightBySetKey[key]?.takeIf { it != proposed }
        } else {
            knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
                ?: set.previousWeightKg
                ?: baselineCheck.comparisonBaseWeightKg.takeIf { it > 0.0 }
        }

        return if (baselineCheck.requiresUserConfirmation && baselineCheck.canOverrideWithConfirmation) {
            if (confirmedWeightBySetKey[key] == proposed) {
                lastValidWeightBySetKey[key] = proposed
                if (proposed > 0.0) {
                    knownBaseWeightBySetKey[key] = proposed
                }
                if (lastVetoedSetKey == key) {
                    lastVetoedSetKey = null
                }
                WeightCommitOutcome.Passed
            } else {
                WeightCommitOutcome.RequiresConfirmation(
                    PendingWeightJumpConfirmation(
                        exerciseIndex = exerciseIndex,
                        setIndex = setIndex,
                        exerciseName = ex.name,
                        newWeightKg = proposed,
                        baselineWeightKg = baselineCheck.baselineBestWeightKg,
                        fallbackWeightKg = safeFallback,
                        reasons = baselineCheck.vetoReasons,
                        advisories = baselineCheck.advisories,
                    ),
                )
            }
        } else {
            confirmedWeightBySetKey.remove(key)
            lastVetoedSetKey = key
            WeightCommitOutcome.Vetoed(
                fallbackWeightKg = safeFallback,
                shouldRewriteDraftWeight = proposed != safeFallback,
                reason = baselineCheck.vetoReasons.firstOrNull()
                    ?: "Повышение веса заблокировано правилами Safety Guard.",
            )
        }
    }

    fun evaluateAdjustSetWeight(
        draft: WorkoutSession,
        snapshot: WorkoutsSnapshot,
        exerciseIndex: Int,
        setIndex: Int,
        deltaKg: Double,
    ): WeightAdjustOutcome {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return WeightAdjustOutcome.NoOp
        if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, snapshot.customExercises)) {
            return WeightAdjustOutcome.NoOp
        }
        val set = ex.sets.getOrNull(setIndex) ?: return WeightAdjustOutcome.NoOp
        val key = setKey(ex, setIndex)
        if (!lastValidWeightBySetKey.containsKey(key)) {
            lastValidWeightBySetKey[key] = set.weightKg
        }
        if (!knownBaseWeightBySetKey.containsKey(key)) {
            val base = set.weightKg?.takeIf { it > 0.0 } ?: set.previousWeightKg?.takeIf { it > 0.0 }
            if (base != null) {
                knownBaseWeightBySetKey[key] = base
            }
        }
        val current = set.weightKg ?: 0.0
        val next = round(((current + deltaKg).coerceIn(0.0, 999.0)) * 10.0) / 10.0
        val nextWeight: Double? = if (next == 0.0 && deltaKg < 0.0 && set.weightKg == null) null else next

        if (deltaKg > 0.0 && next > current) {
            val safety = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                exercise = ExerciseSafetyCandidate(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    secondaryMuscles = ex.secondaryMuscles,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    isBodyweight = ex.isBodyweight,
                    targetWeight = next,
                ),
                proposedWeightKg = next,
                currentSetWeightKg = set.weightKg
                    ?: lastValidWeightBySetKey[key]
                    ?: knownBaseWeightBySetKey[key]
                    ?: set.previousWeightKg,
                data = snapshot.toSafetySnapshot(),
            )
            if (!safety.allowed) {
                val safeFallback = if (lastValidWeightBySetKey.containsKey(key)) {
                    lastValidWeightBySetKey[key]
                } else {
                    set.weightKg
                        ?: knownBaseWeightBySetKey[key]
                        ?: set.previousWeightKg
                        ?: safety.comparisonBaseWeightKg.takeIf { it > 0.0 }
                }
                return if (safety.requiresUserConfirmation && safety.canOverrideWithConfirmation) {
                    if (confirmedWeightBySetKey[key] != next) {
                        WeightAdjustOutcome.RequiresConfirmation(
                            PendingWeightJumpConfirmation(
                                exerciseIndex = exerciseIndex,
                                setIndex = setIndex,
                                exerciseName = ex.name,
                                newWeightKg = next,
                                baselineWeightKg = safety.baselineBestWeightKg,
                                fallbackWeightKg = safeFallback,
                                reasons = safety.vetoReasons,
                                advisories = safety.advisories,
                            ),
                        )
                    } else {
                        acceptAdjustedWeight(key, nextWeight)
                        WeightAdjustOutcome.Updated(nextWeight)
                    }
                } else {
                    lastVetoedSetKey = key
                    WeightAdjustOutcome.Vetoed(
                        safety.vetoReasons.firstOrNull() ?: "Повышение веса ограничено Safety Guard.",
                    )
                }
            }
        }

        acceptAdjustedWeight(key, nextWeight)
        return WeightAdjustOutcome.Updated(nextWeight)
    }

    private fun acceptAdjustedWeight(key: String, nextWeight: Double?) {
        lastValidWeightBySetKey[key] = nextWeight
        if (nextWeight != null && nextWeight > 0.0) {
            knownBaseWeightBySetKey[key] = nextWeight
        }
        if (confirmedWeightBySetKey[key] != nextWeight) {
            confirmedWeightBySetKey.remove(key)
        }
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
        }
    }

    fun confirmPendingWeightJump(
        draft: WorkoutSession?,
        pending: PendingWeightJumpConfirmation,
    ) {
        val key = draft?.exercises?.getOrNull(pending.exerciseIndex)?.let {
            setKey(it, pending.setIndex)
        } ?: return
        confirmedWeightBySetKey[key] = pending.newWeightKg
        lastValidWeightBySetKey[key] = pending.newWeightKg
        if (pending.newWeightKg > 0.0) {
            knownBaseWeightBySetKey[key] = pending.newWeightKg
        }
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
        }
    }

    fun resolveDismissFallback(
        draft: WorkoutSession?,
        pending: PendingWeightJumpConfirmation,
    ): Double? {
        val targetEx = draft?.exercises?.getOrNull(pending.exerciseIndex) ?: return null
        val currentSet = targetEx.sets.getOrNull(pending.setIndex) ?: return null
        val key = setKey(targetEx, pending.setIndex)
        val safeFallback = pending.fallbackWeightKg
            ?: if (lastValidWeightBySetKey.containsKey(key)) {
                lastValidWeightBySetKey[key]
            } else {
                currentSet.previousWeightKg
                    ?: knownBaseWeightBySetKey[key]
                    ?: pending.baselineWeightKg.takeIf { it > 0.0 }
            }
        lastValidWeightBySetKey[key] = safeFallback
        confirmedWeightBySetKey.remove(key)
        return safeFallback
    }

    fun trackAddedSet(exercise: WorkoutExercise) {
        val newIdx = exercise.sets.lastIndex
        val newSet = exercise.sets.getOrNull(newIdx) ?: return
        val newKey = setKey(exercise, newIdx)
        lastValidWeightBySetKey[newKey] = newSet.weightKg
        val base = newSet.weightKg?.takeIf { it > 0.0 } ?: newSet.previousWeightKg?.takeIf { it > 0.0 }
        if (base != null) {
            knownBaseWeightBySetKey[newKey] = base
        }
    }

    fun trackRemovedSet(exercise: WorkoutExercise, setIndex: Int) {
        val key = setKey(exercise, setIndex)
        lastValidWeightBySetKey.remove(key)
        knownBaseWeightBySetKey.remove(key)
        confirmedWeightBySetKey.remove(key)
        if (lastVetoedSetKey == key) {
            lastVetoedSetKey = null
        }
    }

    fun trackRestoredSet(exercise: WorkoutExercise, originalIndex: Int) {
        val restoredIdx = originalIndex.coerceIn(0, (exercise.sets.size - 1).coerceAtLeast(0))
        val restoredSet = exercise.sets.getOrNull(restoredIdx) ?: return
        val key = setKey(exercise, restoredIdx)
        lastValidWeightBySetKey[key] = restoredSet.weightKg
        val base = restoredSet.weightKg?.takeIf { it > 0.0 } ?: restoredSet.previousWeightKg?.takeIf { it > 0.0 }
        if (base != null) {
            knownBaseWeightBySetKey[key] = base
        }
    }

    fun trackExerciseAdded(exercise: WorkoutExercise) {
        exercise.sets.forEachIndexed { setIdx, st ->
            val key = setKey(exercise, setIdx)
            lastValidWeightBySetKey[key] = st.weightKg
            val base = st.weightKg?.takeIf { it > 0.0 } ?: st.previousWeightKg?.takeIf { it > 0.0 }
            if (base != null) {
                knownBaseWeightBySetKey[key] = base
            }
        }
    }

    fun trackExerciseRemoved(exercise: WorkoutExercise) {
        val prefix = "${exercise.id}_"
        lastValidWeightBySetKey.keys.removeAll { it.startsWith(prefix) }
        knownBaseWeightBySetKey.keys.removeAll { it.startsWith(prefix) }
        confirmedWeightBySetKey.keys.removeAll { it.startsWith(prefix) }
        if (lastVetoedSetKey?.startsWith(prefix) == true) {
            lastVetoedSetKey = null
        }
    }

    fun sanitizeDraftWeightsForPersistence(
        draft: WorkoutSession,
        snapshot: WorkoutsSnapshot?,
    ): WorkoutSession {
        snapshot ?: return draft
        val safetySnapshot = snapshot.toSafetySnapshot()
        var modified = false
        val updatedExercises = draft.exercises.map { ex ->
            if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, snapshot.customExercises)) {
                ex
            } else {
                var exModified = false
                val updatedSets = ex.sets.mapIndexed { setIndex, set ->
                    val setToken = set.setId ?: "idx_$setIndex"
                    val key = "${ex.id}_$setToken"
                    val proposed = set.weightKg
                    val hasValidTracking = lastValidWeightBySetKey.containsKey(key)
                    val trackedValid = lastValidWeightBySetKey[key]
                    val matchesAcceptedWeight = hasValidTracking && trackedValid == proposed
                    val isExplicitlyConfirmed = confirmedWeightBySetKey[key] == proposed

                    if (proposed != null && !matchesAcceptedWeight && !isExplicitlyConfirmed) {
                        val currentBase = trackedValid?.takeIf { it != proposed }
                            ?: knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
                            ?: set.previousWeightKg
                        val check = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                            exercise = ExerciseSafetyCandidate(
                                exerciseId = ex.exerciseId,
                                name = ex.name,
                                targetMuscle = ex.targetMuscle.rawKey,
                                secondaryMuscles = ex.secondaryMuscles,
                                requiredEquipment = ex.requiredEquipment?.rawKey,
                                isBodyweight = ex.isBodyweight,
                                targetWeight = proposed,
                            ),
                            proposedWeightKg = proposed,
                            currentSetWeightKg = currentBase,
                            data = safetySnapshot,
                        )
                        if (!check.allowed) {
                            exModified = true
                            modified = true
                            val fallback = if (hasValidTracking) {
                                trackedValid?.takeIf { it != proposed }
                            } else {
                                knownBaseWeightBySetKey[key]?.takeIf { it != proposed }
                                    ?: set.previousWeightKg
                                    ?: check.comparisonBaseWeightKg.takeIf { it > 0.0 }
                            }
                            set.copy(weightKg = fallback)
                        } else {
                            set
                        }
                    } else {
                        set
                    }
                }
                if (exModified) ex.copy(sets = updatedSets) else ex
            }
        }
        return if (modified) draft.copy(exercises = updatedExercises) else draft
    }
}
