package com.formcore.core.designsystem

import androidx.compose.ui.graphics.Color
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleStateTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormColorsTest {

    private fun rgbToHsv(color: Color): Triple<Float, Float, Float> {
        val rf = color.red
        val gf = color.green
        val bf = color.blue
        val maxC = maxOf(rf, gf, bf)
        val minC = minOf(rf, gf, bf)
        val delta = maxC - minC
        val hue = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        val sat = if (maxC == 0f) 0f else delta / maxC
        return Triple(hue, sat, maxC)
    }

    private fun assertNotWarmColor(label: String, color: Color) {
        val (_, sat, valB) = rgbToHsv(color)
        if (sat < 0.08f || valB < 0.05f) return // neutral gray / near-black
        val hue = rgbToHsv(color).first
        assertTrue(
            "$label must not be red/orange/yellow (hue=$hue, sat=$sat, val=$valB, color=$color)",
            hue > 75f && hue < 340f,
        )
    }

    @Test
    fun anatomyPaletteProvidesAllLevelsAndTonesAcrossAllThemes() {
        for (darkTheme in listOf(true, false)) {
            for (accent in FormThemeAccent.entries) {
                val palette = formColorPalette(darkTheme = darkTheme, accent = accent)
                assertEquals(MuscleLoadLevel.entries.toSet(), palette.anatomy.loadByLevel.keys)
                assertEquals(MuscleStateTone.entries.toSet(), palette.anatomy.badgeByTone.keys)
                assertTrue(palette.anatomy.legendGradientColors.size >= 4)

                MuscleLoadLevel.entries.forEach { level ->
                    palette.anatomy.loadColorsFor(level)
                }
                MuscleStateTone.entries.forEach { tone ->
                    palette.anatomy.badgeColorsFor(tone)
                }
            }
        }
    }

    @Test
    fun anatomyLoadScaleReusesExistingMintTokensAcrossAllThemes() {
        for (darkTheme in listOf(true, false)) {
            for (accent in FormThemeAccent.entries) {
                val anatomy = formColorPalette(darkTheme = darkTheme, accent = accent).anatomy

                anatomy.legendGradientColors.forEachIndexed { idx, c ->
                    assertNotWarmColor("legend[$idx]", c)
                }
                assertNotWarmColor("legendMinLabel", anatomy.legendMinLabelColor)
                assertNotWarmColor("legendMaxLabel", anatomy.legendMaxLabelColor)

                MuscleStateTone.entries.forEach { tone ->
                    val badge = anatomy.badgeColorsFor(tone)
                    assertNotWarmColor("badge.$tone.text", badge.textColor)
                    assertNotWarmColor("badge.$tone.bg", badge.bgColor)
                    assertNotWarmColor("badge.$tone.border", badge.borderColor)
                }

                MuscleLoadLevel.entries.forEach { level ->
                    val spec = anatomy.loadColorsFor(level)
                    assertNotWarmColor("load.$level.text", spec.textColor)
                    assertNotWarmColor("load.$level.bg", spec.badgeBg)
                    assertNotWarmColor("load.$level.border", spec.badgeBorder)
                }

                // 0% load always resolves to neutral gray and null atlas tint
                assertEquals(anatomy.untrainedColor, anatomy.loadColorFor(0))
                assertNull(anatomy.loadTintArgbFor(0))

                // Single source of truth with MuscleLoadEngine packed ARGB
                listOf(10, 25, 50, 75, 100, 150).forEach { pct ->
                    assertEquals(
                        MuscleLoadEngine.getMuscleColorPackedArgb(pct),
                        anatomy.loadTintArgbFor(pct),
                    )
                    assertNotWarmColor("loadColorFor($pct)", anatomy.loadColorFor(pct))
                    val badge = anatomy.loadBadgeColorsFor(pct)
                    val levelSpec = anatomy.loadColorsFor(MuscleLoadEngine.getLoadLevel(pct))
                    assertEquals(levelSpec.textColor, badge.textColor)
                    assertEquals(levelSpec.badgeBg, badge.bgColor)
                    assertEquals(levelSpec.badgeBorder, badge.borderColor)
                }

                // Higher load produces equal or brighter/more saturated mint
                val cLow = anatomy.loadColorFor(20)
                val cMid = anatomy.loadColorFor(60)
                val cHigh = anatomy.loadColorFor(100)
                val (_, sLow, vLow) = rgbToHsv(cLow)
                val (_, sMid, vMid) = rgbToHsv(cMid)
                val (_, sHigh, vHigh) = rgbToHsv(cHigh)
                assertTrue(sLow <= sMid && sMid < sHigh)
                assertTrue(vLow <= vMid && vMid < vHigh)
            }
        }
    }
}
