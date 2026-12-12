package com.formcore.feature.profile

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.domain.ProgressionCalculatorSeed
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ProgressCalculatorUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun emptyHistorySeed_showsEmptyState_andBlocksCalculationUntilUserFillsInputs() {
        composeRule.setContent {
            FormTheme {
                ProgressCalculatorDialog(
                    onDismissRequest = {},
                    seed = ProgressionCalculatorSeed(),
                )
            }
        }
        composeRule.waitForIdle()

        // Empty state instead of dummy 90kg/120kg defaults
        composeRule.onNodeWithTag("calc_input_list")
            .performScrollToNode(hasTestTag("calc_exercises_empty_state"))
        composeRule.onNodeWithTag("calc_exercises_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_validation_hint").assertIsDisplayed()
        composeRule.onNodeWithTag("calc_calculate_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("calc_result_list").assertDoesNotExist()

        // Clicking disabled calculate button must keep result hidden
        composeRule.onNodeWithTag("calc_calculate_btn").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calc_result_list").assertDoesNotExist()

        // Pick an exercise from the catalog
        composeRule.onNodeWithTag("calc_input_list")
            .performScrollToNode(hasText("Выбрать из каталога"))
        composeRule.onNodeWithText("Выбрать из каталога")
            .assertIsDisplayed()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calc_picker_list")
            .performScrollToNode(hasText("Жим штанги лёжа"))
        composeRule.onNodeWithText("Жим штанги лёжа")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        // Fill working weight & target goal weight
        composeRule.onNodeWithTag("calc_input_list")
            .performScrollToNode(hasTestTag("calc_exercise_weight_input_0"))
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("calc_exercise_weight_input_0")),
        ).performTextReplacement("80")

        composeRule.onNodeWithTag("calc_input_list")
            .performScrollToNode(hasTestTag("calc_target_goal_input"))
        composeRule.onNode(
            hasSetTextAction() and hasAnyAncestor(hasTestTag("calc_target_goal_input")),
        ).performTextReplacement("100")

        composeRule.waitForIdle()

        // Calculate button becomes enabled and produces weekly plan
        composeRule.onNodeWithTag("calc_calculate_btn")
            .assertIsEnabled()
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("calc_result_list").assertIsDisplayed()
        composeRule.onAllNodesWithText("Жим штанги лёжа").onFirst().assertIsDisplayed()
    }
}
