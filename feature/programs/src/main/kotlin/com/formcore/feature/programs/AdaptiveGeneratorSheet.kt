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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.formcore.core.designsystem.FormSwitchRow
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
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

@OptIn(ExperimentalLayoutApi::class)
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

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Генератор программ",
        subtitle = "Учитывает инвентарь, опыт, историю тренировок и Safety Guard",
        leadingIcon = Icons.Rounded.Bolt,
        size = FormCardSheetSize.LARGE,
        footer = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                errorMessage?.let { err ->
                    Surface(
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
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
            // Context badge (equipment, experience, workout history)
            Surface(
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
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
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Инвентарь: $selectedEquipmentCount поз. • История: $completedHistoryCount трен.",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (experienceMonths != null) {
                                "Опыт: ${draft.experience} ($experienceMonths мес.) — стартовые веса рассчитаются автоматически"
                            } else {
                                "Опыт: ${draft.experience} — веса и повторы адаптированы по каталогу и истории"
                            },
                            color = colors.textSecondary,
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
            FormSection(title = "Тип программы") {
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
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }

            // Experience & Location
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FormSection(
                    title = "Опыт",
                    modifier = Modifier.weight(1f),
                ) {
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

                FormSection(
                    title = "Место",
                    modifier = Modifier.weight(1f),
                ) {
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
                FormSection(
                    title = "Дней в неделю",
                    modifier = Modifier.weight(1f),
                ) {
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
                FormSection(
                    title = "Длительность",
                    modifier = Modifier.weight(1f),
                ) {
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
            FormSection(title = "Предпочтительные дни расписания") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GEN_WEEKDAYS.forEachIndexed { idx, label ->
                        val active = idx in draft.preferredWeekdays
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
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
                            shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                            color = if (active) colors.mintPrimary else colors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (active) colors.mintPrimary else colors.borderSubtle,
                            ),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) colors.canvasBg else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Periodization & Progression setup
            FormSection(title = "Периодизация нагрузки") {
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

            FormSection(title = "Стратегия прогрессии весов") {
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
            FormSection(title = "Акцент на мышцы (необязательно)") {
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
            FormSection(title = "Ограничения и Safety Guard") {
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

            FormSwitchRow(
                title = "Синхронизировать дни в расписание Обзора",
                checked = draft.syncToSchedule,
                onCheckedChange = { checked -> onUpdateDraft { it.copy(syncToSchedule = checked) } },
            )
        }
    }
}
