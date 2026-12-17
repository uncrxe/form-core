package com.formcore.core.database.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AdaptiveRecommendationCategory
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.EquipmentCategory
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

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 0,
    val name: String,
    val age: Int,
    val heightCm: Int,
    val weightKg: Double,
    val fitnessGoal: String,
    val experienceLevel: String,
    val streakDays: Int,
    val trainingExperienceMonths: Int?,
    val priorSports: List<SportType>,
    val avatarPath: String? = null,
)

@Entity(tableName = "user_fitness_parameters")
data class UserFitnessParametersEntity(
    @PrimaryKey val id: Int = 0,
    val goal: String,
    val level: String,
    val location: String,
    val daysPerWeek: Int,
    val durationMinutes: Int,
    val availableDays: List<String>,
    val preferredMuscles: List<MuscleGroup>,
    val excludedExercises: List<String>,
    val healthRestrictions: List<String>,
    val notes: String?,
    val trainingExperienceMonths: Int?,
    val priorSports: List<SportType>,
)

@Entity(tableName = "equipment_items")
data class EquipmentEntity(
    @PrimaryKey val id: EquipmentCategory,
    val name: String,
    val categoryName: String,
    val iconName: String,
    val selected: Boolean,
    val owned: Boolean?,
    val minWeightKg: Double?,
    val maxWeightKg: Double?,
    val weightStepKg: Double?,
    val singleDumbbellWeightKg: Double?,
    val notes: String?,
)

@Entity(tableName = "workout_programs")
data class WorkoutProgramEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val goal: String,
    val daysPerWeek: Int,
    val weeklySchedule: List<WeeklyScheduleDay>?,
    val weeklyProgressionPlan: List<ProgramWeekPhase> = emptyList(),
    val isCustom: Boolean,
    val createdAt: String,
    val status: ProgramStatus,
    val pausedAt: String?,
    val completedAt: String?,
    val archivedAt: String?,
    val completionStats: ProgramCompletionStats?,
    val iterationCount: Int,
    val direction: ActiveDirection?,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "program_days",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutProgramEntity::class,
            parentColumns = ["id"],
            childColumns = ["programId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("programId")],
)
data class ProgramDayEntity(
    @PrimaryKey val id: String,
    val programId: String,
    val dayIndex: Int,
    val dayName: String,
    val targetMuscleGroups: List<MuscleGroup>,
    val estimatedDuration: Int,
    val exercises: List<ProgramExerciseTemplate>,
)

data class ProgramWithDays(
    @Embedded val program: WorkoutProgramEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "programId",
    )
    val days: List<ProgramDayEntity>,
)

@Entity(
    tableName = "workout_sessions",
    indices = [
        Index("date"),
        Index("status"),
        Index("programId"),
        Index(value = ["status", "date"]),
        Index(value = ["status", "completedAt"]),
    ],
)
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val programId: String?,
    val programName: String?,
    val programDayId: String?,
    val programDayName: String?,
    val programSnapshot: ProgramSnapshot?,
    val name: String,
    val date: String,
    val startTime: String,
    val endTime: String?,
    val startTimestamp: Long?,
    val endTimestamp: Long?,
    val durationSeconds: Int?,
    val pausedAtTimestamp: Long?,
    val accumulatedPausedMs: Long?,
    val durationMinutes: Int,
    val exercises: List<WorkoutExercise>,
    val totalVolumeKg: Double,
    val completedSets: Int,
    val totalReps: Int?,
    val bodyWeightKgAtWorkout: Double?,
    val notes: String?,
    val status: WorkoutSessionStatus,
    val personalRecords: List<PersonalRecordInfo>,
    val completedAt: Long?,
    val postWorkoutWellbeing: Int?,
    val postWorkoutWellbeingAt: Long?,
    val postWorkoutWellbeingStatus: PostWorkoutWellbeingStatus?,
    val sessionRpe: Int?,
    val occurredAtEpochMs: Long? = null,
)

@Entity(
    tableName = "sport_sessions",
    indices = [
        Index("date"),
        Index("status"),
        Index(value = ["status", "date"]),
    ],
)
data class SportSessionEntity(
    @PrimaryKey val id: String,
    val sportType: SportType,
    val title: String,
    val date: String,
    val startTime: String?,
    val plannedDurationMinutes: Int,
    val actualDurationMinutes: Int?,
    val intensity: ActivityIntensity,
    val rpe: Int?,
    val manualMuscles: List<MuscleGroup>,
    val status: SportSessionStatus,
    val notes: String?,
    val loadScore: Int?,
    val strengthSessionId: String?,
    val completedAt: Long?,
    val occurredAtEpochMs: Long? = null,
)

@Entity(tableName = "weekly_schedule")
data class WeeklyScheduleEntity(
    @PrimaryKey val dayOfWeek: Int,
    val dayName: String,
    val fullDayName: String,
    val activities: List<DayActivityItem>,
)

@Entity(tableName = "custom_activity_days")
data class CustomActivityDayEntity(
    @PrimaryKey val dateStr: String,
    val status: CalendarDayStatus,
)

@Entity(
    tableName = "wellbeing_checkins",
    indices = [Index("date"), Index("createdAt")],
)
data class WellbeingCheckinEntity(
    @PrimaryKey val id: String,
    val date: String,
    val sleepHours: Double?,
    val fatigue: Int?,
    val soreness: Int?,
    val jointPain: Int?,
    val painByMuscle: Map<MuscleGroup, Int>,
    val notes: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "body_measurements",
    indices = [Index("date")],
)
data class BodyMeasurementEntity(
    @PrimaryKey val id: String,
    val date: String,
    val weightKg: Double?,
    val waistCm: Double?,
    val chestCm: Double?,
    val armCm: Double?,
    val thighCm: Double?,
    val notes: String?,
    val createdAt: Long,
)

@Entity(
    tableName = "adaptive_recommendation_history",
    indices = [Index("decidedAt")],
)
data class AdaptiveRecommendationHistoryEntity(
    @PrimaryKey val id: String,
    val recommendationId: String,
    val signature: String,
    val category: AdaptiveRecommendationCategory,
    val severity: AdaptiveRecommendationSeverity,
    val title: String,
    val explanation: String,
    val evidence: List<String>,
    val proposedChange: String,
    val status: AdaptiveRecommendationDecisionStatus,
    val decidedAt: Long,
    val decidedDate: String,
    val appliedDetails: String?,
)

@Entity(tableName = "custom_exercises")
data class CustomExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val nameEn: String,
    val categoryKey: com.formcore.core.model.ExerciseCategoryKey?,
    val categoryNameRu: String,
    val subCategory: String?,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<String>,
    val isBodyweight: Boolean,
    val requiredEquipment: EquipmentCategory,
    val equipmentNameRu: String,
    val location: com.formcore.core.model.ExerciseLocation,
    val type: String,
    val difficulty: String,
    val homeFriendly: Boolean,
    val defaultSets: Int,
    val defaultReps: Int,
    val defaultWeight: Double,
    val defaultRestSeconds: Int,
    val technique: String,
    val alternatives: List<String>,
    val createdAt: Long,
)

@Entity(tableName = "favorite_exercises")
data class FavoriteExerciseEntity(
    @PrimaryKey val exerciseId: String,
    val addedAt: Long,
)

@Entity(tableName = "active_workout_draft")
data class ActiveWorkoutDraftEntity(
    @PrimaryKey val id: Int = 0,
    val sessionId: String,
    val sessionJson: String,
    val updatedAtMs: Long,
)
