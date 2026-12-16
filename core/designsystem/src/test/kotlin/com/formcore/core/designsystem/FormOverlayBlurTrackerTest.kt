package com.formcore.core.designsystem

import com.formcore.core.model.AnimationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormOverlayBlurTrackerTest {

    @Test
    fun singleOverlay_acquireAndRelease_togglesActiveStateAndCount() {
        val observed = mutableListOf<Int>()
        val tracker = FormOverlayCountTracker { observed.add(it) }

        assertFalse(tracker.isActive)
        assertEquals(0, tracker.activeCount)

        val token = tracker.acquire()
        assertTrue(tracker.isActive)
        assertEquals(1, tracker.activeCount)

        token.release()
        assertFalse(tracker.isActive)
        assertEquals(0, tracker.activeCount)
        assertEquals(listOf(1, 0), observed)
    }

    @Test
    fun nestedOverlays_keepBlurActiveUntilAllReleased() {
        val tracker = FormOverlayCountTracker()

        val first = tracker.acquire()
        val second = tracker.acquire()
        val third = tracker.acquire()
        assertEquals(3, tracker.activeCount)
        assertTrue(tracker.isActive)

        second.release()
        assertEquals(2, tracker.activeCount)
        assertTrue(tracker.isActive)

        first.release()
        assertEquals(1, tracker.activeCount)
        assertTrue(tracker.isActive)

        third.release()
        assertEquals(0, tracker.activeCount)
        assertFalse(tracker.isActive)
    }

    @Test
    fun duplicateRelease_isIdempotentAndNeverUnderflows() {
        val observed = mutableListOf<Int>()
        val tracker = FormOverlayCountTracker { observed.add(it) }

        val tokenA = tracker.acquire()
        val tokenB = tracker.acquire()
        assertEquals(2, tracker.activeCount)

        tokenA.release()
        tokenA.release()
        tokenA.release()

        assertTrue(tokenA.isReleased)
        assertFalse(tokenB.isReleased)
        assertEquals(1, tracker.activeCount)
        assertTrue(tracker.isActive)

        tokenB.release()
        tokenB.release()
        assertEquals(0, tracker.activeCount)
        assertFalse(tracker.isActive)
        assertEquals(listOf(1, 2, 1, 0), observed)
    }

    @Test
    fun rapidOpenCloseCycles_neverDriftCount() {
        val tracker = FormOverlayCountTracker()
        repeat(50) {
            val t1 = tracker.acquire()
            val t2 = tracker.acquire()
            t1.release()
            t2.release()
        }
        assertEquals(0, tracker.activeCount)
        assertFalse(tracker.isActive)
    }

    @Test
    fun reset_clearsActiveCountImmediately() {
        val tracker = FormOverlayCountTracker()
        val token = tracker.acquire()
        tracker.acquire()
        assertEquals(2, tracker.activeCount)

        tracker.reset()
        assertEquals(0, tracker.activeCount)
        assertFalse(tracker.isActive)

        // Subsequent release of prior token stays safe at 0
        token.release()
        assertEquals(0, tracker.activeCount)
    }

    @Test
    fun blurSpec_respectsAnimationModeAndApiFallbackContrast() {
        assertEquals(0, FormOverlayBlurSpec.resolveDurationMs(AnimationMode.OFF, reducedMotion = false))
        assertEquals(0, FormOverlayBlurSpec.resolveDurationMs(AnimationMode.FULL, reducedMotion = true))
        assertEquals(
            FormOverlayBlurSpec.ANIMATION_DURATION_REDUCED_MS,
            FormOverlayBlurSpec.resolveDurationMs(AnimationMode.REDUCED, reducedMotion = false),
        )
        assertEquals(
            FormOverlayBlurSpec.ANIMATION_DURATION_FULL_MS,
            FormOverlayBlurSpec.resolveDurationMs(AnimationMode.FULL, reducedMotion = false),
        )

        val api31DarkVeil = FormOverlayBlurSpec.resolveContrastVeilAlpha(supportsRenderEffectBlur = true, darkTheme = true)
        val legacyDarkVeil = FormOverlayBlurSpec.resolveContrastVeilAlpha(supportsRenderEffectBlur = false, darkTheme = true)
        assertTrue(api31DarkVeil < legacyDarkVeil)
        assertTrue(api31DarkVeil in 0.05f..0.25f)
        assertTrue(legacyDarkVeil in 0.35f..0.65f)
    }
}
