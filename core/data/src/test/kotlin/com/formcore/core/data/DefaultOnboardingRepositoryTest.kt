package com.formcore.core.data

import com.formcore.core.database.DatabaseTransactionRunner
import com.formcore.core.database.dao.ActivityDayDao
import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity
import com.formcore.core.database.entity.BodyMeasurementEntity
import com.formcore.core.database.entity.CustomActivityDayEntity
import com.formcore.core.database.entity.CustomExerciseEntity
import com.formcore.core.database.entity.EquipmentEntity
import com.formcore.core.database.entity.FavoriteExerciseEntity
import com.formcore.core.database.entity.ProgramDayEntity
import com.formcore.core.database.entity.ProgramWithDays
import com.formcore.core.database.entity.SportSessionEntity
import com.formcore.core.database.entity.UserFitnessParametersEntity
import com.formcore.core.database.entity.UserProfileEntity
import com.formcore.core.database.entity.WeeklyScheduleEntity
import com.formcore.core.database.entity.WellbeingCheckinEntity
import com.formcore.core.database.entity.WorkoutProgramEntity
import com.formcore.core.database.entity.WorkoutSessionEntity
import com.formcore.core.database.mapper.toEntity
import com.formcore.core.datastore.OnboardingPreferencesGateway
import com.formcore.core.datastore.ProgramPlansPreferencesGateway
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DefaultOnboardingRepositoryTest {

    private class FakeUserProfileDao : UserProfileDao {
        val profile = MutableStateFlow<UserProfileEntity?>(null)
        override fun observeProfile(): Flow<UserProfileEntity?> = profile
        override suspend fun upsertProfile(profile: UserProfileEntity) {
            this.profile.value = profile
        }
    }

    private class FakeProfileDetailsDao : ProfileDetailsDao {
        val equipment = MutableStateFlow<List<EquipmentEntity>>(emptyList())
        val params = MutableStateFlow<UserFitnessParametersEntity?>(null)
        val checkins = MutableStateFlow<List<WellbeingCheckinEntity>>(emptyList())
        val measurements = MutableStateFlow<List<BodyMeasurementEntity>>(emptyList())
        val adaptive = MutableStateFlow<List<AdaptiveRecommendationHistoryEntity>>(emptyList())

        override fun observeEquipment(): Flow<List<EquipmentEntity>> = equipment
        override suspend fun countEquipment(): Int = equipment.value.size
        override suspend fun upsertEquipment(items: List<EquipmentEntity>) {
            equipment.value = items
        }
        override suspend fun clearEquipment() {
            equipment.value = emptyList()
        }
        override fun observeFitnessParameters(): Flow<UserFitnessParametersEntity?> = params
        override suspend fun upsertFitnessParameters(params: UserFitnessParametersEntity) {
            this.params.value = params
        }
        override fun observeWellbeingCheckins(): Flow<List<WellbeingCheckinEntity>> = checkins
        override suspend fun upsertWellbeingCheckin(checkin: WellbeingCheckinEntity) {
            checkins.value = checkins.value + checkin
        }
        override suspend fun upsertWellbeingCheckins(checkins: List<WellbeingCheckinEntity>) {
            this.checkins.value = this.checkins.value + checkins
        }
        override fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntity>> = measurements
        override suspend fun upsertBodyMeasurement(measurement: BodyMeasurementEntity) {
            measurements.value = measurements.value + measurement
        }
        override suspend fun upsertBodyMeasurements(measurements: List<BodyMeasurementEntity>) {
            this.measurements.value = this.measurements.value + measurements
        }
        override fun observeAdaptiveHistory(): Flow<List<AdaptiveRecommendationHistoryEntity>> = adaptive
        override suspend fun upsertAdaptiveHistory(entry: AdaptiveRecommendationHistoryEntity) {
            adaptive.value = adaptive.value + entry
        }
        override suspend fun upsertAdaptiveHistoryList(entries: List<AdaptiveRecommendationHistoryEntity>) {
            adaptive.value = adaptive.value + entries
        }
    }

    private class FakeWorkoutProgramDao : WorkoutProgramDao {
        val programs = MutableStateFlow<List<ProgramWithDays>>(emptyList())
        override fun observeProgramsWithDays(): Flow<List<ProgramWithDays>> = programs
        override suspend fun getProgramsWithDaysSnapshot(): List<ProgramWithDays> = programs.value
        override suspend fun upsertProgram(program: WorkoutProgramEntity) {
            programs.value = programs.value + ProgramWithDays(program, emptyList())
        }
        override suspend fun upsertPrograms(programs: List<WorkoutProgramEntity>) = Unit
        override suspend fun upsertDays(days: List<ProgramDayEntity>) = Unit
        override suspend fun deleteDaysForProgram(programId: String) = Unit
        override suspend fun deleteProgram(programId: String) = Unit
    }

    private class FakeWorkoutSessionDao : WorkoutSessionDao {
        val sessions = MutableStateFlow<List<WorkoutSessionEntity>>(emptyList())
        override fun observeAllSessions(): Flow<List<WorkoutSessionEntity>> = sessions
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> =
            sessions.map { list -> list.filter { it.status == WorkoutSessionStatus.COMPLETED } }
        override suspend fun getSessionsSnapshot(): List<WorkoutSessionEntity> = sessions.value
        override suspend fun getCompletedSessionsSnapshot(): List<WorkoutSessionEntity> =
            sessions.value.filter { it.status == WorkoutSessionStatus.COMPLETED }
        override suspend fun getSessionById(sessionId: String): WorkoutSessionEntity? = null
        override suspend fun getSessionsByStatus(status: WorkoutSessionStatus): List<WorkoutSessionEntity> = emptyList()
        override suspend fun upsertSession(session: WorkoutSessionEntity) {
            sessions.value = sessions.value + session
        }
        override suspend fun upsertSessions(sessions: List<WorkoutSessionEntity>) {
            this.sessions.value = this.sessions.value + sessions
        }
        override suspend fun deleteSession(sessionId: String) = Unit
        override suspend fun deleteSessionsByStatus(status: WorkoutSessionStatus) = Unit
    }

    private class FakeSportSessionDao : SportSessionDao {
        val sports = MutableStateFlow<List<SportSessionEntity>>(emptyList())
        override fun observeAllSportSessions(): Flow<List<SportSessionEntity>> = sports
        override suspend fun upsertSportSession(session: SportSessionEntity) = Unit
        override suspend fun upsertSportSessions(sessions: List<SportSessionEntity>) = Unit
        override suspend fun deleteSportSession(sessionId: String) = Unit
    }

    private class FakeWeeklyScheduleDao : WeeklyScheduleDao {
        val schedule = MutableStateFlow<List<WeeklyScheduleEntity>>(emptyList())
        override fun observeWeeklySchedule(): Flow<List<WeeklyScheduleEntity>> = schedule
        override suspend fun countDays(): Int = schedule.value.size
        override suspend fun upsertSchedule(days: List<WeeklyScheduleEntity>) {
            schedule.value = days
        }
    }

    private class FakeActivityDayDao : ActivityDayDao {
        val days = MutableStateFlow<List<CustomActivityDayEntity>>(emptyList())
        override fun observeCustomActivityDays(): Flow<List<CustomActivityDayEntity>> = days
        override suspend fun upsertDay(day: CustomActivityDayEntity) = Unit
        override suspend fun upsertDays(days: List<CustomActivityDayEntity>) = Unit
        override suspend fun deleteDay(dateStr: String) = Unit
    }

    private class FakeExerciseCatalogDao : ExerciseCatalogDao {
        val custom = MutableStateFlow<List<CustomExerciseEntity>>(emptyList())
        override fun observeCustomExercises(): Flow<List<CustomExerciseEntity>> = custom
        override suspend fun upsertCustomExercise(exercise: CustomExerciseEntity) = Unit
        override suspend fun upsertCustomExercises(exercises: List<CustomExerciseEntity>) = Unit
        override suspend fun deleteCustomExercise(exerciseId: String) = Unit
        override fun observeFavoriteExerciseIds(): Flow<List<String>> = MutableStateFlow(emptyList())
        override suspend fun upsertFavorite(favorite: FavoriteExerciseEntity) = Unit
        override suspend fun upsertFavorites(favorites: List<FavoriteExerciseEntity>) = Unit
        override suspend fun deleteFavorite(exerciseId: String) = Unit
    }

    private class FakeOnboardingPreferencesGateway : OnboardingPreferencesGateway {
        val completed = MutableStateFlow(false)
        val draftJson = MutableStateFlow<String?>(null)
        override val onboardingCompletedFlow: Flow<Boolean> = completed
        override val onboardingDraftJsonFlow: Flow<String?> = draftJson

        override suspend fun setOnboardingCompleted(completed: Boolean) {
            this.completed.value = completed
        }

        override suspend fun saveOnboardingDraftJson(draftJson: String?) {
            this.draftJson.value = draftJson
        }

        override suspend fun markOnboardingCompletedAndClearDraft() {
            completed.value = true
            draftJson.value = null
        }

        override suspend fun resetOnboardingState() {
            completed.value = false
            draftJson.value = null
        }
    }

    private class FakeWorkoutsPreferencesGateway : WorkoutsPreferencesGateway {
        override val settingsFlow: Flow<AppSettings> = MutableStateFlow(AppSettings())
        override val activeDirectionFlow = MutableStateFlow<ActiveDirection?>(null)
        override val activeDraftJsonFlow: Flow<String?> = MutableStateFlow(null)
        override val activeRestTimerJsonFlow: Flow<String?> = MutableStateFlow(null)
        override val cancelledDraftIdsFlow: Flow<Set<String>> = MutableStateFlow(emptySet())
        override suspend fun setActiveDirection(direction: ActiveDirection?) {
            activeDirectionFlow.value = direction
        }
        override suspend fun saveActiveWorkoutDraftJson(draftJson: String?) = Unit
        override suspend fun saveActiveRestTimerJson(timerJson: String?) = Unit
        override suspend fun saveActiveDraftAndClearRestTimer(draftJson: String) = Unit
        override suspend fun clearActiveDraftAndRestTimer() = Unit
        override suspend fun markDraftCancelledAndClearActive(draftIds: Set<String>) = Unit
        override suspend fun unmarkDraftCancelled(draftId: String) = Unit
    }

    private class FakeProgramPlansPreferencesGateway : ProgramPlansPreferencesGateway {
        override val programPlansFlow = MutableStateFlow<Map<String, ProgramEnginePlan>>(emptyMap())
        override suspend fun getProgramPlanSnapshot(programId: String): ProgramEnginePlan? = null
        override suspend fun upsertProgramPlan(plan: ProgramEnginePlan) = Unit
        override suspend fun deleteProgramPlan(programId: String) = Unit
    }

    private class TestHarness {
        val profileDao = FakeUserProfileDao()
        val detailsDao = FakeProfileDetailsDao()
        val programDao = FakeWorkoutProgramDao()
        val sessionDao = FakeWorkoutSessionDao()
        val sportDao = FakeSportSessionDao()
        val scheduleDao = FakeWeeklyScheduleDao()
        val activityDao = FakeActivityDayDao()
        val catalogDao = FakeExerciseCatalogDao()
        val onboardingPrefs = FakeOnboardingPreferencesGateway()
        val workoutsPrefs = FakeWorkoutsPreferencesGateway()
        val programPlansPrefs = FakeProgramPlansPreferencesGateway()
        var failTransaction = false

        val transactionRunner = object : DatabaseTransactionRunner {
            override suspend fun <R> runInTransaction(block: suspend () -> R): R {
                val prevProfile = profileDao.profile.value
                val prevParams = detailsDao.params.value
                val prevEquipment = detailsDao.equipment.value
                return try {
                    val res = block()
                    if (failTransaction) throw IllegalStateException("Simulated DB write failure")
                    res
                } catch (t: Throwable) {
                    profileDao.profile.value = prevProfile
                    detailsDao.params.value = prevParams
                    detailsDao.equipment.value = prevEquipment
                    throw t
                }
            }
        }

        val repo = DefaultOnboardingRepository(
            userProfileDao = profileDao,
            profileDetailsDao = detailsDao,
            workoutProgramDao = programDao,
            workoutSessionDao = sessionDao,
            sportSessionDao = sportDao,
            weeklyScheduleDao = scheduleDao,
            activityDayDao = activityDao,
            exerciseCatalogDao = catalogDao,
            onboardingPrefs = onboardingPrefs,
            workoutsPrefs = workoutsPrefs,
            programPlansPrefs = programPlansPrefs,
            transactionRunner = transactionRunner,
        )
    }

    @Test
    fun `fresh launch emits Required with empty draft and saveDraft sanitizes and persists`() = runTest {
        val h = TestHarness()
        val initial = h.repo.launchState.first()
        assertEquals(OnboardingLaunchState.Required(OnboardingDraft()), initial)

        val draft = OnboardingDraft(
            currentStep = OnboardingStepId.WORKOUTS_PER_WEEK,
            goal = TrainingGoal.STRENGTH,
            experience = TrainingExperience.INTERMEDIATE,
            location = TrainingLocation.OUTDOOR,
            selectedEquipment = setOf(EquipmentCategory.BARBELL, EquipmentCategory.PULLUP_BAR),
            workoutsPerWeek = 4,
        )
        assertTrue(h.repo.saveDraft(draft).isSuccess)

        val restored = h.repo.launchState.first() as OnboardingLaunchState.Required
        assertEquals(OnboardingStepId.WORKOUTS_PER_WEEK, restored.draft.currentStep)
        assertEquals(setOf(EquipmentCategory.PULLUP_BAR), restored.draft.selectedEquipment)
        assertEquals(4, restored.draft.workoutsPerWeek)
    }

    @Test
    fun `completeOnboarding stores rawKeys in Room, keeps skipped fields unset, and completes after commit`() = runTest {
        val h = TestHarness()
        val draft = OnboardingDraft(
            currentStep = OnboardingStepId.SUMMARY,
            goal = TrainingGoal.ATHLETIC_PERFORMANCE,
            experience = TrainingExperience.ADVANCED,
            location = TrainingLocation.MIXED,
            selectedEquipment = emptySet(), // skipped
            equipmentSelectionTouched = false,
            workoutsPerWeek = null, // skipped
            additionalSports = emptySet(), // skipped
            sportsSelectionTouched = false,
        )

        val res = h.repo.completeOnboarding(draft)
        assertTrue(res.isSuccess)
        assertTrue(h.onboardingPrefs.completed.value)
        assertNull(h.onboardingPrefs.draftJson.value)
        assertEquals(OnboardingLaunchState.Completed, h.repo.launchState.first())

        val profile = h.profileDao.profile.value
        assertNotNull(profile)
        assertEquals("athletic_performance", profile!!.fitnessGoal)
        assertEquals("advanced", profile.experienceLevel)
        assertTrue(profile.priorSports.isEmpty())

        val params = h.detailsDao.params.value
        assertNotNull(params)
        assertEquals("athletic_performance", params!!.goal)
        assertEquals("advanced", params.level)
        assertEquals("mixed", params.location)
        assertEquals(0, params.daysPerWeek)
        assertTrue(params.priorSports.isEmpty())

        val equip = h.detailsDao.equipment.value
        assertEquals(DEFAULT_EQUIPMENT_LIST.size, equip.size)
        assertTrue(equip.all { !it.selected && it.owned == null })
    }

    @Test
    fun `completeOnboarding transaction failure rolls back Room and leaves onboarding Required`() = runTest {
        val h = TestHarness()
        val draft = OnboardingDraft(
            currentStep = OnboardingStepId.SUMMARY,
            goal = TrainingGoal.ENDURANCE,
            experience = TrainingExperience.BEGINNER,
            location = TrainingLocation.HOME,
        )
        h.repo.saveDraft(draft)
        h.failTransaction = true

        val res = h.repo.completeOnboarding(draft)
        assertTrue(res.isFailure)
        assertFalse(h.onboardingPrefs.completed.value)
        assertNotNull(h.onboardingPrefs.draftJson.value)
        assertTrue(h.repo.launchState.first() is OnboardingLaunchState.Required)
        assertNull(h.profileDao.profile.value)
        assertNull(h.detailsDao.params.value)
    }

    @Test
    fun `existing user signals auto-bypass onboarding cleanly without marking draft`() = runTest {
        val h1 = TestHarness()
        h1.profileDao.profile.value = UserProfile(name = "Максим").toEntity()
        assertEquals(OnboardingLaunchState.Completed, h1.repo.launchState.first())

        val h2 = TestHarness()
        h2.detailsDao.equipment.value = DEFAULT_EQUIPMENT_LIST.map {
            if (it.id == EquipmentCategory.BODYWEIGHT) it.copy(selected = true, owned = true).toEntity() else it.toEntity()
        }
        assertEquals(OnboardingLaunchState.Completed, h2.repo.launchState.first())

        val h3 = TestHarness()
        h3.sessionDao.sessions.value = listOf(
            WorkoutSession(
                id = "ws_1",
                name = "Тренировка",
                date = "2026-12-01",
                startTime = "10:00",
                durationMinutes = 45,
                status = WorkoutSessionStatus.COMPLETED,
            ).toEntity(),
        )
        assertEquals(OnboardingLaunchState.Completed, h3.repo.launchState.first())

        val h4 = TestHarness()
        val (programEntity, dayEntities) = WorkoutProgram(
            id = "p_1",
            name = "База",
            description = "",
            goal = "Сила",
            daysPerWeek = 3,
            createdAt = "2026-12-01",
            status = ProgramStatus.ACTIVE,
            direction = ActiveDirection.PROGRAMS,
        ).toEntity()
        h4.programDao.programs.value = listOf(
            ProgramWithDays(
                program = programEntity,
                days = dayEntities,
            ),
        )
        assertEquals(OnboardingLaunchState.Completed, h4.repo.launchState.first())
    }

    @Test
    fun `reopenOnboarding opens Required with prefilled draft even when workout history exists`() = runTest {
        val h = TestHarness()
        h.repo.completeOnboarding(
            OnboardingDraft(
                currentStep = OnboardingStepId.SUMMARY,
                goal = TrainingGoal.GENERAL_FITNESS,
                experience = TrainingExperience.INTERMEDIATE,
                location = TrainingLocation.GYM,
                selectedEquipment = setOf(EquipmentCategory.BARBELL, EquipmentCategory.GYM_MACHINES),
                equipmentSelectionTouched = true,
                workoutsPerWeek = 3,
                additionalSports = setOf(SportType.SWIMMING),
                sportsSelectionTouched = true,
            ),
        )
        h.sessionDao.sessions.value = listOf(
            WorkoutSession(
                id = "ws_hist",
                name = "Силовая",
                date = "2026-12-02",
                startTime = "18:00",
                durationMinutes = 45,
                status = WorkoutSessionStatus.COMPLETED,
            ).toEntity(),
        )
        assertEquals(OnboardingLaunchState.Completed, h.repo.launchState.first())

        assertTrue(h.repo.reopenOnboarding().isSuccess)
        val state = h.repo.launchState.first() as OnboardingLaunchState.Required
        assertEquals(OnboardingStepId.WELCOME, state.draft.currentStep)
        assertEquals(TrainingGoal.GENERAL_FITNESS, state.draft.goal)
        assertEquals(TrainingExperience.INTERMEDIATE, state.draft.experience)
        assertEquals(TrainingLocation.GYM, state.draft.location)
        assertEquals(setOf(EquipmentCategory.BARBELL, EquipmentCategory.GYM_MACHINES), state.draft.selectedEquipment)
        assertEquals(3, state.draft.workoutsPerWeek)
        assertEquals(setOf(SportType.SWIMMING), state.draft.additionalSports)

        // Reset all preferences and DB returns to fresh Required
        h.onboardingPrefs.resetOnboardingState()
        h.profileDao.profile.value = null
        h.detailsDao.params.value = null
        h.detailsDao.equipment.value = emptyList()
        h.sessionDao.sessions.value = emptyList()
        assertEquals(OnboardingLaunchState.Required(OnboardingDraft()), h.repo.launchState.first())
    }

    @Test
    fun `completeOnboarding saves valid age and weightKg and reopenOnboarding prefills them`() = runTest {
        val h = TestHarness()
        val draft = OnboardingDraft(
            currentStep = OnboardingStepId.SUMMARY,
            goal = TrainingGoal.STRENGTH,
            experience = TrainingExperience.INTERMEDIATE,
            ageYears = 24,
            weightKg = 74.5,
            location = TrainingLocation.GYM,
        )

        assertTrue(h.repo.completeOnboarding(draft).isSuccess)
        val profile = h.profileDao.profile.value
        assertNotNull(profile)
        assertEquals(24, profile!!.age)
        assertEquals(74.5, profile.weightKg, 0.001)

        assertTrue(h.repo.reopenOnboarding().isSuccess)
        val reopened = h.repo.launchState.first() as OnboardingLaunchState.Required
        assertEquals(24, reopened.draft.ageYears)
        assertEquals(74.5, reopened.draft.weightKg!!, 0.001)
    }

    @Test
    fun `completeOnboarding leaves age and weight empty when skipped and preserves existing populated values`() = runTest {
        val freshHarness = TestHarness()
        assertTrue(
            freshHarness.repo.completeOnboarding(
                OnboardingDraft(
                    currentStep = OnboardingStepId.SUMMARY,
                    goal = TrainingGoal.ENDURANCE,
                    experience = TrainingExperience.BEGINNER,
                    ageYears = null,
                    weightKg = null,
                    location = TrainingLocation.HOME,
                ),
            ).isSuccess,
        )
        val freshProfile = freshHarness.profileDao.profile.value
        assertNotNull(freshProfile)
        assertEquals(0, freshProfile!!.age)
        assertEquals(0.0, freshProfile.weightKg, 0.001)

        // Existing user with populated age and weight keeps them if onboarding skips or sends out-of-range
        val existingHarness = TestHarness()
        existingHarness.profileDao.profile.value = UserProfile(
            name = "Анна",
            age = 29,
            weightKg = 61.0,
        ).toEntity()
        assertTrue(
            existingHarness.repo.completeOnboarding(
                OnboardingDraft(
                    currentStep = OnboardingStepId.SUMMARY,
                    goal = TrainingGoal.GENERAL_FITNESS,
                    experience = TrainingExperience.INTERMEDIATE,
                    ageYears = 9, // out-of-range
                    weightKg = 300.0, // out-of-range
                    location = TrainingLocation.HOME,
                ),
            ).isSuccess,
        )
        val updatedProfile = existingHarness.profileDao.profile.value
        assertNotNull(updatedProfile)
        assertEquals(29, updatedProfile!!.age)
        assertEquals(61.0, updatedProfile.weightKg, 0.001)
    }

    @Test
    fun `saveDraft and completeOnboarding drop out-of-range age and weight on fresh profile`() = runTest {
        val h = TestHarness()
        val outOfRangeDraft = OnboardingDraft(
            currentStep = OnboardingStepId.WEIGHT,
            goal = TrainingGoal.STRENGTH,
            experience = TrainingExperience.BEGINNER,
            ageYears = 95,
            weightKg = 25.0,
            location = TrainingLocation.HOME,
        )
        assertTrue(h.repo.saveDraft(outOfRangeDraft).isSuccess)
        val restored = h.repo.launchState.first() as OnboardingLaunchState.Required
        assertNull(restored.draft.ageYears)
        assertNull(restored.draft.weightKg)

        assertTrue(h.repo.completeOnboarding(outOfRangeDraft).isSuccess)
        val profile = h.profileDao.profile.value
        assertNotNull(profile)
        assertEquals(0, profile!!.age)
        assertEquals(0.0, profile.weightKg, 0.001)
    }
}
