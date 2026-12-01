package com.formcore.core.domain

import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SafetyGuardTest {

    @Test
    fun `minor user under 18 triggers conservative mode and blocks failure sets`() {
        val eval = SafetyGuard.evaluateSafetyGuard(
            SafetyCheckInput(
                age = 16,
                targetMuscle = "chest",
                proposedWeightKg = 42.0,
                previousBestWeightKg = 40.0,
            ),
        )
        assertTrue(eval.conservativeMode)
        assertFalse(eval.allowFailureSets)
        assertTrue(eval.allowWeightIncrease)
        assertTrue(eval.advisories.any { it.contains("консервативный режим", ignoreCase = true) })
    }

    @Test
    fun `weight jump above 35 percent requires confirmation and blocks auto progression`() {
        val eval = SafetyGuard.evaluateSafetyGuard(
            SafetyCheckInput(
                age = 26,
                targetMuscle = "chest",
                proposedWeightKg = 100.0,
                previousBestWeightKg = 60.0,
            ),
        )
        assertFalse(eval.allowWeightIncrease)
        assertTrue(eval.requiresUserConfirmation)
        assertTrue(eval.vetoReasons.isNotEmpty())
    }

    @Test
    fun `break exceeding 14 days blocks automatic weight increase`() {
        val eval = SafetyGuard.evaluateSafetyGuard(
            SafetyCheckInput(
                age = 25,
                targetMuscle = "quads",
                daysSinceLastSession = 20,
                proposedWeightKg = 62.5,
                previousBestWeightKg = 60.0,
            ),
        )
        assertFalse(eval.allowWeightIncrease)
        assertTrue(eval.vetoReasons.any { it.contains("Перерыв") })
    }

    @Test
    fun `health restrictions block risky exercises but respect no_jump and incline exceptions`() {
        val blockedJump = SafetyGuard.evaluateExerciseSafety(
            exercise = ExerciseSafetyCandidate(
                exerciseId = "burpees_classic",
                name = "Бёрпи с выпрыгиванием",
                targetMuscle = "quads",
                isBodyweight = true,
            ),
            context = SafetyUserContext(
                healthRestrictions = listOf(HealthRestrictionPresets.AVOID_SHARP_JUMPS),
            ),
        )
        assertFalse(blockedJump.allowed)
        assertTrue(blockedJump.blockedByHealthRestriction)

        val allowedNoJump = SafetyGuard.evaluateExerciseSafety(
            exercise = ExerciseSafetyCandidate(
                exerciseId = "burpees_no_jump",
                name = "Бёрпи без прыжка",
                targetMuscle = "quads",
                isBodyweight = true,
            ),
            context = SafetyUserContext(
                healthRestrictions = listOf(HealthRestrictionPresets.AVOID_SHARP_JUMPS),
            ),
        )
        assertTrue(allowedNoJump.allowed)

        val allowedInclineBarbell = SafetyGuard.evaluateExerciseSafety(
            exercise = ExerciseSafetyCandidate(
                exerciseId = "incline_barbell_press",
                name = "Жим штанги на наклонной скамье",
                targetMuscle = "chest",
                requiredEquipment = "barbell",
            ),
            context = SafetyUserContext(
                healthRestrictions = listOf(HealthRestrictionPresets.NO_AXIAL_SPINE_LOAD),
            ),
        )
        assertTrue(allowedInclineBarbell.allowed)
    }

    @Test
    fun `excluded exercises are vetoed unconditionally`() {
        val decision = SafetyGuard.evaluateExerciseSafety(
            exercise = ExerciseSafetyCandidate(
                exerciseId = "barbell_back_squats",
                name = "Приседания со штангой",
                targetMuscle = "quads",
            ),
            context = SafetyUserContext(
                excludedExercises = listOf("Приседания со штангой"),
            ),
        )
        assertFalse(decision.allowed)
        assertTrue(decision.blockedByExclusion)
    }

    @Test
    fun `stale pain checkin older than 2 days marks wellbeing as STALE for confirmation`() {
        val now = LocalDate.of(2026, 6, 15)
        val oldDate = DateUtils.formatLocalIsoDate(now.minusDays(5))
        val snapshot = SafetyStorageSnapshot(
            profile = UserProfile(name = "Test", age = 28, weightKg = 78.0),
            checkins = listOf(
                WellbeingCheckin(
                    id = "chk_old",
                    date = oldDate,
                    painByMuscle = mapOf(MuscleGroup.SHOULDERS to 5),
                    createdAt = 1_000L,
                ),
            ),
        )
        val ctx = SafetyGuard.buildSafetyContextFromData(snapshot, now)
        assertEquals(WellbeingFreshnessStatus.STALE, ctx.wellbeingFreshnessStatus)
        assertTrue(ctx.requiresWellbeingUpdate)
        assertEquals(1, ctx.stalePainAreas.size)
        assertEquals("shoulders", ctx.stalePainAreas.first().zoneKey)
    }

    @Test
    fun `weight check populates comparisonBaseWeightKg from currentSetWeightKg when history baseline is zero`() {
        val result = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
            exercise = ExerciseSafetyCandidate(
                exerciseId = "bench_press",
                name = "Жим штанги лёжа",
                targetMuscle = "chest",
                targetWeight = 60.0,
            ),
            proposedWeightKg = 60.0,
            currentSetWeightKg = 20.0,
            data = SafetyStorageSnapshot(
                profile = UserProfile(name = "Test", age = 26, weightKg = 75.0),
            ),
        )
        assertEquals(0.0, result.baselineBestWeightKg, 0.01)
        assertEquals(20.0, result.comparisonBaseWeightKg, 0.01)
        assertFalse(result.allowed)
        assertTrue(result.requiresUserConfirmation)
        assertTrue(result.canOverrideWithConfirmation)
    }
}
