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

val LocalFormColors = staticCompositionLocalOf { FormColorPalette() }
