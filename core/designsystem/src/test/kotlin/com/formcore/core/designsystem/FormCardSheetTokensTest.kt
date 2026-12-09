package com.formcore.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormCardSheetTokensTest {

    @Test
    fun `sheet tiers follow strict R7 height ladder`() {
        assertEquals(0.45f, FormCardSheetSize.SMALL.maxHeightFraction, 0.001f)
        assertEquals(0.70f, FormCardSheetSize.MEDIUM.maxHeightFraction, 0.001f)
        assertEquals(0.90f, FormCardSheetSize.LARGE.maxHeightFraction, 0.001f)
        assertTrue(FormCardSheetSize.SMALL.maxHeightFraction < FormCardSheetSize.MEDIUM.maxHeightFraction)
        assertTrue(FormCardSheetSize.MEDIUM.maxHeightFraction < FormCardSheetSize.LARGE.maxHeightFraction)
    }

    @Test
    fun `maxCardHeightDp scales screen height by tier fraction`() {
        val screenHeight = 800f
        assertEquals(360f, FormCardSheetSizing.maxCardHeightDp(screenHeight, FormCardSheetSize.SMALL), 0.01f)
        assertEquals(560f, FormCardSheetSizing.maxCardHeightDp(screenHeight, FormCardSheetSize.MEDIUM), 0.01f)
        assertEquals(720f, FormCardSheetSizing.maxCardHeightDp(screenHeight, FormCardSheetSize.LARGE), 0.01f)
    }

    @Test
    fun `resolvedCardWidthDp applies 12dp margins and 560dp tablet cap`() {
        assertEquals(12f, FormTokens.sheetHorizontalMargin.value, 0.01f)
        assertEquals(560f, FormTokens.sheetMaxWidth.value, 0.01f)
        assertEquals(366f, FormCardSheetSizing.resolvedCardWidthDp(390f), 0.01f)
        assertEquals(560f, FormCardSheetSizing.resolvedCardWidthDp(900f), 0.01f)
    }

    @Test
    fun `interactive density tokens match design system bounds`() {
        assertTrue(FormTokens.listRowMinHeight.value in 52f..60f)
        assertTrue(FormTokens.tileMinHeight.value in 44f..52f)
    }

    @Test
    fun `floating bottom nav capsule tokens match specification`() {
        assertEquals(64f, FormTokens.bottomNavHeight.value, 0.01f)
        assertEquals(16f, FormTokens.bottomNavHorizontalMargin.value, 0.01f)
        assertEquals(12f, FormTokens.bottomNavBottomMargin.value, 0.01f)
    }

    @Test
    fun `active workout player tokens match design spec`() {
        assertEquals(16f, ActivePlayerTokens.screenHorizontalPadding.value, 0.01f)
        assertEquals(16f, ActivePlayerTokens.cardSpacing.value, 0.01f)
        assertEquals(28f, ActivePlayerTokens.cardCornerRadius.value, 0.01f)
        assertEquals(110f, ActivePlayerTokens.weightTileSize.value, 0.01f)
        assertEquals(78f, ActivePlayerTokens.weightRingDiameter.value, 0.01f)
        assertEquals(6f, ActivePlayerTokens.weightRingStrokeWidth.value, 0.01f)
        assertEquals(36f, ActivePlayerTokens.setCircleSize.value, 0.01f)
        assertEquals(40f, ActivePlayerTokens.restBarHeight.value, 0.01f)
        assertEquals(44f, ActivePlayerTokens.addExerciseButtonHeight.value, 0.01f)
    }

    @Test
    fun `active workout player palette tokens differ cleanly across themes and accents`() {
        val darkEmerald = formColorPalette(darkTheme = true, accent = FormThemeAccent.EMERALD)
        val lightEmerald = formColorPalette(darkTheme = false, accent = FormThemeAccent.EMERALD)
        val darkAmber = formColorPalette(darkTheme = true, accent = FormThemeAccent.AMBER)

        assertTrue(darkEmerald.activeInsetBg != darkEmerald.surfaceCard)
        assertTrue(darkEmerald.activeInsetBg != lightEmerald.activeInsetBg)
        assertTrue(darkEmerald.activeMintPillBg != darkAmber.activeMintPillBg)
        assertTrue(darkEmerald.activeRingTrack != darkEmerald.mintPrimary)
    }
}
