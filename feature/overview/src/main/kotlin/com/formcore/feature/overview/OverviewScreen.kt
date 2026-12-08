package com.formcore.feature.overview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.EditWorkoutSessionModalSheet
import com.formcore.core.designsystem.FormElevatedActionButton
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.staggeredAppear
import com.formcore.core.model.SportType
import com.formcore.core.model.WorkoutSessionStatus

@Composable
fun OverviewScreen(
    modifier: Modifier = Modifier,
    onCreateProgram: () -> Unit = {},
    onQuickStartWorkout: (dateIso: String?) -> Unit = {},
    onStartPlannedWorkout: (programId: String, dayId: String, dateIso: String?) -> Unit = { _, _, _ -> },
    viewModel: OverviewViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding()
            .miuixOverscroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = formBottomNavContentPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Header: FORM + glowing mint dot + localized date
        item(key = "header", contentType = "overview_header") {
            OverviewHeader(
                dateText = state.capitalizedToday,
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(0, key = "ov_hdr"),
            )
        }

        // Status feedback banner
        if (state.statusMessage != null) {
            item(key = "status_banner", contentType = "overview_status_banner") {
                AnimatedVisibility(
                    visible = state.statusMessage != null,
                    modifier = Modifier.animateItem(),
                    enter = when {
                        animationMode.isOff -> EnterTransition.None
                        !animationMode.allowsFullMotion -> fadeIn(FormMotion.enterTween(160))
                        else -> fadeIn(FormMotion.enterTween(180)) + expandVertically(FormMotion.enterTween(200))
                    },
                    exit = when {
                        animationMode.isOff -> ExitTransition.None
                        !animationMode.allowsFullMotion -> fadeOut(FormMotion.exitTween(110))
                        else -> fadeOut(FormMotion.exitTween(120)) + shrinkVertically(FormMotion.exitTween(140))
                    },
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.borderElevated),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = state.statusMessage.orEmpty(),
                                color = colors.mintPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            )
                            IconButton(
                                onClick = viewModel::onDismissStatusMessage,
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Скрыть",
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Adaptive Load recommendation banner (if active recommendation exists)
        state.adaptiveLoadAnalysis?.activeRecommendation?.let { recommendation ->
            item(key = "adaptive_load_${recommendation.signature}", contentType = "overview_adaptive_banner") {
                AdaptiveLoadBanner(
                    recommendation = recommendation,
                    onAccept = viewModel::onAcceptAdaptiveRecommendation,
                    onDismiss = viewModel::onDismissAdaptiveRecommendation,
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(1, key = "ov_adaptive"),
                )
            }
        }

        // 2. Quick stats summary card: Тренировки | Время | Серия
        item(key = "stats", contentType = "overview_stats") {
            OverviewStatsSummaryCard(
                completedSessionsTotal = state.completedSessionsTotal,
                formattedActiveTime = state.formattedActiveTime,
                streakDays = state.streakDays,
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(2, key = "ov_stats"),
            )
        }

        // 3. Annual Heatmap Calendar + interactive Day Inspector
        item(key = "heatmap", contentType = "overview_heatmap") {
            AnnualHeatmapCalendar(
                calendarData = state.annualCalendarData,
                monthStartColumns = state.monthStartColumns,
                inspectingDay = state.inspectingDay,
                sportSessions = state.sportSessions,
                isMotionReduced = !animationMode.allowsFullMotion,
                onDayTapped = viewModel::onDayTapped,
                onDismissInspector = viewModel::onDismissInspector,
                onOpenDayDetails = viewModel::onOpenDayDetailsSheet,
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(3, key = "ov_heatmap"),
            )
        }

        // 4. План на сегодня
        item(key = "today_plan", contentType = "overview_today_plan") {
            TodayPlanCard(
                state = state,
                onOpenWeeklySchedule = viewModel::onOpenWeeklyScheduleSheet,
                onOpenSportModal = { viewModel.onOpenSportSheet(state.todayIso) },
                onCreateProgram = onCreateProgram,
                onStartPlannedWorkout = { programId, dayId ->
                    onStartPlannedWorkout(programId, dayId, state.todayIso)
                },
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(4, key = "ov_today"),
            )
        }

        // 5. Быстрый старт
        item(key = "quick_start", contentType = "overview_quick_start") {
            QuickStartCard(
                onOpenSportModal = { viewModel.onOpenSportSheet(state.todayIso) },
                onQuickStart = { onQuickStartWorkout(state.todayIso) },
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(5, key = "ov_quick"),
            )
        }
    }

    state.activeSheet?.let { sheet ->
        when (sheet) {
            is OverviewSheetState.EditStrengthSessionSheet -> {
                EditWorkoutSessionModalSheet(
                    session = sheet.session,
                    historicalSessions = state.workoutSessions,
                    customExercises = state.customExercises,
                    userProfile = state.userProfile,
                    externalError = state.editStrengthError,
                    onSave = viewModel::onSaveEditedStrengthSession,
                    onDismiss = viewModel::onDismissSheet,
                )
            }

            is OverviewSheetState.SportSessionSheet -> {
                SportSessionSheetContent(
                    initialSession = sheet.editingSession,
                    defaultDateIso = sheet.defaultDateIso,
                    externalError = state.sportSheetError,
                    onSave = viewModel::onSaveSportSession,
                    onDelete = viewModel::onDeleteSportSession,
                    onDismiss = viewModel::onDismissSheet,
                )
            }

            OverviewSheetState.WeeklyScheduleSheet -> {
                WeeklyScheduleSheetContent(
                    initialSchedule = state.weeklySchedule,
                    onSave = viewModel::onSaveWeeklySchedule,
                    onDismiss = viewModel::onDismissSheet,
                )
            }

            is OverviewSheetState.DayDetailsSheet -> {
                val dayStrengthSessions = remember(sheet.dateIso, state.workoutSessions) {
                    state.workoutSessions.filter {
                        it.date == sheet.dateIso && it.status == WorkoutSessionStatus.COMPLETED
                    }
                }
                val daySportSessions = remember(sheet.dateIso, state.sportSessions) {
                    state.sportSessions.filter { it.date == sheet.dateIso }
                }
                DayDetailsSheetContent(
                    dateStr = sheet.dateIso,
                    currentStatus = state.statusForDate(sheet.dateIso),
                    strengthSessions = dayStrengthSessions,
                    sportSessions = daySportSessions,
                    weeklySchedule = state.weeklySchedule,
                    onSetStatus = { newStatus -> viewModel.onSetDayStatus(sheet.dateIso, newStatus) },
                    onStartWorkoutForDay = {
                        val activeProg = state.activeProgram
                        val plannedDay = state.nextWorkout ?: activeProg?.workouts?.firstOrNull()
                        viewModel.onDismissSheet()
                        if (activeProg != null && plannedDay != null) {
                            onStartPlannedWorkout(activeProg.id, plannedDay.id, sheet.dateIso)
                        } else {
                            onQuickStartWorkout(sheet.dateIso)
                        }
                    },
                    onAddSportSession = { dateIso ->
                        viewModel.onOpenSportSheet(dateIso = dateIso)
                    },
                    onEditSportSession = { session ->
                        viewModel.onOpenSportSheet(dateIso = session.date, editing = session)
                    },
                    onEditStrengthSession = viewModel::onOpenEditStrengthSession,
                    onDeleteSportSession = viewModel::onDeleteSportSession,
                    onDeleteStrengthSession = viewModel::onDeleteStrengthSession,
                    onDismiss = viewModel::onDismissSheet,
                )
            }
        }
    }
}

@Composable
private fun OverviewHeader(
    dateText: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Row(
        modifier = modifier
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
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.5).sp,
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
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
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(modifier = modifier, contentPadding = 14.dp) {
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
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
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
                        fontSize = 20.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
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
    onStartPlannedWorkout: (programId: String, dayId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val primaryToday = state.primaryTodayActivity
    val activeProgram = state.activeProgram
    val nextWorkout = state.nextWorkout

    FormSurfaceCard(
        modifier = modifier.animateContentSize(
            animationSpec = if (animationMode.isOff) snap() else spring(dampingRatio = 0.85f, stiffness = 380f),
        ),
        contentPadding = 14.dp,
    ) {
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
                    .pressScale(targetScale = 0.96f)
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
                        onClick = { onStartPlannedWorkout(activeProgram.id, nextWorkout.id) },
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
                    onClick = { onStartPlannedWorkout(activeProgram.id, nextWorkout.id) },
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
                            .pressScale(targetScale = 0.97f)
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
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(modifier = modifier, contentPadding = 14.dp) {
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
                    fontSize = 15.sp,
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
                    .clip(RoundedCornerShape(10.dp))
                    .pressScale(targetScale = 0.95f)
                    .clickable(onClick = onOpenSportModal)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "+ Спорт",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.2).sp,
            )
        }
    }
}
