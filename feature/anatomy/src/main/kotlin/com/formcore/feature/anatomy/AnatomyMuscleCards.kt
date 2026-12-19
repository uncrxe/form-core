package com.formcore.feature.anatomy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
import com.formcore.core.domain.MuscleLoadEngine
import kotlin.math.roundToInt

@Composable
internal fun TopMusclesSection(
    topMuscles: List<AnatomyMuscleItemUi>,
    selectedMuscleId: String?,
    periodBadge: String,
    isDetailsExpanded: Boolean,
    isMotionReduced: Boolean,
    onSelectMuscle: (com.formcore.core.model.MuscleGroup) -> Unit,
    onToggleDetailsExpanded: () -> Unit,
    onSelectedSummaryHeightMeasured: (Float) -> Unit,
) {
    val effectiveReduced = rememberEffectiveReducedMotion(isMotionReduced)
    when {
        topMuscles.isEmpty() -> {
            FormInlineEmptyState(
                title = "Нет нагрузки за выбранный период",
                subtitle = "Завершите тренировку или выберите другой период, чтобы увидеть нагруженные мышцы.",
                icon = Icons.Rounded.AccessibilityNew,
            )
        }
        topMuscles.size == 1 -> {
            val single = topMuscles[0]
            val isSelected = selectedMuscleId == single.key.rawKey
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TopMuscleCard(
                    muscle = single,
                    isSelected = isSelected,
                    isCompactSideBySide = false,
                    isMotionReduced = isMotionReduced,
                    onClick = { onSelectMuscle(single.key) },
                    modifier = Modifier.onGloballyPositioned { coords ->
                        if (isSelected) {
                            onSelectedSummaryHeightMeasured(coords.size.height.toFloat())
                        }
                    },
                )
                AnimatedVisibility(
                    visible = isSelected,
                    enter = if (effectiveReduced) {
                        EnterTransition.None
                    } else {
                        fadeIn(FormMotion.SpringStandard) +
                            expandVertically(FormMotion.SpringStandardIntSize)
                    },
                    exit = if (effectiveReduced) {
                        ExitTransition.None
                    } else {
                        fadeOut(FormMotion.SpringStandard) +
                            shrinkVertically(FormMotion.SpringStandardIntSize)
                    },
                ) {
                    MuscleDetailsBody(
                        muscle = single,
                        periodBadge = periodBadge,
                        isDetailsExpanded = isDetailsExpanded,
                        isMotionReduced = effectiveReduced,
                        onToggleExpand = onToggleDetailsExpanded,
                    )
                }
            }
        }
        else -> {
            val leftMuscle = topMuscles[0]
            val rightMuscle = topMuscles[1]
            val selectedIndex = when (selectedMuscleId) {
                leftMuscle.key.rawKey -> 0
                rightMuscle.key.rawKey -> 1
                else -> -1
            }
            var lastSelectedTopMuscle by remember { mutableStateOf<AnatomyMuscleItemUi?>(null) }
            if (selectedIndex == 0) lastSelectedTopMuscle = leftMuscle
            if (selectedIndex == 1) lastSelectedTopMuscle = rightMuscle

            val animSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandard)
            val leftProgress by animateFloatAsState(
                targetValue = if (selectedIndex == 0) 1f else 0f,
                animationSpec = animSpec,
                label = "topLeftExpand",
            )
            val rightProgress by animateFloatAsState(
                targetValue = if (selectedIndex == 1) 1f else 0f,
                animationSpec = animSpec,
                label = "topRightExpand",
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val gapDp = 10.dp
                    val offScreenExtraDp = 24.dp
                    val totalW = maxWidth
                    val halfW = ((totalW - gapDp) / 2f).coerceAtLeast(1.dp)

                    val leftWidthDp = lerp(halfW, totalW, leftProgress)
                    val rightWidthDp = lerp(halfW, totalW, rightProgress)
                    val leftAlpha = (1f - rightProgress).coerceIn(0f, 1f)
                    val rightAlpha = (1f - leftProgress).coerceIn(0f, 1f)

                    Layout(
                        content = {
                            TopMuscleCard(
                                muscle = leftMuscle,
                                isSelected = selectedIndex == 0,
                                isCompactSideBySide = leftProgress < 0.35f,
                                isMotionReduced = isMotionReduced,
                                onClick = { onSelectMuscle(leftMuscle.key) },
                                modifier = Modifier
                                    .zIndex(if (selectedIndex == 0 || leftProgress > rightProgress) 1f else 0f)
                                    .graphicsLayer { alpha = leftAlpha }
                                    .onGloballyPositioned { coords ->
                                        if (selectedIndex == 0) {
                                            onSelectedSummaryHeightMeasured(coords.size.height.toFloat())
                                        }
                                    },
                            )
                            TopMuscleCard(
                                muscle = rightMuscle,
                                isSelected = selectedIndex == 1,
                                isCompactSideBySide = rightProgress < 0.35f,
                                isMotionReduced = isMotionReduced,
                                onClick = { onSelectMuscle(rightMuscle.key) },
                                modifier = Modifier
                                    .zIndex(if (selectedIndex == 1 || rightProgress > leftProgress) 1f else 0f)
                                    .graphicsLayer { alpha = rightAlpha }
                                    .onGloballyPositioned { coords ->
                                        if (selectedIndex == 1) {
                                            onSelectedSummaryHeightMeasured(coords.size.height.toFloat())
                                        }
                                    },
                            )
                        },
                    ) { measurables, constraints ->
                        val totalWPx = constraints.maxWidth
                        val gapPx = gapDp.roundToPx()
                        val offScreenPx = offScreenExtraDp.roundToPx()
                        val halfWPx = ((totalWPx - gapPx) / 2).coerceAtLeast(1)

                        val leftWPx = leftWidthDp.roundToPx().coerceIn(1, totalWPx)
                        val rightWPx = rightWidthDp.roundToPx().coerceIn(1, totalWPx)

                        val naturalLeftH = measurables[0].maxIntrinsicHeight(halfWPx)
                        val naturalRightH = measurables[1].maxIntrinsicHeight(halfWPx)
                        val sideBySideH = maxOf(naturalLeftH, naturalRightH)

                        val combinedExpand = (leftProgress + rightProgress).coerceIn(0f, 1f)
                        val minRowH = if (combinedExpand == 0f) sideBySideH else 0

                        val leftPlaceable = measurables[0].measure(
                            Constraints(
                                minWidth = leftWPx,
                                maxWidth = leftWPx,
                                minHeight = minRowH,
                            ),
                        )
                        val rightPlaceable = measurables[1].measure(
                            Constraints(
                                minWidth = rightWPx,
                                maxWidth = rightWPx,
                                minHeight = minRowH,
                            ),
                        )

                        val selectedH = when {
                            selectedIndex == 0 -> leftPlaceable.height
                            selectedIndex == 1 -> rightPlaceable.height
                            leftProgress >= rightProgress -> leftPlaceable.height
                            else -> rightPlaceable.height
                        }
                        val layoutH = (sideBySideH + (selectedH - sideBySideH) * combinedExpand)
                            .roundToInt()
                            .coerceAtLeast(1)

                        val leftX = -((halfWPx + offScreenPx) * rightProgress).roundToInt()
                        val baseRightX = halfWPx + gapPx
                        val rightBaseToExpanded = (baseRightX * (1f - rightProgress)).roundToInt()
                        val rightExitShift = ((halfWPx + offScreenPx) * leftProgress).roundToInt()
                        val rightX = rightBaseToExpanded + rightExitShift

                        layout(width = totalWPx, height = layoutH) {
                            leftPlaceable.placeRelative(x = leftX, y = 0)
                            rightPlaceable.placeRelative(x = rightX, y = 0)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectedIndex != -1,
                    enter = if (effectiveReduced) {
                        EnterTransition.None
                    } else {
                        fadeIn(FormMotion.SpringStandard) +
                            expandVertically(FormMotion.SpringStandardIntSize)
                    },
                    exit = if (effectiveReduced) {
                        ExitTransition.None
                    } else {
                        fadeOut(FormMotion.SpringStandard) +
                            shrinkVertically(FormMotion.SpringStandardIntSize)
                    },
                ) {
                    lastSelectedTopMuscle?.let { muscle ->
                        MuscleDetailsBody(
                            muscle = muscle,
                            periodBadge = periodBadge,
                            isDetailsExpanded = isDetailsExpanded,
                            isMotionReduced = effectiveReduced,
                            onToggleExpand = onToggleDetailsExpanded,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun TopMuscleCard(
    muscle: AnatomyMuscleItemUi,
    isSelected: Boolean,
    isCompactSideBySide: Boolean,
    isMotionReduced: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion(isMotionReduced)
    val loadColors = colors.anatomy.loadColorsFor(muscle.loadLevel)
    val toneColors = colors.anatomy.loadBadgeColorsFor(muscle.percent)
    val colorAnimSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor)
    val animatedCardBg by animateColorAsState(
        targetValue = if (isSelected) colors.navActivePill else colors.surfaceCard,
        animationSpec = colorAnimSpec,
        label = "topCardBg",
    )
    val animatedCardBorder by animateColorAsState(
        targetValue = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
        animationSpec = colorAnimSpec,
        label = "topCardBorder",
    )
    val animatedTitleColor by animateColorAsState(
        targetValue = if (isSelected) colors.mintPrimary else colors.textPrimary,
        animationSpec = colorAnimSpec,
        label = "topCardTitle",
    )
    val animatedBadgeBg by animateColorAsState(
        targetValue = loadColors.badgeBg,
        animationSpec = colorAnimSpec,
        label = "topBadgeBg",
    )
    val animatedBadgeBorder by animateColorAsState(
        targetValue = loadColors.badgeBorder,
        animationSpec = colorAnimSpec,
        label = "topBadgeBorder",
    )
    val animatedBadgeText by animateColorAsState(
        targetValue = loadColors.textColor,
        animationSpec = colorAnimSpec,
        label = "topBadgeText",
    )
    val animatedToneText by animateColorAsState(
        targetValue = toneColors.textColor,
        animationSpec = colorAnimSpec,
        label = "topToneText",
    )
    val progress by animateFloatAsState(
        targetValue = (muscle.percent.coerceIn(0, 100).let {
            if (muscle.percent > 0) maxOf(5, it) else 0
        }) / 100f,
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandard),
        label = "topMuscleBar",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormTokens.sheetCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
        color = animatedCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = animatedCardBorder,
        ),
    ) {
        Column(
            modifier = Modifier.padding(if (isCompactSideBySide) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = muscle.nameRu,
                        color = animatedTitleColor,
                        fontSize = if (isCompactSideBySide) 13.sp else 15.sp,
                        lineHeight = if (isCompactSideBySide) 16.sp else 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = muscle.categoryName,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(animatedBadgeBg)
                        .border(1.dp, animatedBadgeBorder, RoundedCornerShape(9.dp))
                        .padding(
                            horizontal = if (isCompactSideBySide) 7.dp else 9.dp,
                            vertical = 4.dp,
                        ),
                ) {
                    Text(
                        text = MuscleLoadEngine.formatLoadPercent(muscle.rawPercent),
                        color = animatedBadgeText,
                        style = TabularMetricStyle.copy(
                            fontSize = if (isCompactSideBySide) 12.sp else 13.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceElevated),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = progress
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(999.dp))
                            .background(loadColors.barBrush),
                    )
                }
                if (muscle.rawPercent > 100.0) {
                    Text(
                        text = ">100%",
                        color = animatedBadgeText,
                        style = TabularMetricStyle.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(animatedBadgeBg)
                            .border(1.dp, animatedBadgeBorder, RoundedCornerShape(5.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            if (isCompactSideBySide) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = muscle.displayStatus,
                        color = animatedToneText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (muscle.setsCount > 0) {
                            "${muscle.setsCount} подх. • ${muscle.recoveryTime}"
                        } else {
                            muscle.recoveryTime
                        },
                        color = colors.textSecondary,
                        style = TabularMetricStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = muscle.displayStatus,
                        color = animatedToneText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (muscle.setsCount > 0) {
                            Text(
                                text = "${muscle.setsCount} подх.",
                                color = colors.textSecondary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                            Text(
                                text = "•",
                                color = colors.textMuted,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            text = muscle.recoveryTime,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun MuscleDirectoryEntranceButton(
    count: Int,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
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
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Карточки мышц",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Все мышцы анатомического атласа ($count)",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
