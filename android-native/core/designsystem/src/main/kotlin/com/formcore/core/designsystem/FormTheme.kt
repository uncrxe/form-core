package com.formcore.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.unit.dp

val FormShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val FormDarkColorScheme = darkColorScheme(
    primary = ColorTokens.MintPrimary,
    onPrimary = ColorTokens.CanvasBg,
    secondary = ColorTokens.MintSoft,
    onSecondary = ColorTokens.CanvasBg,
    background = ColorTokens.CanvasBg,
    onBackground = ColorTokens.TextPrimary,
    surface = ColorTokens.SurfaceCard,
    onSurface = ColorTokens.TextPrimary,
    surfaceVariant = ColorTokens.SurfaceElevated,
    onSurfaceVariant = ColorTokens.TextSecondary,
    outline = ColorTokens.BorderSubtle,
    error = ColorTokens.Danger,
)

private object ColorTokens {
    val CanvasBg = androidx.compose.ui.graphics.Color(0xFF080D0E)
    val SurfaceCard = androidx.compose.ui.graphics.Color(0xFF11181B)
    val SurfaceElevated = androidx.compose.ui.graphics.Color(0xFF161F23)
    val BorderSubtle = androidx.compose.ui.graphics.Color(0xFF1E282B)
    val MintPrimary = androidx.compose.ui.graphics.Color(0xFF58C995)
    val MintSoft = androidx.compose.ui.graphics.Color(0xFF68D7A4)
    val TextPrimary = androidx.compose.ui.graphics.Color(0xFFE8E9E7)
    val TextSecondary = androidx.compose.ui.graphics.Color(0xFF869194)
    val Danger = androidx.compose.ui.graphics.Color(0xFFEF4444)
}

object FormTheme {
    val colors: FormColorPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalFormColors.current
}

@Composable
fun FormTheme(
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val palette = FormColorPalette()
    CompositionLocalProvider(
        LocalFormColors provides palette,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = FormDarkColorScheme,
            typography = FormTypography,
            shapes = FormShapes,
            content = content,
        )
    }
}
