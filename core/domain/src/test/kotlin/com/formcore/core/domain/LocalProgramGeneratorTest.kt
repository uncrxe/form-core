package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.MuscleGroup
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

    @Test
    fun `beginner 2 and 3 day programs use full-body split without duplicate exercises per day and scale with duration`() {
        val fullEq = EquipmentCategory.entries.map { it.rawKey }
        val legGroups = setOf(
            MuscleGroup.QUADS,
            MuscleGroup.QUADS_RECTUS,
            MuscleGroup.QUADS_LATERALIS,
            MuscleGroup.QUADS_MEDIALIS,
            MuscleGroup.HAMSTRINGS,
            MuscleGroup.GLUTES,
            MuscleGroup.CALVES,
        )
        val upperGroups = setOf(
            MuscleGroup.CHEST,
            MuscleGroup.CHEST_UPPER,
            MuscleGroup.CHEST_MID,
            MuscleGroup.CHEST_LOWER,
            MuscleGroup.LATS,
            MuscleGroup.SHOULDERS,
            MuscleGroup.FRONT_DELTS,
            MuscleGroup.SIDE_DELTS,
            MuscleGroup.REAR_DELTS,
        )

        val prog2Short = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Развитие мышц",
                daysPerWeek = 2,
                duration = 45,
                experience = "Новичок",
                location = "В зале",
            ),
            availableEquipmentIds = fullEq,
        )
        assertEquals(listOf("Фулбади А", "Фулбади Б"), prog2Short.workouts.map { it.dayName })
        prog2Short.workouts.forEach { day ->
            val muscles = day.exercises.map { it.targetMuscle }.toSet()
            assertTrue("Expected legs in ${day.dayName}", muscles.any { it in legGroups })
            assertTrue("Expected upper body in ${day.dayName}", muscles.any { it in upperGroups })
            assertEquals(day.exercises.size, day.exercises.mapNotNull { it.exerciseId }.distinct().size)
            assertEquals(day.exercises.size, day.exercises.map { it.name.trim().lowercase() }.distinct().size)
        }

        val prog3Long = LocalProgramGenerator.generateLocalTemplateProgram(
            params = GeneratorParams(
                goal = "Общая физическая подготовка",
                daysPerWeek = 3,
                duration = 75,
                experience = "Начинающий",
                location = "В зале",
            ),
            availableEquipmentIds = fullEq,
        )
        assertEquals(listOf("Фулбади А", "Фулбади Б", "Фулбади В"), prog3Long.workouts.map { it.dayName })
        prog3Long.workouts.forEach { day ->
            val muscles = day.exercises.map { it.targetMuscle }.toSet()
            assertTrue("Expected legs in ${day.dayName}", muscles.any { it in legGroups })
            assertTrue("Expected upper body in ${day.dayName}", muscles.any { it in upperGroups })
            assertEquals(day.exercises.size, day.exercises.mapNotNull { it.exerciseId }.distinct().size)
            assertEquals(day.exercises.size, day.exercises.map { it.name.trim().lowercase() }.distinct().size)
        }

        assertTrue(prog3Long.workouts.first().exercises.size > prog2Short.workouts.first().exercises.size)
    }

    @Test
    fun `intermediate and advanced 2 and 3 day programs keep Upper-Lower and Push-Pull-Legs splits`() {
        val fullEq = EquipmentCategory.entries.map { it.rawKey }

        for (experience in listOf("Средний", "Продвинутый")) {
            val prog2 = LocalProgramGenerator.generateLocalTemplateProgram(
                params = GeneratorParams(
                    goal = "Развитие мышц",
                    daysPerWeek = 2,
                    duration = 60,
                    experience = experience,
                    location = "В зале",
                ),
                availableEquipmentIds = fullEq,
            )
            assertEquals(2, prog2.workouts.size)
            assertTrue(prog2.workouts[0].dayName.contains("Верх тела"))
            assertTrue(prog2.workouts[1].dayName.contains("Низ тела"))

            val prog3 = LocalProgramGenerator.generateLocalTemplateProgram(
                params = GeneratorParams(
                    goal = "Развитие мышц",
                    daysPerWeek = 3,
                    duration = 60,
                    experience = experience,
                    location = "В зале",
                ),
                availableEquipmentIds = fullEq,
            )
            assertEquals(3, prog3.workouts.size)
            assertTrue(prog3.workouts[0].dayName.contains("Push"))
            assertTrue(prog3.workouts[1].dayName.contains("Pull"))
            assertTrue(prog3.workouts[2].dayName.contains("Legs"))
        }
    }
}
