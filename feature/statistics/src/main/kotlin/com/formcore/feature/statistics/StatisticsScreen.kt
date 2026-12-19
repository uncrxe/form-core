package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.EditWorkoutSessionModalSheet
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.SharedSportSessionSheetContent
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.formScreenInsets
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.WorkoutSession
import androidx.compose.runtime.getValue

@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
    requestedSubTab: StatisticsSubTab? = null,
    onConsumeRequestedSubTab: () -> Unit = {},
    onRepeatWorkout: (WorkoutSession) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors

    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab != null) {
            viewModel.onSelectSubTab(requestedSubTab)
            onConsumeRequestedSubTab()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .formScreenInsets()
                .widthIn(max = FormTokens.contentMaxWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .miuixOverscroll(),
        ) {
        // Header + SubTab Switcher
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Статистика и история",
                        color = colors.textPrimary,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                    )
                    Text(
                        text = "Объём, прогресс весов, PR и журнал тренировок",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }

                if (state.snapshot.personalRecords.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.sportActionBg,
                        border = BorderStroke(1.dp, colors.sportActionBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "${state.snapshot.personalRecords.size} PR",
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }

            // Status toast/banner
            state.statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.inspectorCompletedBg,
                    border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = msg,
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
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // Segmented SubTab Switcher: Аналитика | История
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StatisticsSubTab.entries.forEach { tab ->
                        val selected = state.activeSubTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.onSelectSubTab(tab) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.navActivePill else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.labelRu,
                                    color = if (selected) colors.mintPrimary else colors.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }
        }

        when (state.activeSubTab) {
            StatisticsSubTab.ANALYTICS -> {
                AnalyticsSubTabContent(
                    state = state,
                    onSelectPeriod = viewModel::onSelectPeriod,
                    onSelectWeeklyBar = viewModel::onSelectWeeklyBar,
                    onSelectMonthlyBar = viewModel::onSelectMonthlyBar,
                    onOpenExerciseSelector = viewModel::onOpenExerciseSelector,
                    onSelectProgressMetric = viewModel::onSelectProgressMetric,
                    onSelectChartPoint = viewModel::onSelectChartPoint,
                    onToggleAllPersonalRecords = viewModel::onToggleAllPersonalRecords,
                    onInspectExerciseProgression = viewModel::onInspectExerciseProgression,
                    onToggleDetailedMuscles = viewModel::onToggleDetailedMuscles,
                    onAcceptAdaptiveRecommendation = viewModel::onAcceptAdaptiveRecommendation,
                    onDismissAdaptiveRecommendation = viewModel::onDismissAdaptiveRecommendation,
                    onSwitchToHistory = { viewModel.onSelectSubTab(StatisticsSubTab.HISTORY) },
                )
            }
            StatisticsSubTab.HISTORY -> {
                HistorySubTabContent(
                    state = state,
                    onUpdateSearch = viewModel::onUpdateHistorySearch,
                    onSelectHistoryPeriod = viewModel::onSelectHistoryPeriod,
                    onSelectActivityFilter = viewModel::onSelectHistoryActivityFilter,
                    onSelectSportType = viewModel::onSelectHistorySportType,
                    onSelectSortOrder = viewModel::onSelectHistorySortOrder,
                    onResetFilters = viewModel::onResetHistoryFilters,
                    onInspectStrength = viewModel::onInspectStrengthSession,
                    onInspectSport = viewModel::onInspectSportSession,
                    onEditStrength = viewModel::onOpenEditStrengthSession,
                    onEditSport = viewModel::onOpenEditSportSession,
                    onRepeatStrength = onRepeatWorkout,
                    onRequestDelete = viewModel::onRequestDeleteEntry,
                )
            }
        }
    }
    }

    // Exercise Selector Sheet
    if (state.isExerciseSelectorSheetOpen) {
        ExercisePickerSheetContent(
            exercises = state.snapshot.availableExercises,
            selectedExercise = state.selectedExerciseName,
            onSelect = viewModel::onSelectExercise,
            onDismiss = viewModel::onDismissExerciseSelector,
        )
    }

    // Strength Session Detail Sheet
    state.inspectingStrengthEntry?.let { entry ->
        StrengthSessionDetailsSheetContent(
            entry = entry,
            onInspectExercise = viewModel::onInspectExerciseProgression,
            onRepeat = {
                viewModel.onDismissSessionDetails()
                onRepeatWorkout(entry.session)
            },
            onEdit = { viewModel.onOpenEditStrengthSession(entry.session) },
            onDelete = { viewModel.onRequestDeleteEntry(entry) },
            onDismiss = viewModel::onDismissSessionDetails,
        )
    }

    // Sport Session Detail Sheet
    state.inspectingSportEntry?.let { entry ->
        SportSessionDetailsSheetContent(
            entry = entry,
            onEdit = { viewModel.onOpenEditSportSession(entry.session) },
            onDelete = { viewModel.onRequestDeleteEntry(entry) },
            onDismiss = viewModel::onDismissSessionDetails,
        )
    }

    // Edit Completed Strength Session Modal Sheet (Stage 6 Module A)
    state.editingStrengthSession?.let { targetSession ->
        EditWorkoutSessionModalSheet(
            session = targetSession,
            historicalSessions = state.allWorkoutSessions,
            customExercises = state.customExercises,
            userProfile = state.userProfile,
            externalError = state.sessionEditError,
            onSave = viewModel::onSaveEditedStrengthSession,
            onDismiss = viewModel::onDismissEditStrengthSession,
        )
    }

    // Edit Sport Session Modal Sheet (Stage 7)
    state.editingSportSession?.let { targetSport ->
        SharedSportSessionSheetContent(
            initialSession = targetSport,
            defaultDateIso = targetSport.date,
            externalError = state.sessionEditError,
            onSave = viewModel::onSaveEditedSportSession,
            onDelete = { id ->
                viewModel.onDismissEditSportSession()
                val matchingEntry = state.historyEntries
                    .filterIsInstance<HistoryEntryItem.Sport>()
                    .firstOrNull { it.session.id == id }
                    ?: HistoryEntryItem.Sport(
                        session = targetSport,
                        sportLabelRu = SportDefinitions.of(targetSport.sportType).nameRu,
                        durationMinutesResolved = targetSport.actualDurationMinutes ?: targetSport.plannedDurationMinutes,
                        loadUnitsResolved = targetSport.loadScore ?: 0,
                        colorHex = SportDefinitions.of(targetSport.sportType).colorHex,
                        sortTimestampMs = targetSport.completedAt ?: 0L,
                    )
                viewModel.onRequestDeleteEntry(matchingEntry)
            },
            onDismiss = viewModel::onDismissEditSportSession,
        )
    }

    // Delete Confirmation Dialog
    state.pendingDeleteEntry?.let { target ->
        val entryName = when (target) {
            is HistoryEntryItem.Strength -> target.session.name.ifBlank { "Силовая тренировка" }
            is HistoryEntryItem.Sport -> target.session.title.ifBlank { target.sportLabelRu }
        }
        FormCompactDialog(
            onDismissRequest = viewModel::onDismissDeleteEntry,
            title = "Удалить тренировку?",
            icon = Icons.Rounded.DeleteOutline,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = viewModel::onDismissDeleteEntry,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text(text = "Отмена")
                }
                TextButton(
                    onClick = viewModel::onConfirmDeleteEntry,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text(text = "Удалить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "«$entryName» (${DateUtils.formatRussianFullDate(target.date)}) будет безвозвратно удалена из истории и расчётов статистики.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

