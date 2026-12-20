package com.formcore.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    val effectiveReduced = rememberEffectiveReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && !effectiveReduced) FormMotion.PRESS_SCALE_DEFAULT else 1f,
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringPress),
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
    val effectiveReduced = rememberEffectiveReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && !effectiveReduced) FormMotion.PRESS_SCALE_DEFAULT else 1f,
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringPress),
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
    val effectiveReduced = rememberEffectiveReducedMotion()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && !isLoading && isPressed && !effectiveReduced) FormMotion.PRESS_SCALE_DEFAULT else 1f,
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringPress),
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
                transitionSpec = { FormMotion.fadeThroughContentTransform(reducedMotion = effectiveReduced) },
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
    val effectiveReduced = rememberEffectiveReducedMotion()
    var targetValue by remember {
        mutableIntStateOf(if (fromZero && !effectiveReduced) 0 else value)
    }
    LaunchedEffect(value, effectiveReduced) {
        targetValue = value
    }
    val displayed by animateIntAsState(
        targetValue = targetValue,
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardInt),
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

@Immutable
data class FormNavTabItem<T>(
    val route: T,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
)

val LocalFormUseNavigationRail = staticCompositionLocalOf { false }

/**
 * Applies top and horizontal safe-drawing insets (status bar, display cutouts, side navigation bar)
 * without forcing bottom padding so scrollable lists can extend smoothly behind the floating capsule.
 */
@Composable
fun Modifier.formScreenInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))

@Composable
fun formBottomNavContentPadding(extraSpacing: Dp = 12.dp): Dp {
    val navBarInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return if (LocalFormUseNavigationRail.current) {
        navBarInset + extraSpacing
    } else {
        FormTokens.bottomNavHeight + FormTokens.bottomNavBottomMargin + navBarInset + extraSpacing
    }
}

@Composable
fun <T> FormBottomNavigationBar(
    tabs: List<FormNavTabItem<T>>,
    currentRoute: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier,
    pagerPositionProvider: (() -> Float)? = null,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val isDenseBar = tabs.size >= 5
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)
    val horizontalPad = if (isDenseBar) 6.dp else 10.dp
    val itemGap = if (isDenseBar) 2.dp else 4.dp

    val animatedIndexState = if (pagerPositionProvider == null) {
        animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringPill),
            label = "navPillPosition",
        )
    } else {
        null
    }

    Surface(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .navigationBarsPadding()
            .padding(
                start = FormTokens.bottomNavHorizontalMargin,
                end = FormTokens.bottomNavHorizontalMargin,
                bottom = FormTokens.bottomNavBottomMargin,
            )
            .widthIn(max = FormTokens.bottomNavMaxWidth)
            .fillMaxWidth()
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
            val textMeasurer = rememberTextMeasurer()
            val labelMaxWidthPx = with(density) { (slotWidthPx - 4.dp.toPx()).toInt().coerceAtLeast(1) }
            val baseLabelSize = if (isDenseBar) 9f else 10f
            val resolvedLabelFontSize = remember(tabs, labelMaxWidthPx, density.density, density.fontScale, isDenseBar) {
                val candidates = listOf(baseLabelSize, 8.5f, 8f, 7.5f, 7f).distinct()
                var chosen = candidates.last()
                for (candidate in candidates) {
                    val allFit = tabs.all { tab ->
                        val measured = textMeasurer.measure(
                            text = tab.label,
                            style = TextStyle(
                                fontSize = candidate.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            softWrap = false,
                            maxLines = 1,
                            constraints = Constraints(maxWidth = labelMaxWidthPx),
                        )
                        !measured.hasVisualOverflow && measured.lineCount == 1
                    }
                    if (allFit) {
                        chosen = candidate
                        break
                    }
                }
                chosen.sp
            }

            // GPU-only sliding pill indicator
            Box(
                modifier = Modifier
                    .width(slotWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val maxIndex = (slotCount - 1).coerceAtLeast(0).toFloat()
                        val position = (
                            pagerPositionProvider?.invoke()
                                ?: animatedIndexState?.value
                                ?: selectedIndex.toFloat()
                            ).coerceIn(0f, maxIndex)
                        translationX = position * (slotWidthPx + gapPx)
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
                        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor),
                        label = "tabContentColor_$idx",
                    )
                    val iconScale = remember { Animatable(1f) }
                    LaunchedEffect(isSelected, effectiveReduced) {
                        if (isSelected && !effectiveReduced) {
                            iconScale.snapTo(1.12f)
                            iconScale.animateTo(1f, animationSpec = FormMotion.SpringPress)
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
                            .pressScale(targetScale = 0.96f)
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
                            fontSize = resolvedLabelFontSize,
                            lineHeight = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            softWrap = false,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun <T> FormNavigationRail(
    tabs: List<FormNavTabItem<T>>,
    currentRoute: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val selectedIndex = tabs.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 4.dp)
            .width(FormTokens.navRailWidth),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = FormTokens.bottomNavShadowElevation,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            tabs.forEachIndexed { idx, tab ->
                val isSelected = idx == selectedIndex
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor),
                    label = "railTabContentColor_$idx",
                )
                val pillColor by animateColorAsState(
                    targetValue = if (isSelected) colors.navActivePill else Color.Transparent,
                    animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor),
                    label = "railTabPillColor_$idx",
                )
                val pillBorder = if (isSelected) colors.mintGlowBorder else Color.Transparent

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .testTag("nav_tab_${tab.label}")
                        .clip(RoundedCornerShape(16.dp))
                        .background(pillColor)
                        .border(1.dp, pillBorder, RoundedCornerShape(16.dp))
                        .pressScale(targetScale = 0.96f)
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectTab(tab.route) },
                        )
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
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
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

private val previewNavTabs = listOf(
    FormNavTabItem(route = "overview", label = "Обзор", icon = Icons.Rounded.Home),
    FormNavTabItem(route = "workouts", label = "Тренировки", icon = Icons.Rounded.FitnessCenter),
    FormNavTabItem(route = "anatomy", label = "Анатомия", icon = Icons.Rounded.AccessibilityNew),
    FormNavTabItem(route = "stats", label = "Статистика", icon = Icons.Rounded.BarChart),
    FormNavTabItem(route = "profile", label = "Профиль", icon = Icons.Rounded.Person),
)

@Preview(name = "BottomNav 360dp Font 2.0", widthDp = 360, heightDp = 120, fontScale = 2.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Preview(name = "BottomNav 411dp Font 1.0", widthDp = 411, heightDp = 120, fontScale = 1.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Preview(name = "BottomNav Tablet 840dp", widthDp = 840, heightDp = 120, fontScale = 1.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Composable
private fun FormBottomNavigationBarPreview() {
    FormTheme(darkTheme = true) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            FormBottomNavigationBar(
                tabs = previewNavTabs,
                currentRoute = "workouts",
                onSelectTab = {},
            )
        }
    }
}

@Preview(name = "NavRail Landscape 840x520", widthDp = 140, heightDp = 520, fontScale = 1.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Preview(name = "NavRail Font 2.0", widthDp = 140, heightDp = 520, fontScale = 2.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Composable
private fun FormNavigationRailPreview() {
    FormTheme(darkTheme = true) {
        FormNavigationRail(
            tabs = previewNavTabs,
            currentRoute = "anatomy",
            onSelectTab = {},
        )
    }
}

