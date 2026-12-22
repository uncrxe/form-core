package com.formcore.core.data

import com.formcore.core.database.DatabaseTransactionRunner
import com.formcore.core.database.NoOpDatabaseTransactionRunner
import com.formcore.core.database.dao.ActiveWorkoutDraftDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.ActiveWorkoutDraftEntity
import com.formcore.core.database.entity.FavoriteExerciseEntity
import com.formcore.core.database.mapper.toCustomEntity
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.ProgramPlansPreferencesGateway
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.ExerciseSafetyCandidate
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.LocalProgramGenerator
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.SafetyGuard
import com.formcore.core.domain.SafetyStorageSnapshot
import com.formcore.core.domain.StalePainArea
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.domain.UndulatingUserContext
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.WorkoutLaunchSafetyEvaluation
import com.formcore.core.domain.WorkoutsRepository
import com.formcore.core.domain.WorkoutsSnapshot
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PostWorkoutWellbeingStatus
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetType
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Collections
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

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

private data class PrefsContextBundle(
    val activeDraft: WorkoutSession?,
    val activeRestTimer: RestTimerState?,
    val activeDirection: ActiveDirection?,
    val appSettings: AppSettings,
    val cancelledDraftIds: Set<String>,
    val corruptionWarning: String?,
)

private sealed interface PersistenceCommand {
    data class StartDraft(
        val session: WorkoutSession,
        val result: CompletableDeferred<WorkoutSession>,
    ) : PersistenceCommand

    data class SaveDraft(
        val draft: WorkoutSession,
        val result: CompletableDeferred<Unit>? = null,
    ) : PersistenceCommand

    data class SaveRestTimer(
        val timer: RestTimerState?,
        val result: CompletableDeferred<Unit>? = null,
    ) : PersistenceCommand

    data class UpdateRestTimerSound(
        val enabled: Boolean,
        val result: CompletableDeferred<Unit>? = null,
    ) : PersistenceCommand

    data class CompleteSession(
        val draft: WorkoutSession,
        val notes: String?,
        val sessionRpe: Int?,
        val nowMs: Long,
        val result: CompletableDeferred<Result<WorkoutSession>>,
    ) : PersistenceCommand

    data class CancelDraft(
        val draftId: String?,
        val result: CompletableDeferred<Unit>,
    ) : PersistenceCommand

    data class RecordWellbeing(
        val sessionId: String,
        val rating: Int?,
        val skipped: Boolean,
        val result: CompletableDeferred<Result<WorkoutSession>>,
    ) : PersistenceCommand
}

private data class DraftAndPlansBundle(
    val programPlans: Map<String, ProgramEnginePlan>,
    val daoDraftEntity: ActiveWorkoutDraftEntity?,
    val runtimeWarning: String?,
    val dataStoreWarning: String?,
)

@Singleton
class DefaultWorkoutsRepository(
    private val workoutProgramDao: WorkoutProgramDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val userProfileDao: UserProfileDao,
    private val profileDetailsDao: ProfileDetailsDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val preferencesDataStore: WorkoutsPreferencesGateway,
    persistenceDispatcher: CoroutineDispatcher,
    private val reminderCoordinator: ReminderCoordinator = NoOpReminderCoordinator,
    private val programPlansGateway: ProgramPlansPreferencesGateway? = null,
    private val activeWorkoutDraftDao: ActiveWorkoutDraftDao? = null,
    private val transactionRunner: DatabaseTransactionRunner = NoOpDatabaseTransactionRunner,
    private val restTimerAlertScheduler: RestTimerAlertScheduler = NoOpRestTimerAlertScheduler,
) : WorkoutsRepository {

    @Inject
    constructor(
        workoutProgramDao: WorkoutProgramDao,
        workoutSessionDao: WorkoutSessionDao,
        sportSessionDao: SportSessionDao,
        weeklyScheduleDao: WeeklyScheduleDao,
        userProfileDao: UserProfileDao,
        profileDetailsDao: ProfileDetailsDao,
        exerciseCatalogDao: ExerciseCatalogDao,
        preferencesDataStore: WorkoutsPreferencesGateway,
        reminderCoordinator: ReminderCoordinator,
        programPlansGateway: ProgramPlansPreferencesGateway,
        activeWorkoutDraftDao: ActiveWorkoutDraftDao,
        transactionRunner: DatabaseTransactionRunner,
        restTimerAlertScheduler: RestTimerAlertScheduler,
    ) : this(
        workoutProgramDao = workoutProgramDao,
        workoutSessionDao = workoutSessionDao,
        sportSessionDao = sportSessionDao,
        weeklyScheduleDao = weeklyScheduleDao,
        userProfileDao = userProfileDao,
        profileDetailsDao = profileDetailsDao,
        exerciseCatalogDao = exerciseCatalogDao,
        preferencesDataStore = preferencesDataStore,
        persistenceDispatcher = Dispatchers.IO,
        reminderCoordinator = reminderCoordinator,
        programPlansGateway = programPlansGateway,
        activeWorkoutDraftDao = activeWorkoutDraftDao,
        transactionRunner = transactionRunner,
        restTimerAlertScheduler = restTimerAlertScheduler,
    )

    private val logger = Logger.getLogger(DefaultWorkoutsRepository::class.java.name)
    private val persistenceScope = CoroutineScope(SupervisorJob() + persistenceDispatcher)
    private val persistenceChannel = Channel<PersistenceCommand>(Channel.UNLIMITED)
    private val closedDraftIds: MutableSet<String> = Collections.synchronizedSet(LinkedHashSet())
    private val lastStorageWarning = MutableStateFlow<String?>(null)
    @Volatile
    private var currentActiveDraftId: String? = null

    init {
        persistenceScope.launch {
            for (command in persistenceChannel) {
                withContext(NonCancellable) {
                    executePersistenceCommand(command)
                }
            }
        }
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun observeWorkoutsSnapshot(): Flow<WorkoutsSnapshot> {
        val sessionsFlow = if (activeWorkoutDraftDao == null) {
            workoutSessionDao.observeAllSessions()
        } else {
            workoutSessionDao.observeCompletedSessions()
        }
        val coreFlow = combine(
            workoutProgramDao.observeProgramsWithDays(),
            sessionsFlow,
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
        }.distinctUntilChanged()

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
        }.distinctUntilChanged()

        val prefsFlow = combine(
            preferencesDataStore.activeDraftJsonFlow,
            preferencesDataStore.activeRestTimerJsonFlow,
            preferencesDataStore.activeDirectionFlow,
            preferencesDataStore.settingsFlow,
            preferencesDataStore.cancelledDraftIdsFlow,
        ) { draftJson, timerJson, activeDir, settings, cancelledIds ->
            var corruptionWarning: String? = null
            val decodedDraft = draftJson?.takeIf { it.isNotBlank() }?.let { raw ->
                try {
                    json.decodeFromString<WorkoutSession>(raw)
                } catch (e: SerializationException) {
                    corruptionWarning = "Локальный черновик тренировки повреждён (${e::class.simpleName}); использована резервная копия."
                    null
                } catch (e: IllegalArgumentException) {
                    corruptionWarning = "Локальный черновик тренировки повреждён (${e::class.simpleName}); использована резервная копия."
                    null
                }
            }
            val decodedTimer = timerJson?.takeIf { it.isNotBlank() }?.let { raw ->
                try {
                    json.decodeFromString<RestTimerState>(raw)
                } catch (e: SerializationException) {
                    corruptionWarning = corruptionWarning
                        ?: "Состояние таймера отдыха повреждено (${e::class.simpleName}) и было сброшено."
                    null
                } catch (e: IllegalArgumentException) {
                    corruptionWarning = corruptionWarning
                        ?: "Состояние таймера отдыха повреждено (${e::class.simpleName}) и было сброшено."
                    null
                }
            }
            PrefsContextBundle(
                activeDraft = decodedDraft,
                activeRestTimer = decodedTimer,
                activeDirection = activeDir,
                appSettings = settings,
                cancelledDraftIds = cancelledIds,
                corruptionWarning = corruptionWarning,
            )
        }.distinctUntilChanged()

        val plansFlow = programPlansGateway?.programPlansFlow ?: flowOf(emptyMap())
        val draftDaoFlow = activeWorkoutDraftDao?.observeActiveDraft() ?: flowOf(null)
        val draftAndPlansFlow = combine(
            plansFlow,
            draftDaoFlow,
            lastStorageWarning,
            preferencesDataStore.dataStoreWarningFlow,
        ) { plans, daoEntity, warning, dsWarning ->
            DraftAndPlansBundle(
                programPlans = plans,
                daoDraftEntity = daoEntity,
                runtimeWarning = warning,
                dataStoreWarning = dsWarning,
            )
        }.distinctUntilChanged()

        return combine(coreFlow, userFlow, prefsFlow, draftAndPlansFlow) { core, user, prefs, meta ->
            var daoDecodeWarning: String? = null
            val daoDraft = meta.daoDraftEntity?.sessionJson?.takeIf { it.isNotBlank() }?.let { raw ->
                try {
                    json.decodeFromString<WorkoutSession>(raw)
                } catch (e: SerializationException) {
                    daoDecodeWarning = "Черновик в базе повреждён (${e::class.simpleName}); использована резервная копия."
                    null
                } catch (e: IllegalArgumentException) {
                    daoDecodeWarning = "Черновик в базе повреждён (${e::class.simpleName}); использована резервная копия."
                    null
                }
            }?.takeIf {
                it.status == WorkoutSessionStatus.IN_PROGRESS &&
                    it.id !in closedDraftIds &&
                    it.id !in prefs.cancelledDraftIds
            }

            val legacyInProgress = if (activeWorkoutDraftDao == null) {
                core.workoutSessions
                    .filter {
                        it.status == WorkoutSessionStatus.IN_PROGRESS &&
                            it.id !in closedDraftIds &&
                            it.id !in prefs.cancelledDraftIds
                    }
                    .maxByOrNull { it.startTimestamp ?: 0L }
            } else {
                null
            }

            val completedHistory = if (activeWorkoutDraftDao == null) {
                core.workoutSessions.filter { it.status == WorkoutSessionStatus.COMPLETED }
            } else {
                core.workoutSessions
            }

            val resolvedActiveDraft = when {
                daoDraft != null -> daoDraft
                legacyInProgress != null -> legacyInProgress
                prefs.activeDraft != null &&
                    prefs.activeDraft.status == WorkoutSessionStatus.IN_PROGRESS &&
                    completedHistory.none { it.id == prefs.activeDraft.id } &&
                    prefs.activeDraft.id !in closedDraftIds &&
                    prefs.activeDraft.id !in prefs.cancelledDraftIds -> prefs.activeDraft
                else -> null
            }?.let { draft ->
                val stableExercises = ActiveWorkoutEngine.ensureStableSetIds(draft.exercises)
                if (stableExercises === draft.exercises) draft else draft.copy(exercises = stableExercises)
            }

            val combinedStorageWarning = listOfNotNull(
                prefs.corruptionWarning,
                daoDecodeWarning,
                meta.dataStoreWarning,
                meta.runtimeWarning,
            )
                .distinct()
                .joinToString(" ")
                .takeIf { it.isNotBlank() }

            WorkoutsSnapshot(
                programs = core.programs,
                workoutSessions = completedHistory,
                sportSessions = core.sportSessions,
                weeklySchedule = core.weeklySchedule,
                equipmentList = user.equipmentList,
                userParameters = user.userParameters,
                profile = user.profile,
                checkins = user.checkins,
                activeDraft = resolvedActiveDraft,
                customExercises = core.customExercises,
                favoriteExerciseIds = user.favoriteIds,
                activeDirection = prefs.activeDirection,
                activeRestTimer = prefs.activeRestTimer,
                appSettings = prefs.appSettings,
                storageWarning = combinedStorageWarning,
                programPlans = meta.programPlans,
            )
        }.distinctUntilChanged()
    }

    override suspend fun ensureInitialDataSeeded() {
        transactionRunner.runInTransaction {
            if (weeklyScheduleDao.countDays() == 0) {
                weeklyScheduleDao.upsertSchedule(DEFAULT_WEEKLY_SCHEDULE.map { it.toEntity() })
            }
            if (profileDetailsDao.countEquipment() == 0) {
                profileDetailsDao.upsertEquipment(DEFAULT_EQUIPMENT_LIST.map { it.toEntity() })
            }
        }
        val cancelledIds = preferencesDataStore.cancelledDraftIdsFlow.first()
        if (activeWorkoutDraftDao != null) {
            val currentDaoDraft = activeWorkoutDraftDao.getActiveDraftSnapshot()
            if (currentDaoDraft != null && currentDaoDraft.sessionId in cancelledIds) {
                activeWorkoutDraftDao.clearActiveDraft()
            }
            val legacyInProgress = workoutSessionDao.getSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
            if (legacyInProgress.isNotEmpty()) {
                val surviving = legacyInProgress
                    .filterNot { it.id in cancelledIds }
                    .maxByOrNull { it.startTimestamp ?: 0L }
                if (surviving != null && activeWorkoutDraftDao.getActiveDraftSnapshot() == null) {
                    val domainDraft = surviving.toDomain()
                    activeWorkoutDraftDao.upsertActiveDraft(
                        ActiveWorkoutDraftEntity(
                            id = 0,
                            sessionId = domainDraft.id,
                            sessionJson = json.encodeToString(domainDraft),
                            updatedAtMs = domainDraft.startTimestamp ?: System.currentTimeMillis(),
                        ),
                    )
                }
                workoutSessionDao.deleteSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
            }
        } else if (cancelledIds.isNotEmpty()) {
            val staleRoomDrafts = workoutSessionDao.getSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
                .filter { it.id in cancelledIds }
            staleRoomDrafts.forEach { workoutSessionDao.deleteSession(it.id) }
        }
    }

    override suspend fun saveProgram(program: WorkoutProgram, makePrimaryActive: Boolean) {
        transactionRunner.runInTransaction {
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
            } else {
                val existingSort = existing.firstOrNull { it.program.id == program.id }?.program?.sortOrder
                    ?: (existing.maxOfOrNull { it.program.sortOrder }?.plus(1) ?: 0)
                val (programEntity, dayEntities) = program.toEntity(sortOrder = existingSort)
                workoutProgramDao.saveProgramWithDays(programEntity, dayEntities)
            }
        }
        if (makePrimaryActive) {
            program.direction?.let { preferencesDataStore.setActiveDirection(it) }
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
            compoundStepKg = currentSnapshot.appSettings.compoundWeightStepKg,
            isolationStepKg = currentSnapshot.appSettings.isolationWeightStepKg,
        )

        val adoptedProgram = template.copy(
            id = "prog_${template.id}_$nowMs",
            workouts = weightedDays,
            daysPerWeek = weightedDays.size,
            weeklyProgressionPlan = template.weeklyProgressionPlan.ifEmpty {
                ProgressionEngine.buildWeeklyProgressionPlan(
                    totalWeeks = 4,
                    deloadEveryWeeks = 4,
                    isMobility = template.direction == ActiveDirection.MOBILITY,
                )
            },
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
        programPlansGateway?.let { gateway ->
            val userContext = UndulatingUserContext(
                age = currentSnapshot.profile?.age?.takeIf { it > 0 },
                experience = currentSnapshot.userParameters.level.takeIf { it.isNotBlank() }
                    ?: currentSnapshot.profile?.experienceLevel,
                trainingExperienceMonths = currentSnapshot.userParameters.trainingExperienceMonths
                    ?: currentSnapshot.profile?.trainingExperienceMonths,
                workoutSessions = currentSnapshot.workoutSessions,
                sportSessions = currentSnapshot.sportSessions,
                checkins = currentSnapshot.checkins,
            )
            val basePlan = ProgramPeriodizationEngine.createDefaultPlan(
                program = adoptedProgram,
                preferredDays = currentSnapshot.userParameters.availableDays,
                userContext = userContext,
            )
            val plan = basePlan.copy(
                progression = basePlan.progression.copy(
                    defaultWeightStepKg = currentSnapshot.appSettings.compoundWeightStepKg,
                ),
            )
            gateway.upsertProgramPlan(plan)
        }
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
                val allSessions = workoutSessionDao.getCompletedSessionsSnapshot().map { it.toDomain() }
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
        programPlansGateway?.let { gateway ->
            val sourcePlan = gateway.getProgramPlanSnapshot(programId)
            val copiedPlan = if (sourcePlan != null) {
                sourcePlan.copy(
                    programId = copyProgram.id,
                    periodization = sourcePlan.periodization.copy(
                        currentWeek = 1,
                        cycleNumber = 1,
                        startDateIso = copyProgram.createdAt,
                    ),
                    lastAppliedWeek = null,
                    updatedAtMs = nowMs,
                )
            } else {
                ProgramPeriodizationEngine.createDefaultPlan(program = copyProgram, nowMs = nowMs)
            }
            gateway.upsertProgramPlan(copiedPlan)
        }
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
        transactionRunner.runInTransaction {
            weeklyScheduleDao.upsertSchedule(synced.map { it.toEntity() })
            saveProgram(program.copy(weeklySchedule = synced), makePrimaryActive = false)
        }
        reminderCoordinator.syncScheduledReminders()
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
            compoundStepKg = snapshot.appSettings.compoundWeightStepKg,
            isolationStepKg = snapshot.appSettings.isolationWeightStepKg,
        )
        if (saveImmediately) {
            saveProgram(generated, makePrimaryActive = true)
            programPlansGateway?.let { gateway ->
                val userContext = UndulatingUserContext(
                    age = snapshot.profile?.age?.takeIf { it > 0 },
                    experience = params.experience.takeIf { it.isNotBlank() }
                        ?: snapshot.userParameters.level.takeIf { it.isNotBlank() }
                        ?: snapshot.profile?.experienceLevel,
                    trainingExperienceMonths = params.trainingExperienceMonths
                        ?: snapshot.userParameters.trainingExperienceMonths
                        ?: snapshot.profile?.trainingExperienceMonths,
                    workoutSessions = snapshot.workoutSessions,
                    sportSessions = snapshot.sportSessions,
                    checkins = snapshot.checkins,
                )
                val basePlan = ProgramPeriodizationEngine.createDefaultPlan(
                    program = generated,
                    preferredDays = params.preferredDays.ifEmpty { snapshot.userParameters.availableDays },
                    userContext = userContext,
                )
                val plan = basePlan.copy(
                    progression = basePlan.progression.copy(
                        defaultWeightStepKg = snapshot.appSettings.compoundWeightStepKg,
                    ),
                )
                gateway.upsertProgramPlan(plan)
            }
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
        profileDetailsDao.replaceEquipmentTransactional(items.map { it.toEntity() })
    }

    override suspend fun resetEquipmentToDefaults() {
        profileDetailsDao.replaceEquipmentTransactional(DEFAULT_EQUIPMENT_LIST.map { it.toEntity() })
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
    ): WorkoutSession = startProgramWorkoutDraftForDate(program = program, day = day, overrideDate = null)

    override suspend fun startProgramWorkoutDraftForDate(
        program: WorkoutProgram,
        day: ProgramWorkoutDay,
        overrideDate: String?,
    ): WorkoutSession {
        val snapshot = observeWorkoutsSnapshot().first()
        val startingSnapshot = snapshot.toStartingWeightSnapshot()
        val nowMs = System.currentTimeMillis()
        val todayDate = overrideDate?.takeIf { DateUtils.isValidIsoDateString(it) }
            ?.let { DateUtils.parseIsoDateLocal(it) }
            ?: LocalDate.now()
        val todayStr = DateUtils.formatLocalIsoDate(todayDate)
        val startTimeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

        val userContext = UndulatingUserContext(
            age = snapshot.profile?.age?.takeIf { it > 0 },
            experience = snapshot.userParameters.level.takeIf { it.isNotBlank() }
                ?: snapshot.profile?.experienceLevel,
            trainingExperienceMonths = snapshot.userParameters.trainingExperienceMonths
                ?: snapshot.profile?.trainingExperienceMonths,
            workoutSessions = snapshot.workoutSessions,
            sportSessions = snapshot.sportSessions,
            checkins = snapshot.checkins,
            now = todayDate,
        )
        val activePlan = programPlansGateway?.getProgramPlanSnapshot(program.id)
            ?: snapshot.programPlans[program.id]
            ?: ProgramPeriodizationEngine.createDefaultPlan(
                program = program,
                preferredDays = snapshot.userParameters.availableDays,
                nowMs = nowMs,
                userContext = userContext,
            )
        val cycleState = ProgramPeriodizationEngine.evaluateCycleState(
            program = program,
            plan = activePlan,
            sessions = snapshot.workoutSessions,
            globalWeeklySchedule = snapshot.weeklySchedule,
            today = todayDate,
        )
        val mesocycleWeeks = ProgramPeriodizationEngine.computeMesocycleWeeks(
            plan = activePlan,
            userContext = userContext,
        )
        val currentWeekPrescription = mesocycleWeeks.firstOrNull { it.weekNumber == cycleState.suggestedNextWeek }

        val exercises = day.exercises.mapIndexed { idx, ex ->
            val rec = ProgressionEngine.recommendExercise(
                dayId = day.id,
                dayName = day.dayName,
                exerciseIndex = idx,
                exercise = ex,
                programType = activePlan.programType,
                progression = activePlan.progression,
                compoundStepKg = snapshot.appSettings.compoundWeightStepKg,
                isolationStepKg = snapshot.appSettings.isolationWeightStepKg,
                weekPrescription = currentWeekPrescription,
                snapshot = startingSnapshot,
                now = todayDate,
            )

            val resolvedEntry = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
                exerciseId = ex.exerciseId,
                exerciseName = ex.name,
                customExercises = snapshot.customExercises,
                preferredPrimaryMuscle = ex.targetMuscle.rawKey,
            )
            val isTimed = ProgressionEngine.isTimedExercise(
                exerciseId = ex.exerciseId ?: resolvedEntry?.id,
                exerciseName = ex.name,
                isTimedHint = ex.isTimed,
            )
            val repMin = ex.repsMin ?: if (isTimed) (ex.reps - 15).coerceAtLeast(15) else (ex.reps - 2).coerceAtLeast(1)
            val repMax = ex.repsMax ?: if (isTimed) (ex.reps + 15).coerceAtLeast(repMin) else (ex.reps + 2).coerceAtLeast(repMin)
            val lookupExercise = WorkoutExercise(
                id = "lookup_$idx",
                exerciseId = ex.exerciseId ?: resolvedEntry?.id.orEmpty(),
                name = ex.name,
                targetMuscle = ex.targetMuscle,
                secondaryMuscles = ex.secondaryMuscles,
                isBodyweight = ex.isBodyweight,
                requiredEquipment = ex.requiredEquipment ?: resolvedEntry?.requiredEquipment,
            )
            val lastHistSet = ActiveWorkoutEngine.findPreviousExerciseSets(
                exercise = lookupExercise,
                historicalSessions = snapshot.workoutSessions,
                customExercises = snapshot.customExercises,
            )?.lastOrNull()
            val isDeload = currentWeekPrescription?.isDeload == true
            val programReps = ex.reps.takeIf { it > 0 } ?: repMin
            val recWeight = rec.recommendedWeightKg.takeIf { it > 0.0 }
            val directRecReps = rec.recommendedReps.takeIf { it > 0 }
            val recReps = directRecReps ?: programReps
            val histWeight = lastHistSet?.weightKg?.takeIf { it > 0.0 }
            val histReps = lastHistSet?.reps?.takeIf { it > 0 }

            val setWeight = when {
                rec.isBodyweightOnly -> 0.0
                isDeload -> recWeight
                lastHistSet != null -> {
                    val baseHistWeight = histWeight ?: 0.0
                    if (recWeight != null && recWeight > baseHistWeight) recWeight else histWeight
                }
                else -> recWeight
            }
            val setReps = when {
                isDeload -> recReps
                lastHistSet != null -> directRecReps ?: histReps ?: programReps
                else -> recReps
            }
            val hasPrefilledValues = rec.isBodyweightOnly || setWeight != null || setReps > 0
            val prevWeight = histWeight
            val prevReps = histReps
            val plannedSets = List(rec.recommendedSets.coerceAtLeast(1)) { sIdx ->
                ExerciseSet(
                    setNumber = sIdx + 1,
                    weightKg = setWeight,
                    reps = setReps,
                    completed = false,
                    isAutoFilled = hasPrefilledValues,
                    setType = SetType.WORKING,
                    previousWeightKg = prevWeight,
                    previousReps = prevReps,
                )
            }

            WorkoutExercise(
                id = "ex_${nowMs}_$idx",
                exerciseId = ex.exerciseId ?: resolvedEntry?.id ?: "ex_${idx}_${UUID.randomUUID().toString().take(6)}",
                name = ex.name,
                targetMuscle = ex.targetMuscle,
                secondaryMuscles = ex.secondaryMuscles,
                isBodyweight = ex.isBodyweight,
                requiredEquipment = ex.requiredEquipment ?: resolvedEntry?.requiredEquipment,
                sets = plannedSets,
                restSeconds = ex.restSeconds.takeIf { it > 0 } ?: snapshot.appSettings.defaultRestSeconds,
                notes = ex.notes,
                technique = ex.technique ?: resolvedEntry?.technique,
                skipped = false,
                targetRepsMin = repMin,
                targetRepsMax = repMax,
                isTimed = isTimed,
                progressionRecommendationRu = rec.rationaleRu,
            )
        }

        val stableExercises = ActiveWorkoutEngine.ensureStableSetIds(exercises)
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
            exercises = stableExercises,
            status = WorkoutSessionStatus.IN_PROGRESS,
            occurredAtEpochMs = nowMs,
        )

        val deferred = CompletableDeferred<WorkoutSession>()
        val sendResult = persistenceChannel.trySend(PersistenceCommand.StartDraft(session = session, result = deferred))
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить запуск тренировки в очередь сохранения.")
        }
        return deferred.await()
    }

    override suspend fun startQuickWorkoutDraft(
        overrideDate: String?,
        customName: String,
    ): WorkoutSession {
        val nowMs = System.currentTimeMillis()
        val targetDate = overrideDate?.takeIf { DateUtils.isValidIsoDateString(it) }
            ?: DateUtils.formatLocalIsoDate(LocalDate.now())
        val startTimeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))

        val session = WorkoutSession(
            id = "sess_$nowMs",
            name = customName.ifBlank { "Свободная тренировка" },
            date = targetDate,
            startTime = startTimeStr,
            startTimestamp = nowMs,
            accumulatedPausedMs = 0L,
            durationMinutes = 0,
            exercises = emptyList(),
            status = WorkoutSessionStatus.IN_PROGRESS,
            occurredAtEpochMs = nowMs,
        )

        val deferred = CompletableDeferred<WorkoutSession>()
        val sendResult = persistenceChannel.trySend(PersistenceCommand.StartDraft(session = session, result = deferred))
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить запуск быстрой тренировки в очередь сохранения.")
        }
        return deferred.await()
    }

    override suspend fun repeatWorkoutSession(sourceSession: WorkoutSession): WorkoutSession {
        val nowMs = System.currentTimeMillis()
        val todayStr = DateUtils.formatLocalIsoDate(LocalDate.now())
        val startTimeStr = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val repeatedSession = ActiveWorkoutEngine.createRepeatedWorkoutSession(
            source = sourceSession,
            todayDateIso = todayStr,
            startTimeHHmm = startTimeStr,
            nowMs = nowMs,
        )
        val deferred = CompletableDeferred<WorkoutSession>()
        val sendResult = persistenceChannel.trySend(
            PersistenceCommand.StartDraft(session = repeatedSession, result = deferred),
        )
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить повтор тренировки в очередь сохранения.")
        }
        return deferred.await()
    }

    override suspend fun saveActiveDraft(draft: WorkoutSession) {
        val deferred = CompletableDeferred<Unit>()
        val sendResult = persistenceChannel.trySend(PersistenceCommand.SaveDraft(draft = draft, result = deferred))
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить черновик в очередь сохранения.")
        }
        deferred.await()
    }

    override fun enqueueSaveActiveDraft(draft: WorkoutSession) {
        val sendResult = persistenceChannel.trySend(PersistenceCommand.SaveDraft(draft = draft, result = null))
        if (sendResult.isFailure) {
            lastStorageWarning.value = "Не удалось поставить черновик в очередь сохранения."
        }
    }

    override suspend fun saveRestTimerState(timer: RestTimerState?) {
        val deferred = CompletableDeferred<Unit>()
        val sendResult = persistenceChannel.trySend(PersistenceCommand.SaveRestTimer(timer = timer, result = deferred))
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить таймер отдыха в очередь сохранения.")
        }
        deferred.await()
    }

    override fun enqueueSaveRestTimerState(timer: RestTimerState?) {
        val sendResult = persistenceChannel.trySend(PersistenceCommand.SaveRestTimer(timer = timer, result = null))
        if (sendResult.isFailure) {
            lastStorageWarning.value = "Не удалось поставить таймер отдыха в очередь сохранения."
        }
    }

    override suspend fun setRestTimerSoundEnabled(enabled: Boolean) {
        val deferred = CompletableDeferred<Unit>()
        val sendResult = persistenceChannel.trySend(
            PersistenceCommand.UpdateRestTimerSound(enabled = enabled, result = deferred),
        )
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить изменение звука таймера в очередь сохранения.")
        }
        deferred.await()
    }

    override suspend fun completeWorkoutSession(
        draft: WorkoutSession,
        notes: String?,
        sessionRpe: Int?,
        nowMs: Long,
    ): Result<WorkoutSession> {
        val deferred = CompletableDeferred<Result<WorkoutSession>>()
        val sendResult = persistenceChannel.trySend(
            PersistenceCommand.CompleteSession(
                draft = draft,
                notes = notes,
                sessionRpe = sessionRpe,
                nowMs = nowMs,
                result = deferred,
            ),
        )
        if (sendResult.isFailure) {
            return Result.failure(
                sendResult.exceptionOrNull()
                    ?: IllegalStateException("Не удалось поставить завершение тренировки в очередь сохранения."),
            )
        }
        return deferred.await()
    }

    override suspend fun cancelActiveWorkoutDraft(draftId: String?) {
        val deferred = CompletableDeferred<Unit>()
        val sendResult = persistenceChannel.trySend(PersistenceCommand.CancelDraft(draftId = draftId, result = deferred))
        if (sendResult.isFailure) {
            throw sendResult.exceptionOrNull()
                ?: IllegalStateException("Не удалось поставить отмену тренировки в очередь сохранения.")
        }
        deferred.await()
    }

    override suspend fun recordPostWorkoutWellbeing(
        sessionId: String,
        rating: Int?,
        skipped: Boolean,
    ): Result<WorkoutSession> {
        val deferred = CompletableDeferred<Result<WorkoutSession>>()
        val sendResult = persistenceChannel.trySend(
            PersistenceCommand.RecordWellbeing(
                sessionId = sessionId,
                rating = rating,
                skipped = skipped,
                result = deferred,
            ),
        )
        if (sendResult.isFailure) {
            return Result.failure(
                sendResult.exceptionOrNull()
                    ?: IllegalStateException("Не удалось сохранить оценку самочувствия."),
            )
        }
        return deferred.await()
    }

    private suspend fun executePersistenceCommand(command: PersistenceCommand) {
        when (command) {
            is PersistenceCommand.StartDraft -> {
                val previousActiveId = currentActiveDraftId
                var replacedRoom = false
                var previousDaoDraft: ActiveWorkoutDraftEntity? = null
                var previousInProgress: List<com.formcore.core.database.entity.WorkoutSessionEntity> = emptyList()
                try {
                    val draftJson = json.encodeToString(command.session)
                    closedDraftIds.remove(command.session.id)
                    preferencesDataStore.unmarkDraftCancelled(command.session.id)
                    if (activeWorkoutDraftDao != null) {
                        previousDaoDraft = activeWorkoutDraftDao.getActiveDraftSnapshot()
                        transactionRunner.runInTransaction {
                            activeWorkoutDraftDao.upsertActiveDraft(
                                ActiveWorkoutDraftEntity(
                                    id = 0,
                                    sessionId = command.session.id,
                                    sessionJson = draftJson,
                                    updatedAtMs = command.session.startTimestamp ?: System.currentTimeMillis(),
                                ),
                            )
                            workoutSessionDao.deleteSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
                        }
                    } else {
                        previousInProgress = workoutSessionDao.getSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
                        workoutSessionDao.replaceInProgressSession(command.session.toEntity())
                    }
                    replacedRoom = true
                    preferencesDataStore.saveActiveDraftAndClearRestTimer(draftJson)
                    runCatching { restTimerAlertScheduler.cancelRestTimer() }
                    currentActiveDraftId = command.session.id
                    lastStorageWarning.value = null
                    command.result.complete(command.session)
                } catch (t: Throwable) {
                    if (replacedRoom) {
                        try {
                            if (activeWorkoutDraftDao != null) {
                                if (previousDaoDraft != null) {
                                    activeWorkoutDraftDao.upsertActiveDraft(previousDaoDraft)
                                } else {
                                    activeWorkoutDraftDao.clearActiveDraft()
                                }
                            } else {
                                workoutSessionDao.deleteSession(command.session.id)
                                previousInProgress.forEach { workoutSessionDao.upsertSession(it) }
                            }
                        } catch (rollbackErr: Throwable) {
                            t.addSuppressed(rollbackErr)
                        }
                    }
                    currentActiveDraftId = previousActiveId
                    command.result.completeExceptionally(t)
                }
            }

            is PersistenceCommand.SaveDraft -> {
                try {
                    val draft = command.draft
                    val cancelledIds = preferencesDataStore.cancelledDraftIdsFlow.first()
                    if (draft.id in closedDraftIds || draft.id in cancelledIds) {
                        command.result?.complete(Unit)
                        return
                    }
                    val existing = workoutSessionDao.getSessionById(draft.id)
                    if (existing != null && existing.status != WorkoutSessionStatus.IN_PROGRESS) {
                        closedDraftIds.add(draft.id)
                        command.result?.complete(Unit)
                        return
                    }
                    if (currentActiveDraftId != null && draft.id != currentActiveDraftId && existing == null) {
                        val existingDaoDraft = activeWorkoutDraftDao?.getActiveDraftSnapshot()
                        if (existingDaoDraft?.sessionId != draft.id) {
                            command.result?.complete(Unit)
                            return
                        }
                    }
                    val stableExercises = ActiveWorkoutEngine.ensureStableSetIds(draft.exercises)
                    val normalized = draft.copy(
                        exercises = stableExercises,
                        status = WorkoutSessionStatus.IN_PROGRESS,
                        occurredAtEpochMs = draft.occurredAtEpochMs ?: draft.startTimestamp,
                    )
                    val encoded = json.encodeToString(normalized)
                    currentActiveDraftId = normalized.id
                    if (activeWorkoutDraftDao != null) {
                        activeWorkoutDraftDao.upsertActiveDraft(
                            ActiveWorkoutDraftEntity(
                                id = 0,
                                sessionId = normalized.id,
                                sessionJson = encoded,
                                updatedAtMs = System.currentTimeMillis(),
                            ),
                        )
                    } else {
                        workoutSessionDao.upsertSession(normalized.toEntity())
                    }
                    preferencesDataStore.saveActiveWorkoutDraftJson(encoded)
                    lastStorageWarning.value = null
                    command.result?.complete(Unit)
                } catch (t: Throwable) {
                    if (command.result != null) {
                        command.result.completeExceptionally(t)
                    } else {
                        lastStorageWarning.value = t.message?.takeIf { it.isNotBlank() }
                            ?: "Ошибка фонового сохранения черновика тренировки."
                    }
                }
            }

            is PersistenceCommand.SaveRestTimer -> {
                try {
                    val encoded = command.timer?.let { json.encodeToString(it) }
                    preferencesDataStore.saveActiveRestTimerJson(encoded)
                    rescheduleRestTimerAlert(command.timer)
                    command.result?.complete(Unit)
                } catch (t: Throwable) {
                    if (command.result != null) {
                        command.result.completeExceptionally(t)
                    } else {
                        lastStorageWarning.value = t.message?.takeIf { it.isNotBlank() }
                            ?: "Ошибка сохранения таймера отдыха."
                    }
                }
            }

            is PersistenceCommand.UpdateRestTimerSound -> {
                try {
                    preferencesDataStore.setSoundOnTimerEnd(command.enabled)
                    val activeTimer = preferencesDataStore.activeRestTimerJsonFlow.first()
                        ?.takeIf { it.isNotBlank() }
                        ?.let { raw ->
                            try {
                                json.decodeFromString<RestTimerState>(raw)
                            } catch (e: SerializationException) {
                                logger.log(
                                    Level.WARNING,
                                    "Corrupted active rest timer JSON while updating sound setting (${e::class.simpleName})",
                                    e,
                                )
                                null
                            } catch (e: IllegalArgumentException) {
                                logger.log(
                                    Level.WARNING,
                                    "Invalid active rest timer JSON while updating sound setting (${e::class.simpleName})",
                                    e,
                                )
                                null
                            }
                        }
                    rescheduleRestTimerAlert(activeTimer)
                    command.result?.complete(Unit)
                } catch (t: Throwable) {
                    if (command.result != null) {
                        command.result.completeExceptionally(t)
                    } else {
                        lastStorageWarning.value = t.message?.takeIf { it.isNotBlank() }
                            ?: "Ошибка сохранения настройки звука таймера."
                    }
                }
            }

            is PersistenceCommand.CompleteSession -> {
                try {
                    val draft = command.draft
                    val cancelledIds = preferencesDataStore.cancelledDraftIdsFlow.first()
                    if (draft.id in cancelledIds) {
                        closedDraftIds.add(draft.id)
                        command.result.complete(
                            Result.failure(IllegalStateException("Тренировка была отменена и не может быть завершена.")),
                        )
                        return
                    }
                    val existing = workoutSessionDao.getSessionById(draft.id)
                    if (draft.id in closedDraftIds || existing?.status == WorkoutSessionStatus.COMPLETED) {
                        closedDraftIds.add(draft.id)
                        try {
                            activeWorkoutDraftDao?.clearActiveDraft()
                            preferencesDataStore.clearActiveDraftAndRestTimer()
                        } catch (_: Throwable) {
                            // Room already holds COMPLETED status; avoid masking the already-completed guard.
                        }
                        command.result.complete(
                            Result.failure(IllegalStateException("Тренировка уже завершена.")),
                        )
                        return
                    }
                    val allSessions = workoutSessionDao.getCompletedSessionsSnapshot().map { it.toDomain() }
                    val customExercises = exerciseCatalogDao.observeCustomExercises().first().map { it.toDomain() }
                    val profileWeightKg = userProfileDao.observeProfile().first()?.toDomain()?.weightKg
                    val endTimeStr = Instant.ofEpochMilli(command.nowMs)
                        .atZone(ZoneId.systemDefault())
                        .toLocalTime()
                        .format(DateTimeFormatter.ofPattern("HH:mm"))

                    val finalizedResult = ActiveWorkoutEngine.finalizeCompletedSession(
                        draft = draft,
                        historicalSessions = allSessions,
                        profileWeightKg = profileWeightKg,
                        customExercises = customExercises,
                        notes = command.notes,
                        sessionRpe = command.sessionRpe,
                        endTimestampMs = command.nowMs,
                        endTimeFormatted = endTimeStr,
                    ).map { session ->
                        session.copy(occurredAtEpochMs = session.completedAt ?: command.nowMs)
                    }

                    finalizedResult.onSuccess { completedSession ->
                        transactionRunner.runInTransaction {
                            workoutSessionDao.upsertSession(completedSession.toEntity())
                            activeWorkoutDraftDao?.clearActiveDraft()
                            workoutSessionDao.deleteSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
                        }
                        closedDraftIds.add(completedSession.id)
                        if (currentActiveDraftId == completedSession.id) {
                            currentActiveDraftId = null
                        }
                        try {
                            preferencesDataStore.clearActiveDraftAndRestTimer()
                            runCatching { restTimerAlertScheduler.cancelRestTimer() }
                            lastStorageWarning.value = null
                        } catch (dsErr: Throwable) {
                            lastStorageWarning.value =
                                "Тренировка сохранена, но не удалось очистить локальный кэш черновика: ${dsErr.message ?: "ошибка DataStore"}"
                        }
                        if (programPlansGateway != null && completedSession.programId != null) {
                            try {
                                val targetProgram = workoutProgramDao.getProgramsWithDaysSnapshot()
                                    .firstOrNull { it.program.id == completedSession.programId }
                                    ?.toDomain()
                                if (targetProgram != null && targetProgram.status == ProgramStatus.ACTIVE) {
                                    val userParams = profileDetailsDao.observeFitnessParameters().first()?.toDomain()
                                        ?: EMPTY_USER_FITNESS_PARAMETERS
                                    val profile = userProfileDao.observeProfile().first()?.toDomain()
                                    val sports = sportSessionDao.observeAllSportSessions().first().map { it.toDomain() }
                                    val checkins = profileDetailsDao.observeWellbeingCheckins().first().map { it.toDomain() }
                                    val equipment = profileDetailsDao.observeEquipment().first().let { rows ->
                                        if (rows.isEmpty()) DEFAULT_EQUIPMENT_LIST else rows.map { it.toDomain() }
                                    }
                                    val schedule = weeklyScheduleDao.observeWeeklySchedule().first().let { rows ->
                                        if (rows.isEmpty()) DEFAULT_WEEKLY_SCHEDULE else rows.map { it.toDomain() }
                                    }
                                    val updatedSessions = allSessions.filterNot { it.id == completedSession.id } + completedSession
                                    val evalDate = DateUtils.parseIsoDateLocal(completedSession.date) ?: LocalDate.now()
                                    val userContext = UndulatingUserContext(
                                        age = profile?.age?.takeIf { it > 0 },
                                        experience = userParams.level.takeIf { it.isNotBlank() } ?: profile?.experienceLevel,
                                        trainingExperienceMonths = userParams.trainingExperienceMonths
                                            ?: profile?.trainingExperienceMonths,
                                        workoutSessions = updatedSessions,
                                        sportSessions = sports,
                                        checkins = checkins,
                                        now = evalDate,
                                    )
                                    val plan = programPlansGateway.getProgramPlanSnapshot(targetProgram.id)
                                        ?: ProgramPeriodizationEngine.createDefaultPlan(
                                            program = targetProgram,
                                            preferredDays = userParams.availableDays,
                                            userContext = userContext,
                                        )
                                    if (plan.periodization.autoAdvanceCycles) {
                                        val cycleEval = ProgramPeriodizationEngine.evaluateCycleState(
                                            program = targetProgram,
                                            plan = plan,
                                            sessions = updatedSessions,
                                            globalWeeklySchedule = schedule,
                                            today = evalDate,
                                        )
                                        if (cycleEval.isCycleCompleted) {
                                            val startingSnapshot = StartingWeightSnapshot(
                                                profile = profile,
                                                userParameters = userParams,
                                                checkins = checkins,
                                                sessions = updatedSessions,
                                                customExercises = customExercises,
                                                equipmentList = equipment,
                                                sportSessions = sports,
                                                weeklySchedule = schedule,
                                            )
                                            val nextCycle = ProgramPeriodizationEngine.buildNextCycle(
                                                program = targetProgram,
                                                plan = plan,
                                                snapshot = startingSnapshot,
                                                today = evalDate,
                                            )
                                            saveProgram(nextCycle.updatedProgram, makePrimaryActive = false)
                                            programPlansGateway.upsertProgramPlan(nextCycle.updatedPlan)
                                        } else if (cycleEval.suggestedNextWeek > plan.periodization.currentWeek) {
                                            val nextWeek = cycleEval.suggestedNextWeek
                                            val nextPlan = plan.copy(
                                                periodization = plan.periodization.copy(currentWeek = nextWeek),
                                                lastAppliedWeek = nextWeek,
                                                updatedAtMs = System.currentTimeMillis(),
                                                lastAdaptationFactors = ProgramPeriodizationEngine.buildPeriodizationContextFactors(
                                                    context = userContext,
                                                    program = targetProgram,
                                                ),
                                            )
                                            val weekDays = ProgramPeriodizationEngine.applyWeekPeriodizationToDays(
                                                days = targetProgram.workouts,
                                                plan = nextPlan,
                                                weekNumber = nextWeek,
                                                equipmentList = equipment,
                                                customExercises = customExercises,
                                                userContext = userContext,
                                            )
                                            saveProgram(targetProgram.copy(workouts = weekDays), makePrimaryActive = false)
                                            programPlansGateway.upsertProgramPlan(nextPlan)
                                        }
                                    }
                                }
                            } catch (t: Throwable) {
                                logger.log(
                                    Level.WARNING,
                                    "Program auto-advance failed after completing session ${completedSession.id}",
                                    t,
                                )
                                lastStorageWarning.value =
                                    "Тренировка сохранена, но не удалось автоматически обновить неделю программы: ${t.message?.takeIf { it.isNotBlank() } ?: "внутренняя ошибка"}"
                            }
                        }
                        reminderCoordinator.syncScheduledReminders()
                    }
                    command.result.complete(finalizedResult)
                } catch (t: Throwable) {
                    command.result.complete(Result.failure(t))
                }
            }

            is PersistenceCommand.CancelDraft -> {
                val prevActiveId = currentActiveDraftId
                val newlyClosed = mutableListOf<String>()
                try {
                    val draftId = command.draftId
                    val idsToCancel = linkedSetOf<String>()
                    if (!draftId.isNullOrBlank()) {
                        idsToCancel.add(draftId)
                    }
                    if (!prevActiveId.isNullOrBlank()) {
                        idsToCancel.add(prevActiveId)
                    }
                    activeWorkoutDraftDao?.getActiveDraftSnapshot()?.let { daoDraft ->
                        if (daoDraft.sessionId.isNotBlank()) {
                            idsToCancel.add(daoDraft.sessionId)
                        }
                    }
                    val inProgressList = workoutSessionDao.getSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
                    inProgressList.forEach { idsToCancel.add(it.id) }

                    val rawPrefsDraft = preferencesDataStore.activeDraftJsonFlow.first()
                    if (!rawPrefsDraft.isNullOrBlank()) {
                        try {
                            idsToCancel.add(json.decodeFromString<WorkoutSession>(rawPrefsDraft).id)
                        } catch (_: SerializationException) {
                            // Corrupted draft JSON will still be cleared below.
                        } catch (_: IllegalArgumentException) {
                            // Corrupted draft JSON will still be cleared below.
                        }
                    }

                    idsToCancel.forEach { id ->
                        if (closedDraftIds.add(id)) {
                            newlyClosed.add(id)
                        }
                    }
                    currentActiveDraftId = null

                    // Step 1: Atomically persist cancelled tombstones and clear active draft/timer in DataStore FIRST.
                    try {
                        preferencesDataStore.markDraftCancelledAndClearActive(idsToCancel)
                    } catch (dsErr: Throwable) {
                        newlyClosed.forEach { closedDraftIds.remove(it) }
                        currentActiveDraftId = prevActiveId
                        throw dsErr
                    }

                    // Step 2: Clear active_workout_draft and any legacy IN_PROGRESS rows transactionally in Room.
                    transactionRunner.runInTransaction {
                        activeWorkoutDraftDao?.clearActiveDraft()
                        workoutSessionDao.deleteSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
                        if (!draftId.isNullOrBlank()) {
                            val existing = workoutSessionDao.getSessionById(draftId)
                            if (existing?.status == WorkoutSessionStatus.IN_PROGRESS) {
                                workoutSessionDao.deleteSession(draftId)
                            }
                        }
                    }
                    lastStorageWarning.value = null
                    runCatching { restTimerAlertScheduler.cancelRestTimer() }
                    command.result.complete(Unit)
                } catch (t: Throwable) {
                    command.result.completeExceptionally(t)
                }
            }

            is PersistenceCommand.RecordWellbeing -> {
                try {
                    val existing = workoutSessionDao.getSessionById(command.sessionId)?.toDomain()
                    if (existing == null) {
                        command.result.complete(Result.failure(IllegalStateException("Сессия не найдена")))
                        return
                    }
                    val nowMs = System.currentTimeMillis()
                    val updated = if (command.skipped || command.rating == null) {
                        existing.copy(
                            postWorkoutWellbeing = null,
                            postWorkoutWellbeingAt = nowMs,
                            postWorkoutWellbeingStatus = PostWorkoutWellbeingStatus.SKIPPED,
                        )
                    } else {
                        existing.copy(
                            postWorkoutWellbeing = command.rating.coerceIn(1, 5),
                            postWorkoutWellbeingAt = nowMs,
                            postWorkoutWellbeingStatus = PostWorkoutWellbeingStatus.RATED,
                        )
                    }
                    workoutSessionDao.upsertSession(updated.toEntity())
                    command.result.complete(Result.success(updated))
                } catch (t: Throwable) {
                    command.result.complete(Result.failure(t))
                }
            }
        }
    }

    private suspend fun rescheduleRestTimerAlert(timer: RestTimerState?) {
        runCatching {
            val endMs = timer?.endTimestampMs
            if (timer != null &&
                endMs != null &&
                timer.pausedRemainingSeconds == null &&
                endMs > System.currentTimeMillis()
            ) {
                val settings = preferencesDataStore.settingsFlow.first()
                restTimerAlertScheduler.scheduleRestTimer(
                    endTimestampMs = endMs,
                    exerciseName = timer.exerciseName,
                    vibrate = settings.vibrateOnTimerEnd,
                    sound = settings.soundOnTimerEnd,
                )
            } else {
                restTimerAlertScheduler.cancelRestTimer()
            }
        }.onFailure { scheduleErr ->
            logger.log(Level.WARNING, "Failed to schedule or cancel rest timer alert", scheduleErr)
        }
    }
}
