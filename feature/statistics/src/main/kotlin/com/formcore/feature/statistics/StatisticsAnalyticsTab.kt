package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.PeriodComparisonDelta
import com.formcore.core.domain.SportPeriodSummary
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.domain.StrengthPeriodSummary
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.SportDefinitions

@Composable
internal fun AnalyticsSubTabContent(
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = formBottomNavContentPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!state.isLoading && !state.hasAnyCompletedData) {
            item(key = "analytics_empty", contentType = "analytics_empty") {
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
        item(key = "period_selector", contentType = "analytics_period_selector") {
            PeriodSelectorRow(
                selected = state.selectedPeriod,
                onSelect = onSelectPeriod,
            )
        }

        // Strength Summary KPI Grid
        item(key = "strength_summary", contentType = "analytics_strength_summary") {
            StrengthSummaryCard(
                period = state.selectedPeriod,
                summary = snap.strengthSummary,
                previousDelta = snap.previousPeriodComparison,
                onOpenHistory = onSwitchToHistory,
            )
        }

        // Week & Month Comparison Card
        item(key = "week_month_comparison", contentType = "analytics_comparison") {
            WeekAndMonthComparisonCard(
                week = snap.weekComparison,
                month = snap.monthComparison,
            )
        }

        // Multi-Sport Load Card (strictly separate from strength tonnage)
        if (snap.sportSummary.completedSportCount > 0 || state.historyEntries.any { it is HistoryEntryItem.Sport }) {
            item(key = "sport_summary", contentType = "analytics_sport_summary") {
                SportSummaryCard(
                    period = state.selectedPeriod,
                    sportSummary = snap.sportSummary,
                )
            }
        }

        // 8-Week Frequency & Tonnage Chart
        item(key = "weekly_chart", contentType = "analytics_bar_chart") {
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
        item(key = "monthly_chart", contentType = "analytics_bar_chart") {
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
        item(key = "exercise_progression", contentType = "analytics_exercise_progression") {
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
        item(key = "personal_records", contentType = "analytics_personal_records") {
            PersonalRecordsCard(
                records = snap.personalRecords,
                showAll = state.showAllPersonalRecords,
                onToggleShowAll = onToggleAllPersonalRecords,
                onInspectExercise = onInspectExerciseProgression,
            )
        }

        // Muscle Distribution & Recovery Card
        item(key = "muscle_distribution", contentType = "analytics_muscle_distribution") {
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
            item(key = "adaptive_analytics", contentType = "analytics_adaptive") {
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

