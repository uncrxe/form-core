package com.formcore.feature.anatomy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
import com.formcore.core.domain.MuscleLoadEngine
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun MuscleDetailsBody(
    muscle: AnatomyMuscleItemUi,
    periodBadge: String,
    isDetailsExpanded: Boolean,
    isMotionReduced: Boolean,
    onToggleExpand: () -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion(isMotionReduced)
    val toneColors = colors.anatomy.loadBadgeColorsFor(muscle.percent)
    val colorAnimSpec = FormMotion.easeInOutTween<Color>(
        reducedMotion = effectiveReduced,
        durationMs = FormMotion.DURATION_MUSCLE_COLOR_MS,
    )
    val animatedToneText by animateColorAsState(
        targetValue = toneColors.textColor,
        animationSpec = colorAnimSpec,
        label = "detailToneText",
    )
    val animatedToneBg by animateColorAsState(
        targetValue = toneColors.bgColor,
        animationSpec = colorAnimSpec,
        label = "detailToneBg",
    )
    val animatedToneBorder by animateColorAsState(
        targetValue = toneColors.borderColor,
        animationSpec = colorAnimSpec,
        label = "detailToneBorder",
    )
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale("ru", "RU")) }

    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Recovery status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Восстановление:",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = muscle.recoveryTime,
                        color = animatedToneText,
                        style = TabularMetricStyle.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(animatedToneBg)
                        .border(1.dp, animatedToneBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = muscle.displayStatus,
                        color = animatedToneText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Trainer Recommendation Box
            Surface(
                shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Рекомендация тренера",
                            color = colors.mintPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = muscle.recommendation,
                            color = colors.textBodyAlt,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }

            // Expand/Collapse Detailed Indicators Button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .clickable(onClick = onToggleExpand),
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (isDetailsExpanded) {
                                "Скрыть подробные показатели"
                            } else {
                                "Подробные показатели нагрузки"
                            },
                            color = colors.mintPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Icon(
                        imageVector = if (isDetailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = isDetailsExpanded,
                enter = if (effectiveReduced) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(220, easing = FormMotion.EaseInOut)) +
                        expandVertically(tween(260, easing = FormMotion.EaseInOut))
                },
                exit = if (effectiveReduced) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(180, easing = FormMotion.EaseInOut)) +
                        shrinkVertically(tween(240, easing = FormMotion.EaseInOut))
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DetailMetricTile(
                            label = "Посл. тренировка",
                            value = muscle.lastTrainedFormatted,
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        DetailMetricTile(
                            label = "Подходы",
                            value = "${muscle.setsCount} подх. ($periodBadge)",
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DetailMetricTile(
                            label = "Упражнения",
                            value = "${muscle.exerciseCount} упр.",
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        DetailMetricTile(
                            label = "Тоннаж",
                            value = if (muscle.weeklyTonnageKg > 0) {
                                "${numberFmt.format(muscle.weeklyTonnageKg)} кг"
                            } else {
                                "—"
                            },
                            valueColor = colors.mintPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    FormSection(title = "История нагрузки за период") {
                        if (muscle.history.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                muscle.history.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                        color = colors.surfaceElevated,
                                        border = BorderStroke(1.dp, colors.borderSubtle),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = item.exerciseName,
                                                color = colors.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp),
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = MuscleLoadEngine.formatRussianRelativeDate(item.date),
                                                    color = colors.textSecondary,
                                                    fontSize = 11.sp,
                                                )
                                                Text(
                                                    text = "${item.sets} подх.",
                                                    color = colors.mintPrimary,
                                                    style = TabularMetricStyle.copy(
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                color = colors.surfaceElevated,
                            ) {
                                Text(
                                    text = "За выбранный период нагрузка не зафиксирована.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Локация: ${muscle.locationRu}",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                            Text(
                                text = "Функция: ${muscle.functionRu}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DetailMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 10.sp,
            )
            Text(
                text = value,
                color = valueColor,
                style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
