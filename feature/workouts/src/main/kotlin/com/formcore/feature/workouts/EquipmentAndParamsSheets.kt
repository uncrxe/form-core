package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType
import com.formcore.core.model.UserFitnessParameters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EquipmentSheet(
    equipmentList: List<EquipmentItem>,
    onSave: (List<EquipmentItem>) -> Unit,
    onResetToDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editedItems by remember(equipmentList) { mutableStateOf(equipmentList) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            EmeraldModalHeader(
                title = "Мой инвентарь",
                subtitle = "Генератор программ и подбор весов учитывают выбранное оборудование",
                onClose = onDismiss,
            )

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onResetToDefaults),
                shape = RoundedCornerShape(12.dp),
                color = colors.emeraldInset,
                border = BorderStroke(1.dp, colors.emeraldBorder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = colors.emeraldTextSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = "Сбросить по умолчанию",
                        color = colors.emeraldTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            editedItems.forEachIndexed { idx, item ->
                val isSelected = item.selected || item.owned == true
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) colors.inspectorCompletedBg else colors.emeraldInset,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) colors.mintGlowBorder else colors.emeraldBorder,
                    ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val nextSelected = !isSelected
                                editedItems = editedItems.mapIndexed { i, eq ->
                                    if (i == idx) eq.copy(selected = nextSelected, owned = nextSelected) else eq
                                }
                            }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = item.name,
                                    color = colors.emeraldTextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = item.categoryName,
                                    color = colors.emeraldSubCaption,
                                    fontSize = 11.sp,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isSelected) colors.emeraldAccent else colors.emeraldBorder,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        if (isSelected) {
                            when (item.id) {
                                EquipmentCategory.DUMBBELLS_ADJUSTABLE -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        EmeraldInputField(
                                            value = (item.minWeightKg ?: 2.0).toInt().toString(),
                                            onValueChange = { raw ->
                                                val v = raw.replace(',', '.').toDoubleOrNull() ?: 2.0
                                                editedItems = editedItems.mapIndexed { i, eq ->
                                                    if (i == idx) eq.copy(minWeightKg = v) else eq
                                                }
                                            },
                                            label = "Мин (кг)",
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier.weight(1f),
                                        )
                                        EmeraldInputField(
                                            value = (item.maxWeightKg ?: 32.0).toInt().toString(),
                                            onValueChange = { raw ->
                                                val v = raw.replace(',', '.').toDoubleOrNull() ?: 32.0
                                                editedItems = editedItems.mapIndexed { i, eq ->
                                                    if (i == idx) eq.copy(maxWeightKg = v) else eq
                                                }
                                            },
                                            label = "Макс (кг)",
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier.weight(1f),
                                        )
                                        EmeraldInputField(
                                            value = (item.weightStepKg ?: 2.0).toString(),
                                            onValueChange = { raw ->
                                                val v = raw.replace(',', '.').toDoubleOrNull() ?: 2.0
                                                editedItems = editedItems.mapIndexed { i, eq ->
                                                    if (i == idx) eq.copy(weightStepKg = v) else eq
                                                }
                                            },
                                            label = "Шаг (кг)",
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                EquipmentCategory.DUMBBELLS_FIXED, EquipmentCategory.KETTLEBELLS -> {
                                    EmeraldInputField(
                                        value = (item.singleDumbbellWeightKg ?: 16.0).toInt().toString(),
                                        onValueChange = { raw ->
                                            val v = raw.replace(',', '.').toDoubleOrNull() ?: 16.0
                                            editedItems = editedItems.mapIndexed { i, eq ->
                                                if (i == idx) eq.copy(singleDumbbellWeightKg = v) else eq
                                            }
                                        },
                                        label = "Вес снаряда (кг)",
                                        keyboardType = KeyboardType.Decimal,
                                    )
                                }

                                EquipmentCategory.BARBELL -> {
                                    EmeraldInputField(
                                        value = (item.maxWeightKg ?: 140.0).toInt().toString(),
                                        onValueChange = { raw ->
                                            val v = raw.replace(',', '.').toDoubleOrNull() ?: 140.0
                                            editedItems = editedItems.mapIndexed { i, eq ->
                                                if (i == idx) eq.copy(maxWeightKg = v) else eq
                                            }
                                        },
                                        label = "Макс. вес штанги с блинами (кг)",
                                        keyboardType = KeyboardType.Decimal,
                                    )
                                }

                                else -> Unit
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            FormPrimaryMintButton(onClick = { onSave(editedItems) }) {
                Text(
                    text = "Сохранить инвентарь",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UserParametersSheet(
    userParameters: UserFitnessParameters,
    onSave: (UserFitnessParameters) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var goal by remember(userParameters) {
        mutableStateOf(userParameters.goal.ifBlank { "Развитие мышц" })
    }
    var level by remember(userParameters) {
        mutableStateOf(userParameters.level.ifBlank { "Средний" })
    }
    var location by remember(userParameters) {
        mutableStateOf(userParameters.location.ifBlank { "В зале" })
    }
    var daysPerWeek by remember(userParameters) {
        mutableIntStateOf(userParameters.daysPerWeek.takeIf { it in 1..7 } ?: 3)
    }
    var durationMinutes by remember(userParameters) {
        mutableIntStateOf(userParameters.durationMinutes.takeIf { it > 0 } ?: 60)
    }
    var experienceMonthsText by remember(userParameters) {
        mutableStateOf(userParameters.trainingExperienceMonths?.toString() ?: "")
    }
    var availableDays by remember(userParameters) {
        mutableStateOf(userParameters.availableDays)
    }
    var preferredMuscles by remember(userParameters) {
        mutableStateOf(userParameters.preferredMuscles)
    }
    var healthRestrictions by remember(userParameters) {
        mutableStateOf(userParameters.healthRestrictions)
    }
    var customRestrictionInput by remember { mutableStateOf("") }
    var excludedExercises by remember(userParameters) {
        mutableStateOf(userParameters.excludedExercises)
    }
    var excludedInput by remember { mutableStateOf("") }
    var priorSports by remember(userParameters) {
        mutableStateOf(userParameters.priorSports)
    }
    var notes by remember(userParameters) {
        mutableStateOf(userParameters.notes ?: "")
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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EmeraldModalHeader(
                title = "Мои параметры",
                subtitle = "Используются в генераторе сплитов, Safety Guard и автоподборе весов",
                onClose = onDismiss,
            )

            EmeraldSectionLabel("Основная цель")
            GoalChipsSelector(selectedGoal = goal, onSelectGoal = { goal = it })

            EmeraldSectionLabel("Уровень подготовки")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WORKOUT_LEVEL_PRESETS.forEach { lvl ->
                    EmeraldSelectChip(
                        label = lvl,
                        selected = level.equals(lvl, ignoreCase = true),
                        onClick = { level = lvl },
                    )
                }
            }

            EmeraldInputField(
                value = experienceMonthsText,
                onValueChange = { experienceMonthsText = it.filter(Char::isDigit) },
                label = "Силовой стаж (месяцев)",
                placeholder = "Например: 12",
                keyboardType = KeyboardType.Number,
            )

            EmeraldSectionLabel("Локация")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WORKOUT_LOCATION_PRESETS.forEach { loc ->
                    EmeraldSelectChip(
                        label = loc,
                        selected = location.equals(loc, ignoreCase = true),
                        onClick = { location = loc },
                    )
                }
            }

            EmeraldSectionLabel("Тренировок в неделю")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(2, 3, 4, 5, 6).forEach { count ->
                    EmeraldSelectChip(
                        label = "$count",
                        selected = daysPerWeek == count,
                        onClick = { daysPerWeek = count },
                    )
                }
            }

            EmeraldSectionLabel("Целевая длительность (мин)")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(30, 45, 55, 60, 75, 90).forEach { mins ->
                    EmeraldSelectChip(
                        label = "$mins мин",
                        selected = durationMinutes == mins,
                        onClick = { durationMinutes = mins },
                    )
                }
            }

            EmeraldSectionLabel("Доступные дни недели")
            WeekdayNamesSelector(
                selectedNames = availableDays,
                onToggleDayName = { day ->
                    availableDays = if (availableDays.any { it.equals(day, ignoreCase = true) }) {
                        availableDays.filterNot { it.equals(day, ignoreCase = true) }
                    } else {
                        availableDays + day
                    }
                },
            )

            EmeraldSectionLabel("Бэкграунд в других видах спорта")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SportType.entries
                    .filter { it != SportType.STRENGTH && it != SportType.REST }
                    .forEach { sport ->
                        val active = sport in priorSports
                        EmeraldSelectChip(
                            label = SportDefinitions.of(sport).nameRu,
                            selected = active,
                            onClick = {
                                priorSports = if (active) priorSports - sport else priorSports + sport
                            },
                        )
                    }
            }

            EmeraldSectionLabel("Приоритетные группы мышц")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
                    MuscleGroup.LOWERBACK,
                ).forEach { m ->
                    val active = m in preferredMuscles
                    EmeraldSelectChip(
                        label = MuscleNormalizer.displayNameRu(m.rawKey),
                        selected = active,
                        onClick = {
                            preferredMuscles = if (active) preferredMuscles - m else preferredMuscles + m
                        },
                    )
                }
            }

            EmeraldSectionLabel("Ограничения здоровья")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                HealthRestrictionPresets.ALL.forEach { preset ->
                    val active = healthRestrictions.any { it.equals(preset, ignoreCase = true) }
                    EmeraldSelectChip(
                        label = preset,
                        selected = active,
                        onClick = {
                            healthRestrictions = if (active) {
                                healthRestrictions.filterNot { it.equals(preset, ignoreCase = true) }
                            } else {
                                healthRestrictions + preset
                            }
                        },
                        accentColor = colors.warning,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmeraldInputField(
                    value = customRestrictionInput,
                    onValueChange = { customRestrictionInput = it },
                    label = "Своё ограничение",
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        val trimmed = customRestrictionInput.trim()
                        if (trimmed.isNotEmpty() && trimmed !in healthRestrictions) {
                            healthRestrictions = healthRestrictions + trimmed
                            customRestrictionInput = ""
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Добавить",
                        tint = colors.emeraldAccent,
                    )
                }
            }

            EmeraldSectionLabel("Исключённые упражнения")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmeraldInputField(
                    value = excludedInput,
                    onValueChange = { excludedInput = it },
                    label = "Название упражнения",
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        val trimmed = excludedInput.trim()
                        if (trimmed.isNotEmpty() && trimmed !in excludedExercises) {
                            excludedExercises = excludedExercises + trimmed
                            excludedInput = ""
                        }
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Добавить",
                        tint = colors.emeraldAccent,
                    )
                }
            }
            if (excludedExercises.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    excludedExercises.forEach { ex ->
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { excludedExercises = excludedExercises - ex },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inspectorSkippedBg,
                            border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = ex,
                                    color = colors.emeraldTextPrimary,
                                    fontSize = 11.sp,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Удалить",
                                    tint = colors.danger,
                                    modifier = Modifier.size(13.dp),
                                )
                            }
                        }
                    }
                }
            }

            EmeraldInputField(
                value = notes,
                onValueChange = { notes = it },
                label = "Заметки",
                singleLine = false,
                maxLines = 3,
            )

            FormPrimaryMintButton(
                onClick = {
                    onSave(
                        UserFitnessParameters(
                            goal = goal,
                            level = level,
                            location = location,
                            daysPerWeek = daysPerWeek,
                            durationMinutes = durationMinutes,
                            availableDays = availableDays,
                            preferredMuscles = preferredMuscles,
                            excludedExercises = excludedExercises,
                            healthRestrictions = healthRestrictions,
                            notes = notes.trim().takeIf(String::isNotEmpty),
                            trainingExperienceMonths = experienceMonthsText.toIntOrNull(),
                            priorSports = priorSports,
                        )
                    )
                },
            ) {
                Text(
                    text = "Сохранить параметры",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
