package com.formcore.core.domain

import com.formcore.core.model.MuscleRecoveryStage
import com.formcore.core.model.MuscleRecoveryStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class MuscleRecoveryCalculatorTest {

    private val hourMs = 3_600_000L
    private val minMs = 60_000L

    @Test
    fun `untrained muscle has progress 1 and null tint`() {
        val state = MuscleRecoveryCalculator.calculateProgress(
            lastLoadTimestampMs = null,
            currentTimeMs = 1_700_000_000_000L,
            recoveryDurationMs = 48L * hourMs,
        )
        assertEquals(MuscleRecoveryStage.UNTRAINED, state.stage)
        assertEquals(1f, state.progress, 0.0001f)
        assertEquals(0L, state.remainingMs)
        assertNull(MuscleRecoveryCalculator.formatRemainingTimeRu(state))
        assertNull(
            MuscleRecoveryCalculator.getRecoveryColorRgba(
                stage = state.stage,
                progress = state.progress,
            ),
        )
    }

    @Test
    fun `zero or negative recovery duration resolves immediately to recovered`() {
        val nowMs = 1_700_000_000_000L
        val state = MuscleRecoveryCalculator.calculateProgress(
            lastLoadTimestampMs = nowMs - 10_000L,
            currentTimeMs = nowMs,
            recoveryDurationMs = 0L,
        )
        assertEquals(MuscleRecoveryStage.RECOVERED, state.stage)
        assertEquals(1f, state.progress, 0.0001f)
        assertEquals(0L, state.remainingMs)
        assertEquals("Восстановлена", MuscleRecoveryCalculator.formatRemainingTimeRu(state))
    }

    @Test
    fun `progress transitions across start midpoint boundary and completion`() {
        val loadMs = 1_700_000_000_000L
        val durationMs = 48L * hourMs

        val start = MuscleRecoveryCalculator.calculateProgress(loadMs, loadMs, durationMs)
        assertEquals(MuscleRecoveryStage.FATIGUED, start.stage)
        assertEquals(0f, start.progress, 0.0001f)
        assertEquals(durationMs, start.remainingMs)
        assertEquals(MuscleRecoveryStatus.FATIGUED, MuscleRecoveryCalculator.toLegacyStatus(start.stage))

        val mid = MuscleRecoveryCalculator.calculateProgress(loadMs, loadMs + 24L * hourMs, durationMs)
        assertEquals(MuscleRecoveryStage.RECOVERING, mid.stage)
        assertEquals(0.5f, mid.progress, 0.0001f)
        assertEquals(24L * hourMs, mid.remainingMs)
        assertEquals(MuscleRecoveryStatus.RECOVERING, MuscleRecoveryCalculator.toLegacyStatus(mid.stage))

        val exactEnd = MuscleRecoveryCalculator.calculateProgress(loadMs, loadMs + durationMs, durationMs)
        assertEquals(MuscleRecoveryStage.RECOVERED, exactEnd.stage)
        assertEquals(1f, exactEnd.progress, 0.0001f)
        assertEquals(0L, exactEnd.remainingMs)
        assertEquals("Восстановлена", MuscleRecoveryCalculator.formatRemainingTimeRu(exactEnd))

        val longAfter = MuscleRecoveryCalculator.calculateProgress(loadMs, loadMs + 100L * hourMs, durationMs)
        assertEquals(MuscleRecoveryStage.RECOVERED, longAfter.stage)
        assertEquals(1f, longAfter.progress, 0.0001f)
    }

    @Test
    fun `future load timestamp or backwards clock jump clamps safely to 0 progress`() {
        val currentMs = 1_700_000_000_000L
        val futureLoadMs = currentMs + 2L * hourMs
        val durationMs = 24L * hourMs

        val state = MuscleRecoveryCalculator.calculateProgress(futureLoadMs, currentMs, durationMs)
        assertEquals(MuscleRecoveryStage.FATIGUED, state.stage)
        assertEquals(0f, state.progress, 0.0001f)
        assertEquals(0L, state.elapsedMs)
        assertEquals(durationMs, state.remainingMs)
    }

    @Test
    fun `recovery color transitions smoothly from warm coral to amber to mint`() {
        val fatiguedColor = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = MuscleRecoveryStage.FATIGUED,
            progress = 0f,
            loadPercent = 80,
        )
        assertNotNull(fatiguedColor)
        assertTrue(fatiguedColor!!.r > fatiguedColor.g)
        assertTrue(fatiguedColor.r > fatiguedColor.b)

        val recoveringColor = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = MuscleRecoveryStage.RECOVERING,
            progress = 0.5f,
            loadPercent = 80,
        )
        assertNotNull(recoveringColor)
        assertTrue(recoveringColor!!.r > recoveringColor.b)
        assertTrue(recoveringColor.g > recoveringColor.b)

        val recoveredColor = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = MuscleRecoveryStage.RECOVERED,
            progress = 1f,
            loadPercent = 80,
        )
        assertNotNull(recoveredColor)
        assertTrue(recoveredColor!!.g > recoveredColor.r)
        assertTrue(recoveredColor.g > recoveredColor.b)
    }

    @Test
    fun `dst spring forward uses true elapsed utc duration cleanly`() {
        val nyZone = ZoneId.of("America/New_York")
        // 2026-03-08 01:00 EST -> DST jumps 02:00->03:00, so 05:00 EDT is 3 real hours later
        val loadZdt = ZonedDateTime.of(2026, 3, 8, 1, 0, 0, 0, nyZone)
        val checkZdt = ZonedDateTime.of(2026, 3, 8, 5, 0, 0, 0, nyZone)

        val state = MuscleRecoveryCalculator.calculateProgress(
            lastLoadTimestampMs = loadZdt.toInstant().toEpochMilli(),
            currentTimeMs = checkZdt.toInstant().toEpochMilli(),
            recoveryDurationMs = 24L * hourMs,
        )
        assertEquals(3L * hourMs, state.elapsedMs)
        assertEquals(21L * hourMs, state.remainingMs)
        assertEquals("~21 ч.", MuscleRecoveryCalculator.formatRemainingTimeRu(state))
    }

    @Test
    fun `remaining formatting handles minutes hours and days accurately`() {
        val loadMs = 1_700_000_000_000L
        val durationMs = 48L * hourMs

        val thirtyFiveMinLeft = MuscleRecoveryCalculator.calculateProgress(
            lastLoadTimestampMs = loadMs,
            currentTimeMs = loadMs + durationMs - 35L * minMs,
            recoveryDurationMs = durationMs,
        )
        assertEquals("~35 мин.", MuscleRecoveryCalculator.formatRemainingTimeRu(thirtyFiveMinLeft))

        val threeHoursTenMinLeft = MuscleRecoveryCalculator.calculateProgress(
            lastLoadTimestampMs = loadMs,
            currentTimeMs = loadMs + durationMs - (3L * hourMs + 10L * minMs),
            recoveryDurationMs = durationMs,
        )
        assertEquals("~3 ч. 10 мин.", MuscleRecoveryCalculator.formatRemainingTimeRu(threeHoursTenMinLeft))

        val twoDaysLeft = MuscleRecoveryCalculator.calculateProgress(
            lastLoadTimestampMs = loadMs,
            currentTimeMs = loadMs + 2L * hourMs,
            recoveryDurationMs = durationMs,
        )
        assertEquals("~2 дн.", MuscleRecoveryCalculator.formatRemainingTimeRu(twoDaysLeft))
    }

    @Test
    fun `computeNextTickDelayMs returns null when idle and snaps to minute or completion`() {
        val loadMs = 1_700_000_000_000L
        val recoveredOnly = listOf(
            MuscleRecoveryCalculator.calculateProgress(loadMs, loadMs + 50L * hourMs, 48L * hourMs),
            MuscleRecoveryCalculator.calculateProgress(null, loadMs, 48L * hourMs),
        )
        assertNull(MuscleRecoveryCalculator.computeNextTickDelayMs(recoveredOnly))

        val almostDone = listOf(
            MuscleRecoveryCalculator.calculateProgress(loadMs, loadMs + 48L * hourMs - 12_000L, 48L * hourMs),
        )
        assertEquals(12_000L, MuscleRecoveryCalculator.computeNextTickDelayMs(almostDone))
    }
}
