package com.formcore.feature.workouts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.AnimatedCheckmarkIcon
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.pressScale
import androidx.compose.runtime.getValue

@Composable
internal fun WeightProgressTile(
    weightText: String,
    unitSublabel: String,
    progressFraction: Float,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val animatedSweepFraction by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = if (animationMode.isOff) snap() else FormMotion.enterTween(260),
        label = "exerciseRingProgress",
    )
    val trackColor = colors.activeRingTrack
    val arcColor = colors.mintPrimary
    val tileShape = RoundedCornerShape(ActivePlayerTokens.weightTileCornerRadius)

    Box(
        modifier = Modifier
            .size(ActivePlayerTokens.weightTileSize)
            .clip(tileShape)
            .background(colors.activeInsetBg)
            .border(ActivePlayerTokens.borderThickness, colors.activeInsetBorder, tileShape)
            .clickable(enabled = clickable, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ActivePlayerTokens.weightRingDiameter)
                .drawWithCache {
                    val strokePx = ActivePlayerTokens.weightRingStrokeWidth.toPx()
                    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    onDrawBehind {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        val sweep = 360f * animatedSweepFraction
                        if (sweep > 0.5f) {
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = weightText,
                    color = colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontSize = if (weightText.length >= 4) 16.sp else 20.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 22.sp,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = unitSublabel,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun ExerciseDifficultyIndicator(
    difficultyLabel: String,
) {
    val colors = FormTheme.colors
    val filledBars = remember(difficultyLabel) { resolveDifficultyBarsCount(difficultyLabel) }
    val barHeights = listOf(
        ActivePlayerTokens.difficultyBarLowHeight,
        ActivePlayerTokens.difficultyBarMidHeight,
        ActivePlayerTokens.difficultyBarHighHeight,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(ActivePlayerTokens.difficultyBarSpacing),
        ) {
            barHeights.forEachIndexed { idx, height ->
                val isFilled = idx < filledBars
                Box(
                    modifier = Modifier
                        .width(ActivePlayerTokens.difficultyBarWidth)
                        .height(height)
                        .clip(CircleShape)
                        .background(if (isFilled) colors.mintPrimary else colors.activeRingTrack),
                )
            }
        }
        Text(
            text = difficultyLabel,
            color = colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun resolveDifficultyBarsCount(difficulty: String): Int {
    val normalized = difficulty.trim().lowercase()
    return when {
        normalized.contains("слож") ||
            normalized.contains("прод") ||
            normalized.contains("выс") ||
            normalized.contains("эксперт") -> 3
        normalized.contains("нач") ||
            normalized.contains("лег") ||
            normalized.contains("лёг") ||
            normalized.contains("нов") ||
            normalized.contains("базов") -> 1
        else -> 2
    }
}

@Composable
internal fun SetStatusCircle(
    completed: Boolean,
    current: Boolean,
    invalid: Boolean,
    setNumber: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val fillColor by animateColorAsState(
        targetValue = when {
            completed -> colors.mintPrimary
            else -> colors.activeInsetBg
        },
        animationSpec = FormMotion.tweenFor(animationMode, FormMotion.DURATION_FAST_MS),
        label = "setCircleFill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            invalid -> colors.danger
            completed || current -> colors.mintPrimary
            else -> colors.activeRingTrack
        },
        animationSpec = FormMotion.tweenFor(animationMode, FormMotion.DURATION_FAST_MS),
        label = "setCircleBorder",
    )

    Box(
        modifier = modifier
            .size(ActivePlayerTokens.setCircleSize)
            .pressScale(targetScale = 0.90f)
            .clip(CircleShape)
            .background(fillColor)
            .border(
                width = ActivePlayerTokens.setCircleStrokeWidth,
                color = borderColor,
                shape = CircleShape,
            )
            .clickable(
                onClickLabel = "Отметить подход $setNumber",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            completed -> {
                AnimatedCheckmarkIcon(
                    checked = true,
                    tint = colors.canvasBg,
                    modifier = Modifier.size(ActivePlayerTokens.setCheckIconSize),
                )
            }
            current -> {
                Box(
                    modifier = Modifier
                        .size(ActivePlayerTokens.setCurrentDotSize)
                        .clip(CircleShape)
                        .background(if (invalid) colors.danger else colors.mintPrimary),
                )
            }
        }
    }
}

@Composable
internal fun CompactStepperGroup(
    label: String,
    valueText: String,
    controlsEnabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onValueClick: () -> Unit,
    modifier: Modifier = Modifier,
    decrementTag: String = "",
    incrementTag: String = "",
    valueTag: String = "",
) {
    val colors = FormTheme.colors
    val containerShape = RoundedCornerShape(ActivePlayerTokens.stepperGroupCornerRadius)
    val buttonShape = RoundedCornerShape(ActivePlayerTokens.stepperButtonCornerRadius)

    Surface(
        modifier = modifier.height(ActivePlayerTokens.stepperGroupHeight),
        shape = containerShape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ActivePlayerTokens.stepperGroupHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
            )

            Box(
                modifier = Modifier
                    .size(ActivePlayerTokens.stepperButtonSize)
                    .then(if (decrementTag.isNotEmpty()) Modifier.testTag(decrementTag) else Modifier)
                    .graphicsLayer { alpha = if (controlsEnabled) 1f else 0.4f }
                    .pressScale(enabled = controlsEnabled, targetScale = 0.90f)
                    .clip(buttonShape)
                    .background(colors.activeControlBg)
                    .clickable(enabled = controlsEnabled, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Уменьшить",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (valueTag.isNotEmpty()) Modifier.testTag(valueTag) else Modifier)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = controlsEnabled, onClick = onValueClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = valueText,
                    color = colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Box(
                modifier = Modifier
                    .size(ActivePlayerTokens.stepperButtonSize)
                    .then(if (incrementTag.isNotEmpty()) Modifier.testTag(incrementTag) else Modifier)
                    .graphicsLayer { alpha = if (controlsEnabled) 1f else 0.4f }
                    .pressScale(enabled = controlsEnabled, targetScale = 0.90f)
                    .clip(buttonShape)
                    .background(colors.activeMintPillBg)
                    .clickable(enabled = controlsEnabled, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Увеличить",
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

