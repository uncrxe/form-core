package com.formcore.feature.workouts

import org.junit.Assert.assertEquals
import org.junit.Test

class ActivePlayerDifficultyTest {

    @Test
    fun `difficulty labels map to 1, 2, or 3 signal bars`() {
        assertEquals(1, resolveDifficultyBarsCount("Начинающий"))
        assertEquals(1, resolveDifficultyBarsCount("Лёгкий"))
        assertEquals(2, resolveDifficultyBarsCount("Средний"))
        assertEquals(2, resolveDifficultyBarsCount(""))
        assertEquals(3, resolveDifficultyBarsCount("Сложный"))
        assertEquals(3, resolveDifficultyBarsCount("Продвинутый"))
        assertEquals(3, resolveDifficultyBarsCount("Высокий"))
    }
}
