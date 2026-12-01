package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.EditWorkoutSessionModalSheet
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.SharedSportSessionSheetContent
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.domain.AdaptiveLoadOverallStatus
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExercisePersonalRecordSummary
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.MuscleCategorySummary
import com.formcore.core.domain.PeriodComparisonDelta
import com.formcore.core.domain.SportPeriodSummary
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.StrengthPeriodSummary
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MuscleRecoveryStatus
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.PostWorkoutWellbeingStatus
import com.formcore.core.model.SetType
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
    requestedSubTab: StatisticsSubTab? = null,
    onConsumeRequestedSubTab: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors

    LaunchedEffect(requestedSubTab) {
        if (requestedSubTab != null) {
            viewModel.onSelectSubTab(requestedSubTab)
            onConsumeRequestedSubTab()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding(),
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
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Скрыть",
                            tint = colors.mintPrimary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { viewModel.onDismissStatusMessage() },
                        )
                    }
                }
            }

            // Segmented SubTab Switcher: Аналитика | История
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    StatisticsSubTab.entries.forEach { tab ->
                        val isSelected = tab == state.activeSubTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) colors.navActivePill else Color.Transparent)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) colors.mintGlowBorder else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp),
                                )
                                .clickable { viewModel.onSelectSubTab(tab) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.labelRu,
                                color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            )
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
                    onRequestDelete = viewModel::onRequestDeleteEntry,
                )
            }
        }
    }

    // Exercise Selector Sheet
    if (state.isExerciseSelectorSheetOpen) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissExerciseSelector,
            sheetState = sheetState,
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
            ExercisePickerSheetContent(
                exercises = state.snapshot.availableExercises,
                selectedExercise = state.selectedExerciseName,
                onSelect = viewModel::onSelectExercise,
                onDismiss = viewModel::onDismissExerciseSelector,
            )
        }
    }

    // Strength Session Detail Sheet
    state.inspectingStrengthEntry?.let { entry ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissSessionDetails,
            sheetState = sheetState,
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
            StrengthSessionDetailsSheetContent(
                entry = entry,
                onInspectExercise = viewModel::onInspectExerciseProgression,
                onEdit = { viewModel.onOpenEditStrengthSession(entry.session) },
                onDelete = { viewModel.onRequestDeleteEntry(entry) },
                onDismiss = viewModel::onDismissSessionDetails,
            )
        }
    }

    // Sport Session Detail Sheet
    state.inspectingSportEntry?.let { entry ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissSessionDetails,
            sheetState = sheetState,
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
            SportSessionDetailsSheetContent(
                entry = entry,
                onEdit = { viewModel.onOpenEditSportSession(entry.session) },
                onDelete = { viewModel.onRequestDeleteEntry(entry) },
                onDismiss = viewModel::onDismissSessionDetails,
            )
        }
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
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissEditSportSession,
            sheetState = sheetState,
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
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
    }

    // Delete Confirmation Dialog
    state.pendingDeleteEntry?.let { target ->
        val entryName = when (target) {
            is HistoryEntryItem.Strength -> target.session.name.ifBlank { "Силовая тренировка" }
            is HistoryEntryItem.Sport -> target.session.title.ifBlank { target.sportLabelRu }
        }
        AlertDialog(
            onDismissRequest = viewModel::onDismissDeleteEntry,
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = "Удалить тренировку?",
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "«$entryName» (${DateUtils.formatRussianFullDate(target.date)}) будет безвозвратно удалена из истории и расчётов статистики.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::onConfirmDeleteEntry,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text(text = "Удалить", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::onDismissDeleteEntry,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text(text = "Отмена")
                }
            },
        )
    }
}

@Composable
private fun AnalyticsSubTabContent(
    state: StatisticsUiState,
    onSelectPeriod: (StatisticsPeriod) -> Unit,
    onSelectWeeklyBar: (Int) -> Unit,
    onSelectMonthlyBar: (Int) -> Unit,
    onOpenExerciseSelector: () -> Unit,
    onSelectProgressMetric: (ExerciseProgressMetric) -> Unit,
    onSelectChartPoint: (Int) -> Unit,
    onToggleAllPersonalRecords: () -> Unit,
    onInspectExerciseProgression: (String) -> Unit,
    onToggleDetailedMuscles: () -> Unit,
    onAcceptAdaptiveRecommendation: (AdaptiveRecommendation) -> Unit,
    onDismissAdaptiveRecommendation: (AdaptiveRecommendation) -> Unit,
    onSwitchToHistory: () -> Unit,
) {
    val colors = FormTheme.colors
    val snap = state.snapshot

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!state.isLoading && !state.hasAnyCompletedData) {
            item {
                FormSurfaceCard(contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderElevated, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Text(
                            text = "Пока нет завершённых тренировок",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "После завершения первой силовой тренировки или спортивной сессии здесь появятся объём, динамика весов, PR, нагрузка мышц и адаптивные рекомендации.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
            return@LazyColumn
        }

        // Period Filter Pills
        item {
            PeriodSelectorRow(
                selected = state.selectedPeriod,
                onSelect = onSelectPeriod,
            )
        }

        // Strength Summary KPI Grid
        item {
            StrengthSummaryCard(
                period = state.selectedPeriod,
                summary = snap.strengthSummary,
                previousDelta = snap.previousPeriodComparison,
                onOpenHistory = onSwitchToHistory,
            )
        }

        // Week & Month Comparison Card
        item {
            WeekAndMonthComparisonCard(
                week = snap.weekComparison,
                month = snap.monthComparison,
            )
        }

        // Multi-Sport Load Card (strictly separate from strength tonnage)
        if (snap.sportSummary.completedSportCount > 0 || state.historyEntries.any { it is HistoryEntryItem.Sport }) {
            item {
                SportSummaryCard(
                    period = state.selectedPeriod,
                    sportSummary = snap.sportSummary,
                )
            }
        }

        // 8-Week Frequency & Tonnage Chart
        item {
            FormSurfaceCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Динамика по неделям",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "8 недель",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                WeeklyFrequencyBarChart(
                    bars = snap.weeklyDynamics,
                    selectedIndex = state.selectedWeeklyBarIndex,
                    onSelectBar = onSelectWeeklyBar,
                )
            }
        }

        // 6-Month Volume Chart
        item {
            FormSurfaceCard(contentPadding = 16.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Объём по месяцам",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "6 месяцев",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                MonthlyVolumeBarChart(
                    bars = snap.monthlyDynamics,
                    selectedIndex = state.selectedMonthlyBarIndex,
                    onSelectBar = onSelectMonthlyBar,
                )
            }
        }

        // Exercise Working Weight & 1RM Progression Card
        item {
            ExerciseProgressionCard(
                selectedExerciseName = state.selectedExerciseName,
                isBodyweightOnly = state.selectedExerciseBodyweightOnly,
                selectedMetric = state.selectedProgressMetric,
                points = state.exerciseProgression,
                selectedPointIndex = state.selectedChartPointIndex,
                hasAvailableExercises = snap.availableExercises.isNotEmpty(),
                onOpenExerciseSelector = onOpenExerciseSelector,
                onSelectMetric = onSelectProgressMetric,
                onSelectPoint = onSelectChartPoint,
            )
        }

        // Personal Records Card
        item {
            PersonalRecordsCard(
                records = snap.personalRecords,
                showAll = state.showAllPersonalRecords,
                onToggleShowAll = onToggleAllPersonalRecords,
                onInspectExercise = onInspectExerciseProgression,
            )
        }

        // Muscle Distribution & Recovery Card
        item {
            MuscleDistributionCard(
                period = state.selectedPeriod,
                categories = snap.muscleCategorySummaries,
                detailedMuscles = snap.detailedMuscleStats,
                showDetailed = state.showDetailedMuscles,
                onToggleDetailed = onToggleDetailedMuscles,
            )
        }

        // Adaptive Load & Post-Workout Wellbeing Card
        state.adaptiveAnalysis?.let { analysis ->
            item {
                AdaptiveAnalyticsSection(
                    analysis = analysis,
                    history = state.adaptiveHistory,
                    onAccept = onAcceptAdaptiveRecommendation,
                    onDismiss = onDismissAdaptiveRecommendation,
                )
            }
        }
    }
}

@Composable
private fun PeriodSelectorRow(
    selected: StatisticsPeriod,
    onSelect: (StatisticsPeriod) -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatisticsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) colors.navActivePill else colors.surfaceCard,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(period) },
            ) {
                Text(
                    text = period.labelRu,
                    color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun StrengthSummaryCard(
    period: StatisticsPeriod,
    summary: StrengthPeriodSummary,
    previousDelta: PeriodComparisonDelta?,
    onOpenHistory: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Силовая статистика",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Период: ${period.labelRu} · без незавершённых и пропущенных",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
            val volumeDiffPct = previousDelta?.volumeDiffPercent
            if (volumeDiffPct != null) {
                DeltaBadge(percent = volumeDiffPct)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Row 1: Workouts + Volume
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KpiStatTile(
                label = "Тренировок",
                valueText = summary.completedWorkoutsCount.toString(),
                subText = "${summary.workoutsPerWeek} тр./нед",
                accent = true,
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Общий объём",
                valueText = formatVolumeHuman(summary.totalVolumeKg),
                subText = "${formatIntegerRu(summary.totalVolumeKg)} кг",
                accent = true,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Row 2: Sets + Reps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KpiStatTile(
                label = "Подходов",
                valueText = formatIntegerRu(summary.completedSetsCount),
                subText = "выполнено",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Повторений",
                valueText = formatIntegerRu(summary.completedRepsCount),
                subText = "в рабочих и размин.",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Row 3: Duration + PRs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KpiStatTile(
                label = "Длительность",
                valueText = formatDurationRu(summary.totalDurationMinutes),
                subText = if (summary.avgDurationMinutes > 0) "ср. ${summary.avgDurationMinutes} мин" else "нет данных",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Новых PR",
                valueText = summary.personalRecordsEarnedCount.toString(),
                subText = "открыть журнал →",
                onClick = onOpenHistory,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun KpiStatTile(
    label: String,
    valueText: String,
    subText: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, if (accent) colors.mintGlowBorder else colors.borderSubtle),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = valueText,
                color = if (accent) colors.mintPrimary else colors.textPrimary,
                fontSize = 18.sp,
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Black),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subText,
                color = colors.textMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DeltaBadge(percent: Int) {
    val colors = FormTheme.colors
    val isPositive = percent >= 0
    val sign = if (percent > 0) "+" else ""
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isPositive) colors.inspectorCompletedBg else colors.inspectorSkippedBg,
        border = BorderStroke(
            1.dp,
            if (isPositive) colors.inspectorCompletedBorder else colors.inspectorSkippedBorder,
        ),
    ) {
        Text(
            text = "$sign$percent% к прошл.",
            color = if (isPositive) colors.mintPrimary else colors.inspectorSkippedText,
            fontSize = 10.sp,
            style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun WeekAndMonthComparisonCard(
    week: PeriodComparisonDelta,
    month: PeriodComparisonDelta,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Text(
            text = "Сравнение периодов",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ComparisonDeltaTile(
                title = "Эта неделя",
                delta = week,
                modifier = Modifier.weight(1f),
            )
            ComparisonDeltaTile(
                title = "Этот месяц",
                delta = month,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ComparisonDeltaTile(
    title: String,
    delta: PeriodComparisonDelta,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val diffSign = if (delta.workoutsDiff > 0) "+" else ""
    val volPct = delta.volumeDiffPercent
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (volPct != null) {
                    val sign = if (volPct > 0) "+" else ""
                    Text(
                        text = "$sign$volPct%",
                        color = if (volPct >= 0) colors.mintPrimary else colors.inspectorSkippedText,
                        fontSize = 11.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
            Text(
                text = formatVolumeHuman(delta.currentVolumeKg),
                color = colors.textPrimary,
                fontSize = 17.sp,
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Black),
            )
            Text(
                text = "${delta.currentWorkoutsCount} тр. (${diffSign}${delta.workoutsDiff} к прошл.)",
                color = colors.textMuted,
                fontSize = 10.sp,
                style = TabularMetricStyle,
            )
            Text(
                text = "Прошл.: ${formatVolumeHuman(delta.previousVolumeKg)} · ${delta.previousWorkoutsCount} тр.",
                color = colors.textSecondary,
                fontSize = 10.sp,
                style = TabularMetricStyle,
            )
        }
    }
}

@Composable
private fun SportSummaryCard(
    period: StatisticsPeriod,
    sportSummary: SportPeriodSummary,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Мультиспорт · ${period.labelRu}",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Нагрузка в у.е., не смешивается с силовым тоннажем",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = colors.sportActionBg,
                border = BorderStroke(1.dp, colors.sportActionBorder),
            ) {
                Text(
                    text = "${sportSummary.totalLoadUnits} у.е.",
                    color = colors.mintPrimary,
                    fontSize = 11.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            KpiStatTile(
                label = "Сессий спорта",
                valueText = sportSummary.completedSportCount.toString(),
                subText = "завершено",
                modifier = Modifier.weight(1f),
            )
            KpiStatTile(
                label = "Активное время",
                valueText = formatDurationRu(sportSummary.totalDurationMinutes),
                subText = "${sportSummary.totalLoadUnits} ед. нагрузки",
                modifier = Modifier.weight(1f),
            )
        }

        if (sportSummary.breakdown.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sportSummary.breakdown.forEach { item ->
                    val sportColor = Color(SportDefinitions.of(item.sportType).colorHex)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = statisticsSportTypeIcon(item.sportType),
                                    contentDescription = null,
                                    tint = sportColor,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = item.labelRu,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "${item.sessionsCount} тр. · ${item.totalMinutes} мин · ${item.normalizedUnits} у.е. (${item.sharePercent}%)",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                style = TabularMetricStyle,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(CircleShape)
                                .background(colors.borderSubtle),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((item.sharePercent / 100f).coerceIn(0.05f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(sportColor),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseProgressionCard(
    selectedExerciseName: String?,
    isBodyweightOnly: Boolean,
    selectedMetric: ExerciseProgressMetric,
    points: List<ExerciseProgressPoint>,
    selectedPointIndex: Int?,
    hasAvailableExercises: Boolean,
    onOpenExerciseSelector: () -> Unit,
    onSelectMetric: (ExerciseProgressMetric) -> Unit,
    onSelectPoint: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Прогрессия упражнения",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = "Динамика рабочего веса, 1ПМ и объёма",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Exercise picker button
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderElevated),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = hasAvailableExercises) { onOpenExerciseSelector() },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FitnessCenter,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = selectedExerciseName ?: "Нет доступных упражнений",
                        color = if (selectedExerciseName != null) colors.textPrimary else colors.textSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hasAvailableExercises) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Выбрать упражнение",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        // Metric filter chips
        val availableMetrics = remember(isBodyweightOnly) {
            if (isBodyweightOnly) {
                listOf(ExerciseProgressMetric.REPS, ExerciseProgressMetric.VOLUME)
            } else {
                ExerciseProgressMetric.entries
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            availableMetrics.forEach { metric ->
                val isSelected = metric == selectedMetric
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) colors.navActivePill else colors.surfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectMetric(metric) },
                ) {
                    Text(
                        text = metric.labelRu,
                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // KPI strip when points exist
        if (points.isNotEmpty()) {
            val metricValues = points.map { extractMetricValue(it, selectedMetric) }
            val bestVal = metricValues.maxOrNull() ?: 0.0
            val lastVal = metricValues.last()
            val firstVal = metricValues.first()
            val diffVal = lastVal - firstVal
            val diffSign = if (diffVal > 0) "+" else ""

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniMetricPill(
                    label = "Лучшее",
                    value = "${formatMetricNumber(bestVal)} ${selectedMetric.unitRu}",
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Последнее",
                    value = "${formatMetricNumber(lastVal)} ${selectedMetric.unitRu}",
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Прирост",
                    value = "$diffSign${formatMetricNumber(diffVal)} ${selectedMetric.unitRu}",
                    positive = diffVal >= 0.0,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        ExerciseProgressionLineChart(
            points = points,
            metric = selectedMetric,
            selectedIndex = selectedPointIndex,
            onSelectIndex = onSelectPoint,
        )

        // Selected point set details
        val activePoint = selectedPointIndex?.let { points.getOrNull(it) }
        if (activePoint != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${DateUtils.formatRussianFullDate(activePoint.fullDate)} · ${activePoint.sessionName}",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                    )
                    Text(
                        text = "${activePoint.volumeKg} кг",
                        color = colors.mintPrimary,
                        fontSize = 11.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                }

                activePoint.setsDetails.forEach { st ->
                    val weightText = when {
                        isBodyweightOnly || (st.isBodyweight && st.weightKg <= 0.0) -> "Собств. вес"
                        st.isBodyweight && st.weightKg > 0.0 -> "СВ + ${formatWeightKgClean(st.weightKg)} кг"
                        else -> "${formatWeightKgClean(st.weightKg)} кг"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Подход #${st.setNumber}" + if (st.setType == SetType.WARMUP) " (разм.)" else "",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            style = TabularMetricStyle,
                        )
                        Text(
                            text = buildString {
                                append("$weightText × ${st.reps}")
                                if (st.rir != null) append(" · RIR ${st.rir}")
                            },
                            color = colors.textPrimary,
                            fontSize = 11.sp,
                            style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    positive: Boolean? = null,
) {
    val colors = FormTheme.colors
    val valColor = when {
        highlight -> colors.mintPrimary
        positive == true -> colors.mintPrimary
        positive == false -> colors.inspectorSkippedText
        else -> colors.textPrimary
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
        )
        Text(
            text = value,
            color = valColor,
            fontSize = 12.sp,
            style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PersonalRecordsCard(
    records: List<ExercisePersonalRecordSummary>,
    showAll: Boolean,
    onToggleShowAll: () -> Unit,
    onInspectExercise: (String) -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Личные рекорды (PR)",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Text(
                text = "${records.size} упр.",
                color = colors.textSecondary,
                fontSize = 11.sp,
                style = TabularMetricStyle,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (records.isEmpty()) {
            Text(
                text = "Личные рекорды автоматически фиксируются по завершённым подходам с весом или повторениями.",
                color = colors.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
        } else {
            val visible = if (showAll) records else records.take(5)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                visible.forEach { pr ->
                    val muscleLabel = pr.primaryMuscle?.let { MuscleDefinitions.ALL[it]?.nameRu }
                    val bestWeightKg = pr.bestWeightKg
                    val mainValue = when {
                        pr.isBodyweightOnly || bestWeightKg == null -> "${pr.bestReps} повт."
                        else -> "${formatWeightKgClean(bestWeightKg)} кг × ${pr.bestRepsAtWeight}"
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (pr.latestPrBadge != null) colors.mintGlowBorder else colors.borderSubtle,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onInspectExercise(pr.exerciseName) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = pr.exerciseName,
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        if (!muscleLabel.isNullOrBlank()) {
                                            append(muscleLabel)
                                            append(" · ")
                                        }
                                        append(pr.recordDate)
                                    },
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = mainValue,
                                    color = colors.mintPrimary,
                                    fontSize = 13.sp,
                                    style = TabularMetricStyle.copy(fontWeight = FontWeight.ExtraBold),
                                )
                                val estimated1RMKg = pr.estimated1RMKg
                                if (estimated1RMKg != null) {
                                    Text(
                                        text = "1ПМ ≈ ${formatWeightKgClean(estimated1RMKg)} кг",
                                        color = colors.textMuted,
                                        fontSize = 10.sp,
                                        style = TabularMetricStyle,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (records.size > 5) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onToggleShowAll() }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (showAll) "Свернуть рекорды" else "Показать все (${records.size})",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showAll) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MuscleDistributionCard(
    period: StatisticsPeriod,
    categories: List<MuscleCategorySummary>,
    detailedMuscles: List<MuscleLoadStats>,
    showDetailed: Boolean,
    onToggleDetailed: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Text(
            text = "Статистика по мышцам · ${period.labelRu}",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Доля тоннажа по крупным зонам и статус восстановления",
            color = colors.textSecondary,
            fontSize = 11.sp,
        )

        Spacer(modifier = Modifier.height(10.dp))

        val activeCategories = categories.filter { it.totalSets > 0 || it.totalVolumeKg > 0 }
        if (activeCategories.isEmpty()) {
            Text(
                text = "Нет зафиксированной мышечной нагрузки за выбранный период.",
                color = colors.textSecondary,
                fontSize = 12.sp,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                activeCategories.forEach { cat ->
                    val statusColor = when (cat.status) {
                        MuscleRecoveryStatus.FATIGUED -> colors.inspectorSkippedText
                        MuscleRecoveryStatus.RECOVERING -> colors.warning
                        MuscleRecoveryStatus.RECOVERED -> colors.mintPrimary
                    }
                    val statusLabel = when (cat.status) {
                        MuscleRecoveryStatus.FATIGUED -> "Утомлена"
                        MuscleRecoveryStatus.RECOVERING -> "Восст."
                        MuscleRecoveryStatus.RECOVERED -> "Готова"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = cat.nameRu,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$statusLabel · ${cat.sharePercent}%",
                                color = statusColor,
                                fontSize = 11.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.borderSubtle),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((cat.sharePercent / 100f).coerceIn(0.04f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(colors.mintPrimary),
                            )
                        }
                        Text(
                            text = "${cat.totalSets} подх. · ${formatVolumeHuman(cat.totalVolumeKg)} · ${cat.distinctExercisesCount} упр.",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            style = TabularMetricStyle,
                        )
                    }
                }
            }
        }

        if (detailedMuscles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleDetailed() }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (showDetailed) "Скрыть детализацию" else "Детализация по мышцам (${detailedMuscles.size})",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (showDetailed) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }

            if (showDetailed) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    detailedMuscles.forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stat.nameRu,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${stat.setsCount} подх. · ${stat.recentWorkoutsCount} тр.",
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    style = TabularMetricStyle,
                                )
                            }
                            Text(
                                text = "${stat.percent}% · ${formatVolumeHuman(stat.weeklyTonnageKg)}",
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdaptiveAnalyticsSection(
    analysis: AdaptiveLoadAnalysis,
    history: List<AdaptiveRecommendationHistoryEntry>,
    onAccept: (AdaptiveRecommendation) -> Unit,
    onDismiss: (AdaptiveRecommendation) -> Unit,
) {
    val colors = FormTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormSurfaceCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Адаптивная нагрузка и самочувствие",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                val statusLabel = when (analysis.status) {
                    AdaptiveLoadOverallStatus.PAIN_OR_SEVERE_FATIGUE -> "Боль / усталость"
                    AdaptiveLoadOverallStatus.FATIGUE_WARNING -> "Снижение тонуса"
                    AdaptiveLoadOverallStatus.OVERLOAD_WARNING -> "Высокая нагрузка"
                    AdaptiveLoadOverallStatus.NON_TRAINING_FATIGUE -> "Внетрениров. фон"
                    AdaptiveLoadOverallStatus.RECOVERING_POSITIVE -> "Восстановление"
                    AdaptiveLoadOverallStatus.STABLE_NORMAL -> "Стабильно"
                    AdaptiveLoadOverallStatus.INSUFFICIENT_DATA -> "Сбор данных"
                }
                val isAlert = analysis.status == AdaptiveLoadOverallStatus.PAIN_OR_SEVERE_FATIGUE ||
                    analysis.status == AdaptiveLoadOverallStatus.FATIGUE_WARNING ||
                    analysis.status == AdaptiveLoadOverallStatus.OVERLOAD_WARNING
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAlert) colors.inspectorSkippedBg else colors.inspectorCompletedBg,
                    border = BorderStroke(
                        1.dp,
                        if (isAlert) colors.inspectorSkippedBorder else colors.inspectorCompletedBorder,
                    ),
                ) {
                    Text(
                        text = statusLabel,
                        color = if (isAlert) colors.inspectorSkippedText else colors.mintPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = analysis.summaryMessage,
                color = colors.textBodyAlt,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniMetricPill(
                    label = "Ср. оценка",
                    value = analysis.averageWellbeingScore?.let {
                        "${String.format(Locale.US, "%.1f", it)} / 5"
                    } ?: "—",
                    highlight = (analysis.averageWellbeingScore ?: 0.0) >= 4.0,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Низких (1–2)",
                    value = analysis.lowRatingSessionsCount.toString(),
                    positive = analysis.lowRatingSessionsCount == 0,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Нагрузка 7д",
                    value = "${analysis.load7dUnits} у.е.",
                    modifier = Modifier.weight(1f),
                )
            }

            if (analysis.wellbeingSeries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Последние оценки после тренировок",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                WellbeingMiniBarChart(points = analysis.wellbeingSeries)
            }

            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = colors.borderSubtle)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "История решений по нагрузке (${history.size})",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    history.sortedByDescending { it.decidedAt }.take(4).forEach { entry ->
                        val accepted = entry.status == AdaptiveRecommendationDecisionStatus.ACCEPTED
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = entry.title,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.appliedDetails ?: entry.decidedDate,
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (accepted) "Принято" else "Отклонено",
                                color = if (accepted) colors.mintPrimary else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        analysis.activeRecommendation?.let { rec ->
            StatisticsAdaptiveBanner(
                recommendation = rec,
                onAccept = onAccept,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun StatisticsAdaptiveBanner(
    recommendation: AdaptiveRecommendation,
    onAccept: (AdaptiveRecommendation) -> Unit,
    onDismiss: (AdaptiveRecommendation) -> Unit,
) {
    val colors = FormTheme.colors
    val isCritical = recommendation.severity == AdaptiveRecommendationSeverity.CRITICAL
    val isWarning = recommendation.severity == AdaptiveRecommendationSeverity.WARNING

    val borderColor = when {
        isCritical -> Color(0xFF5C2626)
        isWarning -> Color(0xFF4A3B18)
        else -> colors.borderElevated
    }
    val accentTint = when {
        isCritical -> Color(0xFFFCA5A5)
        isWarning -> Color(0xFFFCD34D)
        else -> colors.mintPrimary
    }
    val icon = when {
        isCritical -> Icons.Rounded.Shield
        isWarning -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Info
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f),
            ),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "АДАПТИВНАЯ РЕКОМЕНДАЦИЯ",
                        color = accentTint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        text = recommendation.title,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Text(
                text = recommendation.explanation,
                color = colors.textBodyAlt,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Text(
                text = recommendation.proposedChange,
                color = colors.mintPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormPrimaryMintButton(
                    onClick = { onAccept(recommendation) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Принять",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onDismiss(recommendation) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = colors.textBodyAlt,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Отклонить",
                            color = colors.textBodyAlt,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySubTabContent(
    state: StatisticsUiState,
    onUpdateSearch: (String) -> Unit,
    onSelectHistoryPeriod: (StatisticsPeriod) -> Unit,
    onSelectActivityFilter: (HistoryActivityFilter) -> Unit,
    onSelectSportType: (SportType?) -> Unit,
    onSelectSortOrder: (HistorySortOrder) -> Unit,
    onResetFilters: () -> Unit,
    onInspectStrength: (String) -> Unit,
    onInspectSport: (String) -> Unit,
    onEditStrength: (com.formcore.core.model.WorkoutSession) -> Unit,
    onEditSport: (com.formcore.core.model.SportSession) -> Unit,
    onRequestDelete: (HistoryEntryItem) -> Unit,
) {
    val colors = FormTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Search + Filters Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Search Bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.historySearchQuery.isEmpty()) {
                                Text(
                                    text = "Поиск по названию, программе, упражнению...",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = state.historySearchQuery,
                                onValueChange = onUpdateSearch,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                cursorBrush = SolidColor(colors.mintPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.historySearchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить поиск",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onUpdateSearch("") },
                            )
                        }
                    }
                }

                // Period Filter Pills
                PeriodSelectorRow(
                    selected = state.historyPeriod,
                    onSelect = onSelectHistoryPeriod,
                )

                // Activity Filter + Sort Order Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HistoryActivityFilter.entries.forEach { filter ->
                        val isSelected = filter == state.historyActivityFilter
                        FilterChipPill(
                            text = filter.labelRu,
                            selected = isSelected,
                            onClick = { onSelectActivityFilter(filter) },
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )

                    HistorySortOrder.entries.forEach { sortOrder ->
                        val isSelected = sortOrder == state.historySortOrder
                        FilterChipPill(
                            text = sortOrder.labelRu,
                            selected = isSelected,
                            onClick = { onSelectSortOrder(sortOrder) },
                        )
                    }
                }

                // Specific Sport Type Filter Chips
                if (state.historyActivityFilter != HistoryActivityFilter.STRENGTH &&
                    state.availableSportTypesInHistory.isNotEmpty()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.availableSportTypesInHistory.forEach { sportType ->
                            val isSelected = state.historySportTypeFilter == sportType
                            val def = SportDefinitions.of(sportType)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) colors.sportActionBg else colors.surfaceCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSelectSportType(sportType) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = statisticsSportTypeIcon(sportType),
                                        contentDescription = null,
                                        tint = Color(def.colorHex),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = def.nameRu,
                                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                // Count + Reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Найдено записей: ${state.historyEntries.size}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        style = TabularMetricStyle,
                    )
                    if (state.hasActiveHistoryFilters) {
                        Text(
                            text = "Сбросить фильтры",
                            color = colors.mintPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onResetFilters() },
                        )
                    }
                }
            }
        }

        if (state.historyEntries.isEmpty()) {
            item {
                FormSurfaceCard(contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = if (state.hasAnyCompletedData) {
                                "По выбранным фильтрам ничего не найдено"
                            } else {
                                "История тренировок пока пуста"
                            },
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (state.hasAnyCompletedData) {
                                "Измените период, тип активности или поисковый запрос."
                            } else {
                                "Завершённые силовые и спортивные тренировки появятся здесь автоматически."
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        if (state.hasActiveHistoryFilters) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Сбросить фильтры",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onResetFilters() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        } else {
            items(state.historyEntries, key = { it.id }) { entry ->
                when (entry) {
                    is HistoryEntryItem.Strength -> StrengthHistoryCard(
                        entry = entry,
                        onOpenDetails = { onInspectStrength(entry.session.id) },
                        onEdit = { onEditStrength(entry.session) },
                        onDelete = { onRequestDelete(entry) },
                    )
                    is HistoryEntryItem.Sport -> SportHistoryCard(
                        entry = entry,
                        onOpenDetails = { onInspectSport(entry.session.id) },
                        onEdit = { onEditSport(entry.session) },
                        onDelete = { onRequestDelete(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.navActivePill else colors.surfaceCard,
        border = BorderStroke(1.dp, if (selected) colors.mintGlowBorder else colors.borderSubtle),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            color = if (selected) colors.mintPrimary else colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun StrengthHistoryCard(
    entry: HistoryEntryItem.Strength,
    onOpenDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session

    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenDetails() },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Duration Squircle
            Column(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.inspectorCompletedBg)
                    .border(1.dp, colors.inspectorCompletedBorder, RoundedCornerShape(14.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = entry.durationMinutesResolved.toString(),
                    color = colors.mintPrimary,
                    fontSize = 16.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Black),
                )
                Text(
                    text = "мин",
                    color = colors.mintPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = session.name.ifBlank { "Силовая тренировка" },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Редактировать тренировку",
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить тренировку",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Text(
                    text = buildString {
                        append(DateUtils.formatRussianFullDate(session.date))
                        if (!session.programName.isNullOrBlank()) {
                            append(" · ")
                            append(session.programName)
                        }
                    },
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Metrics strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatIntegerRu(entry.computedVolumeKg)} кг",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${entry.computedSetsCount} подх.",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                    Text(
                        text = "${entry.computedRepsCount} повт.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                }

                // Badges: PR / Wellbeing / RPE
                if (session.personalRecords.isNotEmpty() || session.postWorkoutWellbeing != null || session.sessionRpe != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (session.personalRecords.isNotEmpty()) {
                            SmallInfoTag(
                                text = "PR: ${session.personalRecords.size}",
                                bg = colors.sportActionBg,
                                border = colors.sportActionBorder,
                                fg = colors.mintPrimary,
                            )
                        }
                        session.postWorkoutWellbeing?.let { score ->
                            val lbl = POST_WORKOUT_WELLBEING_LABELS[score] ?: "$score/5"
                            SmallInfoTag(
                                text = "Самочувствие: $score/5 ($lbl)",
                                bg = colors.surfaceElevated,
                                border = colors.borderSubtle,
                                fg = colors.textBodyAlt,
                            )
                        }
                        session.sessionRpe?.let { rpe ->
                            SmallInfoTag(
                                text = "RPE $rpe",
                                bg = colors.surfaceElevated,
                                border = colors.borderSubtle,
                                fg = colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SportHistoryCard(
    entry: HistoryEntryItem.Sport,
    onOpenDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session
    val sportColor = Color(entry.colorHex)

    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenDetails() },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(sportColor.copy(alpha = 0.16f))
                    .border(1.dp, sportColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = statisticsSportTypeIcon(session.sportType),
                    contentDescription = null,
                    tint = sportColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = session.title.ifBlank { entry.sportLabelRu },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Редактировать активность",
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить активность",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Text(
                    text = "${DateUtils.formatRussianFullDate(session.date)} · ${entry.sportLabelRu}",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${entry.durationMinutesResolved} мин",
                        color = sportColor,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${entry.loadUnitsResolved} у.е.",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = session.rpe?.let { "RPE $it" } ?: session.intensity.labelRu(),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallInfoTag(
    text: String,
    bg: Color,
    border: Color,
    fg: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ExercisePickerSheetContent(
    exercises: List<String>,
    selectedExercise: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var search by rememberSaveable { mutableStateOf("") }
    val filtered = remember(exercises, search) {
        if (search.isBlank()) {
            exercises
        } else {
            val q = search.trim().lowercase()
            exercises.filter { it.lowercase().contains(q) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Выбор упражнения",
                color = colors.emeraldTextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    tint = colors.emeraldTextSecondary,
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.emeraldInset,
            border = BorderStroke(1.dp, colors.emeraldBorder),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.emeraldSubCaption,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (search.isEmpty()) {
                        Text(
                            text = "Найти упражнение...",
                            color = colors.emeraldSubCaption,
                            fontSize = 13.sp,
                        )
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = TextStyle(color = colors.emeraldTextPrimary, fontSize = 13.sp),
                        cursorBrush = SolidColor(colors.mintPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(filtered, key = { it }) { name ->
                val isSelected = name.equals(selectedExercise, ignoreCase = true)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) colors.navActivePill else colors.emeraldCardTop,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) colors.mintGlowBorder else colors.emeraldBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(name) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = name,
                            color = if (isSelected) colors.mintPrimary else colors.emeraldTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun StrengthSessionDetailsSheetContent(
    entry: HistoryEntryItem.Strength,
    onInspectExercise: (String) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session
    val durationFormatted = if (entry.durationSecondsResolved > 0) {
        val m = entry.durationSecondsResolved / 60
        val s = entry.durationSecondsResolved % 60
        if (m >= 60) {
            "${m / 60} ч ${m % 60} мин"
        } else {
            "$m:${s.toString().padStart(2, '0')}"
        }
    } else {
        "${entry.durationMinutesResolved} мин"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Sheet Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = session.name.ifBlank { "Силовая тренировка" },
                    color = colors.emeraldTextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = buildString {
                        append(DateUtils.formatRussianFullDate(session.date))
                        if (session.startTime.isNotBlank()) append(" · ${session.startTime}")
                        if (!session.programName.isNullOrBlank()) append(" · ${session.programName}")
                    },
                    color = colors.emeraldSubCaption,
                    fontSize = 12.sp,
                )
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Редактировать",
                        tint = colors.mintPrimary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить",
                        tint = colors.danger,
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
        }

        // Summary KPIs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniMetricPill(
                label = "Объём",
                value = "${formatIntegerRu(entry.computedVolumeKg)} кг",
                highlight = true,
                modifier = Modifier.weight(1f),
            )
            MiniMetricPill(
                label = "Подходы / Повт.",
                value = "${entry.computedSetsCount} / ${entry.computedRepsCount}",
                modifier = Modifier.weight(1f),
            )
            MiniMetricPill(
                label = "Время",
                value = durationFormatted,
                modifier = Modifier.weight(1f),
            )
        }

        // Athlete context (BW, RPE, Wellbeing)
        if (session.bodyWeightKgAtWorkout != null || session.sessionRpe != null || session.postWorkoutWellbeing != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                session.bodyWeightKgAtWorkout?.takeIf { it > 0.0 }?.let { bw ->
                    SmallInfoTag(
                        text = "Вес тела: ${formatWeightKgClean(bw)} кг",
                        bg = colors.emeraldCardTop,
                        border = colors.emeraldBorder,
                        fg = colors.emeraldTextSecondary,
                    )
                }
                session.sessionRpe?.let { rpe ->
                    SmallInfoTag(
                        text = "RPE сессии: $rpe/10",
                        bg = colors.emeraldCardTop,
                        border = colors.emeraldBorder,
                        fg = colors.emeraldTextSecondary,
                    )
                }
                if (session.postWorkoutWellbeingStatus == PostWorkoutWellbeingStatus.RATED &&
                    session.postWorkoutWellbeing != null
                ) {
                    val sc = session.postWorkoutWellbeing!!
                    SmallInfoTag(
                        text = "Самочувствие: $sc/5 (${POST_WORKOUT_WELLBEING_LABELS[sc].orEmpty()})",
                        bg = colors.sportActionBg,
                        border = colors.sportActionBorder,
                        fg = colors.mintPrimary,
                    )
                }
            }
        }

        // Personal Records Earned
        if (session.personalRecords.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.sportActionBg)
                    .border(1.dp, colors.sportActionBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Личные рекорды в этой тренировке",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                session.personalRecords.forEach { pr ->
                    val wLabel = pr.weightKg?.takeIf { it > 0.0 }?.let { "${formatWeightKgClean(it)} кг × " } ?: ""
                    Text(
                        text = "• ${pr.exerciseName}: $wLabel${pr.reps} повт.",
                        color = colors.emeraldTextPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                }
            }
        }

        // Notes
        session.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.emeraldCardTop)
                    .border(1.dp, colors.emeraldBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "Заметка к тренировке",
                    color = colors.emeraldSubCaption,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = notes,
                    color = colors.emeraldTextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }

        // Exercises & Sets breakdown
        session.exercises.forEach { ex ->
            val muscleName = MuscleDefinitions.ALL[ex.targetMuscle]?.nameRu ?: ex.targetMuscle.rawKey
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.emeraldCardTop)
                    .border(1.dp, colors.emeraldBorder, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ex.name,
                            color = colors.emeraldTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (ex.skipped == true) "$muscleName · Пропущено" else muscleName,
                            color = if (ex.skipped == true) colors.inspectorSkippedText else colors.emeraldSubCaption,
                            fontSize = 11.sp,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.navActivePill,
                        border = BorderStroke(1.dp, colors.mintGlowBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onInspectExercise(ex.name) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "График",
                                color = colors.mintPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                ex.sets.forEachIndexed { idx, st ->
                    val setNum = if (st.setNumber > 0) st.setNumber else idx + 1
                    val w = st.weightKg ?: 0.0
                    val weightText = when {
                        ex.isBodyweight && w > 0.0 -> "СВ + ${formatWeightKgClean(w)} кг"
                        ex.isBodyweight -> "Собств. вес"
                        w > 0.0 -> "${formatWeightKgClean(w)} кг"
                        else -> "0 кг"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (st.completed) colors.emeraldInset else colors.surfaceElevated.copy(alpha = 0.5f),
                            )
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "#$setNum",
                                color = if (st.completed) colors.mintPrimary else colors.textSecondary,
                                fontSize = 11.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                            )
                            if (st.setType == SetType.WARMUP) {
                                Text(
                                    text = "Разминка",
                                    color = colors.warning,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Text(
                            text = buildString {
                                append("$weightText × ${st.reps}")
                                if (st.rir != null) append(" · RIR ${st.rir}")
                                if (!st.completed) append(" (не отм.)")
                            },
                            color = if (st.completed) colors.emeraldTextPrimary else colors.textSecondary,
                            fontSize = 12.sp,
                            style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    st.note?.takeIf { it.isNotBlank() }?.let { setNote ->
                        Text(
                            text = "↳ $setNote",
                            color = colors.emeraldSubCaption,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(start = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SportSessionDetailsSheetContent(
    entry: HistoryEntryItem.Sport,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session
    val def = SportDefinitions.of(session.sportType)
    val sportColor = Color(entry.colorHex)
    val muscles = if (session.manualMuscles.isNotEmpty()) {
        session.manualMuscles
    } else {
        def.primaryMuscles
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(sportColor.copy(alpha = 0.16f))
                        .border(1.dp, sportColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = statisticsSportTypeIcon(session.sportType),
                        contentDescription = null,
                        tint = sportColor,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column {
                    Text(
                        text = session.title.ifBlank { entry.sportLabelRu },
                        color = colors.emeraldTextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "${DateUtils.formatRussianFullDate(session.date)} · ${entry.sportLabelRu}",
                        color = colors.emeraldSubCaption,
                        fontSize = 12.sp,
                    )
                }
            }

            Row {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Редактировать",
                        tint = colors.mintPrimary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Удалить",
                        tint = colors.danger,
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
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MiniMetricPill(
                label = "Длительность",
                value = "${entry.durationMinutesResolved} мин",
                highlight = true,
                modifier = Modifier.weight(1f),
            )
            MiniMetricPill(
                label = "Нагрузка",
                value = "${entry.loadUnitsResolved} у.е.",
                modifier = Modifier.weight(1f),
            )
            MiniMetricPill(
                label = "Интенсивность",
                value = session.rpe?.let { "RPE $it/10" } ?: session.intensity.labelRu(),
                modifier = Modifier.weight(1f),
            )
        }

        if (muscles.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.emeraldCardTop)
                    .border(1.dp, colors.emeraldBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Задействованные мышцы",
                    color = colors.emeraldSubCaption,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = muscles.mapNotNull { MuscleDefinitions.ALL[it]?.nameRu }.joinToString(" · "),
                    color = colors.emeraldTextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        session.notes?.takeIf { it.isNotBlank() }?.let { notes ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.emeraldCardTop)
                    .border(1.dp, colors.emeraldBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "Заметка",
                    color = colors.emeraldSubCaption,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = notes,
                    color = colors.emeraldTextPrimary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

private fun statisticsSportTypeIcon(sportType: SportType): ImageVector = when (sportType) {
    SportType.STRENGTH -> Icons.Rounded.FitnessCenter
    SportType.BOXING -> Icons.Rounded.SportsMma
    SportType.BASKETBALL -> Icons.Rounded.SportsBasketball
    SportType.RUNNING -> Icons.Rounded.DirectionsRun
    SportType.CYCLING -> Icons.Rounded.DirectionsBike
    SportType.SWIMMING -> Icons.Rounded.Pool
    SportType.REST -> Icons.Rounded.Bedtime
    SportType.OTHER_SPORT -> Icons.Rounded.Bolt
}

private fun formatIntegerRu(value: Int): String =
    NumberFormat.getIntegerInstance(Locale("ru", "RU")).format(value)

private fun formatVolumeHuman(kg: Int): String = when {
    kg >= 1000 -> String.format(Locale.US, "%.1f т", kg / 1000.0)
    else -> "$kg кг"
}

private fun formatDurationRu(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0 мин"
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (hours > 0) "${hours} ч ${mins} мин" else "$mins мин"
}

private fun formatWeightKgClean(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
