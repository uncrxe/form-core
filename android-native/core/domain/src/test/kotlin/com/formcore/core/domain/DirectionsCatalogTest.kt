package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectionsCatalogTest {

    @Test
    fun `directions catalog exposes 8 strength and 7 mobility programs with unique IDs`() {
        assertEquals(8, DirectionsCatalog.STRENGTH_PROGRAMS.size)
        assertEquals(7, DirectionsCatalog.MOBILITY_PROGRAMS.size)
        assertEquals(15, DirectionsCatalog.ALL_DIRECTION_PROGRAMS.size)

        val ids = DirectionsCatalog.ALL_DIRECTION_PROGRAMS.map { it.id }.toSet()
        assertEquals(15, ids.size)
    }

    @Test
    fun `programsForDirection routes cleanly and every program has non-empty days and exercises`() {
        val strength = DirectionsCatalog.programsForDirection(ActiveDirection.PROGRAMS)
        val mobility = DirectionsCatalog.programsForDirection(ActiveDirection.MOBILITY)

        assertEquals(8, strength.size)
        assertEquals(7, mobility.size)
        assertTrue(strength.all { it.direction == ActiveDirection.PROGRAMS })
        assertTrue(mobility.all { it.direction == ActiveDirection.MOBILITY })

        DirectionsCatalog.ALL_DIRECTION_PROGRAMS.forEach { prog ->
            assertTrue("Program ${prog.id} must have at least 1 day", prog.workouts.isNotEmpty())
            prog.workouts.forEach { day ->
                assertTrue(
                    "Day ${day.id} of program ${prog.id} must have exercises",
                    day.exercises.isNotEmpty(),
                )
            }
        }
    }
}
