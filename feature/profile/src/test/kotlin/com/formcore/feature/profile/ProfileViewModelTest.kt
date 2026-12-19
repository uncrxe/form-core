package com.formcore.feature.profile

import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.CsvImportResult
import com.formcore.core.domain.CsvWorkoutImporter
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.FormBackupCodec
import com.formcore.core.domain.FormBackupPayload
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.domain.ProfileRepository
import com.formcore.core.domain.ProfileWorkspaceSnapshot
import com.formcore.core.domain.StorageHealthSummary
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.SportType
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileMainDispatcherRule(
    val testDispatcher: TestDispatcher = StandardTestDispatcher(),
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    @get:Rule
    val mainDispatcherRule = ProfileMainDispatcherRule()

    private class FakeProfileRepository(
        initial: ProfileWorkspaceSnapshot = ProfileWorkspaceSnapshot(),
    ) : ProfileRepository {
        val flow = MutableStateFlow(initial)
        var resetAllCalled = false
        var failNextAvatarUpload = false

        override fun observeProfileWorkspace(): Flow<ProfileWorkspaceSnapshot> = flow

        override suspend fun updateProfile(profile: UserProfile, syncToParameters: Boolean): Result<Unit> {
            val preservedAvatar = flow.value.userProfile.avatarPath ?: profile.avatarPath
            val merged = profile.copy(avatarPath = preservedAvatar)
            flow.value = flow.value.copy(
                userProfile = merged,
                userParameters = if (syncToParameters) {
                    flow.value.userParameters.copy(
                        goal = merged.fitnessGoal,
                        level = merged.experienceLevel,
                    )
                } else {
                    flow.value.userParameters
                },
            )
            return Result.success(Unit)
        }

        override suspend fun updateProfileAvatarFromUri(sourceUri: String): Result<String> {
            if (failNextAvatarUpload) {
                failNextAvatarUpload = false
                return Result.failure(IllegalStateException("Ошибка чтения фото"))
            }
            val savedPath = "/data/user/0/com.formcore.app/files/avatars/avatar_${sourceUri.hashCode()}.jpg"
            flow.value = flow.value.copy(
                userProfile = flow.value.userProfile.copy(avatarPath = savedPath),
            )
            return Result.success(savedPath)
        }

        override suspend fun removeProfileAvatar(): Result<Unit> {
            flow.value = flow.value.copy(
                userProfile = flow.value.userProfile.copy(avatarPath = null),
            )
            return Result.success(Unit)
        }

        override suspend fun saveUserParameters(params: UserFitnessParameters): Result<Unit> {
            flow.value = flow.value.copy(userParameters = params)
            return Result.success(Unit)
        }

        override suspend fun saveEquipmentList(items: List<EquipmentItem>): Result<Unit> {
            flow.value = flow.value.copy(equipmentList = items)
            return Result.success(Unit)
        }

        override suspend fun applyEquipmentPreset(preset: EquipmentPreset): Result<List<EquipmentItem>> {
            val updated = ProfileEngine.applyEquipmentPreset(flow.value.equipmentList, preset)
            flow.value = flow.value.copy(equipmentList = updated)
            return Result.success(updated)
        }

        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<Unit> {
            flow.value = flow.value.copy(settings = transform(flow.value.settings))
            return Result.success(Unit)
        }

        override suspend fun saveBodyMeasurement(measurement: BodyMeasurement): Result<BodyMeasurement> {
            if (measurement.weightKg == null && measurement.waistCm == null) {
                return Result.failure(IllegalArgumentException("Пустой замер"))
            }
            val saved = measurement.copy(id = "bm_1")
            flow.value = flow.value.copy(bodyMeasurements = listOf(saved) + flow.value.bodyMeasurements)
            return Result.success(saved)
        }

        override suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin> {
            val saved = checkin.copy(id = "wb_1")
            flow.value = flow.value.copy(wellbeingCheckins = listOf(saved) + flow.value.wellbeingCheckins)
            return Result.success(saved)
        }

        override suspend fun exportBackupJson(): Result<String> = runCatching {
            val cur = flow.value
            FormBackupCodec.encode(
                payload = FormBackupPayload(
                    userProfile = cur.userProfile,
                    userParameters = cur.userParameters,
                    equipmentList = cur.equipmentList,
                    workoutPrograms = cur.programs,
                    workoutSessions = cur.workoutSessions,
                    sportSessions = cur.sportSessions,
                    weeklySchedule = cur.weeklySchedule,
                    customActivityDays = cur.rawActivityMap,
                    wellbeingCheckins = cur.wellbeingCheckins,
                    bodyMeasurements = cur.bodyMeasurements,
                    customExercises = cur.customExercises,
                    appSettings = cur.settings,
                ),
                dbSchemaVersion = 4,
            )
        }

        override suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary> =
            FormBackupCodec.decodeAndValidate(rawJson, maxSupportedDbSchemaVersion = 4).map { it.summary }

        override suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary> = runCatching {
            val decoded = FormBackupCodec.decodeAndValidate(rawJson, maxSupportedDbSchemaVersion = 4).getOrThrow()
            val payload = decoded.envelope.payload
            flow.value = ProfileWorkspaceSnapshot(
                userProfile = payload.userProfile ?: UserProfile(),
                userParameters = payload.userParameters ?: UserFitnessParameters(),
                equipmentList = payload.equipmentList,
                settings = payload.appSettings,
                workoutSessions = payload.workoutSessions,
                sportSessions = payload.sportSessions,
                programs = payload.workoutPrograms,
                weeklySchedule = payload.weeklySchedule,
                rawActivityMap = payload.customActivityDays,
                wellbeingCheckins = payload.wellbeingCheckins,
                bodyMeasurements = payload.bodyMeasurements,
                customExercises = payload.customExercises,
                storageHealth = StorageHealthSummary(
                    workoutSessionsCount = payload.workoutSessions.size,
                    programsCount = payload.workoutPrograms.size,
                    sportSessionsCount = payload.sportSessions.size,
                    bodyMeasurementsCount = payload.bodyMeasurements.size,
                ),
            )
            decoded.summary
        }

        override suspend fun importWorkoutsFromCsv(rawCsv: String): Result<CsvImportResult> = runCatching {
            val cur = flow.value
            val plan = CsvWorkoutImporter.buildImportPlan(
                rawCsv = rawCsv,
                existingSessions = cur.workoutSessions,
                existingCustomExercises = cur.customExercises,
            ).getOrThrow()
            flow.value = cur.copy(
                workoutSessions = cur.workoutSessions + plan.sessionsToInsert,
                customExercises = cur.customExercises + plan.customExercisesToCreate,
            )
            CsvImportResult(
                format = plan.format,
                addedWorkouts = plan.sessionsToInsert.size,
                addedSets = plan.addedSets,
                createdExercises = plan.customExercisesToCreate.size,
                skippedRows = plan.skippedRows,
                skippedDuplicates = plan.skippedDuplicates,
            )
        }

        override suspend fun resetAllData(): Result<Unit> {
            resetAllCalled = true
            flow.value = ProfileWorkspaceSnapshot()
            return Result.success(Unit)
        }
    }

    private fun sampleSnapshot(): ProfileWorkspaceSnapshot {
        val benchSession = WorkoutSession(
            id = "w_bench",
            name = "Грудь и спина",
            date = "2026-11-24",
            startTime = "18:00",
            durationMinutes = 45,
            status = WorkoutSessionStatus.COMPLETED,
            exercises = listOf(
                WorkoutExercise(
                    id = "ex_bench",
                    exerciseId = "bench_press",
                    name = "Жим штанги лежа",
                    targetMuscle = MuscleGroup.CHEST_MID,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = 90.0, reps = 8, completed = true),
                    ),
                ),
                WorkoutExercise(
                    id = "ex_pu",
                    exerciseId = "pullups",
                    name = "Подтягивания",
                    targetMuscle = MuscleGroup.LATS,
                    isBodyweight = true,
                    sets = listOf(
                        ExerciseSet(setNumber = 1, weightKg = null, reps = 14, completed = true),
                    ),
                ),
            ),
        )
        return ProfileWorkspaceSnapshot(
            userProfile = UserProfile(name = "Алексей", age = 29, heightCm = 178, weightKg = 76.0),
            equipmentList = DEFAULT_EQUIPMENT_LIST,
            workoutSessions = listOf(benchSession),
            storageHealth = StorageHealthSummary(workoutSessionsCount = 1),
        )
    }

    @Test
    fun `switching lift updates progression and detailed progress defaults pullups to REPS`() = runTest {
        val vm = ProfileViewModel(
            ProfileUseCases(FakeProfileRepository(sampleSnapshot())),
            mainDispatcherRule.testDispatcher,
        ).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        assertEquals(ProfileLiftKey.BENCH, vm.uiState.value.selectedLift)
        assertEquals(90.0, vm.uiState.value.liftProgression.bestWeightKg!!, 0.01)
        assertFalse(vm.uiState.value.liftProgression.useRepsChart)

        vm.onSelectLift(ProfileLiftKey.PULLUPS)
        vm.onOpenDetailedProgress()
        runCurrent()

        assertEquals(ProfileLiftKey.PULLUPS, vm.uiState.value.selectedLift)
        assertTrue(vm.uiState.value.isDetailedProgressOpen)
        assertTrue(vm.uiState.value.liftProgression.useRepsChart)
        assertEquals(ExerciseProgressMetric.REPS, vm.uiState.value.detailedProgressMetric)
        assertEquals(14, vm.uiState.value.liftProgression.bestReps)

        job.cancel()
    }

    @Test
    fun `saving profile, parameters, equipment, measurements and settings updates state and emits notice`() = runTest {
        val repo = FakeProfileRepository(sampleSnapshot())
        val vm = ProfileViewModel(ProfileUseCases(repo), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onOpenEditProfile()
        vm.onSaveProfile(vm.uiState.value.userProfile.copy(name = "Дмитрий", fitnessGoal = "Сила", experienceLevel = "Продвинутый"))
        runCurrent()
        assertFalse(vm.uiState.value.isEditProfileSheetOpen)
        assertEquals("Дмитрий", vm.uiState.value.userProfile.name)
        assertEquals(ProfileNoticeType.SUCCESS, vm.uiState.value.statusNotice?.type)

        vm.onOpenMeasurementsSheet()
        vm.onSaveBodyMeasurement(BodyMeasurement(id = "", date = "2026-11-25", weightKg = 77.5, createdAt = 100L))
        runCurrent()
        assertFalse(vm.uiState.value.isMeasurementsSheetOpen)
        assertEquals(77.5, vm.uiState.value.userProfile.weightKg, 0.01)

        vm.onOpenSettings()
        vm.onUpdateSettings {
            it.copy(
                theme = ThemeMode.LIGHT,
                accentColor = AccentColorMode.AMBER,
                weightUnit = WeightUnit.LBS,
            )
        }
        runCurrent()
        assertEquals(ThemeMode.LIGHT, vm.uiState.value.settings.theme)
        assertEquals(AccentColorMode.AMBER, vm.uiState.value.settings.accentColor)
        assertEquals(WeightUnit.LBS, vm.uiState.value.settings.weightUnit)

        vm.onApplyEquipmentPreset(EquipmentPreset.BODYWEIGHT_ONLY)
        runCurrent()
        assertEquals(1, vm.uiState.value.activeEquipmentCount)
        assertEquals(EquipmentPreset.BODYWEIGHT_ONLY, vm.uiState.value.activeEquipmentPreset)
        assertEquals(EquipmentCategory.BODYWEIGHT, vm.uiState.value.equipmentList.first { it.selected }.id)

        job.cancel()
    }

    @Test
    fun `request and confirm reset clears workspace and closes sheets`() = runTest {
        val repo = FakeProfileRepository(sampleSnapshot())
        val vm = ProfileViewModel(ProfileUseCases(repo), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onOpenSettings()
        vm.onRequestResetAllData()
        runCurrent()
        assertTrue(vm.uiState.value.isSettingsSheetOpen)
        assertTrue(vm.uiState.value.isResetConfirmOpen)

        vm.onConfirmResetAllData()
        runCurrent()
        assertTrue(repo.resetAllCalled)
        assertFalse(vm.uiState.value.isResetConfirmOpen)
        assertFalse(vm.uiState.value.isSettingsSheetOpen)
        assertEquals("", vm.uiState.value.userProfile.name)
        assertNotNull(vm.uiState.value.statusNotice)
        vm.onDismissNotice()
        runCurrent()
        assertNull(vm.uiState.value.statusNotice)

        job.cancel()
    }

    @Test
    fun `notification toggles and custom reminderTime update settings cleanly`() = runTest {
        val repo = FakeProfileRepository(sampleSnapshot())
        val vm = ProfileViewModel(ProfileUseCases(repo), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onUpdateSettings {
            it.copy(
                notificationsEnabled = true,
                workoutReminders = false,
                scheduledActivityReminders = true,
                reminderTime = "07:45",
            )
        }
        runCurrent()

        val s = vm.uiState.value.settings
        assertTrue(s.notificationsEnabled)
        assertFalse(s.workoutReminders)
        assertTrue(s.scheduledActivityReminders)
        assertEquals("07:45", s.reminderTime)

        job.cancel()
    }

    @Test
    fun `backup export, inspection preview, and import confirm restore state and handle invalid files`() = runTest {
        val sourceRepo = FakeProfileRepository(sampleSnapshot())
        val exported = sourceRepo.exportBackupJson().getOrThrow()

        val emptyRepo = FakeProfileRepository(ProfileWorkspaceSnapshot())
        val vm = ProfileViewModel(ProfileUseCases(emptyRepo), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onBackupFileSelected("corrupted json")
        runCurrent()
        assertNull(vm.uiState.value.pendingBackupImport)
        assertEquals(ProfileNoticeType.ERROR, vm.uiState.value.statusNotice?.type)

        vm.onBackupFileSelected(exported)
        runCurrent()
        assertNotNull(vm.uiState.value.pendingBackupImport)
        assertEquals(1, vm.uiState.value.pendingBackupImport?.summary?.workoutSessionsCount)

        vm.onConfirmBackupImport()
        runCurrent()
        assertNull(vm.uiState.value.pendingBackupImport)
        assertEquals("Алексей", vm.uiState.value.userProfile.name)
        assertEquals(ProfileNoticeType.SUCCESS, vm.uiState.value.statusNotice?.type)

        job.cancel()
    }

    @Test
    fun `progressionCalculatorSeed exposes empty exercises without history and seeds real lift with history`() = runTest {
        val emptyVm = ProfileViewModel(
            ProfileUseCases(FakeProfileRepository(ProfileWorkspaceSnapshot())),
            mainDispatcherRule.testDispatcher,
        ).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job1 = backgroundScope.launch { emptyVm.uiState.collect {} }
        runCurrent()

        assertFalse(emptyVm.uiState.value.progressionCalculatorSeed.hasWorkoutHistory)
        assertTrue(emptyVm.uiState.value.progressionCalculatorSeed.exercises.isEmpty())
        job1.cancel()

        val populatedVm = ProfileViewModel(
            ProfileUseCases(FakeProfileRepository(sampleSnapshot())),
            mainDispatcherRule.testDispatcher,
        ).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job2 = backgroundScope.launch { populatedVm.uiState.collect {} }
        runCurrent()

        val seed = populatedVm.uiState.value.progressionCalculatorSeed
        assertTrue(seed.hasWorkoutHistory)
        assertEquals(1, seed.exercises.size)
        assertEquals("Жим штанги лежа", seed.exercises.first().name)
        assertEquals(90.0, seed.exercises.first().workingWeightKg, 0.01)
        assertEquals(8, seed.exercises.first().reps)
        job2.cancel()
    }

    @Test
    fun `saving training parameters and confirming reopen onboarding update state and call OnboardingRepository`() = runTest {
        var reopenCalls = 0
        val fakeOnboardingRepo = object : OnboardingRepository {
            override val launchState: Flow<OnboardingLaunchState> =
                MutableStateFlow(OnboardingLaunchState.Completed)
            override suspend fun saveDraft(draft: OnboardingDraft): Result<Unit> = Result.success(Unit)
            override suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit> = Result.success(Unit)
            override suspend fun reopenOnboarding(): Result<Unit> {
                reopenCalls++
                return Result.success(Unit)
            }
        }
        val repo = FakeProfileRepository(sampleSnapshot())
        val vm = ProfileViewModel(
            ProfileUseCases(repo, fakeOnboardingRepo),
            mainDispatcherRule.testDispatcher,
        ).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onOpenTrainingParameters()
        runCurrent()
        assertTrue(vm.uiState.value.isTrainingParametersSheetOpen)

        vm.onSaveTrainingParameters(
            UserFitnessParameters(
                goal = "athletic_performance",
                level = "intermediate",
                location = "mixed",
                daysPerWeek = 5,
                priorSports = listOf(SportType.RUNNING, SportType.SWIMMING),
            ),
        )
        runCurrent()
        assertFalse(vm.uiState.value.isTrainingParametersSheetOpen)
        assertEquals("athletic_performance", vm.uiState.value.userParameters.goal)
        assertEquals("mixed", vm.uiState.value.userParameters.location)
        assertEquals(5, vm.uiState.value.userParameters.daysPerWeek)
        assertEquals(listOf(SportType.RUNNING, SportType.SWIMMING), vm.uiState.value.userParameters.priorSports)

        vm.onOpenSettings()
        vm.onRequestReopenOnboarding()
        runCurrent()
        assertTrue(vm.uiState.value.isReopenOnboardingConfirmOpen)

        vm.onConfirmReopenOnboarding()
        runCurrent()
        assertEquals(1, reopenCalls)
        assertFalse(vm.uiState.value.isReopenOnboardingConfirmOpen)
        assertFalse(vm.uiState.value.isSettingsSheetOpen)

        job.cancel()
    }

    @Test
    fun `avatar picker handles selection, cancellation, failure, and removal`() = runTest {
        val repo = FakeProfileRepository(sampleSnapshot())
        val vm = ProfileViewModel(ProfileUseCases(repo), mainDispatcherRule.testDispatcher).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = backgroundScope.launch { vm.uiState.collect {} }
        runCurrent()

        vm.onOpenAvatarMenu()
        runCurrent()
        assertTrue(vm.uiState.value.isAvatarMenuOpen)

        // Cancellation with null URI closes menu cleanly without error
        vm.onAvatarPicked(null)
        runCurrent()
        assertFalse(vm.uiState.value.isAvatarMenuOpen)
        assertNull(vm.uiState.value.statusNotice)
        assertNull(vm.uiState.value.userProfile.avatarPath)

        // Failure shows error notice and keeps previous state
        repo.failNextAvatarUpload = true
        vm.onAvatarPicked("content://picker/broken")
        runCurrent()
        assertEquals(ProfileNoticeType.ERROR, vm.uiState.value.statusNotice?.type)
        assertNull(vm.uiState.value.userProfile.avatarPath)
        assertFalse(vm.uiState.value.isAvatarUpdating)

        // Valid upload stores avatar path and shows success banner
        vm.onAvatarPicked("content://picker/avatar1")
        runCurrent()
        assertNotNull(vm.uiState.value.userProfile.avatarPath)
        assertEquals(ProfileNoticeType.SUCCESS, vm.uiState.value.statusNotice?.type)
        assertFalse(vm.uiState.value.isAvatarUpdating)

        // Removal clears avatar path and closes menu
        vm.onOpenAvatarMenu()
        runCurrent()
        vm.onRemoveAvatar()
        runCurrent()
        assertNull(vm.uiState.value.userProfile.avatarPath)
        assertFalse(vm.uiState.value.isAvatarMenuOpen)
        assertEquals(ProfileNoticeType.SUCCESS, vm.uiState.value.statusNotice?.type)

        job.cancel()
    }
}
