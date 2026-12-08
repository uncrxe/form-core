package com.formcore.core.database

import androidx.room.TypeConverter
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AdaptiveRecommendationCategory
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PersonalRecordInfo
import com.formcore.core.model.PostWorkoutWellbeingStatus
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramSnapshot
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWeekPhase
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class FormTypeConverters {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @TypeConverter
    fun fromStringList(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromMuscleGroupList(value: List<MuscleGroup>): String = json.encodeToString(value)

    @TypeConverter
    fun toMuscleGroupList(raw: String): List<MuscleGroup> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromSportTypeList(value: List<SportType>): String = json.encodeToString(value)

    @TypeConverter
    fun toSportTypeList(raw: String): List<SportType> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromPainMap(value: Map<MuscleGroup, Int>): String = json.encodeToString(value)

    @TypeConverter
    fun toPainMap(raw: String): Map<MuscleGroup, Int> =
        if (raw.isBlank()) emptyMap() else json.decodeFromString(raw)

    @TypeConverter
    fun fromWorkoutExercises(value: List<WorkoutExercise>): String = json.encodeToString(value)

    @TypeConverter
    fun toWorkoutExercises(raw: String): List<WorkoutExercise> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromProgramExercises(value: List<ProgramExerciseTemplate>): String = json.encodeToString(value)

    @TypeConverter
    fun toProgramExercises(raw: String): List<ProgramExerciseTemplate> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromDayActivities(value: List<DayActivityItem>): String = json.encodeToString(value)

    @TypeConverter
    fun toDayActivities(raw: String): List<DayActivityItem> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromWeeklyScheduleList(value: List<WeeklyScheduleDay>?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toWeeklyScheduleList(raw: String?): List<WeeklyScheduleDay>? =
        raw?.takeIf { it.isNotBlank() }?.let { json.decodeFromString(it) }

    @TypeConverter
    fun fromProgramWeekPhases(value: List<ProgramWeekPhase>): String = json.encodeToString(value)

    @TypeConverter
    fun toProgramWeekPhases(raw: String): List<ProgramWeekPhase> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromPersonalRecords(value: List<PersonalRecordInfo>): String = json.encodeToString(value)

    @TypeConverter
    fun toPersonalRecords(raw: String): List<PersonalRecordInfo> =
        if (raw.isBlank()) emptyList() else json.decodeFromString(raw)

    @TypeConverter
    fun fromProgramSnapshot(value: ProgramSnapshot?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toProgramSnapshot(raw: String?): ProgramSnapshot? =
        raw?.takeIf { it.isNotBlank() }?.let { json.decodeFromString(it) }

    @TypeConverter
    fun fromProgramCompletionStats(value: ProgramCompletionStats?): String? =
        value?.let { json.encodeToString(it) }

    @TypeConverter
    fun toProgramCompletionStats(raw: String?): ProgramCompletionStats? =
        raw?.takeIf { it.isNotBlank() }?.let { json.decodeFromString(it) }

    @TypeConverter
    fun fromProgramStatus(value: ProgramStatus): String = value.name

    @TypeConverter
    fun toProgramStatus(raw: String): ProgramStatus = ProgramStatus.valueOf(raw)

    @TypeConverter
    fun fromActiveDirection(value: ActiveDirection?): String? = value?.name

    @TypeConverter
    fun toActiveDirection(raw: String?): ActiveDirection? =
        raw?.let { ActiveDirection.valueOf(it) }

    @TypeConverter
    fun fromWorkoutSessionStatus(value: WorkoutSessionStatus): String = value.name

    @TypeConverter
    fun toWorkoutSessionStatus(raw: String): WorkoutSessionStatus = WorkoutSessionStatus.valueOf(raw)

    @TypeConverter
    fun fromPostWorkoutWellbeingStatus(value: PostWorkoutWellbeingStatus?): String? = value?.name

    @TypeConverter
    fun toPostWorkoutWellbeingStatus(raw: String?): PostWorkoutWellbeingStatus? =
        raw?.let { PostWorkoutWellbeingStatus.valueOf(it) }

    @TypeConverter
    fun fromSportType(value: SportType): String = value.name

    @TypeConverter
    fun toSportType(raw: String): SportType = SportType.valueOf(raw)

    @TypeConverter
    fun fromActivityIntensity(value: ActivityIntensity): String = value.name

    @TypeConverter
    fun toActivityIntensity(raw: String): ActivityIntensity = ActivityIntensity.valueOf(raw)

    @TypeConverter
    fun fromSportSessionStatus(value: SportSessionStatus): String = value.name

    @TypeConverter
    fun toSportSessionStatus(raw: String): SportSessionStatus = SportSessionStatus.valueOf(raw)

    @TypeConverter
    fun fromCalendarDayStatus(value: CalendarDayStatus): String = value.name

    @TypeConverter
    fun toCalendarDayStatus(raw: String): CalendarDayStatus = CalendarDayStatus.valueOf(raw)

    @TypeConverter
    fun fromEquipmentCategory(value: EquipmentCategory): String = value.name

    @TypeConverter
    fun toEquipmentCategory(raw: String): EquipmentCategory = EquipmentCategory.valueOf(raw)

    @TypeConverter
    fun fromAdaptiveCategory(value: AdaptiveRecommendationCategory): String = value.name

    @TypeConverter
    fun toAdaptiveCategory(raw: String): AdaptiveRecommendationCategory =
        AdaptiveRecommendationCategory.valueOf(raw)

    @TypeConverter
    fun fromAdaptiveSeverity(value: AdaptiveRecommendationSeverity): String = value.name

    @TypeConverter
    fun toAdaptiveSeverity(raw: String): AdaptiveRecommendationSeverity =
        AdaptiveRecommendationSeverity.valueOf(raw)

    @TypeConverter
    fun fromAdaptiveDecisionStatus(value: AdaptiveRecommendationDecisionStatus): String = value.name

    @TypeConverter
    fun toAdaptiveDecisionStatus(raw: String): AdaptiveRecommendationDecisionStatus =
        AdaptiveRecommendationDecisionStatus.valueOf(raw)

    @TypeConverter
    fun fromMuscleGroup(value: MuscleGroup): String = value.name

    @TypeConverter
    fun toMuscleGroup(raw: String): MuscleGroup = MuscleGroup.valueOf(raw)

    @TypeConverter
    fun fromExerciseCategoryKey(value: ExerciseCategoryKey?): String? = value?.name

    @TypeConverter
    fun toExerciseCategoryKey(raw: String?): ExerciseCategoryKey? =
        raw?.let { ExerciseCategoryKey.valueOf(it) }

    @TypeConverter
    fun fromExerciseLocation(value: ExerciseLocation): String = value.name

    @TypeConverter
    fun toExerciseLocation(raw: String): ExerciseLocation = ExerciseLocation.valueOf(raw)
}
