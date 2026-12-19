package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class MuscleViewProjection {
    FRONT,
    BACK,
    BOTH,
}

enum class MuscleCategory(val labelRu: String) {
    UPPER("Верх тела"),
    CORE("Кор"),
    LOWER("Низ тела"),
}

@Serializable
enum class MuscleRecoveryStatus {
    @SerialName("fatigued") FATIGUED,
    @SerialName("recovering") RECOVERING,
    @SerialName("recovered") RECOVERED,
}

@Serializable
enum class MuscleRecoveryStage {
    @SerialName("untrained") UNTRAINED,
    @SerialName("fatigued") FATIGUED,
    @SerialName("recovering") RECOVERING,
    @SerialName("recovered") RECOVERED,
}

data class MuscleInfo(
    val id: MuscleGroup,
    val nameRu: String,
    val view: MuscleViewProjection,
    val category: MuscleCategory,
    val defaultPercent: Int,
    val recoveryHours: Int,
    val locationRu: String,
    val functionRu: String,
)

@Serializable
data class MuscleLoadHistoryItem(
    val date: String,
    val volumeKg: Int,
    val sets: Int,
    val exerciseName: String,
)

@Serializable
data class MuscleLoadStats(
    val muscle: MuscleGroup,
    val nameRu: String,
    val percent: Int,
    val weeklyTonnageKg: Int,
    val recentWorkoutsCount: Int,
    val exerciseCount: Int,
    val setsCount: Int,
    val recoveryDays: Int? = null,
    val recoveryTime: String? = null,
    val status: MuscleRecoveryStatus = MuscleRecoveryStatus.RECOVERED,
    val history: List<MuscleLoadHistoryItem> = emptyList(),
    val hasData: Boolean = false,
    val recoveryProgress: Float = 1f,
    val recoveryStage: MuscleRecoveryStage = MuscleRecoveryStage.UNTRAINED,
    val lastLoadTimestampMs: Long? = null,
    val recoveryDurationMs: Long = 0L,
    val remainingRecoveryMs: Long = 0L,
    val rawPercent: Double = percent.toDouble(),
)

object MuscleDefinitions {
    val ALL: Map<MuscleGroup, MuscleInfo> = mapOf(
        // --- CHEST ---
        MuscleGroup.CHEST_UPPER to MuscleInfo(
            id = MuscleGroup.CHEST_UPPER,
            nameRu = "Верхняя часть груди",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 65,
            recoveryHours = 48,
            locationRu = "Ключичная часть большой грудной мышцы (верхние пучки).",
            functionRu = "Подъем и приведение руки вперед-вверх, жимы на наклонной скамье.",
        ),
        MuscleGroup.CHEST_MID to MuscleInfo(
            id = MuscleGroup.CHEST_MID,
            nameRu = "Средняя часть груди",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 70,
            recoveryHours = 48,
            locationRu = "Грудинно-реберная порция большой грудной мышцы.",
            functionRu = "Горизонтальное приведение рук к центру, базовые жимы лежа и сведения.",
        ),
        MuscleGroup.CHEST_LOWER to MuscleInfo(
            id = MuscleGroup.CHEST_LOWER,
            nameRu = "Нижняя часть груди",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 60,
            recoveryHours = 48,
            locationRu = "Абдоминальная часть грудной мышцы вдоль нижнего реберного контура.",
            functionRu = "Приведение руки книзу, отжимания на брусьях и жимы на наклонной скамье головой вниз.",
        ),
        MuscleGroup.CHEST to MuscleInfo(
            id = MuscleGroup.CHEST,
            nameRu = "Грудные (общие)",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 68,
            recoveryHours = 48,
            locationRu = "Большая и малая грудные мышцы.",
            functionRu = "Горизонтальное приведение, сгибание и внутренняя ротация плеча.",
        ),

        // --- SHOULDERS ---
        MuscleGroup.FRONT_DELTS to MuscleInfo(
            id = MuscleGroup.FRONT_DELTS,
            nameRu = "Передняя дельта",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 50,
            recoveryHours = 48,
            locationRu = "Передний пучок дельтовидной мышцы на передней стороне плеча.",
            functionRu = "Сгибание и подъем плеча вперед, вертикальные армейские жимы.",
        ),
        MuscleGroup.SIDE_DELTS to MuscleInfo(
            id = MuscleGroup.SIDE_DELTS,
            nameRu = "Средняя дельта",
            view = MuscleViewProjection.BOTH,
            category = MuscleCategory.UPPER,
            defaultPercent = 45,
            recoveryHours = 48,
            locationRu = "Латеральный пучок дельтовидной мышцы, формирующий ширину плеч.",
            functionRu = "Отведение руки в сторону до горизонтали (махи гантелями).",
        ),
        MuscleGroup.REAR_DELTS to MuscleInfo(
            id = MuscleGroup.REAR_DELTS,
            nameRu = "Задняя дельта",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 40,
            recoveryHours = 36,
            locationRu = "Задний пучок дельтовидной мышцы на тыльной поверхности плечевого сустава.",
            functionRu = "Горизонтальное отведение руки назад, внешняя ротация плеча.",
        ),
        MuscleGroup.REAR_DELTS_CAMEL to MuscleInfo(
            id = MuscleGroup.REAR_DELTS_CAMEL,
            nameRu = "Задняя дельта",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 40,
            recoveryHours = 36,
            locationRu = "Задний пучок дельтовидной мышцы.",
            functionRu = "Горизонтальное отведение плеча назад.",
        ),
        MuscleGroup.SHOULDERS to MuscleInfo(
            id = MuscleGroup.SHOULDERS,
            nameRu = "Плечи (дельтовидные)",
            view = MuscleViewProjection.BOTH,
            category = MuscleCategory.UPPER,
            defaultPercent = 46,
            recoveryHours = 48,
            locationRu = "Дельтовидные мышцы плечевого пояса (передняя, средняя, задняя).",
            functionRu = "Подъем, отведение и вращение рук во всех плоскостях.",
        ),

        // --- ARMS ---
        MuscleGroup.BICEPS to MuscleInfo(
            id = MuscleGroup.BICEPS,
            nameRu = "Бицепс",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 52,
            recoveryHours = 36,
            locationRu = "Двуглавая мышца плеча на передней поверхности между плечом и локтем.",
            functionRu = "Сгибание предплечья в локтевом суставе и супинация кисти (разворот ладонью кверху).",
        ),
        MuscleGroup.BRACHIALIS to MuscleInfo(
            id = MuscleGroup.BRACHIALIS,
            nameRu = "Брахиалис",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.UPPER,
            defaultPercent = 42,
            recoveryHours = 36,
            locationRu = "Плечевая мышца, залегающая под нижней частью бицепса с наружной стороны.",
            functionRu = "Чистое сгибание предплечья при нейтральном или прямом хвате («молотковые» сгибания).",
        ),
        MuscleGroup.TRICEPS to MuscleInfo(
            id = MuscleGroup.TRICEPS,
            nameRu = "Трицепс",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 55,
            recoveryHours = 36,
            locationRu = "Трехглавая мышца задней поверхности плеча (латеральная, длинная и медиальная головки).",
            functionRu = "Разгибание руки в локтевом суставе и приведение руки к туловищу.",
        ),
        MuscleGroup.FOREARMS to MuscleInfo(
            id = MuscleGroup.FOREARMS,
            nameRu = "Предплечья",
            view = MuscleViewProjection.BOTH,
            category = MuscleCategory.UPPER,
            defaultPercent = 35,
            recoveryHours = 24,
            locationRu = "Мышцы от локтевого сустава до кисти (плечелучевая мышца, сгибатели и разгибатели пальцев).",
            functionRu = "Хват пальцев, сгибание/разгибание запястья и стабилизация снаряда.",
        ),

        // --- BACK ---
        MuscleGroup.TRAPS_UPPER to MuscleInfo(
            id = MuscleGroup.TRAPS_UPPER,
            nameRu = "Верхняя трапеция",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 45,
            recoveryHours = 36,
            locationRu = "Верхние волокна трапециевидной мышцы от затылка к ключице и акромиону.",
            functionRu = "Подъем плечевого пояса вверх (шраги), фиксация лопаток при удержании веса.",
        ),
        MuscleGroup.TRAPS_MID to MuscleInfo(
            id = MuscleGroup.TRAPS_MID,
            nameRu = "Средняя трапеция",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 42,
            recoveryHours = 36,
            locationRu = "Горизонтальные пучки трапеции между остью лопатки и позвоночником.",
            functionRu = "Мощное сведение лопаток назад к позвоночному столбу в тягах.",
        ),
        MuscleGroup.TRAPS_LOWER to MuscleInfo(
            id = MuscleGroup.TRAPS_LOWER,
            nameRu = "Нижняя трапеция",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 38,
            recoveryHours = 36,
            locationRu = "Нисходящие волокна трапециевидной мышцы к нижним грудным позвонкам.",
            functionRu = "Опускание лопатки книзу (депрессия) и правильная фиксация плеча при подтягиваниях.",
        ),
        MuscleGroup.RHOMBOIDS to MuscleInfo(
            id = MuscleGroup.RHOMBOIDS,
            nameRu = "Ромбовидные мышцы",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 44,
            recoveryHours = 48,
            locationRu = "Большая и малая ромбовидные мышцы под трапецией вдоль внутреннего края лопатки.",
            functionRu = "Сведение, вращение и плотное прижатие лопатки к грудной стенке.",
        ),
        MuscleGroup.TRAPS to MuscleInfo(
            id = MuscleGroup.TRAPS,
            nameRu = "Трапеции (общие)",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 44,
            recoveryHours = 36,
            locationRu = "Трапециевидная мышца спины от затылка до нижних грудных позвонков.",
            functionRu = "Подъем, сведение и опускание лопаток.",
        ),
        MuscleGroup.LATS to MuscleInfo(
            id = MuscleGroup.LATS,
            nameRu = "Широчайшие спины",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.UPPER,
            defaultPercent = 55,
            recoveryHours = 48,
            locationRu = "Большие крыловидные мышцы средней и нижней части спины.",
            functionRu = "Тяга рук сверху вниз и к корпусу, приведение плеча и формирование V-образного силуэта.",
        ),
        MuscleGroup.LOWERBACK to MuscleInfo(
            id = MuscleGroup.LOWERBACK,
            nameRu = "Разгибатели спины (поясница)",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.CORE,
            defaultPercent = 35,
            recoveryHours = 48,
            locationRu = "Глубокие мышечные столбы (мышца, выпрямляющая позвоночник) в поясничной зоне.",
            functionRu = "Разгибание позвоночника, стабилизация корпуса и удержание осанки при осевых нагрузках.",
        ),

        // --- CORE ---
        MuscleGroup.ABS to MuscleInfo(
            id = MuscleGroup.ABS,
            nameRu = "Прямая мышца живота",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.CORE,
            defaultPercent = 55,
            recoveryHours = 24,
            locationRu = "Передняя брюшная стенка от лобкового гребня до мечевидного отростка (кубики пресса).",
            functionRu = "Сгибание позвоночника вперед, подъем таза к грудной клетке, удержание брюшного давления.",
        ),
        MuscleGroup.OBLIQUES to MuscleInfo(
            id = MuscleGroup.OBLIQUES,
            nameRu = "Косые мышцы живота",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.CORE,
            defaultPercent = 45,
            recoveryHours = 24,
            locationRu = "Боковые стенки живота от нижних ребер до подвздошного гребня.",
            functionRu = "Вращение и боковое сгибание корпуса, жесткая стабилизация таза и талии.",
        ),

        // --- LEGS ---
        MuscleGroup.QUADS_RECTUS to MuscleInfo(
            id = MuscleGroup.QUADS_RECTUS,
            nameRu = "Прямая мышца бедра",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.LOWER,
            defaultPercent = 60,
            recoveryHours = 72,
            locationRu = "Центральная поверхностная головка квадрицепса, проходящая по центру бедра.",
            functionRu = "Разгибание ноги в коленном суставе и содействие сгибанию бедра в тазобедренном.",
        ),
        MuscleGroup.QUADS_LATERALIS to MuscleInfo(
            id = MuscleGroup.QUADS_LATERALIS,
            nameRu = "Латеральная широкая (внешняя)",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.LOWER,
            defaultPercent = 62,
            recoveryHours = 72,
            locationRu = "Внешняя массивная головка квадрицепса, формирующая наружный изгиб бедра.",
            functionRu = "Мощное разгибание ноги в колене в базовых приседаниях и жимах ногами.",
        ),
        MuscleGroup.QUADS_MEDIALIS to MuscleInfo(
            id = MuscleGroup.QUADS_MEDIALIS,
            nameRu = "Медиальная широкая («капля»)",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.LOWER,
            defaultPercent = 58,
            recoveryHours = 72,
            locationRu = "Внутренняя каплевидная головка квадрицепса непосредственно над коленным суставом.",
            functionRu = "Финальное доразгибание колена и центрирование коленной чашечки.",
        ),
        MuscleGroup.QUADS to MuscleInfo(
            id = MuscleGroup.QUADS,
            nameRu = "Квадрицепсы (общие)",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.LOWER,
            defaultPercent = 62,
            recoveryHours = 72,
            locationRu = "Четырехглавая мышца передней поверхности бедра.",
            functionRu = "Разгибание ноги в коленном суставе.",
        ),
        MuscleGroup.HAMSTRINGS to MuscleInfo(
            id = MuscleGroup.HAMSTRINGS,
            nameRu = "Бицепс бедра",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.LOWER,
            defaultPercent = 48,
            recoveryHours = 72,
            locationRu = "Задняя поверхность бедра (двуглавая, полусухожильная и полуперепончатая мышцы).",
            functionRu = "Сгибание голени в колене и разгибание туловища в тазобедренном суставе.",
        ),
        MuscleGroup.GLUTES to MuscleInfo(
            id = MuscleGroup.GLUTES,
            nameRu = "Ягодичные мышцы",
            view = MuscleViewProjection.BACK,
            category = MuscleCategory.LOWER,
            defaultPercent = 52,
            recoveryHours = 48,
            locationRu = "Большая, средняя и малая ягодичные мышцы тазовой области.",
            functionRu = "Разгибание, отведение и внешняя ротация бедра, стабилизация таза.",
        ),
        MuscleGroup.CALVES to MuscleInfo(
            id = MuscleGroup.CALVES,
            nameRu = "Икроножные мышцы",
            view = MuscleViewProjection.BOTH,
            category = MuscleCategory.LOWER,
            defaultPercent = 30,
            recoveryHours = 24,
            locationRu = "Задняя поверхность голени (икроножная и камбаловидная мышцы).",
            functionRu = "Подошвенное сгибание стопы (подъем на носки), толчок при беге и прыжках.",
        ),
        MuscleGroup.TIBIALIS to MuscleInfo(
            id = MuscleGroup.TIBIALIS,
            nameRu = "Передняя большеберцовая",
            view = MuscleViewProjection.FRONT,
            category = MuscleCategory.LOWER,
            defaultPercent = 32,
            recoveryHours = 24,
            locationRu = "Передняя наружная сторона голени вдоль большеберцовой кости.",
            functionRu = "Тыльное сгибание стопы (подъем носка вверх), амортизация при приземлениях.",
        ),
    )

    val CANONICAL_ANATOMY_MUSCLES: List<MuscleGroup> = listOf(
        MuscleGroup.CHEST_UPPER,
        MuscleGroup.CHEST_MID,
        MuscleGroup.CHEST_LOWER,
        MuscleGroup.LATS,
        MuscleGroup.TRAPS_UPPER,
        MuscleGroup.TRAPS_MID,
        MuscleGroup.TRAPS_LOWER,
        MuscleGroup.RHOMBOIDS,
        MuscleGroup.LOWERBACK,
        MuscleGroup.FRONT_DELTS,
        MuscleGroup.SIDE_DELTS,
        MuscleGroup.REAR_DELTS,
        MuscleGroup.BICEPS,
        MuscleGroup.BRACHIALIS,
        MuscleGroup.TRICEPS,
        MuscleGroup.FOREARMS,
        MuscleGroup.ABS,
        MuscleGroup.OBLIQUES,
        MuscleGroup.GLUTES,
        MuscleGroup.QUADS_RECTUS,
        MuscleGroup.QUADS_LATERALIS,
        MuscleGroup.QUADS_MEDIALIS,
        MuscleGroup.TIBIALIS,
        MuscleGroup.HAMSTRINGS,
        MuscleGroup.CALVES,
    )

    val CATEGORY_ORDER: List<String> = listOf(
        "Грудь",
        "Спина",
        "Плечи",
        "Бицепс",
        "Трицепс",
        "Предплечья",
        "Пресс и корпус",
        "Ягодицы",
        "Квадрицепсы",
        "Бицепс бедра",
        "Икры",
    )

    fun of(muscle: MuscleGroup): MuscleInfo = ALL.getValue(muscle)

    fun categoryGroupOf(muscle: MuscleGroup): String = when (muscle) {
        MuscleGroup.CHEST_UPPER,
        MuscleGroup.CHEST_MID,
        MuscleGroup.CHEST_LOWER,
        MuscleGroup.CHEST -> "Грудь"

        MuscleGroup.LATS,
        MuscleGroup.TRAPS_UPPER,
        MuscleGroup.TRAPS_MID,
        MuscleGroup.TRAPS_LOWER,
        MuscleGroup.RHOMBOIDS,
        MuscleGroup.TRAPS,
        MuscleGroup.LOWERBACK -> "Спина"

        MuscleGroup.FRONT_DELTS,
        MuscleGroup.SIDE_DELTS,
        MuscleGroup.REAR_DELTS,
        MuscleGroup.REAR_DELTS_CAMEL,
        MuscleGroup.SHOULDERS -> "Плечи"

        MuscleGroup.BICEPS,
        MuscleGroup.BRACHIALIS -> "Бицепс"

        MuscleGroup.TRICEPS -> "Трицепс"

        MuscleGroup.FOREARMS -> "Предплечья"

        MuscleGroup.ABS,
        MuscleGroup.OBLIQUES -> "Пресс и корпус"

        MuscleGroup.GLUTES -> "Ягодицы"

        MuscleGroup.QUADS,
        MuscleGroup.QUADS_RECTUS,
        MuscleGroup.QUADS_LATERALIS,
        MuscleGroup.QUADS_MEDIALIS,
        MuscleGroup.TIBIALIS -> "Квадрицепсы"

        MuscleGroup.HAMSTRINGS -> "Бицепс бедра"

        MuscleGroup.CALVES -> "Икры"
    }
}
