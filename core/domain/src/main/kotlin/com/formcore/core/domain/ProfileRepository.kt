package com.formcore.core.domain

import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.EMPTY_USER_FITNESS_PARAMETERS
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow

data class StorageHealthSummary(
    val schemaVersion: Int = 5,
    val workoutSessionsCount: Int = 0,
    val programsCount: Int = 0,
    val sportSessionsCount: Int = 0,
    val wellbeingCheckinsCount: Int = 0,
    val bodyMeasurementsCount: Int = 0,
    val customExercisesCount: Int = 0,
)

data class ProfileWorkspaceSnapshot(
    val userProfile: UserProfile = UserProfile(),
    val userParameters: UserFitnessParameters = EMPTY_USER_FITNESS_PARAMETERS,
    val equipmentList: List<EquipmentItem> = ProfileEngine.mergeEquipmentWithDefaults(emptyList()),
    val settings: AppSettings = AppSettings(),
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val programs: List<WorkoutProgram> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleDay> = DEFAULT_WEEKLY_SCHEDULE,
    val rawActivityMap: Map<String, CalendarDayStatus> = emptyMap(),
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val bodyMeasurements: List<BodyMeasurement> = emptyList(),
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val storageHealth: StorageHealthSummary = StorageHealthSummary(),
)

interface ProfileRepository {
    fun observeProfileWorkspace(): Flow<ProfileWorkspaceSnapshot>
    suspend fun updateProfile(profile: UserProfile, syncToParameters: Boolean = true): Result<Unit>
    suspend fun updateProfileAvatarFromUri(sourceUri: String): Result<String>
    suspend fun removeProfileAvatar(): Result<Unit>
    suspend fun saveUserParameters(params: UserFitnessParameters): Result<Unit>
    suspend fun saveEquipmentList(items: List<EquipmentItem>): Result<Unit>
    suspend fun applyEquipmentPreset(preset: EquipmentPreset): Result<List<EquipmentItem>>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings): Result<Unit>
    suspend fun saveBodyMeasurement(measurement: BodyMeasurement): Result<BodyMeasurement>
    suspend fun saveWellbeingCheckin(checkin: WellbeingCheckin): Result<WellbeingCheckin>
    suspend fun exportBackupJson(): Result<String>
    suspend fun inspectBackupJson(rawJson: String): Result<BackupInspectionSummary>
    suspend fun importBackupJson(rawJson: String): Result<BackupInspectionSummary>
    suspend fun importWorkoutsFromCsv(rawCsv: String): Result<CsvImportResult>
    suspend fun resetAllData(): Result<Unit>
}
