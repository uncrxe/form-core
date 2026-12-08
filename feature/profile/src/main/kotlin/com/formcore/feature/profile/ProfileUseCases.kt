package com.formcore.feature.profile

import com.formcore.core.data.ProfileRepository
import com.formcore.core.data.ProfileWorkspaceSnapshot
import com.formcore.core.domain.BackupInspectionSummary
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WellbeingCheckin
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ProfileUseCases @Inject constructor(
    private val repository: ProfileRepository,
) {
    fun observeWorkspace(): Flow<ProfileWorkspaceSnapshot> = repository.observeProfileWorkspace()

    suspend fun updateProfile(profile: UserProfile): Result<Unit> =
        repository.updateProfile(profile, syncToParameters = true)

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

    suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin> =
        repository.saveWellbeingCheckin(checkin)

    suspend fun exportBackupJson(): Result<String> = repository.exportBackupJson()

    suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary> =
        repository.inspectBackupJson(rawJson)

    suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary> =
        repository.importBackupJson(rawJson)

    suspend fun resetAllData(): Result<Unit> = repository.resetAllData()
}
