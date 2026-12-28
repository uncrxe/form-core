package com.formcore.core.data

import com.formcore.core.database.dao.ExerciseCatalogDao
import com.formcore.core.database.dao.ProfileDetailsDao
import com.formcore.core.database.dao.SportSessionDao
import com.formcore.core.database.dao.UserProfileDao
import com.formcore.core.database.dao.WeeklyScheduleDao
import com.formcore.core.database.dao.WorkoutProgramDao
import com.formcore.core.database.dao.WorkoutSessionDao
import com.formcore.core.database.entity.AdaptiveRecommendationHistoryEntity
import com.formcore.core.database.entity.BodyMeasurementEntity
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
import com.formcore.core.datastore.ProgramPlansPreferencesGateway
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.StartingWeightSnapshot
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.PeriodizationConfig
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultWorkoutsRepositoryTest {

    private class FakeWorkoutProgramDao : WorkoutProgramDao {
        private val programs = MutableStateFlow<Map<String, WorkoutProgramEntity>>(emptyMap())
        private val days = MutableStateFlow<Map<String, List<ProgramDayEntity>>>(emptyMap())

        override fun observeProgramsWithDays(): Flow<List<ProgramWithDays>> =
            kotlinx.coroutines.flow.combine(programs, days) { pMap, dMap ->
                pMap.values.map { p -> ProgramWithDays(p, dMap[p.id].orEmpty()) }
            }

        override suspend fun getProgramsWithDaysSnapshot(): List<ProgramWithDays> =
            programs.value.values.map { p -> ProgramWithDays(p, days.value[p.id].orEmpty()) }

        override suspend fun upsertProgram(program: WorkoutProgramEntity) {
            programs.value = programs.value + (program.id to program)
        }

        override suspend fun upsertPrograms(programs: List<WorkoutProgramEntity>) {
            this.programs.value = this.programs.value + programs.associateBy { it.id }
        }

        override suspend fun upsertDays(days: List<ProgramDayEntity>) {
            val grouped = days.groupBy { it.programId }
            this.days.value = this.days.value + grouped
        }

        override suspend fun deleteDaysForProgram(programId: String) {
            days.value = days.value - programId
        }

        override suspend fun deleteProgram(programId: String) {
            programs.value = programs.value - programId
            days.value = days.value - programId
        }
    }

    private class FakeWorkoutSessionDao : WorkoutSessionDao {
        val sessions = MutableStateFlow<Map<String, WorkoutSessionEntity>>(emptyMap())

        override fun observeAllSessions(): Flow<List<WorkoutSessionEntity>> =
            sessions.map { it.values.toList() }

        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> =
            sessions.map { map -> map.values.filter { it.status == WorkoutSessionStatus.COMPLETED } }

        override suspend fun getSessionsSnapshot(): List<WorkoutSessionEntity> =
            sessions.value.values.toList()

        override suspend fun getCompletedSessionsSnapshot(): List<WorkoutSessionEntity> =
            sessions.value.values.filter { it.status == WorkoutSessionStatus.COMPLETED }

        override suspend fun getSessionById(sessionId: String): WorkoutSessionEntity? =
            sessions.value[sessionId]

        override suspend fun getSessionsByStatus(status: WorkoutSessionStatus): List<WorkoutSessionEntity> =
            sessions.value.values.filter { it.status == status }

        override suspend fun upsertSession(session: WorkoutSessionEntity) {
            sessions.value = sessions.value + (session.id to session)
        }

        override suspend fun upsertSessions(sessions: List<WorkoutSessionEntity>) {
            this.sessions.value = this.sessions.value + sessions.associateBy { it.id }
        }

        override suspend fun deleteSession(sessionId: String) {
            sessions.value = sessions.value - sessionId
        }

        override suspend fun deleteSessionsByStatus(status: WorkoutSessionStatus) {
            sessions.value = sessions.value.filterValues { it.status != status }
        }
    }

    private class FakeSportSessionDao : SportSessionDao {
        private val items = MutableStateFlow<List<SportSessionEntity>>(emptyList())
        override fun observeAllSportSessions(): Flow<List<SportSessionEntity>> = items
        override suspend fun upsertSportSession(session: SportSessionEntity) {
            items.value = items.value.filterNot { it.id == session.id } + session
        }
        override suspend fun upsertSportSessions(sessions: List<SportSessionEntity>) {
            val ids = sessions.map { it.id }.toSet()
            items.value = items.value.filterNot { it.id in ids } + sessions
        }
        override suspend fun deleteSportSession(sessionId: String) {
            items.value = items.value.filterNot { it.id == sessionId }
        }
    }

    private class FakeWeeklyScheduleDao : WeeklyScheduleDao {
        private val schedule = MutableStateFlow<List<WeeklyScheduleEntity>>(emptyList())
        override fun observeWeeklySchedule(): Flow<List<WeeklyScheduleEntity>> = schedule
        override suspend fun countDays(): Int = schedule.value.size
        override suspend fun upsertSchedule(days: List<WeeklyScheduleEntity>) {
            schedule.value = days
        }
    }

    private class FakeUserProfileDao : UserProfileDao {
        private val profile = MutableStateFlow<UserProfileEntity?>(null)
        override fun observeProfile(): Flow<UserProfileEntity?> = profile
        override suspend fun upsertProfile(profile: UserProfileEntity) {
            this.profile.value = profile
        }
    }

    private class FakeProfileDetailsDao : ProfileDetailsDao {
        private val equipment = MutableStateFlow<List<EquipmentEntity>>(emptyList())
        private val params = MutableStateFlow<UserFitnessParametersEntity?>(null)
        private val checkins = MutableStateFlow<List<WellbeingCheckinEntity>>(emptyList())
        private val measurements = MutableStateFlow<List<BodyMeasurementEntity>>(emptyList())
        private val adaptive = MutableStateFlow<List<AdaptiveRecommendationHistoryEntity>>(emptyList())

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

    private class FakeExerciseCatalogDao : ExerciseCatalogDao {
        private val custom = MutableStateFlow<List<CustomExerciseEntity>>(emptyList())
        private val favorites = MutableStateFlow<List<String>>(emptyList())

        override fun observeCustomExercises(): Flow<List<CustomExerciseEntity>> = custom
        override suspend fun upsertCustomExercise(exercise: CustomExerciseEntity) {
            custom.value = custom.value.filterNot { it.id == exercise.id } + exercise
        }
        override suspend fun upsertCustomExercises(exercises: List<CustomExerciseEntity>) {
            val ids = exercises.map { it.id }.toSet()
            custom.value = custom.value.filterNot { it.id in ids } + exercises
        }
        override suspend fun deleteCustomExercise(exerciseId: String) {
            custom.value = custom.value.filterNot { it.id == exerciseId }
        }
        override fun observeFavoriteExerciseIds(): Flow<List<String>> = favorites
        override suspend fun upsertFavorite(favorite: FavoriteExerciseEntity) {
            favorites.value = (favorites.value + favorite.exerciseId).distinct()
        }
        override suspend fun upsertFavorites(favorites: List<FavoriteExerciseEntity>) {
            this.favorites.value = (this.favorites.value + favorites.map { it.exerciseId }).distinct()
        }
        override suspend fun deleteFavorite(exerciseId: String) {
            favorites.value = favorites.value.filterNot { it == exerciseId }
        }
    }

    private class FakePreferencesGateway : WorkoutsPreferencesGateway {
        val settings = MutableStateFlow(AppSettings())
        val direction = MutableStateFlow<ActiveDirection?>(ActiveDirection.PROGRAMS)
        val draftJson = MutableStateFlow<String?>(null)
        val restTimerJson = MutableStateFlow<String?>(null)
        val cancelledDraftIds = MutableStateFlow<Set<String>>(emptySet())
        val dataStoreWarning = MutableStateFlow<String?>(null)

        var failOnSaveDraftJson: Throwable? = null
        var failOnClearActive: Throwable? = null
        var failOnMarkCancelled: Throwable? = null

        override val settingsFlow: Flow<AppSettings> = settings
        override val activeDirectionFlow: Flow<ActiveDirection?> = direction
        override val activeDraftJsonFlow: Flow<String?> = draftJson
        override val activeRestTimerJsonFlow: Flow<String?> = restTimerJson
        override val cancelledDraftIdsFlow: Flow<Set<String>> = cancelledDraftIds
        override val dataStoreWarningFlow: Flow<String?> = dataStoreWarning

        override suspend fun setSoundOnTimerEnd(enabled: Boolean) {
            settings.value = settings.value.copy(soundOnTimerEnd = enabled)
        }

        override suspend fun setActiveDirection(direction: ActiveDirection?) {
            this.direction.value = direction
        }

        override suspend fun saveActiveWorkoutDraftJson(draftJson: String?) {
            failOnSaveDraftJson?.let { throw it }
            this.draftJson.value = draftJson
        }

        override suspend fun saveActiveRestTimerJson(timerJson: String?) {
            this.restTimerJson.value = timerJson
        }

        override suspend fun saveActiveDraftAndClearRestTimer(draftJson: String) {
            failOnSaveDraftJson?.let { throw it }
            this.draftJson.value = draftJson
            this.restTimerJson.value = null
        }

        override suspend fun clearActiveDraftAndRestTimer() {
            failOnClearActive?.let { throw it }
            this.draftJson.value = null
            this.restTimerJson.value = null
        }

        override suspend fun markDraftCancelledAndClearActive(draftIds: Set<String>) {
            failOnMarkCancelled?.let { throw it }
            if (draftIds.isNotEmpty()) {
                this.cancelledDraftIds.value = this.cancelledDraftIds.value + draftIds
            }
            this.draftJson.value = null
            this.restTimerJson.value = null
        }

        override suspend fun unmarkDraftCancelled(draftId: String) {
            this.cancelledDraftIds.value = this.cancelledDraftIds.value - draftId
        }
    }

    private class FakeProgramPlansGateway : ProgramPlansPreferencesGateway {
        val plans = MutableStateFlow<Map<String, ProgramEnginePlan>>(emptyMap())
        override val programPlansFlow: Flow<Map<String, ProgramEnginePlan>> = plans
        override suspend fun getProgramPlanSnapshot(programId: String): ProgramEnginePlan? = plans.value[programId]
        override suspend fun upsertProgramPlan(plan: ProgramEnginePlan) {
            plans.value = plans.value + (plan.programId to plan)
        }
        override suspend fun deleteProgramPlan(programId: String) {
            plans.value = plans.value - programId
        }
    }

    private fun sampleProgram(): WorkoutProgram {
        val day = ProgramWorkoutDay(
            id = "day_1",
            dayName = "Грудь и спина",
            targetMuscleGroups = listOf(MuscleGroup.CHEST),
            exercises = listOf(
                ProgramExerciseTemplate(
                    exerciseId = "bench_press",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = 2,
                    reps = 10,
                    targetWeight = 60.0,
                ),
            ),
        )
        return WorkoutProgram(
            id = "prog_1",
            name = "Базовая программа",
            description = "Тест",
            goal = "Развитие мышц",
            daysPerWeek = 3,
            workouts = listOf(day),
            createdAt = "2026-11-24",
            status = ProgramStatus.ACTIVE,
        )
    }

    @Test
    fun `enqueued draft save followed by completeWorkoutSession serializes and never restores IN_PROGRESS`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val prog = sampleProgram()
        val started = repo.startProgramWorkoutDraft(prog, prog.workouts.first())
        val updatedDraft = started.copy(
            exercises = started.exercises.map { ex ->
                ex.copy(sets = ex.sets.map { it.copy(completed = true, reps = 10, weightKg = 60.0) })
            },
            notes = "Отлично",
        )

        // Simulate stale autosave queued immediately before finish + duplicate stale save after finish
        repo.enqueueSaveActiveDraft(updatedDraft.copy(notes = "stale_before_finish"))
        val result = repo.completeWorkoutSession(
            draft = updatedDraft,
            notes = "Финальная заметка",
            sessionRpe = 8,
            nowMs = (started.startTimestamp ?: 0L) + 1_200_000L,
        )
        assertTrue(result.isSuccess)

        // Late stale draft save arriving after completion must be ignored
        repo.saveActiveDraft(updatedDraft.copy(status = WorkoutSessionStatus.IN_PROGRESS))
        advanceUntilIdle()

        val savedEntity = sessionDao.getSessionById(started.id)
        assertNotNull(savedEntity)
        assertEquals(WorkoutSessionStatus.COMPLETED, savedEntity!!.status)
        assertEquals("Финальная заметка", savedEntity.notes)
        assertEquals(8, savedEntity.sessionRpe)
        assertNull(prefs.draftJson.value)

        val snapshot = repo.observeWorkoutsSnapshot().first()
        assertNull(snapshot.activeDraft)
    }

    @Test
    fun `cancelActiveWorkoutDraft blocks subsequent stale draft saves from resurrecting cancelled session`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val prog = sampleProgram()
        val started = repo.startProgramWorkoutDraft(prog, prog.workouts.first())

        repo.cancelActiveWorkoutDraft(started.id)
        // Late stale save for the cancelled draft
        repo.enqueueSaveActiveDraft(started.copy(notes = "late_ghost_edit"))
        advanceUntilIdle()

        assertNull(sessionDao.getSessionById(started.id))
        assertNull(prefs.draftJson.value)
        assertNull(repo.observeWorkoutsSnapshot().first().activeDraft)
    }

    @Test
    fun `observeWorkoutsSnapshot recovers active draft from Room when DataStore JSON is missing or corrupted`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val roomDraft = WorkoutSession(
            id = "draft_room_only",
            name = "Тренировка из Room",
            date = "2026-11-24",
            startTime = "12:00",
            startTimestamp = 1_000_000L,
            durationMinutes = 10,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_0",
                    exerciseId = "bench_press",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(ExerciseSet(setNumber = 1, weightKg = 50.0, reps = 10)),
                ),
            ),
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        sessionDao.upsertSession(roomDraft.toEntity())
        prefs.draftJson.value = "{corrupted_json_!!!"

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val snapshot = repo.observeWorkoutsSnapshot().first()
        assertNotNull(snapshot.activeDraft)
        assertEquals("draft_room_only", snapshot.activeDraft!!.id)
        assertFalse(snapshot.activeDraft!!.exercises[0].sets[0].setId.isNullOrBlank())
    }

    @Test
    fun `starting a new draft replaces any leftover IN_PROGRESS sessions so only one draft exists`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        sessionDao.upsertSession(
            WorkoutSession(
                id = "orphan_draft_1",
                name = "Старый черновик",
                date = "2026-11-22",
                startTime = "09:00",
                durationMinutes = 5,
                status = WorkoutSessionStatus.IN_PROGRESS,
            ).toEntity(),
        )
        sessionDao.upsertSession(
            WorkoutSession(
                id = "orphan_draft_2",
                name = "Другой черновик",
                date = "2026-11-23",
                startTime = "10:00",
                durationMinutes = 5,
                status = WorkoutSessionStatus.IN_PROGRESS,
            ).toEntity(),
        )

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val prog = sampleProgram()
        val fresh = repo.startProgramWorkoutDraft(prog, prog.workouts.first())
        val inProgress = sessionDao.getSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS)
        assertEquals(1, inProgress.size)
        assertEquals(fresh.id, inProgress.first().id)
    }

    @Test
    fun `corrupted DataStore draft JSON surfaces storageWarning while recovering Room draft`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val roomDraft = WorkoutSession(
            id = "draft_room_backup",
            name = "Тренировка из Room",
            date = "2026-11-24",
            startTime = "12:00",
            startTimestamp = 1_000_000L,
            durationMinutes = 10,
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        sessionDao.upsertSession(roomDraft.toEntity())
        prefs.draftJson.value = "{not_valid_json"

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val snapshot = repo.observeWorkoutsSnapshot().first()
        assertNotNull(snapshot.activeDraft)
        assertEquals("draft_room_backup", snapshot.activeDraft!!.id)
        assertNotNull(snapshot.storageWarning)
    }

    @Test
    fun `process death between DataStore cancel tombstone and Room delete never resurrects cancelled draft`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val initialRepo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val prog = sampleProgram()
        val started = initialRepo.startProgramWorkoutDraft(prog, prog.workouts.first())
        // Simulate interruption: DataStore recorded tombstone & cleared JSON, Room still has IN_PROGRESS row
        prefs.markDraftCancelledAndClearActive(setOf(started.id))

        val restartedRepo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val snapshotBeforeSeed = restartedRepo.observeWorkoutsSnapshot().first()
        assertNull(snapshotBeforeSeed.activeDraft)

        restartedRepo.ensureInitialDataSeeded()
        assertNull(sessionDao.getSessionById(started.id))
        assertNull(restartedRepo.observeWorkoutsSnapshot().first().activeDraft)
    }

    @Test
    fun `cancelActiveWorkoutDraft preserves Room draft and propagates error if DataStore tombstone write fails`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val prog = sampleProgram()
        val started = repo.startProgramWorkoutDraft(prog, prog.workouts.first())
        prefs.failOnMarkCancelled = IllegalStateException("disk full")

        var caught: Throwable? = null
        try {
            repo.cancelActiveWorkoutDraft(started.id)
        } catch (t: Throwable) {
            caught = t
        }
        assertNotNull(caught)
        assertNotNull(sessionDao.getSessionById(started.id))
        assertNotNull(repo.observeWorkoutsSnapshot().first().activeDraft)
    }

    @Test
    fun `startProgramWorkoutDraft rolls back Room IN_PROGRESS session if DataStore write fails`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        prefs.failOnSaveDraftJson = IllegalStateException("datastore write failed")
        val prog = sampleProgram()
        var caught: Throwable? = null
        try {
            repo.startProgramWorkoutDraft(prog, prog.workouts.first())
        } catch (t: Throwable) {
            caught = t
        }

        assertNotNull(caught)
        assertTrue(sessionDao.getSessionsByStatus(WorkoutSessionStatus.IN_PROGRESS).isEmpty())
        assertNull(repo.observeWorkoutsSnapshot().first().activeDraft)
    }

    @Test
    fun `background draft save failure surfaces storageWarning instead of failing silently`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val prog = sampleProgram()
        val started = repo.startProgramWorkoutDraft(prog, prog.workouts.first())
        prefs.failOnSaveDraftJson = IllegalStateException("io failure")

        repo.enqueueSaveActiveDraft(started.copy(notes = "new note"))
        advanceUntilIdle()

        val warning = repo.observeWorkoutsSnapshot().first().storageWarning
        assertNotNull(warning)
        assertTrue(warning!!.contains("io failure"))
    }

    @Test
    fun `startProgramWorkoutDraftForDate keeps history weight when progression does not exceed it and uses rec reps with isAutoFilled`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        val prefs = FakePreferencesGateway()
        sessionDao.upsertSession(
            WorkoutSession(
                id = "hist_1",
                name = "Прошлая",
                date = "2026-11-20",
                startTime = "10:00",
                durationMinutes = 40,
                exercises = listOf(
                    WorkoutExercise(
                        id = "ex_hist",
                        exerciseId = "barbell_bench_press_flat",
                        name = "Жим штанги лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        requiredEquipment = EquipmentCategory.BARBELL,
                        sets = listOf(
                            ExerciseSet(setNumber = 1, weightKg = 70.0, reps = 8, completed = true),
                            ExerciseSet(setNumber = 2, weightKg = 75.0, reps = 6, completed = true),
                        ),
                    ),
                ),
                status = WorkoutSessionStatus.COMPLETED,
            ).toEntity(),
        )
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val day = ProgramWorkoutDay(
            id = "day_hist",
            dayName = "Грудь",
            targetMuscleGroups = listOf(MuscleGroup.CHEST),
            exercises = listOf(
                ProgramExerciseTemplate(
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = 3,
                    reps = 10,
                    targetWeight = 0.0,
                ),
            ),
        )
        val prog = sampleProgram().copy(workouts = listOf(day))

        val draft = repo.startProgramWorkoutDraftForDate(prog, day, overrideDate = "2026-11-24")
        val sets = draft.exercises.single().sets
        assertEquals(3, sets.size)
        sets.forEach { set ->
            assertEquals(75.0, set.weightKg!!, 0.01)
            assertEquals(10, set.reps)
            assertEquals(true, set.isAutoFilled)
        }
    }

    @Test
    fun `startProgramWorkoutDraftForDate increases weight by 2_5 kg when all sets completed and keeps weight when sets incomplete`() = runTest {
        val completedDao = FakeWorkoutSessionDao()
        completedDao.upsertSession(
            WorkoutSession(
                id = "hist_done",
                name = "Прошлая выполненная",
                date = "2026-11-20",
                startTime = "10:00",
                durationMinutes = 45,
                exercises = listOf(
                    WorkoutExercise(
                        id = "ex_hist_done",
                        exerciseId = "barbell_bench_press_flat",
                        name = "Жим штанги лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        requiredEquipment = EquipmentCategory.BARBELL,
                        sets = listOf(
                            ExerciseSet(setNumber = 1, weightKg = 75.0, reps = 10, completed = true),
                            ExerciseSet(setNumber = 2, weightKg = 75.0, reps = 10, completed = true),
                            ExerciseSet(setNumber = 3, weightKg = 75.0, reps = 10, completed = true),
                        ),
                    ),
                ),
                status = WorkoutSessionStatus.COMPLETED,
            ).toEntity(),
        )
        val completedRepo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = completedDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = FakePreferencesGateway(),
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val day = ProgramWorkoutDay(
            id = "day_prog",
            dayName = "Грудь",
            targetMuscleGroups = listOf(MuscleGroup.CHEST),
            exercises = listOf(
                ProgramExerciseTemplate(
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = 3,
                    reps = 8,
                    repsMin = 8,
                    repsMax = 10,
                    targetWeight = 0.0,
                ),
            ),
        )
        val prog = sampleProgram().copy(workouts = listOf(day))

        val progressedDraft = completedRepo.startProgramWorkoutDraftForDate(prog, day, overrideDate = "2026-11-24")
        val progressedEx = progressedDraft.exercises.single()
        assertEquals(3, progressedEx.sets.size)
        progressedEx.sets.forEach { set ->
            assertEquals(77.5, set.weightKg!!, 0.01)
            assertEquals(8, set.reps)
            assertEquals(true, set.isAutoFilled)
        }
        assertFalse(progressedEx.progressionRecommendationRu.isNullOrBlank())

        // Incomplete sets: 3rd set not completed -> weight stays 75.0 kg
        val incompleteDao = FakeWorkoutSessionDao()
        incompleteDao.upsertSession(
            WorkoutSession(
                id = "hist_inc",
                name = "Прошлая неполная",
                date = "2026-11-20",
                startTime = "10:00",
                durationMinutes = 40,
                exercises = listOf(
                    WorkoutExercise(
                        id = "ex_hist_inc",
                        exerciseId = "barbell_bench_press_flat",
                        name = "Жим штанги лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        requiredEquipment = EquipmentCategory.BARBELL,
                        sets = listOf(
                            ExerciseSet(setNumber = 1, weightKg = 75.0, reps = 10, completed = true),
                            ExerciseSet(setNumber = 2, weightKg = 75.0, reps = 10, completed = true),
                            ExerciseSet(setNumber = 3, weightKg = 75.0, reps = 10, completed = false),
                        ),
                    ),
                ),
                status = WorkoutSessionStatus.COMPLETED,
            ).toEntity(),
        )
        val incompleteRepo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = incompleteDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = FakePreferencesGateway(),
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val heldDraft = incompleteRepo.startProgramWorkoutDraftForDate(prog, day, overrideDate = "2026-11-24")
        val heldSets = heldDraft.exercises.single().sets
        assertEquals(3, heldSets.size)
        heldSets.forEach { set ->
            assertEquals(75.0, set.weightKg!!, 0.01)
            assertEquals(8, set.reps)
            assertEquals(true, set.isAutoFilled)
        }
    }

    @Test
    fun `startProgramWorkoutDraftForDate uses ProgressionEngine recommendation when history is absent`() = runTest {
        val profileDao = FakeUserProfileDao()
        profileDao.upsertProfile(
            UserProfile(
                name = "Атлет",
                age = 28,
                weightKg = 80.0,
                experienceLevel = "Начинающий",
            ).toEntity(),
        )
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = profileDao,
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = FakePreferencesGateway(),
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val exTemplate = ProgramExerciseTemplate(
            exerciseId = "barbell_bench_press_flat",
            name = "Жим штанги лёжа",
            targetMuscle = MuscleGroup.CHEST,
            requiredEquipment = EquipmentCategory.BARBELL,
            sets = 3,
            reps = 10,
            targetWeight = 0.0,
        )
        val day = ProgramWorkoutDay(
            id = "day_rec",
            dayName = "Грудь",
            targetMuscleGroups = listOf(MuscleGroup.CHEST),
            exercises = listOf(exTemplate),
        )
        val prog = sampleProgram().copy(workouts = listOf(day))
        val expectedRec = ProgressionEngine.recommendExercise(
            dayId = day.id,
            dayName = day.dayName,
            exerciseIndex = 0,
            exercise = exTemplate,
            programType = ProgramType.HYPERTROPHY,
            snapshot = StartingWeightSnapshot(
                profile = UserProfile(
                    name = "Атлет",
                    age = 28,
                    weightKg = 80.0,
                    experienceLevel = "Начинающий",
                ),
            ),
        )
        assertTrue(expectedRec.recommendedWeightKg > 0.0)

        val draft = repo.startProgramWorkoutDraftForDate(prog, day, overrideDate = "2026-11-24")
        val sets = draft.exercises.single().sets
        assertEquals(expectedRec.recommendedSets, sets.size)
        sets.forEach { set ->
            assertEquals(expectedRec.recommendedWeightKg, set.weightKg!!, 0.01)
            assertEquals(expectedRec.recommendedReps, set.reps)
            assertEquals(true, set.isAutoFilled)
        }
    }

    @Test
    fun `startProgramWorkoutDraftForDate leaves weight empty without inventing numbers when recommendation requires weight selection`() = runTest {
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = FakePreferencesGateway(),
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val day = ProgramWorkoutDay(
            id = "day_empty",
            dayName = "Грудь",
            targetMuscleGroups = listOf(MuscleGroup.CHEST),
            exercises = listOf(
                ProgramExerciseTemplate(
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = 3,
                    reps = 10,
                    targetWeight = 0.0,
                ),
            ),
        )
        val prog = sampleProgram().copy(workouts = listOf(day))

        val draft = repo.startProgramWorkoutDraftForDate(prog, day, overrideDate = "2026-11-24")
        val sets = draft.exercises.single().sets
        assertEquals(3, sets.size)
        sets.forEach { set ->
            assertNull(set.weightKg)
            assertEquals(10, set.reps)
            assertEquals(true, set.isAutoFilled)
        }
    }

    @Test
    fun `startProgramWorkoutDraftForDate uses deload recommendation directly without recalculating`() = runTest {
        val sessionDao = FakeWorkoutSessionDao()
        sessionDao.upsertSession(
            WorkoutSession(
                id = "hist_deload",
                name = "Прошлая",
                date = "2026-11-20",
                startTime = "10:00",
                durationMinutes = 45,
                exercises = listOf(
                    WorkoutExercise(
                        id = "ex_hist",
                        exerciseId = "barbell_bench_press_flat",
                        name = "Жим штанги лёжа",
                        targetMuscle = MuscleGroup.CHEST,
                        requiredEquipment = EquipmentCategory.BARBELL,
                        sets = listOf(
                            ExerciseSet(setNumber = 1, weightKg = 100.0, reps = 10, completed = true),
                        ),
                    ),
                ),
                status = WorkoutSessionStatus.COMPLETED,
            ).toEntity(),
        )
        val plansGateway = FakeProgramPlansGateway()
        val deloadPlan = ProgramEnginePlan(
            programId = "prog_1",
            programType = ProgramType.HYPERTROPHY,
            periodization = PeriodizationConfig(
                type = PeriodizationType.LINEAR,
                cycleWeeks = 4,
                currentWeek = 4,
                deloadEveryWeeks = 4,
                startDateIso = "2026-11-01",
            ),
        )
        plansGateway.upsertProgramPlan(deloadPlan)

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = FakePreferencesGateway(),
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
            programPlansGateway = plansGateway,
        )

        val day = ProgramWorkoutDay(
            id = "day_deload",
            dayName = "Грудь",
            targetMuscleGroups = listOf(MuscleGroup.CHEST),
            exercises = listOf(
                ProgramExerciseTemplate(
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим штанги лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    requiredEquipment = EquipmentCategory.BARBELL,
                    sets = 4,
                    reps = 8,
                    targetWeight = 100.0,
                ),
            ),
        )
        val prog = sampleProgram().copy(workouts = listOf(day))

        val draft = repo.startProgramWorkoutDraftForDate(prog, day, overrideDate = "2026-11-24")
        val sets = draft.exercises.single().sets
        // Deload week reduces sets & intensity directly from ProgressionEngine (less than history 100kg and 4 sets)
        assertTrue(sets.size < 4)
        sets.forEach { set ->
            assertTrue((set.weightKg ?: 0.0) in 1.0..99.0)
            assertEquals(8, set.reps)
            assertEquals(true, set.isAutoFilled)
        }
    }

    private class RecordingRestTimerAlertScheduler : RestTimerAlertScheduler {
        data class ScheduledCall(
            val endTimestampMs: Long,
            val exerciseName: String,
            val vibrate: Boolean,
            val sound: Boolean,
        )

        val scheduledCalls = mutableListOf<ScheduledCall>()
        var cancelCallCount = 0

        override fun scheduleRestTimer(
            endTimestampMs: Long,
            exerciseName: String,
            vibrate: Boolean,
            sound: Boolean,
        ) {
            scheduledCalls.add(ScheduledCall(endTimestampMs, exerciseName, vibrate, sound))
        }

        override fun cancelRestTimer() {
            cancelCallCount += 1
        }
    }

    @Test
    fun `setRestTimerSoundEnabled persists soundOnTimerEnd and reschedules active future alarm`() = runTest {
        val prefs = FakePreferencesGateway()
        val scheduler = RecordingRestTimerAlertScheduler()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val futureEndMs = System.currentTimeMillis() + 60_000L
        val timer = RestTimerState(
            totalSeconds = 60,
            endTimestampMs = futureEndMs,
            exerciseId = "bench",
            exerciseName = "Жим лёжа",
        )
        prefs.restTimerJson.value = json.encodeToString(timer)

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
            restTimerAlertScheduler = scheduler,
        )

        repo.setRestTimerSoundEnabled(false)
        advanceUntilIdle()

        assertFalse(prefs.settings.value.soundOnTimerEnd)
        assertEquals(1, scheduler.scheduledCalls.size)
        val call = scheduler.scheduledCalls.single()
        assertEquals(futureEndMs, call.endTimestampMs)
        assertEquals("Жим лёжа", call.exerciseName)
        assertTrue(call.vibrate)
        assertFalse(call.sound)
        assertEquals(0, scheduler.cancelCallCount)
    }

    @Test
    fun `setRestTimerSoundEnabled cancels alarm when active timer is paused or expired`() = runTest {
        val prefs = FakePreferencesGateway()
        val scheduler = RecordingRestTimerAlertScheduler()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val pausedTimer = RestTimerState(
            totalSeconds = 90,
            endTimestampMs = System.currentTimeMillis() + 45_000L,
            pausedRemainingSeconds = 45,
            exerciseId = "squat",
            exerciseName = "Приседания",
        )
        prefs.restTimerJson.value = json.encodeToString(pausedTimer)

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
            restTimerAlertScheduler = scheduler,
        )

        repo.setRestTimerSoundEnabled(false)
        advanceUntilIdle()
        assertFalse(prefs.settings.value.soundOnTimerEnd)
        assertTrue(scheduler.scheduledCalls.isEmpty())
        assertEquals(1, scheduler.cancelCallCount)

        val expiredTimer = RestTimerState(
            totalSeconds = 60,
            endTimestampMs = System.currentTimeMillis() - 5_000L,
            exerciseId = "squat",
            exerciseName = "Приседания",
        )
        prefs.restTimerJson.value = json.encodeToString(expiredTimer)

        repo.setRestTimerSoundEnabled(true)
        advanceUntilIdle()
        assertTrue(prefs.settings.value.soundOnTimerEnd)
        assertTrue(scheduler.scheduledCalls.isEmpty())
        assertEquals(2, scheduler.cancelCallCount)
    }

    @Test
    fun `dataStoreWarningFlow surfaces corruption warning in storageWarning without losing settings or draft`() = runTest {
        val prefs = FakePreferencesGateway()
        prefs.settings.value = AppSettings(soundOnTimerEnd = false, vibrateOnTimerEnd = true)
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val draft = WorkoutSession(
            id = "draft_keep",
            name = "Спина",
            date = "2026-11-24",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            durationMinutes = 0,
            status = WorkoutSessionStatus.IN_PROGRESS,
        )
        prefs.draftJson.value = json.encodeToString(draft)
        prefs.dataStoreWarning.value = "Обнаружено повреждение сохранённых планов программ."

        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val snapshot = repo.observeWorkoutsSnapshot().first()
        assertEquals("Обнаружено повреждение сохранённых планов программ.", snapshot.storageWarning)
        assertFalse(snapshot.appSettings.soundOnTimerEnd)
        assertTrue(snapshot.appSettings.vibrateOnTimerEnd)
        assertEquals("draft_keep", snapshot.activeDraft?.id)
    }

    @Test
    fun `saveActiveDraft and completeWorkoutSession preserve SetTypes RIR RPE and exclude warmups from metrics`() = runTest {
        val prefs = FakePreferencesGateway()
        val sessionDao = FakeWorkoutSessionDao()
        val repo = DefaultWorkoutsRepository(
            workoutProgramDao = FakeWorkoutProgramDao(),
            workoutSessionDao = sessionDao,
            sportSessionDao = FakeSportSessionDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            userProfileDao = FakeUserProfileDao(),
            profileDetailsDao = FakeProfileDetailsDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesDataStore = prefs,
            persistenceDispatcher = StandardTestDispatcher(testScheduler),
        )

        val draft = WorkoutSession(
            id = "draft_effort_persist",
            name = "Жимы",
            date = "2026-11-25",
            startTime = "10:00",
            startTimestamp = 1_000_000L,
            durationMinutes = 35,
            status = WorkoutSessionStatus.IN_PROGRESS,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_bench",
                    exerciseId = "barbell_bench_press_flat",
                    name = "Жим лёжа",
                    targetMuscle = MuscleGroup.CHEST,
                    sets = listOf(
                        ExerciseSet(1, weightKg = 40.0, reps = 10, setType = SetType.WARMUP, rir = 5, rpe = 5, completed = true, setId = "s1"),
                        ExerciseSet(2, weightKg = 80.0, reps = 8, setType = SetType.DROP_SET, rir = 1, rpe = 9, completed = true, setId = "s2"),
                    ),
                ),
            ),
        )

        repo.saveActiveDraft(draft)
        advanceUntilIdle()

        val observedBeforeComplete = repo.observeWorkoutsSnapshot().first()
        val savedDraftSets = observedBeforeComplete.activeDraft?.exercises?.single()?.sets.orEmpty()
        assertEquals(2, savedDraftSets.size)
        assertEquals(SetType.WARMUP, savedDraftSets[0].setType)
        assertEquals(5, savedDraftSets[0].rir)
        assertEquals(5, savedDraftSets[0].rpe)
        assertEquals(SetType.DROP_SET, savedDraftSets[1].setType)
        assertEquals(1, savedDraftSets[1].rir)
        assertEquals(9, savedDraftSets[1].rpe)

        val completed = repo.completeWorkoutSession(draft, notes = "Ок", sessionRpe = 9, nowMs = 3_100_000L).getOrThrow()
        assertEquals(1, completed.completedSets)
        assertEquals(8, completed.totalReps)
        assertEquals(640.0, completed.totalVolumeKg, 0.01)
        assertEquals(SetType.WARMUP, completed.exercises.single().sets[0].setType)
        assertEquals(SetType.DROP_SET, completed.exercises.single().sets[1].setType)
    }
}

