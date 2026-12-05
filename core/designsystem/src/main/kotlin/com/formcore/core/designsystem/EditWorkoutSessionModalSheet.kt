package com.formcore.core.designsystem

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.EditWorkoutSessionDraft
import com.formcore.core.domain.EditWorkoutSessionEngine
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.SetType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import kotlin.math.round

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditWorkoutSessionModalSheet(
    session: WorkoutSession,
    historicalSessions: List<WorkoutSession>,
    customExercises: List<ExerciseLibraryItem>,
    userProfile: UserProfile?,
    externalError: String? = null,
    onSave: (WorkoutSession) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialDraftResult = remember(session.id) {
        EditWorkoutSessionEngine.createDraft(
            session = session,
            fallbackUserBodyWeightKg = userProfile?.weightKg,
        )
    }
    var draft by remember(session.id) {
        mutableStateOf(initialDraftResult.getOrNull())
    }
    var durationInput by remember(session.id) {
        mutableStateOf((initialDraftResult.getOrNull()?.durationMinutes ?: 45).toString())
    }
    var localError by remember(session.id) {
        mutableStateOf(initialDraftResult.exceptionOrNull()?.message)
    }
    var showCatalogPicker by remember(session.id) { mutableStateOf(false) }
    var exerciseIndexPendingDelete by remember(session.id) { mutableStateOf<Int?>(null) }
    var showDiscardDialog by remember(session.id) { mutableStateOf(false) }

    val attemptDismiss: () -> Unit = {
        if (showCatalogPicker) {
            showCatalogPicker = false
        } else {
            val currentDraft = draft
            if (currentDraft != null && EditWorkoutSessionEngine.isDirty(session, currentDraft)) {
                showDiscardDialog = true
            } else {
                onDismiss()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = attemptDismiss,
        sheetState = sheetState,
        containerColor = colors.emeraldCanvas,
        contentColor = colors.emeraldTextPrimary,
    ) {
        BackHandler(enabled = true, onBack = attemptDismiss)

        val currentDraft = draft
        if (currentDraft == null) {
            InvalidCompletedSessionContent(
                errorMessage = localError ?: externalError ?: "Редактировать можно только завершённые тренировки.",
                onDismiss = onDismiss,
            )
        } else if (showCatalogPicker) {
            EditSessionExerciseCatalogPicker(
                customExercises = customExercises,
                onSelectItem = { item ->
                    val snapshot = StartingWeightSnapshot(
                        profile = userProfile,
                        sessions = historicalSessions,
                        customExercises = customExercises,
                    )
                    draft = EditWorkoutSessionEngine.addExerciseFromCatalog(
                        draft = currentDraft,
                        item = item,
                        snapshot = snapshot,
                    )
                    localError = null
                    showCatalogPicker = false
                },
                onBack = { showCatalogPicker = false },
            )
        } else {
            val metrics = remember(currentDraft, session.id, userProfile?.weightKg) {
                EditWorkoutSessionEngine.previewMetrics(
                    draft = currentDraft,
                    original = session,
                    fallbackUserBodyWeightKg = userProfile?.weightKg,
                )
            }
            val effectiveError = localError ?: externalError

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .miuixOverscroll(allowTop = false)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(colors.emeraldInset)
                                .border(1.dp, colors.emeraldBorder, RoundedCornerShape(11.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Column {
                            Text(
                                text = "Редактировать тренировку",
                                color = colors.emeraldTextPrimary,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Завершённая силовая сессия",
                                color = colors.emeraldSubCaption,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    IconButton(onClick = attemptDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Закрыть",
                            tint = colors.emeraldTextSecondary,
                        )
                    }
                }

                // Live Metrics Summary Strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.emeraldInset)
                        .border(1.dp, colors.emeraldBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MetricPreviewBadge(
                        label = "Объём",
                        value = "${metrics.totalVolumeKg} кг",
                        modifier = Modifier.weight(1f),
                    )
                    MetricPreviewBadge(
                        label = "Подходов",
                        value = metrics.completedSets.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    MetricPreviewBadge(
                        label = "Повторов",
                        value = metrics.totalReps.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }

                // Session General Metadata Card
                FormEmeraldSheetCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EditSheetInputField(
                            value = currentDraft.name,
                            onValueChange = {
                                draft = EditWorkoutSessionEngine.updateName(currentDraft, it)
                                localError = null
                            },
                            label = "Название тренировки",
                            placeholder = "Например: Грудь и трицепс",
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EditSheetInputField(
                                value = currentDraft.date,
                                onValueChange = {
                                    draft = EditWorkoutSessionEngine.updateDate(currentDraft, it)
                                    localError = null
                                },
                                label = "Дата (ГГГГ-ММ-ДД)",
                                placeholder = "2026-11-30",
                                modifier = Modifier.weight(1.3f),
                            )
                            EditSheetInputField(
                                value = durationInput,
                                onValueChange = { next ->
                                    if (next.length <= 3 && next.all { it.isDigit() }) {
                                        durationInput = next
                                        val parsed = next.toIntOrNull() ?: 0
                                        draft = EditWorkoutSessionEngine.updateDurationMinutes(currentDraft, parsed)
                                        localError = null
                                    }
                                },
                                label = "Минут (1–600)",
                                placeholder = "45",
                                keyboardType = KeyboardType.Number,
                                modifier = Modifier.weight(0.9f),
                            )
                        }

                        EditSheetInputField(
                            value = currentDraft.notes,
                            onValueChange = {
                                draft = EditWorkoutSessionEngine.updateNotes(currentDraft, it)
                            },
                            label = "Заметки к тренировке",
                            placeholder = "Самочувствие, техника, акценты...",
                            singleLine = false,
                        )
                    }
                }

                // Exercises Header + Add Exercise button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Упражнения (${currentDraft.exercises.size})",
                        color = colors.emeraldTextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { showCatalogPicker = true },
                        shape = CircleShape,
                        color = colors.mintPrimary,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.canvasBg,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Добавить упражнение",
                                color = colors.canvasBg,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                // Exercises List
                currentDraft.exercises.forEachIndexed { exIdx, exercise ->
                    EditExerciseCard(
                        exercise = exercise,
                        exerciseIndex = exIdx,
                        totalExercises = currentDraft.exercises.size,
                        customExercises = customExercises,
                        onRename = { newName ->
                            draft = EditWorkoutSessionEngine.renameExercise(currentDraft, exIdx, newName)
                            localError = null
                        },
                        onMoveUp = {
                            draft = EditWorkoutSessionEngine.moveExercise(currentDraft, exIdx, -1)
                        },
                        onMoveDown = {
                            draft = EditWorkoutSessionEngine.moveExercise(currentDraft, exIdx, +1)
                        },
                        onRequestDelete = { exerciseIndexPendingDelete = exIdx },
                        onAddSet = {
                            draft = EditWorkoutSessionEngine.addSet(currentDraft, exIdx, customExercises)
                            localError = null
                        },
                        onDeleteSet = { setIdx ->
                            draft = EditWorkoutSessionEngine.deleteSet(currentDraft, exIdx, setIdx)
                            localError = null
                        },
                        onUpdateWeight = { setIdx, weight ->
                            draft = EditWorkoutSessionEngine.updateSetWeight(
                                draft = currentDraft,
                                exerciseIndex = exIdx,
                                setIndex = setIdx,
                                weightKg = weight,
                                customExercises = customExercises,
                            )
                            localError = null
                        },
                        onUpdateReps = { setIdx, reps ->
                            draft = EditWorkoutSessionEngine.updateSetReps(currentDraft, exIdx, setIdx, reps)
                            localError = null
                        },
                        onToggleCompleted = { setIdx ->
                            draft = EditWorkoutSessionEngine.toggleSetCompleted(currentDraft, exIdx, setIdx)
                            localError = null
                        },
                        onToggleWarmup = { setIdx ->
                            draft = EditWorkoutSessionEngine.toggleSetWarmup(currentDraft, exIdx, setIdx)
                            localError = null
                        },
                        onUpdateSetNote = { setIdx, note ->
                            draft = EditWorkoutSessionEngine.updateSetNote(currentDraft, exIdx, setIdx, note)
                        },
                    )
                }

                // Error banner
                effectiveError?.let { msg ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.danger, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = msg,
                            color = colors.danger,
                            fontSize = 12.sp,
                        )
                    }
                }

                // Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = attemptDismiss),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderElevated),
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Отмена",
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    FormPrimaryMintButton(
                        onClick = {
                            val parsedDuration = durationInput.trim().toIntOrNull() ?: 0
                            val updatedDraft = EditWorkoutSessionEngine.updateDurationMinutes(
                                draft = currentDraft,
                                minutes = parsedDuration,
                            )
                            val finalized = EditWorkoutSessionEngine.finalizeEditedSession(
                                original = session,
                                draft = updatedDraft,
                                historicalSessions = historicalSessions,
                                fallbackUserBodyWeightKg = userProfile?.weightKg,
                                customExercises = customExercises,
                            )
                            finalized.onSuccess { updated ->
                                onSave(updated)
                            }.onFailure { err ->
                                localError = err.message ?: "Не удалось сохранить изменения."
                            }
                        },
                        modifier = Modifier.weight(1.4f),
                    ) {
                        Text(
                            text = "Сохранить изменения",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }
    }

    // Exercise delete confirmation
    val pendingExIdx = exerciseIndexPendingDelete
    if (pendingExIdx != null && draft != null && pendingExIdx in draft!!.exercises.indices) {
        val targetName = draft!!.exercises[pendingExIdx].name
        AlertDialog(
            onDismissRequest = { exerciseIndexPendingDelete = null },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Удалить упражнение?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("«$targetName» и все его подходы будут удалены из этой тренировки.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        draft?.let { d ->
                            draft = EditWorkoutSessionEngine.removeExercise(d, pendingExIdx)
                        }
                        exerciseIndexPendingDelete = null
                    },
                ) {
                    Text("Удалить", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { exerciseIndexPendingDelete = null }) {
                    Text("Отмена", color = colors.textSecondary)
                }
            },
        )
    }

    // Dirty-state discard confirmation
    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = { Text("Отменить изменения?", fontWeight = FontWeight.ExtraBold) },
            text = { Text("Несохранённые изменения в тренировке будут потеряны.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    },
                ) {
                    Text("Отменить и выйти", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Продолжить", color = colors.mintPrimary, fontWeight = FontWeight.Bold)
                }
            },
        )
    }
}

@Composable
private fun InvalidCompletedSessionContent(
    errorMessage: String,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Редактирование недоступно",
            color = colors.emeraldTextPrimary,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = errorMessage,
            color = colors.emeraldTextSecondary,
            fontSize = 13.sp,
        )
        FormPrimaryMintButton(onClick = onDismiss) {
            Text("Закрыть", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MetricPreviewBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.canvasBg)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        Text(
            text = value,
            color = colors.mintPrimary,
            style = TabularMetricStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EditExerciseCard(
    exercise: WorkoutExercise,
    exerciseIndex: Int,
    totalExercises: Int,
    customExercises: List<ExerciseLibraryItem>,
    onRename: (String) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRequestDelete: () -> Unit,
    onAddSet: () -> Unit,
    onDeleteSet: (Int) -> Unit,
    onUpdateWeight: (Int, Double?) -> Unit,
    onUpdateReps: (Int, Int) -> Unit,
    onToggleCompleted: (Int) -> Unit,
    onToggleWarmup: (Int) -> Unit,
    onUpdateSetNote: (Int, String?) -> Unit,
) {
    val colors = FormTheme.colors
    val bwOnly = remember(exercise.exerciseId, exercise.name, exercise.isBodyweight, customExercises) {
        ActiveWorkoutEngine.isExerciseBodyweightOnly(exercise, customExercises)
    }
    val muscleName = MuscleDefinitions.ALL[exercise.targetMuscle]?.nameRu ?: exercise.targetMuscle.rawKey

    FormSurfaceCard(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "#${exerciseIndex + 1} · $muscleName",
                    color = colors.mintPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = exerciseIndex > 0,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowUpward,
                            contentDescription = "Вверх",
                            tint = if (exerciseIndex > 0) colors.textSecondary else colors.borderElevated,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = exerciseIndex < totalExercises - 1,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ArrowDownward,
                            contentDescription = "Вниз",
                            tint = if (exerciseIndex < totalExercises - 1) colors.textSecondary else colors.borderElevated,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier.size(30.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Удалить упражнение",
                            tint = colors.danger,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = exercise.name,
                onValueChange = onRename,
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Название упражнения",
                        color = colors.textSecondary.copy(alpha = 0.7f),
                        fontSize = 13.sp,
                    )
                },
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.emeraldInset,
                    unfocusedContainerColor = colors.emeraldInset,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.emeraldBorder,
                    focusedTextColor = colors.emeraldTextPrimary,
                    unfocusedTextColor = colors.emeraldTextPrimary,
                    cursorColor = colors.mintPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Sets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                exercise.sets.forEachIndexed { setIdx, set ->
                    EditSetRowCard(
                        setIndex = setIdx,
                        set = set,
                        isBodyweightOnly = bwOnly,
                        canDeleteSet = exercise.sets.size > 1,
                        onUpdateWeight = { w -> onUpdateWeight(setIdx, w) },
                        onUpdateReps = { r -> onUpdateReps(setIdx, r) },
                        onToggleCompleted = { onToggleCompleted(setIdx) },
                        onToggleWarmup = { onToggleWarmup(setIdx) },
                        onUpdateNote = { n -> onUpdateSetNote(setIdx, n) },
                        onDeleteSet = { onDeleteSet(setIdx) },
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onAddSet),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Добавить подход",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EditSetRowCard(
    setIndex: Int,
    set: ExerciseSet,
    isBodyweightOnly: Boolean,
    canDeleteSet: Boolean,
    onUpdateWeight: (Double?) -> Unit,
    onUpdateReps: (Int) -> Unit,
    onToggleCompleted: () -> Unit,
    onToggleWarmup: () -> Unit,
    onUpdateNote: (String?) -> Unit,
    onDeleteSet: () -> Unit,
) {
    val colors = FormTheme.colors
    val rowKey = set.setId ?: "idx_$setIndex"
    var weightText by remember(rowKey) {
        mutableStateOf(formatSetWeight(set.weightKg))
    }
    var repsText by remember(rowKey) {
        mutableStateOf(if (set.reps > 0) set.reps.toString() else "")
    }
    var showNoteField by remember(rowKey) {
        mutableStateOf(!set.note.isNullOrBlank())
    }

    LaunchedEffect(set.weightKg) {
        val currentParsed = weightText.replace(',', '.').toDoubleOrNull()
        val target = set.weightKg
        if (target != currentParsed && !(target == 0.0 && weightText.isBlank())) {
            if (!weightText.endsWith(".") && !weightText.endsWith(",")) {
                weightText = formatSetWeight(target)
            }
        }
    }

    LaunchedEffect(set.reps) {
        val currentParsed = repsText.toIntOrNull() ?: 0
        if (set.reps != currentParsed && !(set.reps == 0 && repsText.isBlank())) {
            repsText = if (set.reps > 0) set.reps.toString() else ""
        }
    }

    val isWarmup = set.setType == SetType.WARMUP

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (set.completed) colors.inspectorCompletedBg else colors.canvasBg)
            .border(
                width = 1.dp,
                color = if (set.completed) colors.inspectorCompletedBorder else colors.borderSubtle,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Set Number + Warmup/Working toggle
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleWarmup),
                shape = RoundedCornerShape(8.dp),
                color = if (isWarmup) colors.surfaceElevatedHover else colors.surfaceElevated,
                border = BorderStroke(1.dp, if (isWarmup) colors.warning else colors.borderElevated),
            ) {
                Text(
                    text = if (isWarmup) "#${setIndex + 1} Разм." else "#${setIndex + 1}",
                    color = if (isWarmup) colors.warning else colors.textPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            // Weight input or Bodyweight locked pill
            if (isBodyweightOnly) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Свой вес",
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.')
                        if (cleaned.length <= 6 && cleaned.count { it == '.' } <= 1 && cleaned.all { it.isDigit() || it == '.' }) {
                            weightText = cleaned
                            if (cleaned.isEmpty()) {
                                onUpdateWeight(null)
                            } else {
                                cleaned.toDoubleOrNull()?.let { onUpdateWeight(it) }
                            }
                        }
                    },
                    singleLine = true,
                    placeholder = { Text("кг", fontSize = 11.sp, color = colors.textMuted) },
                    suffix = { Text("кг", fontSize = 10.sp, color = colors.textMuted) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.emeraldInset,
                        unfocusedContainerColor = colors.emeraldInset,
                        focusedBorderColor = colors.mintPrimary,
                        unfocusedBorderColor = colors.emeraldBorder,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

            // Reps input
            OutlinedTextField(
                value = repsText,
                onValueChange = { raw ->
                    if (raw.length <= 3 && raw.all { it.isDigit() }) {
                        repsText = raw
                        onUpdateReps(raw.toIntOrNull() ?: 0)
                    }
                },
                singleLine = true,
                placeholder = { Text("повт.", fontSize = 11.sp, color = colors.textMuted) },
                suffix = { Text("×", fontSize = 11.sp, color = colors.textMuted) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.emeraldInset,
                    unfocusedContainerColor = colors.emeraldInset,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.emeraldBorder,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                ),
                modifier = Modifier.weight(0.85f),
            )

            // Note toggle
            IconButton(
                onClick = { showNoteField = !showNoteField },
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = "Заметка к подходу",
                    tint = if (!set.note.isNullOrBlank() || showNoteField) colors.mintPrimary else colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
            }

            // Completed toggle
            IconButton(
                onClick = onToggleCompleted,
                modifier = Modifier.size(30.dp),
            ) {
                Icon(
                    imageVector = if (set.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = "Статус выполнения подхода",
                    tint = if (set.completed) colors.mintPrimary else colors.textMuted,
                    modifier = Modifier.size(20.dp),
                )
            }

            // Delete set
            IconButton(
                onClick = onDeleteSet,
                enabled = canDeleteSet,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить подход",
                    tint = if (canDeleteSet) colors.danger else colors.borderElevated,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        if (showNoteField) {
            OutlinedTextField(
                value = set.note.orEmpty(),
                onValueChange = { onUpdateNote(it.ifEmpty { null }) },
                singleLine = true,
                placeholder = {
                    Text(
                        text = "Заметка к подходу (техника, запас, дроп-сет)...",
                        color = colors.textMuted,
                        fontSize = 11.sp,
                    )
                },
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.emeraldInset,
                    unfocusedContainerColor = colors.emeraldInset,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.emeraldBorder,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun EditSessionExerciseCatalogPicker(
    customExercises: List<ExerciseLibraryItem>,
    onSelectItem: (ExerciseLibraryItem) -> Unit,
    onBack: () -> Unit,
) {
    val colors = FormTheme.colors
    val allItems = remember(customExercises) {
        UnifiedExerciseCatalog.getAllLibraryItems(customExercises)
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Все") }

    val categories = remember { listOf("Все") + MuscleDefinitions.CATEGORY_ORDER }

    val filtered = remember(allItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase().replace('ё', 'е')
        allItems.filter { item ->
            val matchesCat = selectedCategory == "Все" ||
                MuscleDefinitions.categoryGroupOf(item.primaryMuscle) == selectedCategory
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().replace('ё', 'е').contains(q) ||
                item.nameEn.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .miuixOverscroll(allowTop = false)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Назад",
                    tint = colors.emeraldTextPrimary,
                )
            }
            Text(
                text = "Добавить упражнение",
                color = colors.emeraldTextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                )
            },
            placeholder = {
                Text("Поиск упражнения...", color = colors.textMuted, fontSize = 13.sp)
            },
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.emeraldInset,
                unfocusedContainerColor = colors.emeraldInset,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.emeraldBorder,
                focusedTextColor = colors.emeraldTextPrimary,
                unfocusedTextColor = colors.emeraldTextPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEach { cat ->
                val isSelected = selectedCategory == cat
                Surface(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { selectedCategory = cat },
                    shape = CircleShape,
                    color = if (isSelected) colors.surfaceElevatedHover else colors.surfaceElevated,
                ) {
                    Text(
                        text = cat,
                        color = if (isSelected) colors.textPrimary else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp, max = 440.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(filtered, key = { it.id }) { item ->
                val muscleLabel = MuscleDefinitions.ALL[item.primaryMuscle]?.nameRu ?: item.primaryMuscle.rawKey
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectItem(item) },
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.sportActionBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.name,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$muscleLabel · ${if (item.isBodyweight) "Свой вес" else item.equipmentNameRu.ifBlank { item.requiredEquipment.rawKey }}",
                                color = colors.textMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Добавить",
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditSheetInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            color = colors.emeraldTextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    color = colors.textSecondary.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                )
            },
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 2,
            maxLines = if (singleLine) 1 else 3,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.emeraldInset,
                unfocusedContainerColor = colors.emeraldInset,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.emeraldBorder,
                focusedTextColor = colors.emeraldTextPrimary,
                unfocusedTextColor = colors.emeraldTextPrimary,
                cursorColor = colors.mintPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun formatSetWeight(weightKg: Double?): String {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0.0) return ""
    val rounded = round(weightKg * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        rounded.toString()
    }
}
