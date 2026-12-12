package com.formcore.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.CalculatorExerciseInput
import com.formcore.core.domain.CalculatorExerciseRole
import com.formcore.core.domain.CalculatorMode
import com.formcore.core.domain.ProgressionCalculatorEngine
import com.formcore.core.domain.UnifiedExerciseEntry
import com.formcore.core.domain.WeeklyPlanRow
import com.formcore.core.model.ExerciseCategoryKey
import kotlin.math.roundToInt

@Composable
internal fun ExerciseInputCard(
    index: Int,
    exercise: CalculatorExerciseInput,
    mode: CalculatorMode,
    canRemove: Boolean,
    onPickFromCatalog: () -> Unit,
    onToggleRole: (CalculatorExerciseRole) -> Unit,
    onUpdate: (CalculatorExerciseInput) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = FormTheme.colors
    var weightText by remember(index, exercise.id) {
        mutableStateOf(
            if (exercise.workingWeightKg > 0.0) formatStepClean(exercise.workingWeightKg) else "",
        )
    }
    var setsText by remember(index, exercise.id) {
        mutableStateOf(if (exercise.sets > 0) exercise.sets.toString() else "")
    }
    var repsText by remember(index, exercise.id) {
        mutableStateOf(if (exercise.reps > 0) exercise.reps.toString() else "")
    }
    var repMinText by remember(index, exercise.id) { mutableStateOf(exercise.repRangeMin.toString()) }
    var repMaxText by remember(index, exercise.id) { mutableStateOf(exercise.repRangeMax.toString()) }

    Surface(
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (exercise.role == CalculatorExerciseRole.PRIMARY) colors.borderElevated else colors.borderSubtle,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onPickFromCatalog,
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = exercise.name,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Выбрать из каталога",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить упражнение",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CalculatorExerciseRole.entries.forEach { roleOpt ->
                    FormChoiceChip(
                        label = roleOpt.labelRu,
                        selected = exercise.role == roleOpt,
                        onClick = { onToggleRole(roleOpt) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSheetTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                        weightText = cleaned
                        onUpdate(exercise.copy(workingWeightKg = cleaned.toDoubleOrNull() ?: 0.0))
                    },
                    label = "Вес (кг)",
                    placeholder = "Укажите вес",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("calc_exercise_weight_input_$index"),
                )
                FormSheetTextField(
                    value = setsText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(2)
                        setsText = cleaned
                        onUpdate(exercise.copy(sets = cleaned.toIntOrNull() ?: 0))
                    },
                    label = "Подходы",
                    placeholder = "Подх.",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("calc_exercise_sets_input_$index"),
                )
                FormSheetTextField(
                    value = repsText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(2)
                        repsText = cleaned
                        onUpdate(exercise.copy(reps = cleaned.toIntOrNull() ?: 0))
                    },
                    label = "Повторы",
                    placeholder = "Повт.",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("calc_exercise_reps_input_$index"),
                )
            }

            if (mode == CalculatorMode.BODYBUILDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormSheetTextField(
                        value = repMinText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }.take(2)
                            repMinText = cleaned
                            cleaned.toIntOrNull()?.let { rMin ->
                                val safeMin = rMin.coerceIn(4, 20)
                                onUpdate(
                                    exercise.copy(
                                        repRangeMin = safeMin,
                                        repRangeMax = exercise.repRangeMax.coerceAtLeast(safeMin + 2),
                                    ),
                                )
                            }
                        },
                        label = "Диапазон от",
                        placeholder = "8",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    FormSheetTextField(
                        value = repMaxText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }.take(2)
                            repMaxText = cleaned
                            cleaned.toIntOrNull()?.let { rMax ->
                                val safeMax = rMax.coerceIn(exercise.repRangeMin + 1, 30)
                                onUpdate(exercise.copy(repRangeMax = safeMax))
                            }
                        },
                        label = "Диапазон до",
                        placeholder = "12",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CatalogPickerBody(
    catalog: List<UnifiedExerciseEntry>,
    searchQuery: String,
    categoryRaw: String,
    targetRole: CalculatorExerciseRole,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onSelectEntry: (UnifiedExerciseEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val selectedCategory = remember(categoryRaw) {
        if (categoryRaw == "ALL") null else ExerciseCategoryKey.entries.firstOrNull { it.name == categoryRaw }
    }
    val filtered = remember(catalog, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase().replace('ё', 'е')
        catalog.filter { entry ->
            val matchesCat = selectedCategory == null || entry.categoryKey == selectedCategory
            val matchesQuery = q.isEmpty() ||
                entry.name.lowercase().replace('ё', 'е').contains(q) ||
                entry.nameEn.lowercase().contains(q) ||
                entry.categoryNameRu.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FormTokens.sheetContentPaddingHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormSheetTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = "Поиск упражнения (${targetRole.labelRu.lowercase()})...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "cat_all") {
                    FormChoiceChip(
                        label = "Все",
                        selected = selectedCategory == null,
                        onClick = { onCategoryChange("ALL") },
                    )
                }
                items(
                    items = ExerciseCategoryKey.entries,
                    key = { it.name },
                ) { cat ->
                    FormChoiceChip(
                        label = cat.nameRu,
                        selected = selectedCategory == cat,
                        onClick = { onCategoryChange(cat.name) },
                    )
                }
            }
        }

        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                FormInlineEmptyState(
                    title = "Ничего не найдено",
                    subtitle = "Попробуйте другой запрос или выберите категорию «Все».",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("calc_picker_list")
                    .miuixOverscroll(),
                contentPadding = PaddingValues(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "catalog_entry" },
                ) { entry ->
                    Surface(
                        onClick = { onSelectEntry(entry) },
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = entry.name,
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${entry.categoryNameRu.ifBlank { "База" }} · ${entry.equipmentNameRu.ifBlank { "Зал" }} · ${entry.type}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${entry.defaultSets}×${entry.defaultReps}",
                                style = TabularMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.mintPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WeeklyPlanRowCard(row: WeeklyPlanRow) {
    val colors = FormTheme.colors
    val cardColor = if (row.isDeload) colors.surfaceElevated.copy(alpha = 0.65f) else colors.surfaceElevated
    val borderColor = when {
        row.isCheckpoint -> colors.mintPrimary
        row.isDeload -> colors.borderSubtle
        else -> colors.borderElevated
    }

    Surface(
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.phaseTitle,
                    color = when {
                        row.isCheckpoint -> colors.mintPrimary
                        row.isDeload -> colors.textSecondary
                        else -> colors.mintPrimary
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )

                if (row.isDeload || row.isCheckpoint) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (row.isCheckpoint) colors.inspectorCompletedBg else colors.surfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (row.isCheckpoint) colors.inspectorCompletedBorder else colors.borderSubtle,
                        ),
                    ) {
                        Text(
                            text = if (row.isDeload) "Разгрузка" else "Контроль",
                            color = if (row.isCheckpoint) colors.mintPrimary else colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            if (row.exercisePrescriptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.exercisePrescriptions.forEach { ex ->
                        val weightStr = if (ex.targetWeightKg > 0.0) {
                            "${ProgressionCalculatorEngine.formatKg(ex.targetWeightKg)} кг"
                        } else {
                            "Свой вес"
                        }
                        val metricParts = buildList {
                            ex.intensityPercentOf1Rm?.let { add("${it.roundToInt()}% 1ПМ") }
                            ex.targetRpe?.let { add("RPE ${ProgressionCalculatorEngine.formatRpe(it)}") }
                            ex.targetRir?.let { add("RIR $it") }
                        }.joinToString(" · ")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceCard)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = ex.exerciseName,
                                    color = if (ex.role == CalculatorExerciseRole.PRIMARY) colors.textPrimary else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (ex.role == CalculatorExerciseRole.PRIMARY) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val noteLine = listOfNotNull(
                                    metricParts.takeIf { it.isNotBlank() },
                                    ex.volumeNote,
                                ).joinToString(" · ")
                                if (noteLine.isNotBlank()) {
                                    Text(
                                        text = noteLine,
                                        color = colors.textMuted,
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = "$weightStr · ${ex.sets}×${ex.reps}",
                                color = colors.textPrimary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }

            if (row.muscleGroupVolumes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    row.muscleGroupVolumes.forEach { mv ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Text(
                                text = "${mv.muscleNameRu}: ${mv.weeklySets} подх. (${mv.guidelineRangeLabel})",
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = row.rationale,
                color = colors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
    }
}
