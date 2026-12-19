package com.formcore.feature.profile

import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.CsvImportResult
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressKpiStats
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.OnboardingRepository
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLifetimeStats
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.domain.ProfileRepository
import com.formcore.core.domain.ProfileWorkspaceSnapshot
import com.formcore.core.domain.ProgressionCalculatorEngine
import com.formcore.core.domain.ProgressionCalculatorSeed
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.OnboardingDraft
import com.formcore.core.model.OnboardingLaunchState
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

internal data class ProfileChartSelection(
    val selectedLift: ProfileLiftKey = ProfileLiftKey.BENCH,
    val detailedProgressMetric: ExerciseProgressMetric? = null,
    val detailedSelectedPointIndex: Int? = null,
)

internal data class ProfileOverlayControls(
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
)

internal data class ProfileDomainComputed(
    val snapshot: ProfileWorkspaceSnapshot,
    val selectedLift: ProfileLiftKey,
    val lifetimeStats: ProfileLifetimeStats,
    val liftProgression: ProfileLiftProgressionSummary,
    val resolvedMetric: ExerciseProgressMetric,
    val resolvedPointIndex: Int?,
    val kpi: ExerciseProgressKpiStats?,
    val activeEquipCount: Int,
    val activePreset: EquipmentPreset,
    val calculatorSeed: ProgressionCalculatorSeed,
)

private object NoOpOnboardingRepository : OnboardingRepository {
    override val launchState: Flow<OnboardingLaunchState> = kotlinx.coroutines.flow.flowOf(OnboardingLaunchState.Completed)
    override suspend fun saveDraft(draft: OnboardingDraft): Result<Unit> = Result.success(Unit)
    override suspend fun completeOnboarding(draft: OnboardingDraft): Result<Unit> = Result.success(Unit)
    override suspend fun reopenOnboarding(): Result<Unit> = Result.success(Unit)
}

class ProfileUseCases @Inject constructor(
    private val repository: ProfileRepository,
    private val onboardingRepository: OnboardingRepository,
) {
    internal constructor(repository: ProfileRepository) : this(
        repository = repository,
        onboardingRepository = NoOpOnboardingRepository,
    )

    fun observeWorkspace(): Flow<ProfileWorkspaceSnapshot> = repository.observeProfileWorkspace()

    internal fun computeDomainState(
        snapshot: ProfileWorkspaceSnapshot,
        chart: ProfileChartSelection,
        today: LocalDate,
    ): ProfileDomainComputed {
        val lifetimeStats = ProfileEngine.computeLifetimeStats(
            workoutSessions = snapshot.workoutSessions,
            sportSessions = snapshot.sportSessions,
            weeklySchedule = snapshot.weeklySchedule,
            rawActivityMap = snapshot.rawActivityMap,
            userProfile = snapshot.userProfile,
            customExercises = snapshot.customExercises,
            today = today,
        )

        val liftProgression = ProfileEngine.computeLiftProgression(
            lift = chart.selectedLift,
            workoutSessions = snapshot.workoutSessions,
            userProfile = snapshot.userProfile,
            customExercises = snapshot.customExercises,
        )

        val resolvedMetric = when (val requested = chart.detailedProgressMetric) {
            null -> if (liftProgression.useRepsChart) ExerciseProgressMetric.REPS else ExerciseProgressMetric.WEIGHT
            ExerciseProgressMetric.WEIGHT, ExerciseProgressMetric.ESTIMATED_1RM ->
                if (liftProgression.useRepsChart) ExerciseProgressMetric.REPS else requested
            else -> requested
        }

        val resolvedPointIndex = when {
            liftProgression.points.isEmpty() -> null
            chart.detailedSelectedPointIndex != null && chart.detailedSelectedPointIndex in liftProgression.points.indices ->
                chart.detailedSelectedPointIndex
            else -> liftProgression.points.lastIndex
        }

        val kpi = ProfileEngine.computeExerciseProgressKpi(
            points = liftProgression.points,
            metric = resolvedMetric,
        )

        val activeEquipCount = snapshot.equipmentList.count { it.selected || it.owned == true }
        val activePreset = ProfileEngine.inferEquipmentPreset(snapshot.equipmentList)
        val calculatorSeed = ProgressionCalculatorEngine.buildSeedFromHistory(
            workoutSessions = snapshot.workoutSessions,
            userProfile = snapshot.userProfile,
            userParameters = snapshot.userParameters,
            settings = snapshot.settings,
            customExercises = snapshot.customExercises,
        )

        return ProfileDomainComputed(
            snapshot = snapshot,
            selectedLift = chart.selectedLift,
            lifetimeStats = lifetimeStats,
            liftProgression = liftProgression,
            resolvedMetric = resolvedMetric,
            resolvedPointIndex = resolvedPointIndex,
            kpi = kpi,
            activeEquipCount = activeEquipCount,
            activePreset = activePreset,
            calculatorSeed = calculatorSeed,
        )
    }

    internal fun assembleUiState(
        domain: ProfileDomainComputed,
        ctrl: ProfileOverlayControls,
    ): ProfileUiState {
        val snapshot = domain.snapshot
        return ProfileUiState(
            isLoading = false,
            userProfile = snapshot.userProfile,
            userParameters = snapshot.userParameters,
            equipmentList = snapshot.equipmentList,
            activeEquipmentCount = domain.activeEquipCount,
            activeEquipmentPreset = domain.activePreset,
            settings = snapshot.settings,
            lifetimeStats = domain.lifetimeStats,
            selectedLift = domain.selectedLift,
            liftProgression = domain.liftProgression,
            detailedProgressMetric = domain.resolvedMetric,
            detailedSelectedPointIndex = domain.resolvedPointIndex,
            detailedProgressKpi = domain.kpi,
            bodyMeasurements = snapshot.bodyMeasurements,
            wellbeingCheckins = snapshot.wellbeingCheckins,
            customExercises = snapshot.customExercises,
            storageHealth = snapshot.storageHealth,
            settingsSearchQuery = ctrl.settingsSearchQuery,
            isEditProfileSheetOpen = ctrl.isEditProfileSheetOpen,
            isTrainingParametersSheetOpen = ctrl.isTrainingParametersSheetOpen,
            isEquipmentSheetOpen = ctrl.isEquipmentSheetOpen,
            isSettingsSheetOpen = ctrl.isSettingsSheetOpen,
            isDetailedProgressOpen = ctrl.isDetailedProgressOpen,
            isMeasurementsSheetOpen = ctrl.isMeasurementsSheetOpen,
            isWellbeingSheetOpen = ctrl.isWellbeingSheetOpen,
            isResetConfirmOpen = ctrl.isResetConfirmOpen,
            isReopenOnboardingConfirmOpen = ctrl.isReopenOnboardingConfirmOpen,
            isAvatarMenuOpen = ctrl.isAvatarMenuOpen,
            isAvatarUpdating = ctrl.isAvatarUpdating,
            isBackupBusy = ctrl.isBackupBusy,
            pendingBackupImport = ctrl.pendingBackupImport,
            csvImportSummary = ctrl.csvImportSummary,
            statusNotice = ctrl.statusNotice,
            progressionCalculatorSeed = domain.calculatorSeed,
        )
    }

    suspend fun updateProfile(profile: UserProfile): Result<Unit> =
        repository.updateProfile(profile, syncToParameters = true)

    suspend fun updateAvatarFromUri(sourceUri: String): Result<String> =
        repository.updateProfileAvatarFromUri(sourceUri)

    suspend fun removeAvatar(): Result<Unit> =
        repository.removeProfileAvatar()

    suspend fun saveParameters(params: UserFitnessParameters): Result<Unit> =
        repository.saveUserParameters(params)

    suspend fun saveEquipment(items: List<EquipmentItem>): Result<Unit> =
        repository.saveEquipmentList(items)

    suspend fun applyEquipmentPreset(preset: EquipmentPreset): Result<List<EquipmentItem>> =
        repository.applyEquipmentPreset(preset)

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<Unit> =
        repository.updateSettings(transform)

    suspend fun saveBodyMeasurement(measurement: BodyMeasurement): Result<BodyMeasurement> =
        repository.saveBodyMeasurement(measurement)

    suspend fun saveBodyMeasurementAndSyncProfile(
        measurement: BodyMeasurement,
        currentProfile: UserProfile,
    ): Result<BodyMeasurement> = repository.saveBodyMeasurement(measurement).onSuccess { saved ->
        val weight = saved.weightKg
        if (weight != null && weight > 0.0) {
            repository.updateProfile(currentProfile.copy(weightKg = weight), syncToParameters = true)
        }
    }

    suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin> =
        repository.saveWellbeingCheckin(checkin)

    suspend fun exportBackupJson(): Result<String> = repository.exportBackupJson()

    suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary> =
        repository.inspectBackupJson(rawJson)

    suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary> =
        repository.importBackupJson(rawJson)

    suspend fun importWorkoutsFromCsv(rawCsv: String): Result<CsvImportResult> =
        repository.importWorkoutsFromCsv(rawCsv)

    suspend fun resetAllData(): Result<Unit> = repository.resetAllData()

    suspend fun reopenOnboarding(): Result<Unit> = onboardingRepository.reopenOnboarding()
}
