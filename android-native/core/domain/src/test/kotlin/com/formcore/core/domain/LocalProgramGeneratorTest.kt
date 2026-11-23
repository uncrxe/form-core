package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class LocalProgramGeneratorTest {

    @Test
    fun `generateLocalTemplateProgram throws cleanly when equipment set is empty`() {
        assertThrows(IllegalStateException::class.java) {
            LocalProgramGenerator.generateLocalTemplateProgram(
                params = GeneratorParams(
                    goal = "Развитие мышц",
                    daysPerWeek = 3,
                    duration = 60,
                    experience = "Средний",
                    location = "В зале",
                ),
                availableEquipmentIds = emptyList(),
            )
        }
    }

    @Test
    fun `home bodyweight and dumbbell generator avoids barbell and gym machines`() {
        val program = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Общая физическая подготовка",
                daysPerWeek = 2,
                duration = 55,
                experience = "Новичок",
                location = "Дома",
            ),
            availableEquipmentIds = listOf(
                EquipmentCategory.BODYWEIGHT.rawKey,
                EquipmentCategory.DUMBBELLS_ADJUSTABLE.rawKey,
            ),
            snapshot = StartingWeightSnapshot(
                profile = UserProfile(name = "HomeUser", age = 27, weightKg = 74.0),
            ),
            now = LocalDate.of(2026, 6, 15),
        )

        assertEquals(2, program.workouts.size)
        val allExercises = program.workouts.flatMap { it.exercises }
        assertTrue(allExercises.isNotEmpty())
        assertTrue(
            allExercises.none { ex ->
                ex.requiredEquipment == EquipmentCategory.BARBELL ||
                    ex.requiredEquipment == EquipmentCategory.GYM_MACHINES ||
                    ex.requiredEquipment == EquipmentCategory.CROSSOVER
            },
        )
    }

    @Test
    fun `generator respects SafetyGuard exclusions and health restrictions`() {
        val program = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Сила",
                daysPerWeek = 3,
                duration = 60,
                experience = "Средний",
                location = "В зале",
                excludedExercises = listOf("Жим штанги лёжа"),
                healthRestrictions = listOf(
                    HealthRestrictionPresets.NO_AXIAL_SPINE_LOAD,
                    HealthRestrictionPresets.AVOID_SHARP_JUMPS,
                ),
            ),
            availableEquipmentIds = EquipmentCategory.entries.map { it.rawKey },
            snapshot = StartingWeightSnapshot(
                profile = UserProfile(name = "GymUser", age = 32, weightKg = 82.0),
            ),
            now = LocalDate.of(2026, 6, 15),
        )

        assertEquals(3, program.workouts.size)
        val allNames = program.workouts.flatMap { it.exercises }.map { it.name.lowercase() }
        assertFalse(allNames.any { it.contains("жим штанги лёжа") || it.contains("жим штанги лежа") })
        assertFalse(allNames.any { it.contains("становая тяга") })
        assertFalse(allNames.any { it.contains("приседания со штангой") })
    }

    @Test
    fun `generator supports 4 and 5 day splits with catalog IDs`() {
        val fullEq = EquipmentCategory.entries.map { it.rawKey }
        val prog4 = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Развитие мышц",
                daysPerWeek = 4,
                duration = 60,
                experience = "Продвинутый",
                location = "В зале",
            ),
            availableEquipmentIds = fullEq,
        )
        assertEquals(4, prog4.workouts.size)
        assertTrue(prog4.workouts.all { d -> d.exercises.all { !it.exerciseId.isNullOrBlank() } })

        val prog5 = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Выносливость и рельеф",
                daysPerWeek = 5,
                duration = 60,
                experience = "Средний",
                location = "В зале",
            ),
            availableEquipmentIds = fullEq,
        )
        assertEquals(5, prog5.workouts.size)
    }
}
