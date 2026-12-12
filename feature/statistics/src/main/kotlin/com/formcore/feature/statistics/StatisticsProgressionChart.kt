package com.formcore.feature.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ExerciseProgressPoint
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ExerciseProgressionLineChart(
    points: List<ExerciseProgressPoint>,
    metric: ExerciseProgressMetric,
    selectedIndex: Int?,
    onSelectIndex: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceCard)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ShowChart,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Text(
                    text = "Нет данных по этому упражнению",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Учитываются только завершённые тренировки с отмеченными подходами.",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    if (points.size == 1) {
        val single = points.first()
        val valNum = extractMetricValue(single, metric)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(28.dp),
                )
                Text(
                    text = "Первый результат: ${formatMetricNumber(valNum)} ${metric.unitRu}",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${single.fullDate} · ${single.sessionName}",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
                Text(
                    text = "Завершите ещё одну тренировку для построения линии прогресса",
                    color = colors.mintPrimary,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    val values = points.map { extractMetricValue(it, metric) }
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
    val midY = ((minY + rangeY * 0.5)).roundToInt()

    val xStep = if (points.size <= 5) 1 else ceil(points.size / 5.0).toInt()
    val xTickIndices = points.indices.filter { it % xStep == 0 || it == points.lastIndex }

    val mintColor = colors.mintPrimary
    val surfaceBg = colors.surfaceCard
    val gridLineColor = colors.borderSubtle
    val textPrimaryColor = colors.textPrimary

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left Y-axis labels
            Column(
                modifier = Modifier
                    .width(44.dp)
                    .fillMaxHeight()
                    .padding(top = 8.dp, bottom = 8.dp, end = 6.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End,
            ) {
                Text(
                    text = maxY.roundToInt().toString(),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle,
                )
                Text(
                    text = midY.toString(),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle,
                )
                Text(
                    text = minY.roundToInt().toString(),
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle,
                )
            }

            // Plot Canvas with touch selection
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .preventParentHorizontalSwipe()
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            val padX = 12.dp.toPx()
                            val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
                            val count = points.size
                            var nearestIdx = 0
                            var nearestDist = Float.MAX_VALUE
                            for (i in 0 until count) {
                                val px = padX + (i.toFloat() / (count - 1).coerceAtLeast(1)) * plotW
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

                // Grid lines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(padY, padY + plotH * 0.5f, baselineY).forEach { yPos ->
                    drawLine(
                        color = gridLineColor,
                        start = Offset(padX, yPos),
                        end = Offset(padX + plotW, yPos),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                // Compute coordinates
                val coords = values.mapIndexed { idx, v ->
                    val x = padX + (idx.toFloat() / (values.size - 1).coerceAtLeast(1)) * plotW
                    val yRatio = ((v - minY) / rangeY).toFloat().coerceIn(0f, 1f)
                    val y = baselineY - yRatio * plotH
                    Offset(x, y)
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
                            colors = listOf(
                                mintColor.copy(alpha = 0.30f),
                                mintColor.copy(alpha = 0.06f),
                                Color.Transparent,
                            ),
                            startY = padY,
                            endY = baselineY,
                        ),
                    )

                    drawPath(
                        path = linePath,
                        color = mintColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )

                    // Vertical guide for selected point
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

                    // Data point markers
                    coords.forEachIndexed { idx, pt ->
                        val isSelected = idx == activeIdx
                        if (isSelected) {
                            drawCircle(
                                color = mintColor.copy(alpha = 0.22f),
                                radius = 10.dp.toPx(),
                                center = pt,
                            )
                        }
                        drawCircle(
                            color = surfaceBg,
                            radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                        )
                        drawCircle(
                            color = mintColor,
                            radius = if (isSelected) 6.dp.toPx() else 4.dp.toPx(),
                            center = pt,
                            style = Stroke(width = if (isSelected) 2.5.dp.toPx() else 2.dp.toPx()),
                        )
                        drawCircle(
                            color = if (isSelected) textPrimaryColor else mintColor,
                            radius = if (isSelected) 2.5.dp.toPx() else 1.8.dp.toPx(),
                            center = pt,
                        )
                    }
                }
            }
        }

        // X-axis labels
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 44.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            xTickIndices.forEach { idx ->
                val isSelected = selectedIndex == idx
                Text(
                    text = points[idx].shortDate,
                    color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                )
            }
        }
    }
}

internal fun extractMetricValue(
    point: ExerciseProgressPoint,
    metric: ExerciseProgressMetric,
): Double = when (metric) {
    ExerciseProgressMetric.WEIGHT -> point.maxWeightKg
    ExerciseProgressMetric.ESTIMATED_1RM -> point.estimated1RMKg ?: point.maxWeightKg
    ExerciseProgressMetric.REPS -> point.maxReps.toDouble()
    ExerciseProgressMetric.VOLUME -> point.volumeKg.toDouble()
}

internal fun formatMetricNumber(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.1f", value)
    }

