package com.formcore.feature.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.TrainingGoal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnboardingScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeUiOnboardingRepository : OnboardingRepository {
        val state = MutableStateFlow<OnboardingLaunchState>(OnboardingLaunchState.Required(OnboardingDraft()))
        var completedDraft: OnboardingDraft? = null

        override val launchState: Flow<OnboardingLaunchState> = state
        override suspend fun saveDraft(draft: OnboardingDraft): Result<Unit> = Result.success(Unit)
        override suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit> {
            completedDraft = draft
            state.value = OnboardingLaunchState.Completed
            return Result.success(Unit)
        }
        override suspend fun reopenOnboarding(): Result<Unit> = Result.success(Unit)
    }

    @Test
    fun onboardingScreen_interactiveTenStepFlow_supportsBackAndOptionalSkip() {
        val repo = FakeUiOnboardingRepository()
        val viewModel = OnboardingViewModel(repo, SavedStateHandle())

        composeRule.setContent {
            FormTheme(reducedMotion = true) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                OnboardingScreen(
                    state = state,
                    onStart = viewModel::onStart,
                    onSelectGoal = viewModel::onSelectGoal,
                    onSelectExperience = viewModel::onSelectExperience,
                    onAgeInputChange = viewModel::onAgeInputChange,
                    onWeightInputChange = viewModel::onWeightInputChange,
                    onSelectLocation = viewModel::onSelectLocation,
                    onToggleEquipment = viewModel::onToggleEquipment,
                    onSelectWorkoutsPerWeek = viewModel::onSelectWorkoutsPerWeek,
                    onToggleAdditionalSport = viewModel::onToggleAdditionalSport,
                    onNextStep = viewModel::onNextStep,
                    onSkipStep = viewModel::onSkipStep,
                    onPreviousStep = viewModel::onPreviousStep,
                    onCompleteOnboarding = viewModel::onCompleteOnboarding,
                )
            }
        }

        // Step 1: Welcome
        composeRule.onNodeWithText("Шаг 1 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_start_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Step 2: Goal
        composeRule.onNodeWithText("Шаг 2 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("goal_card_strength").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.waitForIdle()

        // Step 3: Experience (and test Back button)
        composeRule.onNodeWithText("Шаг 3 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_back_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Шаг 2 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("experience_card_intermediate").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.waitForIdle()

        // Step 4: Age (Skip)
        composeRule.onNodeWithText("Шаг 4 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Step 5: Weight (Skip)
        composeRule.onNodeWithText("Шаг 5 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Step 6: Location
        composeRule.onNodeWithText("Шаг 6 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("location_card_home").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.waitForIdle()

        // Step 7: Equipment (Skip)
        composeRule.onNodeWithText("Шаг 7 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Step 8: Frequency (Skip)
        composeRule.onNodeWithText("Шаг 8 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Step 9: Additional sports (Skip)
        composeRule.onNodeWithText("Шаг 9 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_skip_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Step 10: Summary
        composeRule.onNodeWithText("Шаг 10 из 10").assertIsDisplayed()
        composeRule.onNodeWithText("Сила").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Продолжающий").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Дом").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_summary_row_5").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_complete_btn").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        val completed = repo.completedDraft
        assertNotNull(completed)
        assertEquals(OnboardingStepId.SUMMARY, completed!!.currentStep)
        assertEquals(TrainingGoal.STRENGTH, completed.goal)
        assertNull(completed.ageYears)
        assertNull(completed.weightKg)
        assertEquals(0, completed.selectedEquipment.size)
        assertNull(completed.workoutsPerWeek)
        assertEquals(0, completed.additionalSports.size)
        assertEquals(OnboardingLaunchState.Completed, repo.state.value)
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, viewModel.uiState.value.summaryItems[2].value)
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, viewModel.uiState.value.summaryItems[3].value)
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, viewModel.uiState.value.summaryItems[5].value)
    }

    @Test
    fun onboardingScreen_minorAgeShowsNotice_outOfRangeShowsError_andValidValuesSave() {
        val repo = FakeUiOnboardingRepository()
        val viewModel = OnboardingViewModel(repo, SavedStateHandle())

        composeRule.setContent {
            FormTheme(reducedMotion = true) {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                OnboardingScreen(
                    state = state,
                    onStart = viewModel::onStart,
                    onSelectGoal = viewModel::onSelectGoal,
                    onSelectExperience = viewModel::onSelectExperience,
                    onAgeInputChange = viewModel::onAgeInputChange,
                    onWeightInputChange = viewModel::onWeightInputChange,
                    onSelectLocation = viewModel::onSelectLocation,
                    onToggleEquipment = viewModel::onToggleEquipment,
                    onSelectWorkoutsPerWeek = viewModel::onSelectWorkoutsPerWeek,
                    onToggleAdditionalSport = viewModel::onToggleAdditionalSport,
                    onNextStep = viewModel::onNextStep,
                    onSkipStep = viewModel::onSkipStep,
                    onPreviousStep = viewModel::onPreviousStep,
                    onCompleteOnboarding = viewModel::onCompleteOnboarding,
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_start_btn").performClick()
        composeRule.onNodeWithTag("goal_card_strength").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.onNodeWithTag("experience_card_beginner").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.waitForIdle()

        // Step 4: Age out-of-range (<10) -> error & Next disabled; 10..13 -> child notice & Next enabled; 14..17 -> minor notice
        composeRule.onNodeWithText("Шаг 4 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_age_input").performScrollTo().performTextInput("9")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_age_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Укажите возраст от 10 до 90 лет").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("onboarding_child_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_minor_notice").assertDoesNotExist()

        composeRule.onNodeWithTag("onboarding_age_input").performScrollTo().performTextReplacement("12")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_age_error").assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_child_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(OnboardingEngine.CHILD_AGE_NOTICE_RU).assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_btn").assertIsEnabled()

        composeRule.onNodeWithTag("onboarding_age_input").performScrollTo().performTextReplacement("16")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_child_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("onboarding_minor_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        // Step 5: Weight out-of-range -> error; valid -> proceed
        composeRule.onNodeWithText("Шаг 5 из 10").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_weight_input").performScrollTo().performTextInput("300")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_weight_error").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_weight_input").performScrollTo().performTextReplacement("64.5")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("location_card_home").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_btn").performClick()
        composeRule.onNodeWithTag("onboarding_skip_btn").performClick()
        composeRule.onNodeWithTag("onboarding_skip_btn").performClick()
        composeRule.onNodeWithTag("onboarding_skip_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("16 лет").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("64.5 кг").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_minor_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_complete_btn").performClick()
        composeRule.waitForIdle()

        val completed = repo.completedDraft
        assertNotNull(completed)
        assertEquals(16, completed!!.ageYears)
        assertEquals(64.5, completed.weightKg!!, 0.001)
    }
}
