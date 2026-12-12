package com.formcore.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.ProfileWorkspaceSnapshot
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressKpiStats
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLifetimeStats
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.domain.ProgressionCalculatorEngine
import com.formcore.core.domain.ProgressionCalculatorSeed
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Collections
import javax.inject.Inject

private data class ProfileChartSelection(
    val selectedLift: ProfileLiftKey = ProfileLiftKey.BENCH,
    val detailedProgressMetric: ExerciseProgressMetric? = null,
    val detailedSelectedPointIndex: Int? = null,
)

private data class ProfileOverlayControls(
    val settingsSearchQuery: String = "",
    val isEditProfileSheetOpen: Boolean = false,
    val isEquipmentSheetOpen: Boolean = false,
    val isSettingsSheetOpen: Boolean = false,
    val isDetailedProgressOpen: Boolean = false,
    val isMeasurementsSheetOpen: Boolean = false,
    val isWellbeingSheetOpen: Boolean = false,
    val isResetConfirmOpen: Boolean = false,
    val isBackupBusy: Boolean = false,
    val pendingBackupImport: PendingBackupImport? = null,
    val statusNotice: ProfileNotice? = null,
)

private data class ProfileDomainComputed(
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

@HiltViewModel
class ProfileViewModel internal constructor(
    private val useCases: ProfileUseCases,
    computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        useCases: ProfileUseCases,
    ) : this(
        useCases = useCases,
        computeDispatcher = Dispatchers.Default,
    )

    internal var nowProvider: () -> LocalDate = { LocalDate.now() }
    internal var epochMsProvider: () -> Long = { System.currentTimeMillis() }

    private val localDateFlow: Flow<LocalDate> = flow {
        while (true) {
            emit(nowProvider())
            val waitMs = DateUtils.millisUntilNextLocalMidnight(epochMsProvider()).coerceAtLeast(1_000L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    private val chartSelection = MutableStateFlow(ProfileChartSelection())
    private val controls = MutableStateFlow(ProfileOverlayControls())
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    private fun launchGuarded(key: String, block: suspend () -> Unit) {
        if (!inFlightKeys.add(key)) return
        viewModelScope.launch {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                inFlightKeys.remove(key)
            }
        }
    }

    private val domainComputedFlow: Flow<ProfileDomainComputed> = combine(
        useCases.observeWorkspace(),
        chartSelection,
        localDateFlow,
    ) { snapshot, chart, today ->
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

        ProfileDomainComputed(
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
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<ProfileUiState> = combine(
        domainComputedFlow,
        controls,
    ) { domain, ctrl ->
        val snapshot = domain.snapshot
        ProfileUiState(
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
            isEquipmentSheetOpen = ctrl.isEquipmentSheetOpen,
            isSettingsSheetOpen = ctrl.isSettingsSheetOpen,
            isDetailedProgressOpen = ctrl.isDetailedProgressOpen,
            isMeasurementsSheetOpen = ctrl.isMeasurementsSheetOpen,
            isWellbeingSheetOpen = ctrl.isWellbeingSheetOpen,
            isResetConfirmOpen = ctrl.isResetConfirmOpen,
            isBackupBusy = ctrl.isBackupBusy,
            pendingBackupImport = ctrl.pendingBackupImport,
            statusNotice = ctrl.statusNotice,
            progressionCalculatorSeed = domain.calculatorSeed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProfileUiState(),
    )

    fun onSelectLift(lift: ProfileLiftKey) {
        chartSelection.update {
            it.copy(
                selectedLift = lift,
                detailedProgressMetric = null,
                detailedSelectedPointIndex = null,
            )
        }
    }

    fun onOpenDetailedProgress() {
        chartSelection.update {
            it.copy(
                detailedProgressMetric = null,
                detailedSelectedPointIndex = null,
            )
        }
        controls.update { it.copy(isDetailedProgressOpen = true) }
    }

    fun onDismissDetailedProgress() {
        controls.update { it.copy(isDetailedProgressOpen = false) }
    }

    fun onSelectDetailedMetric(metric: ExerciseProgressMetric) {
        chartSelection.update { it.copy(detailedProgressMetric = metric) }
    }

    fun onSelectDetailedPoint(index: Int) {
        chartSelection.update { it.copy(detailedSelectedPointIndex = index) }
    }

    fun onOpenEditProfile() {
        controls.update { it.copy(isEditProfileSheetOpen = true) }
    }

    fun onDismissEditProfile() {
        controls.update { it.copy(isEditProfileSheetOpen = false) }
    }

    fun onSaveProfile(profile: UserProfile) {
        launchGuarded("save_profile") {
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

    fun onOpenEquipment() {
        controls.update { it.copy(isEquipmentSheetOpen = true) }
    }

    fun onDismissEquipment() {
        controls.update { it.copy(isEquipmentSheetOpen = false) }
    }

    fun onSaveEquipment(items: List<EquipmentItem>) {
        launchGuarded("save_equipment") {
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
        launchGuarded("apply_preset") {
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
        launchGuarded("save_measurement") {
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
        launchGuarded("save_wellbeing") {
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

    fun suggestedBackupFileName(): String = "form_core_backup_${nowProvider()}.json"

    fun exportBackupJson(writeJson: suspend (String) -> Result<Unit>) {
        launchGuarded("backup_io") {
            controls.update { it.copy(isBackupBusy = true) }
            try {
                useCases.exportBackupJson()
                    .mapCatching { rawJson ->
                        writeJson(rawJson).getOrThrow()
                    }
                    .onSuccess {
                        controls.update {
                            it.copy(
                                isSettingsSheetOpen = false,
                                statusNotice = ProfileNotice(
                                    type = ProfileNoticeType.SUCCESS,
                                    message = "Резервная копия JSON (SHA-256) успешно сохранена.",
                                ),
                            )
                        }
                    }
                    .onFailure { err ->
                        controls.update {
                            it.copy(
                                statusNotice = ProfileNotice(
                                    type = ProfileNoticeType.ERROR,
                                    message = err.message ?: "Не удалось сохранить резервную копию.",
                                ),
                            )
                        }
                    }
            } finally {
                controls.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun onBackupFileSelected(rawJson: String) {
        launchGuarded("backup_io") {
            controls.update { it.copy(isBackupBusy = true) }
            try {
                useCases.inspectBackupJson(rawJson)
                    .onSuccess { summary ->
                        controls.update {
                            it.copy(
                                pendingBackupImport = PendingBackupImport(
                                    rawJson = rawJson,
                                    summary = summary,
                                ),
                            )
                        }
                    }
                    .onFailure { err ->
                        controls.update {
                            it.copy(
                                pendingBackupImport = null,
                                isSettingsSheetOpen = false,
                                statusNotice = ProfileNotice(
                                    type = ProfileNoticeType.ERROR,
                                    message = err.message ?: "Файл резервной копии не прошёл проверку.",
                                ),
                            )
                        }
                    }
            } finally {
                controls.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun onBackupIoError(message: String) {
        controls.update {
            it.copy(
                isBackupBusy = false,
                isSettingsSheetOpen = false,
                statusNotice = ProfileNotice(
                    type = ProfileNoticeType.ERROR,
                    message = message,
                ),
            )
        }
    }

    fun onDismissPendingBackupImport() {
        controls.update { it.copy(pendingBackupImport = null) }
    }

    fun onConfirmBackupImport() {
        val pending = controls.value.pendingBackupImport ?: return
        launchGuarded("backup_io") {
            controls.update { it.copy(isBackupBusy = true) }
            try {
                useCases.importBackupJson(pending.rawJson)
                    .onSuccess { summary ->
                        controls.update {
                            it.copy(
                                pendingBackupImport = null,
                                isSettingsSheetOpen = false,
                                statusNotice = ProfileNotice(
                                    type = ProfileNoticeType.SUCCESS,
                                    message = "Восстановлено: ${summary.workoutSessionsCount} трен., ${summary.programsCount} прогр., ${summary.sportSessionsCount} спорт.",
                                ),
                            )
                        }
                    }
                    .onFailure { err ->
                        controls.update {
                            it.copy(
                                pendingBackupImport = null,
                                isSettingsSheetOpen = false,
                                statusNotice = ProfileNotice(
                                    type = ProfileNoticeType.ERROR,
                                    message = err.message ?: "Не удалось восстановить резервную копию.",
                                ),
                            )
                        }
                    }
            } finally {
                controls.update { it.copy(isBackupBusy = false) }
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
        launchGuarded("reset_all") {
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
