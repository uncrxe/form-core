package com.formcore.core.designsystem

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.domain.EditWorkoutSessionEngine
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutSession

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

    val currentDraft = draft

    FormCardSheet(
        onDismissRequest = attemptDismiss,
        size = if (currentDraft == null) FormCardSheetSize.SMALL else FormCardSheetSize.LARGE,
        header = {
            when {
                currentDraft == null -> {
                    FormSheetHeader(
                        title = "Редактирование недоступно",
                        leadingIcon = Icons.Rounded.WarningAmber,
                        leadingIconTint = colors.warning,
                        onDismiss = onDismiss,
                    )
                }
                showCatalogPicker -> {
                    FormSheetHeader(
                        title = "Добавить упражнение",
                        leadingAction = {
                            IconButton(onClick = { showCatalogPicker = false }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Назад",
                                    tint = colors.textPrimary,
                                )
                            }
                        },
                        onDismiss = attemptDismiss,
                    )
                }
                else -> {
                    FormSheetHeader(
                        title = "Редактировать тренировку",
                        subtitle = "Завершённая силовая сессия",
                        leadingIcon = Icons.Rounded.Edit,
                        onDismiss = attemptDismiss,
                    )
                }
            }
        },
        footer = when {
            currentDraft == null -> {
                {
                    FormPrimaryMintButton(onClick = onDismiss) {
                        Text("Закрыть", fontWeight = FontWeight.Bold)
                    }
                }
            }
            showCatalogPicker -> null
            else -> {
                {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FormSecondaryButton(
                            onClick = attemptDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "Отмена",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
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
        },
    ) {
        BackHandler(enabled = true, onBack = attemptDismiss)

        when {
            currentDraft == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            horizontal = FormTokens.sheetContentPaddingHorizontal,
                            vertical = FormTokens.sheetBodyPaddingVertical,
                        ),
                ) {
                    Text(
                        text = localError ?: externalError ?: "Редактировать можно только завершённые тренировки.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }

            showCatalogPicker -> {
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
                )
            }

            else -> {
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
                        .miuixOverscroll()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            horizontal = FormTokens.sheetContentPaddingHorizontal,
                            vertical = FormTokens.sheetBodyPaddingVertical,
                        ),
                    verticalArrangement = Arrangement.spacedBy(FormTokens.sectionSpacing),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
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

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FormSheetTextField(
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
                                FormSheetTextField(
                                    value = currentDraft.date,
                                    onValueChange = {
                                        draft = EditWorkoutSessionEngine.updateDate(currentDraft, it)
                                        localError = null
                                    },
                                    label = "Дата (ГГГГ-ММ-ДД)",
                                    placeholder = "2026-11-30",
                                    modifier = Modifier.weight(1.3f),
                                )
                                FormSheetTextField(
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

                            FormSheetTextField(
                                value = currentDraft.notes,
                                onValueChange = {
                                    draft = EditWorkoutSessionEngine.updateNotes(currentDraft, it)
                                },
                                label = "Заметки к тренировке",
                                placeholder = "Самочувствие, техника, акценты...",
                                singleLine = false,
                                maxLines = 3,
                            )
                        }
                    }

                    FormSection(
                        title = "Упражнения (${currentDraft.exercises.size})",
                        trailing = {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .clickable { showCatalogPicker = true },
                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                color = colors.mintPrimary,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.canvasBg,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "Добавить",
                                        color = colors.canvasBg,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        },
                    ) {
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
                                onUpdateSetType = { setIdx, setType ->
                                    draft = EditWorkoutSessionEngine.updateSetType(currentDraft, exIdx, setIdx, setType)
                                    localError = null
                                },
                                onUpdateRir = { setIdx, rir ->
                                    draft = EditWorkoutSessionEngine.updateSetRir(currentDraft, exIdx, setIdx, rir)
                                    localError = null
                                },
                                onUpdateRpe = { setIdx, rpe ->
                                    draft = EditWorkoutSessionEngine.updateSetRpe(currentDraft, exIdx, setIdx, rpe)
                                    localError = null
                                },
                                onUpdateSetNote = { setIdx, note ->
                                    draft = EditWorkoutSessionEngine.updateSetNote(currentDraft, exIdx, setIdx, note)
                                },
                            )
                        }
                    }

                    effectiveError?.let { msg ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                .background(colors.inspectorSkippedBg)
                                .border(1.dp, colors.inspectorSkippedBorder, RoundedCornerShape(FormTokens.controlCornerRadius))
                                .padding(10.dp),
                        ) {
                            Text(
                                text = msg,
                                color = colors.inspectorSkippedText,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }

    val pendingExIdx = exerciseIndexPendingDelete
    if (pendingExIdx != null && draft != null && pendingExIdx in draft!!.exercises.indices) {
        val targetName = draft!!.exercises[pendingExIdx].name
        FormCompactDialog(
            onDismissRequest = { exerciseIndexPendingDelete = null },
            title = "Удалить упражнение?",
            icon = Icons.Rounded.Delete,
            iconTint = colors.danger,
            buttons = {
                TextButton(onClick = { exerciseIndexPendingDelete = null }) {
                    Text("Отмена", color = colors.textSecondary)
                }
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
        ) {
            Text(
                text = "«$targetName» и все его подходы будут удалены из этой тренировки.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }

    if (showDiscardDialog) {
        FormCompactDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = "Отменить изменения?",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.warning,
            buttons = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Продолжить", color = colors.mintPrimary, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        onDismiss()
                    },
                ) {
                    Text("Отменить и выйти", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Несохранённые изменения в тренировке будут потеряны.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
    }
}
