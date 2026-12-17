package com.formcore.core.database.mapper

import com.formcore.core.database.entity.ProgramDayEntity
import com.formcore.core.database.entity.ProgramWithDays
import com.formcore.core.database.entity.SportSessionEntity
import com.formcore.core.database.entity.UserProfileEntity
import com.formcore.core.database.entity.WeeklyScheduleEntity
import com.formcore.core.database.entity.WorkoutProgramEntity
import com.formcore.core.database.entity.WorkoutSessionEntity
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession

fun UserProfileEntity.toDomain(): UserProfile = UserProfile(
    name = name,
    age = age,
    heightCm = heightCm,
    weightKg = weightKg,
    fitnessGoal = fitnessGoal,
    experienceLevel = experienceLevel,
    streakDays = streakDays,
    trainingExperienceMonths = trainingExperienceMonths,
    priorSports = priorSports,
    avatarPath = avatarPath,
)

fun UserProfile.toEntity(): UserProfileEntity = UserProfileEntity(
    id = 0,
    name = name,
    age = age,
    heightCm = heightCm,
    weightKg = weightKg,
    fitnessGoal = fitnessGoal,
    experienceLevel = experienceLevel,
    streakDays = streakDays,
    trainingExperienceMonths = trainingExperienceMonths,
    priorSports = priorSports,
    avatarPath = avatarPath,
)

fun ProgramDayEntity.toDomain(): ProgramWorkoutDay = ProgramWorkoutDay(
    id = id,
    dayName = dayName,
    targetMuscleGroups = targetMuscleGroups,
    estimatedDuration = estimatedDuration,
    exercises = exercises,
)

fun ProgramWithDays.toDomain(): WorkoutProgram = WorkoutProgram(
    id = program.id,
    name = program.name,
    description = program.description,
    goal = program.goal,
    daysPerWeek = program.daysPerWeek,
    workouts = days.sortedBy { it.dayIndex }.map { it.toDomain() },
    weeklySchedule = program.weeklySchedule,
    weeklyProgressionPlan = program.weeklyProgressionPlan,
    isCustom = program.isCustom,
    createdAt = program.createdAt,
    status = program.status,
    pausedAt = program.pausedAt,
    completedAt = program.completedAt,
    archivedAt = program.archivedAt,
    completionStats = program.completionStats,
    iterationCount = program.iterationCount,
    direction = program.direction,
)

fun WorkoutProgram.toEntity(sortOrder: Int = 0): Pair<WorkoutProgramEntity, List<ProgramDayEntity>> {
    val programEntity = WorkoutProgramEntity(
        id = id,
        name = name,
        description = description,
        goal = goal,
        daysPerWeek = daysPerWeek,
        weeklySchedule = weeklySchedule,
        weeklyProgressionPlan = weeklyProgressionPlan,
        isCustom = isCustom,
        createdAt = createdAt,
        status = status,
        pausedAt = pausedAt,
        completedAt = completedAt,
        archivedAt = archivedAt,
        completionStats = completionStats,
        iterationCount = iterationCount,
        direction = direction,
        sortOrder = sortOrder,
    )
    val dayEntities = workouts.mapIndexed { idx, day ->
        ProgramDayEntity(
            id = day.id,
            programId = id,
            dayIndex = idx,
            dayName = day.dayName,
            targetMuscleGroups = day.targetMuscleGroups,
            estimatedDuration = day.estimatedDuration,
            exercises = day.exercises,
        )
    }
    return programEntity to dayEntities
}

fun WorkoutSessionEntity.toDomain(): WorkoutSession = WorkoutSession(
    id = id,
    programId = programId,
    programName = programName,
    programDayId = programDayId,
    programDayName = programDayName,
    programSnapshot = programSnapshot,
    name = name,
    date = date,
    startTime = startTime,
    endTime = endTime,
    startTimestamp = startTimestamp,
    endTimestamp = endTimestamp,
    durationSeconds = durationSeconds,
    pausedAtTimestamp = pausedAtTimestamp,
    accumulatedPausedMs = accumulatedPausedMs,
    durationMinutes = durationMinutes,
    exercises = exercises,
    totalVolumeKg = totalVolumeKg,
    completedSets = completedSets,
    totalReps = totalReps,
    bodyWeightKgAtWorkout = bodyWeightKgAtWorkout,
    notes = notes,
    status = status,
    personalRecords = personalRecords,
    completedAt = completedAt,
    postWorkoutWellbeing = postWorkoutWellbeing,
    postWorkoutWellbeingAt = postWorkoutWellbeingAt,
    postWorkoutWellbeingStatus = postWorkoutWellbeingStatus,
    sessionRpe = sessionRpe,
    occurredAtEpochMs = occurredAtEpochMs,
)

fun WorkoutSession.toEntity(): WorkoutSessionEntity = WorkoutSessionEntity(
    id = id,
    programId = programId,
    programName = programName,
    programDayId = programDayId,
    programDayName = programDayName,
    programSnapshot = programSnapshot,
    name = name,
    date = date,
    startTime = startTime,
    endTime = endTime,
    startTimestamp = startTimestamp,
    endTimestamp = endTimestamp,
    durationSeconds = durationSeconds,
    pausedAtTimestamp = pausedAtTimestamp,
    accumulatedPausedMs = accumulatedPausedMs,
    durationMinutes = durationMinutes,
    exercises = exercises,
    totalVolumeKg = totalVolumeKg,
    completedSets = completedSets,
    totalReps = totalReps,
    bodyWeightKgAtWorkout = bodyWeightKgAtWorkout,
    notes = notes,
    status = status,
    personalRecords = personalRecords,
    completedAt = completedAt,
    postWorkoutWellbeing = postWorkoutWellbeing,
    postWorkoutWellbeingAt = postWorkoutWellbeingAt,
    postWorkoutWellbeingStatus = postWorkoutWellbeingStatus,
    sessionRpe = sessionRpe,
    occurredAtEpochMs = occurredAtEpochMs ?: completedAt ?: startTimestamp,
)

fun SportSessionEntity.toDomain(): SportSession = SportSession(
    id = id,
    sportType = sportType,
    title = title,
    date = date,
    startTime = startTime,
    plannedDurationMinutes = plannedDurationMinutes,
    actualDurationMinutes = actualDurationMinutes,
    intensity = intensity,
    rpe = rpe,
    manualMuscles = manualMuscles,
    status = status,
    notes = notes,
    loadScore = loadScore,
    strengthSessionId = strengthSessionId,
    completedAt = completedAt,
    occurredAtEpochMs = occurredAtEpochMs,
)

fun SportSession.toEntity(): SportSessionEntity = SportSessionEntity(
    id = id,
    sportType = sportType,
    title = title,
    date = date,
    startTime = startTime,
    plannedDurationMinutes = plannedDurationMinutes,
    actualDurationMinutes = actualDurationMinutes,
    intensity = intensity,
    rpe = rpe,
    manualMuscles = manualMuscles,
    status = status,
    notes = notes,
    loadScore = loadScore,
    strengthSessionId = strengthSessionId,
    completedAt = completedAt,
    occurredAtEpochMs = occurredAtEpochMs ?: completedAt,
)

fun WeeklyScheduleEntity.toDomain(): WeeklyScheduleDay = WeeklyScheduleDay(
    dayOfWeek = dayOfWeek,
    dayName = dayName,
    fullDayName = fullDayName,
    activities = activities,
)

fun WeeklyScheduleDay.toEntity(): WeeklyScheduleEntity = WeeklyScheduleEntity(
    dayOfWeek = dayOfWeek,
    dayName = dayName,
    fullDayName = fullDayName,
    activities = activities,
)

fun com.formcore.core.database.entity.EquipmentEntity.toDomain(): com.formcore.core.model.EquipmentItem =
    com.formcore.core.model.EquipmentItem(
        id = id,
        name = name,
        categoryName = categoryName,
        iconName = iconName,
        selected = selected,
        owned = owned,
        minWeightKg = minWeightKg,
        maxWeightKg = maxWeightKg,
        weightStepKg = weightStepKg,
        singleDumbbellWeightKg = singleDumbbellWeightKg,
        notes = notes,
    )

fun com.formcore.core.model.EquipmentItem.toEntity(): com.formcore.core.database.entity.EquipmentEntity =
    com.formcore.core.database.entity.EquipmentEntity(
        id = id,
        name = name,
        categoryName = categoryName,
        iconName = iconName,
        selected = selected,
        owned = owned,
        minWeightKg = minWeightKg,
        maxWeightKg = maxWeightKg,
        weightStepKg = weightStepKg,
        singleDumbbellWeightKg = singleDumbbellWeightKg,
        notes = notes,
    )

fun com.formcore.core.database.entity.UserFitnessParametersEntity.toDomain(): com.formcore.core.model.UserFitnessParameters =
    com.formcore.core.model.UserFitnessParameters(
        goal = goal,
        level = level,
        location = location,
        daysPerWeek = daysPerWeek,
        durationMinutes = durationMinutes,
        availableDays = availableDays,
        preferredMuscles = preferredMuscles,
        excludedExercises = excludedExercises,
        healthRestrictions = healthRestrictions,
        notes = notes,
        trainingExperienceMonths = trainingExperienceMonths,
        priorSports = priorSports,
    )

fun com.formcore.core.model.UserFitnessParameters.toEntity(): com.formcore.core.database.entity.UserFitnessParametersEntity =
    com.formcore.core.database.entity.UserFitnessParametersEntity(
        id = 0,
        goal = goal,
        level = level,
        location = location,
        daysPerWeek = daysPerWeek,
        durationMinutes = durationMinutes,
        availableDays = availableDays,
        preferredMuscles = preferredMuscles,
        excludedExercises = excludedExercises,
        healthRestrictions = healthRestrictions,
        notes = notes,
        trainingExperienceMonths = trainingExperienceMonths,
        priorSports = priorSports,
    )

fun com.formcore.core.database.entity.WellbeingCheckinEntity.toDomain(): com.formcore.core.model.WellbeingCheckin =
    com.formcore.core.model.WellbeingCheckin(
        id = id,
        date = date,
        sleepHours = sleepHours,
        fatigue = fatigue,
        soreness = soreness,
        jointPain = jointPain,
        painByMuscle = painByMuscle,
        notes = notes,
        createdAt = createdAt,
    )

fun com.formcore.core.model.WellbeingCheckin.toEntity(): com.formcore.core.database.entity.WellbeingCheckinEntity =
    com.formcore.core.database.entity.WellbeingCheckinEntity(
        id = id,
        date = date,
        sleepHours = sleepHours,
        fatigue = fatigue,
        soreness = soreness,
        jointPain = jointPain,
        painByMuscle = painByMuscle,
        notes = notes,
        createdAt = createdAt,
    )

fun com.formcore.core.database.entity.CustomExerciseEntity.toDomain(): com.formcore.core.model.ExerciseLibraryItem =
    com.formcore.core.model.ExerciseLibraryItem(
        id = id,
        name = name,
        nameEn = nameEn,
        categoryKey = categoryKey,
        categoryNameRu = categoryNameRu,
        subCategory = subCategory,
        primaryMuscle = primaryMuscle,
        secondaryMuscles = secondaryMuscles,
        isBodyweight = isBodyweight,
        requiredEquipment = requiredEquipment,
        equipmentNameRu = equipmentNameRu,
        location = location,
        type = type,
        difficulty = difficulty,
        homeFriendly = homeFriendly,
        defaultSets = defaultSets,
        defaultReps = defaultReps,
        defaultWeight = defaultWeight,
        defaultRestSeconds = defaultRestSeconds,
        technique = technique,
        alternatives = alternatives,
        isCustom = true,
    )

fun com.formcore.core.model.ExerciseLibraryItem.toCustomEntity(
    createdAt: Long = System.currentTimeMillis(),
): com.formcore.core.database.entity.CustomExerciseEntity =
    com.formcore.core.database.entity.CustomExerciseEntity(
        id = id,
        name = name,
        nameEn = nameEn,
        categoryKey = categoryKey,
        categoryNameRu = categoryNameRu,
        subCategory = subCategory,
        primaryMuscle = primaryMuscle,
        secondaryMuscles = secondaryMuscles,
        isBodyweight = isBodyweight,
        requiredEquipment = requiredEquipment,
        equipmentNameRu = equipmentNameRu,
        location = location,
        type = type,
        difficulty = difficulty,
        homeFriendly = homeFriendly,
        defaultSets = defaultSets,
        defaultReps = defaultReps,
        defaultWeight = defaultWeight,
        defaultRestSeconds = defaultRestSeconds,
        technique = technique,
        alternatives = alternatives,
        createdAt = createdAt,
    )

fun com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity.toDomain():
    com.formcore.core.model.AdaptiveRecommendationHistoryEntry =
    com.formcore.core.model.AdaptiveRecommendationHistoryEntry(
        id = id,
        recommendationId = recommendationId,
        signature = signature,
        category = category,
        severity = severity,
        title = title,
        explanation = explanation,
        evidence = evidence,
        proposedChange = proposedChange,
        status = status,
        decidedAt = decidedAt,
        decidedDate = decidedDate,
        appliedDetails = appliedDetails,
    )

fun com.formcore.core.model.AdaptiveRecommendationHistoryEntry.toEntity():
    com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity =
    com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity(
        id = id,
        recommendationId = recommendationId,
        signature = signature,
        category = category,
        severity = severity,
        title = title,
        explanation = explanation,
        evidence = evidence,
        proposedChange = proposedChange,
        status = status,
        decidedAt = decidedAt,
        decidedDate = decidedDate,
        appliedDetails = appliedDetails,
    )

fun com.formcore.core.database.entity.BodyMeasurementEntity.toDomain():
    com.formcore.core.model.BodyMeasurement =
    com.formcore.core.model.BodyMeasurement(
        id = id,
        date = date,
        weightKg = weightKg,
        waistCm = waistCm,
        chestCm = chestCm,
        armCm = armCm,
        thighCm = thighCm,
        notes = notes,
        createdAt = createdAt,
    )

fun com.formcore.core.model.BodyMeasurement.toEntity():
    com.formcore.core.database.entity.BodyMeasurementEntity =
    com.formcore.core.database.entity.BodyMeasurementEntity(
        id = id,
        date = date,
        weightKg = weightKg,
        waistCm = waistCm,
        chestCm = chestCm,
        armCm = armCm,
        thighCm = thighCm,
        notes = notes,
        createdAt = createdAt,
    )

