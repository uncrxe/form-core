package com.formcore.feature.statistics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalReducedMotion
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.MonthlyDynamicsBar
import com.formcore.core.domain.PostWorkoutWellbeingPoint
import com.formcore.core.domain.WeeklyDynamicsBar
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun WeeklyFrequencyBarChart(
    bars: List<WeeklyDynamicsBar>,
    selectedIndex: Int?,
    onSelectBar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val maxCount = remember(bars) { max(4, bars.maxOfOrNull { it.workoutsCount } ?: 1) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Bar columns
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .padding(top = 4.dp)
                .preventParentHorizontalSwipe(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEachIndexed { idx, bar ->
                val isSelected = selectedIndex == idx
                val rawFraction = if (bar.workoutsCount > 0) {
                    max(0.10f, bar.workoutsCount.toFloat() / maxCount.toFloat())
                } else {
                    0.05f
                }
                val animatedFraction by animateFloatAsState(
                    targetValue = rawFraction,
                    animationSpec = if (reducedMotion) {
                        FormMotion.enterTween(0)
                    } else {
                        FormMotion.enterTween(durationMs = 340, delayMs = idx * 25)
                    },
                    label = "weeklyBar_$idx",
                )

                val barColor = when {
                    isSelected -> colors.mintSoft
                    bar.isCurrentWeek -> colors.mintPrimary
                    bar.workoutsCount > 0 -> colors.mintPrimary.copy(alpha = 0.45f)
                    else -> colors.surfaceElevated
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectBar(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = if (bar.workoutsCount > 0) bar.workoutsCount.toString() else "·",
                        color = when {
                            isSelected || bar.isCurrentWeek -> colors.mintPrimary
                            bar.workoutsCount > 0 -> colors.textPrimary
                            else -> colors.textMuted
                        },
                        fontSize = 10.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .weight(1f),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(animatedFraction.coerceIn(0.05f, 1f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(barColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            1.dp,
                                            colors.mintPrimary,
                                            RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
        }

        // Baseline divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.borderSubtle),
        )

        // X-axis week labels
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            bars.forEachIndexed { idx, bar ->
                val isSelected = selectedIndex == idx
                Text(
                    text = bar.label,
                    color = if (bar.isCurrentWeek || isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle.copy(
                        fontWeight = if (bar.isCurrentWeek || isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Selected bar detail chip
        val activeBar = selectedIndex?.let { bars.getOrNull(it) }
        if (activeBar != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Неделя ${activeBar.rangeLabel}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${activeBar.workoutsCount} тр. · ${formatTonnageShortRu(activeBar.volumeKg)}",
                        color = colors.mintPrimary,
                        fontSize = 11.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
fun MonthlyVolumeBarChart(
    bars: List<MonthlyDynamicsBar>,
    selectedIndex: Int?,
    onSelectBar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val maxVol = remember(bars) { max(5000, bars.maxOfOrNull { it.volumeKg } ?: 1) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .padding(top = 4.dp)
                .preventParentHorizontalSwipe(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            bars.forEachIndexed { idx, bar ->
                val isSelected = selectedIndex == idx
                val rawFraction = if (bar.volumeKg > 0) {
                    max(0.10f, bar.volumeKg.toFloat() / maxVol.toFloat())
                } else {
                    0.05f
                }
                val animatedFraction by animateFloatAsState(
                    targetValue = rawFraction,
                    animationSpec = if (reducedMotion) {
                        FormMotion.enterTween(0)
                    } else {
                        FormMotion.enterTween(durationMs = 360, delayMs = idx * 35)
                    },
                    label = "monthlyBar_$idx",
                )
                val barColor = when {
                    isSelected -> colors.mintSoft
                    bar.isCurrentMonth -> colors.mintPrimary
                    bar.volumeKg > 0 -> colors.mintPrimary.copy(alpha = 0.45f)
                    else -> colors.surfaceElevated
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectBar(idx) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = when {
                            bar.volumeKg >= 1000 -> "${(bar.volumeKg / 1000.0).roundToInt()}т"
                            bar.volumeKg > 0 -> "${bar.volumeKg}"
                            else -> "—"
                        },
                        color = if (bar.volumeKg > 0) colors.mintPrimary else colors.textMuted,
                        fontSize = 10.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .weight(1f),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(animatedFraction.coerceIn(0.05f, 1f))
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(barColor)
                                .then(
                                    if (isSelected) {
                                        Modifier.border(
                                            1.dp,
                                            colors.mintPrimary,
                                            RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.borderSubtle),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            bars.forEachIndexed { idx, bar ->
                val isSelected = selectedIndex == idx
                Text(
                    text = bar.label,
                    color = if (bar.isCurrentMonth || isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle.copy(
                        fontWeight = if (bar.isCurrentMonth || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val activeBar = selectedIndex?.let { bars.getOrNull(it) }
        if (activeBar != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${activeBar.label} (${activeBar.yearMonth})",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "${activeBar.workoutsCount} тр. · ${formatTonnageShortRu(activeBar.volumeKg)}",
                        color = colors.mintPrimary,
                        fontSize = 11.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
        }
    }
}

@Composable
fun WellbeingMiniBarChart(
    points: List<PostWorkoutWellbeingPoint>,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val recent = remember(points) { points.takeLast(8) }
    if (recent.isEmpty()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(74.dp)
            .preventParentHorizontalSwipe(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        recent.forEachIndexed { idx, pt ->
            val fraction = max(0.20f, pt.score / 5f)
            val animFrac by animateFloatAsState(
                targetValue = fraction,
                animationSpec = if (reducedMotion) {
                    FormMotion.enterTween(0)
                } else {
                    FormMotion.enterTween(durationMs = 300, delayMs = idx * 25)
                },
                label = "wellbeingMini_$idx",
            )
            val barColor = when {
                pt.score <= 2 -> colors.inspectorSkippedText
                pt.score == 3 -> colors.textSecondary
                else -> colors.mintPrimary
            }
            val shortDate = remember(pt.date) {
                if (pt.date.length >= 10 && pt.date[4] == '-' && pt.date[7] == '-') {
                    "${pt.date.substring(8, 10)}.${pt.date.substring(5, 7)}"
                } else {
                    pt.date
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(
                    text = pt.score.toString(),
                    color = colors.textPrimary,
                    fontSize = 10.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .width(18.dp)
                        .weight(1f),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(animFrac.coerceIn(0.2f, 1f))
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(barColor),
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = shortDate,
                    color = colors.textSecondary,
                    fontSize = 9.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Normal),
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}


internal fun formatTonnageShortRu(kg: Int): String = when {
    kg >= 1000 -> String.format(java.util.Locale.US, "%.1f т", kg / 1000.0)
    else -> "$kg кг"
}
