package com.formcore.feature.workouts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.AnimatedCheckmarkIcon
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.effectiveType
import androidx.compose.runtime.getValue

@Composable
internal fun WeightProgressTile(
    weightText: String,
    unitSublabel: String,
    progressFraction: Float,
    clickable: Boolean,
    onClick: () -> Unit,
    valueColor: Color = FormTheme.colors.textPrimary,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val animatedSweepFraction by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandard),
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
                    color = valueColor,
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
    setType: SetType = SetType.WORKING,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val fillColor by animateColorAsState(
        targetValue = when {
            completed -> colors.mintPrimary
            else -> colors.activeInsetBg
        },
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor),
        label = "setCircleFill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            invalid -> colors.danger
            completed || current -> colors.mintPrimary
            setType == SetType.WARMUP -> colors.warning.copy(alpha = 0.75f)
            setType == SetType.FAILURE -> colors.danger.copy(alpha = 0.75f)
            else -> colors.activeRingTrack
        },
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor),
        label = "setCircleBorder",
    )

    Box(
        modifier = modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(
                onClickLabel = "Отметить подход $setNumber",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ActivePlayerTokens.setCircleSize)
                .pressScale(targetScale = 0.90f)
                .clip(CircleShape)
                .background(fillColor)
                .border(
                    width = ActivePlayerTokens.setCircleStrokeWidth,
                    color = borderColor,
                    shape = CircleShape,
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
                setType != SetType.WORKING -> {
                    val miniCode = when (setType) {
                        SetType.WARMUP -> "Р"
                        SetType.DROP_SET -> "Д"
                        SetType.FAILURE -> "!"
                        SetType.AMRAP -> "A"
                        SetType.BACK_OFF -> "О"
                        SetType.WORKING -> ""
                    }
                    Text(
                        text = miniCode,
                        color = when (setType) {
                            SetType.WARMUP -> colors.warning
                            SetType.FAILURE -> colors.danger
                            else -> colors.textSecondary
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

internal fun sanitizeDecimalInput(raw: String, maxLength: Int = 6): String {
    val normalized = raw.replace(',', '.')
    val result = StringBuilder()
    var hasDot = false
    for (ch in normalized) {
        when {
            ch.isDigit() -> result.append(ch)
            ch == '.' && !hasDot -> {
                result.append(ch)
                hasDot = true
            }
        }
        if (result.length >= maxLength) break
    }
    return result.toString()
}

internal fun sanitizeIntegerInput(raw: String, maxLength: Int = 3): String =
    raw.filter { it.isDigit() }.take(maxLength)

@Composable
internal fun InlineNumericStepperField(
    valueText: String,
    placeholder: String,
    controlsEnabled: Boolean,
    keyboardType: KeyboardType,
    imeAction: ImeAction,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onKeyboardAction: () -> Unit,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    stepperButtonSize: Dp = 44.dp,
    fieldHeight: Dp = 52.dp,
    decrementTag: String = "",
    incrementTag: String = "",
    valueTag: String = "",
    decrementDescription: String = "Уменьшить",
    incrementDescription: String = "Увеличить",
    valueColor: Color = FormTheme.colors.textPrimary,
) {
    val colors = FormTheme.colors
    val containerShape = RoundedCornerShape(ActivePlayerTokens.stepperGroupCornerRadius)
    val buttonShape = RoundedCornerShape(ActivePlayerTokens.stepperButtonCornerRadius + 3.dp)
    val inputFocusRequester = focusRequester ?: remember { FocusRequester() }
    val textStyle = TabularMetricStyle.copy(
        fontFamily = FontFamily.Monospace,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        color = valueColor,
        textAlign = TextAlign.Center,
    )

    Surface(
        modifier = modifier.height(fieldHeight),
        shape = containerShape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(stepperButtonSize)
                    .then(if (decrementTag.isNotEmpty()) Modifier.testTag(decrementTag) else Modifier)
                    .graphicsLayer { alpha = if (controlsEnabled) 1f else 0.35f }
                    .pressScale(enabled = controlsEnabled, targetScale = 0.92f)
                    .clip(buttonShape)
                    .background(colors.activeControlBg)
                    .clickable(enabled = controlsEnabled, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = decrementDescription,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = controlsEnabled) {
                        inputFocusRequester.requestFocus()
                    },
                contentAlignment = Alignment.Center,
            ) {
                BasicTextField(
                    value = valueText,
                    onValueChange = onValueChange,
                    enabled = controlsEnabled,
                    singleLine = true,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(colors.mintPrimary),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = imeAction,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onKeyboardAction() },
                        onNext = { onKeyboardAction() },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(inputFocusRequester)
                        .onFocusChanged { onFocusChanged(it.isFocused) }
                        .then(if (valueTag.isNotEmpty()) Modifier.testTag(valueTag) else Modifier),
                    decorationBox = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (valueText.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    color = colors.textSecondary.copy(alpha = 0.6f),
                                    style = textStyle.copy(color = colors.textSecondary.copy(alpha = 0.6f)),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.clearAndSetSemantics {},
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            Box(
                modifier = Modifier
                    .size(stepperButtonSize)
                    .then(if (incrementTag.isNotEmpty()) Modifier.testTag(incrementTag) else Modifier)
                    .graphicsLayer { alpha = if (controlsEnabled) 1f else 0.35f }
                    .pressScale(enabled = controlsEnabled, targetScale = 0.92f)
                    .clip(buttonShape)
                    .background(colors.activeMintPillBg)
                    .border(ActivePlayerTokens.borderThickness, colors.mintGlowBorder, buttonShape)
                    .clickable(enabled = controlsEnabled, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = incrementDescription,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

internal enum class ActiveEffortPicker {
    TYPE,
    RIR,
    RPE,
}

@Composable
internal fun ActiveSetSelectorStrip(
    sets: List<ExerciseSet>,
    selectedIdx: Int,
    exerciseIndex: Int,
    onSelectSet: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sets.forEachIndexed { idx, st ->
            val selected = idx == selectedIdx
            val type = st.setType.effectiveType()
            val chipBg = when {
                selected -> colors.activeMintPillBg
                st.completed -> colors.inspectorCompletedBg
                else -> colors.activeInsetBg
            }
            val chipBorder = when {
                selected -> colors.mintPrimary
                st.completed -> colors.inspectorCompletedBorder
                type == SetType.WARMUP -> colors.warning.copy(alpha = 0.55f)
                else -> colors.activeInsetBorder
            }
            val label = buildString {
                if (st.completed) append("✓ ")
                append("#${idx + 1}")
                if (type != SetType.WORKING) {
                    append(" · ${type.shortBadgeRu}")
                }
            }
            Surface(
                modifier = Modifier
                    .testTag("workout_ex_${exerciseIndex}_select_set_$idx")
                    .pressScale(targetScale = 0.95f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(
                        onClickLabel = "Выбрать подход ${idx + 1}",
                        onClick = { onSelectSet(idx) },
                    ),
                shape = RoundedCornerShape(10.dp),
                color = chipBg,
                border = BorderStroke(1.dp, chipBorder),
            ) {
                Text(
                    text = label,
                    color = when {
                        selected -> colors.mintPrimary
                        type == SetType.WARMUP -> colors.warning
                        st.completed -> colors.textPrimary
                        else -> colors.textSecondary
                    },
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                )
            }
        }
    }
}

@Composable
internal fun ActiveEffortControlBar(
    setType: SetType,
    rir: Int?,
    rpe: Int?,
    expandedPicker: ActiveEffortPicker?,
    exerciseIndex: Int,
    enabled: Boolean,
    onTogglePicker: (ActiveEffortPicker) -> Unit,
) {
    val colors = FormTheme.colors
    val typeAccent = when (setType) {
        SetType.WARMUP -> colors.warning
        SetType.FAILURE -> colors.danger
        SetType.DROP_SET, SetType.AMRAP -> colors.mintPrimary
        SetType.BACK_OFF -> colors.textSecondary
        SetType.WORKING -> colors.textPrimary
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EffortSegmentedButton(
            label = setType.labelRu,
            highlighted = expandedPicker == ActiveEffortPicker.TYPE || setType != SetType.WORKING,
            accentColor = typeAccent,
            enabled = enabled,
            testTag = "workout_ex_${exerciseIndex}_set_type_pill",
            onClick = { onTogglePicker(ActiveEffortPicker.TYPE) },
            modifier = Modifier.weight(1.25f),
        )
        EffortSegmentedButton(
            label = "RIR ${rir?.toString() ?: "—"}",
            highlighted = expandedPicker == ActiveEffortPicker.RIR || rir != null,
            accentColor = if (rir != null || expandedPicker == ActiveEffortPicker.RIR) colors.mintPrimary else colors.textSecondary,
            enabled = enabled,
            testTag = "workout_ex_${exerciseIndex}_rir_pill",
            onClick = { onTogglePicker(ActiveEffortPicker.RIR) },
            modifier = Modifier.weight(0.95f),
        )
        EffortSegmentedButton(
            label = "RPE ${rpe?.toString() ?: "—"}",
            highlighted = expandedPicker == ActiveEffortPicker.RPE || rpe != null,
            accentColor = if (rpe != null || expandedPicker == ActiveEffortPicker.RPE) colors.mintPrimary else colors.textSecondary,
            enabled = enabled,
            testTag = "workout_ex_${exerciseIndex}_rpe_pill",
            onClick = { onTogglePicker(ActiveEffortPicker.RPE) },
            modifier = Modifier.weight(0.95f),
        )
    }
}

@Composable
private fun EffortSegmentedButton(
    label: String,
    highlighted: Boolean,
    accentColor: Color,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .height(36.dp)
            .testTag(testTag)
            .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
            .pressScale(enabled = enabled, targetScale = 0.96f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) colors.activeMintPillBg else colors.activeInsetBg,
        border = BorderStroke(
            width = ActivePlayerTokens.borderThickness,
            color = if (highlighted) colors.mintGlowBorder else colors.activeInsetBorder,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = accentColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ActiveEffortPickerPanel(
    expandedPicker: ActiveEffortPicker,
    currentType: SetType,
    currentRir: Int?,
    currentRpe: Int?,
    exerciseIndex: Int,
    onSelectType: (SetType) -> Unit,
    onSelectRir: (Int?) -> Unit,
    onSelectRpe: (Int?) -> Unit,
    onClose: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when (expandedPicker) {
                        ActiveEffortPicker.TYPE -> "Тип подхода"
                        ActiveEffortPicker.RIR -> "RIR · повторов в запасе (0–10)"
                        ActiveEffortPicker.RPE -> "RPE · субъективная тяжесть (1–10)"
                    },
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (expandedPicker == ActiveEffortPicker.RIR && currentRir != null) {
                        Text(
                            text = "Сбросить",
                            color = colors.danger,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .testTag("workout_ex_${exerciseIndex}_rir_clear")
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectRir(null) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    } else if (expandedPicker == ActiveEffortPicker.RPE && currentRpe != null) {
                        Text(
                            text = "Сбросить",
                            color = colors.danger,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .testTag("workout_ex_${exerciseIndex}_rpe_clear")
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSelectRpe(null) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = "Готово",
                        color = colors.mintPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
            }

            when (expandedPicker) {
                ActiveEffortPicker.TYPE -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SetType.entries.forEach { type ->
                            val selected = type == currentType
                            val activeAccent = when (type) {
                                SetType.WARMUP -> colors.warning
                                SetType.FAILURE -> colors.danger
                                else -> colors.mintPrimary
                            }
                            Surface(
                                modifier = Modifier
                                    .testTag("workout_ex_${exerciseIndex}_set_type_option_${type.name}")
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSelectType(type) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) colors.activeMintPillBg else colors.surfaceCard,
                                border = BorderStroke(1.dp, if (selected) activeAccent else colors.borderSubtle),
                            ) {
                                Text(
                                    text = type.labelRu,
                                    color = if (selected) activeAccent else colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = currentType.descriptionRu,
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                    )
                }

                ActiveEffortPicker.RIR -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        for (value in SetEffortMath.MIN_RIR..SetEffortMath.MAX_RIR) {
                            val selected = currentRir == value
                            Surface(
                                modifier = Modifier
                                    .testTag("workout_ex_${exerciseIndex}_rir_option_$value")
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSelectRir(if (selected) null else value) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) colors.mintPrimary else colors.surfaceCard,
                                border = BorderStroke(1.dp, if (selected) colors.mintPrimary else colors.borderSubtle),
                            ) {
                                Text(
                                    text = value.toString(),
                                    color = if (selected) colors.canvasBg else colors.textPrimary,
                                    style = TabularMetricStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }

                ActiveEffortPicker.RPE -> {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        for (value in SetEffortMath.MIN_RPE..SetEffortMath.MAX_RPE) {
                            val selected = currentRpe == value
                            Surface(
                                modifier = Modifier
                                    .testTag("workout_ex_${exerciseIndex}_rpe_option_$value")
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSelectRpe(if (selected) null else value) },
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) colors.mintPrimary else colors.surfaceCard,
                                border = BorderStroke(1.dp, if (selected) colors.mintPrimary else colors.borderSubtle),
                            ) {
                                Text(
                                    text = value.toString(),
                                    color = if (selected) colors.canvasBg else colors.textPrimary,
                                    style = TabularMetricStyle.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}


