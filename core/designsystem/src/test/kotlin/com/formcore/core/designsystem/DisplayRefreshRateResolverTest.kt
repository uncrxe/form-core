package com.formcore.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayRefreshRateResolverTest {

    @Test
    fun `filters only modes with matching physical resolution and sorts unique rounded rates`() {
        val modes = listOf(
            DisplayModeSpec(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 60.00f),
            DisplayModeSpec(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 59.94f),
            DisplayModeSpec(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 90.00f),
            DisplayModeSpec(modeId = 4, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 119.98f),
            DisplayModeSpec(modeId = 5, physicalWidth = 1440, physicalHeight = 3200, refreshRateHz = 144.00f),
        )

        val sameRes = DisplayRefreshRateResolver.filterSameResolutionModes(modes, 1080, 2400)
        assertEquals(listOf(1, 2, 3, 4), sameRes.map { it.modeId })

        val rates = DisplayRefreshRateResolver.extractUniqueSortedRatesHz(sameRes)
        assertEquals(listOf(60, 90, 120), rates)
    }

    @Test
    fun `auto mode picks highest available refresh rate and exact rate picks matching mode`() {
        val sameRes = listOf(
            DisplayModeSpec(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 60f),
            DisplayModeSpec(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 90f),
            DisplayModeSpec(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRateHz = 120f),
        )

        val autoTarget = DisplayRefreshRateResolver.resolveTargetMode(sameRes, preferredHz = 0)
        assertEquals(3, autoTarget?.modeId)

        val target90 = DisplayRefreshRateResolver.resolveTargetMode(sameRes, preferredHz = 90)
        assertEquals(2, target90?.modeId)

        val unsupportedTarget = DisplayRefreshRateResolver.resolveTargetMode(sameRes, preferredHz = 144)
        assertNull(unsupportedTarget)
    }

    @Test
    fun `unsupported saved refresh rate falls back to zero auto`() {
        assertEquals(
            0,
            DisplayRefreshRateResolver.normalizeSavedRefreshRateHz(
                savedHz = 120,
                supportedRatesHz = listOf(60),
            ),
        )
        assertEquals(
            90,
            DisplayRefreshRateResolver.normalizeSavedRefreshRateHz(
                savedHz = 90,
                supportedRatesHz = listOf(60, 90, 120),
            ),
        )
        assertEquals(
            0,
            DisplayRefreshRateResolver.normalizeSavedRefreshRateHz(
                savedHz = 0,
                supportedRatesHz = listOf(60, 120),
            ),
        )
    }
}
