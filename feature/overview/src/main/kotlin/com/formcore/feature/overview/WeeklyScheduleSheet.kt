package com.formcore.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import java.util.UUID

@Composable
fun WeeklyScheduleSheetContent(
    initialSchedule: List<WeeklyScheduleDay>,
    onSave: (List<WeeklyScheduleDay>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var schedule by remember(initialSchedule) {
        mutableStateOf(
            if (initialSchedule.size == 7) initialSchedule else DEFAULT_WEEKLY_SCHEDULE,
        )
    }
    var selectedDayIdx by remember { mutableIntStateOf(0) }
    val currentDay = schedule.getOrElse(selectedDayIdx) { DEFAULT_WEEKLY_SCHEDULE[0] }

    val totalWeeklyMinutes = schedule.sumOf { d -> d.activities.sumOf { it.durationMinutes.coerceAtLeast(0) } }
    val totalWeeklySessions = schedule.sumOf { it.activities.size }

    fun updateDayActivities(dayIdx: Int, transform: (List<DayActivityItem>) -> List<DayActivityItem>) {
        schedule = schedule.mapIndexed { idx, day ->
            if (idx == dayIdx) day.copy(activities = transform(day.activities)) else day
        }
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Конструктор расписания",
        subtitle = "Учёт силовой нагрузки, бокса, баскетбола и кардио",
        leadingIcon = Icons.Rounded.CalendarMonth,
        size = FormCardSheetSize.LARGE,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Всего за неделю:",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = "$totalWeeklySessions тренировок • ${totalWeeklyMinutes / 60} ч ${totalWeeklyMinutes % 60} мин",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormSecondaryButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Отмена",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    FormPrimaryMintButton(
                        onClick = { onSave(schedule) },
                        modifier = Modifier.weight(1.4f),
                    ) {
                        Text(
                            text = "Сохранить расписание",
                            fontSize = 13.sp,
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
            FormSection(
                title = "Готовые шаблоны недели",
                trailing = {
                    Text(
                        text = "Очистить неделю",
                        color = colors.danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                schedule = schedule.map { it.copy(activities = emptyList()) }
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PresetChip(
                        label = "3 Силовых + 3 Бокса",
                        icon = Icons.Rounded.SportsMma,
                        iconTint = sportTypeColor(SportType.BOXING),
                        onClick = { schedule = buildBoxAndIronPreset() },
                    )
                    PresetChip(
                        label = "Силовые + Баскетбол",
                        icon = Icons.Rounded.SportsBasketball,
                        iconTint = sportTypeColor(SportType.BASKETBALL),
                        onClick = { schedule = buildBasketAndIronPreset() },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                schedule.forEachIndexed { idx, day ->
                    val isSelected = selectedDayIdx == idx
                    val hasStrength = day.activities.any { it.sportType == SportType.STRENGTH }
                    val hasBoxing = day.activities.any { it.sportType == SportType.BOXING }
                    val hasBasketball = day.activities.any { it.sportType == SportType.BASKETBALL }
                    val hasOther = day.activities.any {
                        it.sportType !in listOf(SportType.STRENGTH, SportType.BOXING, SportType.BASKETBALL, SportType.REST)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                            .background(if (isSelected) colors.inspectorCompletedBg else Color.Transparent)
                            .border(
                                width = 1.dp,
                                color = if (isSelected) colors.mintPrimary else Color.Transparent,
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                            )
                            .clickable { selectedDayIdx = idx }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = day.dayName,
                            color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(6.dp),
                        ) {
                            if (hasStrength) Box(Modifier.size(5.dp).clip(CircleShape).background(colors.mintPrimary))
                            if (hasBoxing) Box(Modifier.size(5.dp).clip(CircleShape).background(sportTypeColor(SportType.BOXING)))
                            if (hasBasketball) Box(Modifier.size(5.dp).clip(CircleShape).background(sportTypeColor(SportType.BASKETBALL)))
                            if (hasOther) Box(Modifier.size(5.dp).clip(CircleShape).background(sportTypeColor(SportType.RUNNING)))
                            if (day.activities.isEmpty()) {
                                Box(Modifier.size(4.dp).clip(CircleShape).background(colors.borderElevated))
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentDay.fullDayName,
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = if (currentDay.activities.isEmpty()) {
                                    "Нет запланированных занятий"
                                } else {
                                    "Запланировано активностей: ${currentDay.activities.size}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                .clickable {
                                    updateDayActivities(selectedDayIdx) { list ->
                                        list + DayActivityItem(
                                            id = "act_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                                            sportType = SportType.BOXING,
                                            title = "Бокс: тренировка",
                                            startTime = "19:00",
                                            durationMinutes = 60,
                                            intensity = ActivityIntensity.HIGH,
                                            notes = null,
                                        )
                                    }
                                },
                            shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                            color = colors.mintPrimary,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = colors.canvasBg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Добавить",
                                    color = colors.canvasBg,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    if (currentDay.activities.isEmpty()) {
                        FormInlineEmptyState(
                            title = "В этот день занятий не запланировано",
                            subtitle = "Добавьте силовую тренировку, бокс, баскетбол, бег или оставьте день для отдыха.",
                            icon = Icons.Rounded.Bedtime,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            currentDay.activities.forEach { act ->
                                ScheduleActivityEditorCard(
                                    activity = act,
                                    onUpdate = { updated ->
                                        updateDayActivities(selectedDayIdx) { list ->
                                            list.map { if (it.id == act.id) updated else it }
                                        }
                                    },
                                    onDelete = {
                                        updateDayActivities(selectedDayIdx) { list ->
                                            list.filterNot { it.id == act.id }
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.chipCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}
