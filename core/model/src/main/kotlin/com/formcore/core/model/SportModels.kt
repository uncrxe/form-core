package com.formcore.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class SportType(val rawKey: String) {
    @SerialName("strength") STRENGTH("strength"),
    @SerialName("boxing") BOXING("boxing"),
    @SerialName("basketball") BASKETBALL("basketball"),
    @SerialName("running") RUNNING("running"),
    @SerialName("cycling") CYCLING("cycling"),
    @SerialName("swimming") SWIMMING("swimming"),
    @SerialName("other_sport") OTHER_SPORT("other_sport"),
    @SerialName("rest") REST("rest");
}

@Serializable
enum class ActivityIntensity {
    @SerialName("low") LOW,
    @SerialName("medium") MEDIUM,
    @SerialName("high") HIGH;

    fun labelRu(): String = when (this) {
        HIGH -> "Высокая нагрузка"
        LOW -> "Лёгкий темп"
        MEDIUM -> "Средний темп"
    }
}

@Serializable
enum class SportSessionStatus {
    @SerialName("planned") PLANNED,
    @SerialName("completed") COMPLETED,
    @SerialName("skipped") SKIPPED,
    @SerialName("rescheduled") RESCHEDULED,
}

data class SportDefinition(
    val type: SportType,
    val nameRu: String,
    val colorHex: Long,
    val loadMultiplier: Double,
    val primaryMuscles: List<MuscleGroup>,
    val secondaryMuscles: List<MuscleGroup>,
    val description: String,
)

object SportDefinitions {
    val ALL: Map<SportType, SportDefinition> = mapOf(
        SportType.STRENGTH to SportDefinition(
            type = SportType.STRENGTH,
            nameRu = "Силовая тренировка",
            colorHex = 0xFF58C995,
            loadMultiplier = 2.0,
            primaryMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.QUADS, MuscleGroup.SHOULDERS),
            secondaryMuscles = listOf(MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.HAMSTRINGS, MuscleGroup.ABS),
            description = "Работа с отягощениями, развитие мышечной массы и максимальной силы.",
        ),
        SportType.BOXING to SportDefinition(
            type = SportType.BOXING,
            nameRu = "Бокс / Единоборства",
            colorHex = 0xFFE06D53,
            loadMultiplier = 2.2,
            primaryMuscles = listOf(
                MuscleGroup.SHOULDERS,
                MuscleGroup.FRONT_DELTS,
                MuscleGroup.SIDE_DELTS,
                MuscleGroup.TRICEPS,
                MuscleGroup.REAR_DELTS_CAMEL,
                MuscleGroup.ABS,
            ),
            secondaryMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.CALVES, MuscleGroup.FOREARMS),
            description = "Высокоинтенсивная ударная нагрузка на плечевой пояс, руки, корпус и координацию.",
        ),
        SportType.BASKETBALL to SportDefinition(
            type = SportType.BASKETBALL,
            nameRu = "Баскетбол",
            colorHex = 0xFFE5A93C,
            loadMultiplier = 1.9,
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.GLUTES),
            secondaryMuscles = listOf(MuscleGroup.ABS, MuscleGroup.SHOULDERS, MuscleGroup.HAMSTRINGS),
            description = "Прыжковая интервальная нагрузка на ноги, икры, взрывную силу и выносливость.",
        ),
        SportType.RUNNING to SportDefinition(
            type = SportType.RUNNING,
            nameRu = "Бег",
            colorHex = 0xFF4EA5D9,
            loadMultiplier = 1.6,
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.HAMSTRINGS),
            secondaryMuscles = listOf(MuscleGroup.GLUTES, MuscleGroup.ABS),
            description = "Аэробная выносливость, ударная нагрузка на стопы, икроножные и квадрицепсы.",
        ),
        SportType.CYCLING to SportDefinition(
            type = SportType.CYCLING,
            nameRu = "Велоспорт",
            colorHex = 0xFF44CF6C,
            loadMultiplier = 1.5,
            primaryMuscles = listOf(MuscleGroup.QUADS, MuscleGroup.GLUTES, MuscleGroup.CALVES),
            secondaryMuscles = listOf(MuscleGroup.LOWERBACK, MuscleGroup.HAMSTRINGS),
            description = "Циклическая силовая выносливость ног и кардиоваскулярная система без удара о грунт.",
        ),
        SportType.SWIMMING to SportDefinition(
            type = SportType.SWIMMING,
            nameRu = "Плавание",
            colorHex = 0xFF2EC4B6,
            loadMultiplier = 1.8,
            primaryMuscles = listOf(MuscleGroup.LATS, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.ABS),
            secondaryMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.QUADS, MuscleGroup.TRAPS),
            description = "Симметричная разгрузка позвоночника при глубокой проработке спины, плеч и кора.",
        ),
        SportType.OTHER_SPORT to SportDefinition(
            type = SportType.OTHER_SPORT,
            nameRu = "Другой вид спорта",
            colorHex = 0xFFA06CD5,
            loadMultiplier = 1.5,
            primaryMuscles = listOf(MuscleGroup.ABS, MuscleGroup.QUADS, MuscleGroup.SHOULDERS),
            secondaryMuscles = listOf(MuscleGroup.CALVES, MuscleGroup.LATS),
            description = "Функциональная физическая активность по выбору пользователя.",
        ),
        SportType.REST to SportDefinition(
            type = SportType.REST,
            nameRu = "День отдыха",
            colorHex = 0xFF92999A,
            loadMultiplier = 0.0,
            primaryMuscles = emptyList(),
            secondaryMuscles = emptyList(),
            description = "Полное физическое и нервное восстановление мышечных волокон.",
        ),
    )

    fun of(type: SportType): SportDefinition = ALL.getValue(type)
}

@Serializable
data class SportSession(
    val id: String,
    val sportType: SportType,
    val title: String,
    val date: String,
    val startTime: String? = null,
    val plannedDurationMinutes: Int,
    val actualDurationMinutes: Int? = null,
    val intensity: ActivityIntensity = ActivityIntensity.MEDIUM,
    val rpe: Int? = null,
    val manualMuscles: List<MuscleGroup> = emptyList(),
    val status: SportSessionStatus = SportSessionStatus.PLANNED,
    val notes: String? = null,
    val loadScore: Int? = null,
    val strengthSessionId: String? = null,
    val completedAt: Long? = null,
    val occurredAtEpochMs: Long? = null,
)

@Serializable
data class DayActivityItem(
    val id: String,
    val sportType: SportType,
    val title: String,
    val startTime: String = "18:00",
    val durationMinutes: Int,
    val intensity: ActivityIntensity = ActivityIntensity.MEDIUM,
    val notes: String? = null,
    val strengthWorkoutDayId: String? = null,
)

@Serializable
data class WeeklyScheduleDay(
    val dayOfWeek: Int, // 0 = Mon .. 6 = Sun
    val dayName: String,
    val fullDayName: String,
    val activities: List<DayActivityItem> = emptyList(),
)

val DEFAULT_WEEKLY_SCHEDULE: List<WeeklyScheduleDay> = listOf(
    WeeklyScheduleDay(dayOfWeek = 0, dayName = "Пн", fullDayName = "Понедельник"),
    WeeklyScheduleDay(dayOfWeek = 1, dayName = "Вт", fullDayName = "Вторник"),
    WeeklyScheduleDay(dayOfWeek = 2, dayName = "Ср", fullDayName = "Среда"),
    WeeklyScheduleDay(dayOfWeek = 3, dayName = "Чт", fullDayName = "Четверг"),
    WeeklyScheduleDay(dayOfWeek = 4, dayName = "Пт", fullDayName = "Пятница"),
    WeeklyScheduleDay(dayOfWeek = 5, dayName = "Сб", fullDayName = "Суббота"),
    WeeklyScheduleDay(dayOfWeek = 6, dayName = "Вс", fullDayName = "Воскресенье"),
)
