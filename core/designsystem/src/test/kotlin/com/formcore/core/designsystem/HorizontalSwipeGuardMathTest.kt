package com.formcore.core.designsystem

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.Velocity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HorizontalSwipeGuardMathTest {

    @Test
    fun `horizontal drag past touch slop locks horizontal swipe`() {
        val slop = 16f
        assertFalse(HorizontalSwipeGuardMath.shouldLockHorizontalDrag(10f, 0f, slop))
        assertTrue(HorizontalSwipeGuardMath.shouldLockHorizontalDrag(22f, 8f, slop))
        assertTrue(HorizontalSwipeGuardMath.shouldLockHorizontalDrag(-22f, 5f, slop))
        assertFalse(HorizontalSwipeGuardMath.shouldLockHorizontalDrag(20f, 25f, slop))
    }

    @Test
    fun `vertical drag past touch slop aborts horizontal guard so vertical scroll works`() {
        val slop = 16f
        assertTrue(HorizontalSwipeGuardMath.shouldAbortForVerticalDrag(6f, 20f, slop))
        assertTrue(HorizontalSwipeGuardMath.shouldAbortForVerticalDrag(20f, -20f, slop))
        assertFalse(HorizontalSwipeGuardMath.shouldAbortForVerticalDrag(24f, 18f, slop))
    }

    @Test
    fun `post scroll and post fling consume only horizontal remainder`() {
        val postScroll = HorizontalSwipeGuardMath.consumeHorizontalPostScroll(Offset(42f, -15f))
        assertEquals(Offset(42f, 0f), postScroll)

        val postFling = HorizontalSwipeGuardMath.consumeHorizontalPostFling(Velocity(-650f, 320f))
        assertEquals(Velocity(-650f, 0f), postFling)
    }
}
