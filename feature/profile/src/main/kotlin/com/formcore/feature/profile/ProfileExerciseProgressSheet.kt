package com.formcore.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.ExerciseProgressKpiStats
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.model.WeightUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileExerciseProgressSheet(
    liftSummary: ProfileLiftProgressionSummary,
    metric: ExerciseProgressMetric,
    selectedPointIndex: Int?,
    kpiStats: ExerciseProgressKpiStats?,
    weightUnit: WeightUnit,
    onSelectMetric: (ExerciseProgressMetric) -> Unit,
    onSelectPoint: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val points = liftSummary.points
    val activePoint = selectedPointIndex?.let { points.getOrNull(it) } ?: points.lastOrNull()
    val unitLabel = when (metric) {
        ExerciseProgressMetric.REPS -> "повт"
        ExerciseProgressMetric.WEIGHT,
        ExerciseProgressMetric.ESTIMATED_1RM,
        ExerciseProgressMetric.VOLUME -> ProfileEngine.weightUnitLabelRu(weightUnit)
    }

    val availableMetrics = if (liftSummary.useRepsChart) {
        listOf(ExerciseProgressMetric.REPS, ExerciseProgressMetric.VOLUME)
    } else {
        listOf(ExerciseProgressMetric.WEIGHT, ExerciseProgressMetric.REPS, ExerciseProgressMetric.VOLUME)
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = liftSummary.lift.exerciseNameRu,
        subtitle = "Прогресс по завершённым тренировкам",
        leadingIcon = Icons.Rounded.ShowChart,
        size = FormCardSheetSize.MEDIUM,
        footer = null,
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                availableMetrics.forEach { m ->
                    val label = when (m) {
                        ExerciseProgressMetric.WEIGHT -> "Макс. вес"
                        ExerciseProgressMetric.REPS -> "Повт."
                        ExerciseProgressMetric.VOLUME -> "Объём"
                        ExerciseProgressMetric.ESTIMATED_1RM -> "1ПМ"
                    }
                    FormChoiceChip(
                        label = label,
                        selected = m == metric,
                        onClick = { onSelectMetric(m) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // KPI Strip
            if (kpiStats != null) {
                fun formatKpiVal(raw: Double): String = when (metric) {
                    ExerciseProgressMetric.REPS -> raw.roundToInt().toString()
                    else -> ProfileEngine.formatWeight(raw, weightUnit)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ProgressKpiMiniCard(
                        title = "Рекорд (PR)",
                        value = "${formatKpiVal(kpiStats.bestValue)} $unitLabel",
                        icon = Icons.Rounded.EmojiEvents,
                        tint = colors.warning,
                        modifier = Modifier.weight(1f),
                    )
                    ProgressKpiMiniCard(
                        title = "Последний",
                        value = "${formatKpiVal(kpiStats.lastValue)} $unitLabel",
                        icon = Icons.Rounded.ShowChart,
                        tint = colors.mintPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    val deltaVal = kpiStats.delta
                    val deltaText = when {
                        deltaVal == null -> "База"
                        deltaVal > 0.0 -> "+${formatKpiVal(deltaVal)} $unitLabel"
                        deltaVal < 0.0 -> "${formatKpiVal(deltaVal)} $unitLabel"
                        else -> "0 $unitLabel"
                    }
                    val deltaTint = when {
                        deltaVal == null -> colors.textSecondary
                        deltaVal > 0.0 -> colors.mintPrimary
                        deltaVal < 0.0 -> colors.inspectorSkippedText
                        else -> colors.textSecondary
                    }
                    val deltaIcon = when {
                        deltaVal != null && deltaVal > 0.0 -> Icons.Rounded.ArrowUpward
                        deltaVal != null && deltaVal < 0.0 -> Icons.Rounded.ArrowDownward
                        else -> Icons.Rounded.Remove
                    }
                    ProgressKpiMiniCard(
                        title = "Динамика (Δ)",
                        value = deltaText,
                        icon = deltaIcon,
                        tint = deltaTint,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Interactive Chart
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${metric.labelRu} ($unitLabel)",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${points.size} тренировок",
                            color = colors.mintPrimary,
                            style = TabularMetricStyle.copy(fontSize = 11.sp),
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    when {
                        points.isEmpty() -> {
                            FormInlineEmptyState(
                                title = "Нет данных для графика",
                                subtitle = "Учитываются только завершённые тренировки",
                            )
                        }
                        points.size == 1 -> {
                            val pt = points.first()
                            val singleVal = extractPointValue(pt, metric, weightUnit)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = "Первый результат: ${formatPointNumber(singleVal)} $unitLabel",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "${pt.fullDate} · ${pt.sessionName}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        else -> {
                            ProfileInteractiveLineChart(
                                points = points,
                                metric = metric,
                                weightUnit = weightUnit,
                                selectedIndex = selectedPointIndex,
                                onSelectIndex = onSelectPoint,
                            )
                        }
                    }
                }
            }

            // Selected Session Set Breakdown
            if (activePoint != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Выбранная тренировка",
                                    color = colors.mintPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = activePoint.sessionName,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = activePoint.fullDate,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                            Text(
                                text = "${formatPointNumber(extractPointValue(activePoint, metric, weightUnit))} $unitLabel",
                                color = colors.mintPrimary,
                                style = TabularMetricStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.ExtraBold),
                            )
                        }

                        HorizontalDivider(color = colors.borderSubtle)

                        Text(
                            text = "Выполненные сеты (${activePoint.setsCount})",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            activePoint.setsDetails.forEach { st ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = colors.surfaceCard,
                                    border = BorderStroke(1.dp, colors.borderSubtle),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = "#${st.setNumber}",
                                            color = colors.mintPrimary,
                                            style = TabularMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                        )
                                        Text(
                                            text = if (st.weightKg > 0.0) {
                                                "${ProfileEngine.formatWeight(st.weightKg, weightUnit)} ${ProfileEngine.weightUnitLabelRu(weightUnit)} × ${st.reps}"
                                            } else {
                                                "${st.reps} повт"
                                            },
                                            color = colors.textPrimary,
                                            style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = colors.borderSubtle)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Всего повторений: ${activePoint.totalReps}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                            Text(
                                text = "Тоннаж: ${ProfileEngine.formatWeight(activePoint.volumeKg.toDouble(), weightUnit)} ${ProfileEngine.weightUnitLabelRu(weightUnit)}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileInteractiveLineChart(
    points: List<ExerciseProgressPoint>,
    metric: ExerciseProgressMetric,
    weightUnit: WeightUnit,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    val values = points.map { extractPointValue(it, metric, weightUnit) }
    val rawMin = values.minOrNull() ?: 0.0
    val rawMax = values.maxOrNull() ?: 0.0
    val margin = if (rawMax == rawMin) {
        if (rawMax == 0.0) 10.0 else rawMax * 0.2
    } else {
        (rawMax - rawMin) * 0.15
    }
    val minY = max(0.0, floor(rawMin - margin))
    val maxY = ceil(rawMax + margin)
    val rangeY = (maxY - minY).takeIf { it > 0.0 } ?: 1.0
    val midY = (minY + rangeY * 0.5).roundToInt()
    val xStep = if (points.size <= 5) 1 else ceil(points.size / 5.0).toInt()
    val xTickIndices = points.indices.filter { it % xStep == 0 || it == points.lastIndex }

    val mintColor = colors.mintPrimary
    val surfaceBg = colors.surfaceCard
    val gridColor = colors.borderSubtle

    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .width(42.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
                    .padding(end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(maxY.roundToInt().toString(), color = colors.textSecondary, fontSize = 10.sp, style = TabularMetricStyle)
                Text(midY.toString(), color = colors.textSecondary, fontSize = 10.sp, style = TabularMetricStyle)
                Text(minY.roundToInt().toString(), color = colors.textSecondary, fontSize = 10.sp, style = TabularMetricStyle)
            }

            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val padX = 12.dp.toPx()
                            val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                            var nearestIdx = 0
                            var nearestDist = Float.MAX_VALUE
                            for (i in points.indices) {
                                val px = padX + (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * plotW
                                val dist = abs(offset.x - px)
                                if (dist < nearestDist) {
                                    nearestDist = dist
                                    nearestIdx = i
                                }
                            }
                            onSelectIndex(nearestIdx)
                        }
                    },
            ) {
                val padX = 12.dp.toPx()
                val padY = 12.dp.toPx()
                val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                val plotH = (size.height - padY * 2f).coerceAtLeast(1f)
                val baselineY = padY + plotH

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(padY, padY + plotH * 0.5f, baselineY).forEach { yPos ->
                    drawLine(
                        color = gridColor,
                        start = Offset(padX, yPos),
                        end = Offset(padX + plotW, yPos),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                val coords = values.mapIndexed { idx, v ->
                    val x = padX + (idx.toFloat() / (values.size - 1).coerceAtLeast(1)) * plotW
                    val yRatio = ((v - minY) / rangeY).toFloat().coerceIn(0f, 1f)
                    Offset(x, baselineY - yRatio * plotH)
                }

                if (coords.isNotEmpty()) {
                    val linePath = Path().apply {
                        moveTo(coords[0].x, coords[0].y)
                        for (i in 0 until coords.size - 1) {
                            val curr = coords[i]
                            val next = coords[i + 1]
                            val cpX = (curr.x + next.x) * 0.5f
                            cubicTo(cpX, curr.y, cpX, next.y, next.x, next.y)
                        }
                    }
                    val areaPath = Path().apply {
                        addPath(linePath)
                        lineTo(coords.last().x, baselineY)
                        lineTo(coords.first().x, baselineY)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(mintColor.copy(alpha = 0.28f), Color.Transparent),
                            startY = padY,
                            endY = baselineY,
                        ),
                    )
                    drawPath(
                        path = linePath,
                        color = mintColor,
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                    val activeIdx = selectedIndex?.takeIf { it in coords.indices }
                    if (activeIdx != null) {
                        val pt = coords[activeIdx]
                        drawLine(
                            color = mintColor.copy(alpha = 0.55f),
                            start = Offset(pt.x, pt.y),
                            end = Offset(pt.x, baselineY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f),
                        )
                    }
                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == activeIdx
                        if (isSelected) {
                            drawCircle(color = mintColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = pt)
                        }
                        drawCircle(color = surfaceBg, radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(), center = pt)
                        drawCircle(
                            color = mintColor,
                            radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 2.dp.toPx()),
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 42.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            xTickIndices.forEach { idx ->
                val isSelected = selectedIndex == idx
                Text(
                    text = points[idx].shortDate,
                    color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle.copy(fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium),
                )
            }
        }
    }
}

@Composable
private fun ProgressKpiMiniCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(13.dp))
                Text(
                    text = title,
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                color = colors.textPrimary,
                style = TabularMetricStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.ExtraBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


private fun extractPointValue(
    point: ExerciseProgressPoint,
    metric: ExerciseProgressMetric,
    unit: WeightUnit,
): Double = when (metric) {
    ExerciseProgressMetric.WEIGHT -> ProfileEngine.convertWeightForDisplay(point.maxWeightKg, unit)
    ExerciseProgressMetric.ESTIMATED_1RM ->
        ProfileEngine.convertWeightForDisplay(point.estimated1RMKg ?: point.maxWeightKg, unit)
    ExerciseProgressMetric.REPS -> point.maxReps.toDouble()
    ExerciseProgressMetric.VOLUME -> ProfileEngine.convertWeightForDisplay(point.volumeKg.toDouble(), unit)
}
