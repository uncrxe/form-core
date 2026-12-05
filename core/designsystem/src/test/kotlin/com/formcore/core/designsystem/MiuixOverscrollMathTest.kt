package com.formcore.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MiuixOverscrollMathTest {

    @Test
    fun `maxOverscrollPx is bounded around 28 percent of viewport height`() {
        val viewport = 2400f
        val maxExtent = MiuixOverscrollMath.maxOverscrollPx(viewport)
        assertEquals(2400f * 0.28f, maxExtent, 0.01f)
        assertTrue(maxExtent in (viewport * 0.25f)..(viewport * 0.30f))
    }

    @Test
    fun `rubberBand is monotonic and never exceeds maxExtent`() {
        val maxExtent = MiuixOverscrollMath.maxOverscrollPx(2200f)
        var prev = 0f
        for (raw in listOf(20f, 80f, 200f, 500f, 1200f, 5000f, 20000f)) {
            val visual = MiuixOverscrollMath.rubberBand(raw, maxExtent)
            assertTrue("Expected $visual > $prev", visual > prev)
            assertTrue("Expected $visual < $maxExtent", visual < maxExtent)
            prev = visual
        }
        assertEquals(0f, MiuixOverscrollMath.rubberBand(0f, maxExtent), 0.0001f)
    }

    @Test
    fun `rubberBand exhibits increasing resistance as pull grows`() {
        val maxExtent = MiuixOverscrollMath.maxOverscrollPx(2200f)
        val firstStep = MiuixOverscrollMath.rubberBand(100f, maxExtent)
        val secondStep = MiuixOverscrollMath.rubberBand(200f, maxExtent) - firstStep
        val thirdStep = MiuixOverscrollMath.rubberBand(300f, maxExtent) - (firstStep + secondStep)
        assertTrue(firstStep > secondStep)
        assertTrue(secondStep > thirdStep)
    }

    @Test
    fun `inverseRubberBand round-trips rubberBand within tolerance`() {
        val maxExtent = MiuixOverscrollMath.maxOverscrollPx(2000f)
        for (raw in listOf(-450f, -120f, 0f, 95f, 380f)) {
            val visual = MiuixOverscrollMath.rubberBand(raw, maxExtent)
            val recovered = MiuixOverscrollMath.inverseRubberBand(visual, maxExtent)
            assertEquals(raw, recovered, 0.05f)
        }
    }

    @Test
    fun `pulling back toward zero moves linearly and clamps at zero`() {
        val maxExtent = MiuixOverscrollMath.maxOverscrollPx(2000f)
        val pulled = MiuixOverscrollMath.nextOverscrollOffset(0f, 200f, maxExtent)
        assertTrue(pulled > 0f)

        val partialReturn = MiuixOverscrollMath.nextOverscrollOffset(pulled, -20f, maxExtent)
        assertEquals(pulled - 20f, partialReturn, 0.01f)

        val fullReturn = MiuixOverscrollMath.nextOverscrollOffset(pulled, -(pulled + 50f), maxExtent)
        assertEquals(0f, fullReturn, 0.0001f)
    }

    @Test
    fun `fling bounce target is zero below threshold and bounded above`() {
        val maxExtent = MiuixOverscrollMath.maxOverscrollPx(2400f)
        assertEquals(0f, MiuixOverscrollMath.computeFlingBounceTarget(80f, maxExtent), 0.0001f)
        assertEquals(0f, MiuixOverscrollMath.computeFlingBounceTarget(-100f, maxExtent), 0.0001f)

        val downBounce = MiuixOverscrollMath.computeFlingBounceTarget(4000f, maxExtent)
        val upBounce = MiuixOverscrollMath.computeFlingBounceTarget(-4000f, maxExtent)
        assertTrue(downBounce > 0f)
        assertTrue(upBounce < 0f)
        assertTrue(abs(downBounce) < maxExtent * 0.6f)
    }
}
