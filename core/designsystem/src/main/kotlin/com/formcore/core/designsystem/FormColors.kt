package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FormColorPalette(
    // Miuix / Xiaomi HyperOS Dark Shell
    val canvasBg: Color = Color(0xFF000000),
    val surfaceCard: Color = Color(0xFF1C1C1E),
    val surfaceElevated: Color = Color(0xFF2C2C2E),
    val surfaceElevatedHover: Color = Color(0xFF3A3A3C),
    val navActivePill: Color = Color(0xFF2C2C2E),
    val borderSubtle: Color = Color(0xFF2C2C2E),
    val borderElevated: Color = Color(0xFF3A3A3C),

    // Primary HyperOS Blue Accent (#3482FF, no tonal fills)
    val mintPrimary: Color = Color(0xFF3482FF),
    val mintSoft: Color = Color(0xFF5C9AFF),
    val mintGlowBorder: Color = Color(0xFF3482FF),

    // Text Hierarchy
    val textPrimary: Color = Color(0xFFFFFFFF),
    val textSecondary: Color = Color(0xFF8E8E93),
    val textMuted: Color = Color(0xFF6E6E73),
    val textBodyAlt: Color = Color(0xFFD1D1D6),

    // Calendar Heatmap States
    val heatmapCellEmptyBg: Color = Color(0xFF2C2C2E),
    val heatmapCellEmptyBorder: Color = Color(0xFF3A3A3C),
    val heatmapCompleted: Color = Color(0xFF3482FF),
    val heatmapSkipped: Color = Color(0xFFEF4444),

    // Inspector & Semantic States (flat elevated surfaces, no tonal emerald fills)
    val inspectorCompletedBg: Color = Color(0xFF2C2C2E),
    val inspectorCompletedBorder: Color = Color(0xFF3482FF),
    val inspectorSkippedBg: Color = Color(0xFF261719),
    val inspectorSkippedText: Color = Color(0xFFE55353),
    val inspectorSkippedBorder: Color = Color(0xFF4C2428),
    val inspectorNeutralBg: Color = Color(0xFF2C2C2E),
    val inspectorNeutralBorder: Color = Color(0xFF3A3A3C),
    val sportActionBg: Color = Color(0xFF2C2C2E),
    val sportActionBorder: Color = Color(0xFF3A3A3C),

    // Miuix Sheet / Modal Surfaces (unified with dark HyperOS tokens)
    val emeraldCanvas: Color = Color(0xFF000000),
    val emeraldCardTop: Color = Color(0xFF1C1C1E),
    val emeraldCardBottom: Color = Color(0xFF1C1C1E),
    val emeraldInset: Color = Color(0xFF2C2C2E),
    val emeraldAccent: Color = Color(0xFF3482FF),
    val emeraldBorder: Color = Color(0xFF3A3A3C),
    val emeraldTextPrimary: Color = Color(0xFFFFFFFF),
    val emeraldTextSecondary: Color = Color(0xFF8E8E93),
    val emeraldSubCaption: Color = Color(0xFF8E8E93),

    // Alerts
    val danger: Color = Color(0xFFE5484D),
    val warning: Color = Color(0xFFF0A938),
)

enum class FormThemeAccent {
    EMERALD,
    MINT,
    AMBER,
}

fun formColorPalette(
    darkTheme: Boolean = true,
    accent: FormThemeAccent = FormThemeAccent.EMERALD,
): FormColorPalette = FormColorPalette()

val LocalFormColors = staticCompositionLocalOf { FormColorPalette() }

