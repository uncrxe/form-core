package com.formcore.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WorkoutDurationCalculatorTest {

    @Test
    fun `formatStopwatch formats under and over one hour`() {
        assertEquals("0:00", WorkoutDurationCalculator.formatStopwatch(0))
        assertEquals("1:05", WorkoutDurationCalculator.formatStopwatch(65))
        assertEquals("1:01:09", WorkoutDurationCalculator.formatStopwatch(3669))
    }

    @Test
    fun `pause and resume preserve accumulated paused duration`() {
        val start = 1_000_000L
        val pausedAt = start + 120_000L
        val paused = WorkoutDurationCalculator.pauseWorkoutTiming(
            startTimestampMs = start,
            accumulatedPausedMs = 0L,
            pausedAtTimestampMs = null,
            nowMs = pausedAt,
        )
        assertEquals(pausedAt, paused.pausedAtTimestampMs)
        assertEquals(
            120,
            WorkoutDurationCalculator.calculateElapsedSeconds(
                startTimestampMs = paused.startTimestampMs,
                accumulatedPausedMs = paused.accumulatedPausedMs,
                pausedAtTimestampMs = paused.pausedAtTimestampMs,
                nowMs = pausedAt + 300_000L,
            ),
        )

        val resumedAt = pausedAt + 45_000L
        val resumed = WorkoutDurationCalculator.resumeWorkoutTiming(
            startTimestampMs = paused.startTimestampMs,
            accumulatedPausedMs = paused.accumulatedPausedMs,
            pausedAtTimestampMs = paused.pausedAtTimestampMs,
            nowMs = resumedAt,
        )
        assertNull(resumed.pausedAtTimestampMs)
        assertEquals(45_000L, resumed.accumulatedPausedMs)
        assertEquals(
            135,
            WorkoutDurationCalculator.calculateElapsedSeconds(
                startTimestampMs = resumed.startTimestampMs,
                accumulatedPausedMs = resumed.accumulatedPausedMs,
                pausedAtTimestampMs = resumed.pausedAtTimestampMs,
                nowMs = resumedAt + 15_000L,
            ),
        )
    }

    @Test
    fun `finalizeWorkoutTiming excludes active pause from total duration`() {
        val start = 10_000L
        val pausedAt = start + 600_000L // 10 min active
        val end = pausedAt + 300_000L // +5 min still paused

        val finalized = WorkoutDurationCalculator.finalizeWorkoutTiming(
            startTimestampMs = start,
            accumulatedPausedMs = 60_000L, // prior 1 min pause
            pausedAtTimestampMs = pausedAt,
            endTimestampMs = end,
        )
        assertEquals(540, finalized.durationSeconds)
        assertEquals(9, finalized.durationMinutes)
        assertEquals(360_000L, finalized.accumulatedPausedMs)
        assertNull(finalized.pausedAtTimestampMs)
    }

    @Test
    fun `calculateElapsedSeconds falls back to duration when startTimestampMs is zero`() {
        assertEquals(
            1845,
            WorkoutDurationCalculator.calculateElapsedSeconds(
                startTimestampMs = 0L,
                accumulatedPausedMs = 0L,
                pausedAtTimestampMs = null,
                durationSecondsFallback = 1845,
                durationMinutesFallback = 20,
                nowMs = 999_999_999L,
            ),
        )
        assertEquals(
            1200,
            WorkoutDurationCalculator.calculateElapsedSeconds(
                startTimestampMs = 0L,
                accumulatedPausedMs = 0L,
                pausedAtTimestampMs = null,
                durationSecondsFallback = null,
                durationMinutesFallback = 20,
                nowMs = 999_999_999L,
            ),
        )
    }
}
