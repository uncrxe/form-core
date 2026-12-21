package com.formcore.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.AdditionalSportsSelector
import com.formcore.core.designsystem.FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION
import com.formcore.core.designsystem.FormFloatingCard
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTile
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.TrainingExperienceSelector
import com.formcore.core.designsystem.TrainingFrequencySelector
import com.formcore.core.designsystem.TrainingGoalSelector
import com.formcore.core.designsystem.TrainingLocationSelector
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WellbeingCheckin
import androidx.compose.material.icons.rounded.Tune
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProfileSheet(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit,
) {
    var name by remember(profile) { mutableStateOf(profile.name) }
    var ageText by remember(profile) { mutableStateOf(if (profile.age > 0) profile.age.toString() else "") }
    var heightText by remember(profile) { mutableStateOf(if (profile.heightCm > 0) profile.heightCm.toString() else "") }
    var weightText by remember(profile) {
        mutableStateOf(
            if (profile.weightKg > 0.0) {
                if (profile.weightKg % 1.0 == 0.0) profile.weightKg.roundToInt().toString()
                else profile.weightKg.toString()
            } else {
                ""
            },
        )
    }
    var goal by remember(profile) {
        mutableStateOf(
            if (profile.fitnessGoal.isBlank()) "" else OnboardingEngine.displayGoalRu(profile.fitnessGoal),
        )
    }
    var level by remember(profile) {
        mutableStateOf(
            if (profile.experienceLevel.isBlank()) {
                OnboardingEngine.displayExperienceRu(com.formcore.core.model.TrainingExperience.INTERMEDIATE)
            } else {
                OnboardingEngine.displayExperienceRu(profile.experienceLevel)
            },
        )
    }

    val parsedAge = if (ageText.isBlank()) null else OnboardingEngine.parseAgeInput(ageText)
    val parsedWeight = if (weightText.isBlank()) null else OnboardingEngine.parseWeightInput(weightText)
    val isAgeValid = ageText.isBlank() || parsedAge != null
    val isWeightValid = weightText.isBlank() || parsedWeight != null
    val showChildNotice = parsedAge != null && OnboardingEngine.isChildAge(parsedAge)
    val showMinorNotice = parsedAge != null && OnboardingEngine.isMinorAge(parsedAge) && !showChildNotice
    val colors = FormTheme.colors

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = "Редактирование профиля",
                subtitle = "Атлет form core",
                leadingIcon = Icons.Rounded.Person,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                enabled = isAgeValid && isWeightValid,
                modifier = Modifier.testTag("edit_profile_save_btn"),
                onClick = {
                    val normalizedGoal = OnboardingEngine.resolveTrainingGoal(goal)?.rawKey
                        ?: goal.trim().ifBlank { "general_fitness" }
                    val normalizedLevel = OnboardingEngine.resolveTrainingExperience(level)?.rawKey
                        ?: level.ifBlank { "intermediate" }
                    onSave(
                        profile.copy(
                            name = name.trim(),
                            age = parsedAge ?: 0,
                            heightCm = heightText.toIntOrNull() ?: 0,
                            weightKg = parsedWeight ?: 0.0,
                            fitnessGoal = normalizedGoal,
                            experienceLevel = normalizedLevel,
                        ),
                    )
                },
            ) {
                Text(
                    text = "Сохранить",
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FormSheetTextField(
                label = "Имя пользователя",
                value = name,
                onValueChange = { name = it },
                placeholder = "Например, Иван",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSheetTextField(
                    label = "Возраст",
                    value = ageText,
                    onValueChange = { ageText = it.filter { ch -> ch.isDigit() }.take(3) },
                    placeholder = "—",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                    inputModifier = Modifier.testTag("edit_profile_age_input"),
                )
                FormSheetTextField(
                    label = "Рост (см)",
                    value = heightText,
                    onValueChange = { heightText = it.filter { ch -> ch.isDigit() } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                FormSheetTextField(
                    label = "Вес (кг)",
                    value = weightText,
                    onValueChange = { raw ->
                        weightText = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                    },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                    inputModifier = Modifier.testTag("edit_profile_weight_input"),
                )
            }

            if (!isAgeValid) {
                Text(
                    text = "Укажите возраст от ${OnboardingEngine.MIN_AGE_YEARS} до ${OnboardingEngine.MAX_AGE_YEARS} лет",
                    color = colors.danger,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("edit_profile_age_error"),
                )
            }
            if (!isWeightValid) {
                Text(
                    text = "Вес тела должен быть от ${OnboardingEngine.MIN_WEIGHT_KG.toInt()} до ${OnboardingEngine.MAX_WEIGHT_KG.toInt()} кг.",
                    color = colors.danger,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("edit_profile_weight_error"),
                )
            }
            if (showChildNotice) {
                Text(
                    text = OnboardingEngine.CHILD_AGE_NOTICE_RU,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("edit_profile_child_notice"),
                )
            }
            if (showMinorNotice) {
                Text(
                    text = OnboardingEngine.MINOR_NOTICE_RU,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("edit_profile_minor_notice"),
                )
            }

            FormSection(title = "Уровень подготовки") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.EXPERIENCE_LEVELS.forEach { lvl ->
                        val isMatch = level == lvl ||
                            (OnboardingEngine.resolveTrainingExperience(level) != null &&
                                OnboardingEngine.resolveTrainingExperience(level) ==
                                OnboardingEngine.resolveTrainingExperience(lvl))
                        FormChoiceChip(
                            label = lvl,
                            selected = isMatch,
                            onClick = { level = lvl },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            FormSection(title = "Основная цель") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.PROFILE_GOALS.forEach { presetGoal ->
                        FormChoiceChip(
                            label = presetGoal,
                            selected = goal.equals(presetGoal, ignoreCase = true),
                            onClick = { goal = presetGoal },
                        )
                    }
                }
                FormSheetTextField(
                    label = null,
                    value = goal,
                    onValueChange = { goal = it },
                    placeholder = "Или укажите свою цель...",
                )
            }
        }
    }
}

@Composable
fun TrainingParametersSheet(
    profile: UserProfile,
    parameters: UserFitnessParameters,
    onDismiss: () -> Unit,
    onSave: (UserFitnessParameters) -> Unit,
) {
    var selectedGoal by remember(profile, parameters) {
        mutableStateOf(
            OnboardingEngine.resolveTrainingGoal(parameters.goal)
                ?: OnboardingEngine.resolveTrainingGoal(profile.fitnessGoal),
        )
    }
    var selectedExperience by remember(profile, parameters) {
        mutableStateOf(
            OnboardingEngine.resolveTrainingExperience(parameters.level)
                ?: OnboardingEngine.resolveTrainingExperience(profile.experienceLevel),
        )
    }
    var selectedLocation by remember(parameters) {
        mutableStateOf(OnboardingEngine.resolveTrainingLocation(parameters.location))
    }
    var workoutsPerWeek by remember(parameters) {
        mutableStateOf(parameters.daysPerWeek.takeIf { it in 1..7 })
    }
    var selectedSports by remember(profile, parameters) {
        mutableStateOf(
            OnboardingEngine.sanitizeAdditionalSports(
                (parameters.priorSports + profile.priorSports).toSet(),
            ),
        )
    }
    val sportOptions = remember { OnboardingEngine.additionalSportOptions() }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = "Параметры тренировок",
                subtitle = "Цель, опыт, формат, частота и доп. спорт",
                leadingIcon = Icons.Rounded.Tune,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                onClick = {
                    onSave(
                        parameters.copy(
                            goal = selectedGoal?.rawKey.orEmpty(),
                            level = selectedExperience?.rawKey.orEmpty(),
                            location = selectedLocation?.rawKey.orEmpty(),
                            daysPerWeek = workoutsPerWeek ?: 0,
                            priorSports = selectedSports.toList(),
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FormSection(title = "Основная цель") {
                TrainingGoalSelector(
                    selectedGoal = selectedGoal,
                    onSelectGoal = { selectedGoal = it },
                    compact = true,
                )
            }

            FormSection(title = "Опыт") {
                TrainingExperienceSelector(
                    selectedExperience = selectedExperience,
                    onSelectExperience = { selectedExperience = it },
                    compact = true,
                )
            }

            FormSection(title = "Место тренировок") {
                TrainingLocationSelector(
                    selectedLocation = selectedLocation,
                    onSelectLocation = { selectedLocation = it },
                    compact = true,
                )
            }

            FormSection(
                title = "Тренировок в неделю",
                trailing = {
                    FormChoiceChip(
                        label = OnboardingEngine.UNSET_LABEL_RU,
                        selected = workoutsPerWeek == null,
                        onClick = { workoutsPerWeek = null },
                    )
                },
            ) {
                TrainingFrequencySelector(
                    selectedDays = workoutsPerWeek,
                    onSelectDays = { workoutsPerWeek = it },
                    showGeneratorHint = false,
                )
            }

            FormSection(title = "Дополнительный спорт") {
                AdditionalSportsSelector(
                    options = sportOptions,
                    selectedSports = selectedSports,
                    onToggleSport = { sport ->
                        selectedSports = if (sport in selectedSports) {
                            selectedSports - sport
                        } else {
                            selectedSports + sport
                        }
                    },
                    compact = true,
                )
            }
        }
    }
}

@Composable
fun EquipmentSheet(
    equipmentList: List<EquipmentItem>,
    activePreset: EquipmentPreset,
    onDismiss: () -> Unit,
    onSave: (List<EquipmentItem>) -> Unit,
) {
    val colors = FormTheme.colors
    var draftList by remember(equipmentList) { mutableStateOf(equipmentList) }
    var currentPreset by remember(activePreset) { mutableStateOf(activePreset) }

    val quickPresets = listOf(
        EquipmentPreset.BODYWEIGHT_ONLY,
        EquipmentPreset.HOME_MINIMAL,
        EquipmentPreset.HOME_DUMBBELLS,
        EquipmentPreset.FULL_GYM,
    )

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = "Мой инвентарь",
                subtitle = "Используется генератором программ",
                leadingIcon = Icons.Rounded.FitnessCenter,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(onClick = { onSave(draftList) }) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FormSection(title = "Быстрые пресеты") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickPresets.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowPresets.forEach { preset ->
                                FormTile(
                                    label = preset.labelRu,
                                    selected = currentPreset == preset,
                                    onClick = {
                                        currentPreset = preset
                                        draftList = ProfileEngine.applyEquipmentPreset(draftList, preset)
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            val selectedCount = draftList.count { it.selected }
            FormSection(title = "Доступное оборудование ($selectedCount выбрано)") {
                draftList.forEachIndexed { index, item ->
                    val isSelected = item.selected
                    FormListRow(
                        title = item.name,
                        subtitle = item.categoryName,
                        selected = isSelected,
                        onClick = {
                            currentPreset = EquipmentPreset.CUSTOM
                            draftList = draftList.toMutableList().also { list ->
                                list[index] = item.copy(selected = !isSelected, owned = !isSelected)
                            }
                        },
                        trailingContent = {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (isSelected) colors.mintPrimary else colors.surfaceCard)
                                    .border(
                                        1.dp,
                                        if (isSelected) colors.mintPrimary else colors.borderElevated,
                                        RoundedCornerShape(6.dp),
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.canvasBg,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                        },
                        expandedContent = when {
                            isSelected && item.id == EquipmentCategory.DUMBBELLS_ADJUSTABLE -> {
                                {
                                    HorizontalDivider(color = colors.borderSubtle)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        NumericCompactField(
                                            label = "Мин (кг)",
                                            value = (item.minWeightKg ?: 2.0).roundToInt().toString(),
                                            onValueChange = { txt ->
                                                val v = txt.toDoubleOrNull() ?: 2.0
                                                draftList = draftList.toMutableList().also { list ->
                                                    list[index] = item.copy(minWeightKg = v)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        NumericCompactField(
                                            label = "Макс (кг)",
                                            value = (item.maxWeightKg ?: 32.0).roundToInt().toString(),
                                            onValueChange = { txt ->
                                                val v = txt.toDoubleOrNull() ?: 32.0
                                                draftList = draftList.toMutableList().also { list ->
                                                    list[index] = item.copy(maxWeightKg = v)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        NumericCompactField(
                                            label = "Шаг (кг)",
                                            value = (item.weightStepKg ?: 2.0).roundToInt().toString(),
                                            onValueChange = { txt ->
                                                val v = txt.toDoubleOrNull() ?: 2.0
                                                draftList = draftList.toMutableList().also { list ->
                                                    list[index] = item.copy(weightStepKg = v)
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            isSelected && item.id == EquipmentCategory.BARBELL -> {
                                {
                                    HorizontalDivider(color = colors.borderSubtle)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Макс. вес штанги (кг)",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        NumericCompactField(
                                            label = null,
                                            value = (item.maxWeightKg ?: 140.0).roundToInt().toString(),
                                            onValueChange = { txt ->
                                                val v = txt.toDoubleOrNull() ?: 140.0
                                                draftList = draftList.toMutableList().also { list ->
                                                    list[index] = item.copy(maxWeightKg = v)
                                                }
                                            },
                                            modifier = Modifier.width(88.dp),
                                        )
                                    }
                                }
                            }
                            else -> null
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun BodyMeasurementsSheet(
    measurements: List<BodyMeasurement>,
    weightUnit: WeightUnit,
    onSave: (BodyMeasurement) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val todayIso = remember { DateUtils.formatLocalIsoDate(LocalDate.now()) }
    var weightText by remember { mutableStateOf("") }
    var waistText by remember { mutableStateOf("") }
    var chestText by remember { mutableStateOf("") }
    var armText by remember { mutableStateOf("") }
    var thighText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }
    val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = "Замеры тела",
                subtitle = "Дата: $todayIso",
                leadingIcon = Icons.Rounded.MonitorWeight,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                onClick = {
                    onSave(
                        BodyMeasurement(
                            id = "",
                            date = todayIso,
                            weightKg = weightText.toDoubleOrNull(),
                            waistCm = waistText.toDoubleOrNull(),
                            chestCm = chestText.toDoubleOrNull(),
                            armCm = armText.toDoubleOrNull(),
                            thighCm = thighText.toDoubleOrNull(),
                            notes = notesText.trim().takeIf { it.isNotEmpty() },
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                },
            ) {
                Text(
                    text = "Сохранить замер",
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSheetTextField(
                    label = "Вес (кг)",
                    value = weightText,
                    onValueChange = { weightText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FormSheetTextField(
                    label = "Талия (см)",
                    value = waistText,
                    onValueChange = { waistText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSheetTextField(
                    label = "Грудь (см)",
                    value = chestText,
                    onValueChange = { chestText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FormSheetTextField(
                    label = "Рука (см)",
                    value = armText,
                    onValueChange = { armText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                FormSheetTextField(
                    label = "Бедро (см)",
                    value = thighText,
                    onValueChange = { thighText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }

            FormSheetTextField(
                label = "Заметка",
                value = notesText,
                onValueChange = { notesText = it },
                placeholder = "Например, утром натощак",
            )

            if (measurements.isNotEmpty()) {
                FormSection(title = "История замеров") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        measurements.take(8).forEach { m ->
                            Surface(
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                color = colors.surfaceElevated,
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = m.date,
                                            color = colors.mintPrimary,
                                            style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                        )
                                        if (m.weightKg != null) {
                                            Text(
                                                text = "${ProfileEngine.formatWeight(m.weightKg!!, weightUnit)} $unitLabel",
                                                color = colors.textPrimary,
                                                style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            )
                                        }
                                    }
                                    val details = buildList {
                                        m.waistCm?.let { add("Талия: ${formatPointNumber(it)} см") }
                                        m.chestCm?.let { add("Грудь: ${formatPointNumber(it)} см") }
                                        m.armCm?.let { add("Рука: ${formatPointNumber(it)} см") }
                                        m.thighCm?.let { add("Бедро: ${formatPointNumber(it)} см") }
                                    }.joinToString(" · ")
                                    if (details.isNotEmpty()) {
                                        Text(
                                            text = details,
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                        )
                                    }
                                    if (!m.notes.isNullOrBlank()) {
                                        Text(
                                            text = m.notes!!,
                                            color = colors.textMuted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WellbeingCheckinSheet(
    checkins: List<WellbeingCheckin>,
    onSave: (WellbeingCheckin) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val todayIso = remember { DateUtils.formatLocalIsoDate(LocalDate.now()) }
    var sleepText by remember { mutableStateOf("7.5") }
    var fatigue by remember { mutableStateOf(2) }
    var soreness by remember { mutableStateOf(2) }
    var jointPain by remember { mutableStateOf(1) }
    var notesText by remember { mutableStateOf("") }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = "Чек-ин самочувствия",
                subtitle = "Учитывается AdaptiveLoadEngine и SafetyGuard",
                leadingIcon = Icons.Rounded.Bedtime,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                onClick = {
                    onSave(
                        WellbeingCheckin(
                            id = "",
                            date = todayIso,
                            sleepHours = sleepText.toDoubleOrNull(),
                            fatigue = fatigue,
                            soreness = soreness,
                            jointPain = jointPain,
                            notes = notesText.trim().takeIf { it.isNotEmpty() },
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                },
            ) {
                Text(
                    text = "Сохранить чек-ин",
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FormSheetTextField(
                label = "Сон прошлой ночью (часы)",
                value = sleepText,
                onValueChange = { sleepText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                placeholder = "7.5",
                keyboardType = KeyboardType.Decimal,
            )

            RatingScaleRow(
                label = "Усталость (1 — бодр, 5 — истощён)",
                selected = fatigue,
                onSelect = { fatigue = it },
            )
            RatingScaleRow(
                label = "Мышечная болезненность (1–5)",
                selected = soreness,
                onSelect = { soreness = it },
            )
            RatingScaleRow(
                label = "Боль в суставах (1 — нет, 5 — сильная)",
                selected = jointPain,
                onSelect = { jointPain = it },
            )

            FormSheetTextField(
                label = "Комментарий",
                value = notesText,
                onValueChange = { notesText = it },
                placeholder = "Ощущения до или после нагрузки",
            )

            if (checkins.isNotEmpty()) {
                FormSection(title = "Последние отметки") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        checkins.take(6).forEach { c ->
                            Surface(
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                color = colors.surfaceElevated,
                                border = BorderStroke(1.dp, colors.borderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = c.date,
                                        color = colors.mintPrimary,
                                        style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    )
                                    val summary = buildList {
                                        c.sleepHours?.let { add("Сон: ${formatPointNumber(it)}ч") }
                                        c.fatigue?.let { add("Усталость: $it/5") }
                                        c.soreness?.let { add("Крепатура: $it/5") }
                                        c.jointPain?.let { add("Суставы: $it/5") }
                                    }.joinToString(" · ")
                                    if (summary.isNotEmpty()) {
                                        Text(
                                            text = summary,
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                        )
                                    }
                                    if (!c.notes.isNullOrBlank()) {
                                        Text(
                                            text = c.notes!!,
                                            color = colors.textMuted,
                                            fontSize = 11.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RatingScaleRow(
    label: String,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    FormSection(title = label) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (1..5).forEach { value ->
                FormChoiceChip(
                    label = "$value",
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
