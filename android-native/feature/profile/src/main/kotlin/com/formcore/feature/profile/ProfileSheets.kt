package com.formcore.feature.profile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.formcore.core.data.StorageHealthSummary
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressKpiStats
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.domain.ReminderScheduleCalculator
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.TextSizeMode
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WellbeingCheckin
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileSheet(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (UserProfile) -> Unit,
) {
    val colors = FormTheme.colors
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
    var goal by remember(profile) { mutableStateOf(profile.fitnessGoal) }
    var level by remember(profile) { mutableStateOf(profile.experienceLevel.ifBlank { "Средний" }) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = "Редактирование профиля",
                subtitle = "Атлет FORM Core",
                icon = Icons.Rounded.Person,
                onDismiss = onDismiss,
            )

            SheetTextField(
                label = "Имя пользователя",
                value = name,
                onValueChange = { name = it },
                placeholder = "Например, Иван",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetTextField(
                    label = "Возраст",
                    value = ageText,
                    onValueChange = { ageText = it.filter { ch -> ch.isDigit() } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                SheetTextField(
                    label = "Рост (см)",
                    value = heightText,
                    onValueChange = { heightText = it.filter { ch -> ch.isDigit() } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.weight(1f),
                )
                SheetTextField(
                    label = "Вес (кг)",
                    value = weightText,
                    onValueChange = { raw ->
                        weightText = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                    },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Уровень подготовки",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.EXPERIENCE_LEVELS.forEach { lvl ->
                        SelectableChip(
                            label = lvl,
                            selected = level == lvl,
                            onClick = { level = lvl },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Основная цель",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.PROFILE_GOALS.forEach { presetGoal ->
                        SelectableChip(
                            label = presetGoal,
                            selected = goal == presetGoal,
                            onClick = { goal = presetGoal },
                        )
                    }
                }
                SheetTextField(
                    label = null,
                    value = goal,
                    onValueChange = { goal = it },
                    placeholder = "Или укажите свою цель...",
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            FormPrimaryMintButton(
                onClick = {
                    onSave(
                        profile.copy(
                            name = name.trim(),
                            age = ageText.toIntOrNull() ?: 0,
                            heightCm = heightText.toIntOrNull() ?: 0,
                            weightKg = weightText.toDoubleOrNull() ?: 0.0,
                            fitnessGoal = goal.trim().ifBlank { "Развитие мышц" },
                            experienceLevel = level.ifBlank { "Средний" },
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
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserParametersSheet(
    params: UserFitnessParameters,
    onDismiss: () -> Unit,
    onSave: (UserFitnessParameters) -> Unit,
) {
    val colors = FormTheme.colors
    var draft by remember(params) { mutableStateOf(params) }
    var newExcluded by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = "Мои параметры",
                subtitle = "База для генератора и адаптации",
                icon = Icons.Rounded.Tune,
                onDismiss = onDismiss,
            )

            // Goal
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Главная цель")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.PARAMETER_GOALS.forEach { g ->
                        SelectableChip(
                            label = g,
                            selected = draft.goal == g,
                            onClick = { draft = draft.copy(goal = g) },
                        )
                    }
                }
            }

            // Level
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Уровень")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.EXPERIENCE_LEVELS.forEach { lvl ->
                        SelectableChip(
                            label = lvl,
                            selected = draft.level == lvl,
                            onClick = { draft = draft.copy(level = lvl) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Location
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Место тренировок")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProfileEngine.TRAINING_LOCATIONS.forEach { loc ->
                        SelectableChip(
                            label = loc,
                            selected = draft.location == loc,
                            onClick = { draft = draft.copy(location = loc) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Days per week
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Тренировок в неделю")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(2, 3, 4, 5, 6).forEach { count ->
                        SelectableChip(
                            label = "$count",
                            selected = draft.daysPerWeek == count,
                            onClick = { draft = draft.copy(daysPerWeek = count) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Duration
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Длительность сессии (мин)")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(30, 45, 60, 75, 90).forEach { min ->
                        SelectableChip(
                            label = "$min",
                            selected = draft.durationMinutes == min,
                            onClick = { draft = draft.copy(durationMinutes = min) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Available days
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Доступные дни недели")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ProfileEngine.DAYS_OF_WEEK_SHORT.forEach { day ->
                        val isSelected = day in draft.availableDays
                        SelectableChip(
                            label = day,
                            selected = isSelected,
                            onClick = {
                                val next = if (isSelected) {
                                    if (draft.availableDays.size > 1) draft.availableDays - day else draft.availableDays
                                } else {
                                    draft.availableDays + day
                                }
                                draft = draft.copy(availableDays = next)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Preferred muscles
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel("Предпочитаемые мышечные группы")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MuscleDefinitions.CANONICAL_ANATOMY_MUSCLES.forEach { muscle ->
                        val info = MuscleDefinitions.ALL[muscle]
                        if (info != null) {
                            val selected = muscle in draft.preferredMuscles
                            SelectableChip(
                                label = info.nameRu,
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        if (draft.preferredMuscles.size > 1) {
                                            draft.preferredMuscles - muscle
                                        } else {
                                            draft.preferredMuscles
                                        }
                                    } else {
                                        draft.preferredMuscles + muscle
                                    }
                                    draft = draft.copy(preferredMuscles = next)
                                },
                            )
                        }
                    }
                }
            }

            // Health restrictions
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Ограничения по движениям и здоровью",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "Генератор и SafetyGuard исключат травмоопасные упражнения и предложат мягкие альтернативы.",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )

                    HealthRestrictionPresets.ALL.forEach { restriction ->
                        val checked = restriction in draft.healthRestrictions
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val next = if (checked) {
                                        draft.healthRestrictions - restriction
                                    } else {
                                        draft.healthRestrictions + restriction
                                    }
                                    draft = draft.copy(healthRestrictions = next)
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isNowChecked ->
                                    val next = if (isNowChecked) {
                                        (draft.healthRestrictions + restriction).distinct()
                                    } else {
                                        draft.healthRestrictions - restriction
                                    }
                                    draft = draft.copy(healthRestrictions = next)
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.mintPrimary,
                                    checkmarkColor = colors.canvasBg,
                                    uncheckedColor = colors.textSecondary,
                                ),
                            )
                            Text(
                                text = restriction,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            // Excluded exercises
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Исключённые упражнения (${draft.excludedExercises.size})",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )

                    if (draft.excludedExercises.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            draft.excludedExercises.forEach { name ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.surfaceCard,
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = name,
                                            color = colors.textPrimary,
                                            fontSize = 11.sp,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Удалить",
                                            tint = colors.textSecondary,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable {
                                                    draft = draft.copy(
                                                        excludedExercises = draft.excludedExercises - name,
                                                    )
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = newExcluded,
                            onValueChange = { newExcluded = it },
                            placeholder = {
                                Text(
                                    text = "Название упражнения",
                                    color = colors.textMuted,
                                    fontSize = 12.sp,
                                )
                            },
                            singleLine = true,
                            colors = fieldColors(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            onClick = {
                                val trimmed = newExcluded.trim()
                                if (trimmed.isNotEmpty() && trimmed !in draft.excludedExercises) {
                                    draft = draft.copy(excludedExercises = draft.excludedExercises + trimmed)
                                }
                                newExcluded = ""
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.mintPrimary,
                        ) {
                            Box(
                                modifier = Modifier.size(46.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Добавить",
                                    tint = colors.canvasBg,
                                )
                            }
                        }
                    }
                }
            }

            FormPrimaryMintButton(onClick = { onSave(draft) }) {
                Text(
                    text = "Сохранить параметры",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = "Мой инвентарь",
                subtitle = "Используется генератором программ",
                icon = Icons.Rounded.FitnessCenter,
                onDismiss = onDismiss,
            )

            // Quick Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionLabel("Быстрые пресеты")
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickPresets.chunked(2).forEach { rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowPresets.forEach { preset ->
                                SelectableChip(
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

            // Equipment checklist
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val selectedCount = draftList.count { it.selected }
                SectionLabel("Доступное оборудование ($selectedCount выбрано)")

                draftList.forEachIndexed { index, item ->
                    val isSelected = item.selected
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) colors.inspectorCompletedBorder else colors.borderElevated,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentPreset = EquipmentPreset.CUSTOM
                                        draftList = draftList.toMutableList().also { list ->
                                            list[index] = item.copy(selected = !isSelected, owned = !isSelected)
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                    Text(
                                        text = item.name,
                                        color = colors.textPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = item.categoryName,
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                    )
                                }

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
                            }

                            // Adjustable Dumbbells sub-parameters
                            AnimatedVisibility(visible = isSelected && item.id == EquipmentCategory.DUMBBELLS_ADJUSTABLE) {
                                Column {
                                    Spacer(modifier = Modifier.height(10.dp))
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

                            // Barbell max weight
                            AnimatedVisibility(visible = isSelected && item.id == EquipmentCategory.BARBELL) {
                                Column {
                                    Spacer(modifier = Modifier.height(10.dp))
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
                        }
                    }
                }
            }

            FormPrimaryMintButton(onClick = { onSave(draftList) }) {
                Text(
                    text = "Сохранить инвентарь",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    searchQuery: String,
    storageHealth: StorageHealthSummary,
    onSearchChange: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkPostPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    var hasPostPermission by remember { mutableStateOf(checkPostPermission()) }
    var osNotificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var showCustomTimeDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPostPermission = checkPostPermission()
                osNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPostPermission = granted
        osNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = "Настройки",
                subtitle = "FORM Core · Native Android",
                icon = Icons.Rounded.Tune,
                onDismiss = onDismiss,
            )

            // Search bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = "Поиск в настройках...",
                        color = colors.textMuted,
                        fontSize = 13.sp,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                },
                singleLine = true,
                shape = CircleShape,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )

            // 1. Appearance
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "интерфейс", "оформление", "тема", "шрифт", "акцентный цвет", "движение",
                )
            ) {
                SectionLabel("Интерфейс и оформление")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingChipSelectorRow(
                            icon = Icons.Rounded.Palette,
                            title = "Тема интерфейса",
                            subtitle = "Тёмная, светлая или системная",
                            options = listOf(
                                ThemeMode.DARK to "Тёмная",
                                ThemeMode.LIGHT to "Светлая",
                                ThemeMode.SYSTEM to "Системная",
                            ),
                            selected = settings.theme,
                            onSelect = { nextTheme ->
                                onUpdateSettings { it.copy(theme = nextTheme) }
                            },
                        )

                        HorizontalDivider(color = colors.borderSubtle)

                        SettingChipSelectorRow(
                            icon = Icons.Rounded.TextFields,
                            title = "Размер шрифта",
                            subtitle = "Масштабирование текста",
                            options = listOf(
                                TextSizeMode.COMPACT to "Комп.",
                                TextSizeMode.NORMAL to "Станд.",
                                TextSizeMode.LARGE to "Крупн.",
                            ),
                            selected = settings.textSize,
                            onSelect = { nextSize ->
                                onUpdateSettings { it.copy(textSize = nextSize) }
                            },
                        )

                        HorizontalDivider(color = colors.borderSubtle)

                        SettingChipSelectorRow(
                            icon = Icons.Rounded.Palette,
                            title = "Акцентный цвет",
                            subtitle = "Основной цвет элементов",
                            options = listOf(
                                AccentColorMode.EMERALD to "Изумруд",
                                AccentColorMode.MINT to "Мята",
                                AccentColorMode.AMBER to "Янтарь",
                            ),
                            selected = settings.accentColor,
                            onSelect = { nextAccent ->
                                onUpdateSettings { it.copy(accentColor = nextAccent) }
                            },
                        )

                        HorizontalDivider(color = colors.borderSubtle)

                        SettingSwitchRow(
                            icon = Icons.Rounded.DarkMode,
                            title = "Уменьшение движения",
                            subtitle = "Упростить анимации переходов",
                            checked = settings.reducedMotion,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(reducedMotion = checked) }
                            },
                        )
                    }
                }
            }

            // 2. Workout settings
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "тренировки", "параметры", "вес", "отдых", "таймер", "подход", "вибрация",
                )
            ) {
                SectionLabel("Параметры тренировок")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SettingChipSelectorRow(
                            icon = Icons.Rounded.FitnessCenter,
                            title = "Единица веса",
                            subtitle = "Килограммы / Фунты",
                            options = listOf(
                                WeightUnit.KG to "Кг",
                                WeightUnit.LBS to "Lbs",
                            ),
                            selected = settings.weightUnit,
                            onSelect = { nextUnit ->
                                onUpdateSettings { it.copy(weightUnit = nextUnit) }
                            },
                        )

                        HorizontalDivider(color = colors.borderSubtle)

                        SettingChipSelectorRow(
                            icon = Icons.Rounded.Timer,
                            title = "Отдых по умолчанию",
                            subtitle = "Таймер между подходами",
                            options = listOf(
                                45 to "45с",
                                60 to "60с",
                                90 to "90с",
                                120 to "120с",
                            ),
                            selected = settings.defaultRestSeconds,
                            onSelect = { sec ->
                                onUpdateSettings { it.copy(defaultRestSeconds = sec) }
                            },
                        )

                        HorizontalDivider(color = colors.borderSubtle)

                        SettingSwitchRow(
                            icon = Icons.Rounded.CheckCircle,
                            title = "Автопереход к подходу",
                            subtitle = "Фокус на следующем подходе",
                            checked = settings.autoAdvanceSet,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(autoAdvanceSet = checked) }
                            },
                        )

                        HorizontalDivider(color = colors.borderSubtle)

                        SettingSwitchRow(
                            icon = Icons.Rounded.Vibration,
                            title = "Вибрация таймера",
                            subtitle = "Тактильный сигнал окончания отдыха",
                            checked = settings.vibrateOnTimerEnd,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(vibrateOnTimerEnd = checked) }
                            },
                        )
                    }
                }
            }

            // 3. Notifications
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "уведомления", "напоминания", "время", "силовые", "спорт", "расписание",
                )
            ) {
                SectionLabel("Уведомления")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SettingSwitchRow(
                            icon = Icons.Rounded.Notifications,
                            title = "Напоминания о тренировках",
                            subtitle = "Локальные напоминания по расписанию",
                            checked = settings.notificationsEnabled,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(notificationsEnabled = checked) }
                                if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPostPermission) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                        )

                        if (settings.notificationsEnabled && (!hasPostPermission || !osNotificationsEnabled)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.warning.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = colors.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = if (!hasPostPermission) {
                                            "Разрешите отправку уведомлений для получения напоминаний."
                                        } else {
                                            "Уведомления для приложения отключены в системных настройках."
                                        },
                                        color = colors.textPrimary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(
                                        onClick = {
                                            if (!hasPostPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            } else {
                                                runCatching {
                                                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    }
                                                    context.startActivity(intent)
                                                }
                                            }
                                        },
                                    ) {
                                        Text(
                                            text = if (!hasPostPermission) "Разрешить" else "Настройки",
                                            color = colors.mintPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(visible = settings.notificationsEnabled) {
                            val presetTimes = listOf("09:00", "13:00", "18:00", "20:00")
                            val isCustomTime = settings.reminderTime !in presetTimes
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = colors.borderSubtle)
                                SettingSwitchRow(
                                    icon = Icons.Rounded.FitnessCenter,
                                    title = "Силовые тренировки",
                                    subtitle = "Напоминать о силовых сессиях из расписания",
                                    checked = settings.workoutReminders,
                                    onCheckedChange = { checked ->
                                        onUpdateSettings { it.copy(workoutReminders = checked) }
                                    },
                                )
                                HorizontalDivider(color = colors.borderSubtle)
                                SettingSwitchRow(
                                    icon = Icons.Rounded.DirectionsRun,
                                    title = "Спорт и расписание",
                                    subtitle = "Напоминать о кардио и спортивных занятиях",
                                    checked = settings.scheduledActivityReminders,
                                    onCheckedChange = { checked ->
                                        onUpdateSettings { it.copy(scheduledActivityReminders = checked) }
                                    },
                                )
                                HorizontalDivider(color = colors.borderSubtle)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Время напоминания",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = settings.reminderTime,
                                        color = colors.mintPrimary,
                                        style = TabularMetricStyle.copy(
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    presetTimes.forEach { time ->
                                        SelectableChip(
                                            label = time,
                                            selected = settings.reminderTime == time,
                                            onClick = {
                                                onUpdateSettings { it.copy(reminderTime = time) }
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                SelectableChip(
                                    label = if (isCustomTime) {
                                        "Своё время (${settings.reminderTime})"
                                    } else {
                                        "Выбрать другое время..."
                                    },
                                    selected = isCustomTime,
                                    onClick = { showCustomTimeDialog = true },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            if (showCustomTimeDialog) {
                val parsed = remember(settings.reminderTime) {
                    ReminderScheduleCalculator.parseReminderTime(settings.reminderTime)
                }
                var hour by remember(settings.reminderTime) { mutableIntStateOf(parsed.hour) }
                var minute by remember(settings.reminderTime) { mutableIntStateOf(parsed.minute) }

                AlertDialog(
                    onDismissRequest = { showCustomTimeDialog = false },
                    containerColor = colors.surfaceCard,
                    titleContentColor = colors.textPrimary,
                    textContentColor = colors.textSecondary,
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                            )
                            Text(
                                text = "Время напоминания",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    text = {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = ReminderScheduleCalculator.formatReminderTime(hour, minute),
                                color = colors.mintPrimary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                ),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                // Hour stepper
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("Часы", fontSize = 11.sp, color = colors.textSecondary)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SelectableChip(
                                            label = "−",
                                            selected = false,
                                            onClick = { hour = (hour + 23) % 24 },
                                            modifier = Modifier.weight(1f),
                                        )
                                        SelectableChip(
                                            label = "+",
                                            selected = false,
                                            onClick = { hour = (hour + 1) % 24 },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                                // Minute stepper (5-min steps + 1-min fine adjust)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text("Минуты", fontSize = 11.sp, color = colors.textSecondary)
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        SelectableChip(
                                            label = "−5",
                                            selected = false,
                                            onClick = { minute = (minute + 55) % 60 },
                                            modifier = Modifier.weight(1f),
                                        )
                                        SelectableChip(
                                            label = "+5",
                                            selected = false,
                                            onClick = { minute = (minute + 5) % 60 },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SelectableChip(
                                    label = "−1 мин",
                                    selected = false,
                                    onClick = { minute = (minute + 59) % 60 },
                                    modifier = Modifier.weight(1f),
                                )
                                SelectableChip(
                                    label = "+1 мин",
                                    selected = false,
                                    onClick = { minute = (minute + 1) % 60 },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val formatted = ReminderScheduleCalculator.formatReminderTime(hour, minute)
                                onUpdateSettings { it.copy(reminderTime = formatted) }
                                showCustomTimeDialog = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                        ) {
                            Text("Применить", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { showCustomTimeDialog = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                        ) {
                            Text("Отмена")
                        }
                    },
                )
            }

            // 4. Data Diagnostics & Full Reset
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "данные", "безопасность", "сброс", "диагностика", "хранилище", "память",
                )
            ) {
                SectionLabel("Управление данными и диагностика")
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = "Локальное хранилище Room (v${storageHealth.schemaVersion})",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Данные хранятся локально на вашем устройстве",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                HealthStatCol("Тренировок", storageHealth.workoutSessionsCount, Modifier.weight(1f))
                                HealthStatCol("Программ", storageHealth.programsCount, Modifier.weight(1f))
                                HealthStatCol("Спорт", storageHealth.sportSessionsCount, Modifier.weight(1f))
                                HealthStatCol("Замеров", storageHealth.bodyMeasurementsCount, Modifier.weight(1f))
                            }
                        }

                        Surface(
                            onClick = onRequestReset,
                            shape = RoundedCornerShape(12.dp),
                            color = colors.inspectorSkippedBg,
                            border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = colors.inspectorSkippedText,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Сбросить все данные",
                                    color = colors.inspectorSkippedText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileExerciseProgressSheet(
    liftSummary: ProfileLiftProgressionSummary,
    metric: ExerciseProgressMetric,
    selectedPointIndex: Int?,
    kpiStats: ExerciseProgressKpiStats?,
    weightUnit: WeightUnit,
    onSelectMetric: (ExerciseProgressMetric) -> Unit,
    onSelectPoint: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val points = liftSummary.points
    val activePoint = selectedPointIndex?.let { points.getOrNull(it) } ?: points.lastOrNull()
    val unitLabel = when (metric) {
        ExerciseProgressMetric.REPS -> "повт"
        ExerciseProgressMetric.WEIGHT,
        ExerciseProgressMetric.ESTIMATED_1RM,
        ExerciseProgressMetric.VOLUME -> ProfileEngine.weightUnitLabelRu(weightUnit)
    }

    val availableMetrics = if (liftSummary.useRepsChart) {
        listOf(ExerciseProgressMetric.REPS, ExerciseProgressMetric.VOLUME)
    } else {
        listOf(ExerciseProgressMetric.WEIGHT, ExerciseProgressMetric.REPS, ExerciseProgressMetric.VOLUME)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SheetHeader(
                title = liftSummary.lift.exerciseNameRu,
                subtitle = "Прогресс по завершённым тренировкам",
                icon = Icons.Rounded.ShowChart,
                onDismiss = onDismiss,
            )

            // Metric tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                availableMetrics.forEach { m ->
                    val label = when (m) {
                        ExerciseProgressMetric.WEIGHT -> "Макс. вес"
                        ExerciseProgressMetric.REPS -> "Повторения"
                        ExerciseProgressMetric.VOLUME -> "Объём"
                        ExerciseProgressMetric.ESTIMATED_1RM -> "1ПМ"
                    }
                    SelectableChip(
                        label = label,
                        selected = metric == m,
                        onClick = { onSelectMetric(m) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // KPI Strip
            if (kpiStats != null) {
                fun formatKpiVal(raw: Double): String = when (metric) {
                    ExerciseProgressMetric.REPS -> raw.roundToInt().toString()
                    else -> ProfileEngine.formatWeight(raw, weightUnit)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProgressKpiMiniCard(
                        title = "Рекорд (PR)",
                        value = "${formatKpiVal(kpiStats.bestValue)} $unitLabel",
                        icon = Icons.Rounded.EmojiEvents,
                        tint = colors.warning,
                        modifier = Modifier.weight(1f),
                    )
                    ProgressKpiMiniCard(
                        title = "Последний",
                        value = "${formatKpiVal(kpiStats.lastValue)} $unitLabel",
                        icon = Icons.Rounded.ShowChart,
                        tint = colors.mintPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    val deltaVal = kpiStats.delta
                    val deltaText = when {
                        deltaVal == null -> "База"
                        deltaVal > 0.0 -> "+${formatKpiVal(deltaVal)} $unitLabel"
                        deltaVal < 0.0 -> "${formatKpiVal(deltaVal)} $unitLabel"
                        else -> "0 $unitLabel"
                    }
                    val deltaTint = when {
                        deltaVal == null -> colors.textSecondary
                        deltaVal > 0.0 -> colors.mintPrimary
                        deltaVal < 0.0 -> colors.inspectorSkippedText
                        else -> colors.textSecondary
                    }
                    val deltaIcon = when {
                        deltaVal != null && deltaVal > 0.0 -> Icons.Rounded.ArrowUpward
                        deltaVal != null && deltaVal < 0.0 -> Icons.Rounded.ArrowDownward
                        else -> Icons.Rounded.Remove
                    }
                    ProgressKpiMiniCard(
                        title = "Динамика (Δ)",
                        value = deltaText,
                        icon = deltaIcon,
                        tint = deltaTint,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Interactive Chart
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${metric.labelRu} ($unitLabel)",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${points.size} тренировок",
                            color = colors.mintPrimary,
                            style = TabularMetricStyle.copy(fontSize = 11.sp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        points.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = colors.textMuted,
                                )
                                Text(
                                    text = "Учитываются только завершённые тренировки",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        points.size == 1 -> {
                            val pt = points.first()
                            val singleVal = extractPointValue(pt, metric, weightUnit)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Первый результат: ${formatPointNumber(singleVal)} $unitLabel",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${pt.fullDate} · ${pt.sessionName}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        else -> {
                            ProfileInteractiveLineChart(
                                points = points,
                                metric = metric,
                                weightUnit = weightUnit,
                                selectedIndex = selectedPointIndex,
                                onSelectIndex = onSelectPoint,
                            )
                        }
                    }
                }
            }

            // Selected Session Set Breakdown
            if (activePoint != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Выбранная тренировка",
                                    color = colors.mintPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = activePoint.sessionName,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = activePoint.fullDate,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                text = "${formatPointNumber(extractPointValue(activePoint, metric, weightUnit))} $unitLabel",
                                color = colors.mintPrimary,
                                style = TabularMetricStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                            )
                        }

                        HorizontalDivider(color = colors.borderSubtle)

                        Text(
                            text = "Выполненные сеты (${activePoint.setsCount})",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            activePoint.setsDetails.forEach { st ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.surfaceCard,
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "#${st.setNumber}",
                                            color = colors.mintPrimary,
                                            style = TabularMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = if (st.weightKg > 0.0) {
                                                "${ProfileEngine.formatWeight(st.weightKg, weightUnit)} ${ProfileEngine.weightUnitLabelRu(weightUnit)} × ${st.reps}"
                                            } else {
                                                "${st.reps} повт"
                                            },
                                            color = colors.textPrimary,
                                            style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.borderSubtle)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Всего повторений: ${activePoint.totalReps}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = "Тоннаж: ${ProfileEngine.formatWeight(activePoint.volumeKg.toDouble(), weightUnit)} ${ProfileEngine.weightUnitLabelRu(weightUnit)}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(
                title = "Замеры тела",
                subtitle = "Дата: $todayIso",
                icon = Icons.Rounded.MonitorWeight,
                onDismiss = onDismiss,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetTextField(
                    label = "Вес (кг)",
                    value = weightText,
                    onValueChange = { weightText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                SheetTextField(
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
                SheetTextField(
                    label = "Грудь (см)",
                    value = chestText,
                    onValueChange = { chestText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                SheetTextField(
                    label = "Рука (см)",
                    value = armText,
                    onValueChange = { armText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
                SheetTextField(
                    label = "Бедро (см)",
                    value = thighText,
                    onValueChange = { thighText = it.replace(',', '.').filter { ch -> ch.isDigit() || ch == '.' } },
                    placeholder = "—",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f),
                )
            }

            SheetTextField(
                label = "Заметка",
                value = notesText,
                onValueChange = { notesText = it },
                placeholder = "Например, утром натощак",
            )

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

            if (measurements.isNotEmpty()) {
                SectionLabel("История замеров")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    measurements.take(8).forEach { m ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderElevated),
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
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeader(
                title = "Чек-ин самочувствия",
                subtitle = "Учитывается AdaptiveLoadEngine и SafetyGuard",
                icon = Icons.Rounded.Bedtime,
                onDismiss = onDismiss,
            )

            SheetTextField(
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

            SheetTextField(
                label = "Комментарий",
                value = notesText,
                onValueChange = { notesText = it },
                placeholder = "Ощущения до или после нагрузки",
            )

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

            if (checkins.isNotEmpty()) {
                SectionLabel("Последние отметки")
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    checkins.take(6).forEach { c ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderElevated),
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
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RatingScaleRow(
    label: String,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionLabel(label)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (1..5).forEach { value ->
                SelectableChip(
                    label = "$value",
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ProfileInteractiveLineChart(
    points: List<ExerciseProgressPoint>,
    metric: ExerciseProgressMetric,
    weightUnit: WeightUnit,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    val values = points.map { extractPointValue(it, metric, weightUnit) }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 0.0
    val margin = if (rawMax == rawMin) {
        if (rawMax == 0.0) 10.0 else rawMax * 0.2
    } else {
        (rawMax - rawMin) * 0.15
    }
    val minY = max(0.0, floor(rawMin - margin))
    val maxY = ceil(rawMax + margin)
    val rangeY = (maxY - minY).takeIf { it > 0.0 } ?: 1.0
    val midY = (minY + rangeY * 0.5).roundToInt()
    val xStep = if (points.size <= 5) 1 else ceil(points.size / 5.0).toInt()
    val xTickIndices = points.indices.filter { it % xStep == 0 || it == points.lastIndex }

    val mintColor = colors.mintPrimary
    val surfaceBg = colors.surfaceCard
    val gridColor = colors.borderSubtle

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(maxY.roundToInt().toString(), color = colors.textSecondary, fontSize = 10.sp, style = TabularMetricStyle)
                Text(midY.toString(), color = colors.textSecondary, fontSize = 10.sp, style = TabularMetricStyle)
                Text(minY.roundToInt().toString(), color = colors.textSecondary, fontSize = 10.sp, style = TabularMetricStyle)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val padX = 12.dp.toPx()
                            val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                            var nearestIdx = 0
                            var nearestDist = Float.MAX_VALUE
                            for (i in points.indices) {
                                val px = padX + (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * plotW
                                val dist = abs(offset.x - px)
                                if (dist < nearestDist) {
                                    nearestDist = dist
                                    nearestIdx = i
                                }
                            }
                            onSelectIndex(nearestIdx)
                        }
                    },
            ) {
                val padX = 12.dp.toPx()
                val padY = 12.dp.toPx()
                val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                val plotH = (size.height - padY * 2f).coerceAtLeast(1f)
                val baselineY = padY + plotH

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(padY, padY + plotH * 0.5f, baselineY).forEach { yPos ->
                    drawLine(
                        color = gridColor,
                        start = Offset(padX, yPos),
                        end = Offset(padX + plotW, yPos),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                val coords = values.mapIndexed { idx, v ->
                    val x = padX + (idx.toFloat() / (values.size - 1).coerceAtLeast(1)) * plotW
                    val yRatio = ((v - minY) / rangeY).toFloat().coerceIn(0f, 1f)
                    Offset(x, baselineY - yRatio * plotH)
                }

                if (coords.isNotEmpty()) {
                    val linePath = Path().apply {
                        moveTo(coords[0].x, coords[0].y)
                        for (i in 0 until coords.size - 1) {
                            val curr = coords[i]
                            val next = coords[i + 1]
                            val cpX = (curr.x + next.x) * 0.5f
                            cubicTo(cpX, curr.y, cpX, next.y, next.x, next.y)
                        }
                    }
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, baselineY)
                        lineTo(coords.first().x, baselineY)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(mintColor.copy(alpha = 0.28f), Color.Transparent),
                            startY = padY,
                            endY = baselineY,
                        ),
                    )
                    drawPath(
                        path = linePath,
                        color = mintColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val activeIdx = selectedIndex?.takeIf { it in coords.indices }
                    if (activeIdx != null) {
                        val pt = coords[activeIdx]
                        drawLine(
                            color = mintColor.copy(alpha = 0.55f),
                            start = Offset(pt.x, pt.y),
                            end = Offset(pt.x, baselineY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f),
                        )
                    }
                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == activeIdx
                        if (isSelected) {
                            drawCircle(color = mintColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = pt)
                        }
                        drawCircle(color = surfaceBg, radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(), center = pt)
                        drawCircle(
                            color = mintColor,
                            radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 2.dp.toPx()),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            xTickIndices.forEach { idx ->
                val isSelected = selectedIndex == idx
                Text(
                    text = points[idx].shortDate,
                    color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                )
            }
        }
    }
}

@Composable
private fun ProgressKpiMiniCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
                Text(
                    text = title,
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                color = colors.textPrimary,
                style = TabularMetricStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SheetHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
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
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Закрыть",
                tint = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = FormTheme.colors.textSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.4.sp,
    )
}

@Composable
private fun SelectableChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) colors.inspectorCompletedBg else colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) colors.mintPrimary else colors.borderElevated,
        ),
        modifier = modifier,
    ) {
        Text(
            text = label,
            color = if (selected) colors.mintPrimary else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
        )
    }
}

@Composable
private fun <T> SettingChipSelectorRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    val colors = FormTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            options.forEach { (value, label) ->
                SelectableChip(
                    label = label,
                    selected = value == selected,
                    onClick = { onSelect(value) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f).padding(end = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(18.dp),
            )
            Column {
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.canvasBg,
                checkedTrackColor = colors.mintPrimary,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceCard,
                uncheckedBorderColor = colors.borderElevated,
            ),
        )
    }
}

@Composable
private fun HealthStatCol(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = count.toString(),
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
private fun SheetTextField(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(text = placeholder, color = colors.textMuted, fontSize = 13.sp)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(12.dp),
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun NumericCompactField(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 10.sp,
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' }) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = FormTheme.colors.textPrimary,
    unfocusedTextColor = FormTheme.colors.textPrimary,
    focusedContainerColor = FormTheme.colors.surfaceElevated,
    unfocusedContainerColor = FormTheme.colors.surfaceElevated,
    focusedBorderColor = FormTheme.colors.mintPrimary,
    unfocusedBorderColor = FormTheme.colors.borderElevated,
    cursorColor = FormTheme.colors.mintPrimary,
)

private fun extractPointValue(
    point: ExerciseProgressPoint,
    metric: ExerciseProgressMetric,
    unit: WeightUnit,
): Double = when (metric) {
    ExerciseProgressMetric.WEIGHT -> ProfileEngine.convertWeightForDisplay(point.maxWeightKg, unit)
    ExerciseProgressMetric.ESTIMATED_1RM ->
        ProfileEngine.convertWeightForDisplay(point.estimated1RMKg ?: point.maxWeightKg, unit)
    ExerciseProgressMetric.REPS -> point.maxReps.toDouble()
    ExerciseProgressMetric.VOLUME -> ProfileEngine.convertWeightForDisplay(point.volumeKg.toDouble(), unit)
}

private fun formatPointNumber(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
