package com.formcore.core.domain

import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PersonalRecordInfo
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.util.UUID
import kotlin.math.ceil
import kotlin.math.round

object RestTimerEngine {
    const val MIN_REST_SECONDS = 5
    const val MAX_REST_SECONDS = 3600

    fun start(
        durationSeconds: Int,
        exerciseId: String? = null,
        exerciseName: String = "",
        nowMs: Long,
    ): RestTimerState {
        val safeDuration = durationSeconds.coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
        return RestTimerState(
            totalSeconds = safeDuration,
            endTimestampMs = nowMs + safeDuration * 1000L,
            pausedRemainingSeconds = null,
            exerciseId = exerciseId,
            exerciseName = exerciseName,
        )
    }

    fun isPaused(state: RestTimerState?): Boolean =
        state != null && state.endTimestampMs == null && state.pausedRemainingSeconds != null

    fun remainingSeconds(state: RestTimerState?, nowMs: Long): Int {
        if (state == null) return 0
        state.pausedRemainingSeconds?.let { return it.coerceAtLeast(0) }
        val endMs = state.endTimestampMs ?: return 0
        val diffMs = endMs - nowMs
        if (diffMs <= 0L) return 0
        return ceil(diffMs / 1000.0).toInt().coerceAtLeast(1)
    }

    fun isExpired(state: RestTimerState?, nowMs: Long): Boolean {
        if (state == null) return false
        val paused = state.pausedRemainingSeconds
        if (paused != null) return paused <= 0
        val endMs = state.endTimestampMs ?: return false
        return nowMs >= endMs
    }

    fun pause(state: RestTimerState?, nowMs: Long): RestTimerState? {
        if (state == null) return null
        if (isPaused(state)) return state
        val remaining = remainingSeconds(state, nowMs)
        if (remaining <= 0) return null
        return state.copy(
            endTimestampMs = null,
            pausedRemainingSeconds = remaining,
        )
    }

    fun resume(state: RestTimerState?, nowMs: Long): RestTimerState? {
        if (state == null) return null
        if (!isPaused(state)) return state
        val remaining = (state.pausedRemainingSeconds ?: 0).coerceAtLeast(0)
        if (remaining <= 0) return null
        return state.copy(
            endTimestampMs = nowMs + remaining * 1000L,
            pausedRemainingSeconds = null,
        )
    }

    fun adjustRemaining(state: RestTimerState?, deltaSeconds: Int, nowMs: Long): RestTimerState? {
        if (state == null) return null
        val currentRemaining = remainingSeconds(state, nowMs)
        val nextRemaining = currentRemaining + deltaSeconds
        if (nextRemaining <= 0) return null
        val clamped = nextRemaining.coerceAtMost(MAX_REST_SECONDS)
        val nextTotal = maxOf(state.totalSeconds, clamped)
        return if (isPaused(state)) {
            state.copy(
                totalSeconds = nextTotal,
                pausedRemainingSeconds = clamped,
            )
        } else {
            state.copy(
                totalSeconds = nextTotal,
                endTimestampMs = nowMs + clamped * 1000L,
                pausedRemainingSeconds = null,
            )
        }
    }

    fun setDurationPreset(state: RestTimerState?, newDurationSeconds: Int, nowMs: Long): RestTimerState {
        val clamped = newDurationSeconds.coerceIn(MIN_REST_SECONDS, MAX_REST_SECONDS)
        return if (state == null) {
            start(durationSeconds = clamped, nowMs = nowMs)
        } else if (isPaused(state)) {
            state.copy(
                totalSeconds = clamped,
                endTimestampMs = null,
                pausedRemainingSeconds = clamped,
            )
        } else {
            state.copy(
                totalSeconds = clamped,
                endTimestampMs = nowMs + clamped * 1000L,
                pausedRemainingSeconds = null,
            )
        }
    }

    fun progressFraction(state: RestTimerState?, nowMs: Long): Float {
        if (state == null || state.totalSeconds <= 0) return 0f
        val rem = remainingSeconds(state, nowMs)
        return (rem.toFloat() / state.totalSeconds.toFloat()).coerceIn(0f, 1f)
    }
}

sealed interface SetToggleOutcome {
    data class Updated(
        val exercises: List<WorkoutExercise>,
        val markedCompleted: Boolean,
    ) : SetToggleOutcome

    data class ValidationError(
        val exerciseIndex: Int,
        val setIndex: Int,
        val message: String,
    ) : SetToggleOutcome
}

data class RemoveSetOutcome(
    val exercises: List<WorkoutExercise>,
    val removedSet: ExerciseSet?,
    val removedIndex: Int,
)

object ActiveWorkoutEngine {

    private val POSITIONAL_ID_REGEX = Regex("^ex_\\d+(_\\d+)?$", RegexOption.IGNORE_CASE)

    private fun isPositionalId(rawId: String?): Boolean {
        if (rawId.isNullOrBlank()) return true
        return POSITIONAL_ID_REGEX.matches(rawId.trim())
    }

    fun newSetId(): String = "set_${UUID.randomUUID().toString().take(8)}"

    fun ensureStableSetIds(exercises: List<WorkoutExercise>): List<WorkoutExercise> {
        var changed = false
        val updated = exercises.map { ex ->
            val setsNeedIds = ex.sets.any { it.setId.isNullOrBlank() }
            if (!setsNeedIds) {
                ex
            } else {
                changed = true
                ex.copy(
                    sets = ex.sets.map { st ->
                        if (st.setId.isNullOrBlank()) st.copy(setId = newSetId()) else st
                    },
                )
            }
        }
        return if (changed) updated else exercises
    }

    fun isExerciseBodyweightOnly(
        exercise: WorkoutExercise,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): Boolean = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
        exerciseId = exercise.exerciseId,
        name = exercise.name,
        targetMuscle = exercise.targetMuscle.rawKey,
        isBodyweight = exercise.isBodyweight,
        requiredEquipment = exercise.requiredEquipment?.rawKey,
        customExercises = customExercises,
    )

    fun toggleSetCompleted(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
    ): SetToggleOutcome {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return SetToggleOutcome.Updated(exercises, false)
        val targetSet = targetEx.sets.getOrNull(setIndex) ?: return SetToggleOutcome.Updated(exercises, false)

        if (!targetSet.completed && targetSet.reps <= 0) {
            return SetToggleOutcome.ValidationError(
                exerciseIndex = exerciseIndex,
                setIndex = setIndex,
                message = "Укажите количество повторений больше 0, чтобы отметить подход выполненным.",
            )
        }

        val nextCompleted = !targetSet.completed
        val updated = exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) {
                ex
            } else {
                ex.copy(
                    sets = ex.sets.mapIndexed { sIdx, st ->
                        if (sIdx != setIndex) st
                        else st.copy(completed = nextCompleted, isAutoFilled = false)
                    },
                )
            }
        }
        return SetToggleOutcome.Updated(exercises = updated, markedCompleted = nextCompleted)
    }

    fun updateSetWeight(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        newWeightKg: Double?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        if (setIndex !in targetEx.sets.indices) return exercises
        if (isExerciseBodyweightOnly(targetEx, customExercises)) return exercises

        val sanitized = newWeightKg?.let { raw ->
            if (!raw.isFinite() || raw < 0.0) null
            else (round(raw.coerceIn(0.0, 999.0) * 10.0) / 10.0)
        }

        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    if (sIdx != setIndex) st
                    else st.copy(weightKg = sanitized, isAutoFilled = false)
                },
            )
        }
    }

    fun updateSetReps(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        newReps: Int,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        if (setIndex !in targetEx.sets.indices) return exercises
        val clamped = newReps.coerceIn(0, 999)

        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    if (sIdx != setIndex) st
                    else st.copy(reps = clamped, isAutoFilled = false)
                },
            )
        }
    }

    fun updateSetNote(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        note: String?,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        if (setIndex !in targetEx.sets.indices) return exercises
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    if (sIdx != setIndex) st else st.copy(note = note)
                },
            )
        }
    }

    fun updateSetRir(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        rir: Int?,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        if (setIndex !in targetEx.sets.indices) return exercises
        val sanitized = SetEffortMath.sanitizeRir(rir)
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    if (sIdx != setIndex) st else st.copy(rir = sanitized, isAutoFilled = false)
                },
            )
        }
    }

    fun updateSetRpe(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        rpe: Int?,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        if (setIndex !in targetEx.sets.indices) return exercises
        val sanitized = SetEffortMath.sanitizeRpe(rpe)
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    if (sIdx != setIndex) st else st.copy(rpe = sanitized, isAutoFilled = false)
                },
            )
        }
    }

    fun updateSetType(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
        setType: SetType,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        if (setIndex !in targetEx.sets.indices) return exercises
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    if (sIdx != setIndex) st else st.copy(setType = setType, isAutoFilled = false)
                },
            )
        }
    }

    fun addSet(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        previousWorkoutSets: List<ExerciseSet>? = null,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        val bwOnly = isExerciseBodyweightOnly(targetEx, customExercises)
        val sourceSet = targetEx.sets.lastOrNull() ?: previousWorkoutSets?.lastOrNull()
        val copiedReps = sourceSet?.reps?.takeIf { it > 0 } ?: 0
        val inheritedType = if (sourceSet?.setType == SetType.WARMUP) {
            SetType.WORKING
        } else {
            sourceSet?.setType ?: SetType.WORKING
        }
        val newSet = ExerciseSet(
            setNumber = targetEx.sets.size + 1,
            weightKg = if (bwOnly) 0.0 else sourceSet?.weightKg,
            reps = copiedReps,
            completed = false,
            previousWeightKg = sourceSet?.weightKg,
            previousReps = sourceSet?.reps?.takeIf { it > 0 },
            isAutoFilled = false,
            rir = null,
            rpe = null,
            setType = inheritedType,
            setId = newSetId(),
        )
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(sets = ex.sets + newSet)
        }
    }

    fun removeSet(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        setIndex: Int,
    ): RemoveSetOutcome {
        val targetEx = exercises.getOrNull(exerciseIndex)
            ?: return RemoveSetOutcome(exercises, null, -1)
        if (targetEx.sets.size <= 1 || setIndex !in targetEx.sets.indices) {
            return RemoveSetOutcome(exercises, null, -1)
        }
        val removed = targetEx.sets[setIndex]
        val nextSets = targetEx.sets
            .filterIndexed { idx, _ -> idx != setIndex }
            .mapIndexed { idx, st -> st.copy(setNumber = idx + 1) }

        val updated = exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex else ex.copy(sets = nextSets)
        }
        return RemoveSetOutcome(exercises = updated, removedSet = removed, removedIndex = setIndex)
    }

    fun restoreSet(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        deletedSet: ExerciseSet,
        originalIndex: Int,
    ): List<WorkoutExercise> {
        val targetEx = exercises.getOrNull(exerciseIndex) ?: return exercises
        val mutable = targetEx.sets.toMutableList()
        val safeIdx = originalIndex.coerceIn(0, mutable.size)
        mutable.add(safeIdx, deletedSet)
        val reindexed = mutable.mapIndexed { idx, st -> st.copy(setNumber = idx + 1) }
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex else ex.copy(sets = reindexed)
        }
    }

    fun toggleSkipExercise(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
    ): List<WorkoutExercise> {
        if (exerciseIndex !in exercises.indices) return exercises
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex
            else ex.copy(skipped = !(ex.skipped == true))
        }
    }

    fun updateExerciseRestSeconds(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
        restSeconds: Int,
    ): List<WorkoutExercise> {
        if (exerciseIndex !in exercises.indices) return exercises
        val clamped = restSeconds.coerceIn(RestTimerEngine.MIN_REST_SECONDS, RestTimerEngine.MAX_REST_SECONDS)
        return exercises.mapIndexed { idx, ex ->
            if (idx != exerciseIndex) ex else ex.copy(restSeconds = clamped)
        }
    }

    fun removeExercise(
        exercises: List<WorkoutExercise>,
        exerciseIndex: Int,
    ): List<WorkoutExercise> {
        if (exerciseIndex !in exercises.indices) return exercises
        return exercises.filterIndexed { idx, _ -> idx != exerciseIndex }
    }

    fun buildWorkoutExerciseFromCatalogItem(
        item: ExerciseLibraryItem,
        snapshot: StartingWeightSnapshot,
        goal: String? = null,
        experience: String? = null,
        compoundStepKg: Double = 2.5,
        isolationStepKg: Double = 1.25,
        nowMs: Long = System.currentTimeMillis(),
        prefillFromHistoryOnly: Boolean = false,
    ): WorkoutExercise {
        val normPrimary = MuscleNormalizer.normalizeMuscleKeyPure(item.primaryMuscle) ?: MuscleGroup.QUADS_RECTUS
        val normSecondary = MuscleNormalizer.normalizeMuscleListPure(item.secondaryMuscles)
            .filter { it != normPrimary }
            .map { it.rawKey }
        val isTimed = ProgressionEngine.isTimedExercise(item.id, item.name)
        val repMin = if (isTimed) (item.defaultReps - 15).coerceAtLeast(15) else (item.defaultReps - 2).coerceAtLeast(1)
        val repMax = if (isTimed) (item.defaultReps + 15).coerceAtLeast(repMin) else (item.defaultReps + 2).coerceAtLeast(repMin)

        val template = ProgramExerciseTemplate(
            exerciseId = item.id,
            name = item.name,
            targetMuscle = normPrimary,
            secondaryMuscles = normSecondary,
            isBodyweight = item.isBodyweight,
            requiredEquipment = item.requiredEquipment,
            sets = item.defaultSets.coerceAtLeast(1),
            reps = item.defaultReps.coerceAtLeast(1),
            repsMin = repMin,
            repsMax = repMax,
            isTimed = isTimed,
            restSeconds = item.defaultRestSeconds.coerceAtLeast(15),
            technique = item.technique,
        )
        val rec = ProgressionEngine.recommendExercise(
            dayId = "quick_add",
            dayName = "Добавлено в тренировку",
            exerciseIndex = 0,
            exercise = template,
            programType = ProgramPeriodizationEngine.inferProgramTypeFromGoal(goal),
            compoundStepKg = compoundStepKg,
            isolationStepKg = isolationStepKg,
            snapshot = snapshot,
        )
        val setsCount = rec.recommendedSets.coerceAtLeast(1)
        val builtSets = if (prefillFromHistoryOnly) {
            val lookupExercise = WorkoutExercise(
                id = "lookup",
                exerciseId = item.id,
                name = item.name,
                targetMuscle = normPrimary,
                secondaryMuscles = normSecondary,
                isBodyweight = item.isBodyweight,
                requiredEquipment = item.requiredEquipment,
            )
            val lastHistSet = findPreviousExerciseSets(
                exercise = lookupExercise,
                historicalSessions = snapshot.sessions,
                customExercises = snapshot.customExercises,
            )?.lastOrNull()
            val setWeight = when {
                rec.isBodyweightOnly -> 0.0
                lastHistSet != null -> lastHistSet.weightKg?.takeIf { it > 0.0 }
                else -> null
            }
            val setReps = lastHistSet?.reps?.takeIf { it > 0 } ?: 0
            val prevWeight = lastHistSet?.weightKg?.takeIf { it > 0.0 }
            val prevReps = lastHistSet?.reps?.takeIf { it > 0 }
            List(setsCount) { idx ->
                ExerciseSet(
                    setNumber = idx + 1,
                    weightKg = setWeight,
                    reps = setReps,
                    completed = false,
                    previousWeightKg = prevWeight,
                    previousReps = prevReps,
                    isAutoFilled = lastHistSet != null,
                    setType = SetType.WORKING,
                    setId = newSetId(),
                )
            }
        } else {
            val setWeight = if (rec.isBodyweightOnly) 0.0 else rec.recommendedWeightKg.takeIf { it > 0.0 }
            List(setsCount) { idx ->
                ExerciseSet(
                    setNumber = idx + 1,
                    weightKg = setWeight,
                    reps = rec.recommendedReps.coerceAtLeast(1),
                    completed = false,
                    isAutoFilled = true,
                    setType = SetType.WORKING,
                    setId = newSetId(),
                )
            }
        }

        return WorkoutExercise(
            id = "ex_${nowMs}_${UUID.randomUUID().toString().take(6)}",
            exerciseId = item.id,
            name = item.name,
            targetMuscle = normPrimary,
            secondaryMuscles = normSecondary,
            isBodyweight = item.isBodyweight,
            requiredEquipment = item.requiredEquipment,
            sets = builtSets,
            restSeconds = item.defaultRestSeconds.coerceAtLeast(15),
            technique = item.technique,
            skipped = false,
            targetRepsMin = repMin,
            targetRepsMax = repMax,
            isTimed = isTimed,
            progressionRecommendationRu = rec.rationaleRu,
        )
    }

    fun findPreviousExerciseSets(
        exercise: WorkoutExercise,
        historicalSessions: List<WorkoutSession>,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<ExerciseSet>? {
        val targetEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            customExercises = customExercises,
            preferredPrimaryMuscle = exercise.targetMuscle.rawKey,
        )
        val normTargetName = SafetyGuard.normalizeSafetyToken(exercise.name)

        val sortedCompleted = historicalSessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED && it.exercises.isNotEmpty() }
            .sortedWith { a, b ->
                val dateCmp = b.date.compareTo(a.date)
                if (dateCmp != 0) dateCmp else (b.completedAt ?: 0L).compareTo(a.completedAt ?: 0L)
            }

        for (session in sortedCompleted) {
            for (histEx in session.exercises) {
                if (histEx.skipped == true || histEx.sets.isEmpty()) continue
                val histEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                    exerciseId = histEx.exerciseId,
                    exerciseName = histEx.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = histEx.targetMuscle.rawKey,
                )
                val matches = when {
                    targetEntry != null && histEntry != null -> targetEntry.id == histEntry.id
                    exercise.exerciseId.isNotBlank() && histEx.exerciseId == exercise.exerciseId -> true
                    else -> normTargetName.isNotEmpty() && SafetyGuard.normalizeSafetyToken(histEx.name) == normTargetName
                }
                if (matches) {
                    val completedSets = histEx.sets.filter { it.completed }
                    if (completedSets.isNotEmpty()) return completedSets
                }
            }
        }
        return null
    }

    fun detectPersonalRecords(
        exercises: List<WorkoutExercise>,
        historicalSessions: List<WorkoutSession>,
        workoutDate: String,
        currentSessionId: String? = null,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): List<PersonalRecordInfo> {
        val prs = mutableListOf<PersonalRecordInfo>()
        val completedHistory = historicalSessions.filter {
            it.status == WorkoutSessionStatus.COMPLETED && it.id != currentSessionId
        }

        for (ex in exercises) {
            if (ex.skipped == true) continue
            val bwOnly = isExerciseBodyweightOnly(ex, customExercises)
            val catalogEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                exerciseId = ex.exerciseId,
                exerciseName = ex.name,
                customExercises = customExercises,
                preferredPrimaryMuscle = ex.targetMuscle.rawKey,
            )
            val isBw = bwOnly || ex.isBodyweight || (catalogEntry?.isBodyweight == true)

            var prevMaxWeight: Double? = null
            var prevMaxRepsAtWeight = 0
            var prevMaxReps = 0
            val targetNameNorm = SafetyGuard.normalizeSafetyToken(ex.name)

            for (histSession in completedHistory) {
                for (histEx in histSession.exercises) {
                    if (histEx.skipped == true) continue
                    val histEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                        exerciseId = histEx.exerciseId,
                        exerciseName = histEx.name,
                        customExercises = customExercises,
                        preferredPrimaryMuscle = histEx.targetMuscle.rawKey,
                    )
                    val exIdNonPositional = ex.exerciseId.takeIf { !isPositionalId(it) }
                    val histIdNonPositional = histEx.exerciseId.takeIf { !isPositionalId(it) }
                    val sameExercise = when {
                        catalogEntry != null && histEntry != null -> catalogEntry.id == histEntry.id
                        exIdNonPositional != null && histIdNonPositional != null &&
                            exIdNonPositional == histIdNonPositional -> true
                        else -> targetNameNorm.isNotEmpty() &&
                            SafetyGuard.normalizeSafetyToken(histEx.name) == targetNameNorm
                    }
                    if (!sameExercise) continue
                    for (st in histEx.sets) {
                        if (!st.completed || st.setType == SetType.WARMUP) continue
                        val w = st.weightKg?.takeIf { it.isFinite() && it > 0.0 }
                        val r = st.reps.coerceAtLeast(0)
                        if (w != null) {
                            val currentBest = prevMaxWeight ?: 0.0
                            if (w > currentBest || (w == currentBest && r > prevMaxRepsAtWeight)) {
                                prevMaxWeight = w
                                prevMaxRepsAtWeight = r
                            }
                        }
                        if (r > prevMaxReps) {
                            prevMaxReps = r
                        }
                    }
                }
            }

            var sessionMaxWeight = 0.0
            var sessionMaxRepsAtMax = 0
            var sessionMaxReps = 0

            for (s in ex.sets) {
                if (!s.completed || s.setType == SetType.WARMUP) continue
                val rawW = s.weightKg?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0
                val w = if (bwOnly) 0.0 else rawW
                val r = s.reps.coerceAtLeast(0)

                if (!bwOnly && w > 0.0) {
                    if (w > sessionMaxWeight || (w == sessionMaxWeight && r > sessionMaxRepsAtMax)) {
                        sessionMaxWeight = w
                        sessionMaxRepsAtMax = r
                    }
                }
                if (r > sessionMaxReps && (bwOnly || isBw || w > 0.0)) {
                    sessionMaxReps = r
                }
            }

            if (!bwOnly && sessionMaxWeight > 0.0) {
                val beatsWeight = prevMaxWeight == null ||
                    sessionMaxWeight > prevMaxWeight ||
                    (sessionMaxWeight == prevMaxWeight && sessionMaxRepsAtMax > prevMaxRepsAtWeight)
                if (beatsWeight) {
                    prs.add(
                        PersonalRecordInfo(
                            exerciseName = ex.name,
                            recordType = "weight",
                            weightKg = sessionMaxWeight,
                            reps = sessionMaxRepsAtMax,
                            date = workoutDate,
                            isNew = true,
                        ),
                    )
                }
            } else if ((bwOnly || isBw) && sessionMaxReps > 0 && sessionMaxReps > prevMaxReps) {
                prs.add(
                    PersonalRecordInfo(
                        exerciseName = ex.name,
                        recordType = "reps",
                        weightKg = null,
                        reps = sessionMaxReps,
                        date = workoutDate,
                        isNew = true,
                    ),
                )
            }
        }
        return prs
    }

    fun finalizeCompletedSession(
        draft: WorkoutSession,
        historicalSessions: List<WorkoutSession>,
        profileWeightKg: Double?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        notes: String? = draft.notes,
        sessionRpe: Int? = draft.sessionRpe,
        endTimestampMs: Long,
        endTimeFormatted: String,
    ): Result<WorkoutSession> {
        val sanitizedExercises = draft.exercises.map { ex ->
            ex.copy(
                sets = ex.sets.mapIndexed { sIdx, st ->
                    st.copy(
                        setNumber = if (st.setNumber > 0) st.setNumber else sIdx + 1,
                        rir = SetEffortMath.sanitizeRir(st.rir),
                        rpe = SetEffortMath.sanitizeRpe(st.rpe),
                    )
                },
            )
        }
        val metrics = CoreMath.calculateWorkoutMetrics(
            exercises = sanitizedExercises,
            userBodyWeightKg = profileWeightKg,
        )
        if (metrics.completedSets <= 0) {
            return Result.failure(
                IllegalStateException("Отметьте хотя бы один рабочий выполненный подход перед завершением тренировки."),
            )
        }

        val timing = WorkoutDurationCalculator.finalizeWorkoutTiming(
            startTimestampMs = draft.startTimestamp,
            accumulatedPausedMs = draft.accumulatedPausedMs,
            pausedAtTimestampMs = draft.pausedAtTimestamp,
            durationSecondsFallback = draft.durationSeconds,
            durationMinutesFallback = draft.durationMinutes,
            endTimestampMs = endTimestampMs,
        )

        val prs = detectPersonalRecords(
            exercises = sanitizedExercises,
            historicalSessions = historicalSessions,
            workoutDate = draft.date,
            currentSessionId = draft.id,
            customExercises = customExercises,
        )

        val safeBodyWeight = profileWeightKg?.takeIf { it.isFinite() && it > 0.0 }
        val completed = draft.copy(
            startTimestamp = timing.startTimestampMs,
            endTimestamp = timing.endTimestampMs,
            endTime = endTimeFormatted,
            accumulatedPausedMs = timing.accumulatedPausedMs,
            pausedAtTimestamp = null,
            durationSeconds = timing.durationSeconds,
            durationMinutes = timing.durationMinutes,
            exercises = sanitizedExercises,
            totalVolumeKg = metrics.totalVolumeKg.toDouble(),
            completedSets = metrics.completedSets,
            totalReps = metrics.totalReps,
            bodyWeightKgAtWorkout = safeBodyWeight,
            notes = notes?.takeIf { it.isNotBlank() },
            sessionRpe = SetEffortMath.sanitizeRpe(sessionRpe),
            status = WorkoutSessionStatus.COMPLETED,
            completedAt = endTimestampMs,
            personalRecords = prs,
        )
        return Result.success(completed)
    }

    fun createRepeatedWorkoutSession(
        source: WorkoutSession,
        todayDateIso: String,
        startTimeHHmm: String,
        nowMs: Long,
    ): WorkoutSession {
        val newSessionId = "sess_${nowMs}_${UUID.randomUUID().toString().take(6)}"
        val copiedExercises = source.exercises.mapIndexed { exIdx, ex ->
            val newExId = "ex_${nowMs}_$exIdx"
            val copiedSets = ex.sets.mapIndexed { setIdx, set ->
                set.copy(
                    setNumber = if (set.setNumber > 0) set.setNumber else setIdx + 1,
                    completed = false,
                    previousWeightKg = set.weightKg,
                    previousReps = set.reps.takeIf { it > 0 },
                    isAutoFilled = false,
                    rir = null,
                    rpe = null,
                    setId = "${newExId}_s${setIdx + 1}",
                )
            }
            ex.copy(
                id = newExId,
                sets = copiedSets,
                skipped = false,
            )
        }
        return WorkoutSession(
            id = newSessionId,
            programId = source.programId,
            programName = source.programName,
            programDayId = source.programDayId,
            programDayName = source.programDayName,
            programSnapshot = source.programSnapshot,
            name = source.name.ifBlank { "Повтор тренировки" },
            date = todayDateIso,
            startTime = startTimeHHmm,
            startTimestamp = nowMs,
            accumulatedPausedMs = 0L,
            durationMinutes = 0,
            exercises = copiedExercises,
            totalVolumeKg = 0.0,
            completedSets = 0,
            totalReps = null,
            notes = source.notes,
            status = WorkoutSessionStatus.IN_PROGRESS,
            personalRecords = emptyList(),
            completedAt = null,
            postWorkoutWellbeing = null,
            postWorkoutWellbeingAt = null,
            postWorkoutWellbeingStatus = null,
            sessionRpe = null,
            occurredAtEpochMs = nowMs,
        )
    }
}
