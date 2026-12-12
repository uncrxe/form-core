package com.formcore.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FormSurfaceCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = FormTokens.cardPadding,
    shape: Shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun FormSection(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (trailing != null) {
                Spacer(modifier = Modifier.width(8.dp))
                trailing()
            }
        }
        content()
    }
}

@Composable
fun FormListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    titleColor: Color? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    expandedContent: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
        color = if (selected) colors.inspectorCompletedBg else colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (selected) colors.inspectorCompletedBorder else colors.borderSubtle,
        ),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = FormTokens.listRowMinHeight)
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (leadingContent != null) {
                    leadingContent()
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = titleColor ?: if (enabled) colors.textPrimary else colors.textMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (trailingContent != null) {
                    trailingContent()
                }
            }
            if (expandedContent != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    content = expandedContent,
                )
            }
        }
    }
}

@Composable
fun FormTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = FormTheme.colors.mintPrimary,
    icon: ImageVector? = null,
    sublabel: String? = null,
) {
    val colors = FormTheme.colors
    val isWarningOrDanger = accentColor == colors.warning || accentColor == colors.danger
    val containerColor = when {
        selected && isWarningOrDanger -> accentColor.copy(alpha = 0.12f)
        selected -> colors.inspectorCompletedBg
        else -> colors.surfaceElevated
    }
    val borderColor = if (selected) accentColor else colors.borderSubtle
    val labelColor = if (selected) accentColor else colors.textPrimary

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = FormTokens.tileMinHeight)
            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) accentColor else colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Column(
                horizontalAlignment = if (icon == null) Alignment.CenterHorizontally else Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = labelColor,
                    textAlign = if (icon == null) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!sublabel.isNullOrBlank()) {
                    Text(
                        text = sublabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun FormInlineEmptyState(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector = Icons.Rounded.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .staggeredAppear(index = 0, key = "empty_$title", stepDelayMs = 0),
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                        .clickable(onClick = onAction),
                    shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                    color = colors.inspectorCompletedBg,
                    border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.mintPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun FormChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = FormTheme.colors.mintPrimary,
) {
    val colors = FormTheme.colors
    val isWarningOrDanger = accentColor == colors.warning || accentColor == colors.danger
    val container = when {
        !enabled -> colors.surfaceCard
        selected && isWarningOrDanger -> accentColor.copy(alpha = 0.14f)
        selected -> colors.inspectorCompletedBg
        else -> colors.surfaceElevated
    }
    val border = when {
        !enabled && selected -> colors.borderElevated
        !enabled -> colors.borderSubtle
        selected -> accentColor
        else -> colors.borderSubtle
    }
    val textColor = when {
        !enabled -> colors.textMuted
        selected -> accentColor
        else -> colors.textSecondary
    }

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .pressScale(enabled = enabled, targetScale = 0.95f)
            .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(FormTokens.chipCornerRadius),
        color = container,
        border = BorderStroke(1.dp, border),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun FormSheetTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 4,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!label.isNullOrBlank()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotBlank()) {
                {
                    Text(
                        text = placeholder,
                        color = colors.textMuted,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                null
            },
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceElevated,
                unfocusedContainerColor = colors.surfaceElevated,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.borderElevated,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                cursorColor = colors.mintPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun FormSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
            .clickable { onCheckedChange(!checked) },
        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = FormTokens.listRowMinHeight)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.canvasBg,
                    checkedTrackColor = colors.mintPrimary,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.surfaceCard,
                    uncheckedBorderColor = colors.borderElevated,
                ),
            )
        }
    }
}

@Composable
fun FormSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color = FormTheme.colors.textSecondary,
    containerColor: Color = FormTheme.colors.surfaceElevated,
    borderColor: Color = FormTheme.colors.borderElevated,
    content: @Composable RowScope.() -> Unit,
) {
    val animationMode = LocalAnimationMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && animationMode.allowsEssentialMotion) 0.975f else 1f,
        animationSpec = if (animationMode.isOff) snap() else FormMotion.SpringSnappy,
        label = "secondaryBtnScale",
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = textColor,
        ),
        border = BorderStroke(1.dp, borderColor),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        content = content,
    )
}

@Composable
fun FormElevatedActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && animationMode.allowsEssentialMotion) 0.975f else 1f,
        animationSpec = if (animationMode.isOff) snap() else FormMotion.SpringSnappy,
        label = "elevatedBtnScale",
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
        shape = RoundedCornerShape(14.dp),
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
    isLoading: Boolean = false,
    isSuccess: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && !isLoading && isPressed && animationMode.allowsEssentialMotion) 0.975f else 1f,
        animationSpec = if (animationMode.isOff) snap() else FormMotion.SpringSnappy,
        label = "primaryBtnScale",
    )
    val stateKey = when {
        isLoading -> 1
        isSuccess -> 2
        else -> 0
    }

    Button(
        onClick = onClick,
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.mintPrimary,
            contentColor = colors.canvasBg,
            disabledContainerColor = colors.surfaceElevated,
            disabledContentColor = colors.textMuted,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    ) {
        if (!isLoading && !isSuccess) {
            content()
        } else {
            AnimatedContent(
                targetState = stateKey,
                transitionSpec = { FormMotion.fadeThroughContentTransform(animationMode) },
                label = "primaryBtnState",
            ) { modeState ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    when (modeState) {
                        1 -> CircularProgressIndicator(
                            color = colors.mintPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp),
                        )
                        2 -> AnimatedCheckmarkIcon(
                            checked = true,
                            tint = colors.canvasBg,
                            modifier = Modifier.size(18.dp),
                        )
                        else -> content()
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedCountText(
    value: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    fromZero: Boolean = false,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = FormTheme.colors.textPrimary,
) {
    val animationMode = LocalAnimationMode.current
    var targetValue by remember {
        mutableIntStateOf(if (fromZero && animationMode.allowsFullMotion) 0 else value)
    }
    LaunchedEffect(value, animationMode) {
        targetValue = value
    }
    val displayed by animateIntAsState(
        targetValue = targetValue,
        animationSpec = when {
            animationMode.isOff -> tween(0)
            !animationMode.allowsFullMotion -> FormMotion.enterTween(140)
            else -> FormMotion.enterTween(FormMotion.DURATION_SHEET_MS)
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

@Composable
fun formBottomNavContentPadding(extraSpacing: Dp = 12.dp): Dp {
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return FormTokens.bottomNavHeight + FormTokens.bottomNavBottomMargin + navBarInset + extraSpacing
}

@Composable
fun <T> FormBottomNavigationBar(
    tabs: List<FormNavTabItem<T>>,
    currentRoute: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val isDenseBar = tabs.size >= 5
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val horizontalPad = if (isDenseBar) 6.dp else 10.dp
    val itemGap = if (isDenseBar) 2.dp else 4.dp

    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = if (animationMode.isOff) snap() else FormMotion.SpringPill,
        label = "navPillPosition",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(
                start = FormTokens.bottomNavHorizontalMargin,
                end = FormTokens.bottomNavHorizontalMargin,
                bottom = FormTokens.bottomNavBottomMargin,
            )
            .height(FormTokens.bottomNavHeight),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
        shape = CircleShape,
        shadowElevation = FormTokens.bottomNavShadowElevation,
        tonalElevation = 0.dp,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = horizontalPad, vertical = 6.dp),
        ) {
            val density = LocalDensity.current
            val gapPx = with(density) { itemGap.toPx() }
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val slotCount = tabs.size.coerceAtLeast(1)
            val slotWidthPx = ((totalWidthPx - gapPx * (slotCount - 1)) / slotCount).coerceAtLeast(1f)
            val slotWidthDp = with(density) { slotWidthPx.toDp() }

            // GPU-only sliding pill indicator
            Box(
                modifier = Modifier
                    .width(slotWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = animatedIndex * (slotWidthPx + gapPx)
                    }
                    .clip(CircleShape)
                    .background(colors.navActivePill)
                    .border(1.dp, colors.mintGlowBorder, CircleShape),
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(itemGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val isSelected = idx == selectedIndex
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) colors.mintPrimary else colors.textSecondary,
                        animationSpec = FormMotion.tweenFor(animationMode, 160),
                        label = "tabContentColor_$idx",
                    )
                    val iconScale = remember { Animatable(1f) }
                    LaunchedEffect(isSelected, animationMode) {
                        if (isSelected && animationMode.allowsFullMotion) {
                            iconScale.snapTo(1.13f)
                            iconScale.animateTo(1f, animationSpec = FormMotion.SpringSnappy)
                        } else if (iconScale.value != 1f) {
                            iconScale.snapTo(1f)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("nav_tab_${tab.label}")
                            .clip(CircleShape)
                            .pressScale(targetScale = 0.94f)
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelectTab(tab.route) },
                            )
                            .padding(horizontal = 2.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    val s = iconScale.value
                                    scaleX = s
                                    scaleY = s
                                },
                        )
                        Text(
                            text = tab.label,
                            color = contentColor,
                            fontSize = if (isDenseBar) 9.sp else 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
