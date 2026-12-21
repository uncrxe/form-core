package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class TrainingGoal(val rawKey: String) {
    @SerialName("strength") STRENGTH("strength"),
    @SerialName("endurance") ENDURANCE("endurance"),
    @SerialName("athletic_performance") ATHLETIC_PERFORMANCE("athletic_performance"),
    @SerialName("general_fitness") GENERAL_FITNESS("general_fitness");

    companion object {
        fun fromRawKey(raw: String?): TrainingGoal? =
            entries.firstOrNull { it.rawKey.equals(raw?.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class TrainingExperience(val rawKey: String) {
    @SerialName("beginner") BEGINNER("beginner"),
    @SerialName("intermediate") INTERMEDIATE("intermediate"),
    @SerialName("advanced") ADVANCED("advanced");

    companion object {
        fun fromRawKey(raw: String?): TrainingExperience? =
            entries.firstOrNull { it.rawKey.equals(raw?.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class TrainingLocation(val rawKey: String) {
    @SerialName("home") HOME("home"),
    @SerialName("gym") GYM("gym"),
    @SerialName("outdoor") OUTDOOR("outdoor"),
    @SerialName("mixed") MIXED("mixed");

    companion object {
        fun fromRawKey(raw: String?): TrainingLocation? =
            entries.firstOrNull { it.rawKey.equals(raw?.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class OnboardingStepId {
    WELCOME,
    GOAL,
    EXPERIENCE,
    AGE,
    WEIGHT,
    LOCATION,
    EQUIPMENT,
    WORKOUTS_PER_WEEK,
    ADDITIONAL_SPORTS,
    SUMMARY,
}

@Serializable
data class OnboardingDraft(
    val currentStep: OnboardingStepId = OnboardingStepId.WELCOME,
    val goal: TrainingGoal? = null,
    val experience: TrainingExperience? = null,
    val ageYears: Int? = null,
    val weightKg: Double? = null,
    val location: TrainingLocation? = null,
    val selectedEquipment: Set<EquipmentCategory> = emptySet(),
    val equipmentSelectionTouched: Boolean = false,
    val workoutsPerWeek: Int? = null,
    val additionalSports: Set<SportType> = emptySet(),
    val sportsSelectionTouched: Boolean = false,
)

sealed interface OnboardingLaunchState {
    data object Loading : OnboardingLaunchState
    data class Required(val draft: OnboardingDraft = OnboardingDraft()) : OnboardingLaunchState
    data object Completed : OnboardingLaunchState
}
