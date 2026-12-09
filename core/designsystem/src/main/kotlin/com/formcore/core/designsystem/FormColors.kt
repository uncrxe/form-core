package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FormColorPalette(
    // Emerald & Dark Slate Shell
    val canvasBg: Color = Color(0xFF090E11),
    val surfaceCard: Color = Color(0xFF0D1518),
    val surfaceElevated: Color = Color(0xFF131D20),
    val surfaceElevatedHover: Color = Color(0xFF192427),
    val navActivePill: Color = Color(0x2200FFA3),
    val borderSubtle: Color = Color(0xFF1C292D),
    val borderElevated: Color = Color(0xFF26353A),

    // Primary Accent
    val mintPrimary: Color = Color(0xFF10B981),
    val mintSoft: Color = Color(0xFF34D399),
    val mintGlowBorder: Color = Color(0x5510B981),

    // Text Hierarchy
    val textPrimary: Color = Color(0xFFF3F4F6),
    val textSecondary: Color = Color(0xFF9CA3AF),
    val textMuted: Color = Color(0xFF6B7280),
    val textBodyAlt: Color = Color(0xFFD1D5DB),

    // Calendar Heatmap States
    val heatmapCellEmptyBg: Color = Color(0xFF131D20),
    val heatmapCellEmptyBorder: Color = Color(0xFF223236),
    val heatmapCompleted: Color = Color(0xFF10B981),
    val heatmapSkipped: Color = Color(0xFFEF4444),

    // Inspector & Semantic States
    val inspectorCompletedBg: Color = Color(0xFF13201C),
    val inspectorCompletedBorder: Color = Color(0xFF243D32),
    val inspectorSkippedBg: Color = Color(0xFF241416),
    val inspectorSkippedText: Color = Color(0xFFFCA5A5),
    val inspectorSkippedBorder: Color = Color(0xFF4B2125),
    val inspectorNeutralBg: Color = Color(0xFF141D20),
    val inspectorNeutralBorder: Color = Color(0xFF253236),
    val sportActionBg: Color = Color(0xFF132820),
    val sportActionBorder: Color = Color(0xFF234D3B),

    // Emerald Sheet / Modal Surfaces
    val emeraldCanvas: Color = Color(0xFF0A1412),
    val emeraldCardTop: Color = Color(0xFF12231E),
    val emeraldCardBottom: Color = Color(0xFF0D1916),
    val emeraldInset: Color = Color(0xFF0A1411),
    val emeraldAccent: Color = Color(0xFF10B981),
    val emeraldBorder: Color = Color(0xFF213C33),
    val emeraldTextPrimary: Color = Color(0xFFF3F4F6),
    val emeraldTextSecondary: Color = Color(0xFF94A39D),
    val emeraldSubCaption: Color = Color(0xFF6B7E77),

    // Active Workout Player Surfaces & Controls
    val activeInsetBg: Color = Color(0xFF0A1012),
    val activeInsetBorder: Color = Color(0xFF1B272B),
    val activeControlBg: Color = Color(0xFF1B2528),
    val activeMintPillBg: Color = Color(0x2410B981),
    val activeRingTrack: Color = Color(0xFF243236),

    // Alerts
    val danger: Color = Color(0xFFEF4444),
    val warning: Color = Color(0xFFF59E0B),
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
    val primary = when (accent) {
        FormThemeAccent.EMERALD -> if (darkTheme) Color(0xFF10B981) else Color(0xFF059669)
        FormThemeAccent.MINT -> if (darkTheme) Color(0xFF00FFA3) else Color(0xFF00A86B)
        FormThemeAccent.AMBER -> if (darkTheme) Color(0xFFF59E0B) else Color(0xFFD97706)
    }
    val soft = when (accent) {
        FormThemeAccent.EMERALD -> Color(0xFF34D399)
        FormThemeAccent.MINT -> Color(0xFF6EE7B7)
        FormThemeAccent.AMBER -> Color(0xFFFBBF24)
    }

    if (!darkTheme) {
        return FormColorPalette(
            canvasBg = Color(0xFFF4F7F6),
            surfaceCard = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEBF1EF),
            surfaceElevatedHover = Color(0xFFE0EAE6),
            navActivePill = primary.copy(alpha = 0.14f),
            borderSubtle = Color(0xFFD5E1DD),
            borderElevated = Color(0xFFC2D4CE),
            mintPrimary = primary,
            mintSoft = soft,
            mintGlowBorder = primary.copy(alpha = 0.45f),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF475569),
            textMuted = Color(0xFF64748B),
            textBodyAlt = Color(0xFF334155),
            heatmapCellEmptyBg = Color(0xFFE2EBE8),
            heatmapCellEmptyBorder = Color(0xFFC8D8D3),
            heatmapCompleted = primary,
            heatmapSkipped = Color(0xFFDC2626),
            inspectorCompletedBg = primary.copy(alpha = 0.12f),
            inspectorCompletedBorder = primary.copy(alpha = 0.35f),
            inspectorSkippedBg = Color(0xFFFEE2E2),
            inspectorSkippedText = Color(0xFFB91C1C),
            inspectorSkippedBorder = Color(0xFFFCA5A5),
            inspectorNeutralBg = Color(0xFFEFF4F2),
            inspectorNeutralBorder = Color(0xFFCBD8D3),
            sportActionBg = primary.copy(alpha = 0.12f),
            sportActionBorder = primary.copy(alpha = 0.35f),
            emeraldCanvas = Color(0xFFF1F6F4),
            emeraldCardTop = Color(0xFFFFFFFF),
            emeraldCardBottom = Color(0xFFF6FAF8),
            emeraldInset = Color(0xFFE7F0EC),
            emeraldAccent = primary,
            emeraldBorder = Color(0xFFC5D7D0),
            emeraldTextPrimary = Color(0xFF0F172A),
            emeraldTextSecondary = Color(0xFF475569),
            emeraldSubCaption = Color(0xFF64748B),
            activeInsetBg = Color(0xFFF0F5F3),
            activeInsetBorder = Color(0xFFD0DED9),
            activeControlBg = Color(0xFFE0EAE6),
            activeMintPillBg = primary.copy(alpha = 0.14f),
            activeRingTrack = Color(0xFFC8D7D2),
            danger = Color(0xFFDC2626),
            warning = Color(0xFFD97706),
        )
    }

    val completedBg = when (accent) {
        FormThemeAccent.AMBER -> Color(0xFF241C0F)
        else -> Color(0xFF13201C)
    }
    val completedBorder = when (accent) {
        FormThemeAccent.AMBER -> Color(0xFF4B3718)
        else -> Color(0xFF243D32)
    }
    val actionBg = when (accent) {
        FormThemeAccent.AMBER -> Color(0xFF261E10)
        else -> Color(0xFF132820)
    }
    val actionBorder = when (accent) {
        FormThemeAccent.AMBER -> Color(0xFF4F3B1A)
        else -> Color(0xFF234D3B)
    }

    return FormColorPalette(
        navActivePill = primary.copy(alpha = 0.15f),
        mintPrimary = primary,
        mintSoft = soft,
        mintGlowBorder = primary.copy(alpha = 0.36f),
        heatmapCompleted = primary,
        inspectorCompletedBg = completedBg,
        inspectorCompletedBorder = completedBorder,
        sportActionBg = actionBg,
        sportActionBorder = actionBorder,
        emeraldAccent = primary,
        activeMintPillBg = primary.copy(alpha = 0.14f),
    )
}

val LocalFormColors = staticCompositionLocalOf { FormColorPalette() }
