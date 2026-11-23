package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MuscleGroup(val rawKey: String) {
    @SerialName("chest") CHEST("chest"),
    @SerialName("shoulders") SHOULDERS("shoulders"),
    @SerialName("biceps") BICEPS("biceps"),
    @SerialName("triceps") TRICEPS("triceps"),
    @SerialName("forearms") FOREARMS("forearms"),
    @SerialName("abs") ABS("abs"),
    @SerialName("obliques") OBLIQUES("obliques"),
    @SerialName("quads") QUADS("quads"),
    @SerialName("tibialis") TIBIALIS("tibialis"),
    @SerialName("hamstrings") HAMSTRINGS("hamstrings"),
    @SerialName("calves") CALVES("calves"),
    @SerialName("lats") LATS("lats"),
    @SerialName("traps") TRAPS("traps"),
    @SerialName("rearDelts") REAR_DELTS_CAMEL("rearDelts"),
    @SerialName("lowerback") LOWERBACK("lowerback"),
    @SerialName("glutes") GLUTES("glutes"),
    @SerialName("chest_upper") CHEST_UPPER("chest_upper"),
    @SerialName("chest_mid") CHEST_MID("chest_mid"),
    @SerialName("chest_lower") CHEST_LOWER("chest_lower"),
    @SerialName("front_delts") FRONT_DELTS("front_delts"),
    @SerialName("side_delts") SIDE_DELTS("side_delts"),
    @SerialName("rear_delts") REAR_DELTS("rear_delts"),
    @SerialName("brachialis") BRACHIALIS("brachialis"),
    @SerialName("traps_upper") TRAPS_UPPER("traps_upper"),
    @SerialName("traps_mid") TRAPS_MID("traps_mid"),
    @SerialName("traps_lower") TRAPS_LOWER("traps_lower"),
    @SerialName("rhomboids") RHOMBOIDS("rhomboids"),
    @SerialName("quads_rectus") QUADS_RECTUS("quads_rectus"),
    @SerialName("quads_lateralis") QUADS_LATERALIS("quads_lateralis"),
    @SerialName("quads_medialis") QUADS_MEDIALIS("quads_medialis");

    companion object {
        fun fromRaw(value: String?): MuscleGroup? = entries.firstOrNull { it.rawKey == value }
    }
}

@Serializable
enum class MusclePeriod {
    @SerialName("session") SESSION,
    @SerialName("7d") DAYS_7,
    @SerialName("30d") DAYS_30,
    @SerialName("90d") DAYS_90,
    @SerialName("all") ALL,
}
