package com.formcore.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun FormSurfaceCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = FormTheme.tokens.cardPadding,
    shape: Shape = RoundedCornerShape(FormTheme.tokens.cardRadius),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceCard,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun FormEmeraldSheetCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val tokens = FormTheme.tokens
    val shape = RoundedCornerShape(tokens.cardRadius)
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceCard,
    ) {
        Column(
            modifier = Modifier.padding(tokens.cardPadding),
            content = content,
        )
    }
}

@Composable
fun FormElevatedActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val tokens = FormTheme.tokens
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.975f else 1f,
        animationSpec = FormMotion.enterTween(FormMotion.DURATION_INSTANT_MS),
        label = "elevatedBtnScale",
    )

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(tokens.controlRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.surfaceElevated,
            contentColor = colors.textPrimary,
        ),
        border = BorderStroke(1.dp, colors.borderElevated),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        content = content,
    )
}

@Composable
fun FormPrimaryMintButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val tokens = FormTheme.tokens
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && !reducedMotion) 0.98f else 1f,
        animationSpec = FormMotion.enterTween(FormMotion.DURATION_INSTANT_MS),
        label = "primaryBtnScale",
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(tokens.controlRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.mintPrimary,
            contentColor = Color.White,
            disabledContainerColor = colors.surfaceElevated,
            disabledContentColor = colors.textMuted,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        content = content,
    )
}

/**
 * Miuix HyperOS flat capsule segmented switcher.
 * Selected segment is slightly lighter neutral surface; zero checkmarks, zero tonal fills.
 */
@Composable
fun <T> FormSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val tokens = FormTheme.tokens
    val reducedMotion = LocalReducedMotion.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.controlRadius),
        color = colors.surfaceElevated,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) colors.surfaceElevatedHover else Color.Transparent,
                    animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(160),
                    label = "segBg",
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else colors.textSecondary,
                    animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(140),
                    label = "segText",
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 36.dp)
                        .clip(RoundedCornerShape(tokens.controlRadius - 2.dp))
                        .background(bgColor)
                        .clickable(role = Role.Tab) { onSelect(value) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun <T> FormSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelSelector: (T) -> String,
    onSelectOption: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    FormSegmentedControl(
        options = options.map { it to labelSelector(it) },
        selected = selectedOption,
        onSelect = onSelectOption,
        modifier = modifier,
    )
}

/**
 * Miuix HyperOS round iOS-style toggle switch.
 */
@Composable
fun FormMiuixSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val trackColor by animateColorAsState(
        targetValue = if (checked) colors.mintPrimary else colors.surfaceElevatedHover,
        animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(160),
        label = "miuixSwitchTrack",
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 3.dp,
        animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(160),
        label = "miuixSwitchThumb",
    )

    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.5f))
            .clickable(
                enabled = enabled,
                role = Role.Switch,
                onClick = { onCheckedChange(!checked) },
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .shadow(
                    elevation = 2.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.35f),
                )
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/**
 * Miuix HyperOS thick-track slider with saturated blue (#3482FF) active fill and white round thumb.
 */
@Composable
fun FormMiuixSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    step: Float = 0f,
    enabled: Boolean = true,
) {
    val colors = FormTheme.colors
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    fun mapOffsetToValue(xPx: Float, widthPx: Float): Float {
        val f = (xPx / widthPx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val raw = valueRange.start + f * span
        return if (step > 0f) {
            val snapped = ((raw - valueRange.start) / step).roundToInt() * step + valueRange.start
            snapped.coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            raw.coerceIn(valueRange.start, valueRange.endInclusive)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val density = LocalDensity.current
        val thumbSize = 22.dp
        val trackHeight = 14.dp
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val usablePx = (maxWidthPx - thumbPx).coerceAtLeast(1f)
        val thumbOffsetPx = (fraction * usablePx).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(enabled, valueRange, step, maxWidthPx) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { pos ->
                        currentOnValueChange(mapOffsetToValue(pos.x, maxWidthPx))
                    }
                }
                .pointerInput(enabled, valueRange, step, maxWidthPx) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        currentOnValueChange(mapOffsetToValue(change.position.x, maxWidthPx))
                    }
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            // Inactive thick track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(colors.surfaceElevatedHover),
            )
            // Active saturated blue fill
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceAtLeast(0.03f))
                    .height(trackHeight)
                    .clip(CircleShape)
                    .background(colors.mintPrimary),
            )
            // Circular white thumb
            Box(
                modifier = Modifier
                    .offset { IntOffset(x = thumbOffsetPx, y = 0) }
                    .size(thumbSize)
                    .shadow(
                        elevation = 3.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.45f),
                        spotColor = Color.Black.copy(alpha = 0.45f),
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color.Black.copy(alpha = 0.14f), CircleShape),
            )
        }
    }
}

/**
 * Miuix single-line settings row: label on the left, current value + double-chevron icon on the right.
 */
@Composable
fun <T> FormSettingsDropdownRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val colors = FormTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selected }?.second ?: ""

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = true }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = title,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = selectedLabel,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    imageVector = Icons.Rounded.UnfoldMore,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = colors.surfaceElevated,
        ) {
            options.forEach { (value, label) ->
                val isCurrent = value == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            text = label,
                            color = if (isCurrent) colors.mintPrimary else colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

@Composable
fun AnimatedCountText(
    value: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = FormTheme.colors.textPrimary,
) {
    val reducedMotion = LocalReducedMotion.current
    val displayed by animateIntAsState(
        targetValue = value,
        animationSpec = if (reducedMotion) {
            FormMotion.enterTween(0)
        } else {
            FormMotion.enterTween(FormMotion.DURATION_SHEET_MS)
        },
        label = "animatedCount",
    )
    Text(
        text = "$displayed$suffix",
        modifier = modifier,
        style = style.merge(TabularMetricStyle),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

data class FormNavTabItem<T>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
)

/**
 * Miuix HyperOS Bottom Navigation Bar:
 * - No pill/oval around active item.
 * - Active icon becomes filled and bright white, with a thin white horizontal indicator bar at the bottom.
 */
@Composable
fun <T> FormBottomNavigationBar(
    tabs: List<FormNavTabItem<T>>,
    currentRoute: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val isDenseBar = tabs.size >= 5

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = colors.canvasBg,
        border = BorderStroke(0.5.dp, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = if (isDenseBar) 6.dp else 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val isSelected = tab.route == currentRoute
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else colors.textSecondary,
                    animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(160),
                    label = "tabContentColor",
                )
                val indicatorAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(160),
                    label = "tabIndicatorAlpha",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectTab(tab.route) },
                        )
                        .padding(horizontal = 2.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                        contentDescription = tab.label,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = tab.label,
                        color = contentColor,
                        fontSize = if (isDenseBar) 9.sp else 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(3.dp)
                            .graphicsLayer { alpha = indicatorAlpha }
                            .clip(CircleShape)
                            .background(Color.White),
                    )
                }
            }
        }
    }
}
