package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleRecoveryCalculator
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.model.MuscleRecoveryStage

/**
 * Dedicated mint recovery scale tokens used exclusively for muscle recovery indication.
 * Existing shared palette tokens (mintPrimary, mintSoft, danger, warning) remain unchanged.
 */
object FormRecoveryMintTokens {
    val fatigued: Color = Color(0xFF316E56)
    val low: Color = Color(0xFF268260)
    val mid: Color = Color(0xFF1A9F6F)
    val high: Color = Color(0xFF10B981)
    val ready: Color = Color(0xFF00FFA3)

    val neutralDark: Color = Color(0xFF9CA3AF)
    val neutralBgDark: Color = Color(0xFF141C1E)
    val neutralBorderDark: Color = Color(0xFF252D2F)

    val neutralLight: Color = Color(0xFF475569)
    val neutralBgLight: Color = Color(0xFFEFF4F2)
    val neutralBorderLight: Color = Color(0xFFCBD8D3)

    val fatiguedBadgeBgDark: Color = Color(0xFF0F211B)
    val fatiguedBadgeBorderDark: Color = Color(0xFF1F4536)
    val lowBadgeBgDark: Color = Color(0xFF0E251D)
    val lowBadgeBorderDark: Color = Color(0xFF1D4F3C)
    val midBadgeBgDark: Color = Color(0xFF0C2B20)
    val midBadgeBorderDark: Color = Color(0xFF1B5E44)
    val readyBadgeBgDark: Color = Color(0xFF0A2E1D)
    val readyBadgeBorderDark: Color = Color(0x6600FFA3)

    val fatiguedTextLight: Color = Color(0xFF265744)
    val lowTextLight: Color = Color(0xFF1D6B4E)
    val midTextLight: Color = Color(0xFF157E58)
    val readyTextLight: Color = Color(0xFF059669)
    val fatiguedBadgeBgLight: Color = Color(0xFFE6F0EC)
    val fatiguedBadgeBorderLight: Color = Color(0xFF9DC2B3)
    val lowBadgeBgLight: Color = Color(0xFFDDF0E8)
    val lowBadgeBorderLight: Color = Color(0xFF88C4AC)
    val midBadgeBgLight: Color = Color(0xFFD3EFE3)
    val midBadgeBorderLight: Color = Color(0xFF6ECBA6)
    val readyBadgeBgLight: Color = Color(0xFFC8F5E3)
    val readyBadgeBorderLight: Color = Color(0xFF34D399)
}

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

private val MintLegendGradientColors: List<Color> = MuscleRecoveryCalculator.RECOVERY_COLOR_STOPS.map { stop ->
    Color(red = stop.r, green = stop.g, blue = stop.b)
}

@Immutable
data class FormAnatomyColors(
    val loadByLevel: Map<MuscleLoadLevel, AnatomyLoadColorSpec>,
    val badgeByTone: Map<MuscleStateTone, AnatomyToneBadgeColors>,
    val legendGradientColors: List<Color>,
    val legendMinLabelColor: Color,
    val legendMaxLabelColor: Color,
    val recoveryUntrainedColor: Color = FormRecoveryMintTokens.neutralDark,
    val isDarkTheme: Boolean = true,
) {
    fun loadColorsFor(level: MuscleLoadLevel): AnatomyLoadColorSpec =
        loadByLevel.getValue(level)

    fun badgeColorsFor(tone: MuscleStateTone): AnatomyToneBadgeColors =
        badgeByTone.getValue(tone)

    /**
     * Single canonical color function for recovery state across atlas callouts, legend endpoints,
     * and muscle cards. Delegates interpolation directly to [MuscleRecoveryCalculator].
     */
    fun recoveryColorFor(
        stage: MuscleRecoveryStage,
        progress: Float,
        loadPercent: Int = 60,
        hasData: Boolean = stage != MuscleRecoveryStage.UNTRAINED,
    ): Color {
        if (!hasData || stage == MuscleRecoveryStage.UNTRAINED) return recoveryUntrainedColor
        val tint = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = stage,
            progress = progress,
            loadPercent = loadPercent,
        ) ?: return recoveryUntrainedColor
        return Color(red = tint.r, green = tint.g, blue = tint.b)
    }

    fun recoveryTintArgbFor(
        stage: MuscleRecoveryStage,
        progress: Float,
        loadPercent: Int = 60,
        hasData: Boolean = stage != MuscleRecoveryStage.UNTRAINED,
    ): Int? {
        if (!hasData || stage == MuscleRecoveryStage.UNTRAINED) return null
        return MuscleRecoveryCalculator.getRecoveryColorPackedArgb(
            stage = stage,
            progress = progress,
            loadPercent = loadPercent,
        )
    }

    fun recoveryBadgeColorsFor(
        stage: MuscleRecoveryStage,
        progress: Float,
        loadPercent: Int = 60,
        hasData: Boolean = stage != MuscleRecoveryStage.UNTRAINED,
    ): AnatomyToneBadgeColors {
        if (!hasData || stage == MuscleRecoveryStage.UNTRAINED) {
            return badgeColorsFor(MuscleStateTone.NEUTRAL)
        }
        if (stage != MuscleRecoveryStage.RECOVERED && !progress.isFinite()) {
            return badgeColorsFor(MuscleStateTone.NEUTRAL)
        }
        val p = if (stage == MuscleRecoveryStage.RECOVERED) 1f else progress.coerceIn(0f, 1f)
        return if (isDarkTheme) {
            val fg = recoveryColorFor(
                stage = stage,
                progress = p,
                loadPercent = loadPercent,
                hasData = true,
            )
            when {
                p < 0.25f -> AnatomyToneBadgeColors(
                    textColor = fg,
                    bgColor = FormRecoveryMintTokens.fatiguedBadgeBgDark,
                    borderColor = FormRecoveryMintTokens.fatiguedBadgeBorderDark,
                )
                p < 0.50f -> AnatomyToneBadgeColors(
                    textColor = fg,
                    bgColor = FormRecoveryMintTokens.lowBadgeBgDark,
                    borderColor = FormRecoveryMintTokens.lowBadgeBorderDark,
                )
                p < 0.85f -> AnatomyToneBadgeColors(
                    textColor = fg,
                    bgColor = FormRecoveryMintTokens.midBadgeBgDark,
                    borderColor = FormRecoveryMintTokens.midBadgeBorderDark,
                )
                else -> AnatomyToneBadgeColors(
                    textColor = fg,
                    bgColor = FormRecoveryMintTokens.readyBadgeBgDark,
                    borderColor = FormRecoveryMintTokens.readyBadgeBorderDark,
                )
            }
        } else {
            when {
                p < 0.25f -> AnatomyToneBadgeColors(
                    textColor = FormRecoveryMintTokens.fatiguedTextLight,
                    bgColor = FormRecoveryMintTokens.fatiguedBadgeBgLight,
                    borderColor = FormRecoveryMintTokens.fatiguedBadgeBorderLight,
                )
                p < 0.50f -> AnatomyToneBadgeColors(
                    textColor = FormRecoveryMintTokens.lowTextLight,
                    bgColor = FormRecoveryMintTokens.lowBadgeBgLight,
                    borderColor = FormRecoveryMintTokens.lowBadgeBorderLight,
                )
                p < 0.85f -> AnatomyToneBadgeColors(
                    textColor = FormRecoveryMintTokens.midTextLight,
                    bgColor = FormRecoveryMintTokens.midBadgeBgLight,
                    borderColor = FormRecoveryMintTokens.midBadgeBorderLight,
                )
                else -> AnatomyToneBadgeColors(
                    textColor = FormRecoveryMintTokens.readyTextLight,
                    bgColor = FormRecoveryMintTokens.readyBadgeBgLight,
                    borderColor = FormRecoveryMintTokens.readyBadgeBorderLight,
                )
            }
        }
    }
}

private val DefaultDarkMaximumBarBrush: Brush = Brush.horizontalGradient(
    colors = listOf(Color(0xFF58C995), Color(0xFF2CE89B), FormRecoveryMintTokens.ready),
)

private val DefaultDarkAnatomyColors = FormAnatomyColors(
    loadByLevel = mapOf(
        MuscleLoadLevel.REST to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.neutralDark,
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
            textColor = FormRecoveryMintTokens.ready,
            barBrush = DefaultDarkMaximumBarBrush,
            badgeBorder = FormRecoveryMintTokens.readyBadgeBorderDark,
            badgeBg = FormRecoveryMintTokens.readyBadgeBgDark,
        ),
        MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.ready,
            barBrush = DefaultDarkMaximumBarBrush,
            badgeBorder = FormRecoveryMintTokens.readyBadgeBorderDark,
            badgeBg = FormRecoveryMintTokens.readyBadgeBgDark,
        ),
    ),
    badgeByTone = mapOf(
        MuscleStateTone.NEUTRAL to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.neutralDark,
            bgColor = FormRecoveryMintTokens.neutralBgDark,
            borderColor = FormRecoveryMintTokens.neutralBorderDark,
        ),
        MuscleStateTone.MINT to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.high,
            bgColor = FormRecoveryMintTokens.midBadgeBgDark,
            borderColor = FormRecoveryMintTokens.midBadgeBorderDark,
        ),
        MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.ready,
            bgColor = FormRecoveryMintTokens.readyBadgeBgDark,
            borderColor = FormRecoveryMintTokens.readyBadgeBorderDark,
        ),
        MuscleStateTone.AMBER to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.mid,
            bgColor = FormRecoveryMintTokens.midBadgeBgDark,
            borderColor = FormRecoveryMintTokens.midBadgeBorderDark,
        ),
        MuscleStateTone.ORANGE to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.low,
            bgColor = FormRecoveryMintTokens.lowBadgeBgDark,
            borderColor = FormRecoveryMintTokens.lowBadgeBorderDark,
        ),
        MuscleStateTone.DANGER to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.fatigued,
            bgColor = FormRecoveryMintTokens.fatiguedBadgeBgDark,
            borderColor = FormRecoveryMintTokens.fatiguedBadgeBorderDark,
        ),
    ),
    legendGradientColors = MintLegendGradientColors,
    legendMinLabelColor = FormRecoveryMintTokens.fatigued,
    legendMaxLabelColor = FormRecoveryMintTokens.ready,
    recoveryUntrainedColor = FormRecoveryMintTokens.neutralDark,
    isDarkTheme = true,
)

private val DefaultLightAnatomyColors = FormAnatomyColors(
    loadByLevel = mapOf(
        MuscleLoadLevel.REST to AnatomyLoadColorSpec(
            textColor = Color(0xFF64748B),
            barBrush = SolidColor(Color(0xFFD5E1DD)),
            badgeBorder = FormRecoveryMintTokens.neutralBorderLight,
            badgeBg = FormRecoveryMintTokens.neutralBgLight,
        ),
        MuscleLoadLevel.LIGHT to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.fatiguedTextLight,
            barBrush = SolidColor(FormRecoveryMintTokens.fatigued),
            badgeBorder = FormRecoveryMintTokens.fatiguedBadgeBorderLight,
            badgeBg = FormRecoveryMintTokens.fatiguedBadgeBgLight,
        ),
        MuscleLoadLevel.MODERATE to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.lowTextLight,
            barBrush = SolidColor(FormRecoveryMintTokens.low),
            badgeBorder = FormRecoveryMintTokens.lowBadgeBorderLight,
            badgeBg = FormRecoveryMintTokens.lowBadgeBgLight,
        ),
        MuscleLoadLevel.OPTIMAL to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.midTextLight,
            barBrush = SolidColor(FormRecoveryMintTokens.mid),
            badgeBorder = FormRecoveryMintTokens.midBadgeBorderLight,
            badgeBg = FormRecoveryMintTokens.midBadgeBgLight,
        ),
        MuscleLoadLevel.HIGH to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.readyTextLight,
            barBrush = SolidColor(FormRecoveryMintTokens.high),
            badgeBorder = FormRecoveryMintTokens.readyBadgeBorderLight,
            badgeBg = FormRecoveryMintTokens.readyBadgeBgLight,
        ),
        MuscleLoadLevel.MAXIMUM to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.readyTextLight,
            barBrush = Brush.horizontalGradient(
                colors = listOf(FormRecoveryMintTokens.mid, FormRecoveryMintTokens.high, FormRecoveryMintTokens.ready),
            ),
            badgeBorder = FormRecoveryMintTokens.readyBadgeBorderLight,
            badgeBg = FormRecoveryMintTokens.readyBadgeBgLight,
        ),
        MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
            textColor = FormRecoveryMintTokens.readyTextLight,
            barBrush = Brush.horizontalGradient(
                colors = listOf(FormRecoveryMintTokens.mid, FormRecoveryMintTokens.high, FormRecoveryMintTokens.ready),
            ),
            badgeBorder = FormRecoveryMintTokens.readyBadgeBorderLight,
            badgeBg = FormRecoveryMintTokens.readyBadgeBgLight,
        ),
    ),
    badgeByTone = mapOf(
        MuscleStateTone.NEUTRAL to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.neutralLight,
            bgColor = FormRecoveryMintTokens.neutralBgLight,
            borderColor = FormRecoveryMintTokens.neutralBorderLight,
        ),
        MuscleStateTone.MINT to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.readyTextLight,
            bgColor = FormRecoveryMintTokens.readyBadgeBgLight,
            borderColor = FormRecoveryMintTokens.readyBadgeBorderLight,
        ),
        MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.readyTextLight,
            bgColor = FormRecoveryMintTokens.readyBadgeBgLight,
            borderColor = FormRecoveryMintTokens.readyBadgeBorderLight,
        ),
        MuscleStateTone.AMBER to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.midTextLight,
            bgColor = FormRecoveryMintTokens.midBadgeBgLight,
            borderColor = FormRecoveryMintTokens.midBadgeBorderLight,
        ),
        MuscleStateTone.ORANGE to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.lowTextLight,
            bgColor = FormRecoveryMintTokens.lowBadgeBgLight,
            borderColor = FormRecoveryMintTokens.lowBadgeBorderLight,
        ),
        MuscleStateTone.DANGER to AnatomyToneBadgeColors(
            textColor = FormRecoveryMintTokens.fatiguedTextLight,
            bgColor = FormRecoveryMintTokens.fatiguedBadgeBgLight,
            borderColor = FormRecoveryMintTokens.fatiguedBadgeBorderLight,
        ),
    ),
    legendGradientColors = MintLegendGradientColors,
    legendMinLabelColor = FormRecoveryMintTokens.fatiguedTextLight,
    legendMaxLabelColor = FormRecoveryMintTokens.readyTextLight,
    recoveryUntrainedColor = FormRecoveryMintTokens.neutralLight,
    isDarkTheme = false,
)

private fun formAnatomyColors(
    darkTheme: Boolean,
): FormAnatomyColors = if (darkTheme) DefaultDarkAnatomyColors else DefaultLightAnatomyColors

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
    val anatomyColors = formAnatomyColors(darkTheme = darkTheme)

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
