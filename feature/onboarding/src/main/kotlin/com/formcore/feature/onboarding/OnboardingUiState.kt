package com.formcore.feature.onboarding

import androidx.compose.runtime.Immutable
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.SportDefinition
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation

@Immutable
data class OnboardingSummaryItem(
    val label: String,
    val value: String,
    val isUnset: Boolean,
)

@Immutable
data class OnboardingUiState(
    val currentStep: OnboardingStepId = OnboardingStepId.WELCOME,
    val stepIndex: Int = 0,
    val totalSteps: Int = OnboardingEngine.totalSteps(),
    val progressFraction: Float = OnboardingEngine.stepProgressFraction(OnboardingStepId.WELCOME),
    val selectedGoal: TrainingGoal? = null,
    val selectedExperience: TrainingExperience? = null,
    val ageInput: String = "",
    val ageYears: Int? = null,
    val ageError: String? = null,
    val showChildNotice: Boolean = false,
    val showMinorNotice: Boolean = false,
    val weightInput: String = "",
    val weightKg: Double? = null,
    val weightError: String? = null,
    val selectedLocation: TrainingLocation? = null,
    val availableEquipment: List<EquipmentItem> = OnboardingEngine.equipmentForLocation(null),
    val selectedEquipment: Set<EquipmentCategory> = emptySet(),
    val workoutsPerWeek: Int? = null,
    val additionalSportOptions: List<SportDefinition> = OnboardingEngine.additionalSportOptions(),
    val selectedAdditionalSports: Set<SportType> = emptySet(),
    val canGoBack: Boolean = false,
    val canProceed: Boolean = true,
    val isOptionalStep: Boolean = false,
    val summaryItems: List<OnboardingSummaryItem> = emptyList(),
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val transitionForward: Boolean = true,
) {
    companion object {
        fun fromDraft(
            draft: OnboardingDraft,
            ageInputText: String? = null,
            weightInputText: String? = null,
            isSubmitting: Boolean = false,
            errorMessage: String? = null,
            transitionForward: Boolean = true,
        ): OnboardingUiState {
            val step = draft.currentStep
            val cleanAgeYears = OnboardingEngine.sanitizeAgeYears(draft.ageYears)
            val resolvedAgeInput = ageInputText ?: cleanAgeYears?.toString().orEmpty()
            val trimmedAge = resolvedAgeInput.trim()
            val ageError = when {
                trimmedAge.isEmpty() -> null
                OnboardingEngine.parseAgeInput(trimmedAge) == null ->
                    "Укажите возраст от ${OnboardingEngine.MIN_AGE_YEARS} до ${OnboardingEngine.MAX_AGE_YEARS} лет"
                else -> null
            }

            val cleanWeightKg = OnboardingEngine.sanitizeWeightKg(draft.weightKg)
            val resolvedWeightInput = weightInputText ?: cleanWeightKg?.let(::formatDecimalInput).orEmpty()
            val trimmedWeight = resolvedWeightInput.trim()
            val weightError = when {
                trimmedWeight.isEmpty() -> null
                OnboardingEngine.parseWeightInput(trimmedWeight) == null ->
                    "Укажите вес от ${OnboardingEngine.MIN_WEIGHT_KG.toInt()} до ${OnboardingEngine.MAX_WEIGHT_KG.toInt()} кг"
                else -> null
            }

            val goalText = draft.goal?.let(OnboardingEngine::displayGoalRu) ?: OnboardingEngine.UNSET_LABEL_RU
            val experienceText = draft.experience?.let(OnboardingEngine::displayExperienceRu) ?: OnboardingEngine.UNSET_LABEL_RU
            val ageText = OnboardingEngine.formatAgeRu(cleanAgeYears)
            val weightText = OnboardingEngine.formatWeightKgRu(cleanWeightKg)
            val locationText = draft.location?.let(OnboardingEngine::displayLocationRu) ?: OnboardingEngine.UNSET_LABEL_RU
            val equipmentText = OnboardingEngine.formatEquipmentSummaryRu(draft.selectedEquipment)
            val workoutsText = OnboardingEngine.formatWorkoutsPerWeekRu(draft.workoutsPerWeek)
            val sportsText = OnboardingEngine.formatAdditionalSportsRu(draft.additionalSports)

            val isChild = OnboardingEngine.isChildAge(cleanAgeYears)
            return OnboardingUiState(
                currentStep = step,
                stepIndex = OnboardingEngine.stepIndex(step),
                totalSteps = OnboardingEngine.totalSteps(),
                progressFraction = OnboardingEngine.stepProgressFraction(step),
                selectedGoal = draft.goal,
                selectedExperience = draft.experience,
                ageInput = resolvedAgeInput,
                ageYears = cleanAgeYears,
                ageError = ageError,
                showChildNotice = isChild,
                showMinorNotice = OnboardingEngine.isMinorAge(cleanAgeYears) && !isChild,
                weightInput = resolvedWeightInput,
                weightKg = cleanWeightKg,
                weightError = weightError,
                selectedLocation = draft.location,
                availableEquipment = OnboardingEngine.equipmentForLocation(draft.location),
                selectedEquipment = draft.selectedEquipment,
                workoutsPerWeek = draft.workoutsPerWeek,
                additionalSportOptions = OnboardingEngine.additionalSportOptions(),
                selectedAdditionalSports = draft.additionalSports,
                canGoBack = OnboardingEngine.previousStep(step) != null,
                canProceed = OnboardingEngine.canProceed(step, draft),
                isOptionalStep = OnboardingEngine.isOptionalStep(step),
                summaryItems = listOf(
                    OnboardingSummaryItem("Основная цель", goalText, goalText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Опыт", experienceText, experienceText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Возраст", ageText, ageText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Вес тела", weightText, weightText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Формат / место", locationText, locationText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Оборудование", equipmentText, equipmentText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Тренировок в неделю", workoutsText, workoutsText == OnboardingEngine.UNSET_LABEL_RU),
                    OnboardingSummaryItem("Дополнительный спорт", sportsText, sportsText == OnboardingEngine.UNSET_LABEL_RU),
                ),
                isSubmitting = isSubmitting,
                errorMessage = errorMessage,
                transitionForward = transitionForward,
            )
        }

        private fun formatDecimalInput(value: Double): String {
            val rounded = kotlin.math.round(value * 10.0) / 10.0
            return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
        }
    }
}
