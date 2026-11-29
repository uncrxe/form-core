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
        labelRu = "Волнообразная (DUP)",
        descriptionRu = "Чередование тяжёлых, объёмных и скоростных/средних стимулов по неделям для обхода плато.",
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
data class PeriodizationConfig(
    val type: PeriodizationType = PeriodizationType.LINEAR,
    val cycleWeeks: Int = 6,
    val deloadEveryWeeks: Int = 4,
    val currentWeek: Int = 1,
    val startDateIso: String? = null,
    val intensityWavePercent: Int = 5,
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
)
