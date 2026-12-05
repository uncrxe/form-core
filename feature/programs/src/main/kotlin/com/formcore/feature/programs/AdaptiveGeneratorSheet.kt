package com.formcore.feature.programs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.CircularProgressIndicator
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
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgressionStrategy

private val GEN_WEEKDAYS = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
private val GEN_MUSCLES = listOf(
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AdaptiveGeneratorSheet(
    draft: ProgramGeneratorDraft,
    selectedEquipmentCount: Int,
    experienceMonths: Int?,
    completedHistoryCount: Int,
    isGenerating: Boolean,
    errorMessage: String?,
    onUpdateDraft: ((ProgramGeneratorDraft) -> ProgramGeneratorDraft) -> Unit,
    onGenerate: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                        text = "Генератор программ",
                        color = colors.emeraldTextPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Учитывает инвентарь, опыт, историю тренировок и Safety Guard",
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

            // Context badge (equipment, experience, workout history)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.emeraldInset,
                border = BorderStroke(1.dp, colors.emeraldBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = colors.emeraldAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Инвентарь: $selectedEquipmentCount поз. • История: $completedHistoryCount трен.",
                            color = colors.emeraldTextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (experienceMonths != null) {
                                "Опыт: ${draft.experience} ($experienceMonths мес.) — стартовые веса рассчитаются автоматически"
                            } else {
                                "Опыт: ${draft.experience} — веса и повторы адаптированы по каталогу и истории"
                            },
                            color = colors.emeraldSubCaption,
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            BuilderInputField(
                value = draft.customName,
                onValueChange = { next -> onUpdateDraft { it.copy(customName = next) } },
                label = "Название программы (необязательно)",
                placeholder = "Автоматическое по типу и сплиту",
            )

            // Program Type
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
                        BuilderChoiceChip(
                            label = pType.labelRu,
                            selected = draft.programType == pType,
                            onClick = { onUpdateDraft { it.copy(programType = pType) } },
                        )
                    }
                }
                Text(
                    text = draft.programType.shortSummaryRu,
                    color = colors.emeraldSubCaption,
                    fontSize = 11.sp,
                )
            }

            // Experience & Location
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Опыт",
                        color = colors.emeraldTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("Новичок", "Средний", "Продвинутый").forEach { lvl ->
                            BuilderChoiceChip(
                                label = lvl,
                                selected = draft.experience == lvl,
                                onClick = { onUpdateDraft { it.copy(experience = lvl) } },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Место",
                        color = colors.emeraldTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf("В зале", "Дома", "Улица").forEach { loc ->
                            BuilderChoiceChip(
                                label = loc,
                                selected = draft.location == loc,
                                onClick = { onUpdateDraft { it.copy(location = loc) } },
                            )
                        }
                    }
                }
            }

            // Days & Duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Дней в неделю",
                        color = colors.emeraldTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (2..5).forEach { cnt ->
                            BuilderChoiceChip(
                                label = "$cnt",
                                selected = draft.daysPerWeek == cnt,
                                onClick = { onUpdateDraft { it.copy(daysPerWeek = cnt) } },
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Длительность",
                        color = colors.emeraldTextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(40, 60, 75).forEach { mins ->
                            BuilderChoiceChip(
                                label = "${mins}м",
                                selected = draft.durationMinutes == mins,
                                onClick = { onUpdateDraft { it.copy(durationMinutes = mins) } },
                            )
                        }
                    }
                }
            }

            // Preferred weekdays
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Предпочтительные дни расписания",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GEN_WEEKDAYS.forEachIndexed { idx, label ->
                        val active = idx in draft.preferredWeekdays
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onUpdateDraft { cur ->
                                        val nextDays = if (idx in cur.preferredWeekdays) {
                                            cur.preferredWeekdays.filterNot { it == idx }
                                        } else {
                                            (cur.preferredWeekdays + idx).distinct().sorted()
                                        }
                                        cur.copy(preferredWeekdays = nextDays)
                                    }
                                },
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

            // Periodization & Progression setup
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Периодизация нагрузки",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PeriodizationType.entries.forEach { per ->
                        BuilderChoiceChip(
                            label = per.labelRu,
                            selected = draft.periodizationType == per,
                            onClick = { onUpdateDraft { it.copy(periodizationType = per) } },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(4, 6, 8, 12).forEach { w ->
                        BuilderChoiceChip(
                            label = "$w нед.",
                            selected = draft.cycleWeeks == w,
                            onClick = { onUpdateDraft { it.copy(cycleWeeks = w) } },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Стратегия прогрессии весов",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ProgressionStrategy.entries.forEach { strat ->
                        BuilderChoiceChip(
                            label = strat.labelRu,
                            selected = draft.progressionStrategy == strat,
                            onClick = { onUpdateDraft { it.copy(progressionStrategy = strat) } },
                        )
                    }
                }
            }

            // Focus muscles
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Акцент на мышцы (необязательно)",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GEN_MUSCLES.forEach { muscle ->
                        val selected = muscle in draft.preferredMuscles
                        BuilderChoiceChip(
                            label = MuscleNormalizer.displayNameRu(muscle),
                            selected = selected,
                            onClick = {
                                onUpdateDraft { cur ->
                                    val updated = if (selected) {
                                        cur.preferredMuscles - muscle
                                    } else {
                                        (cur.preferredMuscles + muscle).take(4)
                                    }
                                    cur.copy(preferredMuscles = updated)
                                }
                            },
                        )
                    }
                }
            }

            // Health restrictions
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Ограничения и Safety Guard",
                    color = colors.emeraldTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HealthRestrictionPresets.ALL.forEach { preset ->
                        val selected = preset in draft.healthRestrictions
                        BuilderChoiceChip(
                            label = preset,
                            selected = selected,
                            onClick = {
                                onUpdateDraft { cur ->
                                    val updated = if (selected) {
                                        cur.healthRestrictions - preset
                                    } else {
                                        cur.healthRestrictions + preset
                                    }
                                    cur.copy(healthRestrictions = updated)
                                }
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onUpdateDraft { it.copy(syncToSchedule = !it.syncToSchedule) } }
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Синхронизировать дни в расписание Обзора",
                    color = colors.emeraldTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                )
                Switch(
                    checked = draft.syncToSchedule,
                    onCheckedChange = { checked -> onUpdateDraft { it.copy(syncToSchedule = checked) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.canvasBg,
                        checkedTrackColor = colors.mintPrimary,
                        uncheckedThumbColor = colors.emeraldTextSecondary,
                        uncheckedTrackColor = colors.emeraldInset,
                        uncheckedBorderColor = colors.emeraldBorder,
                    ),
                )
            }

            errorMessage?.let { err ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.inspectorSkippedBg,
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = err,
                        color = colors.danger,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    )
                }
            }

            FormPrimaryMintButton(
                onClick = onGenerate,
                enabled = !isGenerating,
            ) {
                if (isGenerating) {
                    CircularProgressIndicator(
                        color = colors.canvasBg,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Подбираем сплит и веса...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Сгенерировать программу", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
