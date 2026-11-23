package com.formcore.core.domain

import com.formcore.core.model.MuscleGroup

object MuscleNormalizer {
    val CANONICAL_MUSCLE_KEYS: Set<MuscleGroup> = setOf(
        MuscleGroup.CHEST,
        MuscleGroup.CHEST_UPPER,
        MuscleGroup.CHEST_MID,
        MuscleGroup.CHEST_LOWER,
        MuscleGroup.SHOULDERS,
        MuscleGroup.FRONT_DELTS,
        MuscleGroup.SIDE_DELTS,
        MuscleGroup.REAR_DELTS,
        MuscleGroup.BICEPS,
        MuscleGroup.BRACHIALIS,
        MuscleGroup.TRICEPS,
        MuscleGroup.FOREARMS,
        MuscleGroup.TRAPS,
        MuscleGroup.TRAPS_UPPER,
        MuscleGroup.TRAPS_MID,
        MuscleGroup.TRAPS_LOWER,
        MuscleGroup.RHOMBOIDS,
        MuscleGroup.LATS,
        MuscleGroup.LOWERBACK,
        MuscleGroup.ABS,
        MuscleGroup.OBLIQUES,
        MuscleGroup.GLUTES,
        MuscleGroup.QUADS,
        MuscleGroup.QUADS_RECTUS,
        MuscleGroup.QUADS_LATERALIS,
        MuscleGroup.QUADS_MEDIALIS,
        MuscleGroup.HAMSTRINGS,
        MuscleGroup.CALVES,
        MuscleGroup.TIBIALIS,
    )

    private val ALIAS_MAP: Map<String, MuscleGroup> = mapOf(
        // Грудные
        "грудные (общие)" to MuscleGroup.CHEST,
        "грудные" to MuscleGroup.CHEST,
        "грудь" to MuscleGroup.CHEST,
        "верх груди" to MuscleGroup.CHEST_UPPER,
        "верхняя часть груди" to MuscleGroup.CHEST_UPPER,
        "средняя часть груди" to MuscleGroup.CHEST_MID,
        "низ груди" to MuscleGroup.CHEST_LOWER,
        "нижняя часть груди" to MuscleGroup.CHEST_LOWER,
        "chest" to MuscleGroup.CHEST,
        "chest_upper" to MuscleGroup.CHEST_UPPER,
        "chest_mid" to MuscleGroup.CHEST_MID,
        "chest_lower" to MuscleGroup.CHEST_LOWER,

        // Плечи
        "плечи" to MuscleGroup.SHOULDERS,
        "дельты" to MuscleGroup.SHOULDERS,
        "передняя дельта" to MuscleGroup.FRONT_DELTS,
        "передние дельты" to MuscleGroup.FRONT_DELTS,
        "боковая дельта" to MuscleGroup.SIDE_DELTS,
        "средняя дельта" to MuscleGroup.SIDE_DELTS,
        "боковые дельты" to MuscleGroup.SIDE_DELTS,
        "средние дельты" to MuscleGroup.SIDE_DELTS,
        "задняя дельта" to MuscleGroup.REAR_DELTS,
        "задние дельты" to MuscleGroup.REAR_DELTS,
        "shoulders" to MuscleGroup.SHOULDERS,
        "front_delts" to MuscleGroup.FRONT_DELTS,
        "side_delts" to MuscleGroup.SIDE_DELTS,
        "rear_delts" to MuscleGroup.REAR_DELTS,
        "reardelts" to MuscleGroup.REAR_DELTS,
        "rear_delts_camel" to MuscleGroup.REAR_DELTS,
        "rotator_cuff" to MuscleGroup.REAR_DELTS,

        // Руки
        "бицепс" to MuscleGroup.BICEPS,
        "двуглавая мышца плеча" to MuscleGroup.BICEPS,
        "плечевая мышца" to MuscleGroup.BRACHIALIS,
        "брахиалис" to MuscleGroup.BRACHIALIS,
        "трицепс" to MuscleGroup.TRICEPS,
        "трехглавая мышца плеча" to MuscleGroup.TRICEPS,
        "предплечья" to MuscleGroup.FOREARMS,
        "предплечье" to MuscleGroup.FOREARMS,
        "biceps" to MuscleGroup.BICEPS,
        "brachialis" to MuscleGroup.BRACHIALIS,
        "triceps" to MuscleGroup.TRICEPS,
        "forearms" to MuscleGroup.FOREARMS,

        // Спина и трапеции
        "широчайшие" to MuscleGroup.LATS,
        "широчайшие мышцы спины" to MuscleGroup.LATS,
        "спина" to MuscleGroup.LATS,
        "back" to MuscleGroup.LATS,
        "upper_back" to MuscleGroup.TRAPS_MID,
        "трапеция" to MuscleGroup.TRAPS,
        "трапеции" to MuscleGroup.TRAPS,
        "верх трапеции" to MuscleGroup.TRAPS_UPPER,
        "середина трапеции" to MuscleGroup.TRAPS_MID,
        "низ трапеции" to MuscleGroup.TRAPS_LOWER,
        "ромбовидные" to MuscleGroup.RHOMBOIDS,
        "поясница" to MuscleGroup.LOWERBACK,
        "разгибатели спины" to MuscleGroup.LOWERBACK,
        "lats" to MuscleGroup.LATS,
        "traps" to MuscleGroup.TRAPS,
        "traps_upper" to MuscleGroup.TRAPS_UPPER,
        "traps_mid" to MuscleGroup.TRAPS_MID,
        "traps_lower" to MuscleGroup.TRAPS_LOWER,
        "rhomboids" to MuscleGroup.RHOMBOIDS,
        "lowerback" to MuscleGroup.LOWERBACK,

        // Кор
        "пресс" to MuscleGroup.ABS,
        "кор" to MuscleGroup.ABS,
        "core" to MuscleGroup.ABS,
        "прямая мышца живота" to MuscleGroup.ABS,
        "косые" to MuscleGroup.OBLIQUES,
        "косые мышцы живота" to MuscleGroup.OBLIQUES,
        "abs" to MuscleGroup.ABS,
        "obliques" to MuscleGroup.OBLIQUES,

        // Ноги и ягодицы
        "ягодицы" to MuscleGroup.GLUTES,
        "ягодичные" to MuscleGroup.GLUTES,
        "abductors" to MuscleGroup.GLUTES,
        "квадрицепс" to MuscleGroup.QUADS,
        "квадрицепсы" to MuscleGroup.QUADS,
        "четырехглавая мышца бедра" to MuscleGroup.QUADS,
        "прямая мышца бедра" to MuscleGroup.QUADS_RECTUS,
        "латеральная мышца бедра" to MuscleGroup.QUADS_LATERALIS,
        "медиальная мышца бедра" to MuscleGroup.QUADS_MEDIALIS,
        "adductors" to MuscleGroup.QUADS_MEDIALIS,
        "бицепс бедра" to MuscleGroup.HAMSTRINGS,
        "задняя поверхность бедра" to MuscleGroup.HAMSTRINGS,
        "икры" to MuscleGroup.CALVES,
        "икроножная" to MuscleGroup.CALVES,
        "передняя большеберцовая" to MuscleGroup.TIBIALIS,
        "glutes" to MuscleGroup.GLUTES,
        "quads" to MuscleGroup.QUADS,
        "quads_rectus" to MuscleGroup.QUADS_RECTUS,
        "quads_lateralis" to MuscleGroup.QUADS_LATERALIS,
        "quads_medialis" to MuscleGroup.QUADS_MEDIALIS,
        "hamstrings" to MuscleGroup.HAMSTRINGS,
        "calves" to MuscleGroup.CALVES,
        "tibialis" to MuscleGroup.TIBIALIS,
    )

    private val DISPLAY_NAMES_RU: Map<MuscleGroup, String> = mapOf(
        MuscleGroup.CHEST to "Грудь",
        MuscleGroup.CHEST_UPPER to "Верх груди",
        MuscleGroup.CHEST_MID to "Середина груди",
        MuscleGroup.CHEST_LOWER to "Низ груди",
        MuscleGroup.SHOULDERS to "Плечи",
        MuscleGroup.FRONT_DELTS to "Передние дельты",
        MuscleGroup.SIDE_DELTS to "Средние дельты",
        MuscleGroup.REAR_DELTS to "Задние дельты",
        MuscleGroup.REAR_DELTS_CAMEL to "Задние дельты",
        MuscleGroup.BICEPS to "Бицепс",
        MuscleGroup.BRACHIALIS to "Брахиалис",
        MuscleGroup.TRICEPS to "Трицепс",
        MuscleGroup.FOREARMS to "Предплечья",
        MuscleGroup.LATS to "Широчайшие",
        MuscleGroup.TRAPS to "Трапеции",
        MuscleGroup.TRAPS_UPPER to "Верх трапеции",
        MuscleGroup.TRAPS_MID to "Середина трапеции",
        MuscleGroup.TRAPS_LOWER to "Низ трапеции",
        MuscleGroup.RHOMBOIDS to "Ромбовидные",
        MuscleGroup.LOWERBACK to "Поясница",
        MuscleGroup.ABS to "Пресс",
        MuscleGroup.OBLIQUES to "Косые",
        MuscleGroup.GLUTES to "Ягодицы",
        MuscleGroup.QUADS to "Квадрицепсы",
        MuscleGroup.QUADS_RECTUS to "Прямая бедра",
        MuscleGroup.QUADS_LATERALIS to "Латеральная бедра",
        MuscleGroup.QUADS_MEDIALIS to "Медиальная бедра",
        MuscleGroup.HAMSTRINGS to "Бицепс бедра",
        MuscleGroup.CALVES to "Икры",
        MuscleGroup.TIBIALIS to "Передняя большеберцовая",
    )

    fun normalizeMuscleKeyPure(rawKey: String?): MuscleGroup? {
        if (rawKey.isNullOrBlank()) return null
        val clean = rawKey.trim().lowercase().replace('ё', 'е')
        if (clean.isEmpty()) return null
        return ALIAS_MAP[clean]
    }

    fun normalizeMuscleKeyPure(muscle: MuscleGroup?): MuscleGroup? {
        if (muscle == null) return null
        return if (muscle == MuscleGroup.REAR_DELTS_CAMEL) MuscleGroup.REAR_DELTS else muscle
    }

    fun normalizeMuscleListPure(rawList: List<String>?): List<MuscleGroup> {
        if (rawList.isNullOrEmpty()) return emptyList()
        val seen = LinkedHashSet<MuscleGroup>()
        for (raw in rawList) {
            val norm = normalizeMuscleKeyPure(raw)
            if (norm != null) {
                seen.add(norm)
            }
        }
        return seen.toList()
    }

    fun normalizeMuscleGroupList(rawList: List<MuscleGroup>?): List<MuscleGroup> {
        if (rawList.isNullOrEmpty()) return emptyList()
        val seen = LinkedHashSet<MuscleGroup>()
        for (m in rawList) {
            val norm = normalizeMuscleKeyPure(m)
            if (norm != null) seen.add(norm)
        }
        return seen.toList()
    }

    fun displayNameRu(muscle: MuscleGroup?): String {
        if (muscle == null) return "Другое"
        val normalized = normalizeMuscleKeyPure(muscle) ?: muscle
        return DISPLAY_NAMES_RU[normalized] ?: normalized.rawKey
    }

    fun displayNameRu(rawKey: String?): String {
        val norm = normalizeMuscleKeyPure(rawKey)
        return if (norm != null) displayNameRu(norm) else (rawKey?.trim().orEmpty().ifEmpty { "Другое" })
    }
}
