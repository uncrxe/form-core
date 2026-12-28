package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExercisePersonalRecordSummary
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.SetType
import com.formcore.core.model.effectiveType

@Composable
internal fun ExerciseProgressionCard(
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
                        imageVector = Icons.Rounded.UnfoldMore,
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
                .preventParentHorizontalSwipe()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            availableMetrics.forEach { metric ->
                val isSelected = metric == selectedMetric
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceElevated,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(11.dp))
                        .clickable { onSelectMetric(metric) },
                ) {
                    Text(
                        text = metric.labelRu,
                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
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
                    val resolvedType = st.setType.effectiveType()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = buildString {
                                append("Подход #${st.setNumber}")
                                if (resolvedType != SetType.WORKING) {
                                    append(" · ${resolvedType.labelRu}")
                                }
                            },
                            color = when (resolvedType) {
                                SetType.WARMUP -> colors.warning
                                SetType.FAILURE -> colors.danger
                                else -> colors.textSecondary
                            },
                            fontSize = 11.sp,
                            style = TabularMetricStyle,
                        )
                        Text(
                            text = buildString {
                                append("$weightText × ${st.reps}")
                                if (st.rir != null) append(" · RIR ${st.rir}")
                                if (st.rpe != null) append(" · RPE ${st.rpe}")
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
internal fun PersonalRecordsCard(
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

