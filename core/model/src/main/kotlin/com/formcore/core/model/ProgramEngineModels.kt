package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ProgramType(
    val labelRu: String,
    val goalQueryRu: String,
    val shortSummaryRu: String,
    val defaultRepMin: Int,
    val defaultRepMax: Int,
    val defaultRestSeconds: Int,
) {
    @SerialName("strength")
    STRENGTH(
        labelRu = "Сила",
        goalQueryRu = "Сила и базовые показатели",
        shortSummaryRu = "Низкие повторы (3–6), высокий рабочий вес, длинный отдых 150–180 с",
        defaultRepMin = 3,
        defaultRepMax = 6,
        defaultRestSeconds = 150,
    ),

    @SerialName("hypertrophy")
    HYPERTROPHY(
        labelRu = "Гипертрофия",
        goalQueryRu = "Развитие мышц",
        shortSummaryRu = "Умеренные повторы (8–12), контролируемый объём, отдых 90 с",
        defaultRepMin = 8,
        defaultRepMax = 12,
        defaultRestSeconds = 90,
    ),

    @SerialName("endurance")
    ENDURANCE(
        labelRu = "Выносливость",
        goalQueryRu = "Выносливость и жиросжигание",
        shortSummaryRu = "Высокие повторы (14–20), высокая плотность, короткий отдых 45–60 с",
        defaultRepMin = 14,
        defaultRepMax = 20,
        defaultRestSeconds = 60,
    ),

    @SerialName("gpp")
    GPP(
        labelRu = "ОФП",
        goalQueryRu = "ОФП и функциональность",
        shortSummaryRu = "Сбалансированная база (10–15 повторов), кор, стабильность и мобильность",
        defaultRepMin = 10,
        defaultRepMax = 15,
        defaultRestSeconds = 75,
    ),

    @SerialName("explosive_power")
    EXPLOSIVE_POWER(
        labelRu = "Взрывная сила",
        goalQueryRu = "Взрывная сила и мощность",
        shortSummaryRu = "Взрывной темп (3–5 повторов), максимальная скорость подъёма без отказа, отдых 150–180 с",
        defaultRepMin = 3,
        defaultRepMax = 5,
        defaultRestSeconds = 150,
    ),
}

@Serializable
enum class WeekLoadTier(
    val labelRu: String,
    val shortCode: String,
) {
    @SerialName("heavy")
    HEAVY("Тяжёлая", "Т"),

    @SerialName("medium")
    MEDIUM("Средняя", "С"),

    @SerialName("light")
    LIGHT("Лёгкая", "Л"),

    @SerialName("deload")
    DELOAD("Разгрузка", "Р"),
}

@Serializable
enum class PeriodizationType(
    val labelRu: String,
    val descriptionRu: String,
) {
    @SerialName("none")
    NONE(
        labelRu = "Базовая (ровная)",
        descriptionRu = "Стабильный объём и интенсивность без волновых сдвигов между неделями.",
    ),

    @SerialName("linear")
    LINEAR(
        labelRu = "Линейная",
        descriptionRu = "Плавный рост интенсивности и рабочего веса от недели к неделе со снижением повторов и разгрузкой.",
    ),

    @SerialName("undulating")
    UNDULATING(
        labelRu = "Волнообразная",
        descriptionRu = "Автоматическое чередование тяжёлых, средних, лёгких и разгрузочных недель под цель, восстановление и спорт-нагрузку.",
    ),

    @SerialName("block")
    BLOCK(
        labelRu = "Блоковая",
        descriptionRu = "Фазы: Накопление объёма → Интенсификация веса → Реализация пика → Разгрузка (Deload).",
    ),
}

@Serializable
enum class ProgressionStrategy(
    val labelRu: String,
    val descriptionRu: String,
) {
    @SerialName("double_progression")
    DOUBLE_PROGRESSION(
        labelRu = "Двойная прогрессия",
        descriptionRu = "Сначала увеличивайте повторы до верхней границы диапазона, затем повышайте вес и возвращайтесь к минимуму.",
    ),

    @SerialName("linear_weight")
    LINEAR_WEIGHT(
        labelRu = "Линейный шаг веса",
        descriptionRu = "После уверенного выполнения всех подходов вес повышается на шаг инвентаря (обычно +2.5 кг).",
    ),

    @SerialName("wave_percent")
    WAVE_PERCENT(
        labelRu = "Волновая по %",
        descriptionRu = "Целевые веса и повторы адаптируются по коэффициенту текущей недели мезоцикла.",
    ),

    @SerialName("bodyweight_rep_pr")
    BODYWEIGHT_REP_PR(
        labelRu = "Повторы / отягощение",
        descriptionRu = "Прирост повторений в подходах для работы с собственным весом или плавный шаг доп. веса.",
    ),
}

@Serializable
enum class MesocyclePhase(val labelRu: String) {
    @SerialName("accumulation")
    ACCUMULATION("Накопление"),

    @SerialName("intensification")
    INTENSIFICATION("Интенсификация"),

    @SerialName("realization")
    REALIZATION("Пик / Реализация"),

    @SerialName("deload")
    DELOAD("Разгрузка (Deload)"),

    @SerialName("steady")
    STEADY("Базовая"),
}

@Serializable
data class PeriodizationContextFactors(
    val ageYears: Int? = null,
    val experienceTierLabelRu: String = "Средний",
    val experienceMonths: Int? = null,
    val sportLoad7dUnits: Int = 0,
    val sportLoadLevelRu: String = "Низкая",
    val recoveryScore: Int = 80,
    val recoveryStatusRu: String = "Хорошее",
    val progressScore: Int = 50,
    val adherencePercent: Int = 100,
    val adaptiveIntensityDelta: Double = 0.0,
    val adaptiveVolumeDelta: Double = 0.0,
    val earlyDeloadRecommended: Boolean = false,
    val summaryReasonsRu: List<String> = emptyList(),
)

@Serializable
data class CycleResultSummary(
    val cycleNumber: Int,
    val startDateIso: String,
    val endDateIso: String,
    val programType: ProgramType,
    val plannedWeeks: Int,
    val completedWorkouts: Int,
    val scheduledWorkouts: Int,
    val adherencePercent: Int,
    val totalVolumeKg: Double = 0.0,
    val personalRecordsCount: Int = 0,
    val progressedExercisesCount: Int = 0,
    val heldExercisesCount: Int = 0,
    val avgSessionRir: Double? = null,
    val avgWellbeingScore: Double? = null,
    val sportLoadUnitsTotal: Int = 0,
    val recoveryScore: Int = 80,
    val outcomeLabelRu: String,
    val nextCycleAdjustmentsRu: List<String> = emptyList(),
)

@Serializable
data class PeriodizationConfig(
    val type: PeriodizationType = PeriodizationType.UNDULATING,
    val cycleWeeks: Int = 6,
    val deloadEveryWeeks: Int = 6,
    val currentWeek: Int = 1,
    val startDateIso: String? = null,
    val intensityWavePercent: Int = 5,
    val cycleNumber: Int = 1,
    val autoAdvanceCycles: Boolean = true,
)

@Serializable
data class ProgressionConfig(
    val strategy: ProgressionStrategy = ProgressionStrategy.DOUBLE_PROGRESSION,
    val defaultWeightStepKg: Double = 2.5,
    val bodyweightAddStepKg: Double = 2.5,
    val repsStep: Int = 1,
    val targetRirMin: Int = 1,
    val targetRirMax: Int = 3,
    val autoApplyBodyweightExternalLoad: Boolean = true,
)

@Serializable
data class ProgramEnginePlan(
    val programId: String,
    val programType: ProgramType = ProgramType.HYPERTROPHY,
    val periodization: PeriodizationConfig = PeriodizationConfig(),
    val progression: ProgressionConfig = ProgressionConfig(),
    val scheduledWeekdays: List<Int> = emptyList(), // 0 = Mon .. 6 = Sun
    val lastAppliedWeek: Int? = null,
    val updatedAtMs: Long = 0L,
    val lastCycleEvaluation: CycleResultSummary? = null,
    val cycleHistory: List<CycleResultSummary> = emptyList(),
    val lastAdaptationFactors: PeriodizationContextFactors? = null,
)
