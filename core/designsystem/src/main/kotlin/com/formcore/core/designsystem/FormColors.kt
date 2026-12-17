package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleStateTone

@Immutable
data class AnatomyLoadColorSpec(
    val textColor: Color,
    val barBrush: Brush,
    val badgeBorder: Color,
    val badgeBg: Color,
)

@Immutable
data class AnatomyToneBadgeColors(
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color,
)

@Immutable
data class FormAnatomyColors(
    val loadByLevel: Map<MuscleLoadLevel, AnatomyLoadColorSpec>,
    val badgeByTone: Map<MuscleStateTone, AnatomyToneBadgeColors>,
    val legendGradientColors: List<Color>,
    val legendMaxLabelColor: Color,
) {
    fun loadColorsFor(level: MuscleLoadLevel): AnatomyLoadColorSpec =
        loadByLevel.getValue(level)

    fun badgeColorsFor(tone: MuscleStateTone): AnatomyToneBadgeColors =
        badgeByTone.getValue(tone)
}

private val DefaultDarkMaximumBarBrush: Brush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF58C995), Color(0xFF2CE89B), Color(0xFF00FFA3)),
)

private val DefaultDarkAnatomyColors = FormAnatomyColors(
    loadByLevel = mapOf(
        MuscleLoadLevel.REST to AnatomyLoadColorSpec(
            textColor = Color(0xFF9CA3AF),
            barBrush = SolidColor(Color(0xFF2A3437)),
            badgeBorder = Color(0xFF263336),
            badgeBg = Color(0xFF121B1D),
        ),
        MuscleLoadLevel.LIGHT to AnatomyLoadColorSpec(
            textColor = Color(0xFFA7C2AF),
            barBrush = SolidColor(Color(0xFF739680)),
            badgeBorder = Color(0xFF2A4234),
            badgeBg = Color(0xFF14231A),
        ),
        MuscleLoadLevel.MODERATE to AnatomyLoadColorSpec(
            textColor = Color(0xFF58C995),
            barBrush = SolidColor(Color(0xFF58C995)),
            badgeBorder = Color(0xFF25573E),
            badgeBg = Color(0xFF122A20),
        ),
        MuscleLoadLevel.OPTIMAL to AnatomyLoadColorSpec(
            textColor = Color(0xFF4ADE80),
            barBrush = SolidColor(Color(0xFF34D399)),
            badgeBorder = Color(0xFF1C5C3D),
            badgeBg = Color(0xFF103422),
        ),
        MuscleLoadLevel.HIGH to AnatomyLoadColorSpec(
            textColor = Color(0xFF58C995),
            barBrush = SolidColor(Color(0xFF58C995)),
            badgeBorder = Color(0xFF1E5638),
            badgeBg = Color(0xFF0E281B),
        ),
        MuscleLoadLevel.MAXIMUM to AnatomyLoadColorSpec(
            textColor = Color(0xFF00FFA3),
            barBrush = DefaultDarkMaximumBarBrush,
            badgeBorder = Color(0x6600FFA3),
            badgeBg = Color(0xFF0A2E1D),
        ),
        MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
            textColor = Color(0xFF00FFA3),
            barBrush = DefaultDarkMaximumBarBrush,
            badgeBorder = Color(0x6600FFA3),
            badgeBg = Color(0xFF0A2E1D),
        ),
    ),
    badgeByTone = mapOf(
        MuscleStateTone.NEUTRAL to AnatomyToneBadgeColors(
            textColor = Color(0xFF9CA3AF),
            bgColor = Color(0xFF141C1E),
            borderColor = Color(0xFF252D2F),
        ),
        MuscleStateTone.MINT to AnatomyToneBadgeColors(
            textColor = Color(0xFF58C995),
            bgColor = Color(0xFF142E23),
            borderColor = Color(0xFF244F38),
        ),
        MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
            textColor = Color(0xFF34D399),
            bgColor = Color(0xFF103020),
            borderColor = Color(0xFF1C5438),
        ),
        MuscleStateTone.AMBER to AnatomyToneBadgeColors(
            textColor = Color(0xFFF59E0B),
            bgColor = Color(0xFF241A0E),
            borderColor = Color(0xFF4A3315),
        ),
        MuscleStateTone.ORANGE to AnatomyToneBadgeColors(
            textColor = Color(0xFFF97316),
            bgColor = Color(0xFF28170D),
            borderColor = Color(0xFF4D2813),
        ),
        MuscleStateTone.DANGER to AnatomyToneBadgeColors(
            textColor = Color(0xFFEF4444),
            bgColor = Color(0xFF2A1215),
            borderColor = Color(0xFF521B20),
        ),
    ),
    legendGradientColors = listOf(
        Color(0xFFEF4444),
        Color(0xFFF97316),
        Color(0xFFF59E0B),
        Color(0xFF4ADE80),
        Color(0xFF10B981),
    ),
    legendMaxLabelColor = Color(0xFF10B981),
)

private fun formAnatomyColors(
    darkTheme: Boolean,
    accent: FormThemeAccent,
    primary: Color,
    soft: Color,
): FormAnatomyColors {
    if (darkTheme && accent != FormThemeAccent.AMBER) {
        return DefaultDarkAnatomyColors
    }

    if (darkTheme && accent == FormThemeAccent.AMBER) {
        val amberMaxBrush = Brush.horizontalGradient(
            colors = listOf(Color(0xFFD97706), Color(0xFFF59E0B), Color(0xFFFBBF24)),
        )
        return FormAnatomyColors(
            loadByLevel = mapOf(
                MuscleLoadLevel.REST to DefaultDarkAnatomyColors.loadColorsFor(MuscleLoadLevel.REST),
                MuscleLoadLevel.LIGHT to AnatomyLoadColorSpec(
                    textColor = Color(0xFFD6BE92),
                    barBrush = SolidColor(Color(0xFFA3824A)),
                    badgeBorder = Color(0xFF45361B),
                    badgeBg = Color(0xFF211A0E),
                ),
                MuscleLoadLevel.MODERATE to AnatomyLoadColorSpec(
                    textColor = Color(0xFFF59E0B),
                    barBrush = SolidColor(Color(0xFFF59E0B)),
                    badgeBorder = Color(0xFF5C4115),
                    badgeBg = Color(0xFF261C0E),
                ),
                MuscleLoadLevel.OPTIMAL to AnatomyLoadColorSpec(
                    textColor = soft,
                    barBrush = SolidColor(soft),
                    badgeBorder = Color(0xFF6B4B16),
                    badgeBg = Color(0xFF2A1E0E),
                ),
                MuscleLoadLevel.HIGH to AnatomyLoadColorSpec(
                    textColor = primary,
                    barBrush = SolidColor(primary),
                    badgeBorder = Color(0xFF734E16),
                    badgeBg = Color(0xFF2D1F0D),
                ),
                MuscleLoadLevel.MAXIMUM to AnatomyLoadColorSpec(
                    textColor = Color(0xFFFBBF24),
                    barBrush = amberMaxBrush,
                    badgeBorder = Color(0x66FBBF24),
                    badgeBg = Color(0xFF33220B),
                ),
                MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
                    textColor = Color(0xFFFBBF24),
                    barBrush = amberMaxBrush,
                    badgeBorder = Color(0x66FBBF24),
                    badgeBg = Color(0xFF33220B),
                ),
            ),
            badgeByTone = DefaultDarkAnatomyColors.badgeByTone + mapOf(
                MuscleStateTone.MINT to AnatomyToneBadgeColors(
                    textColor = primary,
                    bgColor = Color(0xFF261C0E),
                    borderColor = Color(0xFF5C4115),
                ),
                MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
                    textColor = soft,
                    bgColor = Color(0xFF2A1E0E),
                    borderColor = Color(0xFF6B4B16),
                ),
            ),
            legendGradientColors = listOf(
                Color(0xFFEF4444),
                Color(0xFFF97316),
                Color(0xFFF59E0B),
                Color(0xFF4ADE80),
                Color(0xFF10B981),
            ),
            legendMaxLabelColor = Color(0xFF10B981),
        )
    }

    val maxBrush = Brush.horizontalGradient(
        colors = listOf(soft, primary),
    )
    return FormAnatomyColors(
        loadByLevel = mapOf(
            MuscleLoadLevel.REST to AnatomyLoadColorSpec(
                textColor = Color(0xFF64748B),
                barBrush = SolidColor(Color(0xFFD5E1DD)),
                badgeBorder = Color(0xFFCBD8D3),
                badgeBg = Color(0xFFEFF4F2),
            ),
            MuscleLoadLevel.LIGHT to AnatomyLoadColorSpec(
                textColor = Color(0xFF475569),
                barBrush = SolidColor(soft.copy(alpha = 0.65f)),
                badgeBorder = primary.copy(alpha = 0.25f),
                badgeBg = primary.copy(alpha = 0.08f),
            ),
            MuscleLoadLevel.MODERATE to AnatomyLoadColorSpec(
                textColor = primary,
                barBrush = SolidColor(soft),
                badgeBorder = primary.copy(alpha = 0.35f),
                badgeBg = primary.copy(alpha = 0.12f),
            ),
            MuscleLoadLevel.OPTIMAL to AnatomyLoadColorSpec(
                textColor = primary,
                barBrush = SolidColor(primary),
                badgeBorder = primary.copy(alpha = 0.42f),
                badgeBg = primary.copy(alpha = 0.14f),
            ),
            MuscleLoadLevel.HIGH to AnatomyLoadColorSpec(
                textColor = primary,
                barBrush = SolidColor(primary),
                badgeBorder = primary.copy(alpha = 0.50f),
                badgeBg = primary.copy(alpha = 0.16f),
            ),
            MuscleLoadLevel.MAXIMUM to AnatomyLoadColorSpec(
                textColor = primary,
                barBrush = maxBrush,
                badgeBorder = primary.copy(alpha = 0.60f),
                badgeBg = primary.copy(alpha = 0.20f),
            ),
            MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
                textColor = primary,
                barBrush = maxBrush,
                badgeBorder = primary.copy(alpha = 0.60f),
                badgeBg = primary.copy(alpha = 0.20f),
            ),
        ),
        badgeByTone = mapOf(
            MuscleStateTone.NEUTRAL to AnatomyToneBadgeColors(
                textColor = Color(0xFF475569),
                bgColor = Color(0xFFEFF4F2),
                borderColor = Color(0xFFCBD8D3),
            ),
            MuscleStateTone.MINT to AnatomyToneBadgeColors(
                textColor = primary,
                bgColor = primary.copy(alpha = 0.10f),
                borderColor = primary.copy(alpha = 0.32f),
            ),
            MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
                textColor = Color(0xFF047857),
                bgColor = Color(0xFFD1FAE5),
                borderColor = Color(0xFF6EE7B7),
            ),
            MuscleStateTone.AMBER to AnatomyToneBadgeColors(
                textColor = Color(0xFFB45309),
                bgColor = Color(0xFFFEF3C7),
                borderColor = Color(0xFFFCD34D),
            ),
            MuscleStateTone.ORANGE to AnatomyToneBadgeColors(
                textColor = Color(0xFFC2410C),
                bgColor = Color(0xFFFFEDD5),
                borderColor = Color(0xFFFDBA74),
            ),
            MuscleStateTone.DANGER to AnatomyToneBadgeColors(
                textColor = Color(0xFFB91C1C),
                bgColor = Color(0xFFFEE2E2),
                borderColor = Color(0xFFFCA5A5),
            ),
        ),
        legendGradientColors = listOf(
            Color(0xFFEF4444),
            Color(0xFFF97316),
            Color(0xFFF59E0B),
            Color(0xFF4ADE80),
            Color(0xFF10B981),
        ),
        legendMaxLabelColor = Color(0xFF059669),
    )
}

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

    // Anatomy Load & Status Semantic Tokens
    val anatomy: FormAnatomyColors = DefaultDarkAnatomyColors,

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
    val anatomyColors = formAnatomyColors(
        darkTheme = darkTheme,
        accent = accent,
        primary = primary,
        soft = soft,
    )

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
            anatomy = anatomyColors,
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
        anatomy = anatomyColors,
    )
}

val LocalFormColors = staticCompositionLocalOf { FormColorPalette() }
