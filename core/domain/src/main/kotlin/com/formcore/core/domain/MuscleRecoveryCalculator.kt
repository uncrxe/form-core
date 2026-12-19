package com.formcore.core.domain

import com.formcore.core.model.MuscleRecoveryStage
import com.formcore.core.model.MuscleRecoveryStatus
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class MuscleRecoveryState(
    val stage: MuscleRecoveryStage,
    val progress: Float,
    val lastLoadTimestampMs: Long?,
    val recoveryDurationMs: Long,
    val elapsedMs: Long,
    val remainingMs: Long,
)

object MuscleRecoveryCalculator {

    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MILLIS_PER_HOUR = 3_600_000L
    private const val MILLIS_PER_DAY = 86_400_000L

    data class RecoveryColorStop(
        val at: Float,
        val r: Int,
        val g: Int,
        val b: Int,
    )

    // Single source of truth for FORM Core mint recovery scale:
    // 0.00 Deep Muted Mint (#316E56) -> 0.25 Muted Mint (#268260) -> 0.50 Mid Mint (#1A9F6F)
    // -> 0.75 Emerald Primary (#10B981, matches FormColorPalette.mintPrimary)
    // -> 1.00 Hyper Mint (#00FFA3, matches FormThemeAccent.MINT / ready peak)
    // Hue stays within 155.8°..160.4° with strictly increasing brightness and saturation.
    val RECOVERY_COLOR_STOPS: List<RecoveryColorStop> = listOf(
        RecoveryColorStop(0.00f, 49, 110, 86),
        RecoveryColorStop(0.25f, 38, 130, 96),
        RecoveryColorStop(0.50f, 26, 159, 111),
        RecoveryColorStop(0.75f, 16, 185, 129),
        RecoveryColorStop(1.00f, 0, 255, 163),
    )

    fun calculateProgress(
        lastLoadTimestampMs: Long?,
        currentTimeMs: Long,
        recoveryDurationMs: Long,
    ): MuscleRecoveryState {
        if (lastLoadTimestampMs == null || lastLoadTimestampMs <= 0L) {
            return MuscleRecoveryState(
                stage = MuscleRecoveryStage.UNTRAINED,
                progress = 1f,
                lastLoadTimestampMs = null,
                recoveryDurationMs = max(0L, recoveryDurationMs),
                elapsedMs = 0L,
                remainingMs = 0L,
            )
        }

        if (recoveryDurationMs <= 0L) {
            val safeElapsed = max(0L, currentTimeMs - lastLoadTimestampMs)
            return MuscleRecoveryState(
                stage = MuscleRecoveryStage.RECOVERED,
                progress = 1f,
                lastLoadTimestampMs = lastLoadTimestampMs,
                recoveryDurationMs = 0L,
                elapsedMs = safeElapsed,
                remainingMs = 0L,
            )
        }

        // Clamp negative elapsed time (future load timestamp / device clock jump backwards) to 0
        val elapsedMs = max(0L, currentTimeMs - lastLoadTimestampMs)
        if (elapsedMs >= recoveryDurationMs) {
            return MuscleRecoveryState(
                stage = MuscleRecoveryStage.RECOVERED,
                progress = 1f,
                lastLoadTimestampMs = lastLoadTimestampMs,
                recoveryDurationMs = recoveryDurationMs,
                elapsedMs = elapsedMs,
                remainingMs = 0L,
            )
        }

        val progress = (elapsedMs.toDouble() / recoveryDurationMs.toDouble())
            .toFloat()
            .coerceIn(0f, 0.9999f)
        val remainingMs = recoveryDurationMs - elapsedMs
        val stage = if (progress < 0.5f) {
            MuscleRecoveryStage.FATIGUED
        } else {
            MuscleRecoveryStage.RECOVERING
        }

        return MuscleRecoveryState(
            stage = stage,
            progress = progress,
            lastLoadTimestampMs = lastLoadTimestampMs,
            recoveryDurationMs = recoveryDurationMs,
            elapsedMs = elapsedMs,
            remainingMs = remainingMs,
        )
    }

    fun toLegacyStatus(stage: MuscleRecoveryStage): MuscleRecoveryStatus = when (stage) {
        MuscleRecoveryStage.FATIGUED -> MuscleRecoveryStatus.FATIGUED
        MuscleRecoveryStage.RECOVERING -> MuscleRecoveryStatus.RECOVERING
        MuscleRecoveryStage.RECOVERED, MuscleRecoveryStage.UNTRAINED -> MuscleRecoveryStatus.RECOVERED
    }

    fun formatRemainingTimeRu(state: MuscleRecoveryState): String? {
        if (state.stage == MuscleRecoveryStage.UNTRAINED) return null
        if (state.stage == MuscleRecoveryStage.RECOVERED || state.remainingMs <= 0L) {
            return "Восстановлена"
        }

        val remainingMinutes = ceil(state.remainingMs.toDouble() / MILLIS_PER_MINUTE.toDouble())
            .toLong()
            .coerceAtLeast(1L)

        return when {
            remainingMinutes < 60L -> "~$remainingMinutes мин."
            remainingMinutes < 24L * 60L -> {
                val hours = remainingMinutes / 60L
                val mins = remainingMinutes % 60L
                if (mins == 0L) "~$hours ч." else "~$hours ч. $mins мин."
            }
            else -> {
                val days = ceil(state.remainingMs.toDouble() / MILLIS_PER_DAY.toDouble()).toInt()
                "~$days дн."
            }
        }
    }

    fun remainingDaysCeil(state: MuscleRecoveryState): Int? {
        if (state.stage == MuscleRecoveryStage.UNTRAINED) return null
        if (state.stage == MuscleRecoveryStage.RECOVERED || state.remainingMs <= 0L) return 0
        val remainingHours = state.remainingMs.toDouble() / MILLIS_PER_HOUR.toDouble()
        return if (remainingHours < 24.0) 1 else ceil(remainingHours / 24.0).toInt()
    }

    fun getRecoveryColorRgba(
        stage: MuscleRecoveryStage,
        progress: Float,
        loadPercent: Int = 60,
    ): MuscleTintRgba? {
        if (stage == MuscleRecoveryStage.UNTRAINED) return null
        if (stage != MuscleRecoveryStage.RECOVERED && !progress.isFinite()) return null

        val p = when (stage) {
            MuscleRecoveryStage.RECOVERED -> 1f
            MuscleRecoveryStage.FATIGUED, MuscleRecoveryStage.RECOVERING -> progress.coerceIn(0f, 1f)
            MuscleRecoveryStage.UNTRAINED -> return null
        }

        var lower = RECOVERY_COLOR_STOPS.first()
        var upper = RECOVERY_COLOR_STOPS.last()
        for (i in 0 until RECOVERY_COLOR_STOPS.lastIndex) {
            val a = RECOVERY_COLOR_STOPS[i]
            val b = RECOVERY_COLOR_STOPS[i + 1]
            if (p <= b.at) {
                lower = a
                upper = b
                break
            }
        }

        val span = (upper.at - lower.at).coerceAtLeast(0.0001f)
        val localT = ((p - lower.at) / span).coerceIn(0f, 1f)
        val r = (lower.r + (upper.r - lower.r) * localT).roundToInt().coerceIn(0, 255)
        val g = (lower.g + (upper.g - lower.g) * localT).roundToInt().coerceIn(0, 255)
        val b = (lower.b + (upper.b - lower.b) * localT).roundToInt().coerceIn(0, 255)

        // Keep alpha consistent across all active recovery stages so dark muted mint reads
        // clearly on top of neutral gray atlas silhouettes and bright mint never washes out.
        val intensityBoost = when {
            loadPercent > 120 -> 0.05f
            loadPercent in 1..25 -> -0.05f
            else -> 0f
        }
        val alpha = (0.80f + intensityBoost).coerceIn(0.75f, 0.85f)

        return MuscleTintRgba(r = r, g = g, b = b, alpha = alpha)
    }

    fun getRecoveryColorPackedArgb(
        stage: MuscleRecoveryStage,
        progress: Float,
        loadPercent: Int = 60,
    ): Int? {
        val tint = getRecoveryColorRgba(stage = stage, progress = progress, loadPercent = loadPercent)
            ?: return null
        val alphaInt = (tint.alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaInt <= 0) return null
        return (alphaInt shl 24) or
            ((tint.r and 0xFF) shl 16) or
            ((tint.g and 0xFF) shl 8) or
            (tint.b and 0xFF)
    }

    /**
     * Computes optimal delay until the next visible recovery change (color step, minute countdown tick,
     * or completion transition). Returns null when no muscle is actively recovering.
     */
    fun computeNextTickDelayMs(
        recoveryStates: Collection<MuscleRecoveryState>,
        minDelayMs: Long = 1_000L,
        maxDelayMs: Long = 60_000L,
    ): Long? {
        var bestDelay: Long? = null
        for (state in recoveryStates) {
            if (state.stage != MuscleRecoveryStage.FATIGUED &&
                state.stage != MuscleRecoveryStage.RECOVERING
            ) {
                continue
            }
            if (state.remainingMs <= 0L) continue

            val modMinute = state.remainingMs % MILLIS_PER_MINUTE
            val nextMinuteBoundary = if (modMinute == 0L) MILLIS_PER_MINUTE else modMinute
            val colorStep = if (state.recoveryDurationMs > 0L) {
                max(minDelayMs, state.recoveryDurationMs / 100L)
            } else {
                maxDelayMs
            }
            val candidate = minOf(nextMinuteBoundary, colorStep, state.remainingMs)
            bestDelay = if (bestDelay == null) candidate else minOf(bestDelay, candidate)
        }
        return bestDelay?.coerceIn(minDelayMs, maxDelayMs)
    }
}
