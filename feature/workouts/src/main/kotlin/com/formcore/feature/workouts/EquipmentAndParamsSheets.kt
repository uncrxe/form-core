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
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.formcore.core.designsystem.FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION
import com.formcore.core.designsystem.FormFloatingCard
import com.formcore.core.designsystem.FormFloatingCardPlacement
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingLocation
import com.formcore.core.model.UserFitnessParameters

@Composable
internal fun EquipmentSheet(
    equipmentList: List<EquipmentItem>,
    onSave: (List<EquipmentItem>) -> Unit,
    onResetToDefaults: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var editedItems by remember(equipmentList) { mutableStateOf(equipmentList) }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = "Мой инвентарь",
                subtitle = "Генератор программ и подбор весов учитывают выбранное оборудование",
                leadingIcon = Icons.Rounded.FitnessCenter,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(onClick = { onSave(editedItems) }) {
                Text(
                    text = "Сохранить инвентарь",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .miuixOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = FormTokens.sheetBodyPaddingVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FormSecondaryButton(
                onClick = onResetToDefaults,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Сбросить по умолчанию",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            editedItems.forEachIndexed { idx, item ->
                val isSelected = item.selected || item.owned == true
                FormListRow(
                    title = item.name,
                    subtitle = item.categoryName,
                    selected = isSelected,
                    onClick = {
                        val nextSelected = !isSelected
                        editedItems = editedItems.mapIndexed { i, eq ->
                            if (i == idx) eq.copy(selected = nextSelected, owned = nextSelected) else eq
                        }
                    },
                    trailingContent = {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (isSelected) colors.mintPrimary else colors.textMuted,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    expandedContent = if (isSelected && (
                            item.id == EquipmentCategory.DUMBBELLS_ADJUSTABLE ||
                                item.id == EquipmentCategory.DUMBBELLS_FIXED ||
                                item.id == EquipmentCategory.KETTLEBELLS ||
                                item.id == EquipmentCategory.BARBELL
                            )
                    ) {
                        {
                            when (item.id) {
                                EquipmentCategory.DUMBBELLS_ADJUSTABLE -> {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FormSheetTextField(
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
                                        FormSheetTextField(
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
                                        FormSheetTextField(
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
                                    FormSheetTextField(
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
                                    FormSheetTextField(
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
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UserParametersSheet(
    userParameters: UserFitnessParameters,
    onSave: (UserFitnessParameters) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors

    var goal by remember(userParameters) {
        mutableStateOf(
            if (userParameters.goal.isBlank()) "Развитие мышц"
            else OnboardingEngine.displayGoalRu(userParameters.goal),
        )
    }
    var level by remember(userParameters) {
        mutableStateOf(
            if (userParameters.level.isBlank()) OnboardingEngine.displayExperienceRu(TrainingExperience.INTERMEDIATE)
            else OnboardingEngine.displayExperienceRu(userParameters.level),
        )
    }
    var location by remember(userParameters) {
        mutableStateOf(
            if (userParameters.location.isBlank()) OnboardingEngine.displayLocationRu(TrainingLocation.GYM)
            else OnboardingEngine.displayLocationRu(userParameters.location),
        )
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

    FormFloatingCard(
        onDismissRequest = onDismiss,
        placement = FormFloatingCardPlacement.CENTER,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        shape = RoundedCornerShape(24.dp),
        header = {
            FormSheetHeader(
                title = "Мои параметры",
                subtitle = "Используются в генераторе сплитов, Safety Guard и автоподборе весов",
                leadingIcon = Icons.Rounded.Tune,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                onClick = {
                    val normalizedGoal = OnboardingEngine.resolveTrainingGoal(goal)?.rawKey ?: goal
                    val normalizedLevel = OnboardingEngine.resolveTrainingExperience(level)?.rawKey ?: level
                    val normalizedLocation = OnboardingEngine.resolveTrainingLocation(location)?.rawKey ?: location
                    onSave(
                        UserFitnessParameters(
                            goal = normalizedGoal,
                            level = normalizedLevel,
                            location = normalizedLocation,
                            daysPerWeek = daysPerWeek,
                            durationMinutes = durationMinutes,
                            availableDays = availableDays,
                            preferredMuscles = preferredMuscles,
                            excludedExercises = excludedExercises,
                            healthRestrictions = healthRestrictions,
                            notes = notes.trim().takeIf(String::isNotEmpty),
                            trainingExperienceMonths = experienceMonthsText.toIntOrNull(),
                            priorSports = priorSports,
                        ),
                    )
                },
            ) {
                Text(
                    text = "Сохранить параметры",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        },
    ) {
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
            FormSection(title = "Основная цель") {
                GoalChipsSelector(selectedGoal = goal, onSelectGoal = { goal = it })
            }

            FormSection(title = "Уровень подготовки") {
                val resolvedLevel = OnboardingEngine.resolveTrainingExperience(level)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WORKOUT_LEVEL_PRESETS.forEach { lvl ->
                        val isMatch = level.equals(lvl, ignoreCase = true) ||
                            (resolvedLevel != null && resolvedLevel == OnboardingEngine.resolveTrainingExperience(lvl))
                        EmeraldSelectChip(
                            label = lvl,
                            selected = isMatch,
                            onClick = { level = lvl },
                        )
                    }
                }
            }

            FormSheetTextField(
                value = experienceMonthsText,
                onValueChange = { experienceMonthsText = it.filter(Char::isDigit) },
                label = "Силовой стаж (месяцев)",
                placeholder = "Например: 12",
                keyboardType = KeyboardType.Number,
            )

            FormSection(title = "Локация") {
                val resolvedLocation = OnboardingEngine.resolveTrainingLocation(location)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WORKOUT_LOCATION_PRESETS.forEach { loc ->
                        val isMatch = location.equals(loc, ignoreCase = true) ||
                            (resolvedLocation != null && resolvedLocation == OnboardingEngine.resolveTrainingLocation(loc))
                        EmeraldSelectChip(
                            label = loc,
                            selected = isMatch,
                            onClick = { location = loc },
                        )
                    }
                }
            }

            FormSection(title = "Тренировок в неделю") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 3, 4, 5, 6).forEach { count ->
                        EmeraldSelectChip(
                            label = "$count",
                            selected = daysPerWeek == count,
                            onClick = { daysPerWeek = count },
                        )
                    }
                }
            }

            FormSection(title = "Целевая длительность (мин)") {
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
            }

            FormSection(title = "Доступные дни недели") {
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
            }

            FormSection(title = "Бэкграунд в других видах спорта") {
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
            }

            FormSection(title = "Приоритетные группы мышц") {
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
            }

            FormSection(title = "Ограничения здоровья") {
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
                    FormSheetTextField(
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
                            tint = colors.mintPrimary,
                        )
                    }
                }
            }

            FormSection(title = "Исключённые упражнения") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FormSheetTextField(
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
                            tint = colors.mintPrimary,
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
                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .clickable { excludedExercises = excludedExercises - ex },
                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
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
                                        color = colors.textPrimary,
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
            }

            FormSheetTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Заметки",
                singleLine = false,
                maxLines = 3,
            )
        }
    }
}
