package com.formcore.feature.overview

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.CalendarCalculator
import com.formcore.core.domain.DateUtils
import com.formcore.core.model.AnnualCalendarData
import com.formcore.core.model.AnnualCalendarSquare
import com.formcore.core.model.HeatmapDayStatus
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import kotlin.math.floor
import kotlin.math.roundToInt

private data class CachedHeatmapCell(
    val dateStr: String,
    val status: HeatmapDayStatus,
    val isToday: Boolean,
    val topLeft: Offset,
    val highlightTopLeft: Offset,
)

@Composable
fun AnnualHeatmapCalendar(
    calendarData: AnnualCalendarData,
    monthStartColumns: Map<Int, String>,
    inspectingDay: AnnualCalendarSquare?,
    sportSessions: List<SportSession>,
    isMotionReduced: Boolean,
    onDayTapped: (AnnualCalendarSquare) -> Unit,
    onDismissInspector: () -> Unit,
    onOpenDayDetails: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val completedCount = calendarData.completedWorkoutsCount

    val columnsCount = remember(calendarData.squares) {
        (calendarData.squares.maxOfOrNull { it.weekIndex } ?: 52) + 1
    }

    val squareLookup = remember(calendarData.squares) {
        calendarData.squares.associateBy { it.weekIndex to it.dayOfWeekIndex }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FormSurfaceCard(contentPadding = 14.dp) {
            // Header: Year left, real completed workouts count right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = calendarData.year.toString(),
                    color = colors.textPrimary,
                    fontSize = 24.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AnimatedCountText(
                        value = completedCount,
                        color = colors.mintPrimary,
                        style = TabularMetricStyle.copy(
                            fontSize = 22.sp,
                            lineHeight = 24.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Text(
                        text = CalendarCalculator.getWorkoutsPluralRu(completedCount).uppercase(),
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Month Labels + Heatmap Grid rendered cleanly without layout overflow
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val density = LocalDensity.current
                val totalWidthPx = with(density) { maxWidth.toPx() }
                val gapPx = with(density) { 1.5.dp.toPx() }
                val cellSizePx = ((totalWidthPx - gapPx * (columnsCount - 1)) / columnsCount)
                    .coerceAtLeast(3f)
                val gridHeightDp = with(density) { (cellSizePx * 7f + gapPx * 6f).toDp() }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Month label strip positioned directly above month start week index
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp),
                    ) {
                        monthStartColumns.forEach { (weekIdx, monthLabel) ->
                            val xOffsetPx = (weekIdx * (cellSizePx + gapPx))
                                .coerceAtMost((totalWidthPx - with(density) { 26.dp.toPx() }).coerceAtLeast(0f))
                            Text(
                                text = monthLabel,
                                color = colors.textMuted,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.offset {
                                    IntOffset(x = xOffsetPx.roundToInt(), y = 0)
                                },
                            )
                        }
                    }

                    // GPU-backed drawWithCache rendering 52/53 x 7 cells with cached strokes & geometry
                    val stride = cellSizePx + gapPx
                    val cachedDrawCells = remember(calendarData.squares, stride) {
                        calendarData.squares.map { sq ->
                            val left = sq.weekIndex * stride
                            val top = sq.dayOfWeekIndex * stride
                            CachedHeatmapCell(
                                dateStr = sq.dateStr,
                                status = sq.status,
                                isToday = sq.isToday,
                                topLeft = Offset(left, top),
                                highlightTopLeft = Offset(left - 1f, top - 1f),
                            )
                        }
                    }
                    val inspectingDateStr = inspectingDay?.dateStr

                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gridHeightDp)
                            .preventParentHorizontalSwipe()
                            .pointerInput(calendarData.squares, columnsCount, cellSizePx, gapPx) {
                                detectTapGestures { offset ->
                                    val tapStride = cellSizePx + gapPx
                                    val col = floor(offset.x / tapStride).toInt()
                                    val row = floor(offset.y / tapStride).toInt()
                                    if (col in 0 until columnsCount && row in 0 until 7) {
                                        squareLookup[col to row]?.let(onDayTapped)
                                    }
                                }
                            }
                            .drawWithCache {
                                val cellCorner = CornerRadius(1.dp.toPx())
                                val strokeWidthPx = 1.dp.toPx()
                                val highlightStrokePx = 1.5.dp.toPx()
                                val baseCellStroke = Stroke(width = strokeWidthPx)
                                val todayHighlightStroke = Stroke(width = highlightStrokePx)
                                val selectedHighlightStroke = Stroke(width = highlightStrokePx * 1.3f)
                                val cellRectSize = Size(cellSizePx, cellSizePx)
                                val highlightRectSize = Size(cellSizePx + 2f, cellSizePx + 2f)
                                val completedColor = colors.heatmapCompleted
                                val skippedColor = colors.heatmapSkipped
                                val emptyBgColor = colors.heatmapCellEmptyBg
                                val emptyBorderColor = colors.heatmapCellEmptyBorder
                                val textPrimaryColor = colors.textPrimary

                                onDrawBehind {
                                    for (cell in cachedDrawCells) {
                                        val fillColor = when (cell.status) {
                                            HeatmapDayStatus.COMPLETED -> completedColor
                                            HeatmapDayStatus.SKIPPED -> skippedColor
                                            HeatmapDayStatus.NONE, HeatmapDayStatus.FUTURE -> emptyBgColor
                                        }
                                        val borderColor = when (cell.status) {
                                            HeatmapDayStatus.COMPLETED -> completedColor
                                            HeatmapDayStatus.SKIPPED -> skippedColor
                                            HeatmapDayStatus.NONE, HeatmapDayStatus.FUTURE -> emptyBorderColor
                                        }

                                        drawRoundRect(
                                            color = fillColor,
                                            topLeft = cell.topLeft,
                                            size = cellRectSize,
                                            cornerRadius = cellCorner,
                                        )
                                        drawRoundRect(
                                            color = borderColor,
                                            topLeft = cell.topLeft,
                                            size = cellRectSize,
                                            cornerRadius = cellCorner,
                                            style = baseCellStroke,
                                        )

                                        val isSelected = inspectingDateStr == cell.dateStr
                                        if (cell.isToday || isSelected) {
                                            drawRoundRect(
                                                color = textPrimaryColor,
                                                topLeft = cell.highlightTopLeft,
                                                size = highlightRectSize,
                                                cornerRadius = cellCorner,
                                                style = if (isSelected) selectedHighlightStroke else todayHighlightStroke,
                                            )
                                        }
                                    }
                                }
                            },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Legend Footer: Days | Missed | Trained
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Days",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )

                LegendItem(
                    squareColor = colors.heatmapSkipped,
                    label = "Missed",
                    labelColor = colors.textMuted,
                )

                LegendItem(
                    squareColor = colors.heatmapCompleted,
                    label = "Trained",
                    labelColor = colors.textMuted,
                )
            }
        }

        // Interactive Day Inspector Card
        AnimatedVisibility(
            visible = inspectingDay != null,
            enter = if (isMotionReduced) fadeIn() else fadeIn(FormMotion.enterTween(200)) + expandVertically(FormMotion.enterTween(200)),
            exit = if (isMotionReduced) fadeOut() else fadeOut(FormMotion.exitTween()) + shrinkVertically(FormMotion.exitTween()),
        ) {
            inspectingDay?.let { day ->
                val daySports = remember(day.dateStr, sportSessions) {
                    sportSessions.filter {
                        it.date == day.dateStr &&
                            it.status == SportSessionStatus.COMPLETED &&
                            it.sportType != SportType.REST
                    }
                }
                DayInspectorCard(
                    day = day,
                    completedSports = daySports,
                    onOpenDetails = { onOpenDayDetails(day.dateStr) },
                    onDismiss = onDismissInspector,
                )
            }
        }
    }
}

@Composable
private fun LegendItem(
    squareColor: Color,
    label: String,
    labelColor: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(11.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(squareColor),
        )
        Text(
            text = label,
            color = labelColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun DayInspectorCard(
    day: AnnualCalendarSquare,
    completedSports: List<SportSession>,
    onOpenDetails: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val iconBoxBg: Color
    val iconBoxBorder: Color
    val statusTint: Color
    val statusBadgeText: String

    when (day.status) {
        HeatmapDayStatus.COMPLETED -> {
            iconBoxBg = colors.inspectorCompletedBg
            iconBoxBorder = colors.mintPrimary
            statusTint = colors.mintPrimary
            statusBadgeText = "ТРЕНИРОВКА"
        }
        HeatmapDayStatus.SKIPPED -> {
            iconBoxBg = colors.inspectorSkippedBg
            iconBoxBorder = colors.inspectorSkippedText
            statusTint = colors.inspectorSkippedText
            statusBadgeText = "ПРОПУЩЕНА"
        }
        HeatmapDayStatus.NONE, HeatmapDayStatus.FUTURE -> {
            iconBoxBg = colors.inspectorNeutralBg
            iconBoxBorder = colors.inspectorNeutralBorder
            statusTint = colors.textSecondary
            statusBadgeText = "ДЕНЬ ОТДЫХА"
        }
    }

    val subtitle = remember(day.completedWorkouts, completedSports) {
        val activityTitles = buildList {
            day.completedWorkouts.forEach { add(it.name) }
            completedSports.forEach { add(it.title) }
        }
        if (activityTitles.isNotEmpty()) {
            activityTitles.joinToString(", ")
        } else {
            "Записи о зафиксированных тренировках отсутствуют"
        }
    }
    val formattedDate = remember(day.dateStr) { DateUtils.formatRussianFullDate(day.dateStr) }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onOpenDetails),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconBoxBg)
                    .border(1.dp, iconBoxBorder, RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (day.status) {
                        HeatmapDayStatus.COMPLETED -> Icons.Rounded.Check
                        HeatmapDayStatus.SKIPPED -> Icons.Rounded.Close
                        else -> Icons.Rounded.ShowChart
                    },
                    contentDescription = null,
                    tint = statusTint,
                    modifier = Modifier.size(16.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = formattedDate,
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = iconBoxBg,
                        border = BorderStroke(1.dp, iconBoxBorder.copy(alpha = 0.6f)),
                    ) {
                        Text(
                            text = statusBadgeText,
                            color = statusTint,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = subtitle,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenDetails),
                shape = RoundedCornerShape(10.dp),
                color = colors.navActivePill,
                border = BorderStroke(1.dp, colors.mintGlowBorder),
            ) {
                Text(
                    text = "Детали",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    tint = colors.textMuted,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
