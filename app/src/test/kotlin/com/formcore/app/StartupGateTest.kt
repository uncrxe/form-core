package com.formcore.app

import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.formcore.app.ui.FormLaunchGate
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class StartupGateTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun launchGate_routesBetweenLoadingRequiredCompletedAndReopen() {
        val launchStateFlow = MutableStateFlow<OnboardingLaunchState>(OnboardingLaunchState.Loading)

        composeRule.setContent {
            val state by launchStateFlow.collectAsState()
            FormTheme(reducedMotion = true) {
                FormLaunchGate(
                    launchState = state,
                    onboardingContent = { Text("OnboardingFlow") },
                    mainContent = { Text("MainAppShell") },
                )
            }
        }

        // Initial Loading state (splash without flicker into onboarding or main)
        composeRule.onNodeWithTag("launch_gate_loading").assertIsDisplayed()
        composeRule.onNodeWithText("form core").assertIsDisplayed()

        // First launch -> Required onboarding
        launchStateFlow.value = OnboardingLaunchState.Required(OnboardingDraft())
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launch_gate_onboarding").assertIsDisplayed()
        composeRule.onNodeWithText("OnboardingFlow").assertIsDisplayed()

        // Completed / existing user -> Main app
        launchStateFlow.value = OnboardingLaunchState.Completed
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launch_gate_main").assertIsDisplayed()
        composeRule.onNodeWithText("MainAppShell").assertIsDisplayed()

        // Reopen onboarding or reset data -> back to Required onboarding
        launchStateFlow.value = OnboardingLaunchState.Required(OnboardingDraft())
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launch_gate_onboarding").assertIsDisplayed()
        composeRule.onNodeWithText("OnboardingFlow").assertIsDisplayed()
    }
}
