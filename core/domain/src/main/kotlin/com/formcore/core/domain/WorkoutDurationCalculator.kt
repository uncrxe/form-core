package com.formcore.core.domain

import kotlin.math.roundToInt

data class NormalizedWorkoutTiming(
    val startTimestampMs: Long,
    val accumulatedPausedMs: Long,
    val pausedAtTimestampMs: Long?,
)

data class FinalizedWorkoutTiming(
    val startTimestampMs: Long,
    val endTimestampMs: Long,
    val accumulatedPausedMs: Long,
    val pausedAtTimestampMs: Long? = null,
    val durationSeconds: Int,
    val durationMinutes: Int,
)

object WorkoutDurationCalculator {
    private const val MAX_WORKOUT_DURATION_MS = 24L * 3600L * 1000L

    fun formatActiveDurationRu(totalMinutes: Int): String {
        val safeMinutes = totalMinutes.coerceAtLeast(0)
        return if (safeMinutes >= 60) {
            "${safeMinutes / 60}ч ${safeMinutes % 60}м"
        } else {
            "$safeMinutes мин"
        }
    }

    fun formatDurationCompactRu(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        if (safe >= 3600) {
            val hours = safe / 3600
            val minutes = (safe % 3600) / 60
            return if (minutes > 0) "$hours ч $minutes мин" else "$hours ч"
        }
        if (safe >= 60) {
            return "${safe / 60} мин"
        }
        return "$safe сек"
    }

    fun formatStopwatch(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return if (hours > 0) {
            "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
        } else {
            "$minutes:${seconds.toString().padStart(2, '0')}"
        }
    }

    fun formatDurationHMS(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val hours = safe / 3600
        val minutes = (safe % 3600) / 60
        val seconds = safe % 60
        return "${hours.toString().padStart(2, '0')}:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    }

    fun calculateElapsedMillis(
        startTimestampMs: Long?,
        accumulatedPausedMs: Long = 0L,
        pausedAtTimestampMs: Long? = null,
        nowMs: Long,
    ): Long {
        if (startTimestampMs == null || startTimestampMs <= 0L) return 0L
        if (startTimestampMs > nowMs) return 0L
        val effectiveEnd = (pausedAtTimestampMs ?: nowMs).coerceAtLeast(startTimestampMs)
        val raw = (effectiveEnd - startTimestampMs - accumulatedPausedMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        return raw.coerceAtMost(MAX_WORKOUT_DURATION_MS)
    }

    fun calculateElapsedSeconds(
        startTimestampMs: Long?,
        accumulatedPausedMs: Long = 0L,
        pausedAtTimestampMs: Long? = null,
        durationSecondsFallback: Int? = null,
        durationMinutesFallback: Int? = null,
        nowMs: Long,
    ): Int {
        if (startTimestampMs != null && startTimestampMs > 0L) {
            return (calculateElapsedMillis(startTimestampMs, accumulatedPausedMs, pausedAtTimestampMs, nowMs) / 1000L)
                .toInt()
                .coerceAtLeast(0)
        }
        if (durationSecondsFallback != null && durationSecondsFallback >= 0) {
            return durationSecondsFallback.coerceAtMost((MAX_WORKOUT_DURATION_MS / 1000L).toInt())
        }
        if (durationMinutesFallback != null && durationMinutesFallback >= 0) {
            return (durationMinutesFallback * 60).coerceAtMost((MAX_WORKOUT_DURATION_MS / 1000L).toInt())
        }
        return 0
    }

    fun pauseWorkoutTiming(
        startTimestampMs: Long?,
        accumulatedPausedMs: Long?,
        pausedAtTimestampMs: Long?,
        durationMinutesFallback: Int? = null,
        nowMs: Long,
    ): NormalizedWorkoutTiming {
        val safeStart = startTimestampMs?.takeIf { it > 0L }
            ?: (nowMs - ((durationMinutesFallback ?: 0).coerceAtLeast(0) * 60_000L))
        val safeAccumulated = (accumulatedPausedMs ?: 0L).coerceAtLeast(0L)
        if (pausedAtTimestampMs != null && pausedAtTimestampMs >= 0L) {
            return NormalizedWorkoutTiming(
                startTimestampMs = safeStart,
                accumulatedPausedMs = safeAccumulated,
                pausedAtTimestampMs = pausedAtTimestampMs,
            )
        }
        return NormalizedWorkoutTiming(
            startTimestampMs = safeStart,
            accumulatedPausedMs = safeAccumulated,
            pausedAtTimestampMs = nowMs.coerceAtLeast(safeStart),
        )
    }

    fun resumeWorkoutTiming(
        startTimestampMs: Long?,
        accumulatedPausedMs: Long?,
        pausedAtTimestampMs: Long?,
        nowMs: Long,
    ): NormalizedWorkoutTiming {
        val safeStart = startTimestampMs?.takeIf { it > 0L } ?: nowMs
        val baseAccumulated = (accumulatedPausedMs ?: 0L).coerceAtLeast(0L)
        if (pausedAtTimestampMs == null || pausedAtTimestampMs < 0L) {
            return NormalizedWorkoutTiming(
                startTimestampMs = safeStart,
                accumulatedPausedMs = baseAccumulated,
                pausedAtTimestampMs = null,
            )
        }
        val pauseDeltaMs = (nowMs - pausedAtTimestampMs).coerceAtLeast(0L)
        return NormalizedWorkoutTiming(
            startTimestampMs = safeStart,
            accumulatedPausedMs = baseAccumulated + pauseDeltaMs,
            pausedAtTimestampMs = null,
        )
    }

    fun finalizeWorkoutTiming(
        startTimestampMs: Long?,
        accumulatedPausedMs: Long?,
        pausedAtTimestampMs: Long?,
        durationSecondsFallback: Int? = null,
        durationMinutesFallback: Int? = null,
        endTimestampMs: Long,
    ): FinalizedWorkoutTiming {
        val safeStart = startTimestampMs?.takeIf { it > 0L }?.coerceAtMost(endTimestampMs)
            ?: (endTimestampMs - when {
                durationSecondsFallback != null && durationSecondsFallback >= 0 -> durationSecondsFallback * 1000L
                durationMinutesFallback != null && durationMinutesFallback >= 0 -> durationMinutesFallback * 60_000L
                else -> 0L
            })

        var totalPaused = (accumulatedPausedMs ?: 0L).coerceAtLeast(0L)
        if (pausedAtTimestampMs != null && pausedAtTimestampMs >= 0L) {
            val activePauseStart = pausedAtTimestampMs.coerceAtLeast(safeStart)
            totalPaused += (endTimestampMs - activePauseStart).coerceAtLeast(0L)
        }

        val elapsedMs = (endTimestampMs - safeStart - totalPaused)
            .coerceAtLeast(0L)
            .coerceAtMost(MAX_WORKOUT_DURATION_MS)
        val durationSeconds = (elapsedMs / 1000L).toInt().coerceAtLeast(0)
        val durationMinutes = (durationSeconds / 60.0).roundToInt().coerceAtLeast(1)

        return FinalizedWorkoutTiming(
            startTimestampMs = safeStart,
            endTimestampMs = endTimestampMs,
            accumulatedPausedMs = totalPaused,
            pausedAtTimestampMs = null,
            durationSeconds = durationSeconds,
            durationMinutes = durationMinutes,
        )
    }
}
