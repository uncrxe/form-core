package com.formcore.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.IntOffset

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

    val SpringSnappy = spring<Float>(
        dampingRatio = 0.78f,
        stiffness = 460f,
    )

    val SpringPill = spring<Float>(
        dampingRatio = 0.8f,
        stiffness = 500f,
    )

    val SpringSheetOffset = spring<IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 360f,
    )
}

val LocalReducedMotion = staticCompositionLocalOf { false }
