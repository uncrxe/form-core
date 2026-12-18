package com.formcore.feature.overview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.EditWorkoutSessionModalSheet
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.formScreenInsets
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.staggeredAppear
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        contentAlignment = Alignment.TopCenter,
    ) {
    LazyColumn(
        modifier = Modifier
            .formScreenInsets()
            .widthIn(max = FormTokens.contentMaxWidth)
            .fillMaxWidth()
            .fillMaxHeight()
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
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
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
