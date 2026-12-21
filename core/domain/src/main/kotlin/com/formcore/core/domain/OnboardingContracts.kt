package com.formcore.core.domain

import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.SportDefinition
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface OnboardingRepository {
    val launchState: Flow<OnboardingLaunchState>
    suspend fun saveDraft(draft: OnboardingDraft): Result<Unit>
    suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit>
    suspend fun reopenOnboarding(): Result<Unit>
}

data class ExistingUserSignals(
    val profile: UserProfile? = null,
    val parameters: UserFitnessParameters? = null,
    val equipmentList: List<EquipmentItem> = emptyList(),
    val hasWorkoutHistory: Boolean = false,
    val hasSportHistory: Boolean = false,
    val hasPrograms: Boolean = false,
    val hasWellbeingCheckins: Boolean = false,
    val hasBodyMeasurements: Boolean = false,
    val hasCustomExercises: Boolean = false,
    val hasCustomActivityDays: Boolean = false,
    val hasScheduledActivities: Boolean = false,
    val hasActiveDirection: Boolean = false,
    val hasProgramPlans: Boolean = false,
)

object OnboardingEngine {

    const val UNSET_LABEL_RU = "Не указано"
    const val MIN_WORKOUTS_PER_WEEK = 2
    const val MAX_WORKOUTS_PER_WEEK = 6
    const val RECOMMENDED_GENERATOR_MAX_WORKOUTS_PER_WEEK = 5
    const val MIN_AGE_YEARS = 10
    const val MAX_AGE_YEARS = 90
    const val CHILD_MAX_AGE_YEARS = 13
    const val MINOR_AGE_THRESHOLD = 18
    const val MIN_WEIGHT_KG = 35.0
    const val MAX_WEIGHT_KG = 250.0
    const val CHILD_AGE_NOTICE_RU =
        "Программы рассчитаны на взрослых. Для детей до 14 лет лучше советоваться с тренером или врачом."
    const val MINOR_NOTICE_RU =
        "Для возраста младше 18 лет коэффициенты восстановления для подростков не применяются, приложение не даёт медицинских рекомендаций."

    val WORKOUT_FREQUENCY_OPTIONS: List<Int> = (MIN_WORKOUTS_PER_WEEK..MAX_WORKOUTS_PER_WEEK).toList()

    private val STEP_ORDER: List<OnboardingStepId> = OnboardingStepId.entries

    private val GYM_EQUIPMENT_ORDER: List<EquipmentCategory> = listOf(
        EquipmentCategory.BARBELL,
        EquipmentCategory.DUMBBELLS_ADJUSTABLE,
        EquipmentCategory.DUMBBELLS_FIXED,
        EquipmentCategory.GYM_MACHINES,
        EquipmentCategory.BENCH,
        EquipmentCategory.PULLUP_BAR,
        EquipmentCategory.DIP_BARS,
        EquipmentCategory.KETTLEBELLS,
        EquipmentCategory.RESISTANCE_BANDS,
        EquipmentCategory.JUMP_ROPE,
        EquipmentCategory.BODYWEIGHT,
        EquipmentCategory.OTHER,
    )

    private val HOME_EQUIPMENT_ORDER: List<EquipmentCategory> = listOf(
        EquipmentCategory.BODYWEIGHT,
        EquipmentCategory.DUMBBELLS_ADJUSTABLE,
        EquipmentCategory.DUMBBELLS_FIXED,
        EquipmentCategory.PULLUP_BAR,
        EquipmentCategory.DIP_BARS,
        EquipmentCategory.BENCH,
        EquipmentCategory.RESISTANCE_BANDS,
        EquipmentCategory.KETTLEBELLS,
        EquipmentCategory.BARBELL,
        EquipmentCategory.JUMP_ROPE,
        EquipmentCategory.OTHER,
    )

    private val OUTDOOR_EQUIPMENT_ORDER: List<EquipmentCategory> = listOf(
        EquipmentCategory.BODYWEIGHT,
        EquipmentCategory.PULLUP_BAR,
        EquipmentCategory.DIP_BARS,
        EquipmentCategory.RESISTANCE_BANDS,
        EquipmentCategory.KETTLEBELLS,
        EquipmentCategory.JUMP_ROPE,
        EquipmentCategory.OTHER,
    )

    private val MIXED_EQUIPMENT_ORDER: List<EquipmentCategory> = listOf(
        EquipmentCategory.BODYWEIGHT,
        EquipmentCategory.DUMBBELLS_ADJUSTABLE,
        EquipmentCategory.BARBELL,
        EquipmentCategory.GYM_MACHINES,
        EquipmentCategory.BENCH,
        EquipmentCategory.PULLUP_BAR,
        EquipmentCategory.DIP_BARS,
        EquipmentCategory.RESISTANCE_BANDS,
        EquipmentCategory.KETTLEBELLS,
        EquipmentCategory.DUMBBELLS_FIXED,
        EquipmentCategory.JUMP_ROPE,
        EquipmentCategory.OTHER,
    )

    fun totalSteps(): Int = STEP_ORDER.size

    fun stepIndex(step: OnboardingStepId): Int = STEP_ORDER.indexOf(step).coerceAtLeast(0)

    fun stepProgressFraction(step: OnboardingStepId): Float =
        (stepIndex(step) + 1).toFloat() / totalSteps().toFloat()

    fun isOptionalStep(step: OnboardingStepId): Boolean = when (step) {
        OnboardingStepId.AGE,
        OnboardingStepId.WEIGHT,
        OnboardingStepId.EQUIPMENT,
        OnboardingStepId.WORKOUTS_PER_WEEK,
        OnboardingStepId.ADDITIONAL_SPORTS,
        -> true
        else -> false
    }

    fun nextStep(current: OnboardingStepId): OnboardingStepId? {
        val idx = STEP_ORDER.indexOf(current)
        return STEP_ORDER.getOrNull(idx + 1)
    }

    fun previousStep(current: OnboardingStepId): OnboardingStepId? {
        val idx = STEP_ORDER.indexOf(current)
        return if (idx > 0) STEP_ORDER[idx - 1] else null
    }

    fun canProceed(step: OnboardingStepId, draft: OnboardingDraft): Boolean = when (step) {
        OnboardingStepId.WELCOME -> true
        OnboardingStepId.GOAL -> draft.goal != null
        OnboardingStepId.EXPERIENCE -> draft.experience != null
        OnboardingStepId.AGE -> sanitizeAgeYears(draft.ageYears) != null
        OnboardingStepId.WEIGHT -> sanitizeWeightKg(draft.weightKg) != null
        OnboardingStepId.LOCATION -> draft.location != null
        OnboardingStepId.EQUIPMENT -> draft.selectedEquipment.isNotEmpty()
        OnboardingStepId.WORKOUTS_PER_WEEK -> draft.workoutsPerWeek != null && draft.workoutsPerWeek in 1..7
        OnboardingStepId.ADDITIONAL_SPORTS -> draft.additionalSports.isNotEmpty() || draft.sportsSelectionTouched
        OnboardingStepId.SUMMARY -> true
    }

    fun sanitizeAgeYears(age: Int?): Int? =
        age?.takeIf { it in MIN_AGE_YEARS..MAX_AGE_YEARS }

    fun sanitizeWeightKg(weightKg: Double?): Double? =
        weightKg?.takeIf { it.isFinite() && it in MIN_WEIGHT_KG..MAX_WEIGHT_KG }

    fun isChildAge(age: Int?): Boolean =
        age != null && age in MIN_AGE_YEARS..CHILD_MAX_AGE_YEARS

    fun isMinorAge(age: Int?): Boolean =
        age != null && age in MIN_AGE_YEARS until MINOR_AGE_THRESHOLD

    fun parseAgeInput(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        return sanitizeAgeYears(trimmed.toIntOrNull())
    }

    fun parseWeightInput(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        return sanitizeWeightKg(normalized.toDoubleOrNull())
    }

    fun resolveTrainingGoal(raw: String?): TrainingGoal? {
        TrainingGoal.fromRawKey(raw)?.let { return it }
        val norm = raw.orEmpty().trim().lowercase().replace('ё', 'е')
        if (norm.isEmpty()) return null
        return when {
            norm.contains("спорт") || norm.contains("результ") || norm.contains("взрыв") || norm.contains("мощн") || norm.contains("атлет") ->
                TrainingGoal.ATHLETIC_PERFORMANCE
            norm.contains("сил") ->
                TrainingGoal.STRENGTH
            norm.contains("выносл") || norm.contains("рельеф") || norm.contains("похуд") || norm.contains("кардио") ->
                TrainingGoal.ENDURANCE
            norm.contains("общ") || norm.contains("офп") || norm.contains("форм") || norm.contains("здоров") ->
                TrainingGoal.GENERAL_FITNESS
            else -> null
        }
    }

    fun displayGoalRu(goal: TrainingGoal): String = when (goal) {
        TrainingGoal.STRENGTH -> "Сила"
        TrainingGoal.ENDURANCE -> "Выносливость"
        TrainingGoal.ATHLETIC_PERFORMANCE -> "Спортивные результаты"
        TrainingGoal.GENERAL_FITNESS -> "Общая физическая форма"
    }

    fun displayGoalRu(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.isEmpty()) return UNSET_LABEL_RU
        return resolveTrainingGoal(trimmed)?.let(::displayGoalRu) ?: trimmed
    }

    fun goalDescriptionRu(goal: TrainingGoal): String = when (goal) {
        TrainingGoal.STRENGTH -> "Рост максимальной силы, базовые движения и прогрессия рабочих весов"
        TrainingGoal.ENDURANCE -> "Силовая и функциональная выносливость, высокий рабочий темп"
        TrainingGoal.ATHLETIC_PERFORMANCE -> "Мощность, взрывная сила и поддержка профильного вида спорта"
        TrainingGoal.GENERAL_FITNESS -> "Сбалансированное развитие всех групп мышц, тонус и здоровье"
    }

    fun resolveTrainingExperience(raw: String?): TrainingExperience? {
        TrainingExperience.fromRawKey(raw)?.let { return it }
        val norm = raw.orEmpty().trim().lowercase().replace('ё', 'е')
        if (norm.isEmpty()) return null
        return when {
            norm.contains("начин") || norm.contains("нович") || norm.contains("begin") ->
                TrainingExperience.BEGINNER
            norm.contains("опыт") || norm.contains("продвин") || norm.contains("adv") || norm.contains("эксп") ->
                TrainingExperience.ADVANCED
            norm.contains("продолж") || norm.contains("средн") || norm.contains("interm") ->
                TrainingExperience.INTERMEDIATE
            else -> null
        }
    }

    fun displayExperienceRu(experience: TrainingExperience): String = when (experience) {
        TrainingExperience.BEGINNER -> "Начинающий"
        TrainingExperience.INTERMEDIATE -> "Продолжающий"
        TrainingExperience.ADVANCED -> "Опытный"
    }

    fun displayExperienceRu(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.isEmpty()) return UNSET_LABEL_RU
        return resolveTrainingExperience(trimmed)?.let(::displayExperienceRu) ?: trimmed
    }

    fun experienceDescriptionRu(experience: TrainingExperience): String = when (experience) {
        TrainingExperience.BEGINNER -> "До 6 месяцев регулярных силовых тренировок или возвращение после перерыва"
        TrainingExperience.INTERMEDIATE -> "От 6 месяцев до 2–3 лет системной работы с отягощениями"
        TrainingExperience.ADVANCED -> "От 3 лет стабильных тренировок, уверенная техника базовых движений"
    }

    fun resolveTrainingLocation(raw: String?): TrainingLocation? {
        TrainingLocation.fromRawKey(raw)?.let { return it }
        val norm = raw.orEmpty().trim().lowercase().replace('ё', 'е')
        if (norm.isEmpty()) return null
        return when {
            norm.contains("смеш") || norm == "mixed" -> TrainingLocation.MIXED
            norm.contains("улиц") || norm == "outdoor" -> TrainingLocation.OUTDOOR
            norm.contains("дом") || norm == "home" -> TrainingLocation.HOME
            norm.contains("зал") || norm == "gym" -> TrainingLocation.GYM
            else -> null
        }
    }

    fun displayLocationRu(location: TrainingLocation): String = when (location) {
        TrainingLocation.HOME -> "Дом"
        TrainingLocation.GYM -> "Зал"
        TrainingLocation.OUTDOOR -> "Улица"
        TrainingLocation.MIXED -> "Смешанный формат"
    }

    fun displayLocationRu(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.isEmpty()) return UNSET_LABEL_RU
        return resolveTrainingLocation(trimmed)?.let(::displayLocationRu) ?: trimmed
    }

    fun locationDescriptionRu(location: TrainingLocation): String = when (location) {
        TrainingLocation.HOME -> "Домашний инвентарь и упражнения с собственным весом"
        TrainingLocation.GYM -> "Полный доступ к штангам, гантелям и тренажёрам зала"
        TrainingLocation.OUTDOOR -> "Воркаут-площадка: турник, брусья и функциональный тренинг"
        TrainingLocation.MIXED -> "Чередование тренировок в зале, дома и на улице"
    }

    fun equipmentForLocation(location: TrainingLocation?): List<EquipmentItem> {
        val byId = DEFAULT_EQUIPMENT_LIST.associateBy { it.id }
        val order = when (location) {
            TrainingLocation.GYM -> GYM_EQUIPMENT_ORDER
            TrainingLocation.HOME -> HOME_EQUIPMENT_ORDER
            TrainingLocation.OUTDOOR -> OUTDOOR_EQUIPMENT_ORDER
            TrainingLocation.MIXED, null -> MIXED_EQUIPMENT_ORDER
        }
        return order.mapNotNull { byId[it] }
    }

    fun sanitizeEquipmentForLocation(
        selected: Set<EquipmentCategory>,
        location: TrainingLocation?,
    ): Set<EquipmentCategory> {
        val allowedIds = equipmentForLocation(location).map { it.id }.toSet()
        return selected.filter { it in allowedIds }.toSet()
    }

    fun additionalSportOptions(): List<SportDefinition> =
        SportType.entries
            .filter { it != SportType.STRENGTH && it != SportType.REST }
            .map { SportDefinitions.of(it) }

    fun sanitizeAdditionalSports(sports: Set<SportType>): Set<SportType> =
        sports.filter { it != SportType.STRENGTH && it != SportType.REST }.toSet()

    fun toEquipmentItems(draft: OnboardingDraft): List<EquipmentItem> {
        val allowedSelected = sanitizeEquipmentForLocation(draft.selectedEquipment, draft.location)
        val hasSelection = allowedSelected.isNotEmpty()
        return DEFAULT_EQUIPMENT_LIST.map { def ->
            val isSelected = def.id in allowedSelected
            def.copy(
                selected = isSelected,
                owned = if (hasSelection) isSelected else null,
            )
        }
    }

    fun hasExistingUserData(signals: ExistingUserSignals): Boolean {
        val profile = signals.profile
        val hasProfileData = profile != null && (
            profile.name.isNotBlank() ||
                profile.age > 0 ||
                profile.heightCm > 0 ||
                profile.weightKg > 0.0 ||
                profile.fitnessGoal.isNotBlank() ||
                profile.experienceLevel.isNotBlank() ||
                profile.trainingExperienceMonths != null ||
                profile.priorSports.isNotEmpty()
            )
        if (hasProfileData) return true

        val params = signals.parameters
        val hasParamData = params != null && (
            params.goal.isNotBlank() ||
                params.level.isNotBlank() ||
                params.location.isNotBlank() ||
                params.daysPerWeek > 0 ||
                params.durationMinutes > 0 ||
                params.availableDays.isNotEmpty() ||
                params.preferredMuscles.isNotEmpty() ||
                params.excludedExercises.isNotEmpty() ||
                params.healthRestrictions.isNotEmpty() ||
                !params.notes.isNullOrBlank() ||
                params.trainingExperienceMonths != null ||
                params.priorSports.isNotEmpty()
            )
        if (hasParamData) return true

        if (signals.equipmentList.any { it.selected || it.owned == true }) return true

        return signals.hasWorkoutHistory ||
            signals.hasSportHistory ||
            signals.hasPrograms ||
            signals.hasWellbeingCheckins ||
            signals.hasBodyMeasurements ||
            signals.hasCustomExercises ||
            signals.hasCustomActivityDays ||
            signals.hasScheduledActivities ||
            signals.hasActiveDirection ||
            signals.hasProgramPlans
    }

    fun formatWorkoutsPerWeekRu(daysPerWeek: Int?): String = when {
        daysPerWeek == null || daysPerWeek <= 0 -> UNSET_LABEL_RU
        daysPerWeek == 1 -> "1 тренировка в неделю"
        daysPerWeek in 2..4 -> "$daysPerWeek тренировки в неделю"
        else -> "$daysPerWeek тренировок в неделю"
    }

    fun formatEquipmentSummaryRu(selected: Set<EquipmentCategory>): String {
        if (selected.isEmpty()) return UNSET_LABEL_RU
        val namesById = DEFAULT_EQUIPMENT_LIST.associate { it.id to it.name }
        return selected.mapNotNull { namesById[it] }.joinToString(", ").ifBlank { UNSET_LABEL_RU }
    }

    fun formatAdditionalSportsRu(sports: Collection<SportType>): String {
        val clean = sanitizeAdditionalSports(sports.toSet())
        if (clean.isEmpty()) return UNSET_LABEL_RU
        return clean.joinToString(", ") { SportDefinitions.of(it).nameRu }
    }

    fun formatAgeRu(age: Int?): String {
        val valid = sanitizeAgeYears(age) ?: return UNSET_LABEL_RU
        val mod100 = valid % 100
        val mod10 = valid % 10
        val suffix = when {
            mod100 in 11..14 -> "лет"
            mod10 == 1 -> "год"
            mod10 in 2..4 -> "года"
            else -> "лет"
        }
        return "$valid $suffix"
    }

    fun formatWeightKgRu(weightKg: Double?): String {
        val valid = sanitizeWeightKg(weightKg) ?: return UNSET_LABEL_RU
        val rounded = kotlin.math.round(valid * 10.0) / 10.0
        val text = if (rounded % 1.0 == 0.0) {
            rounded.toInt().toString()
        } else {
            rounded.toString()
        }
        return "$text кг"
    }
}
