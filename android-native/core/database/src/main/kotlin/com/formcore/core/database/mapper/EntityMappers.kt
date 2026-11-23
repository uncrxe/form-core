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
