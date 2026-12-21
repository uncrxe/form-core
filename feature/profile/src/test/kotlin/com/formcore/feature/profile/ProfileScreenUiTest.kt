package com.formcore.feature.profile

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.viewModelScope
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.CsvImportResult
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileRepository
import com.formcore.core.domain.ProfileWorkspaceSnapshot
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ProfileScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var activeVm: ProfileViewModel? = null

    @After
    fun tearDown() {
        activeVm?.viewModelScope?.cancel()
        activeVm = null
    }

    private class FakeUiProfileRepository(
        initial: ProfileWorkspaceSnapshot = ProfileWorkspaceSnapshot(
            userProfile = UserProfile(
                name = "Иван",
                age = 27,
                heightCm = 180,
                weightKg = 80.0,
                fitnessGoal = "hypertrophy",
                experienceLevel = "intermediate",
            ),
        ),
    ) : ProfileRepository {
        val flow = MutableStateFlow(initial)

        override fun observeProfileWorkspace(): Flow<ProfileWorkspaceSnapshot> = flow
        override suspend fun updateProfile(profile: UserProfile, syncToParameters: Boolean): Result<Unit> {
            flow.value = flow.value.copy(
                userProfile = profile.copy(avatarPath = flow.value.userProfile.avatarPath),
            )
            return Result.success(Unit)
        }

        override suspend fun updateProfileAvatarFromUri(sourceUri: String): Result<String> {
            val path = "/tmp/fake_avatar.jpg"
            flow.value = flow.value.copy(userProfile = flow.value.userProfile.copy(avatarPath = path))
            return Result.success(path)
        }

        override suspend fun removeProfileAvatar(): Result<Unit> {
            flow.value = flow.value.copy(userProfile = flow.value.userProfile.copy(avatarPath = null))
            return Result.success(Unit)
        }

        override suspend fun saveUserParameters(params: UserFitnessParameters): Result<Unit> = Result.success(Unit)
        override suspend fun saveEquipmentList(items: List<EquipmentItem>): Result<Unit> = Result.success(Unit)
        override suspend fun applyEquipmentPreset(preset: EquipmentPreset): Result<List<EquipmentItem>> =
            Result.success(ProfileEngine.applyEquipmentPreset(flow.value.equipmentList, preset))
        override suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<Unit> = Result.success(Unit)
        override suspend fun saveBodyMeasurement(measurement: BodyMeasurement): Result<BodyMeasurement> =
            Result.success(measurement)
        override suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin> =
            Result.success(checkin)
        override suspend fun exportBackupJson(): Result<String> = Result.success("{}")
        override suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary> =
            Result.failure(UnsupportedOperationException())
        override suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary> =
            Result.failure(UnsupportedOperationException())
        override suspend fun importWorkoutsFromCsv(rawCsv: String): Result<CsvImportResult> =
            Result.failure(UnsupportedOperationException())
        override suspend fun resetAllData(): Result<Unit> = Result.success(Unit)
    }

    private fun createVm(repo: FakeUiProfileRepository): ProfileViewModel =
        ProfileViewModel(
            useCases = ProfileUseCases(repo),
            computeDispatcher = Dispatchers.Unconfined,
        ).apply {
            nowProvider = { LocalDate.of(2026, 11, 25) }
            activeVm = this
        }

    @Test
    fun topBarShowsSettingsIconWithoutEditButton_andDuplicateSettingsCardIsRemoved() {
        val repo = FakeUiProfileRepository()
        val vm = createVm(repo)

        composeRule.setContent {
            FormTheme {
                ProfileScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithText("Изменить").assertDoesNotExist()
        composeRule.onNodeWithText("Настройки приложения").assertDoesNotExist()
        composeRule.onNodeWithText("Оформление").assertDoesNotExist()
        composeRule.onNodeWithText("Анимации и экран").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_settings_btn").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Настройки").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_settings_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Настройки").assertIsDisplayed()
        composeRule.onNodeWithText("Оформление").assertIsDisplayed()
        composeRule.onNodeWithText("Анимации и экран").assertIsDisplayed()
    }

    @Test
    fun clickingProfileBioCardOpensEditSheet_andClickingAvatarOpensAvatarMenuIndependently() {
        val repo = FakeUiProfileRepository()
        val vm = createVm(repo)

        composeRule.setContent {
            FormTheme {
                ProfileScreen(viewModel = vm)
            }
        }

        // 1. Tapping avatar opens avatar picker dialog, NOT EditProfileSheet
        composeRule.onNodeWithTag("profile_avatar_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Фото профиля").assertIsDisplayed()
        composeRule.onNodeWithTag("avatar_choose_photo_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("avatar_delete_photo_btn").assertDoesNotExist()
        composeRule.onNodeWithText("Редактирование профиля").assertDoesNotExist()

        // Dismiss avatar menu
        composeRule.onNodeWithText("Отмена").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Фото профиля").assertDoesNotExist()

        // 2. Tapping profile header card opens EditProfileSheet
        composeRule.onNodeWithTag("profile_edit_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Редактирование профиля").assertIsDisplayed()
    }

    @Test
    fun avatarDialogShowsDeleteWhenAvatarExistsAndFallsBackGracefullyOnMissingFile() {
        val repo = FakeUiProfileRepository(
            initial = ProfileWorkspaceSnapshot(
                userProfile = UserProfile(
                    name = "Иван",
                    avatarPath = "/nonexistent/corrupt/avatar.jpg",
                ),
            ),
        )
        val vm = createVm(repo)

        composeRule.setContent {
            FormTheme {
                ProfileScreen(viewModel = vm)
            }
        }

        // Missing file falls back smoothly to standard brand logo without crashing
        composeRule.onNodeWithContentDescription("Логотип form core").assertIsDisplayed()

        // Opening avatar dialog shows Delete option and clears avatarPath
        composeRule.onNodeWithTag("profile_avatar_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("avatar_delete_photo_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("avatar_delete_photo_btn").performClick()
        composeRule.waitForIdle()

        assertNull(repo.flow.value.userProfile.avatarPath)
        composeRule.onNodeWithText("Фото профиля").assertDoesNotExist()
    }

    @Test
    fun profileBioDisplaysAgeAndWeight_showsMinorNoticeBelow18_andEditSheetValidatesRange() {
        val repo = FakeUiProfileRepository(
            initial = ProfileWorkspaceSnapshot(
                userProfile = UserProfile(
                    name = "Алексей",
                    age = 16,
                    heightCm = 175,
                    weightKg = 62.5,
                    fitnessGoal = "strength",
                    experienceLevel = "beginner",
                ),
            ),
        )
        val vm = createVm(repo)

        composeRule.setContent {
            FormTheme {
                ProfileScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithText("16").assertIsDisplayed()
        composeRule.onNodeWithText("62.5").assertIsDisplayed()
        composeRule.onNodeWithTag("profile_minor_notice").assertIsDisplayed()
        composeRule.onNodeWithText(OnboardingEngine.MINOR_NOTICE_RU).assertIsDisplayed()

        // Edit profile sheet shows same parameters and minor notice, validates range
        composeRule.onNodeWithTag("profile_edit_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_minor_notice").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("edit_profile_age_input").performScrollTo().performTextReplacement("9")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_age_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Укажите возраст от 10 до 90 лет").assertIsDisplayed()
        composeRule.onNodeWithTag("edit_profile_save_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("edit_profile_age_input").performScrollTo().performTextReplacement("12")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_age_error").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_profile_child_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText(OnboardingEngine.CHILD_AGE_NOTICE_RU).assertIsDisplayed()
        composeRule.onNodeWithTag("edit_profile_save_btn").assertIsEnabled()

        composeRule.onNodeWithTag("edit_profile_age_input").performScrollTo().performTextReplacement("95")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_age_error").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("edit_profile_save_btn").assertIsNotEnabled()

        composeRule.onNodeWithTag("edit_profile_age_input").performScrollTo().performTextReplacement("20")
        composeRule.onNodeWithTag("edit_profile_weight_input").performScrollTo().performTextReplacement("70")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_minor_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_profile_child_notice").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_profile_save_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(20, repo.flow.value.userProfile.age)
        assertEquals(70.0, repo.flow.value.userProfile.weightKg, 0.001)
        composeRule.onNodeWithTag("profile_minor_notice").assertDoesNotExist()
        composeRule.onNodeWithText("20").assertIsDisplayed()
    }

    @Test
    fun editProfileSheet_savesChildAgeWithNotice_andAllowsEmptyAgeAsUnset() {
        val repo = FakeUiProfileRepository()
        val vm = createVm(repo)

        composeRule.setContent {
            FormTheme {
                ProfileScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("profile_edit_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_age_input").performScrollTo().performTextReplacement("12")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_child_notice").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("edit_profile_save_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(12, repo.flow.value.userProfile.age)
        composeRule.onNodeWithTag("profile_child_notice").assertIsDisplayed()

        composeRule.onNodeWithTag("profile_edit_card").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_age_input").performScrollTo().performTextReplacement("")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_profile_age_error").assertDoesNotExist()
        composeRule.onNodeWithTag("edit_profile_save_btn").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(0, repo.flow.value.userProfile.age)
        composeRule.onNodeWithTag("profile_child_notice").assertDoesNotExist()
    }
}
