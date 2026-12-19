package com.formcore.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ExerciseProgressMetric
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.UserFitnessParameters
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

    private fun notifySuccess(message: String, close: ProfileOverlayControls.() -> ProfileOverlayControls = { this }) {
        controls.update {
            it.close().copy(
                statusNotice = ProfileNotice(type = ProfileNoticeType.SUCCESS, message = message),
            )
        }
    }

    private fun notifyError(message: String, update: ProfileOverlayControls.() -> ProfileOverlayControls = { this }) {
        controls.update {
            it.update().copy(
                statusNotice = ProfileNotice(type = ProfileNoticeType.ERROR, message = message),
            )
        }
    }

    private val domainComputedFlow: Flow<ProfileDomainComputed> = combine(
        useCases.observeWorkspace(),
        chartSelection,
        localDateFlow,
    ) { snapshot, chart, today ->
        useCases.computeDomainState(
            snapshot = snapshot,
            chart = chart,
            today = today,
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<ProfileUiState> = combine(
        domainComputedFlow,
        controls,
    ) { domain, ctrl ->
        useCases.assembleUiState(domain, ctrl)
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
                    notifySuccess("Профиль обновлён и синхронизирован с параметрами.") {
                        copy(isEditProfileSheetOpen = false)
                    }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось сохранить профиль.")
                }
        }
    }

    fun onOpenAvatarMenu() {
        controls.update { it.copy(isAvatarMenuOpen = true) }
    }

    fun onDismissAvatarMenu() {
        controls.update { it.copy(isAvatarMenuOpen = false) }
    }

    fun onAvatarPicked(sourceUri: String?) {
        controls.update { it.copy(isAvatarMenuOpen = false) }
        if (sourceUri.isNullOrBlank()) return
        launchGuarded("avatar_io") {
            controls.update { it.copy(isAvatarUpdating = true) }
            try {
                useCases.updateAvatarFromUri(sourceUri)
                    .onSuccess {
                        notifySuccess("Фото профиля обновлено.") {
                            copy(isAvatarMenuOpen = false)
                        }
                    }
                    .onFailure { err ->
                        notifyError(err.message ?: "Не удалось загрузить фото профиля.")
                    }
            } finally {
                controls.update { it.copy(isAvatarUpdating = false) }
            }
        }
    }

    fun onRemoveAvatar() {
        launchGuarded("avatar_io") {
            controls.update { it.copy(isAvatarUpdating = true) }
            try {
                useCases.removeAvatar()
                    .onSuccess {
                        notifySuccess("Фото профиля удалено.") {
                            copy(isAvatarMenuOpen = false)
                        }
                    }
                    .onFailure { err ->
                        notifyError(err.message ?: "Не удалось удалить фото профиля.") {
                            copy(isAvatarMenuOpen = false)
                        }
                    }
            } finally {
                controls.update { it.copy(isAvatarUpdating = false) }
            }
        }
    }

    fun onOpenTrainingParameters() {
        controls.update { it.copy(isTrainingParametersSheetOpen = true) }
    }

    fun onDismissTrainingParameters() {
        controls.update { it.copy(isTrainingParametersSheetOpen = false) }
    }

    fun onSaveTrainingParameters(params: UserFitnessParameters) {
        launchGuarded("save_training_params") {
            useCases.saveParameters(params)
                .onSuccess {
                    notifySuccess("Тренировочные параметры сохранены.") {
                        copy(isTrainingParametersSheetOpen = false)
                    }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось сохранить параметры тренировок.")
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
                    notifySuccess("Инвентарь сохранён.") { copy(isEquipmentSheetOpen = false) }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось сохранить инвентарь.")
                }
        }
    }

    fun onApplyEquipmentPreset(preset: EquipmentPreset) {
        launchGuarded("apply_preset") {
            useCases.applyEquipmentPreset(preset)
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось применить пресет.")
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
                    notifyError(err.message ?: "Не удалось сохранить настройку.")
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
            useCases.saveBodyMeasurementAndSyncProfile(measurement, uiState.value.userProfile)
                .onSuccess {
                    notifySuccess("Замер тела сохранён.") { copy(isMeasurementsSheetOpen = false) }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Проверьте корректность замера.")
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
                    notifySuccess("Чек-ин самочувствия сохранён.") { copy(isWellbeingSheetOpen = false) }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось сохранить чек-ин.")
                }
        }
    }

    fun suggestedBackupFileName(): String = "form_core_backup_${nowProvider()}.json"

    fun exportBackupJson(writeJson: suspend (String) -> Result<Unit>) {
        launchGuarded("backup_io") {
            controls.update { it.copy(isBackupBusy = true) }
            try {
                useCases.exportBackupJson()
                    .mapCatching { rawJson -> writeJson(rawJson).getOrThrow() }
                    .onSuccess {
                        notifySuccess("Резервная копия JSON (SHA-256) успешно сохранена.") {
                            copy(isSettingsSheetOpen = false)
                        }
                    }
                    .onFailure { err ->
                        notifyError(err.message ?: "Не удалось сохранить резервную копию.")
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
                        notifyError(err.message ?: "Файл резервной копии не прошёл проверку.") {
                            copy(pendingBackupImport = null, isSettingsSheetOpen = false)
                        }
                    }
            } finally {
                controls.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun onBackupIoError(message: String) {
        notifyError(message) { copy(isBackupBusy = false, isSettingsSheetOpen = false) }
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
                        notifySuccess(
                            "Восстановлено: ${summary.workoutSessionsCount} трен., ${summary.programsCount} прогр., ${summary.sportSessionsCount} спорт.",
                        ) {
                            copy(pendingBackupImport = null, isSettingsSheetOpen = false)
                        }
                    }
                    .onFailure { err ->
                        notifyError(err.message ?: "Не удалось восстановить резервную копию.") {
                            copy(pendingBackupImport = null, isSettingsSheetOpen = false)
                        }
                    }
            } finally {
                controls.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun onCsvFileSelected(rawCsv: String) {
        launchGuarded("csv_import") {
            controls.update { it.copy(isBackupBusy = true) }
            try {
                useCases.importWorkoutsFromCsv(rawCsv)
                    .onSuccess { result ->
                        val summaryMsg = buildString {
                            append("Импорт ${result.format.labelRu}: ")
                            append("тренировок +${result.addedWorkouts}, подходов +${result.addedSets}")
                            if (result.skippedRows > 0) append(", пропущено строк: ${result.skippedRows}")
                            if (result.skippedDuplicates > 0) append(", дубликатов: ${result.skippedDuplicates}")
                        }
                        notifySuccess(summaryMsg) {
                            copy(
                                csvImportSummary = result,
                                isSettingsSheetOpen = false,
                            )
                        }
                    }
                    .onFailure { err ->
                        notifyError(err.message ?: "Не удалось импортировать CSV-файл.") {
                            copy(isSettingsSheetOpen = false)
                        }
                    }
            } finally {
                controls.update { it.copy(isBackupBusy = false) }
            }
        }
    }

    fun onCsvIoError(message: String) {
        notifyError(message) { copy(isBackupBusy = false, isSettingsSheetOpen = false) }
    }

    fun onDismissCsvImportSummary() {
        controls.update { it.copy(csvImportSummary = null) }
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
                    notifySuccess("Все локальные данные успешно очищены.") {
                        copy(isResetConfirmOpen = false, isSettingsSheetOpen = false)
                    }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось выполнить сброс данных.") {
                        copy(isResetConfirmOpen = false)
                    }
                }
        }
    }

    fun onRequestReopenOnboarding() {
        controls.update { it.copy(isReopenOnboardingConfirmOpen = true) }
    }

    fun onDismissReopenOnboarding() {
        controls.update { it.copy(isReopenOnboardingConfirmOpen = false) }
    }

    fun onConfirmReopenOnboarding() {
        launchGuarded("reopen_onboarding") {
            useCases.reopenOnboarding()
                .onSuccess {
                    controls.update {
                        it.copy(
                            isReopenOnboardingConfirmOpen = false,
                            isSettingsSheetOpen = false,
                        )
                    }
                }
                .onFailure { err ->
                    notifyError(err.message ?: "Не удалось открыть настройку заново.") {
                        copy(isReopenOnboardingConfirmOpen = false)
                    }
                }
        }
    }

    fun onDismissNotice() {
        controls.update { it.copy(statusNotice = null) }
    }
}
