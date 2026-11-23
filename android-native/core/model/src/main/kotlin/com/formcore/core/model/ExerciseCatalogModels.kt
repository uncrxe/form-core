package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ExerciseLocation {
    @SerialName("home") HOME,
    @SerialName("gym") GYM,
    @SerialName("both") BOTH,
}

@Serializable
enum class ExerciseCategoryKey(val rawKey: String, val nameRu: String, val primaryMuscle: MuscleGroup) {
    @SerialName("chest") CHEST("chest", "Грудь", MuscleGroup.CHEST),
    @SerialName("back") BACK("back", "Спина", MuscleGroup.LATS),
    @SerialName("shoulders") SHOULDERS("shoulders", "Плечи", MuscleGroup.SHOULDERS),
    @SerialName("biceps") BICEPS("biceps", "Бицепс", MuscleGroup.BICEPS),
    @SerialName("triceps") TRICEPS("triceps", "Трицепс", MuscleGroup.TRICEPS),
    @SerialName("forearms") FOREARMS("forearms", "Предплечья", MuscleGroup.FOREARMS),
    @SerialName("core") CORE("core", "Пресс", MuscleGroup.ABS),
    @SerialName("quads") QUADS("quads", "Квадрицепсы", MuscleGroup.QUADS),
    @SerialName("hamstrings") HAMSTRINGS("hamstrings", "Бицепс бедра", MuscleGroup.HAMSTRINGS),
    @SerialName("glutes") GLUTES("glutes", "Ягодицы", MuscleGroup.GLUTES),
    @SerialName("calves") CALVES("calves", "Икры", MuscleGroup.CALVES),
    @SerialName("traps") TRAPS("traps", "Трапеции", MuscleGroup.TRAPS),
    @SerialName("functional") FUNCTIONAL("functional", "Функциональные", MuscleGroup.ABS);

    companion object {
        fun fromRaw(raw: String?): ExerciseCategoryKey? =
            entries.firstOrNull { it.rawKey.equals(raw?.trim(), ignoreCase = true) }
    }
}

@Serializable
enum class ExerciseMovementType(val labelRu: String) {
    @SerialName("strength") STRENGTH("Силовое"),
    @SerialName("functional") FUNCTIONAL("Функциональное"),
    @SerialName("isolation") ISOLATION("Изоляционное"),
    @SerialName("bodyweight") BODYWEIGHT("С собственным весом"),
    @SerialName("compound") COMPOUND("Базовое (многосуставное)");
}

@Serializable
data class ExerciseLibraryItem(
    val id: String,
    val name: String,
    val nameEn: String = "",
    val categoryKey: ExerciseCategoryKey? = null,
    val categoryNameRu: String = "",
    val subCategory: String? = null,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<String> = emptyList(),
    val isBodyweight: Boolean = false,
    val requiredEquipment: EquipmentCategory,
    val equipmentNameRu: String = "",
    val location: ExerciseLocation = ExerciseLocation.BOTH,
    val type: String = ExerciseMovementType.STRENGTH.labelRu,
    val difficulty: String = "Средний",
    val homeFriendly: Boolean = false,
    val defaultSets: Int = 3,
    val defaultReps: Int = 10,
    val defaultWeight: Double = 0.0,
    val defaultRestSeconds: Int = 90,
    val technique: String = "",
    val alternatives: List<String> = emptyList(),
    val isCustom: Boolean = false,
)

data class EquipmentFilterOption(
    val key: String,
    val labelRu: String,
    val category: EquipmentCategory,
)

val EQUIPMENT_OPTIONS_CONFIG: List<EquipmentFilterOption> = listOf(
    EquipmentFilterOption("all", "Любое", EquipmentCategory.BODYWEIGHT),
    EquipmentFilterOption("bodyweight", "Без оборудования", EquipmentCategory.BODYWEIGHT),
    EquipmentFilterOption("dumbbells", "Гантели", EquipmentCategory.DUMBBELLS_ADJUSTABLE),
    EquipmentFilterOption("barbell", "Штанга", EquipmentCategory.BARBELL),
    EquipmentFilterOption("ez_bar", "EZ-гриф", EquipmentCategory.BARBELL),
    EquipmentFilterOption("pullup_bar", "Турник", EquipmentCategory.PULLUP_BAR),
    EquipmentFilterOption("dip_bars", "Брусья", EquipmentCategory.DIP_BARS),
    EquipmentFilterOption("bands", "Резинки / Эспандер", EquipmentCategory.RESISTANCE_BANDS),
    EquipmentFilterOption("bench", "Скамья", EquipmentCategory.BENCH),
    EquipmentFilterOption("gym_machines", "Тренажёры", EquipmentCategory.GYM_MACHINES),
    EquipmentFilterOption("crossover", "Кроссовер / Блоки", EquipmentCategory.CROSSOVER),
    EquipmentFilterOption("kettlebell", "Гири", EquipmentCategory.KETTLEBELLS),
    EquipmentFilterOption("jump_rope", "Скакалка", EquipmentCategory.JUMP_ROPE),
)

val DEFAULT_EQUIPMENT_LIST: List<EquipmentItem> = listOf(
    EquipmentItem(id = EquipmentCategory.BODYWEIGHT, name = "Собственный вес", categoryName = "Без оборудования", iconName = "User", selected = false),
    EquipmentItem(id = EquipmentCategory.PULLUP_BAR, name = "Турник", categoryName = "Перекладина для подтягиваний", iconName = "Minus", selected = false),
    EquipmentItem(id = EquipmentCategory.DIP_BARS, name = "Брусья", categoryName = "Параллельные брусья", iconName = "Equal", selected = false),
    EquipmentItem(id = EquipmentCategory.DUMBBELLS_ADJUSTABLE, name = "Гантели с регулируемым весом", categoryName = "Разборные гантели", iconName = "Dumbbell", selected = false, minWeightKg = 2.0, maxWeightKg = 32.0, weightStepKg = 2.0),
    EquipmentItem(id = EquipmentCategory.DUMBBELLS_FIXED, name = "Гантели с фиксированным весом", categoryName = "Цельные гантели", iconName = "Dumbbell", selected = false, singleDumbbellWeightKg = 16.0),
    EquipmentItem(id = EquipmentCategory.BARBELL, name = "Штанга и блины", categoryName = "Олимпийский или прямой гриф", iconName = "Shield", selected = false, maxWeightKg = 140.0),
    EquipmentItem(id = EquipmentCategory.BENCH, name = "Скамья для жима", categoryName = "Горизонтальная или наклонная скамья", iconName = "Square", selected = false),
    EquipmentItem(id = EquipmentCategory.RESISTANCE_BANDS, name = "Эспандеры и резиновые ленты", categoryName = "Фитнес-резинки и жгуты", iconName = "Activity", selected = false),
    EquipmentItem(id = EquipmentCategory.KETTLEBELLS, name = "Гири", categoryName = "Чугунные гири", iconName = "Circle", selected = false, singleDumbbellWeightKg = 16.0),
    EquipmentItem(id = EquipmentCategory.JUMP_ROPE, name = "Скакалка", categoryName = "Кардио-разминка", iconName = "Zap", selected = false),
    EquipmentItem(id = EquipmentCategory.GYM_MACHINES, name = "Тренажёры", categoryName = "Блочные и рычажные тренажеры", iconName = "Cpu", selected = false),
    EquipmentItem(id = EquipmentCategory.OTHER, name = "Другой инвентарь", categoryName = "Ролики для пресса, утяжелители", iconName = "Plus", selected = false),
)

val EMPTY_USER_FITNESS_PARAMETERS: UserFitnessParameters = UserFitnessParameters(
    goal = "",
    level = "",
    location = "",
    daysPerWeek = 0,
    durationMinutes = 0,
    availableDays = emptyList(),
    preferredMuscles = emptyList(),
    excludedExercises = emptyList(),
    healthRestrictions = emptyList(),
    notes = "",
)

data class DirectionMeta(
    val id: ActiveDirection,
    val labelRu: String,
    val accentHex: Long,
    val tagline: String,
)
