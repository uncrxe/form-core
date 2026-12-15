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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingLocation
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile

private val GENERATOR_FOCUS_MUSCLES: List<MuscleGroup> = listOf(
    MuscleGroup.CHEST,
    MuscleGroup.LATS,
    MuscleGroup.SHOULDERS,
    MuscleGroup.BICEPS,
    MuscleGroup.TRICEPS,
    MuscleGroup.QUADS,
    MuscleGroup.HAMSTRINGS,
    MuscleGroup.GLUTES,
    MuscleGroup.CALVES,
    MuscleGroup.ABS,
    MuscleGroup.LOWERBACK,
    MuscleGroup.TRAPS,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgramGeneratorSheet(
    userParameters: UserFitnessParameters,
    profile: UserProfile?,
    selectedEquipmentCount: Int,
    isGenerating: Boolean,
    errorMessage: String?,
    onOpenEquipment: () -> Unit,
    onGenerate: (params: GeneratorParams, syncToSchedule: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors

    var goal by remember(userParameters.goal) {
        mutableStateOf(
            if (userParameters.goal.isBlank()) "Развитие мышц"
            else OnboardingEngine.displayGoalRu(userParameters.goal),
        )
    }
    var level by remember(userParameters.level) {
        mutableStateOf(
            if (userParameters.level.isBlank()) OnboardingEngine.displayExperienceRu(TrainingExperience.INTERMEDIATE)
            else OnboardingEngine.displayExperienceRu(userParameters.level),
        )
    }
    var location by remember(userParameters.location) {
        mutableStateOf(
            if (userParameters.location.isBlank()) OnboardingEngine.displayLocationRu(TrainingLocation.GYM)
            else OnboardingEngine.displayLocationRu(userParameters.location),
        )
    }
    var daysPerWeek by remember(userParameters.daysPerWeek) {
        mutableIntStateOf(userParameters.daysPerWeek.takeIf { it in 2..6 } ?: 3)
    }
    var duration by remember(userParameters.durationMinutes) {
        mutableIntStateOf(userParameters.durationMinutes.takeIf { it > 0 } ?: 60)
    }
    var preferredDays by remember(userParameters.availableDays) {
        mutableStateOf(userParameters.availableDays)
    }
    var preferredMuscles by remember(userParameters.preferredMuscles) {
        mutableStateOf(userParameters.preferredMuscles)
    }
    var healthRestrictions by remember(userParameters.healthRestrictions) {
        mutableStateOf(userParameters.healthRestrictions)
    }
    var customRestrictionText by remember { mutableStateOf("") }
    var excludedExercises by remember(userParameters.excludedExercises) {
        mutableStateOf(userParameters.excludedExercises)
    }
    var excludedInput by remember { mutableStateOf("") }
    var syncToSchedule by remember { mutableStateOf(true) }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Алгоритмический генератор",
        subtitle = "Сборка программы под ваш инвентарь, опыт и Safety Guard",
        size = FormCardSheetSize.LARGE,
        leadingIcon = Icons.Rounded.Bolt,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!errorMessage.isNullOrBlank()) {
                    SafetyNoticeCard(
                        vetoReasons = listOf(errorMessage),
                        advisories = emptyList(),
                    )
                }

                FormPrimaryMintButton(
                    onClick = {
                        if (isGenerating) return@FormPrimaryMintButton
                        onGenerate(
                            GeneratorParams(
                                goal = goal,
                                daysPerWeek = daysPerWeek,
                                duration = duration,
                                experience = level,
                                preferredDays = preferredDays,
                                location = location,
                                age = profile?.age?.takeIf { it > 0 },
                                excludedExercises = excludedExercises,
                                healthRestrictions = healthRestrictions,
                                preferredMuscles = preferredMuscles,
                                trainingExperienceMonths = userParameters.trainingExperienceMonths
                                    ?: profile?.trainingExperienceMonths,
                                priorSports = userParameters.priorSports.ifEmpty {
                                    profile?.priorSports ?: emptyList()
                                },
                            ),
                            syncToSchedule,
                        )
                    },
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            color = colors.canvasBg,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Подбор сплита...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = colors.canvasBg,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Сгенерировать программу",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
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
            // Equipment quick indicator
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .clickable(onClick = onOpenEquipment),
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Доступный инвентарь: $selectedEquipmentCount поз.",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "Настроить",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            FormSection(title = "Цель программы") {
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

            FormSection(title = "Место тренировок") {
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

            FormSection(title = "Частота (дней в неделю)") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(2, 3, 4, 5, 6).forEach { count ->
                        EmeraldSelectChip(
                            label = "$count дн",
                            selected = daysPerWeek == count,
                            onClick = { daysPerWeek = count },
                        )
                    }
                }
            }

            FormSection(title = "Длительность сессии") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(40, 55, 60, 75, 90).forEach { mins ->
                        EmeraldSelectChip(
                            label = "$mins мин",
                            selected = duration == mins,
                            onClick = { duration = mins },
                        )
                    }
                }
            }

            FormSection(title = "Предпочитаемые дни недели") {
                WeekdayNamesSelector(
                    selectedNames = preferredDays,
                    onToggleDayName = { day ->
                        preferredDays = if (preferredDays.any { it.equals(day, ignoreCase = true) }) {
                            preferredDays.filterNot { it.equals(day, ignoreCase = true) }
                        } else {
                            preferredDays + day
                        }
                    },
                )
            }

            FormSection(title = "Акцент на мышцы (необязательно)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GENERATOR_FOCUS_MUSCLES.forEach { muscle ->
                        val selected = muscle in preferredMuscles
                        EmeraldSelectChip(
                            label = MuscleNormalizer.displayNameRu(muscle.rawKey),
                            selected = selected,
                            onClick = {
                                preferredMuscles = if (selected) {
                                    preferredMuscles - muscle
                                } else {
                                    preferredMuscles + muscle
                                }
                            },
                        )
                    }
                }
            }

            FormSection(title = "Ограничения здоровья (Safety Guard)") {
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
                        value = customRestrictionText,
                        onValueChange = { customRestrictionText = it },
                        label = "Своё ограничение",
                        placeholder = "Например: боль в запястье",
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            val trimmed = customRestrictionText.trim()
                            if (trimmed.isNotEmpty() && trimmed !in healthRestrictions) {
                                healthRestrictions = healthRestrictions + trimmed
                                customRestrictionText = ""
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

            FormSection(title = "Исключить упражнения") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FormSheetTextField(
                        value = excludedInput,
                        onValueChange = { excludedInput = it },
                        label = "Название упражнения",
                        placeholder = "Например: Становая тяга",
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

            EmeraldSwitchRow(
                title = "Разместить в недельном расписании",
                subtitle = "Учтёт выбранные дни недели и не затронет другой спорт",
                checked = syncToSchedule,
                onCheckedChange = { syncToSchedule = it },
            )
        }
    }
}
