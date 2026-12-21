package com.formcore.feature.workouts

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ProgramGeneratorSheetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun formatGeneratorProfileContext_formatsAgeAndWeightOrOmitsMissing() {
        assertNull(formatGeneratorProfileContext(null))
        assertNull(formatGeneratorProfileContext(UserProfile(age = 0, weightKg = 0.0)))
        assertEquals("34 года", formatGeneratorProfileContext(UserProfile(age = 34, weightKg = 0.0)))
        assertEquals("82 кг", formatGeneratorProfileContext(UserProfile(age = 0, weightKg = 82.0)))
        assertEquals("34 года, 82 кг", formatGeneratorProfileContext(UserProfile(age = 34, weightKg = 82.0)))
    }

    @Test
    fun generatorWizard_emptyProfile_hasNoHiddenDefaults_disablesNextUntilPicked_andGeneratesChosenParams() {
        var capturedParams: GeneratorParams? = null
        var capturedSync: Boolean? = null

        composeRule.setContent {
            FormTheme(reducedMotion = true) {
                ProgramGeneratorSheet(
                    userParameters = EMPTY_USER_FITNESS_PARAMETERS,
                    profile = UserProfile(age = 0, weightKg = 0.0),
                    selectedEquipmentCount = 0,
                    equipmentList = DEFAULT_EQUIPMENT_LIST,
                    isGenerating = false,
                    errorMessage = null,
                    onOpenEquipment = {},
                    onGenerate = { params, sync ->
                        capturedParams = params
                        capturedSync = sync
                    },
                    onDismiss = {},
                )
            }
        }

        // Step 1: Goal - nothing selected, Next disabled, no "из профиля" badge, no age/weight context
        composeRule.onNodeWithText("Шаг 1 из 6").assertIsDisplayed()
        composeRule.onNodeWithTag("generator_profile_context").assertDoesNotExist()
        composeRule.onNodeWithTag("generator_from_profile_badge").assertDoesNotExist()
        TrainingGoal.entries.forEach { goal ->
            composeRule.onNodeWithTag("goal_card_${goal.rawKey}").assertIsNotSelected()
        }
        composeRule.onNodeWithTag("generator_next_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("goal_card_endurance").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goal_card_endurance").assertIsSelected()
        composeRule.onNodeWithTag("generator_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 2: Experience - nothing selected, Next disabled
        composeRule.onNodeWithText("Шаг 2 из 6").assertIsDisplayed()
        composeRule.onNodeWithTag("generator_from_profile_badge").assertDoesNotExist()
        TrainingExperience.entries.forEach { exp ->
            composeRule.onNodeWithTag("experience_card_${exp.rawKey}").assertIsNotSelected()
        }
        composeRule.onNodeWithTag("generator_next_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("experience_card_beginner").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generator_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 3: Location - nothing selected, Next disabled
        composeRule.onNodeWithText("Шаг 3 из 6").assertIsDisplayed()
        TrainingLocation.entries.forEach { loc ->
            composeRule.onNodeWithTag("location_card_${loc.rawKey}").assertIsNotSelected()
        }
        composeRule.onNodeWithTag("generator_next_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("location_card_home").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generator_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 4: Equipment - nothing selected, Next disabled
        composeRule.onNodeWithText("Шаг 4 из 6").assertIsDisplayed()
        composeRule.onNodeWithTag("generator_next_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("equipment_card_BODYWEIGHT").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generator_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 5: Days per week - nothing selected, Next disabled
        composeRule.onNodeWithText("Шаг 5 из 6").assertIsDisplayed()
        listOf(2, 3, 4, 5, 6).forEach { days ->
            composeRule.onNodeWithTag("frequency_chip_$days").assertIsNotSelected()
        }
        composeRule.onNodeWithTag("generator_next_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("frequency_chip_4").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("generator_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 6: Summary & Submit
        composeRule.onNodeWithText("Шаг 6 из 6").assertIsDisplayed()
        composeRule.onNodeWithText("Выносливость").assertIsDisplayed()
        composeRule.onNodeWithText("Начинающий").assertIsDisplayed()
        composeRule.onNodeWithText("Дом").assertIsDisplayed()
        composeRule.onNodeWithText("4 тренировки в неделю").assertIsDisplayed()
        composeRule.onNodeWithTag("generator_submit_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertNotNull(capturedParams)
        assertEquals("Выносливость", capturedParams!!.goal)
        assertEquals("Начинающий", capturedParams!!.experience)
        assertEquals("Дом", capturedParams!!.location)
        assertEquals(4, capturedParams!!.daysPerWeek)
        assertEquals(true, capturedSync)
    }

    @Test
    fun generatorWizard_populatedProfile_prefillsWithBadge_clearsBadgeOnChange_andBackPreservesState() {
        val equipment = DEFAULT_EQUIPMENT_LIST.map { item ->
            if (item.id == EquipmentCategory.BARBELL || item.id == EquipmentCategory.BODYWEIGHT) {
                item.copy(selected = true, owned = true)
            } else {
                item
            }
        }
        val params = UserFitnessParameters(
            goal = "strength",
            level = "intermediate",
            location = "gym",
            daysPerWeek = 3,
        )
        val profile = UserProfile(age = 34, weightKg = 82.0)

        composeRule.setContent {
            FormTheme(reducedMotion = true) {
                ProgramGeneratorSheet(
                    userParameters = params,
                    profile = profile,
                    selectedEquipmentCount = 2,
                    equipmentList = equipment,
                    isGenerating = false,
                    errorMessage = null,
                    onOpenEquipment = {},
                    onGenerate = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        // Age & weight single context line in top part
        composeRule.onNodeWithTag("generator_profile_context").assertIsDisplayed()
        composeRule.onNodeWithText("34 года, 82 кг").assertIsDisplayed()

        // Step 1 prefilled with "из профиля" badge
        composeRule.onNodeWithText("Шаг 1 из 6").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_card_strength").assertIsSelected()
        composeRule.onNodeWithTag("generator_from_profile_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("generator_next_btn").assertIsEnabled()

        // Change goal -> "из профиля" badge disappears
        composeRule.onNodeWithTag("goal_card_general_fitness").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("goal_card_general_fitness").assertIsSelected()
        composeRule.onNodeWithTag("generator_from_profile_badge").assertDoesNotExist()

        // Advance to Step 2 -> prefilled with "из профиля", then go Back -> keeps changed goal
        composeRule.onNodeWithTag("generator_next_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Шаг 2 из 6").assertIsDisplayed()
        composeRule.onNodeWithTag("experience_card_intermediate").assertIsSelected()
        composeRule.onNodeWithTag("generator_from_profile_badge").assertIsDisplayed()

        composeRule.onNodeWithTag("generator_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Шаг 1 из 6").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_card_general_fitness").assertIsSelected()
        composeRule.onNodeWithTag("generator_from_profile_badge").assertDoesNotExist()
    }
}
