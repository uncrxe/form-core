package com.formcore.core.designsystem

import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleStateTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormColorsTest {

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
}
