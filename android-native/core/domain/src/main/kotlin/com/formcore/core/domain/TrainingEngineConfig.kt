package com.formcore.core.domain

object TrainingEngineConfig {
    object CountedSet {
        const val MAX_RIR_INCLUDED: Int = 3
        const val WARN_ON_FAILURE_RIR: Int = 0
    }

    object Epley {
        const val MIN_REPS: Int = 1
        const val MAX_RELIABLE_REPS: Int = 10
    }

    object Progression {
        const val MAX_WEIGHT_STEP_RATIO: Double = 0.055
        const val DEFAULT_MIN_WEIGHT_STEP_KG: Double = 2.5
        const val BREAK_DAYS_THRESHOLD: Int = 14
        const val ANOMALOUS_WEIGHT_JUMP_RATIO: Double = 1.35
    }

    object MuscleLoad {
        const val PRIMARY_WEIGHT: Double = 1.0
        const val SECONDARY_WEIGHT: Double = 0.5
    }

    object Safety {
        const val ADULT_MIN_AGE: Int = 18
        const val MIN_PAIN_TO_VETO_INCREASE: Int = 1
        const val PAIN_CHECKIN_FRESHNESS_DAYS: Int = 2
        const val PLATEAU_WEEKS_THRESHOLD: Int = 4
        const val MIN_SESSIONS_FOR_TREND: Int = 2
        const val MIN_SESSIONS_FOR_EVIDENCE: Int = 3
        const val EVIDENCE_WINDOW_DAYS: Int = 56
    }

    object Sport {
        const val MIN_RPE: Int = 1
        const val MAX_RPE: Int = 10
        const val LEGACY_LOW_RPE: Int = 4
        const val LEGACY_MEDIUM_RPE: Int = 6
        const val LEGACY_HIGH_RPE: Int = 8
    }

    object WeeklyVolumeGuidelines {
        data class Range(val minStart: Int, val typicalLow: Int, val typicalHigh: Int)

        val LARGE_GROUPS = Range(minStart = 6, typicalLow = 8, typicalHigh = 14)
        val MEDIUM_SMALL_GROUPS = Range(minStart = 4, typicalLow = 6, typicalHigh = 12)
        val AUXILIARY_DETAIL_GROUPS = Range(minStart = 2, typicalLow = 4, typicalHigh = 8)
    }
}
