package com.formcore.core.designsystem

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.formcore.core.model.AnimationMode

val LocalAnimationMode = staticCompositionLocalOf { AnimationMode.FULL }

val AnimationMode.isOff: Boolean get() = this == AnimationMode.OFF
val AnimationMode.allowsFullMotion: Boolean get() = this == AnimationMode.FULL
val AnimationMode.allowsEssentialMotion: Boolean get() = this != AnimationMode.OFF

object FormMotion {
    val IosEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    val ExitEase = CubicBezierEasing(0.4f, 0f, 1f, 1f)

    const val DURATION_INSTANT_MS = 100
    const val DURATION_FAST_MS = 160
    const val DURATION_NORMAL_MS = 220
    const val DURATION_SHEET_MS = 280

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

    val SpringSnappy = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 460f,
    )

    val SpringPill = spring<Float>(
        dampingRatio = 0.8f,
        stiffness = 500f,
    )

    val SpringSoft = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = 380f,
    )

    val SpringSheetOffset = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 360f,
    )

    fun fadeThroughContentTransform(animationMode: AnimationMode = AnimationMode.FULL): ContentTransform {
        if (animationMode.isOff) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return fadeIn(animationSpec = tween(150, easing = IosEase)) +
                scaleIn(initialScale = 0.96f, animationSpec = tween(150, easing = IosEase)) togetherWith
                fadeOut(animationSpec = tween(120, easing = ExitEase)) +
                scaleOut(targetScale = 1.04f, animationSpec = tween(120, easing = ExitEase))
    }

    fun sharedAxisContentTransform(
        animationMode: AnimationMode = AnimationMode.FULL,
        forward: Boolean = true,
    ): ContentTransform {
        if (animationMode.isOff) {
            return EnterTransition.None togetherWith ExitTransition.None
        }
        return fadeIn(animationSpec = tween(200, easing = IosEase)) +
                scaleIn(initialScale = 0.95f, animationSpec = tween(200, easing = IosEase)) togetherWith
                fadeOut(animationSpec = tween(150, easing = ExitEase)) +
                scaleOut(targetScale = 1.05f, animationSpec = tween(150, easing = ExitEase))
    }

    fun sharedAxisContentTransform(
        forward: Boolean = true,
        mode: AnimationMode = AnimationMode.FULL,
    ): ContentTransform = sharedAxisContentTransform(animationMode = mode, forward = forward)
}

val LocalReducedMotion = staticCompositionLocalOf { false }

fun Modifier.pressScale(
    enabled: Boolean = true,
    targetScale: Float = 0.95f,
): Modifier = composed {
    val animationMode = LocalAnimationMode.current
    if (!enabled || animationMode.isOff) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scaleVal by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isPressed) targetScale else 1f,
        animationSpec = FormMotion.SpringSnappy,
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

fun Modifier.staggeredAppear(
    index: Int,
    key: Any,
    stepDelayMs: Int = 30,
): Modifier = this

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
