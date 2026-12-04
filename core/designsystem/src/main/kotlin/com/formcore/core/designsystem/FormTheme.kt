package com.formcore.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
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
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

private val FormRippleAlpha = RippleAlpha(
    draggedAlpha = 0.08f,
    focusedAlpha = 0.12f,
    hoveredAlpha = 0.04f,
    pressedAlpha = 0.12f,
)

private fun formDarkColorScheme(palette: FormColorPalette) = darkColorScheme(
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

object FormTheme {
    val colors: FormColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalFormColors.current

    val tokens: FormDesignTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalFormTokens.current
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormTheme(
    reducedMotion: Boolean = false,
    darkTheme: Boolean = true,
    accent: FormThemeAccent = FormThemeAccent.EMERALD,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val palette = remember { formColorPalette() }
    val tokens = remember { FormDesignTokens() }
    val colorScheme = remember(palette) { formDarkColorScheme(palette) }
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

    CompositionLocalProvider(
        LocalFormColors provides palette,
        LocalFormTokens provides tokens,
        LocalReducedMotion provides reducedMotion,
        LocalDensity provides scaledDensity,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FormTypography,
            shapes = FormShapes,
        ) {
            CompositionLocalProvider(
                LocalRippleConfiguration provides rippleConfiguration,
                content = content,
            )
        }
    }
}

