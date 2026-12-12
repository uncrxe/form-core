package com.formcore.feature.workouts

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.RollingCounterText
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.KG_TO_LBS
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.RestTimerEngine
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.WeightUnit
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal val REST_DURATION_PRESETS_SECONDS = listOf(30, 60, 90, 120, 180, 240)


@Composable
internal fun NumericSetValueDialog(
    target: NumericEditTarget,
    currentWeightKg: Double?,
    currentReps: Int,
    weightUnit: WeightUnit,
    onApplyWeight: (Double?) -> Unit,
    onApplyReps: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)
    val initialText = remember(target, currentWeightKg, currentReps, weightUnit) {
        when (target.field) {
            NumericEditField.WEIGHT -> {
                currentWeightKg?.takeIf { it > 0.0 }?.let {
                    ProfileEngine.formatWeight(it, weightUnit)
                }.orEmpty()
            }
            NumericEditField.REPS -> {
                if (currentReps > 0) currentReps.toString() else ""
            }
        }
    }
    var inputText by remember(target, initialText) { mutableStateOf(initialText) }

    FormCompactDialog(
        onDismissRequest = onDismiss,
        title = when (target.field) {
            NumericEditField.WEIGHT -> "Рабочий вес ($unitLabel)"
            NumericEditField.REPS -> if (target.isTimed) "Время (сек)" else "Повторения"
        },
        icon = Icons.Rounded.FitnessCenter,
        iconTint = colors.mintPrimary,
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text("Отмена")
            }
            TextButton(
                onClick = {
                    when (target.field) {
                        NumericEditField.WEIGHT -> {
                            val parsed = inputText.replace(',', '.').toDoubleOrNull()
                            val weightKg = parsed?.let {
                                if (weightUnit == WeightUnit.LBS) it / KG_TO_LBS else it
                            }
                            onApplyWeight(weightKg)
                        }
                        NumericEditField.REPS -> {
                            val parsed = (inputText.toIntOrNull() ?: 0).coerceIn(0, 999)
                            onApplyReps(parsed)
                        }
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
            ) {
                Text("Применить", fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Text(
            text = "${target.exerciseName} · Подход ${target.setIndex + 1}",
            color = colors.textSecondary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FormSheetTextField(
            value = inputText,
            onValueChange = { raw ->
                inputText = when (target.field) {
                    NumericEditField.WEIGHT -> {
                        val normalized = raw.replace(',', '.')
                        normalized.filterIndexed { idx, ch ->
                            ch.isDigit() || (ch == '.' && normalized.indexOf('.') == idx)
                        }.take(6)
                    }
                    NumericEditField.REPS -> raw.filter { it.isDigit() }.take(3)
                }
            },
            label = when (target.field) {
                NumericEditField.WEIGHT -> "Вес ($unitLabel)"
                NumericEditField.REPS -> if (target.isTimed) "Секунды" else "Количество повторений"
            },
            placeholder = "0",
            keyboardType = if (target.field == NumericEditField.WEIGHT) {
                KeyboardType.Decimal
            } else {
                KeyboardType.Number
            },
        )
    }
}

@Composable
internal fun ActiveRestTimerCard(
    timer: RestTimerState,
    timersState: StateFlow<WorkoutTimersUiState>,
    isRestTimerPaused: Boolean,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleRestTimerPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onOpenTimePicker: () -> Unit,
    onSkipRestTimer: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val timers by timersState.collectAsStateWithLifecycle()
    val targetProgress = if (timer.totalSeconds > 0) {
        (timers.restRemainingSeconds.toFloat() / timer.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (animationMode.isOff) snap() else tween(durationMillis = 300, easing = LinearEasing),
        label = "restProgress",
    )
    Surface(
        modifier = Modifier.testTag("active_rest_timer_card"),
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRestTimerPaused) "ОТДЫХ НА ПАУЗЕ" else "ТАЙМЕР ОТДЫХА",
                        color = colors.mintSoft,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    if (timer.exerciseName.isNotBlank()) {
                        Text(
                            text = timer.exerciseName,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val ringTrack = colors.surfaceCard
                    val ringMint = colors.mintPrimary
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .drawWithCache {
                                val strokePx = 3.dp.toPx()
                                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                                onDrawBehind {
                                    drawArc(
                                        color = ringTrack,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                    val sweep = 360f * progress.coerceIn(0f, 1f)
                                    if (sweep > 0.5f) {
                                        drawArc(
                                            color = ringMint,
                                            startAngle = -90f,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            style = stroke,
                                        )
                                    }
                                }
                            },
                    )
                    RollingCounterText(
                        text = WorkoutDurationCalculator.formatStopwatch(timers.restRemainingSeconds),
                        color = colors.mintPrimary,
                        style = TabularMetricStyle.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                        ),
                    )
                }
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = if (soundEnabled) "Отключить звук таймера" else "Включить звук таймера",
                        tint = if (soundEnabled) colors.mintPrimary else colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = colors.mintPrimary,
                trackColor = colors.surfaceCard,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RestCompactControlButton(
                    label = if (isRestTimerPaused) "Старт" else "Пауза",
                    icon = if (isRestTimerPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    onClick = onToggleRestTimerPause,
                    modifier = Modifier.weight(1f),
                )
                RestCompactControlButton(
                    label = "-15с",
                    onClick = { onAdjustRestTimer(-15) },
                    modifier = Modifier.weight(0.75f),
                )
                RestCompactControlButton(
                    label = "+15с",
                    onClick = { onAdjustRestTimer(15) },
                    modifier = Modifier.weight(0.75f),
                )
                RestCompactControlButton(
                    label = "Время",
                    onClick = onOpenTimePicker,
                    modifier = Modifier.weight(0.85f),
                )
                RestCompactControlButton(
                    label = "Скип",
                    accent = colors.warning,
                    onClick = onSkipRestTimer,
                    modifier = Modifier
                        .weight(0.75f)
                        .testTag("active_rest_timer_skip"),
                )
            }
        }
    }
}

@Composable
private fun RestCompactControlButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = FormTheme.colors.textPrimary,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .pressScale(targetScale = 0.94f)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = colors.surfaceCard,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = label,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RestDurationPickerDialog(
    target: RestPickerTarget,
    currentSeconds: Int,
    onSelectSeconds: (Int) -> Unit,
    onStartTimerWithSeconds: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var customInput by remember(target, currentSeconds) { mutableStateOf(currentSeconds.toString()) }
    val parsed = (customInput.toIntOrNull() ?: currentSeconds)
        .coerceIn(RestTimerEngine.MIN_REST_SECONDS, RestTimerEngine.MAX_REST_SECONDS)

    FormCompactDialog(
        onDismissRequest = onDismiss,
        title = when (target) {
            is RestPickerTarget.Exercise -> "Длительность отдыха"
            RestPickerTarget.ActiveTimer -> "Время таймера отдыха"
        },
        icon = Icons.Rounded.Timer,
        iconTint = colors.mintPrimary,
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text("Отмена")
            }
            if (target is RestPickerTarget.ActiveTimer) {
                TextButton(
                    onClick = { onSelectSeconds(parsed) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Применить", fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(
                    onClick = { onSelectSeconds(parsed) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textPrimary),
                ) {
                    Text("Сохранить", fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = { onStartTimerWithSeconds(parsed) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Запустить", fontWeight = FontWeight.Bold)
                }
            }
        },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            REST_DURATION_PRESETS_SECONDS.forEach { sec ->
                val selected = customInput.toIntOrNull() == sec
                EmeraldSelectChip(
                    label = if (sec >= 60 && sec % 60 == 0) "${sec / 60} мин" else "${sec}с",
                    selected = selected,
                    onClick = { customInput = sec.toString() },
                )
            }
        }
        FormSheetTextField(
            value = customInput,
            onValueChange = { raw -> customInput = raw.filter { it.isDigit() }.take(4) },
            label = "Секунды (5–3600)",
            keyboardType = KeyboardType.Number,
        )
    }
}

