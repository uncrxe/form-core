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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.MuscleGroup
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var goal by remember(userParameters.goal) {
        mutableStateOf(userParameters.goal.ifBlank { "Развитие мышц" })
    }
    var level by remember(userParameters.level) {
        mutableStateOf(userParameters.level.ifBlank { "Средний" })
    }
    var location by remember(userParameters.location) {
        mutableStateOf(userParameters.location.ifBlank { "В зале" })
    }
    var daysPerWeek by remember(userParameters.daysPerWeek) {
        mutableIntStateOf(userParameters.daysPerWeek.takeIf { it in 2..5 } ?: 3)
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
                title = "Алгоритмический генератор",
                subtitle = "Сборка программы под ваш инвентарь, опыт и Safety Guard",
                onClose = onDismiss,
            )

            // Equipment quick indicator
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenEquipment),
                shape = RoundedCornerShape(14.dp),
                color = colors.emeraldInset,
                border = BorderStroke(1.dp, colors.emeraldBorder),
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
                            tint = colors.emeraldAccent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Доступный инвентарь: $selectedEquipmentCount поз.",
                            color = colors.emeraldTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = "Настроить",
                        color = colors.emeraldAccent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            EmeraldSectionLabel("Цель программы")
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

            EmeraldSectionLabel("Место тренировок")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WORKOUT_LOCATION_PRESETS.forEach { loc ->
                    EmeraldSelectChip(
                        label = loc,
                        selected = location.equals(loc, ignoreCase = true),
                        onClick = { location = loc },
                    )
                }
            }

            EmeraldSectionLabel("Частота (дней в неделю)")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(2, 3, 4, 5).forEach { count ->
                    EmeraldSelectChip(
                        label = "$count дн",
                        selected = daysPerWeek == count,
                        onClick = { daysPerWeek = count },
                    )
                }
            }

            EmeraldSectionLabel("Длительность сессии")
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

            EmeraldSectionLabel("Предпочитаемые дни недели")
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

            EmeraldSectionLabel("Акцент на мышцы (необязательно)")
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

            EmeraldSectionLabel("Ограничения здоровья (Safety Guard)")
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
                        tint = colors.emeraldAccent,
                    )
                }
            }

            EmeraldSectionLabel("Исключить упражнения")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EmeraldInputField(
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

            EmeraldSwitchRow(
                title = "Разместить в недельном расписании",
                subtitle = "Учтёт выбранные дни недели и не затронет другой спорт",
                checked = syncToSchedule,
                onCheckedChange = { syncToSchedule = it },
            )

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
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
