package com.formcore.core.data

import com.formcore.core.database.DatabaseResetGateway
import com.formcore.core.database.DatabaseSafetyBackupGateway
import com.formcore.core.database.DatabaseTransactionRunner
import com.formcore.core.database.FormDatabase
import com.formcore.core.database.NoOpDatabaseSafetyBackupGateway
import com.formcore.core.database.NoOpDatabaseTransactionRunner
import com.formcore.core.database.dao.ActiveWorkoutDraftDao
import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.ActiveWorkoutDraftEntity
import com.formcore.core.database.entity.CustomActivityDayEntity
import com.formcore.core.database.entity.FavoriteExerciseEntity
import com.formcore.core.database.mapper.toCustomEntity
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.BackupPreferencesSnapshot
import com.formcore.core.datastore.ProfilePreferencesGateway
import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.CsvImportResult
import com.formcore.core.domain.CsvWorkoutImporter
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.FormBackupCodec
import com.formcore.core.domain.FormBackupPayload
import com.formcore.core.domain.ProfileAvatarStorage
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileRepository
import com.formcore.core.domain.ProfileWorkspaceSnapshot
import com.formcore.core.domain.StorageHealthSummary
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton

private data class ProfileMetaBundle(
    val profile: UserProfile,
    val params: UserFitnessParameters,
    val equipment: List<EquipmentItem>,
    val settings: AppSettings,
)

private data class ProfileActivityBundle(
    val workouts: List<WorkoutSession>,
    val sports: List<SportSession>,
    val programs: List<WorkoutProgram>,
    val schedule: List<WeeklyScheduleDay>,
    val rawActivityMap: Map<String, CalendarDayStatus>,
)

private data class ProfileLogsBundle(
    val checkins: List<WellbeingCheckin>,
    val measurements: List<BodyMeasurement>,
    val customExercises: List<ExerciseLibraryItem>,
)

@Singleton
class DefaultProfileRepository @Inject constructor(
    private val userProfileDao: UserProfileDao,
    private val profileDetailsDao: ProfileDetailsDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val workoutProgramDao: WorkoutProgramDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val activityDayDao: ActivityDayDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val preferencesGateway: ProfilePreferencesGateway,
    private val databaseResetGateway: DatabaseResetGateway,
    private val reminderCoordinator: ReminderCoordinator = NoOpReminderCoordinator,
    private val activeWorkoutDraftDao: ActiveWorkoutDraftDao? = null,
    private val transactionRunner: DatabaseTransactionRunner = NoOpDatabaseTransactionRunner,
    private val safetyBackupGateway: DatabaseSafetyBackupGateway = NoOpDatabaseSafetyBackupGateway,
    private val profileAvatarStorage: ProfileAvatarStorage = NoOpProfileAvatarStorage,
    private val restTimerAlertScheduler: RestTimerAlertScheduler = NoOpRestTimerAlertScheduler,
) : ProfileRepository {

    private val backupJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val logger = Logger.getLogger(DefaultProfileRepository::class.java.name)
    private val backupMutex = Mutex()

    override fun observeProfileWorkspace(): Flow<ProfileWorkspaceSnapshot> {
        val metaFlow = combine(
            userProfileDao.observeProfile(),
            profileDetailsDao.observeFitnessParameters(),
            profileDetailsDao.observeEquipment(),
            preferencesGateway.settingsFlow,
        ) { profileEntity, paramsEntity, equipmentEntities, settings ->
            ProfileMetaBundle(
                profile = profileEntity?.toDomain() ?: UserProfile(),
                params = paramsEntity?.toDomain() ?: EMPTY_USER_FITNESS_PARAMETERS,
                equipment = ProfileEngine.mergeEquipmentWithDefaults(equipmentEntities.map { it.toDomain() }),
                settings = settings,
            )
        }.distinctUntilChanged()

        val activityFlow = combine(
            workoutSessionDao.observeCompletedSessions(),
            sportSessionDao.observeAllSportSessions(),
            workoutProgramDao.observeProgramsWithDays(),
            weeklyScheduleDao.observeWeeklySchedule(),
            activityDayDao.observeCustomActivityDays(),
        ) { sessions, sports, programsWithDays, scheduleEntities, customDays ->
            ProfileActivityBundle(
                workouts = sessions.map { it.toDomain() },
                sports = sports.map { it.toDomain() },
                programs = programsWithDays.map { it.toDomain() },
                schedule = if (scheduleEntities.isEmpty()) {
                    DEFAULT_WEEKLY_SCHEDULE
                } else {
                    scheduleEntities.map { it.toDomain() }
                },
                rawActivityMap = customDays.associate { it.dateStr to it.status },
            )
        }.distinctUntilChanged()

        val logsFlow = combine(
            profileDetailsDao.observeWellbeingCheckins(),
            profileDetailsDao.observeBodyMeasurements(),
            exerciseCatalogDao.observeCustomExercises(),
        ) { checkinEntities, measurementEntities, customExerciseEntities ->
            ProfileLogsBundle(
                checkins = checkinEntities.map { it.toDomain() },
                measurements = measurementEntities.map { it.toDomain() },
                customExercises = customExerciseEntities.map { it.toDomain() },
            )
        }.distinctUntilChanged()

        return combine(metaFlow, activityFlow, logsFlow) { meta, activity, logs ->
            ProfileWorkspaceSnapshot(
                userProfile = meta.profile,
                userParameters = meta.params,
                equipmentList = meta.equipment,
                settings = meta.settings,
                workoutSessions = activity.workouts,
                sportSessions = activity.sports,
                programs = activity.programs,
                weeklySchedule = activity.schedule,
                rawActivityMap = activity.rawActivityMap,
                wellbeingCheckins = logs.checkins,
                bodyMeasurements = logs.measurements,
                customExercises = logs.customExercises,
                storageHealth = StorageHealthSummary(
                    schemaVersion = FormDatabase.SCHEMA_VERSION,
                    workoutSessionsCount = activity.workouts.size,
                    programsCount = activity.programs.size,
                    sportSessionsCount = activity.sports.size,
                    wellbeingCheckinsCount = logs.checkins.size,
                    bodyMeasurementsCount = logs.measurements.size,
                    customExercisesCount = logs.customExercises.size,
                ),
            )
        }.distinctUntilChanged()
    }

    override suspend fun updateProfile(
        profile: UserProfile,
        syncToParameters: Boolean,
    ): Result<Unit> = runCatching {
        transactionRunner.runInTransaction {
            val existing = userProfileDao.observeProfile().firstOrNull()?.toDomain()
            val normalized = profile.copy(
                name = profile.name.trim(),
                age = profile.age.coerceAtLeast(0),
                heightCm = profile.heightCm.coerceAtLeast(0),
                weightKg = profile.weightKg.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                fitnessGoal = profile.fitnessGoal.trim().ifBlank { "Развитие мышц" },
                experienceLevel = profile.experienceLevel.trim().ifBlank { "Средний" },
                streakDays = existing?.streakDays ?: profile.streakDays,
                trainingExperienceMonths = profile.trainingExperienceMonths ?: existing?.trainingExperienceMonths,
                priorSports = if (profile.priorSports.isNotEmpty()) profile.priorSports else (existing?.priorSports ?: emptyList()),
                avatarPath = existing?.avatarPath ?: profile.avatarPath?.takeIf { it.isNotBlank() },
            )
            userProfileDao.upsertProfile(normalized.toEntity())

            if (syncToParameters) {
                val currentParams = profileDetailsDao.observeFitnessParameters().firstOrNull()?.toDomain()
                    ?: EMPTY_USER_FITNESS_PARAMETERS
                val syncedParams = currentParams.copy(
                    goal = normalized.fitnessGoal.ifBlank { currentParams.goal },
                    level = normalized.experienceLevel.ifBlank { currentParams.level },
                    trainingExperienceMonths = normalized.trainingExperienceMonths ?: currentParams.trainingExperienceMonths,
                )
                profileDetailsDao.upsertFitnessParameters(syncedParams.toEntity())
            }
        }
    }

    override suspend fun updateProfileAvatarFromUri(sourceUri: String): Result<String> = runCatching {
        val newPath = profileAvatarStorage.saveProcessedAvatarFromUri(sourceUri).getOrThrow()
        var previousPath: String? = null
        try {
            transactionRunner.runInTransaction {
                val existing = userProfileDao.observeProfile().firstOrNull()?.toDomain()
                previousPath = existing?.avatarPath
                val updated = (existing ?: UserProfile()).copy(avatarPath = newPath)
                userProfileDao.upsertProfile(updated.toEntity())
            }
        } catch (ce: CancellationException) {
            withContext(NonCancellable) {
                profileAvatarStorage.deleteAvatarFile(newPath)
            }
            throw ce
        } catch (err: Throwable) {
            withContext(NonCancellable) {
                profileAvatarStorage.deleteAvatarFile(newPath)
            }
            throw err
        }
        val oldPath = previousPath
        if (!oldPath.isNullOrBlank() && oldPath != newPath) {
            runCatching { profileAvatarStorage.deleteAvatarFile(oldPath) }
        }
        newPath
    }

    override suspend fun removeProfileAvatar(): Result<Unit> = runCatching {
        var previousPath: String? = null
        transactionRunner.runInTransaction {
            val existing = userProfileDao.observeProfile().firstOrNull()?.toDomain()
            previousPath = existing?.avatarPath
            if (existing != null && !existing.avatarPath.isNullOrBlank()) {
                userProfileDao.upsertProfile(existing.copy(avatarPath = null).toEntity())
            }
        }
        val oldPath = previousPath
        if (!oldPath.isNullOrBlank()) {
            runCatching { profileAvatarStorage.deleteAvatarFile(oldPath) }
        }
    }

    override suspend fun saveUserParameters(params: UserFitnessParameters): Result<Unit> = runCatching {
        transactionRunner.runInTransaction {
            val clean = params.copy(
                goal = params.goal.trim(),
                level = params.level.trim(),
                location = params.location.trim(),
                daysPerWeek = params.daysPerWeek.coerceIn(0, 7),
                durationMinutes = params.durationMinutes.coerceIn(0, 180),
                excludedExercises = params.excludedExercises.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                healthRestrictions = params.healthRestrictions.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
                notes = params.notes?.trim()?.takeIf { it.isNotEmpty() },
            )
            profileDetailsDao.upsertFitnessParameters(clean.toEntity())

            val existingProfile = userProfileDao.observeProfile().firstOrNull()?.toDomain() ?: UserProfile()
            val updatedProfile = existingProfile.copy(
                fitnessGoal = clean.goal.ifBlank { existingProfile.fitnessGoal },
                experienceLevel = clean.level.ifBlank { existingProfile.experienceLevel },
                trainingExperienceMonths = clean.trainingExperienceMonths ?: existingProfile.trainingExperienceMonths,
                priorSports = clean.priorSports,
            )
            userProfileDao.upsertProfile(updatedProfile.toEntity())
        }
    }

    override suspend fun saveEquipmentList(items: List<EquipmentItem>): Result<Unit> = runCatching {
        val normalized = ProfileEngine.mergeEquipmentWithDefaults(items)
        transactionRunner.runInTransaction {
            profileDetailsDao.replaceEquipmentTransactional(normalized.map { it.toEntity() })
        }
    }

    override suspend fun applyEquipmentPreset(preset: EquipmentPreset): Result<List<EquipmentItem>> = runCatching {
        transactionRunner.runInTransaction {
            val current = profileDetailsDao.observeEquipment().firstOrNull()?.map { it.toDomain() }.orEmpty()
            val updated = ProfileEngine.applyEquipmentPreset(current, preset)
            profileDetailsDao.replaceEquipmentTransactional(updated.map { it.toEntity() })
            updated
        }
    }

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<Unit> = runCatching {
        val before = preferencesGateway.settingsFlow.firstOrNull()
        preferencesGateway.updateSettings(transform)
        val after = preferencesGateway.settingsFlow.firstOrNull()
        if (after != null &&
            (before?.soundOnTimerEnd != after.soundOnTimerEnd || before.vibrateOnTimerEnd != after.vibrateOnTimerEnd)
        ) {
            runCatching {
                val activeTimerRaw = preferencesGateway.exportPreferencesForBackup().activeRestTimerJson
                val activeTimer = activeTimerRaw?.takeIf { it.isNotBlank() }?.let { raw ->
                    try {
                        backupJson.decodeFromString<RestTimerState>(raw)
                    } catch (e: SerializationException) {
                        logger.log(
                            Level.WARNING,
                            "Corrupted active rest timer JSON during settings update (${e::class.simpleName})",
                            e,
                        )
                        null
                    } catch (e: IllegalArgumentException) {
                        logger.log(
                            Level.WARNING,
                            "Invalid active rest timer JSON during settings update (${e::class.simpleName})",
                            e,
                        )
                        null
                    }
                }
                val endMs = activeTimer?.endTimestampMs
                if (activeTimer != null &&
                    endMs != null &&
                    activeTimer.pausedRemainingSeconds == null &&
                    endMs > System.currentTimeMillis()
                ) {
                    restTimerAlertScheduler.scheduleRestTimer(
                        endTimestampMs = endMs,
                        exerciseName = activeTimer.exerciseName,
                        vibrate = after.vibrateOnTimerEnd,
                        sound = after.soundOnTimerEnd,
                    )
                } else {
                    restTimerAlertScheduler.cancelRestTimer()
                }
            }.onFailure { err ->
                logger.log(Level.WARNING, "Failed to reschedule rest timer alarm after settings update", err)
            }
        }
        reminderCoordinator.syncScheduledReminders()
    }

    override suspend fun saveBodyMeasurement(measurement: BodyMeasurement): Result<BodyMeasurement> = runCatching {
        require(DateUtils.isValidIsoDateString(measurement.date)) {
            "Укажите корректную дату замера."
        }
        val hasAnyValue = listOf(
            measurement.weightKg,
            measurement.waistCm,
            measurement.chestCm,
            measurement.armCm,
            measurement.thighCm,
        ).any { it != null && it > 0.0 }
        require(hasAnyValue) {
            "Укажите хотя бы один параметр тела (вес или обхват)."
        }
        val nowMs = System.currentTimeMillis()
        val normalized = measurement.copy(
            id = measurement.id.ifBlank { "bm_${nowMs}_${UUID.randomUUID().toString().take(4)}" },
            notes = measurement.notes?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = if (measurement.createdAt > 0L) measurement.createdAt else nowMs,
        )
        profileDetailsDao.upsertBodyMeasurement(normalized.toEntity())
        normalized
    }

    override suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin> = runCatching {
        require(DateUtils.isValidIsoDateString(checkin.date)) {
            "Укажите корректную дату чек-ина."
        }
        val nowMs = System.currentTimeMillis()
        val normalized = checkin.copy(
            id = checkin.id.ifBlank { "wb_${nowMs}_${UUID.randomUUID().toString().take(4)}" },
            sleepHours = checkin.sleepHours?.coerceIn(0.0, 24.0),
            fatigue = checkin.fatigue?.coerceIn(1, 5),
            soreness = checkin.soreness?.coerceIn(1, 5),
            jointPain = checkin.jointPain?.coerceIn(1, 5),
            notes = checkin.notes?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = if (checkin.createdAt > 0L) checkin.createdAt else nowMs,
        )
        profileDetailsDao.upsertWellbeingCheckin(normalized.toEntity())
        normalized
    }

    private suspend fun captureCurrentBackupState(): Pair<FormBackupPayload, BackupPreferencesSnapshot> {
        val prefsSnapshot = preferencesGateway.exportPreferencesForBackup()
        val activeDraftFromDao = activeWorkoutDraftDao?.getActiveDraftSnapshot()?.sessionJson?.takeIf { it.isNotBlank() }?.let { raw ->
            try {
                backupJson.decodeFromString<WorkoutSession>(raw)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val activeDraftFromPrefs = prefsSnapshot.activeDraftJson?.takeIf { it.isNotBlank() }?.let { raw ->
            try {
                backupJson.decodeFromString<WorkoutSession>(raw)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val activeRestTimer = prefsSnapshot.activeRestTimerJson?.takeIf { it.isNotBlank() }?.let { raw ->
            try {
                backupJson.decodeFromString<RestTimerState>(raw)
            } catch (_: SerializationException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val payload = FormBackupPayload(
            userProfile = userProfileDao.observeProfile().firstOrNull()?.toDomain(),
            userParameters = profileDetailsDao.observeFitnessParameters().firstOrNull()?.toDomain(),
            equipmentList = profileDetailsDao.observeEquipment().firstOrNull().orEmpty().map { it.toDomain() },
            workoutPrograms = workoutProgramDao.getProgramsWithDaysSnapshot().map { it.toDomain() },
            workoutSessions = workoutSessionDao.getCompletedSessionsSnapshot().map { it.toDomain() },
            activeDraft = activeDraftFromDao ?: activeDraftFromPrefs,
            activeRestTimer = activeRestTimer,
            sportSessions = sportSessionDao.observeAllSportSessions().firstOrNull().orEmpty().map { it.toDomain() },
            weeklySchedule = weeklyScheduleDao.observeWeeklySchedule().firstOrNull().orEmpty().map { it.toDomain() },
            customActivityDays = activityDayDao.observeCustomActivityDays().firstOrNull().orEmpty()
                .associate { it.dateStr to it.status },
            wellbeingCheckins = profileDetailsDao.observeWellbeingCheckins().firstOrNull().orEmpty().map { it.toDomain() },
            bodyMeasurements = profileDetailsDao.observeBodyMeasurements().firstOrNull().orEmpty().map { it.toDomain() },
            adaptiveHistory = profileDetailsDao.observeAdaptiveHistory().firstOrNull().orEmpty().map { it.toDomain() },
            customExercises = exerciseCatalogDao.observeCustomExercises().firstOrNull().orEmpty().map { it.toDomain() },
            favoriteExerciseIds = exerciseCatalogDao.observeFavoriteExerciseIds().firstOrNull().orEmpty(),
            appSettings = prefsSnapshot.settings,
            programPlans = prefsSnapshot.programPlans,
            activeDirection = prefsSnapshot.activeDirection,
            anatomyResetTimeMs = prefsSnapshot.anatomyResetTimeMs,
            onboardingCompleted = prefsSnapshot.onboardingCompleted,
        )
        return payload to prefsSnapshot
    }

    private suspend fun replaceRoomFromPayload(payload: FormBackupPayload, nowMs: Long) {
        databaseResetGateway.clearAllTables()

        payload.userProfile?.let { importedProfile ->
            val sanitizedAvatar = importedProfile.avatarPath?.takeIf { path ->
                profileAvatarStorage.isReadableAvatarFile(path)
            }
            userProfileDao.upsertProfile(importedProfile.copy(avatarPath = sanitizedAvatar).toEntity())
        }
        payload.userParameters?.let { profileDetailsDao.upsertFitnessParameters(it.toEntity()) }

        val mergedEquipment = ProfileEngine.mergeEquipmentWithDefaults(payload.equipmentList)
        profileDetailsDao.upsertEquipment(mergedEquipment.map { it.toEntity() })

        val scheduleToRestore = payload.weeklySchedule.ifEmpty { DEFAULT_WEEKLY_SCHEDULE }
        weeklyScheduleDao.upsertSchedule(scheduleToRestore.map { it.toEntity() })

        payload.workoutPrograms.distinctBy { it.id }.forEachIndexed { idx, program ->
            val (progEntity, dayEntities) = program.toEntity(sortOrder = idx)
            workoutProgramDao.saveProgramWithDays(progEntity, dayEntities)
        }

        val uniqueSessions = payload.workoutSessions.distinctBy { it.id }
        if (uniqueSessions.isNotEmpty()) {
            val sessionEntities = uniqueSessions.map { session ->
                session.copy(
                    occurredAtEpochMs = session.occurredAtEpochMs
                        ?: DateUtils.resolveCanonicalEpochMs(session.date, session.completedAt ?: session.startTimestamp),
                ).toEntity()
            }
            workoutSessionDao.upsertSessions(sessionEntities)
        }

        payload.activeDraft?.let { draft ->
            val encodedDraft = backupJson.encodeToString(draft)
            if (activeWorkoutDraftDao != null) {
                activeWorkoutDraftDao.upsertActiveDraft(
                    ActiveWorkoutDraftEntity(
                        id = 0,
                        sessionId = draft.id,
                        sessionJson = encodedDraft,
                        updatedAtMs = draft.startTimestamp ?: nowMs,
                    ),
                )
            }
        }

        val uniqueSports = payload.sportSessions.distinctBy { it.id }
        if (uniqueSports.isNotEmpty()) {
            val sportEntities = uniqueSports.map { sport ->
                sport.copy(
                    occurredAtEpochMs = sport.occurredAtEpochMs
                        ?: DateUtils.resolveCanonicalEpochMs(sport.date, sport.completedAt),
                ).toEntity()
            }
            sportSessionDao.upsertSportSessions(sportEntities)
        }

        if (payload.customActivityDays.isNotEmpty()) {
            activityDayDao.upsertDays(
                payload.customActivityDays.map { (dateStr, status) ->
                    CustomActivityDayEntity(dateStr = dateStr, status = status)
                },
            )
        }

        val uniqueCheckins = payload.wellbeingCheckins.distinctBy { it.id }
        if (uniqueCheckins.isNotEmpty()) {
            profileDetailsDao.upsertWellbeingCheckins(uniqueCheckins.map { it.toEntity() })
        }
        val uniqueMeasurements = payload.bodyMeasurements.distinctBy { it.id }
        if (uniqueMeasurements.isNotEmpty()) {
            profileDetailsDao.upsertBodyMeasurements(uniqueMeasurements.map { it.toEntity() })
        }
        val uniqueAdaptive = payload.adaptiveHistory.distinctBy { it.id }
        if (uniqueAdaptive.isNotEmpty()) {
            profileDetailsDao.upsertAdaptiveHistoryList(uniqueAdaptive.map { it.toEntity() })
        }
        val uniqueCustomExercises = payload.customExercises.distinctBy { it.id }
        if (uniqueCustomExercises.isNotEmpty()) {
            exerciseCatalogDao.upsertCustomExercises(uniqueCustomExercises.map { it.toCustomEntity() })
        }
        val uniqueFavorites = payload.favoriteExerciseIds.distinct()
        if (uniqueFavorites.isNotEmpty()) {
            exerciseCatalogDao.upsertFavorites(
                uniqueFavorites.mapIndexed { idx, id ->
                    FavoriteExerciseEntity(exerciseId = id, addedAt = nowMs - idx)
                },
            )
        }
    }

    override suspend fun exportBackupJson(): Result<String> = backupMutex.withLock {
        runCatching {
            val (payload, _) = captureCurrentBackupState()
            FormBackupCodec.encode(
                payload = payload,
                dbSchemaVersion = FormDatabase.SCHEMA_VERSION,
            )
        }
    }

    override suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary> =
        FormBackupCodec.decodeAndValidate(
            rawJson = rawJson,
            maxSupportedDbSchemaVersion = FormDatabase.SCHEMA_VERSION,
        ).map { it.summary }

    override suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary> = backupMutex.withLock {
        runCatching {
            val validated = FormBackupCodec.decodeAndValidate(
                rawJson = rawJson,
                maxSupportedDbSchemaVersion = FormDatabase.SCHEMA_VERSION,
            ).getOrThrow()

            val payload = validated.envelope.payload
            val draftJsonStr = payload.activeDraft?.let { backupJson.encodeToString(it) }
            val restTimerJsonStr = payload.activeRestTimer?.let { backupJson.encodeToString(it) }
            val targetPrefsSnapshot = BackupPreferencesSnapshot(
                settings = payload.appSettings,
                programPlans = payload.programPlans,
                activeDirection = payload.activeDirection,
                anatomyResetTimeMs = payload.anatomyResetTimeMs,
                activeDraftJson = draftJsonStr,
                activeRestTimerJson = restTimerJsonStr,
                onboardingCompleted = payload.onboardingCompleted,
            )

            // Capture physical + logical safety snapshot BEFORE touching Room or DataStore
            val (preImportPayload, preImportPrefsSnapshot) = captureCurrentBackupState()
            safetyBackupGateway.capturePhysicalSafetyBackup("pre_import")
            runCatching {
                FormBackupCodec.encode(
                    payload = preImportPayload,
                    dbSchemaVersion = FormDatabase.SCHEMA_VERSION,
                )
            }.getOrNull()?.let { preImportJson ->
                safetyBackupGateway.saveInternalAutoBackupJson(preImportJson, "pre_import")
            }

            val nowMs = System.currentTimeMillis()
            var roomCommitted = false
            try {
                transactionRunner.runInTransaction {
                    replaceRoomFromPayload(payload, nowMs)
                }
                roomCommitted = true
                preferencesGateway.restorePreferencesFromBackup(targetPrefsSnapshot)
            } catch (ce: CancellationException) {
                if (roomCommitted) {
                    withContext(NonCancellable) {
                        runCatching {
                            transactionRunner.runInTransaction {
                                replaceRoomFromPayload(preImportPayload, nowMs)
                            }
                        }
                        runCatching {
                            preferencesGateway.restorePreferencesFromBackup(preImportPrefsSnapshot)
                        }
                    }
                }
                throw ce
            } catch (err: Throwable) {
                if (roomCommitted) {
                    withContext(NonCancellable) {
                        runCatching {
                            transactionRunner.runInTransaction {
                                replaceRoomFromPayload(preImportPayload, nowMs)
                            }
                        }
                        runCatching {
                            preferencesGateway.restorePreferencesFromBackup(preImportPrefsSnapshot)
                        }
                    }
                }
                throw err
            }

            val importedRawAvatarPath = payload.userProfile?.avatarPath
            val restoredAvatarPath = importedRawAvatarPath?.takeIf { path ->
                profileAvatarStorage.isReadableAvatarFile(path)
            }
            val oldAvatarPath = preImportPayload.userProfile?.avatarPath
            val importedExplicitlyClearedAvatar = importedRawAvatarPath.isNullOrBlank()
            if (!oldAvatarPath.isNullOrBlank() && oldAvatarPath != restoredAvatarPath && importedExplicitlyClearedAvatar) {
                runCatching { profileAvatarStorage.deleteAvatarFile(oldAvatarPath) }
            }

            runCatching { reminderCoordinator.syncScheduledReminders() }
            validated.summary
        }
    }

    override suspend fun importWorkoutsFromCsv(rawCsv: String): Result<CsvImportResult> = backupMutex.withLock {
        runCatching {
            val existingSessions = workoutSessionDao.getCompletedSessionsSnapshot().map { it.toDomain() }
            val existingCustomExercises = exerciseCatalogDao.observeCustomExercises().firstOrNull()
                .orEmpty()
                .map { it.toDomain() }

            val plan = CsvWorkoutImporter.buildImportPlan(
                rawCsv = rawCsv,
                existingSessions = existingSessions,
                existingCustomExercises = existingCustomExercises,
            ).getOrThrow()

            val nowMs = System.currentTimeMillis()
            if (plan.customExercisesToCreate.isNotEmpty() || plan.sessionsToInsert.isNotEmpty()) {
                transactionRunner.runInTransaction {
                    if (plan.customExercisesToCreate.isNotEmpty()) {
                        exerciseCatalogDao.upsertCustomExercises(
                            plan.customExercisesToCreate.map { it.toCustomEntity(createdAt = nowMs) },
                        )
                    }
                    if (plan.sessionsToInsert.isNotEmpty()) {
                        workoutSessionDao.upsertSessions(
                            plan.sessionsToInsert.map { it.toEntity() },
                        )
                    }
                }
            }

            CsvImportResult(
                format = plan.format,
                addedWorkouts = plan.sessionsToInsert.size,
                addedSets = plan.addedSets,
                createdExercises = plan.customExercisesToCreate.size,
                skippedRows = plan.skippedRows,
                skippedDuplicates = plan.skippedDuplicates,
            )
        }
    }

    override suspend fun resetAllData(): Result<Unit> = backupMutex.withLock {
        runCatching {
            safetyBackupGateway.capturePhysicalSafetyBackup("pre_reset")
            transactionRunner.runInTransaction {
                databaseResetGateway.clearAllTables()
            }
            preferencesGateway.resetAllPreferences()
            runCatching { profileAvatarStorage.clearAllAvatars() }
            runCatching { reminderCoordinator.cancelAllReminders() }
            Unit
        }
    }
}

