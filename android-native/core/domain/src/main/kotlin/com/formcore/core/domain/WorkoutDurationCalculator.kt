package com.formcore.core.domain

object WorkoutDurationCalculator {
    fun formatActiveDurationRu(totalMinutes: Int): String {
        val safeMinutes = totalMinutes.coerceAtLeast(0)
        return if (safeMinutes >= 60) {
            "${safeMinutes / 60}ч ${safeMinutes % 60}м"
        } else {
            "$safeMinutes мин"
        }
    }

    fun calculateElapsedMillis(
        startTimestampMs: Long?,
        accumulatedPausedMs: Long = 0L,
        pausedAtTimestampMs: Long? = null,
        nowMs: Long,
    ): Long {
        if (startTimestampMs == null || startTimestampMs <= 0L) return 0L
        val effectiveEnd = pausedAtTimestampMs ?: nowMs
        return (effectiveEnd - startTimestampMs - accumulatedPausedMs.coerceAtLeast(0L)).coerceAtLeast(0L)
    }
}
