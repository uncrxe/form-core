package com.formcore.feature.profile

import com.formcore.core.data.ProfileRepository
import com.formcore.core.data.ProfileWorkspaceSnapshot
import com.formcore.core.data.StorageHealthSummary
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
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

        override fun observeProfileWorkspace(): Flow<ProfileWorkspaceSnapshot> = flow

        override suspend fun updateProfile(profile: UserProfile, syncToParameters: Boolean): Result<Unit> {
            flow.value = flow.value.copy(
                userProfile = profile,
                userParameters = if (syncToParameters) {
                    flow.value.userParameters.copy(
                        goal = profile.fitnessGoal,
                        level = profile.experienceLevel,
                    )
                } else {
                    flow.value.userParameters
                },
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
        val vm = ProfileViewModel(ProfileUseCases(FakeProfileRepository(sampleSnapshot()))).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = launch { vm.uiState.collect {} }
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
        val vm = ProfileViewModel(ProfileUseCases(repo)).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = launch { vm.uiState.collect {} }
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
        val vm = ProfileViewModel(ProfileUseCases(repo)).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = launch { vm.uiState.collect {} }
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
        val vm = ProfileViewModel(ProfileUseCases(repo)).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        val job = launch { vm.uiState.collect {} }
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
}
