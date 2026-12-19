package com.formcore.core.designsystem

import androidx.compose.ui.graphics.Color
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleRecoveryCalculator
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.model.MuscleRecoveryStage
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
    fun anatomyRecoveryScaleIsStrictlyMintAndSyncedAcrossAllThemes() {
        val expectedLegend = MuscleRecoveryCalculator.RECOVERY_COLOR_STOPS.map { stop ->
            Color(red = stop.r, green = stop.g, blue = stop.b)
        }

        for (darkTheme in listOf(true, false)) {
            for (accent in FormThemeAccent.entries) {
                val anatomy = formColorPalette(darkTheme = darkTheme, accent = accent).anatomy

                assertEquals(expectedLegend, anatomy.legendGradientColors)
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

                // Untrained / no data always resolves to neutral gray
                assertEquals(
                    anatomy.recoveryUntrainedColor,
                    anatomy.recoveryColorFor(MuscleRecoveryStage.UNTRAINED, 1f),
                )
                assertEquals(
                    anatomy.recoveryUntrainedColor,
                    anatomy.recoveryColorFor(MuscleRecoveryStage.FATIGUED, 0.2f, hasData = false),
                )
                assertNull(anatomy.recoveryTintArgbFor(MuscleRecoveryStage.UNTRAINED, 1f))
                assertNull(anatomy.recoveryTintArgbFor(MuscleRecoveryStage.FATIGUED, 0.2f, hasData = false))

                // Single source of truth with MuscleRecoveryCalculator packed ARGB
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { p ->
                    val stage = when {
                        p < 0.5f -> MuscleRecoveryStage.FATIGUED
                        p < 1f -> MuscleRecoveryStage.RECOVERING
                        else -> MuscleRecoveryStage.RECOVERED
                    }
                    assertEquals(
                        MuscleRecoveryCalculator.getRecoveryColorPackedArgb(stage, p, 80),
                        anatomy.recoveryTintArgbFor(stage, p, 80),
                    )
                    assertNotWarmColor("recoveryColorFor($p)", anatomy.recoveryColorFor(stage, p, 80))
                    val rb = anatomy.recoveryBadgeColorsFor(stage, p, 80)
                    assertNotWarmColor("recoveryBadge($p).text", rb.textColor)
                    assertNotWarmColor("recoveryBadge($p).bg", rb.bgColor)
                    assertNotWarmColor("recoveryBadge($p).border", rb.borderColor)
                }

                // Monotonic brightness & saturation along recovery progress
                val c0 = anatomy.recoveryColorFor(MuscleRecoveryStage.FATIGUED, 0f)
                val cMid = anatomy.recoveryColorFor(MuscleRecoveryStage.RECOVERING, 0.5f)
                val c1 = anatomy.recoveryColorFor(MuscleRecoveryStage.RECOVERED, 1f)
                val (_, s0, v0) = rgbToHsv(c0)
                val (_, sMid, vMid) = rgbToHsv(cMid)
                val (_, s1, v1) = rgbToHsv(c1)
                assertTrue(s0 < sMid && sMid < s1)
                assertTrue(v0 < vMid && vMid < v1)
            }
        }
    }
}
