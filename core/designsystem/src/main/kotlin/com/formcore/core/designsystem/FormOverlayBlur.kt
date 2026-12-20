package com.formcore.core.designsystem

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import com.formcore.core.model.AnimationMode

/**
 * Pure Kotlin reference-counted tracker for active modal overlay windows.
 * Decoupled from Compose/Android UI so lifecycle edge cases can be unit-tested directly.
 */
class FormOverlayCountTracker(
    private val onCountChanged: (Int) -> Unit = {},
) {
    private val lock = Any()
    private var count: Int = 0

    val activeCount: Int
        get() = synchronized(lock) { count }

    val isActive: Boolean
        get() = activeCount > 0

    fun acquire(): OverlayToken {
        val nextCount = synchronized(lock) {
            count += 1
            count
        }
        onCountChanged(nextCount)
        return OverlayToken()
    }

    fun reset() {
        val changed = synchronized(lock) {
            if (count == 0) {
                false
            } else {
                count = 0
                true
            }
        }
        if (changed) {
            onCountChanged(0)
        }
    }

    inner class OverlayToken internal constructor() {
        private var released: Boolean = false

        val isReleased: Boolean
            get() = synchronized(lock) { released }

        fun release() {
            val nextCount = synchronized(lock) {
                if (released) return
                released = true
                count = (count - 1).coerceAtLeast(0)
                count
            }
            onCountChanged(nextCount)
        }
    }
}

object FormOverlayBlurSpec {
    const val BLUR_RADIUS_DP: Float = 16f
    const val ANIMATION_DURATION_FULL_MS: Int = 240
    const val ANIMATION_DURATION_REDUCED_MS: Int = 140
    const val BLURRED_CONTRAST_VEIL_ALPHA_DARK: Float = 0.16f
    const val BLURRED_CONTRAST_VEIL_ALPHA_LIGHT: Float = 0.10f
    const val LEGACY_FALLBACK_SCRIM_ALPHA_DARK: Float = 0.52f
    const val LEGACY_FALLBACK_SCRIM_ALPHA_LIGHT: Float = 0.44f

    fun resolveDurationMs(
        animationMode: AnimationMode,
        reducedMotion: Boolean,
    ): Int = when {
        animationMode.isOff || reducedMotion -> 0
        animationMode == AnimationMode.REDUCED -> ANIMATION_DURATION_REDUCED_MS
        else -> ANIMATION_DURATION_FULL_MS
    }

    fun resolveContrastVeilAlpha(
        supportsRenderEffectBlur: Boolean,
        darkTheme: Boolean,
    ): Float = when {
        supportsRenderEffectBlur && darkTheme -> BLURRED_CONTRAST_VEIL_ALPHA_DARK
        supportsRenderEffectBlur -> BLURRED_CONTRAST_VEIL_ALPHA_LIGHT
        darkTheme -> LEGACY_FALLBACK_SCRIM_ALPHA_DARK
        else -> LEGACY_FALLBACK_SCRIM_ALPHA_LIGHT
    }
}

@Stable
class FormOverlayBlurController internal constructor() {
    private var activeCountState by mutableIntStateOf(0)
    private val progressProviders = mutableStateListOf<() -> Float>()
    private var hostProgressProvider: (() -> Float)? = null
    private val tracker = FormOverlayCountTracker { nextCount ->
        activeCountState = nextCount
    }

    val activeCount: Int
        get() = activeCountState

    val isBlurred: Boolean
        get() = activeCountState > 0

    internal val hasProgressDrivers: Boolean
        get() = progressProviders.isNotEmpty()

    fun acquire(): () -> Unit {
        val token = tracker.acquire()
        return token::release
    }

    internal fun registerProgressProvider(provider: () -> Float): () -> Unit {
        progressProviders.add(provider)
        return {
            progressProviders.remove(provider)
        }
    }

    internal fun registerHostProgressProvider(provider: () -> Float): () -> Unit {
        hostProgressProvider = provider
        return {
            if (hostProgressProvider === provider) {
                hostProgressProvider = null
            }
        }
    }

    internal fun maxDrivenProgressOrNull(): Float? {
        if (progressProviders.isEmpty()) return null
        var maxProgress = 0f
        for (i in 0 until progressProviders.size) {
            val v = progressProviders[i]().coerceIn(0f, 1f)
            if (v > maxProgress) maxProgress = v
        }
        return maxProgress
    }

    fun currentVisualProgress(): Float = if (hasProgressDrivers) {
        maxDrivenProgressOrNull() ?: 0f
    } else {
        hostProgressProvider?.invoke()?.coerceIn(0f, 1f) ?: 0f
    }

    fun reset() {
        tracker.reset()
        progressProviders.clear()
        hostProgressProvider = null
    }
}

val LocalFormOverlayBlurController = staticCompositionLocalOf<FormOverlayBlurController?> { null }

@Composable
fun rememberFormOverlayBlurController(): FormOverlayBlurController =
    remember { FormOverlayBlurController() }

/**
 * Registers an open overlay window (Dialog, ModalBottomSheet, etc.) with the root blur controller.
 * Uses an idempotent release token in DisposableEffect so fast open/close, nested modals,
 * Back dismissal, or configuration changes never leave background blur stuck.
 */
@Composable
fun RegisterFormOverlayEffect(enabled: Boolean = true) {
    val controller = LocalFormOverlayBlurController.current ?: return
    if (!enabled) return
    DisposableEffect(controller) {
        val release = controller.acquire()
        onDispose {
            release()
        }
    }
}

/**
 * Removes Android Dialog window's default dark dimAmount so the blurred Activity content
 * remains visible behind floating sheets and dialogs.
 */
@Composable
fun ClearDialogWindowDimEffect() {
    val view = LocalView.current
    SideEffect {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        dialogWindow.setDimAmount(0f)
        dialogWindow.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
    }
}

/**
 * Wraps root application content inside FormTheme and applies smooth background blur (API 31+)
 * or a lightweight translucent contrast scrim fallback (API < 31) while any overlay is open.
 * Animation progress is read strictly inside graphicsLayer/drawBehind so child screens do not
 * recompose during blur transitions.
 */
@Composable
fun FormOverlayBlurHost(
    controller: FormOverlayBlurController,
    darkTheme: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val isBlurred = controller.isBlurred
    val hasProgressDrivers = controller.hasProgressDrivers
    val supportsRenderEffectBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val maxVeilAlpha = FormOverlayBlurSpec.resolveContrastVeilAlpha(
        supportsRenderEffectBlur = supportsRenderEffectBlur,
        darkTheme = darkTheme,
    )

    val blurProgressAnimatable = remember {
        Animatable(if (isBlurred && !hasProgressDrivers) 1f else 0f)
    }

    DisposableEffect(controller, blurProgressAnimatable) {
        val unregister = controller.registerHostProgressProvider {
            blurProgressAnimatable.value
        }
        onDispose { unregister() }
    }

    LaunchedEffect(controller, isBlurred, hasProgressDrivers, effectiveReduced) {
        if (hasProgressDrivers) {
            if (effectiveReduced) {
                blurProgressAnimatable.snapTo(if (isBlurred) 1f else 0f)
            } else {
                snapshotFlow { controller.maxDrivenProgressOrNull() ?: 0f }
                    .collect { driven ->
                        blurProgressAnimatable.snapTo(driven.coerceIn(0f, 1f))
                    }
            }
        } else {
            val target = if (isBlurred) 1f else 0f
            if (effectiveReduced) {
                blurProgressAnimatable.snapTo(target)
            } else if (blurProgressAnimatable.value != target) {
                blurProgressAnimatable.animateTo(
                    targetValue = target,
                    animationSpec = FormMotion.SpringSheet,
                )
            }
        }
    }

    val blurEffectCache = remember {
        object {
            var radiusPxInt: Int = 0
            var effect: BlurEffect? = null
        }
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier.graphicsLayer {
                if (supportsRenderEffectBlur) {
                    val progress = blurProgressAnimatable.value.coerceIn(0f, 1f)
                    val radiusPx = FormOverlayBlurSpec.BLUR_RADIUS_DP.dp.toPx() * progress
                    val quantizedRadius = kotlin.math.round(radiusPx).toInt()
                    if (quantizedRadius >= 1) {
                        clip = true
                        if (blurEffectCache.radiusPxInt != quantizedRadius || blurEffectCache.effect == null) {
                            val r = quantizedRadius.toFloat()
                            blurEffectCache.radiusPxInt = quantizedRadius
                            blurEffectCache.effect = BlurEffect(
                                radiusX = r,
                                radiusY = r,
                                edgeTreatment = TileMode.Clamp,
                            )
                        }
                        renderEffect = blurEffectCache.effect
                    } else {
                        clip = false
                        blurEffectCache.radiusPxInt = 0
                        blurEffectCache.effect = null
                        renderEffect = null
                    }
                }
            },
        ) {
            StaticOverlayBlurContentSlot(content)
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    val progress = blurProgressAnimatable.value.coerceIn(0f, 1f)
                    val alpha = maxVeilAlpha * progress
                    if (alpha > 0.002f) {
                        drawRect(color = colors.canvasBg.copy(alpha = alpha))
                    }
                },
        )
    }
}

@Composable
private fun StaticOverlayBlurContentSlot(content: @Composable () -> Unit) {
    content()
}

/**
 * Slides and fades a bottom bar (navigation capsule or rest timer) in 1:1 lockstep with the active
 * modal overlay progress inside graphicsLayer so there is no overlap and no delayed second animation.
 */
fun Modifier.formOverlaySyncedBottomBar(): Modifier = composed {
    val controller = LocalFormOverlayBlurController.current ?: return@composed this
    this.graphicsLayer {
        val progress = controller.currentVisualProgress().coerceIn(0f, 1f)
        alpha = (1f - progress).coerceIn(0f, 1f)
        translationY = progress * size.height
    }
}
