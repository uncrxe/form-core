package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FormColorPalette(
    // Graphite Dark Shell (App.tsx, OverviewTab.tsx, BottomNavigation.tsx, AnnualHeatmapCalendar.tsx)
    val canvasBg: Color = Color(0xFF080D0E),
    val surfaceCard: Color = Color(0xFF11181B),
    val surfaceElevated: Color = Color(0xFF161F23),
    val surfaceElevatedHover: Color = Color(0xFF1C272C),
    val navActivePill: Color = Color(0xFF162225),
    val borderSubtle: Color = Color(0xFF1E282B),
    val borderElevated: Color = Color(0xFF243136),

    // Mint Accents
    val mintPrimary: Color = Color(0xFF58C995),
    val mintSoft: Color = Color(0xFF68D7A4),
    val mintGlowBorder: Color = Color(0x4D58C995), // 30% alpha

    // Text Hierarchy
    val textPrimary: Color = Color(0xFFE8E9E7),
    val textSecondary: Color = Color(0xFF869194),
    val textMuted: Color = Color(0xFF92999A),
    val textBodyAlt: Color = Color(0xFFB6BFC1),

    // Calendar Heatmap States
    val heatmapCellEmptyBg: Color = Color(0xFF121A1C),
    val heatmapCellEmptyBorder: Color = Color(0xFF223236),
    val heatmapCompleted: Color = Color(0xFF58C995),
    val heatmapSkipped: Color = Color(0xFFEF4444),

    // Inspector & Semantic States
    val inspectorCompletedBg: Color = Color(0xFF14261E),
    val inspectorCompletedBorder: Color = Color(0xFF254A37),
    val inspectorSkippedBg: Color = Color(0xFF261517),
    val inspectorSkippedText: Color = Color(0xFFE05353),
    val inspectorSkippedBorder: Color = Color(0xFF4A2024),
    val inspectorNeutralBg: Color = Color(0xFF152024),
    val inspectorNeutralBorder: Color = Color(0xFF223035),
    val sportActionBg: Color = Color(0xFF14231B),
    val sportActionBorder: Color = Color(0xFF2F553F),

    // Deep Emerald Modal / Sheet Palette (src/styles/designSystem.ts DS tokens)
    val emeraldCanvas: Color = Color(0xFF08100D),
    val emeraldCardTop: Color = Color(0xFF10201A),
    val emeraldCardBottom: Color = Color(0xFF0A1310),
    val emeraldInset: Color = Color(0xFF0B1712),
    val emeraldAccent: Color = Color(0xFF56CC97),
    val emeraldBorder: Color = Color(0xFF1F3A30),
    val emeraldTextPrimary: Color = Color(0xFFF2F5F3),
    val emeraldTextSecondary: Color = Color(0xFFC9D3CE),
    val emeraldSubCaption: Color = Color(0xFF6F8A7F),

    // Alerts
    val danger: Color = Color(0xFFE04848),
    val warning: Color = Color(0xFFE5A842),
)

enum class FormThemeAccent {
    EMERALD,
    MINT,
    AMBER,
}

fun formColorPalette(
    darkTheme: Boolean = true,
    accent: FormThemeAccent = FormThemeAccent.EMERALD,
): FormColorPalette {
    val (accentPrimary, accentSoft) = when (accent) {
        FormThemeAccent.EMERALD -> Color(0xFF58C995) to Color(0xFF68D7A4)
        FormThemeAccent.MINT -> Color(0xFF34D399) to Color(0xFF6EE7B7)
        FormThemeAccent.AMBER -> Color(0xFFE5A842) to Color(0xFFF3C36B)
    }
    val glowBorder = accentPrimary.copy(alpha = 0.30f)

    return if (darkTheme) {
        FormColorPalette(
            mintPrimary = accentPrimary,
            mintSoft = accentSoft,
            mintGlowBorder = glowBorder,
            heatmapCompleted = accentPrimary,
            emeraldAccent = accentPrimary,
        )
    } else {
        FormColorPalette(
            canvasBg = Color(0xFFF2F6F4),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFE9F0ED),
            surfaceElevatedHover = Color(0xFFDEE8E4),
            navActivePill = Color(0xFFE0F2EA),
            borderSubtle = Color(0xFFD3DFDB),
            borderElevated = Color(0xFFC1D0CB),
            mintPrimary = accentPrimary,
            mintSoft = accentSoft,
            mintGlowBorder = glowBorder,
            textPrimary = Color(0xFF10181A),
            textSecondary = Color(0xFF506064),
            textMuted = Color(0xFF68767A),
            textBodyAlt = Color(0xFF344246),
            heatmapCellEmptyBg = Color(0xFFE5ECEA),
            heatmapCellEmptyBorder = Color(0xFFC8D5D1),
            heatmapCompleted = accentPrimary,
            heatmapSkipped = Color(0xFFEF4444),
            inspectorCompletedBg = Color(0xFFE4F4EC),
            inspectorCompletedBorder = Color(0xFF9AD4B7),
            inspectorSkippedBg = Color(0xFFFCE8E8),
            inspectorSkippedText = Color(0xFFD03B3B),
            inspectorSkippedBorder = Color(0xFFF2B8B8),
            inspectorNeutralBg = Color(0xFFEBF1EF),
            inspectorNeutralBorder = Color(0xFFCBD8D4),
            sportActionBg = Color(0xFFE6F3EC),
            sportActionBorder = Color(0xFFA7D8BE),
            emeraldCanvas = Color(0xFFEAF3EF),
            emeraldCardTop = Color(0xFFF7FBF9),
            emeraldCardBottom = Color(0xFFEBF4F0),
            emeraldInset = Color(0xFFE2EEE9),
            emeraldAccent = accentPrimary,
            emeraldBorder = Color(0xFFBED8CC),
            emeraldTextPrimary = Color(0xFF10181A),
            emeraldTextSecondary = Color(0xFF3C4C46),
            emeraldSubCaption = Color(0xFF5C7268),
            danger = Color(0xFFD93838),
            warning = Color(0xFFD99429),
        )
    }
}

val LocalFormColors = staticCompositionLocalOf { FormColorPalette() }
