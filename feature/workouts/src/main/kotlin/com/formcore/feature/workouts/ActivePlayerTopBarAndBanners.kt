package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.WorkoutDurationCalculator
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.getValue

@Composable
internal fun ActivePlayerTopBar(
    timersState: StateFlow<WorkoutTimersUiState>,
    isPaused: Boolean,
    isSaving: Boolean,
    onTogglePause: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = FormTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ActivePlayerTokens.screenHorizontalPadding,
                vertical = ActivePlayerTokens.topBarVerticalPadding,
            ),
    ) {
        // Left: Stopwatch Pill (leaf collector avoids full-screen 1 Hz recompositions)
        PlayerStopwatchPill(
            timersState = timersState,
            isPaused = isPaused,
            onTogglePause = onTogglePause,
            modifier = Modifier.align(Alignment.CenterStart),
        )

        // Center: Saved Indicator
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(ActivePlayerTokens.topSavedDotSize)
                    .clip(CircleShape)
                    .background(if (isSaving) colors.warning else colors.mintPrimary),
            )
            Text(
                text = if (isSaving) "Сохранение" else "Сохранено",
                color = if (isSaving) colors.warning else colors.mintPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        // Right: Primary Finish Pill ("ГОТОВО")
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .defaultMinSize(minWidth = ActivePlayerTokens.topFinishButtonMinWidth)
                .height(ActivePlayerTokens.topFinishButtonHeight)
                .pressScale(targetScale = 0.95f)
                .clip(CircleShape)
                .clickable(onClick = onFinish),
            shape = CircleShape,
            color = colors.mintPrimary,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "ГОТОВО",
                    color = colors.canvasBg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PlayerStopwatchPill(
    timersState: StateFlow<WorkoutTimersUiState>,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val timers by timersState.collectAsStateWithLifecycle()
    val borderColor = if (isPaused) colors.warning.copy(alpha = 0.55f) else colors.activeInsetBorder
    val contentTint = if (isPaused) colors.warning else colors.mintPrimary

    Surface(
        modifier = modifier
            .height(ActivePlayerTokens.topTimerPillHeight)
            .pressScale(targetScale = 0.95f)
            .clip(CircleShape)
            .clickable(onClick = onTogglePause),
        shape = CircleShape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ActivePlayerTokens.topTimerPillHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Timer,
                contentDescription = if (isPaused) "Возобновить таймер" else "Пауза таймера",
                tint = contentTint,
                modifier = Modifier.size(ActivePlayerTokens.topTimerIconSize),
            )
            Text(
                text = WorkoutDurationCalculator.formatStopwatch(timers.activeDraftElapsedSeconds),
                color = contentTint,
                style = TabularMetricStyle.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}


@Composable
internal fun AddExerciseFromCatalogButton(
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val shape = RoundedCornerShape(ActivePlayerTokens.addExerciseButtonCornerRadius)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(ActivePlayerTokens.addExerciseButtonHeight)
            .pressScale(targetScale = 0.98f)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Добавить упражнение из каталога",
                color = colors.mintPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun PlayerAlertBanner(
    text: String,
    icon: ImageVector,
    accent: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ActivePlayerTokens.bannerCornerRadius),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(ActivePlayerTokens.borderThickness, accent.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                color = colors.textPrimary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f),
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

