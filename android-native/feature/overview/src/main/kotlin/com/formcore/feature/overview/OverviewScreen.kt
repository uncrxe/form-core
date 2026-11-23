package com.formcore.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormElevatedActionButton
import com.formcore.core.designsystem.FormEmeraldSheetCard
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.model.SportType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OverviewScreen(
    modifier: Modifier = Modifier,
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Header: FORM + glowing mint dot + localized date
        item(key = "header") {
            OverviewHeader(
                dateText = state.capitalizedToday,
            )
        }

        // 2. Quick stats summary card: Тренировки | Время | Серия
        item(key = "stats") {
            OverviewStatsSummaryCard(
                completedSessionsTotal = state.completedSessionsTotal,
                formattedActiveTime = state.formattedActiveTime,
                streakDays = state.streakDays,
            )
        }

        // 3. Annual Heatmap Calendar + interactive Day Inspector
        item(key = "heatmap") {
            AnnualHeatmapCalendar(
                calendarData = state.annualCalendarData,
                monthStartColumns = state.monthStartColumns,
                inspectingDay = state.inspectingDay,
                isMotionReduced = state.isMotionReduced,
                onDayTapped = viewModel::onDayTapped,
                onDismissInspector = viewModel::onDismissInspector,
                onOpenSportModal = { dateIso ->
                    viewModel.onRequestAction(OverviewPendingAction.OpenSportModal(dateIso))
                },
            )
        }

        // 4. План на сегодня
        item(key = "today_plan") {
            TodayPlanCard(
                state = state,
                onOpenWeeklySchedule = {
                    viewModel.onRequestAction(OverviewPendingAction.OpenWeeklySchedule)
                },
                onOpenSportModal = {
                    viewModel.onRequestAction(OverviewPendingAction.OpenSportModal(state.todayIso))
                },
                onCreateProgram = {
                    viewModel.onRequestAction(OverviewPendingAction.CreateProgram)
                },
                onStartPlannedWorkout = { programName, dayName ->
                    viewModel.onRequestAction(
                        OverviewPendingAction.StartPlannedWorkout(
                            programName = programName,
                            dayName = dayName,
                        )
                    )
                },
            )
        }

        // 5. Быстрый старт
        item(key = "quick_start") {
            QuickStartCard(
                onOpenSportModal = {
                    viewModel.onRequestAction(OverviewPendingAction.OpenSportModal(state.todayIso))
                },
                onQuickStart = {
                    viewModel.onRequestAction(OverviewPendingAction.QuickStartWorkout)
                },
            )
        }
    }

    state.pendingAction?.let { action ->
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissActionSheet,
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
            PendingStageActionSheetContent(
                action = action,
                onDismiss = viewModel::onDismissActionSheet,
            )
        }
    }
}

@Composable
private fun OverviewHeader(dateText: String) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = "FORM",
                color = colors.textPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp,
            )
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .shadow(
                        elevation = 6.dp,
                        shape = CircleShape,
                        ambientColor = colors.mintPrimary,
                        spotColor = colors.mintPrimary,
                    )
                    .clip(CircleShape)
                    .background(colors.mintPrimary),
            )
        }

        Text(
            text = dateText,
            color = colors.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OverviewStatsSummaryCard(
    completedSessionsTotal: Int,
    formattedActiveTime: String,
    streakDays: Int,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(androidx.compose.foundation.layout.IntrinsicSize.Min),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StatColumn(
                label = "Тренировки",
                modifier = Modifier.weight(1f),
            ) {
                AnimatedCountText(
                    value = completedSessionsTotal,
                    color = if (completedSessionsTotal > 0) colors.mintPrimary else colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                )
            }

            VerticalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                thickness = 1.dp,
                color = colors.borderSubtle,
            )

            StatColumn(
                label = "Время",
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = formattedActiveTime,
                    color = colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontSize = 20.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            VerticalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                thickness = 1.dp,
                color = colors.borderSubtle,
            )

            StatColumn(
                label = "Серия",
                modifier = Modifier.weight(1f),
            ) {
                AnimatedCountText(
                    value = streakDays,
                    suffix = " дн.",
                    color = if (streakDays > 0) colors.mintPrimary else colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontSize = 22.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                )
            }
        }
    }
}

@Composable
private fun StatColumn(
    label: String,
    modifier: Modifier = Modifier,
    valueContent: @Composable () -> Unit,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier.padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        valueContent()
    }
}

@Composable
private fun TodayPlanCard(
    state: OverviewUiState,
    onOpenWeeklySchedule: () -> Unit,
    onOpenSportModal: () -> Unit,
    onCreateProgram: () -> Unit,
    onStartPlannedWorkout: (String, String) -> Unit,
) {
    val colors = FormTheme.colors
    val primaryToday = state.primaryTodayActivity
    val activeProgram = state.activeProgram
    val nextWorkout = state.nextWorkout

    FormSurfaceCard(contentPadding = 18.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "План на сегодня",
                color = colors.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenWeeklySchedule)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Расписание",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when {
            primaryToday != null -> {
                Text(
                    text = primaryToday.title,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        if (primaryToday.startTime.isNotBlank()) {
                            append(primaryToday.startTime)
                            append(" · ")
                        }
                        append("~${primaryToday.durationMinutes} мин · ")
                        append(primaryToday.intensity.labelRu())
                    },
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Normal),
                )
                if (state.todaySchedule.size > 1) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Ещё сегодня: ${state.todaySchedule.drop(1).joinToString(", ") { it.title }}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (primaryToday.sportType == SportType.STRENGTH && nextWorkout != null && activeProgram != null) {
                    FormElevatedActionButton(
                        onClick = { onStartPlannedWorkout(activeProgram.name, nextWorkout.dayName) },
                    ) {
                        Text(
                            text = "Начать: ${nextWorkout.dayName}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                } else {
                    FormElevatedActionButton(onClick = onOpenSportModal) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Записать: ${primaryToday.title}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            nextWorkout != null && activeProgram != null -> {
                Text(
                    text = nextWorkout.dayName,
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${activeProgram.name} · ${nextWorkout.exercises.size} упр. · ${state.nextWorkoutSetsCount} подх. · ~${nextWorkout.estimatedDuration} мин",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(12.dp))
                FormElevatedActionButton(
                    onClick = { onStartPlannedWorkout(activeProgram.name, nextWorkout.dayName) },
                ) {
                    Text(
                        text = "НАЧАТЬ ТРЕНИРОВКУ",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            else -> {
                Text(
                    text = "На сегодня тренировка не запланирована. Настройте расписание или создайте программу.",
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormElevatedActionButton(
                        onClick = onCreateProgram,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Создать программу",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 46.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenSportModal),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderElevated),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+ Спорт",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickStartCard(
    onOpenSportModal: () -> Unit,
    onQuickStart: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 20.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "Быстрый старт",
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Свободная тренировка без привязки к плану",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSportModal)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "+ Спорт",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        FormPrimaryMintButton(onClick = onQuickStart) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = colors.canvasBg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Быстрый старт",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp,
            )
        }
    }
}

@Composable
private fun PendingStageActionSheetContent(
    action: OverviewPendingAction,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val (title, description, stageLabel) = when (action) {
        is OverviewPendingAction.OpenSportModal -> Triple(
            "Запись спорта (${action.dateIso})",
            "Мультиспорт-модал (бокс, бег, баскетбол, плавание, велоспорт) с расчётом нагрузки AU и мышечного профиля будет подключён на этапе календаря и мультиспорта.",
            "Следующий этап: Этап 4 (Календарь и Мультиспорт)",
        )
        OverviewPendingAction.OpenWeeklySchedule -> Triple(
            "Конструктор расписания",
            "Настройка активностей по дням недели (Пн–Вс) с сохранением в Room будет реализована вместе с экраном расписания.",
            "Следующий этап: Этап 4 (Расписание и Мультиспорт)",
        )
        OverviewPendingAction.CreateProgram -> Triple(
            "Создание программы",
            "Каталог программ, локальный алгоритмический генератор сплитов и конструктор программ подключаются на следующем этапе миграции.",
            "Следующий этап: Этап 1 (Тренировки и Программы)",
        )
        OverviewPendingAction.QuickStartWorkout -> Triple(
            "Быстрый старт",
            "Экран активной силовой тренировки с живым таймером, автоподбором весов и записью подходов в Room открывается на этапе модуля тренировок.",
            "Следующий этап: Этап 2 (Активная тренировка и Таймер)",
        )
        is OverviewPendingAction.StartPlannedWorkout -> Triple(
            "Запуск: ${action.dayName}",
            "Запуск запланированной тренировки по программе «${action.programName}» подключится на этапе активной силовой сессии.",
            "Следующий этап: Этап 2 (Активная тренировка)",
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 28.dp),
    ) {
        FormEmeraldSheetCard {
            Text(
                text = stageLabel.uppercase(),
                color = colors.emeraldSubCaption,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                color = colors.emeraldTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                color = colors.emeraldTextSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
            Spacer(modifier = Modifier.height(18.dp))
            FormPrimaryMintButton(onClick = onDismiss) {
                Text(
                    text = "Понятно",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
    }
}
