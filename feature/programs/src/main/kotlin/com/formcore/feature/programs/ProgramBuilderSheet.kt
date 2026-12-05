package com.formcore.feature.programs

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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramType
import kotlin.math.roundToInt

private val WEEKDAY_SHORT_NAMES = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ProgramBuilderSheet(
    draft: WeeklyBuilderDraft,
    allExercises: List<ExerciseLibraryItem>,
    onUpdateMeta: (
        name: String?,
        description: String?,
        programType: ProgramType?,
        syncToSchedule: Boolean?,
        makePrimaryActive: Boolean?,
    ) -> Unit,
    onToggleWeekday: (Int) -> Unit,
    onSelectDay: (Int) -> Unit,
    onAddDay: () -> Unit,
    onRemoveDay: (Int) -> Unit,
    onRenameDay: (Int, String) -> Unit,
    onAddExerciseToDay: (Int, ExerciseLibraryItem) -> Unit,
    onUpdateExercise: (Int, Int, (BuilderExerciseDraft) -> BuilderExerciseDraft) -> Unit,
    onRemoveExercise: (Int, Int) -> Unit,
    onMoveExercise: (Int, Int, Int) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickerDayIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.emeraldCanvas,
        contentColor = colors.emeraldTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .miuixOverscroll(allowTop = false)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (draft.existingProgramId == null) "Конструктор программы" else "Редактор программы",
                        color = colors.emeraldTextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Дни недели, упражнения, подходы, повторы, отдых и вес",
                        color = colors.emeraldSubCaption,
                        fontSize = 12.sp,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = colors.emeraldTextSecondary,
                    )
                }
            }

            BuilderInputField(
                value = draft.name,
                onValueChange = { onUpdateMeta(it, null, null, null, null) },
                label = "Название программы *",
                placeholder = "Например: Силовой сплит 4 дня",
            )

            BuilderInputField(
                value = draft.description,
                onValueChange = { onUpdateMeta(null, it, null, null, null) },
                label = "Описание",
                placeholder = "Цель, фокус или заметки по циклу",
                singleLine = false,
                maxLines = 3,
            )

            // Program Type selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Тип программы",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProgramType.entries.forEach { pType ->
                        val selected = draft.programType == pType
                        BuilderChoiceChip(
                            label = pType.labelRu,
                            selected = selected,
                            onClick = { onUpdateMeta(null, null, pType, null, null) },
                        )
                    }
                }
                Text(
                    text = draft.programType.shortSummaryRu,
                    color = colors.emeraldSubCaption,
                    fontSize = 11.sp,
                )
            }

            // Weekday Schedule Slots
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Дни тренировок в расписании",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    WEEKDAY_SHORT_NAMES.forEachIndexed { idx, label ->
                        val active = idx in draft.scheduledWeekdays
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleWeekday(idx) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) colors.mintPrimary else colors.emeraldInset,
                            border = BorderStroke(
                                1.dp,
                                if (active) colors.mintPrimary else colors.emeraldBorder,
                            ),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.canvasBg else colors.emeraldTextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Day tabs bar
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    draft.days.forEachIndexed { idx, day ->
                        val selected = idx == draft.selectedDayIndex
                        BuilderChoiceChip(
                            label = "День ${idx + 1} (${day.exercises.size})",
                            selected = selected,
                            onClick = { onSelectDay(idx) },
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onAddDay),
                        shape = CircleShape,
                        color = colors.navActivePill,
                        border = BorderStroke(1.dp, colors.mintGlowBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.emeraldAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "День",
                                color = colors.emeraldTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                val currentDayIndex = draft.selectedDayIndex.coerceIn(0, (draft.days.size - 1).coerceAtLeast(0))
                val currentDay = draft.days.getOrNull(currentDayIndex)
                if (currentDay != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = colors.emeraldCardTop,
                        border = BorderStroke(1.dp, colors.emeraldBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BuilderInputField(
                                    value = currentDay.dayName,
                                    onValueChange = { onRenameDay(currentDayIndex, it) },
                                    label = "Название дня",
                                    modifier = Modifier.weight(1f),
                                )
                                if (draft.days.size > 1) {
                                    IconButton(
                                        onClick = { onRemoveDay(currentDayIndex) },
                                        modifier = Modifier.size(36.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Удалить день",
                                            tint = colors.danger,
                                        )
                                    }
                                }
                            }

                            if (currentDay.exercises.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.emeraldInset,
                                    border = BorderStroke(1.dp, colors.emeraldBorder),
                                ) {
                                    Text(
                                        text = "В этом дне пока нет упражнений. Нажмите «Добавить упражнение», чтобы собрать сплит и подобрать стартовый вес.",
                                        color = colors.emeraldTextSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                    )
                                }
                            } else {
                                currentDay.exercises.forEachIndexed { exIdx, ex ->
                                    BuilderExerciseRow(
                                        exercise = ex,
                                        canMoveUp = exIdx > 0,
                                        canMoveDown = exIdx < currentDay.exercises.lastIndex,
                                        onMoveUp = { onMoveExercise(currentDayIndex, exIdx, exIdx - 1) },
                                        onMoveDown = { onMoveExercise(currentDayIndex, exIdx, exIdx + 1) },
                                        onRemove = { onRemoveExercise(currentDayIndex, exIdx) },
                                        onChange = { transform ->
                                            onUpdateExercise(currentDayIndex, exIdx, transform)
                                        },
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { pickerDayIndex = currentDayIndex },
                                shape = RoundedCornerShape(12.dp),
                                color = colors.navActivePill,
                                border = BorderStroke(1.dp, colors.mintGlowBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = colors.emeraldAccent,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Добавить упражнение из каталога",
                                        color = colors.emeraldTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Options switches
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onUpdateMeta(null, null, null, !draft.syncToSchedule, null) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = "Синхронизировать с недельным расписанием",
                        color = colors.emeraldTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Назначит выбранные дни Пн–Вс в Обзоре для отслеживания пропусков",
                        color = colors.emeraldSubCaption,
                        fontSize = 11.sp,
                    )
                }
                Switch(
                    checked = draft.syncToSchedule,
                    onCheckedChange = { onUpdateMeta(null, null, null, it, null) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.canvasBg,
                        checkedTrackColor = colors.mintPrimary,
                        uncheckedThumbColor = colors.emeraldTextSecondary,
                        uncheckedTrackColor = colors.emeraldInset,
                        uncheckedBorderColor = colors.emeraldBorder,
                    ),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onUpdateMeta(null, null, null, null, !draft.makePrimaryActive) }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Сделать основной активной программой",
                    color = colors.emeraldTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(
                    checked = draft.makePrimaryActive,
                    onCheckedChange = { onUpdateMeta(null, null, null, null, it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.canvasBg,
                        checkedTrackColor = colors.mintPrimary,
                        uncheckedThumbColor = colors.emeraldTextSecondary,
                        uncheckedTrackColor = colors.emeraldInset,
                        uncheckedBorderColor = colors.emeraldBorder,
                    ),
                )
            }

            draft.validationError?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.inspectorSkippedBg,
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = err,
                        color = colors.danger,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    )
                }
            }

            FormPrimaryMintButton(onClick = onSave) {
                Text(
                    text = "Сохранить программу",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    pickerDayIndex?.let { dayIdx ->
        CatalogExercisePickerSheet(
            allExercises = allExercises,
            onSelect = { item ->
                onAddExerciseToDay(dayIdx, item)
                pickerDayIndex = null
            },
            onDismiss = { pickerDayIndex = null },
        )
    }
}

@Composable
private fun BuilderExerciseRow(
    exercise: BuilderExerciseDraft,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onChange: ((BuilderExerciseDraft) -> BuilderExerciseDraft) -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.emeraldInset,
        border = BorderStroke(1.dp, colors.emeraldBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = exercise.name,
                        color = colors.emeraldTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val bwTag = when {
                        exercise.isBodyweightOnly -> "Собственный вес"
                        exercise.isBodyweight -> "Свой вес + доп. отягощение"
                        else -> "С отягощением"
                    }
                    Text(
                        text = "${MuscleNormalizer.displayNameRu(exercise.targetMuscle)} • $bwTag",
                        color = colors.emeraldSubCaption,
                        fontSize = 11.sp,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Вверх",
                            tint = if (canMoveUp) colors.emeraldTextSecondary else colors.emeraldBorder,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Вниз",
                            tint = if (canMoveDown) colors.emeraldTextSecondary else colors.emeraldBorder,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Delete,
                            contentDescription = "Удалить",
                            tint = colors.danger,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CompactNumberStepper(
                    label = "Подходы",
                    value = exercise.sets.toString(),
                    onDecrease = {
                        onChange { it.copy(sets = (it.sets - 1).coerceAtLeast(1)) }
                    },
                    onIncrease = {
                        onChange { it.copy(sets = (it.sets + 1).coerceAtMost(10)) }
                    },
                    modifier = Modifier.weight(1f),
                )
                CompactNumberStepper(
                    label = "Повторы",
                    value = "${exercise.reps}",
                    onDecrease = {
                        onChange {
                            val next = (it.reps - 1).coerceAtLeast(1)
                            it.copy(reps = next, repsMin = minOf(it.repsMin, next))
                        }
                    },
                    onIncrease = {
                        onChange {
                            val next = (it.reps + 1).coerceAtMost(60)
                            it.copy(reps = next, repsMax = maxOf(it.repsMax, next))
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                CompactNumberStepper(
                    label = "Отдых, с",
                    value = "${exercise.restSeconds}",
                    onDecrease = {
                        onChange { it.copy(restSeconds = (it.restSeconds - 15).coerceAtLeast(15)) }
                    },
                    onIncrease = {
                        onChange { it.copy(restSeconds = (it.restSeconds + 15).coerceAtMost(360)) }
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!exercise.isBodyweightOnly) {
                    CompactNumberStepper(
                        label = if (exercise.isBodyweight) "Доп. вес, кг" else "Вес, кг",
                        value = if (exercise.targetWeight <= 0.0) "0" else {
                            if (exercise.targetWeight % 1.0 == 0.0) {
                                exercise.targetWeight.roundToInt().toString()
                            } else {
                                String.format("%.1f", exercise.targetWeight)
                            }
                        },
                        onDecrease = {
                            onChange {
                                val next = (it.targetWeight - 2.5).coerceAtLeast(0.0)
                                it.copy(targetWeight = (next * 10.0).roundToInt() / 10.0)
                            }
                        },
                        onIncrease = {
                            onChange {
                                val next = (it.targetWeight + 2.5).coerceAtMost(500.0)
                                it.copy(targetWeight = (next * 10.0).roundToInt() / 10.0)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                BuilderChoiceChip(
                    label = if (exercise.isBodyweight) "Вес тела: ВКЛ" else "Вес тела: ВЫКЛ",
                    selected = exercise.isBodyweight,
                    onClick = {
                        onChange { current ->
                            val nextBw = !current.isBodyweight
                            current.copy(
                                isBodyweight = nextBw,
                                isBodyweightOnly = nextBw && current.isBodyweightOnly,
                            )
                        }
                    },
                )
            }

            exercise.safetyWarningRu?.let { warning ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = warning,
                        color = colors.warning,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactNumberStepper(
    label: String,
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = colors.emeraldCardBottom,
        border = BorderStroke(1.dp, colors.emeraldBorder),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = colors.emeraldSubCaption,
                fontSize = 9.sp,
                maxLines = 1,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "−",
                    color = colors.emeraldAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onDecrease)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
                Text(
                    text = value,
                    color = colors.emeraldTextPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "+",
                    color = colors.emeraldAccent,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onIncrease)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogExercisePickerSheet(
    allExercises: List<ExerciseLibraryItem>,
    onSelect: (ExerciseLibraryItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf<MuscleGroup?>(null) }

    val quickMuscles = remember {
        listOf(
            MuscleGroup.CHEST,
            MuscleGroup.LATS,
            MuscleGroup.SHOULDERS,
            MuscleGroup.BICEPS,
            MuscleGroup.TRICEPS,
            MuscleGroup.QUADS,
            MuscleGroup.HAMSTRINGS,
            MuscleGroup.GLUTES,
            MuscleGroup.ABS,
        )
    }

    val filtered = remember(allExercises, query, selectedMuscle) {
        val q = query.trim().lowercase()
        allExercises.filter { item ->
            val matchMuscle = selectedMuscle == null || item.primaryMuscle == selectedMuscle
            val matchQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.nameEn.lowercase().contains(q) ||
                item.equipmentNameRu.lowercase().contains(q)
            matchMuscle && matchQuery
        }.take(80)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.emeraldCanvas,
        contentColor = colors.emeraldTextPrimary,
    ) {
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Выбор упражнения",
                    color = colors.emeraldTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = colors.emeraldTextSecondary,
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.emeraldInset,
                border = BorderStroke(1.dp, colors.emeraldBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.emeraldSubCaption,
                        modifier = Modifier.size(16.dp),
                    )
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.emeraldTextPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.emeraldAccent),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (query.isEmpty()) {
                                Text(
                                    text = "Поиск по названию или инвентарю...",
                                    color = colors.emeraldSubCaption,
                                    fontSize = 13.sp,
                                )
                            }
                            inner()
                        },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BuilderChoiceChip(
                    label = "Все",
                    selected = selectedMuscle == null,
                    onClick = { selectedMuscle = null },
                )
                quickMuscles.forEach { muscle ->
                    BuilderChoiceChip(
                        label = MuscleNormalizer.displayNameRu(muscle),
                        selected = selectedMuscle == muscle,
                        onClick = { selectedMuscle = if (selectedMuscle == muscle) null else muscle },
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.id }) { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(item) },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.emeraldCardTop,
                        border = BorderStroke(1.dp, colors.emeraldBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = colors.emeraldTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${MuscleNormalizer.displayNameRu(item.primaryMuscle)} • ${item.equipmentNameRu}",
                                    color = colors.emeraldSubCaption,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Добавить",
                                tint = colors.emeraldAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun BuilderInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = 1,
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
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.emeraldInset,
            border = BorderStroke(1.dp, colors.emeraldBorder),
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = singleLine,
                maxLines = maxLines,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                textStyle = TextStyle(color = colors.emeraldTextPrimary, fontSize = 13.sp),
                cursorBrush = SolidColor(colors.emeraldAccent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                decorationBox = { inner ->
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            color = colors.emeraldSubCaption,
                            fontSize = 13.sp,
                        )
                    }
                    inner()
                },
            )
        }
    }
}

@Composable
internal fun BuilderChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) colors.navActivePill else colors.emeraldInset)
            .border(
                width = 1.dp,
                color = if (selected) colors.mintGlowBorder else colors.emeraldBorder,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.mintPrimary else colors.emeraldTextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
