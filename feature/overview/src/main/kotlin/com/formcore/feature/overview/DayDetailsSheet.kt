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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormEmeraldSheetCard
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .miuixOverscroll(allowTop = false)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Активность дня ($totalSessionsCount)",
                    color = colors.emeraldTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = DateUtils.formatRussianFullDate(dateStr),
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

        // Day status card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.canvasBg)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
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
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetStatus(CalendarDayStatus.SKIPPED) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (currentStatus == CalendarDayStatus.SKIPPED) {
                                colors.inspectorSkippedBg
                            } else {
                                colors.surfaceElevated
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
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetStatus(CalendarDayStatus.NONE) },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceElevated,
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

        // Scheduled activities from weekly plan
        if (scheduledActivities.isNotEmpty()) {
            FormEmeraldSheetCard {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "ЗАПЛАНИРОВАНО ПО РАСПИСАНИЮ (${scheduledActivities.size})",
                            color = colors.mintPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.7.sp,
                        )
                    }

                    scheduledActivities.forEach { act ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.canvasBg)
                                .border(1.dp, colors.emeraldBorder, RoundedCornerShape(12.dp))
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
                                        .background(colors.sportActionBg),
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
                                        color = colors.emeraldTextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${act.startTime} • ~${act.durationMinutes} мин",
                                        color = colors.emeraldSubCaption,
                                        fontSize = 10.sp,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            if (act.sportType == SportType.STRENGTH) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onStartWorkoutForDay),
                                    shape = RoundedCornerShape(10.dp),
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
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onAddSportSession(dateStr) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.navActivePill,
                                    border = BorderStroke(1.dp, colors.mintGlowBorder),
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
        }

        // Completed strength sessions
        if (strengthSessions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ВЫПОЛНЕННЫЕ СИЛОВЫЕ (${strengthSessions.size})",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                strengthSessions.forEach { sess ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.canvasBg)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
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
                                        .background(colors.surfaceElevated)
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
                                .clip(RoundedCornerShape(10.dp))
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
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceCard)
                                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp))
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

        // Sport sessions
        if (sportSessions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "СПОРТИВНЫЕ ЗАНЯТИЯ (${sportSessions.size})",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                sportSessions.forEach { sp ->
                    val intensityBadgeColor = when (sp.intensity) {
                        ActivityIntensity.HIGH -> colors.danger
                        ActivityIntensity.MEDIUM -> colors.warning
                        ActivityIntensity.LOW -> colors.mintPrimary
                    }
                    val intensityLabel = when (sp.intensity) {
                        ActivityIntensity.HIGH -> "ВЫСОКАЯ"
                        ActivityIntensity.MEDIUM -> "СРЕДНЯЯ"
                        ActivityIntensity.LOW -> "ЛЁГКАЯ"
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
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.canvasBg)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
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
                                            color = colors.surfaceElevated,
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
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceCard)
                                .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp))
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

        // Empty state
        if (totalSessionsCount == 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.canvasBg)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(26.dp),
                )
                Text(
                    text = "На этот день пока нет записей",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Нажмите кнопки ниже, чтобы начать силовую тренировку или записать бокс, баскетбол и др.",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 16.sp,
                )
            }
        }

        // Footer actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onAddSportSession(dateStr) },
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "+ Бокс / Спорт",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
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
