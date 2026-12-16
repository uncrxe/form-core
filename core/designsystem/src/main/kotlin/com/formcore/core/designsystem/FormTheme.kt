package com.formcore.core.designsystem

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp

val FormShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val FormRippleAlpha = RippleAlpha(
    draggedAlpha = 0.08f,
    focusedAlpha = 0.12f,
    hoveredAlpha = 0.04f,
    pressedAlpha = 0.12f,
)

private fun formColorScheme(palette: FormColorPalette, darkTheme: Boolean) = if (darkTheme) {
    darkColorScheme(
        primary = palette.mintPrimary,
        onPrimary = palette.canvasBg,
        secondary = palette.mintSoft,
        onSecondary = palette.canvasBg,
        background = palette.canvasBg,
        onBackground = palette.textPrimary,
        surface = palette.surfaceCard,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.borderSubtle,
        error = palette.danger,
    )
} else {
    lightColorScheme(
        primary = palette.mintPrimary,
        onPrimary = androidx.compose.ui.graphics.Color.White,
        secondary = palette.mintSoft,
        onSecondary = androidx.compose.ui.graphics.Color.White,
        background = palette.canvasBg,
        onBackground = palette.textPrimary,
        surface = palette.surfaceCard,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceElevated,
        onSurfaceVariant = palette.textSecondary,
        outline = palette.borderSubtle,
        error = palette.danger,
    )
}

object FormTheme {
    val colors: FormColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalFormColors.current
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FormTheme(
    reducedMotion: Boolean = false,
    darkTheme: Boolean = true,
    accent: FormThemeAccent = FormThemeAccent.EMERALD,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val palette = remember(darkTheme, accent) {
        formColorPalette(darkTheme = darkTheme, accent = accent)
    }
    val colorScheme = remember(palette, darkTheme) { formColorScheme(palette, darkTheme) }
    val rippleConfiguration = remember(palette.mintPrimary) {
        RippleConfiguration(
            color = palette.mintPrimary,
            rippleAlpha = FormRippleAlpha,
        )
    }
    val currentDensity = LocalDensity.current
    val scaledDensity = if (fontScale == 1f) {
        currentDensity
    } else {
        Density(
            density = currentDensity.density,
            fontScale = currentDensity.fontScale * fontScale.coerceIn(0.85f, 1.25f),
        )
    }

    val overlayBlurController = rememberFormOverlayBlurController()

    CompositionLocalProvider(
        LocalFormColors provides palette,
        LocalReducedMotion provides reducedMotion,
        LocalFormOverlayBlurController provides overlayBlurController,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FormTypography,
            shapes = FormShapes,
        ) {
            CompositionLocalProvider(
                LocalRippleConfiguration provides rippleConfiguration,
                LocalOverscrollConfiguration provides null,
            ) {
                FormOverlayBlurHost(
                    controller = overlayBlurController,
                    darkTheme = darkTheme,
                    content = content,
                )
            }
        }
    }
}

