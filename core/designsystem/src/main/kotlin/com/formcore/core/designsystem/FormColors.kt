package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import com.formcore.core.domain.MuscleLoadEngine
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
    val legendMinLabelColor: Color,
    val legendMaxLabelColor: Color,
    val untrainedColor: Color,
    val isDarkTheme: Boolean = true,
) {
    fun loadColorsFor(level: MuscleLoadLevel): AnatomyLoadColorSpec =
        loadByLevel.getValue(level)

    fun badgeColorsFor(tone: MuscleStateTone): AnatomyToneBadgeColors =
        badgeByTone.getValue(tone)

    /**
     * Single canonical load-based mint color across atlas callouts and muscle cards.
     * Returns neutral gray for 0% load and delegates active scaling to [MuscleLoadEngine].
     */
    fun loadColorFor(percent: Int): Color {
        if (percent <= 0) return untrainedColor
        val tint = MuscleLoadEngine.getMuscleColorRgbAlpha(percent) ?: return untrainedColor
        return Color(red = tint.r, green = tint.g, blue = tint.b)
    }

    fun loadTintArgbFor(percent: Int): Int? =
        MuscleLoadEngine.getMuscleColorPackedArgb(percent)

    fun loadBadgeColorsFor(percent: Int): AnatomyToneBadgeColors {
        val spec = loadColorsFor(MuscleLoadEngine.getLoadLevel(percent))
        return AnatomyToneBadgeColors(
            textColor = spec.textColor,
            bgColor = spec.badgeBg,
            borderColor = spec.badgeBorder,
        )
    }
}

private val EmeraldDarkPrimary = Color(0xFF10B981)
private val EmeraldLightPrimary = Color(0xFF059669)
private val EmeraldSoft = Color(0xFF34D399)
private val MintDarkPrimary = Color(0xFF00FFA3)
private val MintLightPrimary = Color(0xFF00A86B)
private val MintSoft = Color(0xFF6EE7B7)
private val AmberDarkPrimary = Color(0xFFF59E0B)
private val AmberLightPrimary = Color(0xFFD97706)
private val AmberSoft = Color(0xFFFBBF24)

private fun formAnatomyColors(
    darkTheme: Boolean,
    textSecondary: Color,
    textMuted: Color,
    borderSubtle: Color,
    borderElevated: Color,
    inspectorNeutralBg: Color,
    inspectorNeutralBorder: Color,
    emeraldCompletedBg: Color,
    emeraldCompletedBorder: Color,
    emeraldActionBg: Color,
    emeraldActionBorder: Color,
): FormAnatomyColors {
    val mintAccent = if (darkTheme) MintDarkPrimary else MintLightPrimary
    val maxBarBrush = Brush.horizontalGradient(
        colors = listOf(
            mintAccent.copy(alpha = 0.56f),
            mintAccent.copy(alpha = 0.68f),
            mintAccent.copy(alpha = 0.80f),
        ),
    )

    return if (darkTheme) {
        // Reuses existing FORM Core dark tokens only — Mint Accent (#00FFA3) with muted alpha:
        // REST/NEUTRAL -> textSecondary (#9CA3AF), inspectorNeutralBg, inspectorNeutralBorder, borderElevated
        // LIGHT -> Mint Accent at soft alpha (0.30f bar / 0.62f text)
        // MODERATE/OPTIMAL -> Mint Accent at medium alpha (0.50f..0.62f bar / 0.72f..0.80f text)
        // HIGH/MAX/OVERLOAD -> Mint Accent capped at calm ~0.80f opacity (zero neon glare on #000)
        val lightMintText = mintAccent.copy(alpha = 0.62f)
        val medMintText = mintAccent.copy(alpha = 0.76f)
        val highMintText = mintAccent.copy(alpha = 0.85f)
        val mediumPillBg = mintAccent.copy(alpha = 0.12f)
        val mediumGlowBorder = mintAccent.copy(alpha = 0.28f)
        val highPillBg = mintAccent.copy(alpha = 0.15f)
        val highGlowBorder = mintAccent.copy(alpha = 0.34f)

        FormAnatomyColors(
            loadByLevel = mapOf(
                MuscleLoadLevel.REST to AnatomyLoadColorSpec(
                    textColor = textSecondary,
                    barBrush = SolidColor(borderElevated),
                    badgeBorder = inspectorNeutralBorder,
                    badgeBg = inspectorNeutralBg,
                ),
                MuscleLoadLevel.LIGHT to AnatomyLoadColorSpec(
                    textColor = lightMintText,
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.30f)),
                    badgeBorder = emeraldCompletedBorder,
                    badgeBg = emeraldCompletedBg,
                ),
                MuscleLoadLevel.MODERATE to AnatomyLoadColorSpec(
                    textColor = medMintText,
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.52f)),
                    badgeBorder = emeraldActionBorder,
                    badgeBg = emeraldActionBg,
                ),
                MuscleLoadLevel.OPTIMAL to AnatomyLoadColorSpec(
                    textColor = medMintText,
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.62f)),
                    badgeBorder = mediumGlowBorder,
                    badgeBg = mediumPillBg,
                ),
                MuscleLoadLevel.HIGH to AnatomyLoadColorSpec(
                    textColor = highMintText,
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.72f)),
                    badgeBorder = highGlowBorder,
                    badgeBg = highPillBg,
                ),
                MuscleLoadLevel.MAXIMUM to AnatomyLoadColorSpec(
                    textColor = highMintText,
                    barBrush = maxBarBrush,
                    badgeBorder = highGlowBorder,
                    badgeBg = highPillBg,
                ),
                MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
                    textColor = highMintText,
                    barBrush = maxBarBrush,
                    badgeBorder = highGlowBorder,
                    badgeBg = highPillBg,
                ),
            ),
            badgeByTone = mapOf(
                MuscleStateTone.NEUTRAL to AnatomyToneBadgeColors(
                    textColor = textSecondary,
                    bgColor = inspectorNeutralBg,
                    borderColor = inspectorNeutralBorder,
                ),
                MuscleStateTone.MINT to AnatomyToneBadgeColors(
                    textColor = medMintText,
                    bgColor = emeraldActionBg,
                    borderColor = emeraldActionBorder,
                ),
                MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
                    textColor = highMintText,
                    bgColor = highPillBg,
                    borderColor = highGlowBorder,
                ),
                MuscleStateTone.AMBER to AnatomyToneBadgeColors(
                    textColor = medMintText,
                    bgColor = mediumPillBg,
                    borderColor = mediumGlowBorder,
                ),
                MuscleStateTone.ORANGE to AnatomyToneBadgeColors(
                    textColor = lightMintText,
                    bgColor = emeraldActionBg,
                    borderColor = emeraldActionBorder,
                ),
                MuscleStateTone.DANGER to AnatomyToneBadgeColors(
                    textColor = lightMintText,
                    bgColor = emeraldCompletedBg,
                    borderColor = emeraldCompletedBorder,
                ),
            ),
            legendGradientColors = listOf(
                textSecondary,
                mintAccent.copy(alpha = 0.30f),
                mintAccent.copy(alpha = 0.56f),
                mintAccent.copy(alpha = 0.80f),
            ),
            legendMinLabelColor = textSecondary,
            legendMaxLabelColor = highMintText,
            untrainedColor = textSecondary,
            isDarkTheme = true,
        )
    } else {
        // Reuses existing FORM Core light tokens only — Mint Accent (#00A86B) with calm alpha:
        val lightMintBg = mintAccent.copy(alpha = 0.08f)
        val lightMintBorder = mintAccent.copy(alpha = 0.22f)
        val medMintBg = mintAccent.copy(alpha = 0.12f)
        val medMintBorder = mintAccent.copy(alpha = 0.30f)
        val highMintBg = mintAccent.copy(alpha = 0.15f)
        val highMintBorder = mintAccent.copy(alpha = 0.38f)

        FormAnatomyColors(
            loadByLevel = mapOf(
                MuscleLoadLevel.REST to AnatomyLoadColorSpec(
                    textColor = textMuted,
                    barBrush = SolidColor(borderSubtle),
                    badgeBorder = inspectorNeutralBorder,
                    badgeBg = inspectorNeutralBg,
                ),
                MuscleLoadLevel.LIGHT to AnatomyLoadColorSpec(
                    textColor = textMuted,
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.30f)),
                    badgeBorder = lightMintBorder,
                    badgeBg = lightMintBg,
                ),
                MuscleLoadLevel.MODERATE to AnatomyLoadColorSpec(
                    textColor = mintAccent.copy(alpha = 0.80f),
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.52f)),
                    badgeBorder = medMintBorder,
                    badgeBg = medMintBg,
                ),
                MuscleLoadLevel.OPTIMAL to AnatomyLoadColorSpec(
                    textColor = mintAccent.copy(alpha = 0.86f),
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.62f)),
                    badgeBorder = medMintBorder,
                    badgeBg = medMintBg,
                ),
                MuscleLoadLevel.HIGH to AnatomyLoadColorSpec(
                    textColor = mintAccent.copy(alpha = 0.90f),
                    barBrush = SolidColor(mintAccent.copy(alpha = 0.72f)),
                    badgeBorder = highMintBorder,
                    badgeBg = highMintBg,
                ),
                MuscleLoadLevel.MAXIMUM to AnatomyLoadColorSpec(
                    textColor = mintAccent.copy(alpha = 0.90f),
                    barBrush = maxBarBrush,
                    badgeBorder = highMintBorder,
                    badgeBg = highMintBg,
                ),
                MuscleLoadLevel.OVERLOAD to AnatomyLoadColorSpec(
                    textColor = mintAccent.copy(alpha = 0.90f),
                    barBrush = maxBarBrush,
                    badgeBorder = highMintBorder,
                    badgeBg = highMintBg,
                ),
            ),
            badgeByTone = mapOf(
                MuscleStateTone.NEUTRAL to AnatomyToneBadgeColors(
                    textColor = textSecondary,
                    bgColor = inspectorNeutralBg,
                    borderColor = inspectorNeutralBorder,
                ),
                MuscleStateTone.MINT to AnatomyToneBadgeColors(
                    textColor = mintAccent.copy(alpha = 0.85f),
                    bgColor = medMintBg,
                    borderColor = medMintBorder,
                ),
                MuscleStateTone.POSITIVE to AnatomyToneBadgeColors(
                    textColor = mintAccent.copy(alpha = 0.90f),
                    bgColor = highMintBg,
                    borderColor = highMintBorder,
                ),
                MuscleStateTone.AMBER to AnatomyToneBadgeColors(
                    textColor = mintAccent.copy(alpha = 0.82f),
                    bgColor = medMintBg,
                    borderColor = medMintBorder,
                ),
                MuscleStateTone.ORANGE to AnatomyToneBadgeColors(
                    textColor = mintAccent.copy(alpha = 0.78f),
                    bgColor = lightMintBg,
                    borderColor = lightMintBorder,
                ),
                MuscleStateTone.DANGER to AnatomyToneBadgeColors(
                    textColor = textMuted,
                    bgColor = lightMintBg,
                    borderColor = lightMintBorder,
                ),
            ),
            legendGradientColors = listOf(
                textMuted,
                mintAccent.copy(alpha = 0.30f),
                mintAccent.copy(alpha = 0.56f),
                mintAccent.copy(alpha = 0.80f),
            ),
            legendMinLabelColor = textSecondary,
            legendMaxLabelColor = mintAccent.copy(alpha = 0.88f),
            untrainedColor = textSecondary,
            isDarkTheme = false,
        )
    }
}

private val DefaultDarkAnatomyColors: FormAnatomyColors = formAnatomyColors(
    darkTheme = true,
    textSecondary = Color(0xFF9CA3AF),
    textMuted = Color(0xFF6B7280),
    borderSubtle = Color(0xFF1C292D),
    borderElevated = Color(0xFF26353A),
    inspectorNeutralBg = Color(0xFF141D20),
    inspectorNeutralBorder = Color(0xFF253236),
    emeraldCompletedBg = MintDarkPrimary.copy(alpha = 0.08f),
    emeraldCompletedBorder = MintDarkPrimary.copy(alpha = 0.20f),
    emeraldActionBg = MintDarkPrimary.copy(alpha = 0.11f),
    emeraldActionBorder = MintDarkPrimary.copy(alpha = 0.25f),
)

private val DefaultLightAnatomyColors: FormAnatomyColors = formAnatomyColors(
    darkTheme = false,
    textSecondary = Color(0xFF475569),
    textMuted = Color(0xFF64748B),
    borderSubtle = Color(0xFFD5E1DD),
    borderElevated = Color(0xFFC2D4CE),
    inspectorNeutralBg = Color(0xFFEFF4F2),
    inspectorNeutralBorder = Color(0xFFCBD8D3),
    emeraldCompletedBg = MintLightPrimary.copy(alpha = 0.10f),
    emeraldCompletedBorder = MintLightPrimary.copy(alpha = 0.26f),
    emeraldActionBg = MintLightPrimary.copy(alpha = 0.10f),
    emeraldActionBorder = MintLightPrimary.copy(alpha = 0.26f),
)

private fun formAnatomyColors(darkTheme: Boolean): FormAnatomyColors =
    if (darkTheme) DefaultDarkAnatomyColors else DefaultLightAnatomyColors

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
        FormThemeAccent.EMERALD -> if (darkTheme) EmeraldDarkPrimary else EmeraldLightPrimary
        FormThemeAccent.MINT -> if (darkTheme) MintDarkPrimary else MintLightPrimary
        FormThemeAccent.AMBER -> if (darkTheme) AmberDarkPrimary else AmberLightPrimary
    }
    val soft = when (accent) {
        FormThemeAccent.EMERALD -> EmeraldSoft
        FormThemeAccent.MINT -> MintSoft
        FormThemeAccent.AMBER -> AmberSoft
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
