package com.formcore.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

internal val LocalFormSheetDismiss = staticCompositionLocalOf<(() -> Unit)?> { null }

const val FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION: Float = 0.85f
val FormFloatingCardOuterMargin: Dp = 16.dp

enum class FormFloatingCardPlacement {
    /** Floating card anchored near the bottom edge with 16dp outer margins. */
    BOTTOM,

    /** Floating card centered on screen for compact confirmations and 2–4 option pickers. */
    CENTER,
}

@Composable
fun FormFloatingCardDragHandle(
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Box(
        modifier = modifier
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
}

/**
 * Shared standalone floating card container for all FORM Core overlays (sheets, forms, catalogs,
 * pickers, and compact confirmations).
 *
 * - Rounded corners on all 4 sides using existing [FormTokens.sheetCornerRadius].
 * - 16dp outer margin from left, right, and bottom edges; respects status bar, navigation bar,
 *   display cutout, and IME via [WindowInsets.safeDrawing].
 * - Uses existing card colors only ([FormColors.surfaceCard] and [FormColors.borderSubtle]).
 * - Wraps content height up to [FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION] (85% of screen height).
 * - Animates card and scrim together from a single state and single spring ([FormMotion.SpringSheet]).
 * - Underlying bottom navigation bar stays in place beneath the translucent scrim/blur.
 */
@Composable
fun FormFloatingCard(
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismissRequest,
                )
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight)
                    .clickable(onClick = {}),
                shape = RoundedCornerShape(24.dp),
                color = FormTheme.colors.surfaceCard,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(20.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
fun FormFloatingCard(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    placement: FormFloatingCardPlacement = FormFloatingCardPlacement.CENTER,
    maxWidth: Dp = FormTokens.sheetMaxWidth,
    maxHeightFraction: Float = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
    maxHeight: Dp? = null,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color = FormTheme.colors.surfaceCard,
    contentColor: Color = FormTheme.colors.textPrimary,
    border: BorderStroke? = BorderStroke(1.dp, FormTheme.colors.borderSubtle),
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    enableSwipeToDismiss: Boolean = placement == FormFloatingCardPlacement.BOTTOM,
    dragHandle: (@Composable () -> Unit)? = if (placement == FormFloatingCardPlacement.BOTTOM) {
        { FormFloatingCardDragHandle() }
    } else {
        null
    },
    header: (@Composable () -> Unit)? = null,
    showHeaderDivider: Boolean = header != null,
    footer: (@Composable () -> Unit)? = null,
    showFooterDivider: Boolean = footer != null,
    footerContentPadding: PaddingValues = PaddingValues(
        horizontal = FormTokens.sheetContentPaddingHorizontal,
        vertical = FormTokens.sheetFooterPaddingVertical,
    ),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val clampedFraction = maxHeightFraction.coerceIn(0.2f, FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION)
    val hardCapHeightDp = (screenHeightDp * clampedFraction).coerceAtLeast(240f)
    val resolvedMaxHeight = if (maxHeight != null) {
        minOf(maxHeight.value, hardCapHeightDp).dp
    } else {
        hardCapHeightDp.dp
    }

    val scrimInteraction = remember { MutableInteractionSource() }
    val blurController = LocalFormOverlayBlurController.current
    val bottomClearancePx = with(density) { (FormFloatingCardOuterMargin * 2f).toPx() }
    val fallbackSlideDistancePx = with(density) { (screenHeightDp * 0.45f).dp.toPx() }
    val dismissThresholdPx = with(density) { 96.dp.toPx() }
    val dismissVelocityPx = with(density) { 800.dp.toPx() }

    var measuredHeightPx by remember { mutableIntStateOf(0) }
    var enterTriggered by remember { mutableStateOf(effectiveReduced) }
    var isDismissing by remember { mutableStateOf(false) }

    // Single animation state + single spring driving both scrim/blur and card geometry.
    val progress = remember { Animatable(if (effectiveReduced) 1f else 0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    val effectiveSwipeEnabled = enableSwipeToDismiss && placement == FormFloatingCardPlacement.BOTTOM
    val slideDistancePx = if (measuredHeightPx > 0) {
        measuredHeightPx.toFloat() + bottomClearancePx
    } else {
        fallbackSlideDistancePx
    }

    fun visualProgressFraction(): Float {
        if (placement == FormFloatingCardPlacement.BOTTOM && !effectiveReduced && measuredHeightPx <= 0) {
            return 0f
        }
        val dragFraction = if (effectiveSwipeEnabled) {
            (dragOffsetY.value / slideDistancePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
        } else {
            0f
        }
        return (progress.value.coerceIn(0f, 1f) * (1f - dragFraction)).coerceIn(0f, 1f)
    }

    val requestAnimatedDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                val canAnimate = !effectiveReduced &&
                    (placement == FormFloatingCardPlacement.CENTER || measuredHeightPx > 0)
                if (canAnimate) {
                    progress.animateTo(
                        targetValue = 0f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
                currentOnDismiss()
                yield()
                isDismissing = false
                if (!effectiveReduced && progress.value < 1f) {
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
            }
        }
    }

    LaunchedEffect(effectiveReduced, placement) {
        if (effectiveReduced) {
            enterTriggered = true
            progress.snapTo(1f)
            dragOffsetY.snapTo(0f)
        } else if (!enterTriggered) {
            if (placement == FormFloatingCardPlacement.BOTTOM) {
                snapshotFlow { measuredHeightPx }.first { it > 0 }
            }
            enterTriggered = true
            progress.animateTo(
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

    val dragDismissModifier = if (effectiveSwipeEnabled) {
        Modifier.pointerInput(effectiveReduced, dismissThresholdPx, slideDistancePx) {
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
    } else {
        Modifier
    }

    val contentAlignment = when (placement) {
        FormFloatingCardPlacement.BOTTOM -> Alignment.BottomCenter
        FormFloatingCardPlacement.CENTER -> Alignment.Center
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
            // Outside-tap dismiss layer; when FormOverlayBlurHost is absent, fades scrim in 1:1 lockstep.
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        if (blurController == null) {
                            val visual = visualProgressFraction()
                            if (visual > 0.002f) {
                                drawRect(color = Color.Black.copy(alpha = 0.50f * visual))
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
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(FormFloatingCardOuterMargin),
            ) {
                Surface(
                    modifier = modifier
                        .align(contentAlignment)
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .heightIn(max = resolvedMaxHeight)
                        .onSizeChanged { layoutSize ->
                            if (layoutSize.height > 0 && measuredHeightPx != layoutSize.height) {
                                measuredHeightPx = layoutSize.height
                            }
                        }
                        .graphicsLayer {
                            if (placement == FormFloatingCardPlacement.BOTTOM) {
                                if (!effectiveReduced && measuredHeightPx <= 0) {
                                    alpha = 0f
                                    translationY = slideDistancePx
                                } else {
                                    val p = progress.value.coerceIn(0f, 1.05f)
                                    alpha = visualProgressFraction().coerceIn(0f, 1f)
                                    translationY = (1f - p) * slideDistancePx + dragOffsetY.value
                                }
                            } else {
                                val p = progress.value.coerceIn(0f, 1.05f)
                                val scale = 0.94f + 0.06f * p
                                alpha = progress.value.coerceIn(0f, 1f)
                                scaleX = scale
                                scaleY = scale
                            }
                        },
                    shape = shape,
                    color = containerColor,
                    contentColor = contentColor,
                    border = border,
                ) {
                    CompositionLocalProvider(LocalFormSheetDismiss provides requestAnimatedDismiss) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            if (dragHandle != null || header != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(dragDismissModifier),
                                ) {
                                    if (dragHandle != null) {
                                        Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            dragHandle()
                                        }
                                    }
                                    header?.invoke()
                                }
                            }

                            if (showHeaderDivider && header != null) {
                                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f, fill = false),
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    content = content,
                                )
                            }

                            if (footer != null) {
                                if (showFooterDivider) {
                                    HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(footerContentPadding),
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
