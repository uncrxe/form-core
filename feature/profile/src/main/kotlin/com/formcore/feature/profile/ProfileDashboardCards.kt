package com.formcore.feature.profile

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.model.WeightUnit
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun BioStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}



@Composable
internal fun EquipmentEntranceCard(
    activeCount: Int,
    preset: EquipmentPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(
        contentPadding = 16.dp,
        modifier = modifier
            .pressScale(targetScale = 0.985f)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderElevated, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = "Мой инвентарь",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = if (activeCount > 0) {
                        "Выбрано: $activeCount предметов · ${preset.labelRu}"
                    } else {
                        "Инвентарь не выбран (0 предметов)"
                    },
                    color = if (activeCount > 0) colors.mintPrimary else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (activeCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
internal fun QuickTrackerCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(
        modifier = modifier
            .pressScale(targetScale = 0.975f)
            .clickable(onClick = onClick),
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (badgeCount > 0) {
                Text(
                    text = "$badgeCount",
                    color = colors.mintPrimary,
                    style = TabularMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun LiftProgressionCard(
    selectedLift: ProfileLiftKey,
    progression: ProfileLiftProgressionSummary,
    unit: WeightUnit,
    onSelectLift: (ProfileLiftKey) -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val unitLabel = ProfileEngine.weightUnitLabelRu(unit)

    val bestWeightKg = progression.bestWeightKg
    val prBadgeText = when {
        bestWeightKg != null && bestWeightKg > 0.0 -> {
            val formatted = ProfileEngine.formatWeight(bestWeightKg, unit)
            val prefix = if (selectedLift == ProfileLiftKey.PULLUPS) "+" else ""
            "$prefix$formatted $unitLabel (макс)"
        }
        progression.bestReps > 0 -> "${progression.bestReps} повт (макс)"
        else -> "Пока нет рекорда"
    }

    FormSurfaceCard(modifier = modifier, contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShowChart,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Динамика рабочих весов",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = prBadgeText,
                color = if (progression.hasData) colors.mintPrimary else colors.textMuted,
                style = TabularMetricStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Lift Selector Tabs
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderElevated),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ProfileLiftKey.entries.forEach { lift ->
                    val isSelected = lift == selectedLift
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .pressScale(targetScale = 0.96f)
                            .clickable { onSelectLift(lift) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) colors.navActivePill else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lift.shortLabelRu,
                                color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (progression.hasData) {
            val recentPoints = progression.points.takeLast(6)
            val maxVal = recentPoints.maxOfOrNull { pt ->
                if (progression.useRepsChart) pt.maxReps.toDouble()
                else ProfileEngine.convertWeightForDisplay(pt.maxWeightKg, unit)
            }?.coerceAtLeast(1.0) ?: 1.0

            Surface(
                onClick = onOpenDetails,
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(targetScale = 0.985f),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${selectedLift.exerciseNameRu} — прогресс",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Подробный график",
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        recentPoints.forEachIndexed { idx, pt ->
                            val rawVal = if (progression.useRepsChart) {
                                pt.maxReps.toDouble()
                            } else {
                                ProfileEngine.convertWeightForDisplay(pt.maxWeightKg, unit)
                            }
                            val labelVal = if (rawVal % 1.0 == 0.0) {
                                rawVal.roundToInt().toString()
                            } else {
                                String.format(java.util.Locale.US, "%.1f", rawVal)
                            }
                            val fraction = max(0.18f, (rawVal / maxVal).toFloat().coerceIn(0f, 1f))
                            val animFraction by animateFloatAsState(
                                targetValue = fraction,
                                animationSpec = FormMotion.tweenFor(
                                    mode = animationMode,
                                    durationMs = 340,
                                    delayMs = idx.coerceAtMost(5) * 35,
                                ),
                                label = "profileLiftBar_$idx",
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text(
                                    text = labelVal,
                                    color = colors.textPrimary,
                                    style = TabularMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .weight(1f),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight()
                                            .graphicsLayer {
                                                scaleY = animFraction.coerceIn(0.18f, 1f)
                                                transformOrigin = TransformOrigin(0.5f, 1f)
                                            }
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(colors.mintPrimary),
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = pt.shortDate,
                                    color = colors.textMuted,
                                    style = TabularMetricStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Normal),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Пока нет данных для «${selectedLift.exerciseNameRu}»",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Проведите тренировку с записью рабочих подходов в этом упражнении, чтобы увидеть динамику и рекорды.",
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ActivityKpiBox(
    icon: ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    label: String,
    valueText: String,
    valueColor: androidx.compose.ui.graphics.Color = FormTheme.colors.textPrimary,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = valueText,
                color = valueColor,
                style = TabularMetricStyle.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
