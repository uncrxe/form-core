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

    private fun rgbToHsv(r: Int, g: Int, b: Int): Triple<Float, Float, Float> {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = maxOf(rf, gf, bf)
        val minC = minOf(rf, gf, bf)
        val delta = maxC - minC
        val hue = when {
            delta == 0f -> 0f
            maxC == rf -> 60f * (((gf - bf) / delta) % 6f)
            maxC == gf -> 60f * (((bf - rf) / delta) + 2f)
            else -> 60f * (((rf - gf) / delta) + 4f)
        }.let { if (it < 0f) it + 360f else it }
        val sat = if (maxC == 0f) 0f else delta / maxC
        return Triple(hue, sat, maxC)
    }

    private fun isWarmHue(hue: Float): Boolean =
        hue <= 75f || hue >= 340f

    @Test
    fun `recovery color transitions monotonically inside mint palette without red orange or yellow`() {
        val fatiguedColor = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = MuscleRecoveryStage.FATIGUED,
            progress = 0f,
            loadPercent = 80,
        )
        val midColor = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = MuscleRecoveryStage.RECOVERING,
            progress = 0.5f,
            loadPercent = 80,
        )
        val recoveredColor = MuscleRecoveryCalculator.getRecoveryColorRgba(
            stage = MuscleRecoveryStage.RECOVERED,
            progress = 1f,
            loadPercent = 80,
        )
        assertNotNull(fatiguedColor)
        assertNotNull(midColor)
        assertNotNull(recoveredColor)

        val f = fatiguedColor!!
        val m = midColor!!
        val r = recoveredColor!!

        // Every stop stays bright FORM Core mint (#10B981 -> #00FFA3) without warm or swampy tones
        listOf(f, m, r).forEach { c ->
            assertTrue("Expected mint-dominant green channel in $c", c.g > c.b && c.b >= c.r)
            val (h, s, v) = rgbToHsv(c.r, c.g, c.b)
            assertTrue("Hue $h must not be red/orange/yellow", !isWarmHue(h))
            assertTrue("Hue $h should stay in FORM Core mint band [155, 165]", h in 155f..165f)
            assertTrue("Saturation $s must be vivid", s > 0.88f)
            assertTrue("Brightness $v must not look dark/swampy", v > 0.70f)
        }

        val (fh, fs, fv) = rgbToHsv(f.r, f.g, f.b)
        val (_, ms, mv) = rgbToHsv(m.r, m.g, m.b)
        val (_, rs, rv) = rgbToHsv(r.r, r.g, r.b)
        assertTrue("Expected Hue in mint band: $fh", fh in 155f..165f)
        assertTrue("Saturation must increase: $fs < $ms < $rs", fs < ms && ms < rs)
        assertTrue("Brightness must increase: $fv < $mv < $rv", fv < mv && mv < rv)

        // Sweep 101 steps to ensure smooth monotonic saturation/brightness and zero warm hues
        var prevS = -1f
        var prevV = -1f
        for (i in 0..100) {
            val p = i / 100f
            val stage = when {
                p < 0.5f -> MuscleRecoveryStage.FATIGUED
                p < 1f -> MuscleRecoveryStage.RECOVERING
                else -> MuscleRecoveryStage.RECOVERED
            }
            val c = MuscleRecoveryCalculator.getRecoveryColorRgba(stage, p, loadPercent = 60)!!
            val (h, s, v) = rgbToHsv(c.r, c.g, c.b)
            assertTrue("Warm hue $h at p=$p", !isWarmHue(h))
            assertTrue("Hue $h out of mint range at p=$p", h in 145f..175f)
            if (i > 0) {
                assertTrue("Saturation regressed at p=$p ($s < $prevS)", s >= prevS - 0.001f)
                assertTrue("Brightness regressed at p=$p ($v < $prevV)", v >= prevV - 0.001f)
            }
            prevS = s
            prevV = v
        }
    }

    @Test
    fun `recovery color handles unknown non-finite and boundary progress values safely`() {
        assertNull(MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.UNTRAINED, 0.5f))
        assertNull(MuscleRecoveryCalculator.getRecoveryColorPackedArgb(MuscleRecoveryStage.UNTRAINED, 1f))
        assertNull(MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.FATIGUED, Float.NaN))
        assertNull(MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.RECOVERING, Float.POSITIVE_INFINITY))
        assertNull(MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.RECOVERING, Float.NEGATIVE_INFINITY))

        val atZero = MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.FATIGUED, 0f)
        val belowZero = MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.FATIGUED, -0.5f)
        assertEquals(atZero, belowZero)

        val atOne = MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.RECOVERED, 1f)
        val aboveOne = MuscleRecoveryCalculator.getRecoveryColorRgba(MuscleRecoveryStage.RECOVERING, 1.5f)
        assertEquals(atOne?.r, aboveOne?.r)
        assertEquals(atOne?.g, aboveOne?.g)
        assertEquals(atOne?.b, aboveOne?.b)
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
