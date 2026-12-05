package com.formcore.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.overscroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

internal object MiuixOverscrollMath {
    const val DEFAULT_COEFFICIENT = 0.55f
    const val MAX_VIEWPORT_FRACTION = 0.28f
    const val MIN_MAX_OVERSCROLL_PX = 120f
    const val MIN_FLING_BOUNCE_VELOCITY_PX = 120f

    fun maxOverscrollPx(viewportHeightPx: Float): Float =
        (viewportHeightPx * MAX_VIEWPORT_FRACTION).coerceAtLeast(MIN_MAX_OVERSCROLL_PX)

    fun rubberBand(
        rawOffsetPx: Float,
        maxExtentPx: Float,
        coefficient: Float = DEFAULT_COEFFICIENT,
    ): Float {
        if (rawOffsetPx == 0f || maxExtentPx <= 0f || coefficient <= 0f) return 0f
        val absRaw = abs(rawOffsetPx)
        val magnitude = (maxExtentPx * coefficient * absRaw) / (maxExtentPx + coefficient * absRaw)
        return sign(rawOffsetPx) * magnitude
    }

    fun inverseRubberBand(
        visualOffsetPx: Float,
        maxExtentPx: Float,
        coefficient: Float = DEFAULT_COEFFICIENT,
    ): Float {
        if (visualOffsetPx == 0f || maxExtentPx <= 0f || coefficient <= 0f) return 0f
        val absVisual = abs(visualOffsetPx).coerceAtMost(maxExtentPx * 0.985f)
        val rawMagnitude = (maxExtentPx * absVisual) / (coefficient * (maxExtentPx - absVisual))
        return sign(visualOffsetPx) * rawMagnitude
    }

    fun nextOverscrollOffset(
        currentOffsetPx: Float,
        deltaY: Float,
        maxExtentPx: Float,
        coefficient: Float = DEFAULT_COEFFICIENT,
    ): Float {
        if (deltaY == 0f) return currentOffsetPx
        if (currentOffsetPx == 0f || currentOffsetPx * deltaY > 0f) {
            val currentRaw = inverseRubberBand(abs(currentOffsetPx), maxExtentPx, coefficient)
            val nextRaw = currentRaw + abs(deltaY)
            return sign(deltaY) * rubberBand(nextRaw, maxExtentPx, coefficient)
        }
        val pulledBack = currentOffsetPx + deltaY
        return if (pulledBack * currentOffsetPx <= 0f) 0f else pulledBack
    }

    fun computeFlingBounceTarget(
        velocityY: Float,
        maxExtentPx: Float,
    ): Float {
        if (abs(velocityY) < MIN_FLING_BOUNCE_VELOCITY_PX || maxExtentPx <= 0f) return 0f
        val rawImpulse = velocityY * 0.045f
        return rubberBand(rawImpulse, maxExtentPx * 0.55f)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Stable
internal class MiuixOverscrollEffect(
    private val scope: CoroutineScope,
    private val viewportHeightProvider: () -> Float,
    private val allowTop: Boolean,
    private val allowBottom: Boolean,
    private val reducedMotion: Boolean,
) : OverscrollEffect, NestedScrollConnection {

    private val animatable = Animatable(0f)
    private var currentOffset by mutableFloatStateOf(0f)
    private var settleJob: Job? = null

    private val returnSpringSpec = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = 320f,
        visibilityThreshold = 0.25f,
    )

    private val flingReturnSpringSpec = spring<Float>(
        dampingRatio = 0.85f,
        stiffness = 300f,
        visibilityThreshold = 0.25f,
    )

    override val isInProgress: Boolean
        get() = settleJob?.isActive == true || abs(currentOffset) > 0.5f

    override val effectModifier: Modifier = Modifier.drawWithContent {
        val offset = currentOffset
        if (abs(offset) < 0.05f) {
            drawContent()
        } else {
            clipRect {
                translate(top = offset) {
                    this@drawWithContent.drawContent()
                }
            }
        }
    }

    private fun maxExtentPx(): Float = MiuixOverscrollMath.maxOverscrollPx(viewportHeightProvider())

    private fun isDirectionAllowed(deltaOrVelocityY: Float): Boolean =
        (deltaOrVelocityY > 0f && allowTop) || (deltaOrVelocityY < 0f && allowBottom)

    private fun snapImmediate(targetOffset: Float) {
        settleJob?.cancel()
        settleJob = null
        currentOffset = targetOffset
    }

    private fun launchSpringReturn(initialVelocityY: Float = 0f) {
        if (abs(currentOffset) <= 0.25f) {
            snapImmediate(0f)
            return
        }
        settleJob?.cancel()
        settleJob = scope.launch {
            animatable.snapTo(currentOffset)
            animatable.animateTo(
                targetValue = 0f,
                initialVelocity = initialVelocityY.coerceIn(-4500f, 4500f),
                animationSpec = returnSpringSpec,
            ) {
                currentOffset = value
            }
            currentOffset = 0f
        }
    }

    private fun launchFlingEdgeBounce(residualVelocityY: Float) {
        val bounceTarget = MiuixOverscrollMath.computeFlingBounceTarget(
            velocityY = residualVelocityY,
            maxExtentPx = maxExtentPx(),
        )
        if (abs(bounceTarget) < 1f) {
            if (abs(currentOffset) > 0.25f) {
                launchSpringReturn(0f)
            }
            return
        }
        settleJob?.cancel()
        settleJob = scope.launch {
            animatable.snapTo(currentOffset)
            animatable.animateTo(
                targetValue = bounceTarget,
                animationSpec = tween(durationMillis = 110, easing = FastOutSlowInEasing),
            ) {
                currentOffset = value
            }
            animatable.animateTo(
                targetValue = 0f,
                animationSpec = flingReturnSpringSpec,
            ) {
                currentOffset = value
            }
            currentOffset = 0f
        }
    }

    private fun consumePullBack(availableY: Float): Float {
        val current = currentOffset
        if (abs(current) <= 0.05f || availableY == 0f || current * availableY >= 0f) {
            return 0f
        }
        val consumedY = if (abs(availableY) >= abs(current)) -current else availableY
        snapImmediate((current + consumedY).let { if (abs(it) < 0.05f) 0f else it })
        return consumedY
    }

    private fun applyOverscrollDelta(availableY: Float): Float {
        if (abs(availableY) <= 0.01f || !isDirectionAllowed(availableY)) return 0f
        val next = MiuixOverscrollMath.nextOverscrollOffset(
            currentOffsetPx = currentOffset,
            deltaY = availableY,
            maxExtentPx = maxExtentPx(),
        )
        snapImmediate(next)
        return availableY
    }

    override fun applyToScroll(
        delta: Offset,
        source: NestedScrollSource,
        performScroll: (Offset) -> Offset,
    ): Offset {
        if (reducedMotion) return performScroll(delta)
        val pullBackY = consumePullBack(delta.y)
        val remainingAfterPullBack = Offset(delta.x, delta.y - pullBackY)
        val childConsumed = performScroll(remainingAfterPullBack)
        val unconsumedY = remainingAfterPullBack.y - childConsumed.y
        val overscrollConsumedY = if (source == NestedScrollSource.UserInput) {
            applyOverscrollDelta(unconsumedY)
        } else {
            0f
        }
        return Offset(childConsumed.x, pullBackY + childConsumed.y + overscrollConsumedY)
    }

    override suspend fun applyToFling(
        velocity: Velocity,
        performFling: suspend (Velocity) -> Velocity,
    ) {
        if (reducedMotion) {
            snapImmediate(0f)
            performFling(velocity)
            return
        }
        if (abs(currentOffset) > 0.5f) {
            launchSpringReturn(velocity.y * 0.25f)
            performFling(Velocity(velocity.x, 0f))
            return
        }
        val childConsumed = performFling(velocity)
        val leftoverY = velocity.y - childConsumed.y
        if (isDirectionAllowed(leftoverY) && abs(leftoverY) >= MiuixOverscrollMath.MIN_FLING_BOUNCE_VELOCITY_PX) {
            launchFlingEdgeBounce(leftoverY)
        } else if (abs(currentOffset) > 0.25f) {
            launchSpringReturn(0f)
        }
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (reducedMotion) return Offset.Zero
        val pullBackY = consumePullBack(available.y)
        return if (pullBackY != 0f) Offset(0f, pullBackY) else Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (reducedMotion || source != NestedScrollSource.UserInput) return Offset.Zero
        val overscrollY = applyOverscrollDelta(available.y)
        return if (overscrollY != 0f) Offset(0f, overscrollY) else Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (reducedMotion) {
            snapImmediate(0f)
            return Velocity.Zero
        }
        if (abs(currentOffset) > 0.5f) {
            launchSpringReturn(available.y * 0.25f)
            return Velocity(0f, available.y)
        }
        return Velocity.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (reducedMotion) {
            snapImmediate(0f)
            return Velocity.Zero
        }
        if (settleJob?.isActive == true) {
            return Velocity.Zero
        }
        if (abs(currentOffset) > 0.5f) {
            launchSpringReturn(available.y * 0.25f)
            return Velocity(0f, available.y)
        }
        if (isDirectionAllowed(available.y) && abs(available.y) >= MiuixOverscrollMath.MIN_FLING_BOUNCE_VELOCITY_PX) {
            launchFlingEdgeBounce(available.y)
            return Velocity(0f, available.y)
        }
        return Velocity.Zero
    }
}

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.miuixOverscroll(
    enabled: Boolean = true,
    allowTop: Boolean = true,
    allowBottom: Boolean = true,
): Modifier = composed {
    if (!enabled || (!allowTop && !allowBottom)) return@composed this

    val reducedMotion = LocalReducedMotion.current
    val density = LocalDensity.current
    val fallbackHeightPx = with(density) {
        LocalConfiguration.current.screenHeightDp.dp.toPx()
    }
    var viewportHeightPx by remember { mutableFloatStateOf(fallbackHeightPx) }
    val scope = rememberCoroutineScope()
    val effect = remember(scope, allowTop, allowBottom, reducedMotion) {
        MiuixOverscrollEffect(
            scope = scope,
            viewportHeightProvider = { viewportHeightPx },
            allowTop = allowTop,
            allowBottom = allowBottom,
            reducedMotion = reducedMotion,
        )
    }

    this
        .onSizeChanged { size ->
            if (size.height > 0) {
                viewportHeightPx = size.height.toFloat()
            }
        }
        .overscroll(effect)
        .nestedScroll(effect)
}
