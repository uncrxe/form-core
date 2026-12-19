package com.formcore.feature.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.viewModelScope
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.CsvImportFormat
import com.formcore.core.domain.CsvImportResult
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.FormBackupCodec
import com.formcore.core.domain.FormBackupPayload
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileRepository
import com.formcore.core.domain.ProfileWorkspaceSnapshot
import com.formcore.core.domain.StorageHealthSummary
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProfileBackupUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var activeVm: ProfileViewModel? = null

    @After
    fun tearDown() {
        activeVm?.viewModelScope?.cancel()
        activeVm = null
    }

    private class FakeBackupProfileRepo(
        initial: ProfileWorkspaceSnapshot = ProfileWorkspaceSnapshot(),
    ) : ProfileRepository {
        val flow = MutableStateFlow(initial)

        override fun observeProfileWorkspace(): Flow<ProfileWorkspaceSnapshot> = flow
        override suspend fun updateProfile(profile: UserProfile, syncToParameters: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun updateProfileAvatarFromUri(sourceUri: String): Result<String> = Result.success("")
        override suspend fun removeProfileAvatar(): Result<Unit> = Result.success(Unit)
        override suspend fun saveUserParameters(params: UserFitnessParameters): Result<Unit> = Result.success(Unit)
        override suspend fun saveEquipmentList(items: List<EquipmentItem>): Result<Unit> = Result.success(Unit)
        override suspend fun applyEquipmentPreset(preset: EquipmentPreset): Result<List<EquipmentItem>> =
            Result.success(ProfileEngine.applyEquipmentPreset(flow.value.equipmentList, preset))
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<Unit> = Result.success(Unit)
        override suspend fun saveBodyMeasurement(measurement: BodyMeasurement): Result<BodyMeasurement> =
            Result.success(measurement)
        override suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin> =
            Result.success(checkin)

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
                dbSchemaVersion = 5,
            )
        }

        override suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary> =
            FormBackupCodec.decodeAndValidate(rawJson, maxSupportedDbSchemaVersion = 5).map { it.summary }

        override suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary> = runCatching {
            val decoded = FormBackupCodec.decodeAndValidate(rawJson, maxSupportedDbSchemaVersion = 5).getOrThrow()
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
                ),
            )
            decoded.summary
        }

        override suspend fun importWorkoutsFromCsv(rawCsv: String): Result<CsvImportResult> =
            Result.success(CsvImportResult(CsvImportFormat.STRONG, 0, 0, 0, 0, 0))

        override suspend fun resetAllData(): Result<Unit> = Result.success(Unit)
    }

    @Test
    fun corruptedBackupDisplaysErrorBanner_andValidBackupRestoresProfileUi() {
        val repo = FakeBackupProfileRepo(
            ProfileWorkspaceSnapshot(
                userProfile = UserProfile(name = "Текущий Атлет", fitnessGoal = "Выносливость"),
            ),
        )
        val vm = ProfileViewModel(
            useCases = ProfileUseCases(repo),
            computeDispatcher = Dispatchers.Unconfined,
        ).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
        }
        activeVm = vm

        composeRule.setContent {
            FormTheme {
                ProfileScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithText("Текущий Атлет").assertIsDisplayed()

        // 1. Trigger corrupted JSON backup import -> displays error banner
        composeRule.runOnUiThread {
            vm.onBackupFileSelected("{broken-json")
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_notice_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Восстановить из копии?").assertDoesNotExist()

        // 2. Build a valid backup JSON payload and trigger preview + confirm restore
        val validJson = FormBackupCodec.encode(
            payload = FormBackupPayload(
                userProfile = UserProfile(name = "Атлет Из Бэкапа", fitnessGoal = "Сила"),
                workoutSessions = listOf(
                    WorkoutSession(
                        id = "s_backup",
                        name = "Силовая",
                        date = "2026-11-20",
                        startTime = "18:00",
                        durationMinutes = 50,
                        status = WorkoutSessionStatus.COMPLETED,
                        exercises = listOf(
                            WorkoutExercise(
                                id = "ex1",
                                exerciseId = "barbell_bench_press_flat",
                                name = "Жим штанги лёжа",
                                targetMuscle = MuscleGroup.CHEST,
                                sets = listOf(ExerciseSet(setNumber = 1, weightKg = 85.0, reps = 6, completed = true)),
                            ),
                        ),
                    ),
                ),
            ),
            dbSchemaVersion = 5,
            exportedAtMs = 1_732_500_000_000L,
        )

        composeRule.runOnUiThread {
            vm.onBackupFileSelected(validJson)
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Восстановить из копии?").assertIsDisplayed()
        composeRule.onNodeWithTag("backup_confirm_import_btn").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Атлет Из Бэкапа").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_notice_banner").assertIsDisplayed()
    }
}
