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
import com.formcore.core.datastore.WorkoutsPreferencesGateway
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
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

        override suspend fun getSessionsSnapshot(): List<WorkoutSessionEntity> =
            sessions.value.values.toList()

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

        var failOnSaveDraftJson: Throwable? = null
        var failOnClearActive: Throwable? = null
        var failOnMarkCancelled: Throwable? = null

        override val settingsFlow: Flow<AppSettings> = settings
        override val activeDirectionFlow: Flow<ActiveDirection?> = direction
        override val activeDraftJsonFlow: Flow<String?> = draftJson
        override val activeRestTimerJsonFlow: Flow<String?> = restTimerJson
        override val cancelledDraftIdsFlow: Flow<Set<String>> = cancelledDraftIds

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
}
