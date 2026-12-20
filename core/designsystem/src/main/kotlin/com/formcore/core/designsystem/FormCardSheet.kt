package com.formcore.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

private val LocalFormSheetDismiss = staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * Centered floating card container for forms, pickers, details, and catalogs (R7a).
 * - Sizes to content (`wrapContentHeight`) up to tier cap (S <= 45%, M <= 70%, L <= 90%).
 * - Horizontal margin 12dp (`FormTokens.sheetHorizontalMargin`), centered up to 560dp width.
 * - Transparent Dialog backdrop so the root `FormOverlayBlurHost` smoothly blurs underlying content; never overlapped by bottom navigation bar.
 * - Header and optional Footer remain pinned; only Body scrolls.
 */
@Composable
fun FormCardSheet(
    onDismissRequest: () -> Unit,
    title: String,
    size: FormCardSheetSize,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    FormCardSheet(
        onDismissRequest = onDismissRequest,
        size = size,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        header = {
            FormSheetHeader(
                title = title,
                subtitle = subtitle,
                leadingIcon = leadingIcon,
                leadingAction = leadingAction,
                trailingActions = trailingActions,
                onDismiss = onDismissRequest,
            )
        },
        footer = footer,
        body = body,
    )
}

@Composable
fun FormCardSheet(
    onDismissRequest: () -> Unit,
    size: FormCardSheetSize,
    header: @Composable () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val maxCardHeight = FormCardSheetSizing.maxCardHeightDp(screenHeightDp, size).dp
    val scrimInteraction = remember { MutableInteractionSource() }
    val blurController = LocalFormOverlayBlurController.current
    val bottomClearancePx = with(density) { (FormTokens.sheetVerticalMargin * 2f).toPx() }
    val fallbackSlideDistancePx = with(density) { (screenHeightDp * 0.45f).dp.toPx() }
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val dismissVelocityPx = with(density) { 800.dp.toPx() }
    var measuredHeightPx by remember { mutableIntStateOf(0) }
    var enterTriggered by remember { mutableStateOf(effectiveReduced) }
    var isDismissing by remember { mutableStateOf(false) }
    val enterProgress = remember { Animatable(if (effectiveReduced) 1f else 0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    val slideDistancePx = if (measuredHeightPx > 0) {
        measuredHeightPx.toFloat() + bottomClearancePx
    } else {
        fallbackSlideDistancePx
    }

    fun visualProgressFraction(): Float {
        if (!effectiveReduced && measuredHeightPx <= 0) return 0f
        val dragFraction = (dragOffsetY.value / slideDistancePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        return (enterProgress.value.coerceIn(0f, 1f) * (1f - dragFraction)).coerceIn(0f, 1f)
    }

    val requestAnimatedDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (!effectiveReduced && measuredHeightPx > 0) {
                    enterProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
                currentOnDismiss()
                yield()
                isDismissing = false
                if (!effectiveReduced && enterProgress.value < 1f) {
                    enterProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
            }
        }
    }

    LaunchedEffect(effectiveReduced) {
        if (effectiveReduced) {
            enterTriggered = true
            enterProgress.snapTo(1f)
            dragOffsetY.snapTo(0f)
        } else if (!enterTriggered) {
            snapshotFlow { measuredHeightPx }.first { it > 0 }
            enterTriggered = true
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = FormMotion.SpringSheet,
            )
        }
    }

    if (blurController != null) {
        DisposableEffect(blurController) {
            val unregister = blurController.registerProgressProvider {
                visualProgressFraction()
            }
            onDispose { unregister() }
        }
    }

    val headerDragModifier = Modifier.pointerInput(effectiveReduced, dismissThresholdPx, slideDistancePx) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
            onDragStart = {
                velocityTracker.resetTracking()
            },
            onVerticalDrag = { change, dragAmount ->
                if (isDismissing) return@detectVerticalDragGestures
                change.consume()
                velocityTracker.addPosition(change.uptimeMillis, change.position)
                val next = (dragOffsetY.value + dragAmount).coerceAtLeast(0f)
                coroutineScope.launch {
                    dragOffsetY.snapTo(next)
                }
            },
            onDragEnd = {
                if (isDismissing) return@detectVerticalDragGestures
                val velocityY = velocityTracker.calculateVelocity().y
                val shouldDismiss = dragOffsetY.value >= dismissThresholdPx || velocityY >= dismissVelocityPx
                coroutineScope.launch {
                    if (shouldDismiss) {
                        isDismissing = true
                        if (!effectiveReduced) {
                            dragOffsetY.animateTo(
                                targetValue = slideDistancePx,
                                animationSpec = FormMotion.SpringSheet,
                                initialVelocity = velocityY,
                            )
                        }
                        currentOnDismiss()
                        yield()
                        isDismissing = false
                        if (dragOffsetY.value > 0f) {
                            if (effectiveReduced) {
                                dragOffsetY.snapTo(0f)
                            } else {
                                dragOffsetY.animateTo(0f, animationSpec = FormMotion.SpringSheet)
                            }
                        }
                    } else {
                        if (effectiveReduced) {
                            dragOffsetY.snapTo(0f)
                        } else {
                            dragOffsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = FormMotion.SpringSheet,
                                initialVelocity = velocityY,
                            )
                        }
                    }
                }
            },
            onDragCancel = {
                coroutineScope.launch {
                    if (effectiveReduced) {
                        dragOffsetY.snapTo(0f)
                    } else {
                        dragOffsetY.animateTo(0f, animationSpec = FormMotion.SpringSheet)
                    }
                }
            },
        )
    }

    RegisterFormOverlayEffect()

    Dialog(
        onDismissRequest = requestAnimatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
        ),
    ) {
        ClearDialogWindowDimEffect()

        Box(modifier = Modifier.fillMaxSize()) {
            // Outside-tap dismiss layer; when FormOverlayBlurHost is absent, fades scrim in 1:1 lockstep
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (blurController == null) {
                            val progress = visualProgressFraction()
                            if (progress > 0.002f) {
                                drawRect(color = Color.Black.copy(alpha = 0.50f * progress))
                            }
                        }
                    }
                    .then(
                        if (dismissOnClickOutside) {
                            Modifier.clickable(
                                indication = null,
                                interactionSource = scrimInteraction,
                                onClick = requestAnimatedDismiss,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                    .imePadding(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = FormTokens.sheetMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxCardHeight)
                        .onSizeChanged { layoutSize ->
                            if (layoutSize.height > 0 && measuredHeightPx != layoutSize.height) {
                                measuredHeightPx = layoutSize.height
                            }
                        }
                        .graphicsLayer {
                            if (!effectiveReduced && measuredHeightPx <= 0) {
                                alpha = 0f
                                translationY = slideDistancePx
                            } else {
                                val p = enterProgress.value.coerceIn(0f, 1.05f)
                                alpha = if (enterProgress.value <= 0f && !effectiveReduced) 0f else 1f
                                translationY = (1f - p) * slideDistancePx + dragOffsetY.value
                            }
                        },
                    shape = RoundedCornerShape(
                        topStart = FormTokens.sheetCornerRadius,
                        topEnd = FormTokens.sheetCornerRadius,
                        bottomStart = 0.dp,
                        bottomEnd = 0.dp,
                    ),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    CompositionLocalProvider(LocalFormSheetDismiss provides requestAnimatedDismiss) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(headerDragModifier),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(36.dp)
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(colors.borderElevated),
                                    )
                                }
                                header()
                            }
                            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false)
                                    .then(if (footer == null) Modifier.navigationBarsPadding() else Modifier),
                            ) {
                                body()
                            }

                            if (footer != null) {
                                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .navigationBarsPadding()
                                        .padding(
                                            horizontal = FormTokens.sheetContentPaddingHorizontal,
                                            vertical = FormTokens.sheetFooterPaddingVertical,
                                        ),
                                ) {
                                    footer()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormSheetHeader(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = FormTheme.colors.mintPrimary,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (leadingAction != null) 6.dp else FormTokens.sheetContentPaddingHorizontal,
                end = 6.dp,
                top = FormTokens.sheetHeaderPaddingVertical,
                bottom = FormTokens.sheetHeaderPaddingVertical,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingAction != null) {
                leadingAction()
            } else if (leadingIcon != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(FormTokens.controlCornerRadius)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = leadingIconTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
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
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (trailingActions != null) {
                trailingActions()
            }
            val animatedSheetDismiss = LocalFormSheetDismiss.current
            IconButton(onClick = { animatedSheetDismiss?.invoke() ?: onDismiss() }) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    tint = colors.textSecondary,
                )
            }
        }
    }
}

/**
 * Centered compact dialog container for confirmations and 2–4 option pickers.
 * Wraps content height with 16dp outer margins, respects systemBars/IME insets,
 * and animates scale+fade in 1:1 lockstep with FormOverlayBlurHost using FormMotion.SpringSheet.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FormCompactDialog(
    onDismissRequest: () -> Unit,
    title: String,
    icon: ImageVector? = null,
    iconTint: Color = FormTheme.colors.mintPrimary,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val maxDialogHeight = (screenHeightDp * 0.85f).dp
    val scrimInteraction = remember { MutableInteractionSource() }
    val blurController = LocalFormOverlayBlurController.current
    var enterTriggered by remember { mutableStateOf(effectiveReduced) }
    var isDismissing by remember { mutableStateOf(false) }
    val enterProgress = remember { Animatable(if (effectiveReduced) 1f else 0f) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    fun visualProgressFraction(): Float = enterProgress.value.coerceIn(0f, 1f)

    val requestAnimatedDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (!effectiveReduced) {
                    enterProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
                currentOnDismiss()
                yield()
                isDismissing = false
                if (!effectiveReduced && enterProgress.value < 1f) {
                    enterProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
            }
        }
    }

    LaunchedEffect(effectiveReduced) {
        if (effectiveReduced) {
            enterTriggered = true
            enterProgress.snapTo(1f)
        } else if (!enterTriggered) {
            enterTriggered = true
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = FormMotion.SpringSheet,
            )
        }
    }

    if (blurController != null) {
        DisposableEffect(blurController) {
            val unregister = blurController.registerProgressProvider {
                visualProgressFraction()
            }
            onDispose { unregister() }
        }
    }

    RegisterFormOverlayEffect()

    Dialog(
        onDismissRequest = requestAnimatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        ClearDialogWindowDimEffect()

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (blurController == null) {
                            val progress = visualProgressFraction()
                            if (progress > 0.002f) {
                                drawRect(color = Color.Black.copy(alpha = 0.50f * progress))
                            }
                        }
                    }
                    .clickable(
                        indication = null,
                        interactionSource = scrimInteraction,
                        onClick = requestAnimatedDismiss,
                    ),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .displayCutoutPadding()
                    .imePadding()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = FormTokens.compactDialogMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxDialogHeight)
                        .graphicsLayer {
                            val p = enterProgress.value.coerceIn(0f, 1.05f)
                            val scale = 0.94f + 0.06f * p
                            alpha = enterProgress.value.coerceIn(0f, 1f)
                            scaleX = scale
                            scaleY = scale
                        },
                    shape = RoundedCornerShape(FormTokens.dialogCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FormTokens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(FormTokens.sectionSpacing),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (icon != null) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                        .background(colors.surfaceElevated)
                                        .border(1.dp, colors.borderElevated, RoundedCornerShape(FormTokens.controlCornerRadius)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = iconTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .miuixOverscroll()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
                            content = content,
                        )

                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            buttons()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen modal editor container with status-bar, navigation-bar, and IME insets.
 * Header and optional footer stay pinned; body fills remaining vertical space and scrolls.
 */
@Composable
fun FormFullScreenSheet(
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    dismissOnBackPress: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val fallbackSlideDistancePx = with(density) { (screenHeightDp * 0.12f).dp.toPx() }
    val blurController = LocalFormOverlayBlurController.current
    var isDismissing by remember { mutableStateOf(false) }
    val enterProgress = remember { Animatable(if (effectiveReduced) 1f else 0f) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    val requestAnimatedDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (!effectiveReduced) {
                    enterProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
                currentOnDismiss()
                yield()
                isDismissing = false
            }
        }
    }

    LaunchedEffect(effectiveReduced) {
        if (effectiveReduced) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = FormMotion.SpringSheet,
            )
        }
    }

    if (blurController != null) {
        DisposableEffect(blurController) {
            val unregister = blurController.registerProgressProvider {
                enterProgress.value.coerceIn(0f, 1f)
            }
            onDispose { unregister() }
        }
    }

    RegisterFormOverlayEffect()

    Dialog(
        onDismissRequest = requestAnimatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = false,
        ),
    ) {
        ClearDialogWindowDimEffect()

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = enterProgress.value.coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * fallbackSlideDistancePx
                },
            color = colors.canvasBg,
        ) {
            CompositionLocalProvider(LocalFormSheetDismiss provides requestAnimatedDismiss) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                        .imePadding(),
                ) {
                    FormSheetHeader(
                        title = title,
                        subtitle = subtitle,
                        leadingIcon = leadingIcon,
                        leadingAction = leadingAction,
                        trailingActions = trailingActions,
                        onDismiss = requestAnimatedDismiss,
                    )
                    HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(if (footer == null) Modifier.navigationBarsPadding() else Modifier),
                    ) {
                        body()
                    }

                    if (footer != null) {
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(
                                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                                    vertical = FormTokens.sheetFooterPaddingVertical,
                                ),
                        ) {
                            footer()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Shared Material3 ModalBottomSheet wrapper integrated with FORM Core's root overlay blur
 * and transparent dialog backdrop (no stacked heavy dark dim).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    containerColor: Color = FormTheme.colors.surfaceCard,
    contentColor: Color = FormTheme.colors.textPrimary,
    dragHandle: (@Composable () -> Unit)? = {
        BottomSheetDefaults.DragHandle(color = FormTheme.colors.borderElevated)
    },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit,
) {
    RegisterFormOverlayEffect()

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        scrimColor = Color.Transparent,
        dragHandle = dragHandle,
        properties = properties,
    ) {
        ClearDialogWindowDimEffect()
        content()
    }
}
