package com.formcore.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.formcore.core.domain.DateUtils
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutSession
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DayDetailsSheetContent(
    dateStr: String,
    currentStatus: CalendarDayStatus,
    strengthSessions: List<WorkoutSession>,
    sportSessions: List<SportSession>,
    weeklySchedule: List<WeeklyScheduleDay>,
    onSetStatus: (CalendarDayStatus) -> Unit,
    onStartWorkoutForDay: () -> Unit,
    onAddSportSession: (String) -> Unit,
    onEditSportSession: (SportSession) -> Unit,
    onEditStrengthSession: (WorkoutSession) -> Unit,
    onDeleteSportSession: (String) -> Unit,
    onDeleteStrengthSession: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val dow = DateUtils.getMondayBasedDayOfWeek(dateStr) ?: 0
    val scheduledActivities = weeklySchedule.firstOrNull { it.dayOfWeek == dow }?.activities.orEmpty()
    val totalSessionsCount = strengthSessions.size + sportSessions.size
    val ruNumberFormat = NumberFormat.getIntegerInstance(Locale("ru", "RU"))

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Активность дня ($totalSessionsCount)",
        subtitle = DateUtils.formatRussianFullDate(dateStr),
        leadingIcon = Icons.Rounded.CalendarMonth,
        size = FormCardSheetSize.MEDIUM,
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSecondaryButton(
                    onClick = { onAddSportSession(dateStr) },
                    textColor = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Бокс / Спорт",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                FormPrimaryMintButton(
                    onClick = onStartWorkoutForDay,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Силовая сессия",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    when (currentStatus) {
                                        CalendarDayStatus.COMPLETED -> colors.mintPrimary
                                        CalendarDayStatus.SKIPPED -> colors.danger
                                        CalendarDayStatus.NONE -> colors.textSecondary
                                    },
                                ),
                        )
                        Text(
                            text = when (currentStatus) {
                                CalendarDayStatus.COMPLETED -> "День выполнен"
                                CalendarDayStatus.SKIPPED -> "День пропущен"
                                CalendarDayStatus.NONE -> "Нет активных отметок"
                            },
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (scheduledActivities.isNotEmpty() && strengthSessions.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .clickable { onSetStatus(CalendarDayStatus.SKIPPED) },
                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                color = if (currentStatus == CalendarDayStatus.SKIPPED) {
                                    colors.inspectorSkippedBg
                                } else {
                                    colors.surfaceCard
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (currentStatus == CalendarDayStatus.SKIPPED) {
                                        colors.inspectorSkippedBorder
                                    } else {
                                        colors.borderElevated
                                    },
                                ),
                            ) {
                                Text(
                                    text = "Пропуск",
                                    color = if (currentStatus == CalendarDayStatus.SKIPPED) {
                                        colors.danger
                                    } else {
                                        colors.textSecondary
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }

                        if (currentStatus == CalendarDayStatus.SKIPPED) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .clickable { onSetStatus(CalendarDayStatus.NONE) },
                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                color = colors.surfaceCard,
                                border = BorderStroke(1.dp, colors.borderElevated),
                            ) {
                                Text(
                                    text = "Сброс",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                if (scheduledActivities.isEmpty() && strengthSessions.isEmpty() && currentStatus != CalendarDayStatus.SKIPPED) {
                    Text(
                        text = "Пропуск можно отметить только для дней из расписания недели.",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
            }

            if (scheduledActivities.isNotEmpty()) {
                FormSection(title = "Запланировано по расписанию (${scheduledActivities.size})") {
                    scheduledActivities.forEach { act ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(colors.surfaceCard)
                                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = sportTypeIcon(act.sportType),
                                        contentDescription = null,
                                        tint = sportTypeColor(act.sportType),
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = act.title,
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${act.startTime} • ~${act.durationMinutes} мин",
                                        color = colors.textSecondary,
                                        fontSize = 10.sp,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (act.sportType == SportType.STRENGTH) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                        .clickable(onClick = onStartWorkoutForDay),
                                    shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                    color = colors.mintPrimary,
                                ) {
                                    Text(
                                        text = "Начать",
                                        color = colors.canvasBg,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            } else {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                        .clickable { onAddSportSession(dateStr) },
                                    shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                    color = colors.inspectorCompletedBg,
                                    border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                                ) {
                                    Text(
                                        text = "Записать",
                                        color = colors.mintPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (strengthSessions.isNotEmpty()) {
                FormSection(title = "Выполненные силовые (${strengthSessions.size})") {
                    strengthSessions.forEach { sess ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(colors.surfaceCard)
                                            .border(1.dp, colors.borderElevated, RoundedCornerShape(9.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FitnessCenter,
                                            contentDescription = null,
                                            tint = colors.mintPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sess.name,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${sess.programName ?: sess.programSnapshot?.programName ?: "Силовая сессия"} • ${sess.startTime.ifBlank { "18:00" }}",
                                            color = colors.textSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = { onEditStrengthSession(sess) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Редактировать силовую сессию",
                                            tint = colors.mintPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteStrengthSession(sess.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Удалить силовую сессию",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .background(colors.surfaceCard)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceAround,
                            ) {
                                MetricMini(label = "Время", value = "${sess.durationMinutes} мин", valueColor = colors.textPrimary)
                                MetricMini(
                                    label = "Тоннаж",
                                    value = "${ruNumberFormat.format(sess.totalVolumeKg.roundToInt())} кг",
                                    valueColor = colors.mintPrimary,
                                )
                                MetricMini(label = "Подходов", value = sess.completedSets.toString(), valueColor = colors.textPrimary)
                            }

                            if (sess.exercises.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                        .background(colors.surfaceCard)
                                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.chipCornerRadius))
                                        .padding(8.dp),
                                ) {
                                    Text(
                                        text = "Упражнения: ${sess.exercises.joinToString(", ") { it.name }}",
                                        color = colors.textBodyAlt,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                    )
                                }
                            }

                            sess.notes?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(
                                    text = "«$note»",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                        }
                    }
                }
            }

            if (sportSessions.isNotEmpty()) {
                FormSection(title = "Спортивные занятия (${sportSessions.size})") {
                    sportSessions.forEach { sp ->
                        val intensityBadgeColor = when (sp.intensity) {
                            ActivityIntensity.HIGH -> colors.danger
                            ActivityIntensity.MEDIUM -> colors.warning
                            ActivityIntensity.LOW -> colors.mintPrimary
                        }
                        val intensityLabel = when (sp.intensity) {
                            ActivityIntensity.HIGH -> "Высокая"
                            ActivityIntensity.MEDIUM -> "Средняя"
                            ActivityIntensity.LOW -> "Лёгкая"
                        }
                        val statusLabel = when (sp.status) {
                            SportSessionStatus.COMPLETED -> "Выполнено"
                            SportSessionStatus.PLANNED -> "Запланировано"
                            SportSessionStatus.SKIPPED -> "Пропущено"
                            SportSessionStatus.RESCHEDULED -> "Перенесено"
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(colors.surfaceCard)
                                            .border(1.dp, colors.borderElevated, RoundedCornerShape(9.dp)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = sportTypeIcon(sp.sportType),
                                            contentDescription = null,
                                            tint = sportTypeColor(sp.sportType),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = sp.title,
                                            color = colors.textPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = "${sp.startTime ?: "19:00"} • ${sp.actualDurationMinutes ?: sp.plannedDurationMinutes} мин",
                                                color = colors.textSecondary,
                                                fontSize = 10.sp,
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = colors.surfaceCard,
                                                border = BorderStroke(1.dp, colors.borderElevated),
                                            ) {
                                                Text(
                                                    text = intensityLabel,
                                                    color = intensityBadgeColor,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = { onEditSportSession(sp) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Изменить занятие",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteSportSession(sp.id) },
                                        modifier = Modifier.size(28.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Удалить занятие",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .background(colors.surfaceCard)
                                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.chipCornerRadius))
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Нагрузка: ~${sp.loadScore ?: 50} у.е.",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Medium),
                                )
                                Text(
                                    text = "Статус: $statusLabel",
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }

                            sp.notes?.takeIf { it.isNotBlank() }?.let { note ->
                                Text(
                                    text = "«$note»",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                        }
                    }
                }
            }

            if (totalSessionsCount == 0) {
                FormInlineEmptyState(
                    title = "На этот день пока нет записей",
                    subtitle = "Нажмите кнопки ниже, чтобы начать силовую тренировку или записать бокс, баскетбол и др.",
                    icon = Icons.Rounded.CalendarMonth,
                )
            }
        }
    }
}

@Composable
private fun MetricMini(
    label: String,
    value: String,
    valueColor: Color,
) {
    val colors = FormTheme.colors
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
        )
        Text(
            text = value,
            color = valueColor,
            fontSize = 12.sp,
            style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
        )
    }
}
