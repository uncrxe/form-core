package com.formcore.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.effectiveType
import kotlin.math.round

@Composable
internal fun MetricPreviewBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
            .background(colors.surfaceCard)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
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
internal fun EditExerciseCard(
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
    onUpdateSetType: (Int, SetType) -> Unit,
    onUpdateRir: (Int, Int?) -> Unit,
    onUpdateRpe: (Int, Int?) -> Unit,
    onUpdateSetNote: (Int, String?) -> Unit,
) {
    val colors = FormTheme.colors
    val bwOnly = remember(exercise.exerciseId, exercise.name, exercise.isBodyweight, customExercises) {
        ActiveWorkoutEngine.isExerciseBodyweightOnly(exercise, customExercises)
    }
    val muscleName = MuscleDefinitions.ALL[exercise.targetMuscle]?.nameRu ?: exercise.targetMuscle.rawKey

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
                        color = colors.textMuted,
                        fontSize = 13.sp,
                    )
                },
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceCard,
                    unfocusedContainerColor = colors.surfaceCard,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.borderElevated,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    cursorColor = colors.mintPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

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
                        onUpdateSetType = { t -> onUpdateSetType(setIdx, t) },
                        onUpdateRir = { rir -> onUpdateRir(setIdx, rir) },
                        onUpdateRpe = { rpe -> onUpdateRpe(setIdx, rpe) },
                        onUpdateNote = { n -> onUpdateSetNote(setIdx, n) },
                        onDeleteSet = { onDeleteSet(setIdx) },
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .clickable(onClick = onAddSet),
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceCard,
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

private enum class EditSetEffortPicker {
    TYPE,
    RIR,
    RPE,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EditSetRowCard(
    setIndex: Int,
    set: ExerciseSet,
    isBodyweightOnly: Boolean,
    canDeleteSet: Boolean,
    onUpdateWeight: (Double?) -> Unit,
    onUpdateReps: (Int) -> Unit,
    onToggleCompleted: () -> Unit,
    onUpdateSetType: (SetType) -> Unit,
    onUpdateRir: (Int?) -> Unit,
    onUpdateRpe: (Int?) -> Unit,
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
    var activePicker by remember(rowKey) {
        mutableStateOf<EditSetEffortPicker?>(null)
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

    val resolvedType = set.setType.effectiveType()
    val typeAccent = when (resolvedType) {
        SetType.WARMUP -> colors.warning
        SetType.FAILURE -> colors.danger
        SetType.DROP_SET, SetType.AMRAP -> colors.mintPrimary
        SetType.BACK_OFF -> colors.textSecondary
        SetType.WORKING -> colors.textPrimary
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
            .background(if (set.completed) colors.inspectorCompletedBg else colors.surfaceCard)
            .border(
                width = 1.dp,
                color = if (set.completed) colors.inspectorCompletedBorder else colors.borderSubtle,
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        activePicker = if (activePicker == EditSetEffortPicker.TYPE) null else EditSetEffortPicker.TYPE
                    },
                shape = RoundedCornerShape(8.dp),
                color = if (resolvedType != SetType.WORKING) colors.surfaceElevatedHover else colors.surfaceElevated,
                border = BorderStroke(1.dp, if (resolvedType != SetType.WORKING) typeAccent else colors.borderElevated),
            ) {
                Text(
                    text = if (resolvedType != SetType.WORKING) "#${setIndex + 1} ${resolvedType.shortBadgeRu}" else "#${setIndex + 1}",
                    color = typeAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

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
                        focusedContainerColor = colors.surfaceElevated,
                        unfocusedContainerColor = colors.surfaceElevated,
                        focusedBorderColor = colors.mintPrimary,
                        unfocusedBorderColor = colors.borderElevated,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                    modifier = Modifier.weight(1f),
                )
            }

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
                    focusedContainerColor = colors.surfaceElevated,
                    unfocusedContainerColor = colors.surfaceElevated,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.borderElevated,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                ),
                modifier = Modifier.weight(0.85f),
            )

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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier
                    .weight(1.25f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        activePicker = if (activePicker == EditSetEffortPicker.TYPE) null else EditSetEffortPicker.TYPE
                    },
                shape = RoundedCornerShape(8.dp),
                color = if (activePicker == EditSetEffortPicker.TYPE || resolvedType != SetType.WORKING) {
                    colors.surfaceElevatedHover
                } else {
                    colors.surfaceElevated
                },
                border = BorderStroke(
                    1.dp,
                    if (activePicker == EditSetEffortPicker.TYPE || resolvedType != SetType.WORKING) {
                        typeAccent
                    } else {
                        colors.borderElevated
                    },
                ),
            ) {
                Text(
                    text = resolvedType.labelRu,
                    color = typeAccent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            Surface(
                modifier = Modifier
                    .weight(0.9f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        activePicker = if (activePicker == EditSetEffortPicker.RIR) null else EditSetEffortPicker.RIR
                    },
                shape = RoundedCornerShape(8.dp),
                color = if (activePicker == EditSetEffortPicker.RIR || set.rir != null) {
                    colors.surfaceElevatedHover
                } else {
                    colors.surfaceElevated
                },
                border = BorderStroke(
                    1.dp,
                    if (activePicker == EditSetEffortPicker.RIR || set.rir != null) colors.mintPrimary else colors.borderElevated,
                ),
            ) {
                Text(
                    text = "RIR ${set.rir?.toString() ?: "—"}",
                    color = if (set.rir != null) colors.mintPrimary else colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }

            Surface(
                modifier = Modifier
                    .weight(0.9f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        activePicker = if (activePicker == EditSetEffortPicker.RPE) null else EditSetEffortPicker.RPE
                    },
                shape = RoundedCornerShape(8.dp),
                color = if (activePicker == EditSetEffortPicker.RPE || set.rpe != null) {
                    colors.surfaceElevatedHover
                } else {
                    colors.surfaceElevated
                },
                border = BorderStroke(
                    1.dp,
                    if (activePicker == EditSetEffortPicker.RPE || set.rpe != null) colors.mintPrimary else colors.borderElevated,
                ),
            ) {
                Text(
                    text = "RPE ${set.rpe?.toString() ?: "—"}",
                    color = if (set.rpe != null) colors.mintPrimary else colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                )
            }
        }

        when (activePicker) {
            EditSetEffortPicker.TYPE -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    SetType.entries.forEach { t ->
                        val selected = t == resolvedType
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateSetType(t)
                                    activePicker = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) colors.mintPrimary else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) colors.mintPrimary else colors.borderElevated),
                        ) {
                            Text(
                                text = t.labelRu,
                                color = if (selected) colors.canvasBg else colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            EditSetEffortPicker.RIR -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (v in SetEffortMath.MIN_RIR..SetEffortMath.MAX_RIR) {
                        val selected = set.rir == v
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateRir(if (selected) null else v)
                                    activePicker = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) colors.mintPrimary else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) colors.mintPrimary else colors.borderElevated),
                        ) {
                            Text(
                                text = v.toString(),
                                color = if (selected) colors.canvasBg else colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                    if (set.rir != null) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateRir(null)
                                    activePicker = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.danger),
                        ) {
                            Text(
                                text = "Сброс",
                                color = colors.danger,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            EditSetEffortPicker.RPE -> {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    for (v in SetEffortMath.MIN_RPE..SetEffortMath.MAX_RPE) {
                        val selected = set.rpe == v
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateRpe(if (selected) null else v)
                                    activePicker = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) colors.mintPrimary else colors.surfaceElevated,
                            border = BorderStroke(1.dp, if (selected) colors.mintPrimary else colors.borderElevated),
                        ) {
                            Text(
                                text = v.toString(),
                                color = if (selected) colors.canvasBg else colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            )
                        }
                    }
                    if (set.rpe != null) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onUpdateRpe(null)
                                    activePicker = null
                                },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.danger),
                        ) {
                            Text(
                                text = "Сброс",
                                color = colors.danger,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }
            }

            null -> Unit
        }

        SetEffortMath.consistencyHintRu(resolvedType, set.rir, set.rpe)?.let { hint ->
            Text(
                text = hint,
                color = colors.warning,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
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
                    focusedContainerColor = colors.surfaceElevated,
                    unfocusedContainerColor = colors.surfaceElevated,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.borderElevated,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
internal fun EditSessionExerciseCatalogPicker(
    customExercises: List<ExerciseLibraryItem>,
    onSelectItem: (ExerciseLibraryItem) -> Unit,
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
            .padding(
                horizontal = FormTokens.sheetContentPaddingHorizontal,
                vertical = FormTokens.sheetBodyPaddingVertical,
            ),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FormSheetTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "Поиск упражнения...",
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.textMuted,
                )
            },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            categories.forEach { cat ->
                FormChoiceChip(
                    label = cat,
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                )
            }
        }

        if (filtered.isEmpty()) {
            FormInlineEmptyState(
                title = "Упражнения не найдены",
                subtitle = "Попробуйте изменить запрос или фильтр группы мышц.",
                actionLabel = "Сбросить",
                onAction = {
                    searchQuery = ""
                    selectedCategory = "Все"
                },
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .miuixOverscroll(),
                contentPadding = PaddingValues(bottom = 4.dp),
                verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
            ) {
                items(filtered, key = { it.id }) { item ->
                    val muscleLabel = MuscleDefinitions.ALL[item.primaryMuscle]?.nameRu ?: item.primaryMuscle.rawKey
                    val equipLabel = if (item.isBodyweight) {
                        "Свой вес"
                    } else {
                        item.equipmentNameRu.ifBlank { item.requiredEquipment.rawKey }
                    }
                    FormListRow(
                        title = item.name,
                        subtitle = "$muscleLabel · $equipLabel",
                        onClick = { onSelectItem(item) },
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceCard)
                                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        trailingContent = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Добавить",
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}

internal fun formatSetWeight(weightKg: Double?): String {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0.0) return ""
    val rounded = round(weightKg * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.toInt().toString()
    } else {
        rounded.toString()
    }
}
