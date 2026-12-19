package com.formcore.core.designsystem

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.formcore.core.model.AnimationMode
import kotlin.math.abs
import kotlinx.coroutines.launch

val LocalAnimationMode = staticCompositionLocalOf { AnimationMode.FULL }

val AnimationMode.isOff: Boolean get() = this == AnimationMode.OFF
val AnimationMode.allowsFullMotion: Boolean get() = this == AnimationMode.FULL
val AnimationMode.allowsEssentialMotion: Boolean get() = this != AnimationMode.OFF

object FormMotion {
    val IosEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val ExitEase = CubicBezierEasing(0.4f, 0f, 1f, 1f)
    val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

    const val DURATION_INSTANT_MS = 100
    const val DURATION_FAST_MS = 160
    const val DURATION_NORMAL_MS = 220
    const val DURATION_SHEET_MS = 280
    const val DURATION_PROJECTION_SWITCH_MS = 300
    const val DURATION_MUSCLE_COLOR_MS = 320

    const val STANDARD_DAMPING = 0.8f
    const val STANDARD_STIFFNESS = Spring.StiffnessMediumLow // 400f
    const val PRESS_DAMPING = 0.82f
    const val PRESS_STIFFNESS = 700f
    const val PAGER_DAMPING = 0.82f
    const val PAGER_STIFFNESS = 420f
    const val SHEET_DAMPING = 0.8f
    const val SHEET_STIFFNESS = 400f
    const val NAV_DAMPING = 0.82f
    const val NAV_STIFFNESS = 420f

    const val PRESS_SCALE_DEFAULT = 0.965f
    const val STAGGER_STEP_MAX_MS = 30
    const val STAGGER_MAX_INDEX = 8

    // Primary iOS-style interruptible springs
    val SpringStandard: SpringSpec<Float> = spring(
        dampingRatio = STANDARD_DAMPING,
        stiffness = STANDARD_STIFFNESS,
    )

    val SpringStandardInt: SpringSpec<Int> = spring(
        dampingRatio = STANDARD_DAMPING,
        stiffness = STANDARD_STIFFNESS,
    )

    val SpringStandardIntOffset: SpringSpec<IntOffset> = spring(
        dampingRatio = STANDARD_DAMPING,
        stiffness = STANDARD_STIFFNESS,
    )

    val SpringStandardIntSize: SpringSpec<IntSize> = spring(
        dampingRatio = STANDARD_DAMPING,
        stiffness = STANDARD_STIFFNESS,
    )

    val SpringStandardColor: SpringSpec<Color> = spring(
        dampingRatio = STANDARD_DAMPING,
        stiffness = STANDARD_STIFFNESS,
    )

    val SpringPress: SpringSpec<Float> = spring(
        dampingRatio = PRESS_DAMPING,
        stiffness = PRESS_STIFFNESS,
    )

    val SpringPager: SpringSpec<Float> = spring(
        dampingRatio = PAGER_DAMPING,
        stiffness = PAGER_STIFFNESS,
    )

    val SpringSheet: SpringSpec<Float> = spring(
        dampingRatio = SHEET_DAMPING,
        stiffness = SHEET_STIFFNESS,
    )

    val SpringSheetDismiss: SpringSpec<Float> = spring(
        dampingRatio = 0.9f,
        stiffness = 500f,
    )

    val SpringNavigationIntOffset: SpringSpec<IntOffset> = spring(
        dampingRatio = NAV_DAMPING,
        stiffness = NAV_STIFFNESS,
    )

    val SpringSnappy: SpringSpec<Float> = spring(
        dampingRatio = 0.8f,
        stiffness = 460f,
    )

    val SpringPill: SpringSpec<Float> = spring(
        dampingRatio = 0.8f,
        stiffness = 500f,
    )

    val SpringSoft: SpringSpec<Float> = spring(
        dampingRatio = 0.82f,
        stiffness = 380f,
    )

    val SpringSheetOffset: SpringSpec<IntOffset> = spring(
        dampingRatio = SHEET_DAMPING,
        stiffness = SHEET_STIFFNESS,
    )

    fun <T> springOrSnap(
        reducedMotion: Boolean,
        spec: SpringSpec<T>,
    ): FiniteAnimationSpec<T> = if (reducedMotion) snap() else spec

    fun <T> springOrSnap(
        mode: AnimationMode,
        spec: SpringSpec<T>,
    ): FiniteAnimationSpec<T> = if (mode.isOff) snap() else spec

    fun <T> easeInOutTween(
        reducedMotion: Boolean = false,
        durationMs: Int = DURATION_MUSCLE_COLOR_MS,
        delayMs: Int = 0,
    ): TweenSpec<T> = tween(
        durationMillis = if (reducedMotion) 0 else durationMs,
        delayMillis = if (reducedMotion) 0 else delayMs,
        easing = EaseInOut,
    )

    fun isSystemReducedMotion(context: Context): Boolean = try {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    } catch (_: Throwable) {
        false
    }

    fun <T> enterTween(durationMs: Int = DURATION_NORMAL_MS, delayMs: Int = 0): TweenSpec<T> =
        tween(durationMillis = durationMs, delayMillis = delayMs, easing = IosEase)

    fun <T> exitTween(durationMs: Int = 130): TweenSpec<T> =
        tween(durationMillis = durationMs, easing = ExitEase)

    fun <T> tweenFor(durationMs: Int = DURATION_NORMAL_MS): TweenSpec<T> =
        tween(durationMillis = durationMs, easing = IosEase)

    fun <T> tweenFor(
        mode: AnimationMode,
        durationMs: Int = DURATION_NORMAL_MS,
        delayMs: Int = 0,
    ): TweenSpec<T> =
        tween(
            durationMillis = if (mode.isOff) 0 else durationMs,
            delayMillis = delayMs,
            easing = IosEase,
        )

    fun fadeThroughContentTransform(
        animationMode: AnimationMode = AnimationMode.FULL,
    ): ContentTransform = fadeThroughContentTransform(reducedMotion = animationMode.isOff)

    fun fadeThroughContentTransform(
        reducedMotion: Boolean,
    ): ContentTransform {
        if (reducedMotion) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return ContentTransform(
            targetContentEnter = fadeIn(animationSpec = SpringStandard) +
                scaleIn(initialScale = 0.96f, animationSpec = SpringStandard),
            initialContentExit = fadeOut(animationSpec = SpringStandard) +
                scaleOut(targetScale = 1.04f, animationSpec = SpringStandard),
            sizeTransform = SizeTransform(clip = false),
        )
    }

    /**
     * iOS-style push/pop transition:
     * - Forward: incoming slides in from the right; outgoing shifts slightly left (-1/3 width) and dims.
     * - Backward: incoming returns from the left (-1/3 width) and brightens; outgoing slides out to the right.
     */
    fun sharedAxisContentTransform(
        animationMode: AnimationMode = AnimationMode.FULL,
        forward: Boolean = true,
    ): ContentTransform = sharedAxisContentTransform(
        reducedMotion = animationMode.isOff,
        forward = forward,
    )

    fun sharedAxisContentTransform(
        forward: Boolean = true,
        mode: AnimationMode = AnimationMode.FULL,
    ): ContentTransform = sharedAxisContentTransform(
        reducedMotion = mode.isOff,
        forward = forward,
    )

    fun sharedAxisContentTransform(
        reducedMotion: Boolean,
        forward: Boolean = true,
    ): ContentTransform {
        if (reducedMotion) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return if (forward) {
            ContentTransform(
                targetContentEnter = slideInHorizontally(
                    animationSpec = SpringNavigationIntOffset,
                    initialOffsetX = { fullWidth -> fullWidth },
                ) + fadeIn(animationSpec = SpringStandard, initialAlpha = 0.92f),
                initialContentExit = slideOutHorizontally(
                    animationSpec = SpringNavigationIntOffset,
                    targetOffsetX = { fullWidth -> -(fullWidth / 3) },
                ) + fadeOut(animationSpec = SpringStandard, targetAlpha = 0.65f),
                sizeTransform = SizeTransform(clip = false),
            )
        } else {
            ContentTransform(
                targetContentEnter = slideInHorizontally(
                    animationSpec = SpringNavigationIntOffset,
                    initialOffsetX = { fullWidth -> -(fullWidth / 3) },
                ) + fadeIn(animationSpec = SpringStandard, initialAlpha = 0.65f),
                initialContentExit = slideOutHorizontally(
                    animationSpec = SpringNavigationIntOffset,
                    targetOffsetX = { fullWidth -> fullWidth },
                ) + fadeOut(animationSpec = SpringStandard, targetAlpha = 0.92f),
                sizeTransform = SizeTransform(clip = false),
            )
        }
    }

    /**
     * Smooth flicker-free crossfade for anatomy projection switching using spring physics.
     */
    fun projectionSwitchContentTransform(
        reducedMotion: Boolean = false,
        forward: Boolean = true,
        durationMs: Int = DURATION_PROJECTION_SWITCH_MS,
    ): ContentTransform {
        if (reducedMotion) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return ContentTransform(
            targetContentEnter = fadeIn(animationSpec = SpringStandard),
            initialContentExit = fadeOut(animationSpec = SpringStandard),
            sizeTransform = SizeTransform(clip = false),
        )
    }
}

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun rememberEffectiveReducedMotion(isMotionReduced: Boolean = false): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val animationMode = LocalAnimationMode.current
    val reducedMotion = LocalReducedMotion.current
    var systemReduced by remember(context) { mutableStateOf(FormMotion.isSystemReducedMotion(context)) }

    DisposableEffect(context, lifecycleOwner) {
        val observer = try {
            val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    systemReduced = FormMotion.isSystemReducedMotion(context)
                }
            }
            val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
            if (uri != null) {
                context.contentResolver.registerContentObserver(uri, false, contentObserver)
            }
            contentObserver
        } catch (_: Throwable) {
            null
        }
        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                systemReduced = FormMotion.isSystemReducedMotion(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            if (observer != null) {
                try {
                    context.contentResolver.unregisterContentObserver(observer)
                } catch (_: Throwable) {
                    // Ignore safe unregister issues in non-standard test contexts
                }
            }
        }
    }

    return isMotionReduced || reducedMotion || animationMode.isOff || systemReduced
}

fun Modifier.pressScale(
    enabled: Boolean = true,
    targetScale: Float = FormMotion.PRESS_SCALE_DEFAULT,
): Modifier = composed {
    val effectiveReduced = rememberEffectiveReducedMotion()
    if (!enabled || effectiveReduced) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scaleVal by animateFloatAsState(
        targetValue = if (isPressed) targetScale else 1f,
        animationSpec = FormMotion.SpringPress,
        label = "pressScale",
    )
    this
        .graphicsLayer {
            scaleX = scaleVal
            scaleY = scaleVal
        }
        .pointerInput(enabled) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    isPressed = event.changes.any { it.pressed }
                }
            }
        }
}

/**
 * GPU-only staggered list/card entrance animation (fade + small upward slide with spring).
 * Caps stagger delay at 30ms per item for the first 8 items; long-list items beyond index 8
 * appear immediately without cumulative lag.
 */
fun Modifier.staggeredAppear(
    index: Int,
    key: Any,
    stepDelayMs: Int = FormMotion.STAGGER_STEP_MAX_MS,
): Modifier = composed {
    val effectiveReduced = rememberEffectiveReducedMotion()
    if (effectiveReduced) return@composed this
    val progress = remember(key) { Animatable(0f) }
    val density = LocalDensity.current
    val slideOffsetPx = with(density) { 14.dp.toPx() }
    val clampedStepMs = stepDelayMs.coerceIn(0, FormMotion.STAGGER_STEP_MAX_MS)
    val delayMs = if (index in 0..FormMotion.STAGGER_MAX_INDEX) index * clampedStepMs else 0

    LaunchedEffect(key, effectiveReduced) {
        if (effectiveReduced) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (progress.value < 1f) {
            if (delayMs > 0) {
                kotlinx.coroutines.delay(delayMs.toLong())
            }
            progress.animateTo(
                targetValue = 1f,
                animationSpec = FormMotion.SpringStandard,
            )
        }
    }

    this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * slideOffsetPx
    }
}

/**
 * Interactive iOS-style left-edge swipe-back gesture.
 * Moves the screen strictly on the GPU via graphicsLayer translationX, shows a subtle left-edge
 * depth shadow while dragging, and finishes or springs back interruptibly on release.
 */
fun Modifier.iosEdgeSwipeBack(
    enabled: Boolean = true,
    reducedMotion: Boolean = false,
    edgeWidth: Dp = 28.dp,
    dismissThresholdFraction: Float = 0.30f,
    minFlingVelocityDpPerSec: Float = 600f,
    onBack: () -> Unit,
): Modifier = composed {
    if (!enabled) return@composed this
    val density = LocalDensity.current
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val edgeWidthPx = with(density) { edgeWidth.toPx() }
    val minFlingVelocityPx = with(density) { minFlingVelocityDpPerSec.dp.toPx() }
    val shadowWidthPx = with(density) { 24.dp.toPx() }
    val coroutineScope = rememberCoroutineScope()
    val currentOnBack by rememberUpdatedState(onBack)
    val currentReduced by rememberUpdatedState(reducedMotion)
    val dragOffsetX = remember { Animatable(0f) }
    val containerWidthPx = remember { mutableStateOf(0f) }

    LaunchedEffect(enabled) {
        if (!enabled && dragOffsetX.value != 0f) {
            dragOffsetX.snapTo(0f)
        }
    }

    this
        .onSizeChanged { size ->
            containerWidthPx.value = size.width.toFloat()
        }
        .drawWithContent {
            val offsetX = dragOffsetX.value
            if (offsetX > 0.5f && size.width > 0f) {
                val fraction = (offsetX / size.width).coerceIn(0f, 1f)
                val scrimAlpha = (1f - fraction) * 0.28f
                if (scrimAlpha > 0.002f) {
                    drawRect(color = Color.Black.copy(alpha = scrimAlpha))
                }
                val shadowLeft = (offsetX - shadowWidthPx).coerceAtLeast(0f)
                if (offsetX > shadowLeft) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.22f * (1f - fraction * 0.5f)),
                            ),
                            startX = shadowLeft,
                            endX = offsetX,
                        ),
                        topLeft = Offset(shadowLeft, 0f),
                        size = androidx.compose.ui.geometry.Size(offsetX - shadowLeft, size.height),
                    )
                }
            }
            drawContent()
        }
        .graphicsLayer {
            translationX = dragOffsetX.value
        }
        .pointerInput(enabled, edgeWidthPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.position.x > edgeWidthPx) return@awaitEachGesture

                val pointerId = down.id
                var totalDx = 0f
                var totalDy = 0f
                var isDragging = false
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                    if (!change.pressed) {
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (isDragging) {
                            val width = containerWidthPx.value.coerceAtLeast(1f)
                            val velocityX = velocityTracker.calculateVelocity().x
                            val shouldDismiss =
                                dragOffsetX.value >= width * dismissThresholdFraction ||
                                    velocityX >= minFlingVelocityPx
                            coroutineScope.launch {
                                if (shouldDismiss) {
                                    if (currentReduced) {
                                        dragOffsetX.snapTo(width)
                                    } else {
                                        dragOffsetX.animateTo(
                                            targetValue = width,
                                            animationSpec = FormMotion.SpringStandard,
                                            initialVelocity = velocityX,
                                        )
                                    }
                                    currentOnBack()
                                    dragOffsetX.snapTo(0f)
                                } else {
                                    if (currentReduced) {
                                        dragOffsetX.snapTo(0f)
                                    } else {
                                        dragOffsetX.animateTo(
                                            targetValue = 0f,
                                            animationSpec = FormMotion.SpringStandard,
                                            initialVelocity = velocityX,
                                        )
                                    }
                                }
                            }
                        }
                        break
                    }

                    val delta = change.position - change.previousPosition
                    totalDx += delta.x
                    totalDy += delta.y
                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                    if (!isDragging) {
                        if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                            // Vertical scroll takes priority
                            break
                        }
                        if (totalDx > touchSlop && totalDx > abs(totalDy) * 1.15f) {
                            isDragging = true
                            coroutineScope.launch {
                                dragOffsetX.snapTo(totalDx.coerceAtLeast(0f))
                            }
                            change.consume()
                        }
                    } else {
                        val width = containerWidthPx.value.coerceAtLeast(1f)
                        val nextOffset = (dragOffsetX.value + delta.x).coerceIn(0f, width)
                        coroutineScope.launch {
                            dragOffsetX.snapTo(nextOffset)
                        }
                        change.consume()
                    }
                }
            }
        }
}

@Composable
fun AnimatedCheckmarkIcon(
    checked: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = Color.Unspecified,
) {
    Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = tint,
        modifier = modifier,
    )
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.surfaceElevated,
    ) {}
}

@Composable
fun RollingCounterText(
    value: Int,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
) {
    Text(
        text = value.toString(),
        modifier = modifier,
        style = style,
        color = color,
    )
}

@Composable
fun RollingCounterText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style,
        color = color,
    )
}

fun sharedAxisContentTransform(
    animationMode: AnimationMode = AnimationMode.FULL,
    forward: Boolean = true,
): ContentTransform = FormMotion.sharedAxisContentTransform(animationMode = animationMode, forward = forward)

fun sharedAxisContentTransform(
    forward: Boolean = true,
    mode: AnimationMode = AnimationMode.FULL,
): ContentTransform = FormMotion.sharedAxisContentTransform(animationMode = mode, forward = forward)

@Composable
fun rememberIsLifecycleStarted(): State<Boolean> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val state = remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            state.value = lifecycleOwner.lifecycle.currentState.compareTo(Lifecycle.State.STARTED) >= 0
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        state.value = lifecycleOwner.lifecycle.currentState.compareTo(Lifecycle.State.STARTED) >= 0
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    return state
}
