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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormTheme

internal val WORKOUT_GOALS_PRESETS: List<String> = listOf(
    "Сила",
    "Взрывная сила и мощность",
    "Развитие мышц",
    "Выносливость и рельеф",
    "Общая физическая подготовка",
)

internal val WORKOUT_LEVEL_PRESETS: List<String> = listOf(
    "Новичок",
    "Средний",
    "Продвинутый",
)

internal val WORKOUT_LOCATION_PRESETS: List<String> = listOf(
    "В зале",
    "Дома",
    "На улице",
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
internal fun EmeraldModalHeader(
    title: String,
    subtitle: String? = null,
    onClose: () -> Unit,
    leadingAction: (@Composable () -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (leadingAction != null) {
                leadingAction()
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    color = colors.emeraldTextPrimary,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.emeraldSubCaption,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        IconButton(onClick = onClose) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Закрыть",
                tint = colors.emeraldTextSecondary,
            )
        }
    }
}

@Composable
internal fun EmeraldSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Text(
        text = text.uppercase(),
        color = colors.emeraldSubCaption,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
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
    val colors = FormTheme.colors
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = {
            Text(
                text = label,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        placeholder = if (placeholder.isNotBlank()) {
            {
                Text(
                    text = placeholder,
                    color = colors.emeraldSubCaption,
                    fontSize = 13.sp,
                )
            }
        } else {
            null
        },
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.emeraldAccent,
            unfocusedBorderColor = colors.emeraldBorder,
            focusedContainerColor = colors.emeraldInset,
            unfocusedContainerColor = colors.emeraldInset,
            focusedTextColor = colors.emeraldTextPrimary,
            unfocusedTextColor = colors.emeraldTextPrimary,
            focusedLabelColor = colors.emeraldAccent,
            unfocusedLabelColor = colors.emeraldSubCaption,
            cursorColor = colors.emeraldAccent,
        ),
    )
}

@Composable
internal fun EmeraldSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = FormTheme.colors.emeraldAccent,
    inModalSheet: Boolean = true,
) {
    val colors = FormTheme.colors
    val container = when {
        selected -> accentColor.copy(alpha = 0.18f)
        inModalSheet -> colors.emeraldInset
        else -> colors.surfaceElevated
    }
    val border = when {
        selected -> accentColor
        inModalSheet -> colors.emeraldBorder
        else -> colors.borderElevated
    }
    val textColor = when {
        selected -> accentColor
        inModalSheet -> colors.emeraldTextSecondary
        else -> colors.textSecondary
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = container,
        border = BorderStroke(1.dp, border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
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
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.emeraldAccent.copy(alpha = 0.22f) else colors.emeraldInset)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.emeraldAccent else colors.emeraldBorder,
                        shape = RoundedCornerShape(11.dp),
                    )
                    .clickable { onToggleDayIndex(idx) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (selected) colors.emeraldAccent else colors.emeraldTextSecondary,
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
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.emeraldAccent.copy(alpha = 0.22f) else colors.emeraldInset)
                    .border(
                        width = 1.dp,
                        color = if (selected) colors.emeraldAccent else colors.emeraldBorder,
                        shape = RoundedCornerShape(11.dp),
                    )
                    .clickable { onToggleDayName(dayName) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = dayName,
                    color = if (selected) colors.emeraldAccent else colors.emeraldTextSecondary,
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
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        WORKOUT_GOALS_PRESETS.forEach { goal ->
            EmeraldSelectChip(
                label = goal,
                selected = selectedGoal.equals(goal, ignoreCase = true),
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
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(14.dp),
        color = colors.emeraldInset,
        border = BorderStroke(1.dp, if (checked) colors.emeraldAccent.copy(alpha = 0.55f) else colors.emeraldBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    color = colors.emeraldTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = colors.emeraldSubCaption,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.emeraldCanvas,
                    checkedTrackColor = colors.emeraldAccent,
                    uncheckedThumbColor = colors.emeraldTextSecondary,
                    uncheckedTrackColor = colors.emeraldCardBottom,
                    uncheckedBorderColor = colors.emeraldBorder,
                ),
            )
        }
    }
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
                shape = RoundedCornerShape(16.dp),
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
                            color = colors.emeraldTextPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }
        }

        if (advisories.isNotEmpty() || conservativeMode) {
            Surface(
                shape = RoundedCornerShape(16.dp),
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
                            color = colors.emeraldTextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                    advisories.distinct().forEach { adv ->
                        Text(
                            text = "• $adv",
                            color = colors.emeraldTextSecondary,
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
    backgroundColor: Color = accentColor.copy(alpha = 0.14f),
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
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
