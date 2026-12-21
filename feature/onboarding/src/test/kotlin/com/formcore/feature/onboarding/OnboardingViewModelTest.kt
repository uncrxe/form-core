package com.formcore.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingMainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class OnboardingViewModelTest {

    @get:Rule
    val mainDispatcherRule = OnboardingMainDispatcherRule()

    private class FakeOnboardingRepository(
        initialState: OnboardingLaunchState = OnboardingLaunchState.Required(OnboardingDraft()),
    ) : OnboardingRepository {
        val stateFlow = MutableStateFlow(initialState)
        val savedDrafts = mutableListOf<OnboardingDraft>()
        var lastCompletedDraft: OnboardingDraft? = null
        var failComplete = false

        override val launchState: Flow<OnboardingLaunchState> = stateFlow

        override suspend fun saveDraft(draft: OnboardingDraft): Result<Unit> {
            savedDrafts += draft
            return Result.success(Unit)
        }

        override suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit> {
            if (failComplete) {
                return Result.failure(IllegalStateException("Disk full"))
            }
            lastCompletedDraft = draft
            stateFlow.value = OnboardingLaunchState.Completed
            return Result.success(Unit)
        }

        override suspend fun reopenOnboarding(): Result<Unit> {
            stateFlow.value = OnboardingLaunchState.Required(OnboardingDraft())
            return Result.success(Unit)
        }
    }

    @Test
    fun `full 10-step walkthrough, skip clearing, and completion work end-to-end`() = runTest {
        val repo = FakeOnboardingRepository()
        val savedState = SavedStateHandle()
        val vm = OnboardingViewModel(repo, savedState)
        runCurrent()

        assertEquals(OnboardingStepId.WELCOME, vm.uiState.value.currentStep)
        assertFalse(vm.uiState.value.canGoBack)

        vm.onStart()
        runCurrent()
        assertEquals(OnboardingStepId.GOAL, vm.uiState.value.currentStep)
        assertFalse(vm.uiState.value.canProceed)

        vm.onSelectGoal(TrainingGoal.STRENGTH)
        runCurrent()
        assertTrue(vm.uiState.value.canProceed)
        vm.onNextStep()
        runCurrent()
        assertEquals(OnboardingStepId.EXPERIENCE, vm.uiState.value.currentStep)

        vm.onSelectExperience(TrainingExperience.INTERMEDIATE)
        vm.onNextStep()
        runCurrent()
        assertEquals(OnboardingStepId.AGE, vm.uiState.value.currentStep)
        assertTrue(vm.uiState.value.isOptionalStep)
        vm.onAgeInputChange("25")
        vm.onSkipStep()
        runCurrent()
        assertEquals(OnboardingStepId.WEIGHT, vm.uiState.value.currentStep)
        assertNull(vm.uiState.value.ageYears)
        assertTrue(vm.uiState.value.isOptionalStep)
        vm.onWeightInputChange("75")
        vm.onSkipStep()
        runCurrent()
        assertEquals(OnboardingStepId.LOCATION, vm.uiState.value.currentStep)
        assertNull(vm.uiState.value.weightKg)

        // Select GYM + gym-only equipment, then go back and switch to OUTDOOR
        vm.onSelectLocation(TrainingLocation.GYM)
        vm.onNextStep()
        runCurrent()
        assertEquals(OnboardingStepId.EQUIPMENT, vm.uiState.value.currentStep)
        vm.onToggleEquipment(EquipmentCategory.GYM_MACHINES)
        vm.onToggleEquipment(EquipmentCategory.PULLUP_BAR)
        runCurrent()
        assertEquals(setOf(EquipmentCategory.GYM_MACHINES, EquipmentCategory.PULLUP_BAR), vm.uiState.value.selectedEquipment)

        vm.onPreviousStep()
        runCurrent()
        assertEquals(OnboardingStepId.LOCATION, vm.uiState.value.currentStep)
        vm.onSelectLocation(TrainingLocation.OUTDOOR)
        vm.onNextStep()
        runCurrent()
        // GYM_MACHINES must be sanitized out on location switch
        assertEquals(setOf(EquipmentCategory.PULLUP_BAR), vm.uiState.value.selectedEquipment)

        // Skip equipment clears selection
        vm.onSkipStep()
        runCurrent()
        assertEquals(OnboardingStepId.WORKOUTS_PER_WEEK, vm.uiState.value.currentStep)
        assertTrue(vm.uiState.value.selectedEquipment.isEmpty())

        // Select 4 then skip workoutsPerWeek -> cleared
        vm.onSelectWorkoutsPerWeek(4)
        vm.onSkipStep()
        runCurrent()
        assertEquals(OnboardingStepId.ADDITIONAL_SPORTS, vm.uiState.value.currentStep)
        assertNull(vm.uiState.value.workoutsPerWeek)

        // Toggle sport and proceed
        vm.onToggleAdditionalSport(SportType.RUNNING)
        runCurrent()
        assertEquals(setOf(SportType.RUNNING), vm.uiState.value.selectedAdditionalSports)
        vm.onNextStep()
        runCurrent()
        assertEquals(OnboardingStepId.SUMMARY, vm.uiState.value.currentStep)

        val summary = vm.uiState.value.summaryItems.associate { it.label to it.value }
        assertEquals("Сила", summary["Основная цель"])
        assertEquals("Продолжающий", summary["Опыт"])
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, summary["Возраст"])
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, summary["Вес тела"])
        assertEquals("Улица", summary["Формат / место"])
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, summary["Оборудование"])
        assertEquals(OnboardingEngine.UNSET_LABEL_RU, summary["Тренировок в неделю"])
        assertEquals("Бег", summary["Дополнительный спорт"])

        vm.onCompleteOnboarding()
        runCurrent()
        assertNotNull(repo.lastCompletedDraft)
        assertEquals(TrainingGoal.STRENGTH, repo.lastCompletedDraft!!.goal)
        assertNull(repo.lastCompletedDraft!!.ageYears)
        assertNull(repo.lastCompletedDraft!!.weightKg)
        assertTrue(repo.lastCompletedDraft!!.selectedEquipment.isEmpty())
        assertNull(repo.lastCompletedDraft!!.workoutsPerWeek)
        assertEquals(setOf(SportType.RUNNING), repo.lastCompletedDraft!!.additionalSports)
    }

    @Test
    fun `age and weight steps validate ranges, display minor notice under 18, and persist valid values`() = runTest {
        val repo = FakeOnboardingRepository()
        val vm = OnboardingViewModel(repo, SavedStateHandle())
        runCurrent()

        vm.onStart()
        vm.onSelectGoal(TrainingGoal.ENDURANCE)
        vm.onNextStep()
        vm.onSelectExperience(TrainingExperience.BEGINNER)
        vm.onNextStep()
        runCurrent()

        assertEquals(OnboardingStepId.AGE, vm.uiState.value.currentStep)
        vm.onAgeInputChange("9")
        runCurrent()
        assertFalse(vm.uiState.value.canProceed)
        assertNull(vm.uiState.value.ageYears)
        assertEquals("Укажите возраст от 10 до 90 лет", vm.uiState.value.ageError)
        assertFalse(vm.uiState.value.showChildNotice)
        assertFalse(vm.uiState.value.showMinorNotice)

        vm.onAgeInputChange("12")
        runCurrent()
        assertTrue(vm.uiState.value.canProceed)
        assertEquals(12, vm.uiState.value.ageYears)
        assertNull(vm.uiState.value.ageError)
        assertTrue(vm.uiState.value.showChildNotice)
        assertFalse(vm.uiState.value.showMinorNotice)

        vm.onAgeInputChange("17")
        runCurrent()
        assertTrue(vm.uiState.value.canProceed)
        assertEquals(17, vm.uiState.value.ageYears)
        assertNull(vm.uiState.value.ageError)
        assertFalse(vm.uiState.value.showChildNotice)
        assertTrue(vm.uiState.value.showMinorNotice)

        vm.onNextStep()
        runCurrent()
        assertEquals(OnboardingStepId.WEIGHT, vm.uiState.value.currentStep)

        vm.onWeightInputChange("34")
        runCurrent()
        assertFalse(vm.uiState.value.canProceed)
        assertNull(vm.uiState.value.weightKg)
        assertNotNull(vm.uiState.value.weightError)

        vm.onWeightInputChange("251")
        runCurrent()
        assertFalse(vm.uiState.value.canProceed)
        assertNull(vm.uiState.value.weightKg)
        assertNotNull(vm.uiState.value.weightError)

        vm.onWeightInputChange("68,5")
        runCurrent()
        assertTrue(vm.uiState.value.canProceed)
        assertEquals(68.5, vm.uiState.value.weightKg!!, 0.001)
        assertNull(vm.uiState.value.weightError)

        vm.onNextStep()
        vm.onSelectLocation(TrainingLocation.HOME)
        vm.onNextStep()
        vm.onSkipStep()
        vm.onSkipStep()
        vm.onSkipStep()
        runCurrent()
        assertEquals(OnboardingStepId.SUMMARY, vm.uiState.value.currentStep)
        assertTrue(vm.uiState.value.showMinorNotice)

        val summary = vm.uiState.value.summaryItems.associate { it.label to it.value }
        assertEquals("17 лет", summary["Возраст"])
        assertEquals("68.5 кг", summary["Вес тела"])

        vm.onCompleteOnboarding()
        runCurrent()
        assertEquals(17, repo.lastCompletedDraft!!.ageYears)
        assertEquals(68.5, repo.lastCompletedDraft!!.weightKg!!, 0.001)
    }

    @Test
    fun `savedStateHandle restores in-progress step and completion error allows retry`() = runTest {
        val repo = FakeOnboardingRepository()
        val savedState = SavedStateHandle()
        val vm1 = OnboardingViewModel(repo, savedState)
        runCurrent()

        vm1.onStart()
        vm1.onSelectGoal(TrainingGoal.ENDURANCE)
        vm1.onNextStep()
        vm1.onSelectExperience(TrainingExperience.BEGINNER)
        runCurrent()

        // Recreate VM with same SavedStateHandle (process death / config recovery)
        val vm2 = OnboardingViewModel(repo, savedState)
        runCurrent()
        assertEquals(OnboardingStepId.EXPERIENCE, vm2.uiState.value.currentStep)
        assertEquals(TrainingGoal.ENDURANCE, vm2.uiState.value.selectedGoal)
        assertEquals(TrainingExperience.BEGINNER, vm2.uiState.value.selectedExperience)

        // Advance to summary and simulate persistence failure then retry
        vm2.onNextStep() // -> AGE
        vm2.onSkipStep() // -> WEIGHT
        vm2.onSkipStep() // -> LOCATION
        vm2.onSelectLocation(TrainingLocation.HOME)
        vm2.onNextStep()
        vm2.onSkipStep()
        vm2.onSkipStep()
        vm2.onSkipStep()
        runCurrent()
        assertEquals(OnboardingStepId.SUMMARY, vm2.uiState.value.currentStep)

        repo.failComplete = true
        vm2.onCompleteOnboarding()
        runCurrent()
        assertFalse(vm2.uiState.value.isSubmitting)
        assertEquals("Disk full", vm2.uiState.value.errorMessage)

        repo.failComplete = false
        vm2.onCompleteOnboarding()
        runCurrent()
        assertNull(vm2.uiState.value.errorMessage)
        assertEquals(OnboardingLaunchState.Completed, repo.stateFlow.value)
    }
}
