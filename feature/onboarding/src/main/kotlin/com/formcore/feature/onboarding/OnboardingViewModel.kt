package com.formcore.feature.onboarding

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val onboardingRepository: OnboardingRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private companion object {
        const val SAVED_DRAFT_KEY = "onboarding_draft_json"
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val restoredFromSavedState: OnboardingDraft? =
        savedStateHandle.get<String>(SAVED_DRAFT_KEY)?.let(::decodeDraftOrNull)

    private var hasSavedStateDraft: Boolean = restoredFromSavedState != null
    private var lastLaunchWasRequired: Boolean = restoredFromSavedState != null

    private val draftFlow = MutableStateFlow(restoredFromSavedState ?: OnboardingDraft())
    private val ageInputFlow = MutableStateFlow(
        OnboardingEngine.sanitizeAgeYears(draftFlow.value.ageYears)?.toString().orEmpty(),
    )
    private val weightInputFlow = MutableStateFlow(
        OnboardingEngine.sanitizeWeightKg(draftFlow.value.weightKg)?.let(::formatWeightForInput).orEmpty(),
    )
    private val isSubmittingFlow = MutableStateFlow(false)
    private val errorMessageFlow = MutableStateFlow<String?>(null)
    private val transitionForwardFlow = MutableStateFlow(true)

    val uiState: StateFlow<OnboardingUiState> = combine(
        combine(draftFlow, ageInputFlow, weightInputFlow) { draft, ageInput, weightInput ->
            Triple(draft, ageInput, weightInput)
        },
        isSubmittingFlow,
        errorMessageFlow,
        transitionForwardFlow,
    ) { (draft, ageInput, weightInput), isSubmitting, errorMessage, forward ->
        OnboardingUiState.fromDraft(
            draft = draft,
            ageInputText = ageInput,
            weightInputText = weightInput,
            isSubmitting = isSubmitting,
            errorMessage = errorMessage,
            transitionForward = forward,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = OnboardingUiState.fromDraft(
            draft = draftFlow.value,
            ageInputText = ageInputFlow.value,
            weightInputText = weightInputFlow.value,
        ),
    )

    init {
        viewModelScope.launch {
            onboardingRepository.launchState.collect { launchState ->
                when (launchState) {
                    OnboardingLaunchState.Loading -> Unit
                    OnboardingLaunchState.Completed -> {
                        lastLaunchWasRequired = false
                        hasSavedStateDraft = false
                        savedStateHandle.remove<String>(SAVED_DRAFT_KEY)
                        isSubmittingFlow.value = false
                        errorMessageFlow.value = null
                    }
                    is OnboardingLaunchState.Required -> {
                        if (!lastLaunchWasRequired) {
                            lastLaunchWasRequired = true
                            if (!hasSavedStateDraft) {
                                draftFlow.value = launchState.draft
                                ageInputFlow.value = OnboardingEngine.sanitizeAgeYears(launchState.draft.ageYears)
                                    ?.toString()
                                    .orEmpty()
                                weightInputFlow.value = OnboardingEngine.sanitizeWeightKg(launchState.draft.weightKg)
                                    ?.let(::formatWeightForInput)
                                    .orEmpty()
                                savedStateHandle[SAVED_DRAFT_KEY] = json.encodeToString(launchState.draft)
                                errorMessageFlow.value = null
                                transitionForwardFlow.value = true
                            }
                        }
                    }
                }
            }
        }
    }

    fun onStart() {
        val current = draftFlow.value
        if (current.currentStep == OnboardingStepId.WELCOME) {
            onNextStep()
        }
    }

    fun onSelectGoal(goal: TrainingGoal) {
        updateDraft(forward = true) { it.copy(goal = goal) }
    }

    fun onSelectExperience(experience: TrainingExperience) {
        updateDraft(forward = true) { it.copy(experience = experience) }
    }

    fun onAgeInputChange(raw: String) {
        val filtered = raw.filter { it.isDigit() }.take(3)
        ageInputFlow.value = filtered
        val parsed = OnboardingEngine.parseAgeInput(filtered)
        updateDraft(forward = true) { it.copy(ageYears = parsed) }
    }

    fun onWeightInputChange(raw: String) {
        val normalized = normalizeDecimalInput(raw)
        weightInputFlow.value = normalized
        val parsed = OnboardingEngine.parseWeightInput(normalized)
        updateDraft(forward = true) { it.copy(weightKg = parsed) }
    }

    fun onSelectLocation(location: TrainingLocation) {
        updateDraft(forward = true) { current ->
            val sanitizedEquipment = OnboardingEngine.sanitizeEquipmentForLocation(
                selected = current.selectedEquipment,
                location = location,
            )
            current.copy(
                location = location,
                selectedEquipment = sanitizedEquipment,
                equipmentSelectionTouched = sanitizedEquipment.isNotEmpty(),
            )
        }
    }

    fun onToggleEquipment(category: EquipmentCategory) {
        updateDraft(forward = true) { current ->
            val nextSet = if (category in current.selectedEquipment) {
                current.selectedEquipment - category
            } else {
                current.selectedEquipment + category
            }
            val clean = OnboardingEngine.sanitizeEquipmentForLocation(nextSet, current.location)
            current.copy(
                selectedEquipment = clean,
                equipmentSelectionTouched = clean.isNotEmpty(),
            )
        }
    }

    fun onSelectWorkoutsPerWeek(days: Int) {
        val normalized = days.coerceIn(1, 7)
        updateDraft(forward = true) { it.copy(workoutsPerWeek = normalized) }
    }

    fun onToggleAdditionalSport(sportType: SportType) {
        updateDraft(forward = true) { current ->
            val nextSet = if (sportType in current.additionalSports) {
                current.additionalSports - sportType
            } else {
                current.additionalSports + sportType
            }
            val clean = OnboardingEngine.sanitizeAdditionalSports(nextSet)
            current.copy(
                additionalSports = clean,
                sportsSelectionTouched = clean.isNotEmpty(),
            )
        }
    }

    fun onNextStep() {
        val current = draftFlow.value
        if (!OnboardingEngine.canProceed(current.currentStep, current)) return
        val next = OnboardingEngine.nextStep(current.currentStep) ?: return
        updateDraft(forward = true) { it.copy(currentStep = next) }
    }

    fun onSkipStep() {
        val current = draftFlow.value
        if (!OnboardingEngine.isOptionalStep(current.currentStep)) return
        val next = OnboardingEngine.nextStep(current.currentStep) ?: return
        updateDraft(forward = true) { draft ->
            when (draft.currentStep) {
                OnboardingStepId.AGE -> {
                    ageInputFlow.value = ""
                    draft.copy(
                        ageYears = null,
                        currentStep = next,
                    )
                }
                OnboardingStepId.WEIGHT -> {
                    weightInputFlow.value = ""
                    draft.copy(
                        weightKg = null,
                        currentStep = next,
                    )
                }
                OnboardingStepId.EQUIPMENT -> draft.copy(
                    selectedEquipment = emptySet(),
                    equipmentSelectionTouched = false,
                    currentStep = next,
                )
                OnboardingStepId.WORKOUTS_PER_WEEK -> draft.copy(
                    workoutsPerWeek = null,
                    currentStep = next,
                )
                OnboardingStepId.ADDITIONAL_SPORTS -> draft.copy(
                    additionalSports = emptySet(),
                    sportsSelectionTouched = false,
                    currentStep = next,
                )
                else -> draft.copy(currentStep = next)
            }
        }
    }

    fun onPreviousStep() {
        if (isSubmittingFlow.value) return
        val current = draftFlow.value
        val previous = OnboardingEngine.previousStep(current.currentStep) ?: return
        updateDraft(forward = false) { it.copy(currentStep = previous) }
    }

    fun onCompleteOnboarding() {
        if (isSubmittingFlow.value) return
        val currentDraft = draftFlow.value
        isSubmittingFlow.value = true
        errorMessageFlow.value = null

        viewModelScope.launch {
            onboardingRepository.completeOnboarding(currentDraft)
                .onSuccess {
                    isSubmittingFlow.value = false
                }
                .onFailure { err ->
                    isSubmittingFlow.value = false
                    errorMessageFlow.value = err.message
                        ?.takeIf { it.isNotBlank() }
                        ?: "Не удалось сохранить параметры. Проверьте память устройства и попробуйте снова."
                }
        }
    }

    fun onDismissError() {
        errorMessageFlow.value = null
    }

    private fun updateDraft(
        forward: Boolean,
        transform: (OnboardingDraft) -> OnboardingDraft,
    ) {
        val updated = transform(draftFlow.value)
        transitionForwardFlow.value = forward
        errorMessageFlow.value = null
        draftFlow.value = updated
        hasSavedStateDraft = true
        savedStateHandle[SAVED_DRAFT_KEY] = json.encodeToString(updated)
        viewModelScope.launch {
            onboardingRepository.saveDraft(updated)
        }
    }

    private fun decodeDraftOrNull(raw: String): OnboardingDraft? {
        if (raw.isBlank()) return null
        return try {
            json.decodeFromString<OnboardingDraft>(raw)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun normalizeDecimalInput(raw: String): String {
        val replaced = raw.replace(',', '.')
        val sb = StringBuilder()
        var hasDot = false
        for (ch in replaced) {
            when {
                ch.isDigit() -> sb.append(ch)
                ch == '.' && !hasDot -> {
                    hasDot = true
                    sb.append(ch)
                }
            }
        }
        return sb.toString().take(6)
    }

    private fun formatWeightForInput(weightKg: Double): String {
        val rounded = kotlin.math.round(weightKg * 10.0) / 10.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
    }
}
