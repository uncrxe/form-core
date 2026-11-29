package com.formcore.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

private data class ProfileControls(
    val selectedLift: ProfileLiftKey = ProfileLiftKey.BENCH,
    val detailedProgressMetric: ExerciseProgressMetric? = null,
    val detailedSelectedPointIndex: Int? = null,
    val settingsSearchQuery: String = "",
    val isEditProfileSheetOpen: Boolean = false,
    val isParametersSheetOpen: Boolean = false,
    val isEquipmentSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isDetailedProgressOpen: Boolean = false,
    val isMeasurementsSheetOpen: Boolean = false,
    val isWellbeingSheetOpen: Boolean = false,
    val isResetConfirmOpen: Boolean = false,
    val statusNotice: ProfileNotice? = null,
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val useCases: ProfileUseCases,
) : ViewModel() {

    internal var nowProvider: () -> LocalDate = { LocalDate.now() }

    private val controls = MutableStateFlow(ProfileControls())

    val uiState: StateFlow<ProfileUiState> = combine(
        useCases.observeWorkspace(),
        controls,
    ) { snapshot, ctrl ->
        val today = nowProvider()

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
            lift = ctrl.selectedLift,
            workoutSessions = snapshot.workoutSessions,
            userProfile = snapshot.userProfile,
            customExercises = snapshot.customExercises,
        )

        val resolvedMetric = when (val requested = ctrl.detailedProgressMetric) {
            null -> if (liftProgression.useRepsChart) ExerciseProgressMetric.REPS else ExerciseProgressMetric.WEIGHT
            ExerciseProgressMetric.WEIGHT, ExerciseProgressMetric.ESTIMATED_1RM ->
                if (liftProgression.useRepsChart) ExerciseProgressMetric.REPS else requested
            else -> requested
        }

        val resolvedPointIndex = when {
            liftProgression.points.isEmpty() -> null
            ctrl.detailedSelectedPointIndex != null && ctrl.detailedSelectedPointIndex in liftProgression.points.indices ->
                ctrl.detailedSelectedPointIndex
            else -> liftProgression.points.lastIndex
        }

        val kpi = ProfileEngine.computeExerciseProgressKpi(
            points = liftProgression.points,
            metric = resolvedMetric,
        )

        val activeEquipCount = snapshot.equipmentList.count { it.selected || it.owned == true }
        val activePreset = ProfileEngine.inferEquipmentPreset(snapshot.equipmentList)

        ProfileUiState(
            isLoading = false,
            userProfile = snapshot.userProfile,
            userParameters = snapshot.userParameters,
            equipmentList = snapshot.equipmentList,
            activeEquipmentCount = activeEquipCount,
            activeEquipmentPreset = activePreset,
            settings = snapshot.settings,
            lifetimeStats = lifetimeStats,
            selectedLift = ctrl.selectedLift,
            liftProgression = liftProgression,
            detailedProgressMetric = resolvedMetric,
            detailedSelectedPointIndex = resolvedPointIndex,
            detailedProgressKpi = kpi,
            bodyMeasurements = snapshot.bodyMeasurements,
            wellbeingCheckins = snapshot.wellbeingCheckins,
            storageHealth = snapshot.storageHealth,
            settingsSearchQuery = ctrl.settingsSearchQuery,
            isEditProfileSheetOpen = ctrl.isEditProfileSheetOpen,
            isParametersSheetOpen = ctrl.isParametersSheetOpen,
            isEquipmentSheetOpen = ctrl.isEquipmentSheetOpen,
            isSettingsSheetOpen = ctrl.isSettingsSheetOpen,
            isDetailedProgressOpen = ctrl.isDetailedProgressOpen,
            isMeasurementsSheetOpen = ctrl.isMeasurementsSheetOpen,
            isWellbeingSheetOpen = ctrl.isWellbeingSheetOpen,
            isResetConfirmOpen = ctrl.isResetConfirmOpen,
            statusNotice = ctrl.statusNotice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProfileUiState(),
    )

    fun onSelectLift(lift: ProfileLiftKey) {
        controls.update {
            it.copy(
                selectedLift = lift,
                detailedProgressMetric = null,
                detailedSelectedPointIndex = null,
            )
        }
    }

    fun onOpenDetailedProgress() {
        controls.update {
            it.copy(
                isDetailedProgressOpen = true,
                detailedProgressMetric = null,
                detailedSelectedPointIndex = null,
            )
        }
    }

    fun onDismissDetailedProgress() {
        controls.update { it.copy(isDetailedProgressOpen = false) }
    }

    fun onSelectDetailedMetric(metric: ExerciseProgressMetric) {
        controls.update { it.copy(detailedProgressMetric = metric) }
    }

    fun onSelectDetailedPoint(index: Int) {
        controls.update { it.copy(detailedSelectedPointIndex = index) }
    }

    fun onOpenEditProfile() {
        controls.update { it.copy(isEditProfileSheetOpen = true) }
    }

    fun onDismissEditProfile() {
        controls.update { it.copy(isEditProfileSheetOpen = false) }
    }

    fun onSaveProfile(profile: UserProfile) {
        viewModelScope.launch {
            useCases.updateProfile(profile)
                .onSuccess {
                    controls.update {
                        it.copy(
                            isEditProfileSheetOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.SUCCESS,
                                message = "Профиль обновлён и синхронизирован с параметрами.",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось сохранить профиль.",
                            ),
                        )
                    }
                }
        }
    }

    fun onOpenParameters() {
        controls.update { it.copy(isParametersSheetOpen = true) }
    }

    fun onDismissParameters() {
        controls.update { it.copy(isParametersSheetOpen = false) }
    }

    fun onSaveParameters(params: UserFitnessParameters) {
        viewModelScope.launch {
            useCases.saveParameters(params)
                .onSuccess {
                    controls.update {
                        it.copy(
                            isParametersSheetOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.SUCCESS,
                                message = "Параметры тренировок сохранены.",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось сохранить параметры.",
                            ),
                        )
                    }
                }
        }
    }

    fun onOpenEquipment() {
        controls.update { it.copy(isEquipmentSheetOpen = true) }
    }

    fun onDismissEquipment() {
        controls.update { it.copy(isEquipmentSheetOpen = false) }
    }

    fun onSaveEquipment(items: List<EquipmentItem>) {
        viewModelScope.launch {
            useCases.saveEquipment(items)
                .onSuccess {
                    controls.update {
                        it.copy(
                            isEquipmentSheetOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.SUCCESS,
                                message = "Инвентарь сохранён.",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось сохранить инвентарь.",
                            ),
                        )
                    }
                }
        }
    }

    fun onApplyEquipmentPreset(preset: EquipmentPreset) {
        viewModelScope.launch {
            useCases.applyEquipmentPreset(preset)
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось применить пресет.",
                            ),
                        )
                    }
                }
        }
    }

    fun onOpenSettings() {
        controls.update { it.copy(isSettingsSheetOpen = true, settingsSearchQuery = "") }
    }

    fun onDismissSettings() {
        controls.update { it.copy(isSettingsSheetOpen = false, settingsSearchQuery = "") }
    }

    fun onUpdateSettingsSearch(query: String) {
        controls.update { it.copy(settingsSearchQuery = query) }
    }

    fun onUpdateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            useCases.updateSettings(transform)
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось сохранить настройку.",
                            ),
                        )
                    }
                }
        }
    }

    fun onOpenMeasurementsSheet() {
        controls.update { it.copy(isMeasurementsSheetOpen = true) }
    }

    fun onDismissMeasurementsSheet() {
        controls.update { it.copy(isMeasurementsSheetOpen = false) }
    }

    fun onSaveBodyMeasurement(measurement: BodyMeasurement) {
        viewModelScope.launch {
            useCases.saveBodyMeasurement(measurement)
                .onSuccess { saved ->
                    val currentProfile = uiState.value.userProfile
                    if (saved.weightKg != null && saved.weightKg!! > 0.0) {
                        useCases.updateProfile(currentProfile.copy(weightKg = saved.weightKg!!))
                    }
                    controls.update {
                        it.copy(
                            isMeasurementsSheetOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.SUCCESS,
                                message = "Замер тела сохранён.",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Проверьте корректность замера.",
                            ),
                        )
                    }
                }
        }
    }

    fun onOpenWellbeingSheet() {
        controls.update { it.copy(isWellbeingSheetOpen = true) }
    }

    fun onDismissWellbeingSheet() {
        controls.update { it.copy(isWellbeingSheetOpen = false) }
    }

    fun onSaveWellbeingCheckin(checkin: WellbeingCheckin) {
        viewModelScope.launch {
            useCases.saveWellbeingCheckin(checkin)
                .onSuccess {
                    controls.update {
                        it.copy(
                            isWellbeingSheetOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.SUCCESS,
                                message = "Чек-ин самочувствия сохранён.",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось сохранить чек-ин.",
                            ),
                        )
                    }
                }
        }
    }

    fun onRequestResetAllData() {
        controls.update { it.copy(isResetConfirmOpen = true) }
    }

    fun onDismissResetAllData() {
        controls.update { it.copy(isResetConfirmOpen = false) }
    }

    fun onConfirmResetAllData() {
        viewModelScope.launch {
            useCases.resetAllData()
                .onSuccess {
                    controls.update {
                        it.copy(
                            isResetConfirmOpen = false,
                            isSettingsSheetOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.SUCCESS,
                                message = "Все локальные данные успешно очищены.",
                            ),
                        )
                    }
                }
                .onFailure { err ->
                    controls.update {
                        it.copy(
                            isResetConfirmOpen = false,
                            statusNotice = ProfileNotice(
                                type = ProfileNoticeType.ERROR,
                                message = err.message ?: "Не удалось выполнить сброс данных.",
                            ),
                        )
                    }
                }
        }
    }

    fun onDismissNotice() {
        controls.update { it.copy(statusNotice = null) }
    }
}
