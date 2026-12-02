package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UnifiedExerciseCatalogTest {

    @Test
    fun `comprehensive catalog contains 181 built-in exercises with unique IDs`() {
        val full = UnifiedExerciseCatalog.COMPREHENSIVE_FULL_CATALOG
        assertEquals(181, full.size)
        val distinctIds = full.map { it.id }.toSet()
        assertEquals(full.size, distinctIds.size)
    }

    @Test
    fun `unified builtin catalog deduplicates legacy items without duplicate IDs or names`() {
        val unified = UnifiedExerciseCatalog.UNIFIED_BUILTIN_CATALOG
        assertTrue(unified.size >= 181)
        val distinctIds = unified.map { it.id }.toSet()
        assertEquals(unified.size, distinctIds.size)
        // Ensure canonical pushups entry resolves cleanly
        val pushups = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(exerciseId = "pushups_classic")
        assertEquals(ExerciseLookupStatus.EXACT_ID, pushups.status)
        assertNotNull(pushups.entry)
    }

    @Test
    fun `resolveExerciseInUnifiedCatalog prioritizes custom exercises when matching by ID or name`() {
        val custom = ExerciseLibraryItem(
            id = "custom_bench_special",
            name = "Специальный жим",
            categoryKey = ExerciseCategoryKey.CHEST,
            categoryNameRu = "Грудь",
            primaryMuscle = MuscleGroup.CHEST,
            isBodyweight = false,
            requiredEquipment = EquipmentCategory.DUMBBELLS_ADJUSTABLE,
        )

        val byId = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseId = "custom_bench_special",
            customExercises = listOf(custom),
        )
        assertEquals(ExerciseLookupStatus.EXACT_ID, byId.status)
        assertTrue(byId.entry?.isCustom == true)

        val byName = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseName = "специальный жим",
            customExercises = listOf(custom),
        )
        assertEquals(ExerciseLookupStatus.UNIQUE_NAME, byName.status)
        assertEquals("custom_bench_special", byName.entry?.id)
    }

    @Test
    fun `isBodyweightOnlyExercise distinguishes pure bodyweight from weighted pullup dips`() {
        assertTrue(
            UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                exerciseId = "pushups_classic",
                name = "Отжимания классические",
            ),
        )
        assertFalse(
            UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                exerciseId = "dips_weighted",
                name = "Отжимания на брусьях",
                isBodyweight = false,
                requiredEquipment = EquipmentCategory.DIP_BARS.rawKey,
            ),
        )
    }
}
