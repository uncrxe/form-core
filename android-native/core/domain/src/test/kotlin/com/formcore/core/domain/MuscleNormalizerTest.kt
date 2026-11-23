package com.formcore.core.domain

import com.formcore.core.model.MuscleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MuscleNormalizerTest {

    @Test
    fun `normalizeMuscleKeyPure normalizes Russian and English aliases cleanly`() {
        assertEquals(MuscleGroup.CHEST, MuscleNormalizer.normalizeMuscleKeyPure("Грудь"))
        assertEquals(MuscleGroup.CHEST_UPPER, MuscleNormalizer.normalizeMuscleKeyPure("верх груди"))
        assertEquals(MuscleGroup.REAR_DELTS, MuscleNormalizer.normalizeMuscleKeyPure("rearDelts"))
        assertEquals(MuscleGroup.REAR_DELTS, MuscleNormalizer.normalizeMuscleKeyPure("задние дельты"))
        assertEquals(MuscleGroup.LATS, MuscleNormalizer.normalizeMuscleKeyPure("Широчайшие мышцы спины"))
        assertEquals(MuscleGroup.QUADS_MEDIALIS, MuscleNormalizer.normalizeMuscleKeyPure("adductors"))
        assertEquals(MuscleGroup.GLUTES, MuscleNormalizer.normalizeMuscleKeyPure("abductors"))
        assertEquals(MuscleGroup.ABS, MuscleNormalizer.normalizeMuscleKeyPure("кор"))
        assertEquals(MuscleGroup.LOWERBACK, MuscleNormalizer.normalizeMuscleKeyPure("разгибатели спины"))
    }

    @Test
    fun `normalizeMuscleKeyPure normalizes enum REAR_DELTS_CAMEL to REAR_DELTS`() {
        assertEquals(MuscleGroup.REAR_DELTS, MuscleNormalizer.normalizeMuscleKeyPure(MuscleGroup.REAR_DELTS_CAMEL))
        assertEquals(MuscleGroup.CHEST, MuscleNormalizer.normalizeMuscleKeyPure(MuscleGroup.CHEST))
        assertNull(MuscleNormalizer.normalizeMuscleKeyPure(null as MuscleGroup?))
        assertNull(MuscleNormalizer.normalizeMuscleKeyPure("unknown_muscle_key"))
    }

    @Test
    fun `normalizeMuscleListPure deduplicates aliases mapping to same muscle`() {
        val result = MuscleNormalizer.normalizeMuscleListPure(
            listOf("грудь", "chest", "трицепс", "triceps", "unknown"),
        )
        assertEquals(listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS), result)
    }

    @Test
    fun `displayNameRu returns localized Russian labels`() {
        assertEquals("Грудь", MuscleNormalizer.displayNameRu(MuscleGroup.CHEST))
        assertEquals("Задние дельты", MuscleNormalizer.displayNameRu("rearDelts"))
        assertEquals("Квадрицепсы", MuscleNormalizer.displayNameRu("quads"))
        assertEquals("Поясница", MuscleNormalizer.displayNameRu(MuscleGroup.LOWERBACK))
    }
}
