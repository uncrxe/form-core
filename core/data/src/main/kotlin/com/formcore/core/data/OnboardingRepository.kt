package com.formcore.core.data

import com.formcore.core.database.DatabaseTransactionRunner
import com.formcore.core.database.NoOpDatabaseTransactionRunner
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
import com.formcore.core.datastore.OnboardingPreferencesGateway
import com.formcore.core.datastore.ProgramPlansPreferencesGateway
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.domain.ExistingUserSignals
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.UserProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private data class OnboardingCoreEntities(
    val profile: UserProfile?,
    val parameters: com.formcore.core.model.UserFitnessParameters?,
    val equipmentList: List<com.formcore.core.model.EquipmentItem>,
    val hasPrograms: Boolean,
    val hasScheduledActivities: Boolean,
)

private data class OnboardingHistorySignals(
    val hasWorkoutHistory: Boolean,
    val hasSportHistory: Boolean,
    val hasWellbeingCheckins: Boolean,
    val hasBodyMeasurements: Boolean,
    val hasCustomExercises: Boolean,
    val hasCustomActivityDays: Boolean,
)

@Singleton
class DefaultOnboardingRepository @Inject constructor(
    private val userProfileDao: UserProfileDao,
    private val profileDetailsDao: ProfileDetailsDao,
    private val workoutProgramDao: WorkoutProgramDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val sportSessionDao: SportSessionDao,
    private val weeklyScheduleDao: WeeklyScheduleDao,
    private val activityDayDao: ActivityDayDao,
    private val exerciseCatalogDao: ExerciseCatalogDao,
    private val onboardingPrefs: OnboardingPreferencesGateway,
    private val workoutsPrefs: WorkoutsPreferencesGateway,
    private val programPlansPrefs: ProgramPlansPreferencesGateway,
    private val transactionRunner: DatabaseTransactionRunner = NoOpDatabaseTransactionRunner,
) : OnboardingRepository {

    private val draftJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val launchState: Flow<OnboardingLaunchState> = onboardingPrefs.onboardingCompletedFlow
        .distinctUntilChanged()
        .flatMapLatest { completed ->
            if (completed) {
                flowOf(OnboardingLaunchState.Completed)
            } else {
                onboardingPrefs.onboardingDraftJsonFlow
                    .distinctUntilChanged()
                    .flatMapLatest { rawDraft ->
                        if (!rawDraft.isNullOrBlank()) {
                            val initialDraft = sanitizeDraft(decodeDraftOrNull(rawDraft) ?: OnboardingDraft())
                            flowOf(OnboardingLaunchState.Required(initialDraft))
                        } else {
                            observeExistingUserSignalsFlow()
                        }
                    }
            }
        }
        .distinctUntilChanged()

    private fun observeExistingUserSignalsFlow(): Flow<OnboardingLaunchState> = combine(
        combine(
            userProfileDao.observeProfile(),
            profileDetailsDao.observeFitnessParameters(),
            profileDetailsDao.observeEquipment(),
            workoutProgramDao.observeProgramsWithDays(),
            weeklyScheduleDao.observeWeeklySchedule(),
        ) { profileEntity, paramsEntity, equipmentEntities, programs, schedule ->
            OnboardingCoreEntities(
                profile = profileEntity?.toDomain(),
                parameters = paramsEntity?.toDomain(),
                equipmentList = equipmentEntities.map { it.toDomain() },
                hasPrograms = programs.isNotEmpty(),
                hasScheduledActivities = schedule.any { it.activities.isNotEmpty() },
            )
        }.distinctUntilChanged(),
        combine(
            workoutSessionDao.observeAllSessions(),
            sportSessionDao.observeAllSportSessions(),
            profileDetailsDao.observeWellbeingCheckins(),
            profileDetailsDao.observeBodyMeasurements(),
            exerciseCatalogDao.observeCustomExercises(),
        ) { sessions, sports, checkins, measurements, customExercises ->
            OnboardingHistorySignals(
                hasWorkoutHistory = sessions.isNotEmpty(),
                hasSportHistory = sports.isNotEmpty(),
                hasWellbeingCheckins = checkins.isNotEmpty(),
                hasBodyMeasurements = measurements.isNotEmpty(),
                hasCustomExercises = customExercises.isNotEmpty(),
                hasCustomActivityDays = false,
            )
        }.distinctUntilChanged(),
        combine(
            activityDayDao.observeCustomActivityDays(),
            workoutsPrefs.activeDirectionFlow,
            programPlansPrefs.programPlansFlow,
        ) { customDays, activeDirection, programPlans ->
            Triple(customDays.isNotEmpty(), activeDirection != null, programPlans.isNotEmpty())
        }.distinctUntilChanged(),
    ) { core, history, tail ->
        val (hasCustomActivityDays, hasActiveDirection, hasProgramPlans) = tail
        val signals = ExistingUserSignals(
            profile = core.profile,
            parameters = core.parameters,
            equipmentList = core.equipmentList,
            hasWorkoutHistory = history.hasWorkoutHistory,
            hasSportHistory = history.hasSportHistory,
            hasPrograms = core.hasPrograms,
            hasWellbeingCheckins = history.hasWellbeingCheckins,
            hasBodyMeasurements = history.hasBodyMeasurements,
            hasCustomExercises = history.hasCustomExercises,
            hasCustomActivityDays = hasCustomActivityDays,
            hasScheduledActivities = core.hasScheduledActivities,
            hasActiveDirection = hasActiveDirection,
            hasProgramPlans = hasProgramPlans,
        )
        if (OnboardingEngine.hasExistingUserData(signals)) {
            OnboardingLaunchState.Completed
        } else {
            OnboardingLaunchState.Required(sanitizeDraft(OnboardingDraft()))
        }
    }.distinctUntilChanged()

    override suspend fun saveDraft(draft: OnboardingDraft): Result<Unit> = runCatching {
        val sanitized = sanitizeDraft(draft)
        onboardingPrefs.saveOnboardingDraftJson(draftJson.encodeToString(sanitized))
    }

    override suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit> = runCatching {
        val sanitized = sanitizeDraft(draft)
        val goalKey = sanitized.goal?.rawKey.orEmpty()
        val experienceKey = sanitized.experience?.rawKey.orEmpty()
        val cleanAge = OnboardingEngine.sanitizeAgeYears(sanitized.ageYears)
        val cleanWeightKg = OnboardingEngine.sanitizeWeightKg(sanitized.weightKg)
        val locationKey = sanitized.location?.rawKey.orEmpty()
        val daysPerWeek = sanitized.workoutsPerWeek?.coerceIn(1, 7) ?: 0
        val cleanSports = if (sanitized.sportsSelectionTouched || sanitized.additionalSports.isNotEmpty()) {
            OnboardingEngine.sanitizeAdditionalSports(sanitized.additionalSports).toList()
        } else {
            emptyList()
        }
        val equipmentEntities = OnboardingEngine.toEquipmentItems(sanitized).map { it.toEntity() }

        // Commit order: Room transaction MUST succeed before setting onboarding_completed = true.
        transactionRunner.runInTransaction {
            val existingProfile = userProfileDao.observeProfile().firstOrNull()?.toDomain() ?: UserProfile()
            val updatedProfile = existingProfile.copy(
                age = cleanAge ?: existingProfile.age.takeIf { it > 0 } ?: 0,
                weightKg = cleanWeightKg ?: existingProfile.weightKg.takeIf { it > 0.0 } ?: 0.0,
                fitnessGoal = goalKey,
                experienceLevel = experienceKey,
                priorSports = cleanSports,
            )
            userProfileDao.upsertProfile(updatedProfile.toEntity())

            val existingParams = profileDetailsDao.observeFitnessParameters().firstOrNull()?.toDomain()
                ?: EMPTY_USER_FITNESS_PARAMETERS
            val updatedParams = existingParams.copy(
                goal = goalKey,
                level = experienceKey,
                location = locationKey,
                daysPerWeek = daysPerWeek,
                priorSports = cleanSports,
            )
            profileDetailsDao.upsertFitnessParameters(updatedParams.toEntity())

            profileDetailsDao.replaceEquipmentTransactional(equipmentEntities)
        }

        onboardingPrefs.markOnboardingCompletedAndClearDraft()
    }

    override suspend fun reopenOnboarding(): Result<Unit> = runCatching {
        val existingProfile = userProfileDao.observeProfile().firstOrNull()?.toDomain()
        val existingParams = profileDetailsDao.observeFitnessParameters().firstOrNull()?.toDomain()
        val existingEquipment = profileDetailsDao.observeEquipment().firstOrNull().orEmpty().map { it.toDomain() }

        val resolvedGoal = OnboardingEngine.resolveTrainingGoal(existingParams?.goal)
            ?: OnboardingEngine.resolveTrainingGoal(existingProfile?.fitnessGoal)
        val resolvedExperience = OnboardingEngine.resolveTrainingExperience(existingParams?.level)
            ?: OnboardingEngine.resolveTrainingExperience(existingProfile?.experienceLevel)
        val cleanAge = OnboardingEngine.sanitizeAgeYears(existingProfile?.age)
        val cleanWeightKg = OnboardingEngine.sanitizeWeightKg(existingProfile?.weightKg)
        val resolvedLocation = OnboardingEngine.resolveTrainingLocation(existingParams?.location)
        val rawSelectedEquipment = existingEquipment.filter { it.selected }.map { it.id }.toSet()
        val cleanEquipment = OnboardingEngine.sanitizeEquipmentForLocation(rawSelectedEquipment, resolvedLocation)
        val rawDays = existingParams?.daysPerWeek?.takeIf { it in 1..7 }
        val rawSports = (existingParams?.priorSports.orEmpty() + existingProfile?.priorSports.orEmpty()).toSet()
        val cleanSports = OnboardingEngine.sanitizeAdditionalSports(rawSports)

        val prefilledDraft = OnboardingDraft(
            goal = resolvedGoal,
            experience = resolvedExperience,
            ageYears = cleanAge,
            weightKg = cleanWeightKg,
            location = resolvedLocation,
            selectedEquipment = cleanEquipment,
            equipmentSelectionTouched = cleanEquipment.isNotEmpty(),
            workoutsPerWeek = rawDays,
            additionalSports = cleanSports,
            sportsSelectionTouched = cleanSports.isNotEmpty(),
        )
        // Store a non-blank draft marker BEFORE setting completed=false so existing-user bypass
        // does not immediately override an explicit "reopen onboarding" request.
        onboardingPrefs.saveOnboardingDraftJson(draftJson.encodeToString(prefilledDraft))
        onboardingPrefs.setOnboardingCompleted(false)
    }

    private fun decodeDraftOrNull(raw: String?): OnboardingDraft? {
        if (raw.isNullOrBlank()) return null
        return try {
            draftJson.decodeFromString<OnboardingDraft>(raw)
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun sanitizeDraft(draft: OnboardingDraft): OnboardingDraft {
        val cleanAge = OnboardingEngine.sanitizeAgeYears(draft.ageYears)
        val cleanWeightKg = OnboardingEngine.sanitizeWeightKg(draft.weightKg)
        val cleanEquipment = OnboardingEngine.sanitizeEquipmentForLocation(draft.selectedEquipment, draft.location)
        val cleanSports = OnboardingEngine.sanitizeAdditionalSports(draft.additionalSports)
        val cleanDays = draft.workoutsPerWeek?.takeIf { it in 1..7 }
        return draft.copy(
            ageYears = cleanAge,
            weightKg = cleanWeightKg,
            selectedEquipment = cleanEquipment,
            equipmentSelectionTouched = draft.equipmentSelectionTouched || cleanEquipment.isNotEmpty(),
            workoutsPerWeek = cleanDays,
            additionalSports = cleanSports,
            sportsSelectionTouched = draft.sportsSelectionTouched || cleanSports.isNotEmpty(),
        )
    }
}
