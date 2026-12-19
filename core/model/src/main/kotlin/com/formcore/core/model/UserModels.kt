package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserProfile(
    val name: String = "",
    val age: Int = 0,
    val heightCm: Int = 0,
    val weightKg: Double = 0.0,
    val fitnessGoal: String = "",
    val experienceLevel: String = "",
    val streakDays: Int = 0,
    val trainingExperienceMonths: Int? = null,
    val priorSports: List<SportType> = emptyList(),
    val avatarPath: String? = null,
)

@Serializable
data class WellbeingCheckin(
    val id: String,
    val date: String,
    val sleepHours: Double? = null,
    val fatigue: Int? = null,
    val soreness: Int? = null,
    val jointPain: Int? = null,
    val painByMuscle: Map<MuscleGroup, Int> = emptyMap(),
    val notes: String? = null,
    val createdAt: Long,
)

@Serializable
data class BodyMeasurement(
    val id: String,
    val date: String,
    val weightKg: Double? = null,
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
    val notes: String? = null,
    val createdAt: Long,
)

@Serializable
enum class AdaptiveRecommendationCategory {
    @SerialName("pain_or_severe_fatigue") PAIN_OR_SEVERE_FATIGUE,
    @SerialName("consecutive_low_wellbeing") CONSECUTIVE_LOW_WELLBEING,
    @SerialName("multi_sport_overload") MULTI_SPORT_OVERLOAD,
    @SerialName("non_training_fatigue") NON_TRAINING_FATIGUE,
}

@Serializable
enum class AdaptiveRecommendationSeverity {
    @SerialName("critical") CRITICAL,
    @SerialName("warning") WARNING,
    @SerialName("advisory") ADVISORY,
}

@Serializable
enum class AdaptiveRecommendationDecisionStatus {
    @SerialName("accepted") ACCEPTED,
    @SerialName("dismissed") DISMISSED,
}

@Serializable
data class AdaptiveRecommendationExerciseDiff(
    val programId: String,
    val programName: String,
    val dayId: String,
    val dayName: String,
    val exerciseIndex: Int,
    val exerciseName: String,
    val currentWeightKg: Double,
    val proposedWeightKg: Double,
)

@Serializable
enum class AdaptiveProposedActionKind {
    @SerialName("reduce_program_weights") REDUCE_PROGRAM_WEIGHTS,
    @SerialName("add_rest_day_note") ADD_REST_DAY_NOTE,
}

@Serializable
data class AdaptiveRecommendation(
    val id: String,
    val signature: String,
    val category: AdaptiveRecommendationCategory,
    val severity: AdaptiveRecommendationSeverity,
    val title: String,
    val explanation: String,
    val evidence: List<String> = emptyList(),
    val proposedChange: String,
    val proposedActionKind: AdaptiveProposedActionKind,
    val weightReductionRatio: Double? = null,
    val exerciseDiffs: List<AdaptiveRecommendationExerciseDiff> = emptyList(),
    val medicalNotice: String? = null,
    val requiresMedicalAttention: Boolean = false,
    val createdAt: Long,
)

@Serializable
data class AdaptiveRecommendationHistoryEntry(
    val id: String,
    val recommendationId: String,
    val signature: String,
    val category: AdaptiveRecommendationCategory,
    val severity: AdaptiveRecommendationSeverity,
    val title: String,
    val explanation: String,
    val evidence: List<String> = emptyList(),
    val proposedChange: String,
    val status: AdaptiveRecommendationDecisionStatus,
    val decidedAt: Long,
    val decidedDate: String,
    val appliedDetails: String? = null,
)

@Serializable
enum class ThemeMode {
    @SerialName("dark") DARK,
    @SerialName("light") LIGHT,
    @SerialName("system") SYSTEM,
}

@Serializable
enum class TextSizeMode {
    @SerialName("compact") COMPACT,
    @SerialName("normal") NORMAL,
    @SerialName("large") LARGE,
}

@Serializable
enum class AccentColorMode {
    @SerialName("emerald") EMERALD,
    @SerialName("mint") MINT,
    @SerialName("amber") AMBER,
}

@Serializable
enum class AnimationMode {
    @SerialName("full") FULL,
    @SerialName("reduced") REDUCED,
    @SerialName("off") OFF,
}

@Serializable
enum class WeightUnit {
    @SerialName("kg") KG,
    @SerialName("lbs") LBS,
}

@Serializable
data class AppSettings(
    val theme: ThemeMode = ThemeMode.DARK,
    val textSize: TextSizeMode = TextSizeMode.NORMAL,
    val accentColor: AccentColorMode = AccentColorMode.EMERALD,
    val animationMode: AnimationMode = AnimationMode.FULL,
    val reducedMotion: Boolean = false,
    val refreshRateHz: Int = 0,
    val notificationsEnabled: Boolean = true,
    val workoutReminders: Boolean = true,
    val scheduledActivityReminders: Boolean = true,
    val reminderTime: String = "18:00",
    val weightUnit: WeightUnit = WeightUnit.KG,
    val autoRestTimer: Boolean = true,
    val defaultRestSeconds: Int = 90,
    val vibrateOnTimerEnd: Boolean = true,
    val soundOnTimerEnd: Boolean = true,
    val autoAdvanceSet: Boolean = true,
    val compoundWeightStepKg: Double = 2.5,
    val isolationWeightStepKg: Double = 1.25,
)
