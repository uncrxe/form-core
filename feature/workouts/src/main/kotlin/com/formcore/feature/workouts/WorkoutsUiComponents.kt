package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormSwitchRow
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.pressScale

import com.formcore.core.domain.OnboardingEngine

internal val WORKOUT_GOALS_PRESETS: List<String> = listOf(
    "Сила",
    "Спортивные результаты",
    "Выносливость",
    "Общая физическая форма",
    "Развитие мышц",
)

internal val WORKOUT_LEVEL_PRESETS: List<String> = listOf(
    "Начинающий",
    "Продолжающий",
    "Опытный",
)

internal val WORKOUT_LOCATION_PRESETS: List<String> = listOf(
    "Зал",
    "Дом",
    "Улица",
    "Смешанный формат",
)

internal val WEEKDAY_SHORT_NAMES: List<String> = listOf(
    "Пн",
    "Вт",
    "Ср",
    "Чт",
    "Пт",
    "Сб",
    "Вс",
)

@Composable
internal fun EmeraldSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = colors.textSecondary,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        modifier = modifier,
    )
}

@Composable
internal fun EmeraldInputField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    FormSheetTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = label,
        placeholder = placeholder,
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardType = keyboardType,
        trailingIcon = trailingIcon,
    )
}

@Composable
internal fun EmeraldSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = FormTheme.colors.mintPrimary,
    inModalSheet: Boolean = true,
) {
    if (inModalSheet) {
        FormChoiceChip(
            label = label,
            selected = selected,
            onClick = onClick,
            modifier = modifier,
            accentColor = accentColor,
        )
    } else {
        val colors = FormTheme.colors
        val isWarningAccent = accentColor == colors.warning || accentColor == colors.danger
        val container = when {
            selected && isWarningAccent -> accentColor.copy(alpha = 0.14f)
            selected -> colors.inspectorCompletedBg
            else -> colors.surfaceCard
        }
        val border = if (selected) accentColor else colors.borderSubtle
        val textColor = if (selected) accentColor else colors.textSecondary

        Surface(
            modifier = modifier
                .defaultMinSize(minHeight = 36.dp)
                .pressScale(targetScale = 0.95f)
                .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(FormTokens.chipCornerRadius),
            color = container,
            border = BorderStroke(1.dp, border),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
internal fun WeekdayIndicesSelector(
    selectedIndices: List<Int>,
    onToggleDayIndex: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        WEEKDAY_SHORT_NAMES.forEachIndexed { idx, label ->
            val selected = idx in selectedIndices
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 38.dp)
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .background(if (selected) colors.mintPrimary else colors.surfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.mintPrimary else colors.borderSubtle,
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    )
                    .clickable { onToggleDayIndex(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.canvasBg else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
internal fun WeekdayNamesSelector(
    selectedNames: List<String>,
    onToggleDayName: (String) -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        WEEKDAY_SHORT_NAMES.forEach { dayName ->
            val selected = selectedNames.any { it.equals(dayName, ignoreCase = true) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 38.dp)
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .background(if (selected) colors.mintPrimary else colors.surfaceElevated)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.mintPrimary else colors.borderSubtle,
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    )
                    .clickable { onToggleDayName(dayName) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = dayName,
                    color = if (selected) colors.canvasBg else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GoalChipsSelector(
    selectedGoal: String,
    onSelectGoal: (String) -> Unit,
) {
    val resolvedSelected = OnboardingEngine.resolveTrainingGoal(selectedGoal)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WORKOUT_GOALS_PRESETS.forEach { goal ->
            val isMatch = selectedGoal.equals(goal, ignoreCase = true) ||
                (resolvedSelected != null && resolvedSelected == OnboardingEngine.resolveTrainingGoal(goal))
            EmeraldSelectChip(
                label = goal,
                selected = isMatch,
                onClick = { onSelectGoal(goal) },
            )
        }
    }
}

@Composable
internal fun EmeraldSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FormSwitchRow(
        title = title,
        subtitle = subtitle,
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
internal fun SafetyNoticeCard(
    vetoReasons: List<String>,
    advisories: List<String>,
    conservativeMode: Boolean = false,
) {
    val colors = FormTheme.colors
    if (vetoReasons.isEmpty() && advisories.isEmpty() && !conservativeMode) return

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (vetoReasons.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                color = colors.inspectorSkippedBg,
                border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.55f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Ограничение Safety Guard",
                            color = colors.danger,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    vetoReasons.distinct().forEach { reason ->
                        Text(
                            text = "• $reason",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
        }

        if (advisories.isNotEmpty() || conservativeMode) {
            Surface(
                shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                color = colors.warning.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.40f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = colors.warning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (conservativeMode) {
                                "Консервативный режим безопасности"
                            } else {
                                "Рекомендации перед стартом"
                            },
                            color = colors.warning,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    if (conservativeMode && advisories.isEmpty()) {
                        Text(
                            text = "• Активен щадящий режим подбора рабочих весов без отказов.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    advisories.distinct().forEach { adv ->
                        Text(
                            text = "• $adv",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatusBadgePill(
    label: String,
    accentColor: Color,
    backgroundColor: Color = FormTheme.colors.surfaceElevated,
) {
    val colors = FormTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
            .background(backgroundColor)
            .border(1.dp, colors.borderElevated, RoundedCornerShape(FormTokens.chipCornerRadius))
            .padding(horizontal = 9.dp, vertical = 3.dp),
    ) {
        Text(
            text = label,
            color = accentColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
