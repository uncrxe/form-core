package com.formcore.core.data

import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.FavoriteExerciseEntity
import com.formcore.core.database.mapper.toCustomEntity
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.FormPreferencesDataStore
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.LocalProgramGenerator
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.SafetyStorageSnapshot
import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.StartingWeightRecommender
import com.formcore.core.domain.StartingWeightRequest
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.WorkoutLaunchSafetyEvaluation
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class WorkoutsSnapshot(
    val programs: List<WorkoutProgram>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val equipmentList: List<EquipmentItem>,
    val userParameters: UserFitnessParameters,
    val profile: UserProfile?,
    val checkins: List<WellbeingCheckin>,
    val activeDraft: WorkoutSession?,
    val customExercises: List<ExerciseLibraryItem>,
    val favoriteExerciseIds: Set<String>,
    val activeDirection: ActiveDirection?,
) {
    fun toSafetySnapshot(): SafetyStorageSnapshot = SafetyStorageSnapshot(
        profile = profile,
        userParameters = userParameters,
        checkins = checkins,
        sessions = workoutSessions,
        activeDraft = activeDraft,
        customExercises = customExercises,
    )

    fun toStartingWeightSnapshot(): StartingWeightSnapshot = StartingWeightSnapshot(
        profile = profile,
        userParameters = userParameters,
        checkins = checkins,
        sessions = workoutSessions,
        activeDraft = activeDraft,
        customExercises = customExercises,
        equipmentList = equipmentList,
        sportSessions = sportSessions,
        weeklySchedule = weeklySchedule,
    )
}

interface WorkoutsRepository {
    fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot>
    suspend fun ensureInitialDataSeeded()

    suspend fun saveProgram(program: WorkoutProgram, makePrimaryActive: Boolean = false)
    suspend fun adoptDirectionProgram(
        template: WorkoutProgram,
        syncToSchedule: Boolean,
        selectedDayIndices: List<Int>? = null,
    ): WorkoutProgram

    suspend fun setProgramStatus(programId: String, newStatus: ProgramStatus)
    suspend fun makeProgramPrimary(programId: String)
    suspend fun duplicateProgram(programId: String): WorkoutProgram?
    suspend fun updateProgramGoal(programId: String, newGoal: String)
    suspend fun deleteProgram(programId: String)
    suspend fun syncProgramToSchedule(programId: String, selectedDayIndices: List<Int>? = null)

    suspend fun generateLocalProgram(
        params: GeneratorParams,
        saveImmediately: Boolean = true,
    ): Result<WorkoutProgram>

    suspend fun toggleFavorite(exerciseId: String, isCurrentlyFavorite: Boolean)
    suspend fun saveCustomExercise(exercise: ExerciseLibraryItem)
    suspend fun deleteCustomExercise(exerciseId: String)

    suspend fun saveEquipmentList(items: List<EquipmentItem>)
    suspend fun resetEquipmentToDefaults()
    suspend fun saveUserFitnessParameters(params: UserFitnessParameters)

    fun evaluateWorkoutLaunchSafety(
        snapshot: WorkoutsSnapshot,
        day: ProgramWorkoutDay,
    ): WorkoutLaunchSafetyEvaluation

    suspend fun recordStalePainConfirmationCheckin(
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
    )

    suspend fun startProgramWorkoutDraft(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
    ): WorkoutSession
}

private data class TrainingCoreBundle(
    val programs: List<WorkoutProgram>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val customExercises: List<ExerciseLibraryItem>,
)

private data class UserContextBundle(
    val equipmentList: List<EquipmentItem>,
    val userParameters: UserFitnessParameters,
    val profile: UserProfile?,
    val checkins: List<WellbeingCheckin>,
    val favoriteIds: Set<String>,
)

@Singleton
class DefaultWorkoutsRepository @Inject constructor(
    private val workoutProgramDao: WorkoutProgramDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val userProfileDao: UserProfileDao,
    private val profileDetailsDao: ProfileDetailsDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val preferencesDataStore: FormPreferencesDataStore,
) : WorkoutsRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot> {
        val coreFlow = combine(
            workoutProgramDao.observeProgramsWithDays(),
            workoutSessionDao.observeAllSessions(),
            sportSessionDao.observeAllSportSessions(),
            weeklyScheduleDao.observeWeeklySchedule(),
            exerciseCatalogDao.observeCustomExercises(),
        ) { programEntities, sessionEntities, sportEntities, scheduleEntities, customExEntities ->
            TrainingCoreBundle(
                programs = programEntities.map { it.toDomain() },
                workoutSessions = sessionEntities.map { it.toDomain() },
                sportSessions = sportEntities.map { it.toDomain() },
                weeklySchedule = if (scheduleEntities.isEmpty()) {
                    DEFAULT_WEEKLY_SCHEDULE
                } else {
                    scheduleEntities.map { it.toDomain() }
                },
                customExercises = customExEntities.map { it.toDomain() },
            )
        }

        val userFlow = combine(
            profileDetailsDao.observeEquipment(),
            profileDetailsDao.observeFitnessParameters(),
            userProfileDao.observeProfile(),
            profileDetailsDao.observeWellbeingCheckins(),
            exerciseCatalogDao.observeFavoriteExerciseIds(),
        ) { equipmentEntities, paramsEntity, profileEntity, checkinEntities, favIds ->
            UserContextBundle(
                equipmentList = if (equipmentEntities.isEmpty()) {
                    DEFAULT_EQUIPMENT_LIST
                } else {
                    equipmentEntities.map { it.toDomain() }
                },
                userParameters = paramsEntity?.toDomain() ?: EMPTY_USER_FITNESS_PARAMETERS,
                profile = profileEntity?.toDomain(),
                checkins = checkinEntities.map { it.toDomain() },
                favoriteIds = favIds.toSet(),
            )
        }

        val prefsFlow = combine(
            preferencesDataStore.activeDraftJsonFlow,
            preferencesDataStore.activeDirectionFlow,
        ) { draftJson, activeDir ->
            val decodedDraft = draftJson?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { json.decodeFromString<WorkoutSession>(raw) }.getOrNull()
            }
            decodedDraft to activeDir
        }

        return combine(coreFlow, userFlow, prefsFlow) { core, user, (draft, activeDir) ->
            WorkoutsSnapshot(
                programs = core.programs,
                workoutSessions = core.workoutSessions,
                sportSessions = core.sportSessions,
                weeklySchedule = core.weeklySchedule,
                equipmentList = user.equipmentList,
                userParameters = user.userParameters,
                profile = user.profile,
                checkins = user.checkins,
                activeDraft = draft,
                customExercises = core.customExercises,
                favoriteExerciseIds = user.favoriteIds,
                activeDirection = activeDir,
            )
        }
    }

    override suspend fun ensureInitialDataSeeded() {
        if (weeklyScheduleDao.countDays() == 0) {
            weeklyScheduleDao.upsertSchedule(DEFAULT_WEEKLY_SCHEDULE.map { it.toEntity() })
        }
        if (profileDetailsDao.countEquipment() == 0) {
            profileDetailsDao.upsertEquipment(DEFAULT_EQUIPMENT_LIST.map { it.toEntity() })
        }
    }

    override suspend fun saveProgram(program: WorkoutProgram, makePrimaryActive: Boolean) {
        val existing = workoutProgramDao.getProgramsWithDaysSnapshot()
        if (makePrimaryActive) {
            val activeTarget = program.copy(
                status = ProgramStatus.ACTIVE,
                pausedAt = null,
                archivedAt = null,
            )
            val (programEntity, dayEntities) = activeTarget.toEntity(sortOrder = 0)
            workoutProgramDao.saveProgramWithDays(programEntity, dayEntities)

            val otherUpdated = existing
                .filter { it.program.id != program.id }
                .mapIndexed { idx, withDays -> withDays.program.copy(sortOrder = idx + 1) }
            if (otherUpdated.isNotEmpty()) {
                workoutProgramDao.upsertPrograms(otherUpdated)
            }
            program.direction?.let { preferencesDataStore.setActiveDirection(it) }
        } else {
            val existingSort = existing.firstOrNull { it.program.id == program.id }?.program?.sortOrder
                ?: (existing.maxOfOrNull { it.program.sortOrder }?.plus(1) ?: 0)
            val (programEntity, dayEntities) = program.toEntity(sortOrder = existingSort)
            workoutProgramDao.saveProgramWithDays(programEntity, dayEntities)
        }
    }

    override suspend fun adoptDirectionProgram(
        template: WorkoutProgram,
        syncToSchedule: Boolean,
        selectedDayIndices: List<Int>?,
    ): WorkoutProgram {
        val nowMs = System.currentTimeMillis()
        val todayStr = DateUtils.formatLocalIsoDate(LocalDate.now())
        val adoptedDays = template.workouts.mapIndexed { idx, day ->
            day.copy(id = "w_adopt_${nowMs}_$idx")
        }

        val currentSnapshot = observeWorkoutsSnapshot().first()
        val weightedDays = LocalProgramGenerator.applyStartingWeightsToWorkouts(
            workouts = adoptedDays,
            snapshot = currentSnapshot.toStartingWeightSnapshot(),
        )

        val adoptedProgram = template.copy(
            id = "prog_${template.id}_$nowMs",
            workouts = weightedDays,
            daysPerWeek = weightedDays.size,
            isCustom = true,
            createdAt = todayStr,
            status = ProgramStatus.ACTIVE,
            pausedAt = null,
            completedAt = null,
            archivedAt = null,
            completionStats = null,
            iterationCount = 1,
        )

        saveProgram(adoptedProgram, makePrimaryActive = true)
        if (syncToSchedule) {
            val synced = ProgramStatsCalculator.buildSyncedWeeklySchedule(
                currentSchedule = currentSnapshot.weeklySchedule,
                program = adoptedProgram,
                selectedDayIndices = selectedDayIndices,
                preferredDays = currentSnapshot.userParameters.availableDays,
            )
            weeklyScheduleDao.upsertSchedule(synced.map { it.toEntity() })
            saveProgram(adoptedProgram.copy(weeklySchedule = synced), makePrimaryActive = true)
        }
        return adoptedProgram
    }

    override suspend fun setProgramStatus(programId: String, newStatus: ProgramStatus) {
        val all = workoutProgramDao.getProgramsWithDaysSnapshot()
        val target = all.firstOrNull { it.program.id == programId }?.toDomain() ?: return
        val todayStr = DateUtils.formatLocalIsoDate(LocalDate.now())

        val updatedProgram = when (newStatus) {
            ProgramStatus.ACTIVE -> target.copy(
                status = ProgramStatus.ACTIVE,
                pausedAt = null,
                archivedAt = null,
            )
            ProgramStatus.PAUSED -> target.copy(
                status = ProgramStatus.PAUSED,
                pausedAt = todayStr,
            )
            ProgramStatus.COMPLETED -> {
                val allSessions = workoutSessionDao.observeAllSessions().first().map { it.toDomain() }
                val stats = ProgramStatsCalculator.computeLiveStats(target, allSessions)
                target.copy(
                    status = ProgramStatus.COMPLETED,
                    completedAt = todayStr,
                    completionStats = stats,
                )
            }
            ProgramStatus.ARCHIVED -> target.copy(
                status = ProgramStatus.ARCHIVED,
                archivedAt = todayStr,
            )
        }

        saveProgram(
            program = updatedProgram,
            makePrimaryActive = (newStatus == ProgramStatus.ACTIVE),
        )
    }

    override suspend fun makeProgramPrimary(programId: String) {
        setProgramStatus(programId, ProgramStatus.ACTIVE)
    }

    override suspend fun duplicateProgram(programId: String): WorkoutProgram? {
        val target = workoutProgramDao.getProgramsWithDaysSnapshot()
            .firstOrNull { it.program.id == programId }
            ?.toDomain()
            ?: return null
        val nowMs = System.currentTimeMillis()
        val copyDays = target.workouts.mapIndexed { idx, day ->
            day.copy(id = "w_copy_${nowMs}_$idx")
        }
        val copyProgram = target.copy(
            id = "prog_copy_$nowMs",
            name = "${target.name} (копия)",
            workouts = copyDays,
            createdAt = DateUtils.formatLocalIsoDate(LocalDate.now()),
            status = ProgramStatus.ACTIVE,
            pausedAt = null,
            completedAt = null,
            archivedAt = null,
            completionStats = null,
            iterationCount = 1,
        )
        saveProgram(copyProgram, makePrimaryActive = true)
        return copyProgram
    }

    override suspend fun updateProgramGoal(programId: String, newGoal: String) {
        val target = workoutProgramDao.getProgramsWithDaysSnapshot()
            .firstOrNull { it.program.id == programId }
            ?.toDomain()
            ?: return
        saveProgram(target.copy(goal = newGoal.trim()), makePrimaryActive = false)
    }

    override suspend fun deleteProgram(programId: String) {
        workoutProgramDao.deleteProgram(programId)
    }

    override suspend fun syncProgramToSchedule(programId: String, selectedDayIndices: List<Int>?) {
        val snapshot = observeWorkoutsSnapshot().first()
        val program = snapshot.programs.firstOrNull { it.id == programId } ?: return
        val synced = ProgramStatsCalculator.buildSyncedWeeklySchedule(
            currentSchedule = snapshot.weeklySchedule,
            program = program,
            selectedDayIndices = selectedDayIndices,
            preferredDays = snapshot.userParameters.availableDays,
        )
        weeklyScheduleDao.upsertSchedule(synced.map { it.toEntity() })
        saveProgram(program.copy(weeklySchedule = synced), makePrimaryActive = false)
    }

    override suspend fun generateLocalProgram(
        params: GeneratorParams,
        saveImmediately: Boolean,
    ): Result<WorkoutProgram> = runCatching {
        val snapshot = observeWorkoutsSnapshot().first()
        val availableEquipmentIds = snapshot.equipmentList
            .filter { it.selected || it.owned == true }
            .map { it.id.rawKey }
        val generated = LocalProgramGenerator.generateLocalTemplateProgram(
            params = params,
            availableEquipmentIds = availableEquipmentIds,
            snapshot = snapshot.toStartingWeightSnapshot(),
        )
        if (saveImmediately) {
            saveProgram(generated, makePrimaryActive = true)
        }
        generated
    }

    override suspend fun toggleFavorite(exerciseId: String, isCurrentlyFavorite: Boolean) {
        if (isCurrentlyFavorite) {
            exerciseCatalogDao.deleteFavorite(exerciseId)
        } else {
            exerciseCatalogDao.upsertFavorite(
                FavoriteExerciseEntity(
                    exerciseId = exerciseId,
                    addedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    override suspend fun saveCustomExercise(exercise: ExerciseLibraryItem) {
        val normalizedId = exercise.id.ifBlank { "custom_${System.currentTimeMillis()}" }
        val normalized = exercise.copy(
            id = normalizedId,
            primaryMuscle = MuscleNormalizer.normalizeMuscleKeyPure(exercise.primaryMuscle)
                ?: MuscleGroup.CHEST,
            isCustom = true,
        )
        exerciseCatalogDao.upsertCustomExercise(normalized.toCustomEntity())
    }

    override suspend fun deleteCustomExercise(exerciseId: String) {
        exerciseCatalogDao.deleteCustomExercise(exerciseId)
        exerciseCatalogDao.deleteFavorite(exerciseId)
    }

    override suspend fun saveEquipmentList(items: List<EquipmentItem>) {
        profileDetailsDao.upsertEquipment(items.map { it.toEntity() })
    }

    override suspend fun resetEquipmentToDefaults() {
        profileDetailsDao.clearEquipment()
        profileDetailsDao.upsertEquipment(DEFAULT_EQUIPMENT_LIST.map { it.toEntity() })
    }

    override suspend fun saveUserFitnessParameters(params: UserFitnessParameters) {
        profileDetailsDao.upsertFitnessParameters(params.toEntity())
    }

    override fun evaluateWorkoutLaunchSafety(
        snapshot: WorkoutsSnapshot,
        day: ProgramWorkoutDay,
    ): WorkoutLaunchSafetyEvaluation {
        val candidates = day.exercises.map { ex ->
            ExerciseSafetyCandidate(
                exerciseId = ex.exerciseId,
                name = ex.name,
                targetMuscle = ex.targetMuscle.rawKey,
                secondaryMuscles = ex.secondaryMuscles,
                requiredEquipment = ex.requiredEquipment?.rawKey,
                isBodyweight = ex.isBodyweight,
                targetWeight = ex.targetWeight.takeIf { it > 0.0 },
            )
        }
        return SafetyGuard.evaluateWorkoutLaunchSafetyWithData(
            exercises = candidates,
            data = snapshot.toSafetySnapshot(),
        )
    }

    override suspend fun recordStalePainConfirmationCheckin(
        staleAreas: List<StalePainArea>,
        keepPain: Boolean,
    ) {
        val nowDate = DateUtils.formatLocalIsoDate(LocalDate.now())
        val nowMs = System.currentTimeMillis()
        val existingCheckins = profileDetailsDao.observeWellbeingCheckins().first().map { it.toDomain() }
        val latestToday = existingCheckins.firstOrNull { it.date == nowDate }

        val updatedPainMap = (latestToday?.painByMuscle ?: emptyMap()).toMutableMap()
        var updatedJointPain = latestToday?.jointPain

        for (area in staleAreas) {
            if (area.areaType == "general") {
                updatedJointPain = if (keepPain) maxOf(updatedJointPain ?: 0, area.level) else 0
            } else {
                val muscle = MuscleNormalizer.normalizeMuscleKeyPure(area.zoneKey)
                    ?: MuscleNormalizer.normalizeMuscleKeyPure(area.rawKey)
                if (muscle != null) {
                    updatedPainMap[muscle] = if (keepPain) maxOf(updatedPainMap[muscle] ?: 0, area.level) else 0
                }
            }
        }

        val checkin = WellbeingCheckin(
            id = latestToday?.id ?: "wb_confirm_$nowMs",
            date = nowDate,
            sleepHours = latestToday?.sleepHours,
            fatigue = latestToday?.fatigue,
            soreness = latestToday?.soreness,
            jointPain = updatedJointPain,
            painByMuscle = updatedPainMap,
            notes = if (keepPain) {
                "Актуализация перед тренировкой: дискомфорт подтверждён"
            } else {
                "Актуализация перед тренировкой: боль прошла"
            },
            createdAt = nowMs,
        )
        profileDetailsDao.upsertWellbeingCheckin(checkin.toEntity())
    }

    override suspend fun startProgramWorkoutDraft(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
    ): WorkoutSession {
        val snapshot = observeWorkoutsSnapshot().first()
        val startingSnapshot = snapshot.toStartingWeightSnapshot()
        val nowMs = System.currentTimeMillis()
        val todayStr = DateUtils.formatLocalIsoDate(LocalDate.now())
        val startTimeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

        val exercises = day.exercises.mapIndexed { idx, ex ->
            val rec = StartingWeightRecommender.recommendStartingWeight(
                request = StartingWeightRequest(
                    exerciseId = ex.exerciseId,
                    exerciseName = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    secondaryMuscles = ex.secondaryMuscles,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    isBodyweight = ex.isBodyweight,
                    setsCount = ex.sets.coerceAtLeast(1),
                    targetReps = ex.reps.coerceAtLeast(1),
                    explicitTargetWeight = ex.targetWeight.takeIf { it > 0.0 },
                    explicitTargetWeightOrigin = ex.targetWeightOrigin,
                    goal = program.goal,
                    experience = snapshot.userParameters.level,
                    trainingExperienceMonths = snapshot.userParameters.trainingExperienceMonths,
                    priorSports = snapshot.userParameters.priorSports,
                ),
                snapshot = startingSnapshot,
            )

            val resolvedEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                exerciseId = ex.exerciseId,
                exerciseName = ex.name,
                customExercises = snapshot.customExercises,
                preferredPrimaryMuscle = ex.targetMuscle.rawKey,
            )

            WorkoutExercise(
                id = "ex_${nowMs}_$idx",
                exerciseId = ex.exerciseId ?: resolvedEntry?.id ?: "ex_${idx}_${UUID.randomUUID().toString().take(6)}",
                name = ex.name,
                targetMuscle = ex.targetMuscle,
                secondaryMuscles = ex.secondaryMuscles,
                isBodyweight = ex.isBodyweight,
                requiredEquipment = ex.requiredEquipment ?: resolvedEntry?.requiredEquipment,
                sets = rec.sets,
                restSeconds = ex.restSeconds,
                notes = ex.notes,
                technique = ex.technique ?: resolvedEntry?.technique,
                skipped = false,
            )
        }

        val session = WorkoutSession(
            id = "sess_$nowMs",
            programId = program.id,
            programName = program.name,
            programDayId = day.id,
            programDayName = day.dayName,
            programSnapshot = com.formcore.core.model.ProgramSnapshot(
                programId = program.id,
                programName = program.name,
                dayId = day.id,
                dayName = day.dayName,
                targetMuscleGroups = day.targetMuscleGroups,
                plannedExercises = day.exercises.map { ex ->
                    com.formcore.core.model.ProgramSnapshotExercise(
                        name = ex.name,
                        targetMuscle = ex.targetMuscle,
                        sets = ex.sets,
                        reps = ex.reps,
                        targetWeight = ex.targetWeight.takeIf { it > 0.0 },
                        isBodyweight = ex.isBodyweight,
                        restSeconds = ex.restSeconds,
                    )
                },
            ),
            name = "${program.name} — ${day.dayName}",
            date = todayStr,
            startTime = startTimeStr,
            startTimestamp = nowMs,
            accumulatedPausedMs = 0L,
            durationMinutes = day.estimatedDuration,
            exercises = exercises,
            status = WorkoutSessionStatus.IN_PROGRESS,
        )

        workoutSessionDao.upsertSession(session.toEntity())
        preferencesDataStore.saveActiveWorkoutDraftJson(json.encodeToString(session))
        return session
    }
}
