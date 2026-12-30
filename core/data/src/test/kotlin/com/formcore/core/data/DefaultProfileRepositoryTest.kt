package com.formcore.core.data

import com.formcore.core.database.DatabaseResetGateway
import com.formcore.core.database.FormDatabase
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
import com.formcore.core.datastore.ProfilePreferencesGateway
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.FormBackupCodec
import com.formcore.core.domain.FormBackupPayload
import com.formcore.core.domain.ProfileAvatarStorage
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DefaultProfileRepositoryTest {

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
            checkins.value = checkins.value.filterNot { it.id == checkin.id } + checkin
        }
        override suspend fun upsertWellbeingCheckins(checkins: List<WellbeingCheckinEntity>) {
            val ids = checkins.map { it.id }.toSet()
            this.checkins.value = this.checkins.value.filterNot { it.id in ids } + checkins
        }
        override fun observeBodyMeasurements(): Flow<List<BodyMeasurementEntity>> = measurements
        override suspend fun upsertBodyMeasurement(measurement: BodyMeasurementEntity) {
            measurements.value = measurements.value.filterNot { it.id == measurement.id } + measurement
        }
        override suspend fun upsertBodyMeasurements(measurements: List<BodyMeasurementEntity>) {
            val ids = measurements.map { it.id }.toSet()
            this.measurements.value = this.measurements.value.filterNot { it.id in ids } + measurements
        }
        override fun observeAdaptiveHistory(): Flow<List<AdaptiveRecommendationHistoryEntity>> = adaptive
        override suspend fun upsertAdaptiveHistory(entry: AdaptiveRecommendationHistoryEntity) {
            adaptive.value = adaptive.value + entry
        }
        override suspend fun upsertAdaptiveHistoryList(entries: List<AdaptiveRecommendationHistoryEntity>) {
            val ids = entries.map { it.id }.toSet()
            adaptive.value = adaptive.value.filterNot { it.id in ids } + entries
        }
    }

    private class FakeWorkoutSessionDao : WorkoutSessionDao {
        val sessions = MutableStateFlow<List<WorkoutSessionEntity>>(emptyList())
        override fun observeAllSessions(): Flow<List<WorkoutSessionEntity>> = sessions
        override fun observeCompletedSessions(): Flow<List<WorkoutSessionEntity>> =
            sessions.map { list -> list.filter { it.status == WorkoutSessionStatus.COMPLETED } }
        override suspend fun getSessionsSnapshot(): List<WorkoutSessionEntity> = sessions.value
        override suspend fun getCompletedSessionsSnapshot(): List<WorkoutSessionEntity> =
            sessions.value.filter { it.status == WorkoutSessionStatus.COMPLETED }
        override suspend fun getSessionById(sessionId: String): WorkoutSessionEntity? =
            sessions.value.firstOrNull { it.id == sessionId }
        override suspend fun getSessionsByStatus(status: WorkoutSessionStatus): List<WorkoutSessionEntity> =
            sessions.value.filter { it.status == status }
        override suspend fun upsertSession(session: WorkoutSessionEntity) {
            sessions.value = sessions.value.filterNot { it.id == session.id } + session
        }
        override suspend fun upsertSessions(sessions: List<WorkoutSessionEntity>) {
            val ids = sessions.map { it.id }.toSet()
            this.sessions.value = this.sessions.value.filterNot { it.id in ids } + sessions
        }
        override suspend fun deleteSession(sessionId: String) {
            sessions.value = sessions.value.filterNot { it.id == sessionId }
        }
        override suspend fun deleteSessionsByStatus(status: WorkoutSessionStatus) {
            sessions.value = sessions.value.filterNot { it.status == status }
        }
    }

    private class FakeSportSessionDao : SportSessionDao {
        val sports = MutableStateFlow<List<SportSessionEntity>>(emptyList())
        override fun observeAllSportSessions(): Flow<List<SportSessionEntity>> = sports
        override suspend fun upsertSportSession(session: SportSessionEntity) {
            sports.value = sports.value + session
        }
        override suspend fun upsertSportSessions(sessions: List<SportSessionEntity>) {
            val ids = sessions.map { it.id }.toSet()
            sports.value = sports.value.filterNot { it.id in ids } + sessions
        }
        override suspend fun deleteSportSession(sessionId: String) {
            sports.value = sports.value.filterNot { it.id == sessionId }
        }
    }

    private class FakeWorkoutProgramDao : WorkoutProgramDao {
        val programs = MutableStateFlow<List<ProgramWithDays>>(emptyList())
        override fun observeProgramsWithDays(): Flow<List<ProgramWithDays>> = programs
        override suspend fun getProgramsWithDaysSnapshot(): List<ProgramWithDays> = programs.value
        override suspend fun upsertProgram(program: WorkoutProgramEntity) {
            val remaining = programs.value.filterNot { it.program.id == program.id }
            val existingDays = programs.value.firstOrNull { it.program.id == program.id }?.days.orEmpty()
            programs.value = remaining + ProgramWithDays(program = program, days = existingDays)
        }
        override suspend fun upsertPrograms(programs: List<WorkoutProgramEntity>) {
            programs.forEach { upsertProgram(it) }
        }
        override suspend fun upsertDays(days: List<ProgramDayEntity>) {
            val grouped = days.groupBy { it.programId }
            programs.value = programs.value.map { entry ->
                val newDays = grouped[entry.program.id]
                if (newDays != null) entry.copy(days = newDays) else entry
            }
        }
        override suspend fun deleteDaysForProgram(programId: String) {
            programs.value = programs.value.map { entry ->
                if (entry.program.id == programId) entry.copy(days = emptyList()) else entry
            }
        }
        override suspend fun deleteProgram(programId: String) {
            programs.value = programs.value.filterNot { it.program.id == programId }
        }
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
        override suspend fun upsertDay(day: CustomActivityDayEntity) {
            days.value = days.value.filterNot { it.dateStr == day.dateStr } + day
        }
        override suspend fun upsertDays(days: List<CustomActivityDayEntity>) {
            val keys = days.map { it.dateStr }.toSet()
            this.days.value = this.days.value.filterNot { it.dateStr in keys } + days
        }
        override suspend fun deleteDay(dateStr: String) {
            days.value = days.value.filterNot { it.dateStr == dateStr }
        }
    }

    private class FakeExerciseCatalogDao : ExerciseCatalogDao {
        val custom = MutableStateFlow<List<CustomExerciseEntity>>(emptyList())
        val favs = MutableStateFlow<List<String>>(emptyList())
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
        override fun observeFavoriteExerciseIds(): Flow<List<String>> = favs
        override suspend fun upsertFavorite(favorite: FavoriteExerciseEntity) {
            favs.value = (favs.value + favorite.exerciseId).distinct()
        }
        override suspend fun upsertFavorites(favorites: List<FavoriteExerciseEntity>) {
            favs.value = (favs.value + favorites.map { it.exerciseId }).distinct()
        }
        override suspend fun deleteFavorite(exerciseId: String) {
            favs.value = favs.value.filterNot { it == exerciseId }
        }
    }

    private class FakeProfilePreferencesGateway : ProfilePreferencesGateway {
        val settings = MutableStateFlow(AppSettings())
        var backupSnapshot = com.formcore.core.datastore.BackupPreferencesSnapshot()
        var resetCalls = 0
        var failNextRestore = false
        override val settingsFlow: Flow<AppSettings> = settings
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
            settings.value = transform(settings.value)
        }
        override suspend fun resetAllPreferences() {
            resetCalls++
            settings.value = AppSettings()
            backupSnapshot = com.formcore.core.datastore.BackupPreferencesSnapshot()
        }
        override suspend fun exportPreferencesForBackup(): com.formcore.core.datastore.BackupPreferencesSnapshot =
            backupSnapshot.copy(settings = settings.value)
        override suspend fun restorePreferencesFromBackup(snapshot: com.formcore.core.datastore.BackupPreferencesSnapshot) {
            if (failNextRestore) {
                failNextRestore = false
                throw java.io.IOException("Simulated disk full error")
            }
            backupSnapshot = snapshot
            settings.value = snapshot.settings
        }
    }

    private class FakeDatabaseResetGateway(
        private val onClear: () -> Unit,
    ) : DatabaseResetGateway {
        var clearCalls = 0
        override suspend fun clearAllTables() {
            clearCalls++
            onClear()
        }
    }

    private class FakeProfileAvatarStorage(
        val dir: File,
    ) : ProfileAvatarStorage {
        private var counter = 0
        var failNextSave = false

        override suspend fun saveProcessedAvatarFromUri(sourceUri: String): Result<String> {
            if (failNextSave || sourceUri.contains("corrupt")) {
                failNextSave = false
                return Result.failure(IllegalStateException("Повреждённое изображение"))
            }
            dir.mkdirs()
            val file = File(dir, "avatar_${++counter}.jpg")
            file.writeText("jpeg-$sourceUri")
            return Result.success(file.absolutePath)
        }

        override suspend fun deleteAvatarFile(path: String?) {
            if (!path.isNullOrBlank()) {
                File(path).delete()
            }
        }

        override suspend fun clearAllAvatars() {
            dir.listFiles()?.forEach { it.delete() }
        }

        override fun isReadableAvatarFile(path: String?): Boolean =
            !path.isNullOrBlank() && File(path).let { it.isFile && it.length() > 0L }
    }

    private fun createSut(
        avatarStorage: ProfileAvatarStorage = NoOpProfileAvatarStorage,
    ): Triple<DefaultProfileRepository, FakeProfileDetailsDao, Pair<FakeProfilePreferencesGateway, FakeDatabaseResetGateway>> {
        val profileDao = FakeUserProfileDao()
        val detailsDao = FakeProfileDetailsDao()
        val prefs = FakeProfilePreferencesGateway()
        val resetGateway = FakeDatabaseResetGateway {
            profileDao.profile.value = null
            detailsDao.equipment.value = emptyList()
            detailsDao.params.value = null
            detailsDao.checkins.value = emptyList()
            detailsDao.measurements.value = emptyList()
        }
        val repo = DefaultProfileRepository(
            userProfileDao = profileDao,
            profileDetailsDao = detailsDao,
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            workoutProgramDao = FakeWorkoutProgramDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            activityDayDao = FakeActivityDayDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesGateway = prefs,
            databaseResetGateway = resetGateway,
            profileAvatarStorage = avatarStorage,
        )
        return Triple(repo, detailsDao, prefs to resetGateway)
    }

    @Test
    fun `updateProfile syncs goal and level with UserFitnessParameters and saveUserParameters syncs back`() = runTest {
        val (repo, _, _) = createSut()

        val updateRes = repo.updateProfile(
            UserProfile(
                name = "Иван",
                age = 27,
                heightCm = 180,
                weightKg = 78.5,
                fitnessGoal = "Сила",
                experienceLevel = "Продвинутый",
            ),
        )
        assertTrue(updateRes.isSuccess)

        val snap1 = repo.observeProfileWorkspace().first()
        assertEquals("Иван", snap1.userProfile.name)
        assertEquals("Сила", snap1.userParameters.goal)
        assertEquals("Продвинутый", snap1.userParameters.level)

        val paramsRes = repo.saveUserParameters(
            UserFitnessParameters(
                goal = "Выносливость",
                level = "Средний",
                location = "В зале",
                daysPerWeek = 4,
                durationMinutes = 60,
                availableDays = listOf("Пн", "Вт", "Чт", "Сб"),
                preferredMuscles = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                healthRestrictions = listOf("Боль в пояснице", "Боль в пояснице"),
                excludedExercises = listOf(" Становая тяга ", ""),
            ),
        )
        assertTrue(paramsRes.isSuccess)

        val snap2 = repo.observeProfileWorkspace().first()
        assertEquals("Выносливость", snap2.userProfile.fitnessGoal)
        assertEquals("Средний", snap2.userProfile.experienceLevel)
        assertEquals(listOf("Боль в пояснице"), snap2.userParameters.healthRestrictions)
        assertEquals(listOf("Становая тяга"), snap2.userParameters.excludedExercises)
    }

    @Test
    fun `applyEquipmentPreset persists selected items and saveBodyMeasurement validates input`() = runTest {
        val (repo, _, _) = createSut()

        val presetRes = repo.applyEquipmentPreset(EquipmentPreset.BODYWEIGHT_ONLY)
        assertTrue(presetRes.isSuccess)

        val snap = repo.observeProfileWorkspace().first()
        val selected = snap.equipmentList.filter { it.selected }.map { it.id }
        assertEquals(listOf(EquipmentCategory.BODYWEIGHT), selected)

        val invalidMeasurement = repo.saveBodyMeasurement(
            BodyMeasurement(
                id = "",
                date = "2026-11-25",
                weightKg = null,
                waistCm = null,
                createdAt = 0L,
            ),
        )
        assertTrue(invalidMeasurement.isFailure)

        val validMeasurement = repo.saveBodyMeasurement(
            BodyMeasurement(
                id = "",
                date = "2026-11-25",
                weightKg = 79.2,
                waistCm = 80.5,
                notes = "Утром",
                createdAt = 1_000L,
            ),
        )
        assertTrue(validMeasurement.isSuccess)
        assertEquals(1, repo.observeProfileWorkspace().first().bodyMeasurements.size)
    }

    @Test
    fun `saveWellbeingCheckin clamps values and resetAllData clears Room and DataStore`() = runTest {
        val (repo, _, gateways) = createSut()
        val (prefs, resetGateway) = gateways

        repo.updateSettings {
            it.copy(
                theme = ThemeMode.LIGHT,
                accentColor = AccentColorMode.AMBER,
                defaultRestSeconds = 120,
            )
        }
        val checkinRes = repo.saveWellbeingCheckin(
            WellbeingCheckin(
                id = "",
                date = "2026-11-25",
                sleepHours = 28.0,
                fatigue = 9,
                soreness = 0,
                jointPain = 3,
                createdAt = 1_000L,
            ),
        )
        assertTrue(checkinRes.isSuccess)
        val savedCheckin = checkinRes.getOrThrow()
        assertEquals(24.0, savedCheckin.sleepHours!!, 0.01)
        assertEquals(5, savedCheckin.fatigue)
        assertEquals(1, savedCheckin.soreness)

        val resetRes = repo.resetAllData()
        assertTrue(resetRes.isSuccess)
        assertEquals(1, resetGateway.clearCalls)
        assertEquals(1, prefs.resetCalls)

        val wiped = repo.observeProfileWorkspace().first()
        assertEquals("", wiped.userProfile.name)
        assertTrue(wiped.wellbeingCheckins.isEmpty())
        assertEquals(ThemeMode.DARK, wiped.settings.theme)
    }

    @Test
    fun `exportBackupJson and importBackupJson restore full data and reject tampered backup without clearing data`() = runTest {
        val (repo, _, gateways) = createSut()
        val (prefs, _) = gateways

        repo.updateProfile(
            UserProfile(
                name = "Олег",
                age = 30,
                heightCm = 180,
                weightKg = 82.0,
                fitnessGoal = "Сила",
                experienceLevel = "Средний",
            ),
        )
        repo.updateSettings { it.copy(theme = ThemeMode.LIGHT, refreshRateHz = 90) }
        repo.saveBodyMeasurement(
            BodyMeasurement(id = "", date = "2026-11-25", weightKg = 82.0, waistCm = 80.0, createdAt = 100L),
        )

        val exportedJson = repo.exportBackupJson().getOrThrow()
        val inspection = repo.inspectBackupJson(exportedJson).getOrThrow()
        assertEquals(1, inspection.measurementsCount)

        // Wipe and restore
        repo.resetAllData()
        assertEquals("", repo.observeProfileWorkspace().first().userProfile.name)

        val imported = repo.importBackupJson(exportedJson)
        assertTrue(imported.isSuccess)

        val restored = repo.observeProfileWorkspace().first()
        assertEquals("Олег", restored.userProfile.name)
        assertEquals(1, restored.bodyMeasurements.size)
        assertEquals(ThemeMode.LIGHT, prefs.settings.value.theme)
        assertEquals(90, prefs.settings.value.refreshRateHz)

        // Tampered JSON must fail BEFORE clearing existing data
        val tampered = exportedJson.replace("\"Олег\"", "\"Хакер\"")
        val tamperResult = repo.importBackupJson(tampered)
        assertTrue(tamperResult.isFailure)
        assertEquals("Олег", repo.observeProfileWorkspace().first().userProfile.name)
    }

    @Test
    fun `importBackupJson rolls back both Room and DataStore when preferences restore fails`() = runTest {
        val profileDao = FakeUserProfileDao()
        val detailsDao = FakeProfileDetailsDao()
        val prefs = FakeProfilePreferencesGateway()
        val resetGateway = FakeDatabaseResetGateway {
            profileDao.profile.value = null
            detailsDao.equipment.value = emptyList()
            detailsDao.params.value = null
            detailsDao.checkins.value = emptyList()
            detailsDao.measurements.value = emptyList()
        }
        val repo = DefaultProfileRepository(
            userProfileDao = profileDao,
            profileDetailsDao = detailsDao,
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            workoutProgramDao = FakeWorkoutProgramDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            activityDayDao = FakeActivityDayDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesGateway = prefs,
            databaseResetGateway = resetGateway,
        )

        // Prepare valid foreign backup to import
        repo.updateProfile(
            UserProfile(name = "НовыйАтлет", age = 22, heightCm = 175, weightKg = 70.0),
        )
        repo.updateSettings { it.copy(theme = ThemeMode.LIGHT, defaultRestSeconds = 120) }
        val foreignBackupJson = repo.exportBackupJson().getOrThrow()

        // Establish current existing user state
        repo.updateProfile(
            UserProfile(name = "ТекущийАтлет", age = 32, heightCm = 185, weightKg = 88.0),
        )
        repo.updateSettings { it.copy(theme = ThemeMode.DARK, defaultRestSeconds = 90) }
        repo.saveBodyMeasurement(
            BodyMeasurement(id = "bm_orig", date = "2026-11-20", weightKg = 88.0, createdAt = 50L),
        )

        // Simulate I/O failure inside DataStore after Room transaction commits
        prefs.failNextRestore = true
        val failedImport = repo.importBackupJson(foreignBackupJson)
        assertTrue(failedImport.isFailure)

        // Both Room AND DataStore must reflect original pre-import user state (no split-brain)
        val afterRollback = repo.observeProfileWorkspace().first()
        assertEquals("ТекущийАтлет", afterRollback.userProfile.name)
        assertEquals(88.0, afterRollback.userProfile.weightKg, 0.01)
        assertEquals(1, afterRollback.bodyMeasurements.size)
        assertEquals("bm_orig", afterRollback.bodyMeasurements.first().id)
        assertEquals(ThemeMode.DARK, afterRollback.settings.theme)
        assertEquals(90, afterRollback.settings.defaultRestSeconds)
    }

    @Test
    fun `importBackupJson rolls back cleanly when Room transaction aborts mid-import and supports idempotent repeat imports`() = runTest {
        val profileDao = FakeUserProfileDao()
        val detailsDao = FakeProfileDetailsDao()
        val prefs = FakeProfilePreferencesGateway()
        val resetGateway = FakeDatabaseResetGateway {
            profileDao.profile.value = null
            detailsDao.equipment.value = emptyList()
            detailsDao.params.value = null
            detailsDao.checkins.value = emptyList()
            detailsDao.measurements.value = emptyList()
        }
        var failTransaction = false
        val rollbackRunner = object : com.formcore.core.database.DatabaseTransactionRunner {
            override suspend fun <R> runInTransaction(block: suspend () -> R): R {
                val savedProfile = profileDao.profile.value
                val savedMeasurements = detailsDao.measurements.value
                val savedParams = detailsDao.params.value
                return try {
                    val out = block()
                    if (failTransaction) throw IllegalStateException("Simulated SQLite write abort")
                    out
                } catch (t: Throwable) {
                    profileDao.profile.value = savedProfile
                    detailsDao.measurements.value = savedMeasurements
                    detailsDao.params.value = savedParams
                    throw t
                }
            }
        }
        val repo = DefaultProfileRepository(
            userProfileDao = profileDao,
            profileDetailsDao = detailsDao,
            workoutSessionDao = FakeWorkoutSessionDao(),
            sportSessionDao = FakeSportSessionDao(),
            workoutProgramDao = FakeWorkoutProgramDao(),
            weeklyScheduleDao = FakeWeeklyScheduleDao(),
            activityDayDao = FakeActivityDayDao(),
            exerciseCatalogDao = FakeExerciseCatalogDao(),
            preferencesGateway = prefs,
            databaseResetGateway = resetGateway,
            transactionRunner = rollbackRunner,
        )

        repo.updateProfile(UserProfile(name = "Бэкап", age = 26, heightCm = 179, weightKg = 79.0))
        repo.saveBodyMeasurement(BodyMeasurement(id = "bm_b", date = "2026-11-24", weightKg = 79.0, createdAt = 200L))
        val backupJson = repo.exportBackupJson().getOrThrow()

        repo.updateProfile(UserProfile(name = "Локальный", age = 29, heightCm = 181, weightKg = 84.0))
        failTransaction = true
        val aborted = repo.importBackupJson(backupJson)
        assertTrue(aborted.isFailure)
        assertEquals("Локальный", repo.observeProfileWorkspace().first().userProfile.name)

        // Repeated idempotent imports must succeed without duplicating records
        failTransaction = false
        assertTrue(repo.importBackupJson(backupJson).isSuccess)
        assertTrue(repo.importBackupJson(backupJson).isSuccess)
        val finalState = repo.observeProfileWorkspace().first()
        assertEquals("Бэкап", finalState.userProfile.name)
        assertEquals(1, finalState.bodyMeasurements.size)
    }

    @Test
    fun `avatar upload, replacement, profile text edit preservation, removal, and reset delete obsolete files`() = runTest {
        val tempDir = Files.createTempDirectory("form_avatar_repo_test").toFile()
        try {
            val avatarStorage = FakeProfileAvatarStorage(tempDir)
            val (repo, _, _) = createSut(avatarStorage = avatarStorage)

            // 1. Set first avatar
            val firstPath = repo.updateProfileAvatarFromUri("content://picker/photo_1").getOrThrow()
            assertTrue(File(firstPath).isFile)
            assertEquals(firstPath, repo.observeProfileWorkspace().first().userProfile.avatarPath)

            // 2. Editing text profile fields MUST preserve avatarPath
            assertTrue(
                repo.updateProfile(
                    UserProfile(name = "Артём", age = 26, heightCm = 178, weightKg = 76.0),
                ).isSuccess,
            )
            assertEquals(firstPath, repo.observeProfileWorkspace().first().userProfile.avatarPath)

            // 3. Corrupt image fails safely and preserves previous avatar
            val corruptRes = repo.updateProfileAvatarFromUri("content://picker/corrupt_file")
            assertTrue(corruptRes.isFailure)
            assertEquals(firstPath, repo.observeProfileWorkspace().first().userProfile.avatarPath)
            assertTrue(File(firstPath).isFile)

            // 4. Replacing avatar deletes old file on disk
            val secondPath = repo.updateProfileAvatarFromUri("content://picker/photo_2").getOrThrow()
            assertFalse(File(firstPath).exists())
            assertTrue(File(secondPath).isFile)
            assertEquals(secondPath, repo.observeProfileWorkspace().first().userProfile.avatarPath)

            // 5. Removing avatar clears path and deletes local file
            assertTrue(repo.removeProfileAvatar().isSuccess)
            assertFalse(File(secondPath).exists())
            assertNull(repo.observeProfileWorkspace().first().userProfile.avatarPath)

            // 6. resetAllData clears any remaining avatar files
            val thirdPath = repo.updateProfileAvatarFromUri("content://picker/photo_3").getOrThrow()
            assertTrue(File(thirdPath).isFile)
            assertTrue(repo.resetAllData().isSuccess)
            assertFalse(File(thirdPath).exists())
            assertNull(repo.observeProfileWorkspace().first().userProfile.avatarPath)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `importing cross-device backup with unreadable avatarPath preserves local avatar file`() = runTest {
        val tempDir = Files.createTempDirectory("form_avatar_backup_test").toFile()
        try {
            val avatarStorage = FakeProfileAvatarStorage(tempDir)
            val (repo, _, _) = createSut(avatarStorage = avatarStorage)

            val localAvatarPath = repo.updateProfileAvatarFromUri("content://picker/local_avatar").getOrThrow()
            assertTrue(File(localAvatarPath).isFile)

            val foreignPayload = FormBackupPayload(
                userProfile = UserProfile(
                    name = "Импорт",
                    age = 25,
                    heightCm = 180,
                    weightKg = 78.0,
                    avatarPath = "/data/user/0/other.device/files/avatars/missing.jpg",
                ),
            )
            val backupJson = FormBackupCodec.encode(
                payload = foreignPayload,
                dbSchemaVersion = FormDatabase.SCHEMA_VERSION,
            )

            assertTrue(repo.importBackupJson(backupJson).isSuccess)
            // Profile path is cleared in DB because the foreign path is unreadable locally,
            // but the existing local avatar file must NOT be deleted on disk.
            assertNull(repo.observeProfileWorkspace().first().userProfile.avatarPath)
            assertTrue(File(localAvatarPath).isFile)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
