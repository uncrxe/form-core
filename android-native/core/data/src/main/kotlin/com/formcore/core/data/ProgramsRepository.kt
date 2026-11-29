package com.formcore.core.data

import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.mapper.toDomain
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.ProgramPlansPreferencesGateway
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.LocalProgramGenerator
import com.formcore.core.domain.ProgramPeriodizationEngine
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgressionConfig
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class ProgramsSnapshot(
    val programs: List<WorkoutProgram>,
    val plansByProgramId: Map<String, ProgramEnginePlan>,
    val workoutSessions: List<WorkoutSession>,
    val sportSessions: List<SportSession>,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val customDayStatuses: Map<String, CalendarDayStatus>,
    val equipmentList: List<EquipmentItem>,
    val userParameters: UserFitnessParameters,
    val profile: UserProfile?,
    val checkins: List<WellbeingCheckin>,
    val customExercises: List<ExerciseLibraryItem>,
) {
    fun toStartingWeightSnapshot(): StartingWeightSnapshot = StartingWeightSnapshot(
        profile = profile,
        userParameters = userParameters,
        checkins = checkins,
        sessions = workoutSessions,
        customExercises = customExercises,
        equipmentList = equipmentList,
        sportSessions = sportSessions,
        weeklySchedule = weeklySchedule,
    )
}

data class AdaptiveProgramGenerationRequest(
    val customName: String? = null,
    val programType: ProgramType,
    val daysPerWeek: Int,
    val durationMinutes: Int,
    val experience: String,
    val location: String,
    val preferredWeekdays: List<Int>,
    val preferredMuscles: List<MuscleGroup> = emptyList(),
    val healthRestrictions: List<String> = emptyList(),
    val excludedExercises: List<String> = emptyList(),
    val periodization: PeriodizationConfig,
    val progression: ProgressionConfig,
    val syncToSchedule: Boolean = true,
)

interface ProgramsRepository {
    fun observeProgramsSnapshot(): Flow<ProgramsSnapshot>

    suspend fun saveProgramWithPlan(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        makePrimaryActive: Boolean = false,
        syncToSchedule: Boolean = false,
    ): WorkoutProgram

    suspend fun duplicateProgramWithPlan(programId: String): Result<Pair<WorkoutProgram, ProgramEnginePlan>>

    suspend fun deleteProgramWithPlan(programId: String)

    suspend fun setProgramStatus(programId: String, newStatus: ProgramStatus)

    suspend fun saveProgramPlanConfig(
        plan: ProgramEnginePlan,
        syncToSchedule: Boolean = false,
    )

    suspend fun generateAdaptiveProgram(
        request: AdaptiveProgramGenerationRequest,
        saveImmediately: Boolean = true,
    ): Result<Pair<WorkoutProgram, ProgramEnginePlan>>
}

private data class ProgramsDbCoreBundle(
    val programs: List<WorkoutProgram>,
    val sessions: List<WorkoutSession>,
    val sports: List<SportSession>,
    val weeklySchedule: List<WeeklyScheduleDay>,
    val customDayStatuses: Map<String, CalendarDayStatus>,
)

private data class ProgramsUserContextBundle(
    val equipmentList: List<EquipmentItem>,
    val userParameters: UserFitnessParameters,
    val profile: UserProfile?,
    val checkins: List<WellbeingCheckin>,
    val customExercises: List<ExerciseLibraryItem>,
)

@Singleton
class DefaultProgramsRepository @Inject constructor(
    private val workoutProgramDao: WorkoutProgramDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val activityDayDao: ActivityDayDao,
    private val userProfileDao: UserProfileDao,
    private val profileDetailsDao: ProfileDetailsDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val workoutsPreferencesGateway: WorkoutsPreferencesGateway,
    private val programPlansGateway: ProgramPlansPreferencesGateway,
) : ProgramsRepository {

    override fun observeProgramsSnapshot(): Flow<ProgramsSnapshot> {
        val coreFlow = combine(
            workoutProgramDao.observeProgramsWithDays(),
            workoutSessionDao.observeAllSessions(),
            sportSessionDao.observeAllSportSessions(),
            weeklyScheduleDao.observeWeeklySchedule(),
            activityDayDao.observeCustomActivityDays(),
        ) { programEntities, sessionEntities, sportEntities, scheduleEntities, activityDays ->
            ProgramsDbCoreBundle(
                programs = programEntities.map { it.toDomain() },
                sessions = sessionEntities.map { it.toDomain() },
                sports = sportEntities.map { it.toDomain() },
                weeklySchedule = if (scheduleEntities.isEmpty()) {
                    DEFAULT_WEEKLY_SCHEDULE
                } else {
                    scheduleEntities.map { it.toDomain() }
                },
                customDayStatuses = activityDays.associate { it.dateStr to it.status },
            )
        }

        val userFlow = combine(
            profileDetailsDao.observeEquipment(),
            profileDetailsDao.observeFitnessParameters(),
            userProfileDao.observeProfile(),
            profileDetailsDao.observeWellbeingCheckins(),
            exerciseCatalogDao.observeCustomExercises(),
        ) { equipmentEntities, paramsEntity, profileEntity, checkinEntities, customExEntities ->
            ProgramsUserContextBundle(
                equipmentList = if (equipmentEntities.isEmpty()) {
                    DEFAULT_EQUIPMENT_LIST
                } else {
                    equipmentEntities.map { it.toDomain() }
                },
                userParameters = paramsEntity?.toDomain() ?: EMPTY_USER_FITNESS_PARAMETERS,
                profile = profileEntity?.toDomain(),
                checkins = checkinEntities.map { it.toDomain() },
                customExercises = customExEntities.map { it.toDomain() },
            )
        }

        return combine(coreFlow, userFlow, programPlansGateway.programPlansFlow) { core, user, storedPlans ->
            val resolvedPlans = core.programs.associate { program ->
                val plan = storedPlans[program.id] ?: ProgramPeriodizationEngine.createDefaultPlan(
                    program = program,
                    preferredDays = user.userParameters.availableDays,
                )
                program.id to plan
            }
            ProgramsSnapshot(
                programs = core.programs,
                plansByProgramId = resolvedPlans,
                workoutSessions = core.sessions,
                sportSessions = core.sports,
                weeklySchedule = core.weeklySchedule,
                customDayStatuses = core.customDayStatuses,
                equipmentList = user.equipmentList,
                userParameters = user.userParameters,
                profile = user.profile,
                checkins = user.checkins,
                customExercises = user.customExercises,
            )
        }
    }

    override suspend fun saveProgramWithPlan(
        program: WorkoutProgram,
        plan: ProgramEnginePlan,
        makePrimaryActive: Boolean,
        syncToSchedule: Boolean,
    ): WorkoutProgram {
        val currentSchedule = weeklyScheduleDao.observeWeeklySchedule().first().let { rows ->
            if (rows.isEmpty()) DEFAULT_WEEKLY_SCHEDULE else rows.map { it.toDomain() }
        }
        val cleanWeekdays = plan.scheduledWeekdays
            .filter { it in 0..6 }
            .distinct()
            .sorted()

        var programToSave = program.copy(
            daysPerWeek = program.workouts.size.coerceAtLeast(1),
        )

        if (syncToSchedule && programToSave.workouts.isNotEmpty()) {
            val syncedSchedule = ProgramStatsCalculator.buildSyncedWeeklySchedule(
                currentSchedule = currentSchedule,
                program = programToSave,
                selectedDayIndices = cleanWeekdays.takeIf { it.isNotEmpty() },
            )
            weeklyScheduleDao.upsertSchedule(syncedSchedule.map { it.toEntity() })
            programToSave = programToSave.copy(weeklySchedule = syncedSchedule)
        }

        val existing = workoutProgramDao.getProgramsWithDaysSnapshot()
        if (makePrimaryActive) {
            val activeTarget = programToSave.copy(
                status = ProgramStatus.ACTIVE,
                pausedAt = null,
                archivedAt = null,
            )
            val (programEntity, dayEntities) = activeTarget.toEntity(sortOrder = 0)
            workoutProgramDao.saveProgramWithDays(programEntity, dayEntities)
            val others = existing
                .filter { it.program.id != activeTarget.id }
                .mapIndexed { idx, withDays -> withDays.program.copy(sortOrder = idx + 1) }
            if (others.isNotEmpty()) {
                workoutProgramDao.upsertPrograms(others)
            }
            activeTarget.direction?.let { workoutsPreferencesGateway.setActiveDirection(it) }
            programToSave = activeTarget
        } else {
            val existingSort = existing.firstOrNull { it.program.id == programToSave.id }?.program?.sortOrder
                ?: (existing.maxOfOrNull { it.program.sortOrder }?.plus(1) ?: 0)
            val (programEntity, dayEntities) = programToSave.toEntity(sortOrder = existingSort)
            workoutProgramDao.saveProgramWithDays(programEntity, dayEntities)
        }

        val normalizedPlan = plan.copy(
            programId = programToSave.id,
            scheduledWeekdays = cleanWeekdays.ifEmpty {
                ProgramPeriodizationEngine.extractProgramScheduleSlots(programToSave)
            },
            updatedAtMs = System.currentTimeMillis(),
        )
        programPlansGateway.upsertProgramPlan(normalizedPlan)
        return programToSave
    }

    override suspend fun duplicateProgramWithPlan(
        programId: String,
    ): Result<Pair<WorkoutProgram, ProgramEnginePlan>> = runCatching {
        val snapshot = observeProgramsSnapshot().first()
        val source = snapshot.programs.firstOrNull { it.id == programId }
            ?: throw IllegalArgumentException("Программа не найдена")
        val sourcePlan = snapshot.plansByProgramId[programId]
            ?: ProgramPeriodizationEngine.createDefaultPlan(source)

        val nowMs = System.currentTimeMillis()
        val todayStr = DateUtils.formatLocalIsoDate(LocalDate.now())
        val copiedDays = source.workouts.mapIndexed { idx, day ->
            day.copy(id = "w_copy_${nowMs}_$idx")
        }
        val copiedProgram = source.copy(
            id = "prog_copy_$nowMs",
            name = "${source.name} (копия)",
            workouts = copiedDays,
            createdAt = todayStr,
            status = ProgramStatus.ACTIVE,
            pausedAt = null,
            completedAt = null,
            archivedAt = null,
            completionStats = null,
            iterationCount = 1,
        )
        val copiedPlan = sourcePlan.copy(
            programId = copiedProgram.id,
            periodization = sourcePlan.periodization.copy(
                currentWeek = 1,
                startDateIso = todayStr,
            ),
            lastAppliedWeek = null,
            updatedAtMs = nowMs,
        )
        val savedProgram = saveProgramWithPlan(
            program = copiedProgram,
            plan = copiedPlan,
            makePrimaryActive = true,
            syncToSchedule = false,
        )
        savedProgram to copiedPlan
    }

    override suspend fun deleteProgramWithPlan(programId: String) {
        workoutProgramDao.deleteProgram(programId)
        programPlansGateway.deleteProgramPlan(programId)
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

        val existingPlan = programPlansGateway.getProgramPlanSnapshot(programId)
            ?: ProgramPeriodizationEngine.createDefaultPlan(updatedProgram)

        saveProgramWithPlan(
            program = updatedProgram,
            plan = existingPlan,
            makePrimaryActive = (newStatus == ProgramStatus.ACTIVE),
            syncToSchedule = false,
        )
    }

    override suspend fun saveProgramPlanConfig(
        plan: ProgramEnginePlan,
        syncToSchedule: Boolean,
    ) {
        programPlansGateway.upsertProgramPlan(plan.copy(updatedAtMs = System.currentTimeMillis()))
        if (syncToSchedule) {
            val all = workoutProgramDao.getProgramsWithDaysSnapshot()
            val target = all.firstOrNull { it.program.id == plan.programId }?.toDomain() ?: return
            val currentSchedule = weeklyScheduleDao.observeWeeklySchedule().first().let { rows ->
                if (rows.isEmpty()) DEFAULT_WEEKLY_SCHEDULE else rows.map { it.toDomain() }
            }
            val synced = ProgramStatsCalculator.buildSyncedWeeklySchedule(
                currentSchedule = currentSchedule,
                program = target,
                selectedDayIndices = plan.scheduledWeekdays.takeIf { it.isNotEmpty() },
            )
            weeklyScheduleDao.upsertSchedule(synced.map { it.toEntity() })
            val sortOrder = all.firstOrNull { it.program.id == target.id }?.program?.sortOrder ?: 0
            val (programEntity, dayEntities) = target.copy(weeklySchedule = synced).toEntity(sortOrder = sortOrder)
            workoutProgramDao.saveProgramWithDays(programEntity, dayEntities)
        }
    }

    override suspend fun generateAdaptiveProgram(
        request: AdaptiveProgramGenerationRequest,
        saveImmediately: Boolean,
    ): Result<Pair<WorkoutProgram, ProgramEnginePlan>> = runCatching {
        val snapshot = observeProgramsSnapshot().first()
        val availableEquipmentIds = snapshot.equipmentList
            .filter { it.selected || it.owned == true }
            .map { it.id.rawKey }

        val weekdayNamesRu = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        val preferredDayLabels = request.preferredWeekdays
            .filter { it in 0..6 }
            .distinct()
            .sorted()
            .map { weekdayNamesRu[it] }

        val generatorParams = GeneratorParams(
            goal = request.programType.goalQueryRu,
            daysPerWeek = request.daysPerWeek.coerceIn(2, 6),
            duration = request.durationMinutes.coerceIn(25, 120),
            experience = request.experience,
            preferredDays = preferredDayLabels,
            location = request.location,
            age = snapshot.profile?.age,
            excludedExercises = request.excludedExercises,
            healthRestrictions = request.healthRestrictions,
            preferredMuscles = request.preferredMuscles,
            trainingExperienceMonths = snapshot.userParameters.trainingExperienceMonths,
            priorSports = snapshot.userParameters.priorSports,
        )

        val startingSnapshot = snapshot.toStartingWeightSnapshot()
        val generatedRaw = LocalProgramGenerator.generateLocalTemplateProgram(
            params = generatorParams,
            availableEquipmentIds = availableEquipmentIds,
            snapshot = startingSnapshot,
        )

        val typedDays = ProgramPeriodizationEngine.adaptDaysToProgramType(
            days = generatedRaw.workouts,
            programType = request.programType,
            customExercises = snapshot.customExercises,
        )
        val reweightedDays = LocalProgramGenerator.applyStartingWeightsToWorkouts(
            workouts = typedDays,
            params = generatorParams,
            snapshot = startingSnapshot,
        )

        val todayStr = DateUtils.formatLocalIsoDate(LocalDate.now())
        val finalName = request.customName?.trim()?.takeIf { it.isNotEmpty() }
            ?: "${request.programType.labelRu}: ${reweightedDays.size} дня (${request.experience})"

        val finalProgram = generatedRaw.copy(
            name = finalName,
            goal = request.programType.goalQueryRu,
            description = "${request.programType.shortSummaryRu}. Периодизация: ${request.periodization.type.labelRu} (${request.periodization.cycleWeeks} нед.).",
            daysPerWeek = reweightedDays.size,
            workouts = reweightedDays,
            createdAt = todayStr,
        )

        val resolvedSlots = request.preferredWeekdays
            .filter { it in 0..6 }
            .distinct()
            .sorted()
            .takeIf { it.isNotEmpty() }
            ?: ProgramStatsCalculator.pickRecommendedScheduleSlots(
                daysCount = reweightedDays.size,
                preferredDays = preferredDayLabels,
            )

        val enginePlan = ProgramEnginePlan(
            programId = finalProgram.id,
            programType = request.programType,
            periodization = request.periodization.copy(
                currentWeek = 1,
                startDateIso = todayStr,
            ),
            progression = request.progression,
            scheduledWeekdays = resolvedSlots,
            lastAppliedWeek = 1,
            updatedAtMs = System.currentTimeMillis(),
        )

        val savedProgram = if (saveImmediately) {
            saveProgramWithPlan(
                program = finalProgram,
                plan = enginePlan,
                makePrimaryActive = true,
                syncToSchedule = request.syncToSchedule,
            )
        } else {
            finalProgram
        }

        savedProgram to enginePlan
    }
}
