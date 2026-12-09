package com.formcore.core.domain

/**
 * Централизованная конфигурация расчётного калькулятора прогрессии.
 * Все числовые параметры, эмпирические пороги и справочные таблицы (1ПМ, RPE/%1ПМ)
 * вынесены сюда с явным пояснением. Значения являются настраиваемыми расчётными оценками.
 */
object ProgressionCalculatorConfig {

    /** Допустимые границы входных параметров цикла. */
    object Bounds {
        const val MIN_DURATION_WEEKS = 4
        const val MAX_DURATION_WEEKS = 24
        const val MIN_WORKOUTS_PER_WEEK = 2
        const val MAX_WORKOUTS_PER_WEEK = 6
        const val MIN_WEIGHT_STEP_KG = 0.25
        const val MAX_WEIGHT_STEP_KG = 20.0
        const val WEIGHT_STEP_GRANULARITY_KG = 0.25
        const val DEFAULT_WEIGHT_STEP_KG = 2.5
        const val MIN_SETS = 1
        const val MAX_SETS = 12
        const val MIN_REPS = 1
        const val MAX_REPS = 30
    }

    /**
     * Параметры оценки 1ПМ по опубликованным формулам:
     * - Epley (1985): 1RM = w * (1 + r / 30) — используется через [CoreMath.estimateEpley1RM] для 1..10 повт.
     * - Brzycki (1993): 1RM = w * 36 / (37 - r) — используется как сравнительная проверка и при оценке >10 повт.
     * Все значения помечаются пользователю как расчётная «оценка».
     */
    object OneRmEstimation {
        const val EPLEY_DIVISOR = 30.0
        const val BRZYCKI_NUMERATOR = 36.0
        const val BRZYCKI_BASE = 37.0
        const val MAX_RELIABLE_REPS_FOR_1RM = TrainingEngineConfig.Epley.MAX_RELIABLE_REPS // 10
        const val BRZYCKI_MAX_SAFE_REPS = 15
        /** Консервативный предел поправочного делителя для очень многоповторных подходов (>15 повт.). */
        const val HIGH_REP_DAMPING_FACTOR = 0.022
    }

    /**
     * Таблица зависимости % от 1ПМ от числа повторений (1..12) и RPE (6.0..10.0)
     * на основе опубликованной шкалы M. Tuchscherer / E. Helms (оценка).
     * Ключ пары: (reps, rpeRoundedToHalf) -> доля 1ПМ (например, 0.86 = 86% 1ПМ).
     * Для промежуточных значений используется линейная интерполяция по таблице.
     */
    object RpePercentTable {
        /** Базовые проценты при RPE 10 (предельный подход до отказа) для 1..12 повторений (оценка). */
        val MAX_PERCENT_BY_REPS: Map<Int, Double> = mapOf(
            1 to 1.000,
            2 to 0.955,
            3 to 0.922,
            4 to 0.892,
            5 to 0.863,
            6 to 0.837,
            7 to 0.811,
            8 to 0.786,
            9 to 0.762,
            10 to 0.739,
            11 to 0.717,
            12 to 0.695,
        )

        /** Снижение % от 1ПМ за каждую единицу RIR (повторений в запасе, RIR = 10 - RPE) (оценка). */
        const val PERCENT_DROP_PER_RIR = 0.028

        /** Поправка за каждый дополнительный повтор сверх 12 (оценка). */
        const val PERCENT_DROP_PER_EXTRA_REP = 0.018

        /** Минимальная и максимальная допустимая доля 1ПМ при обратном пересчёте. */
        const val MIN_INTENSITY_RATIO = 0.45
        const val MAX_INTENSITY_RATIO = 1.00
    }

    /**
     * Пороги валидации противоречий во входных данных.
     */
    object ValidationThresholds {
        /** Минимально правдоподобная интенсивность рабочего подхода (% от 1ПМ) с учётом числа повторений. */
        const val MIN_EXPECTED_WORKING_RATIO_TOLERANCE = 0.08
        /** Максимально правдоподобный перебор интенсивности рабочего подхода сверх табличного RPE 10 (% от 1ПМ). */
        const val MAX_EXPECTED_WORKING_RATIO_EXCESS = 0.05
        /** Расхождение между указанным 1ПМ и оценкой по рабочему весу (доля), требующее предупреждения. */
        const val ONE_RM_DISCREPANCY_WARNING_RATIO = 0.14
        /** Порог высокого числа повторений в одном подходе для оценки 1ПМ. */
        const val HIGH_REPS_1RM_UNCERTAINTY_THRESHOLD = 10
        /** Порог большого разового объёма подсобного упражнения (подходы * повторы), при котором выдаётся предупреждение. */
        const val HIGH_ACCESSORY_REPS_VOLUME_THRESHOLD = 40
        /** Максимум рабочих подходов за неделю для одного упражнения без риска перетренированности. */
        const val HIGH_WEEKLY_SETS_THRESHOLD = 22
    }

    /**
     * Параметры расчёта темпа силового прогресса и оценки выполнимости цели (Пауэрлифтинг).
     * Темпы выражены как ориентировочная средняя прибавка 1ПМ в процентах в месяц (~4 недели)
     * при адекватном восстановлении и регулярности (настраиваемая оценка, результат не гарантируется).
     */
    object PowerliftingRates {
        /** Оценка месячной (% за 4 нед.) прибавки 1ПМ по стажу на базовой частоте (3 трен./нед.). */
        const val BEGINNER_MONTHLY_GAIN_RATE = 0.045       // ~4.5% за 4 недели
        const val INTERMEDIATE_MONTHLY_GAIN_RATE = 0.022   // ~2.2% за 4 недели
        const val ADVANCED_MONTHLY_GAIN_RATE = 0.010       // ~1.0% за 4 недели

        /** Коэффициент адаптации от частоты тренировок (тренировок в неделю). */
        val FREQUENCY_MULTIPLIER: Map<Int, Double> = mapOf(
            2 to 0.78,
            3 to 1.00,
            4 to 1.14,
            5 to 1.22,
            6 to 1.25,
        )

        /** Замедление темпа при длинных циклах (>12 недель) из-за закона убывающей отдачи. */
        const val DIMINISHING_RETURNS_WEEK_PIVOT = 12.0
        const val DIMINISHING_RETURNS_TAIL_FACTOR = 0.80

        /** Пороги оценки выполнимости относительно расчётного достижимого прироста (goalDelta / achievableDelta). */
        const val FEASIBILITY_REALISTIC_MAX_RATIO = 1.05
        const val FEASIBILITY_AMBITIOUS_MAX_RATIO = 1.45

        /** Если стаж не ниже среднего или срок >= 10 недель, «Авто» выбирает волновую периодизацию. */
        const val AUTO_UNDULATING_MIN_WEEKS = 10
    }

    /**
     * Фазы, разгрузки и подводка в режиме Пауэрлифтинг.
     */
    object PowerliftingPeriodization {
        /** Интервал плановой разгрузки (включая её саму) по стажу, в неделях. */
        const val DELOAD_EVERY_BEGINNER = 6
        const val DELOAD_EVERY_INTERMEDIATE = 4
        const val DELOAD_EVERY_ADVANCED = 4

        /** Коэффициенты разгрузочной недели. */
        const val DELOAD_INTENSITY_FACTOR = 0.78
        const val DELOAD_VOLUME_FACTOR = 0.55
        const val DELOAD_RPE = 5.5
        const val DELOAD_RIR = 4

        /** Параметры подводки (taper) перед проходкой. */
        const val MIN_WEEKS_FOR_FULL_TAPER = 8
        const val TAPER_PRE_PEAK_INTENSITY_RATIO = 0.90
        const val TAPER_PEAK_INTENSITY_RATIO = 0.94
        const val CHECKPOINT_TEST_RPE = 9.5
        const val CHECKPOINT_TEST_RIR = 0

        /** Базовый диапазон интенсивности (% от 1ПМ) линейного мезоцикла: старт -> пик. */
        const val LINEAR_START_INTENSITY = 0.72
        const val LINEAR_END_INTENSITY = 0.92

        /** Волны интенсивности в волновой схеме (тяжёлая / средняя / лёгкая-скоростная относительно тренда). */
        const val WAVE_MEDIUM_INTENSITY_OFFSET = 0.00
        const val WAVE_HEAVY_INTENSITY_OFFSET = 0.055
        const val WAVE_LIGHT_INTENSITY_OFFSET = -0.075

        /** Неравномерный профиль прогрессии тренда (степенной показатель: <1 — быстрее старт, >1 — ускорение к реализации). */
        const val GAIN_CURVE_EXPONENT_BEGINNER = 0.88
        const val GAIN_CURVE_EXPONENT_INTERMEDIATE = 1.08
        const val GAIN_CURVE_EXPONENT_ADVANCED = 1.18

        /** Ограничения объёма подсобных упражнений для сохранения восстановления под основное движение. */
        const val MAX_ACCESSORY_EXERCISES = 3
        const val MAX_ACCESSORY_SETS_ACCUMULATION = 3
        const val MAX_ACCESSORY_SETS_INTENSIFICATION = 2
        const val MAX_ACCESSORY_SETS_TAPER = 1
        const val MAX_ACCESSORY_SETS_DELOAD = 2
        const val ACCESSORY_BASE_RPE = 7.5
        const val ACCESSORY_DELOAD_WEIGHT_FACTOR = 0.75
    }

    /**
     * Параметры режима Бодибилдинг (двойная прогрессия, недельный объём по группам, RIR, разгрузки).
     */
    object Bodybuilding {
        const val DEFAULT_REP_MIN = 8
        const val DEFAULT_REP_MAX = 12
        const val COMPOUND_REP_MIN = 6
        const val COMPOUND_REP_MAX = 10
        const val ISOLATION_REP_MIN = 10
        const val ISOLATION_REP_MAX = 15

        /** Интервал разгрузочных недель по стажу. */
        const val DELOAD_EVERY_BEGINNER = 6
        const val DELOAD_EVERY_INTERMEDIATE = 5
        const val DELOAD_EVERY_ADVANCED = 4

        /** Целевой RIR внутри рабочего мезоцикла (от начала блока к пику блока перед разгрузкой). */
        const val START_BLOCK_RIR = 3
        const val MID_BLOCK_RIR = 2
        const val PEAK_BLOCK_RIR = 1
        const val DELOAD_RIR = 4

        /** Пошаговое наращивание подходов в блоке (0 -> +1 -> +2 подхода относительно старта). */
        const val MAX_MESOCYCLE_BONUS_SETS_BEGINNER = 1
        const val MAX_MESOCYCLE_BONUS_SETS_INTERMEDIATE = 2
        const val MAX_MESOCYCLE_BONUS_SETS_ADVANCED = 2

        /** Снижение на разгрузке (объём в долях, вес в долях). */
        const val DELOAD_VOLUME_RATIO = 0.55
        const val DELOAD_WEIGHT_RATIO = 0.85

        /** Ориентировочный темп прироста рабочего веса в двойной прогрессии за полный цикл (в долях в неделю, оценка). */
        const val BEGINNER_WEEKLY_LOAD_PACE = 0.015
        const val INTERMEDIATE_WEEKLY_LOAD_PACE = 0.009
        const val ADVANCED_WEEKLY_LOAD_PACE = 0.005

        /** Пороги частоты тренировок на мышечную группу в неделю. */
        const val MIN_GROUP_FREQUENCY = 1
        const val MAX_GROUP_FREQUENCY = 3

        /** Порог недель накопления до добавления 1 повтора в двойной прогрессии, зависящий от стажа и частоты. */
        const val REPS_STEP_BASE = 1
    }
}
