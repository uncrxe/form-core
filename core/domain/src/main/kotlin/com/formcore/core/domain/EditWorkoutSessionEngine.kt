package com.formcore.core.domain

import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.util.UUID
import kotlin.math.round
import kotlin.math.roundToInt

data class EditWorkoutSessionDraft(
    val sessionId: String,
    val originalDurationMinutes: Int,
    val name: String,
    val date: String,
    val durationMinutes: Int,
    val notes: String,
    val exercises: List<WorkoutExercise>,
    val resolvedBodyWeightKg: Double?,
)

object EditWorkoutSessionEngine {

    fun createDraft(
        session: WorkoutSession,
        fallbackUserBodyWeightKg: Double? = null,
    ): Result<EditWorkoutSessionDraft> {
        if (session.status != WorkoutSessionStatus.COMPLETED) {
            return Result.failure(
                IllegalStateException("Редактировать можно только завершённые тренировки."),
            )
        }
        val baseDurationMinutes = session.durationMinutes.takeIf { it > 0 }
            ?: session.durationSeconds?.takeIf { it > 0 }?.let { (it / 60.0).roundToInt().coerceAtLeast(1) }
            ?: 45
        val clonedExercises = session.exercises.map { ex ->
            ex.copy(
                secondaryMuscles = ex.secondaryMuscles.toList(),
                sets = ex.sets.mapIndexed { idx, st ->
                    st.copy(
                        setNumber = idx + 1,
                        setId = st.setId?.takeIf { it.isNotBlank() } ?: ActiveWorkoutEngine.newSetId(),
                    )
                },
            )
        }
        val resolvedBw = MuscleLoadEngine.resolveSessionBodyWeightKg(
            session = session,
            fallbackActiveBodyWeightKg = fallbackUserBodyWeightKg,
        )
        return Result.success(
            EditWorkoutSessionDraft(
                sessionId = session.id,
                originalDurationMinutes = baseDurationMinutes,
                name = session.name,
                date = session.date,
                durationMinutes = baseDurationMinutes,
                notes = session.notes.orEmpty(),
                exercises = clonedExercises,
                resolvedBodyWeightKg = resolvedBw,
            ),
        )
    }

    fun isDirty(
        original: WorkoutSession,
        draft: EditWorkoutSessionDraft,
    ): Boolean {
        if (draft.name.trim() != original.name.trim()) return true
        if (draft.date.trim() != original.date.trim()) return true
        val origDur = original.durationMinutes.takeIf { it > 0 }
            ?: original.durationSeconds?.takeIf { it > 0 }?.let { (it / 60.0).roundToInt().coerceAtLeast(1) }
            ?: 45
        if (draft.durationMinutes != origDur) return true
        if (draft.notes.trim() != original.notes.orEmpty().trim()) return true
        if (draft.exercises.size != original.exercises.size) return true
        return draft.exercises.zip(original.exercises).any { (dEx, oEx) ->
            dEx.id != oEx.id ||
                dEx.name.trim() != oEx.name.trim() ||
                dEx.sets.size != oEx.sets.size ||
                dEx.sets.zip(oEx.sets).any { (dSet, oSet) ->
                    dSet.weightKg != oSet.weightKg ||
                        dSet.reps != oSet.reps ||
                        dSet.completed != oSet.completed ||
                        dSet.note.orEmpty().trim() != oSet.note.orEmpty().trim() ||
                        dSet.setType != oSet.setType ||
                        dSet.rir != oSet.rir ||
                        dSet.rpe != oSet.rpe
                }
        }
    }

    fun updateName(draft: EditWorkoutSessionDraft, name: String): EditWorkoutSessionDraft =
        draft.copy(name = name)

    fun updateDate(draft: EditWorkoutSessionDraft, date: String): EditWorkoutSessionDraft =
        draft.copy(date = date)

    fun updateDurationMinutes(draft: EditWorkoutSessionDraft, minutes: Int): EditWorkoutSessionDraft =
        draft.copy(durationMinutes = minutes.coerceIn(0, 600))

    fun updateNotes(draft: EditWorkoutSessionDraft, notes: String): EditWorkoutSessionDraft =
        draft.copy(notes = notes)

    fun renameExercise(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        newName: String,
    ): EditWorkoutSessionDraft {
        if (exerciseIndex !in draft.exercises.indices) return draft
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, ex ->
                if (idx != exerciseIndex) ex else ex.copy(name = newName)
            },
        )
    }

    fun moveExercise(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        delta: Int,
    ): EditWorkoutSessionDraft {
        val targetIndex = exerciseIndex + delta
        if (exerciseIndex !in draft.exercises.indices || targetIndex !in draft.exercises.indices) {
            return draft
        }
        val mutable = draft.exercises.toMutableList()
        val moved = mutable.removeAt(exerciseIndex)
        mutable.add(targetIndex, moved)
        return draft.copy(exercises = mutable)
    }

    fun removeExercise(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
    ): EditWorkoutSessionDraft {
        if (exerciseIndex !in draft.exercises.indices) return draft
        return draft.copy(
            exercises = draft.exercises.filterIndexed { idx, _ -> idx != exerciseIndex },
        )
    }

    fun addExerciseFromCatalog(
        draft: EditWorkoutSessionDraft,
        item: ExerciseLibraryItem,
        snapshot: StartingWeightSnapshot,
        nowMs: Long = System.currentTimeMillis(),
    ): EditWorkoutSessionDraft {
        val built = ActiveWorkoutEngine.buildWorkoutExerciseFromCatalogItem(
            item = item,
            snapshot = snapshot,
            nowMs = nowMs,
        )
        val bwOnly = ActiveWorkoutEngine.isExerciseBodyweightOnly(built, snapshot.customExercises)
        val readyExercise = built.copy(
            id = if (built.id.isNotBlank()) built.id else "ex_${nowMs}_${UUID.randomUUID().toString().take(6)}",
            sets = built.sets.mapIndexed { idx, st ->
                st.copy(
                    setNumber = idx + 1,
                    weightKg = if (bwOnly) 0.0 else st.weightKg,
                    completed = true,
                    isAutoFilled = false,
                )
            },
        )
        return draft.copy(exercises = draft.exercises + readyExercise)
    }

    fun addSet(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        val bwOnly = ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, customExercises)
        val lastSet = ex.sets.lastOrNull()
        val inheritedType = if (lastSet?.setType == SetType.WARMUP) {
            SetType.WORKING
        } else {
            lastSet?.setType ?: SetType.WORKING
        }
        val nextSet = ExerciseSet(
            setNumber = ex.sets.size + 1,
            weightKg = if (bwOnly) 0.0 else (lastSet?.weightKg ?: 0.0),
            reps = lastSet?.reps?.takeIf { it > 0 } ?: 10,
            completed = true,
            rir = null,
            rpe = null,
            setType = inheritedType,
            setId = ActiveWorkoutEngine.newSetId(),
        )
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item else item.copy(sets = item.sets + nextSet)
            },
        )
    }

    fun deleteSet(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (ex.sets.size <= 1 || setIndex !in ex.sets.indices) return draft
        val nextSets = ex.sets
            .filterIndexed { idx, _ -> idx != setIndex }
            .mapIndexed { idx, st -> st.copy(setNumber = idx + 1) }
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item else item.copy(sets = nextSets)
            },
        )
    }

    fun updateSetWeight(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
        weightKg: Double?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        if (ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, customExercises)) return draft
        val sanitized = weightKg?.let { raw ->
            if (!raw.isFinite() || raw < 0.0) null
            else round(raw.coerceIn(0.0, 999.0) * 10.0) / 10.0
        }
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, st ->
                        if (sIdx != setIndex) st else st.copy(weightKg = sanitized, isAutoFilled = false)
                    },
                )
            },
        )
    }

    fun updateSetReps(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
        reps: Int,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        val clamped = reps.coerceIn(0, 999)
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, st ->
                        if (sIdx != setIndex) st else st.copy(reps = clamped, isAutoFilled = false)
                    },
                )
            },
        )
    }

    fun toggleSetCompleted(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, st ->
                        if (sIdx != setIndex) st else st.copy(completed = !st.completed)
                    },
                )
            },
        )
    }

    fun updateSetNote(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
        note: String?,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, st ->
                        if (sIdx != setIndex) st else st.copy(note = note)
                    },
                )
            },
        )
    }

    fun updateSetType(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
        setType: SetType,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, s ->
                        if (sIdx != setIndex) s else s.copy(setType = setType)
                    },
                )
            },
        )
    }

    fun updateSetRir(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
        rir: Int?,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        val sanitized = SetEffortMath.sanitizeRir(rir)
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, s ->
                        if (sIdx != setIndex) s else s.copy(rir = sanitized)
                    },
                )
            },
        )
    }

    fun updateSetRpe(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
        rpe: Int?,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        if (setIndex !in ex.sets.indices) return draft
        val sanitized = SetEffortMath.sanitizeRpe(rpe)
        return draft.copy(
            exercises = draft.exercises.mapIndexed { idx, item ->
                if (idx != exerciseIndex) item
                else item.copy(
                    sets = item.sets.mapIndexed { sIdx, s ->
                        if (sIdx != setIndex) s else s.copy(rpe = sanitized)
                    },
                )
            },
        )
    }

    fun toggleSetWarmup(
        draft: EditWorkoutSessionDraft,
        exerciseIndex: Int,
        setIndex: Int,
    ): EditWorkoutSessionDraft {
        val ex = draft.exercises.getOrNull(exerciseIndex) ?: return draft
        val st = ex.sets.getOrNull(setIndex) ?: return draft
        val nextType = if (st.setType == SetType.WARMUP) SetType.WORKING else SetType.WARMUP
        return updateSetType(draft, exerciseIndex, setIndex, nextType)
    }

    fun previewMetrics(
        draft: EditWorkoutSessionDraft,
        original: WorkoutSession,
        fallbackUserBodyWeightKg: Double? = null,
    ): WorkoutLoadMetrics {
        val resolvedBw = draft.resolvedBodyWeightKg
            ?: MuscleLoadEngine.resolveSessionBodyWeightKg(original, fallbackUserBodyWeightKg)
        return CoreMath.calculateWorkoutMetrics(
            exercises = draft.exercises,
            userBodyWeightKg = resolvedBw,
        )
    }

    fun finalizeEditedSession(
        original: WorkoutSession,
        draft: EditWorkoutSessionDraft,
        historicalSessions: List<WorkoutSession>,
        fallbackUserBodyWeightKg: Double? = null,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): Result<WorkoutSession> {
        if (original.status != WorkoutSessionStatus.COMPLETED) {
            return Result.failure(
                IllegalStateException("Редактировать можно только завершённые тренировки."),
            )
        }
        val trimmedName = draft.name.trim()
        if (trimmedName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Введите название тренировки."))
        }
        val trimmedDate = draft.date.trim()
        if (!DateUtils.isValidIsoDateString(trimmedDate)) {
            return Result.failure(IllegalArgumentException("Укажите корректную дату (ГГГГ-ММ-ДД)."))
        }
        if (draft.durationMinutes !in 1..600) {
            return Result.failure(IllegalArgumentException("Длительность должна быть от 1 до 600 минут."))
        }
        if (draft.exercises.isEmpty()) {
            return Result.failure(IllegalArgumentException("Добавьте хотя бы одно упражнение."))
        }

        val normalizedExercises = draft.exercises.mapIndexed { exIdx, ex ->
            val cleanExName = ex.name.trim()
            if (cleanExName.isEmpty()) {
                return Result.failure(
                    IllegalArgumentException("Укажите название упражнения #${exIdx + 1}."),
                )
            }
            val bwOnly = ActiveWorkoutEngine.isExerciseBodyweightOnly(ex, customExercises)
            val cleanSets = ex.sets.mapIndexed { sIdx, st ->
                val cleanWeight = if (bwOnly) {
                    0.0
                } else {
                    st.weightKg?.takeIf { it.isFinite() && it >= 0.0 }?.let {
                        round(it.coerceIn(0.0, 999.0) * 10.0) / 10.0
                    }
                }
                st.copy(
                    setNumber = sIdx + 1,
                    weightKg = cleanWeight,
                    reps = st.reps.coerceIn(0, 999),
                    rir = SetEffortMath.sanitizeRir(st.rir),
                    rpe = SetEffortMath.sanitizeRpe(st.rpe),
                    note = st.note?.trim()?.takeIf { it.isNotEmpty() },
                    setId = st.setId?.takeIf { it.isNotBlank() } ?: ActiveWorkoutEngine.newSetId(),
                )
            }
            ex.copy(
                name = cleanExName,
                sets = cleanSets,
            )
        }

        val resolvedBw = MuscleLoadEngine.resolveSessionBodyWeightKg(
            session = original,
            fallbackActiveBodyWeightKg = fallbackUserBodyWeightKg,
        )
        val metrics = CoreMath.calculateWorkoutMetrics(
            exercises = normalizedExercises,
            userBodyWeightKg = resolvedBw,
        )
        if (metrics.completedSets <= 0) {
            return Result.failure(
                IllegalArgumentException("Отметьте хотя бы один выполненный подход."),
            )
        }

        val durationEdited = draft.durationMinutes != draft.originalDurationMinutes
        val nextDurationSeconds = if (durationEdited) {
            draft.durationMinutes * 60
        } else {
            original.durationSeconds ?: (draft.durationMinutes * 60)
        }

        val recalculatedPrs = ActiveWorkoutEngine.detectPersonalRecords(
            exercises = normalizedExercises,
            historicalSessions = historicalSessions,
            workoutDate = trimmedDate,
            currentSessionId = original.id,
            customExercises = customExercises,
        )

        return Result.success(
            original.copy(
                name = trimmedName,
                date = trimmedDate,
                durationMinutes = draft.durationMinutes,
                durationSeconds = nextDurationSeconds,
                notes = draft.notes.trim().takeIf { it.isNotEmpty() },
                exercises = normalizedExercises,
                totalVolumeKg = metrics.totalVolumeKg.toDouble(),
                completedSets = metrics.completedSets,
                totalReps = metrics.totalReps,
                personalRecords = recalculatedPrs,
                status = WorkoutSessionStatus.COMPLETED,
            ),
        )
    }
}
