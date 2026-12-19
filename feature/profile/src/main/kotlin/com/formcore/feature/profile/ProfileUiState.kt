package com.formcore.feature.profile

import androidx.compose.runtime.Immutable
import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.CsvImportResult
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressKpiStats
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ProfileLifetimeStats
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.domain.ProgressionCalculatorSeed
import com.formcore.core.domain.StorageHealthSummary
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin

enum class ProfileNoticeType {
    SUCCESS,
    ERROR,
}

@Immutable
data class ProfileNotice(
    val type: ProfileNoticeType,
    val message: String,
)

@Immutable
data class PendingBackupImport(
    val rawJson: String,
    val summary: BackupInspectionSummary,
)

@Immutable
data class ProfileUiState(
    val isLoading: Boolean = true,
    val userProfile: UserProfile = UserProfile(),
    val userParameters: UserFitnessParameters = EMPTY_USER_FITNESS_PARAMETERS,
    val equipmentList: List<EquipmentItem> = emptyList(),
    val activeEquipmentCount: Int = 0,
    val activeEquipmentPreset: EquipmentPreset = EquipmentPreset.CUSTOM,
    val settings: AppSettings = AppSettings(),
    val lifetimeStats: ProfileLifetimeStats = ProfileLifetimeStats(
        totalCompletedStrength = 0,
        totalCompletedSport = 0,
        totalTonnageKg = 0,
        totalTonsFormatted = "0",
        avgDurationMinutes = 0,
        streakDays = 0,
        complianceRatePercent = 0,
    ),
    val selectedLift: ProfileLiftKey = ProfileLiftKey.BENCH,
    val liftProgression: ProfileLiftProgressionSummary = ProfileLiftProgressionSummary(
        lift = ProfileLiftKey.BENCH,
        points = emptyList(),
        useRepsChart = false,
        bestWeightKg = null,
        bestReps = 0,
        bestVolumeKg = 0,
        estimated1RMKg = null,
        hasData = false,
    ),
    val detailedProgressMetric: ExerciseProgressMetric = ExerciseProgressMetric.WEIGHT,
    val detailedSelectedPointIndex: Int? = null,
    val detailedProgressKpi: ExerciseProgressKpiStats? = null,
    val bodyMeasurements: List<BodyMeasurement> = emptyList(),
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val storageHealth: StorageHealthSummary = StorageHealthSummary(),
    val settingsSearchQuery: String = "",
    val isEditProfileSheetOpen: Boolean = false,
    val isTrainingParametersSheetOpen: Boolean = false,
    val isEquipmentSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isDetailedProgressOpen: Boolean = false,
    val isMeasurementsSheetOpen: Boolean = false,
    val isWellbeingSheetOpen: Boolean = false,
    val isResetConfirmOpen: Boolean = false,
    val isReopenOnboardingConfirmOpen: Boolean = false,
    val isAvatarMenuOpen: Boolean = false,
    val isAvatarUpdating: Boolean = false,
    val isBackupBusy: Boolean = false,
    val pendingBackupImport: PendingBackupImport? = null,
    val csvImportSummary: CsvImportResult? = null,
    val statusNotice: ProfileNotice? = null,
    val progressionCalculatorSeed: ProgressionCalculatorSeed = ProgressionCalculatorSeed(),
)
