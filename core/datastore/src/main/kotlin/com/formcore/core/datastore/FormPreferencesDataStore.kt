package com.formcore.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.TextSizeMode
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.WeightUnit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.formPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "form_core_preferences"
)

interface WorkoutsPreferencesGateway {
    val settingsFlow: Flow<AppSettings>
    val activeDirectionFlow: Flow<ActiveDirection?>
    val activeDraftJsonFlow: Flow<String?>
    val activeRestTimerJsonFlow: Flow<String?>
    val cancelledDraftIdsFlow: Flow<Set<String>>

    suspend fun setActiveDirection(direction: ActiveDirection?)
    suspend fun saveActiveWorkoutDraftJson(draftJson: String?)
    suspend fun saveActiveRestTimerJson(timerJson: String?)
    suspend fun saveActiveDraftAndClearRestTimer(draftJson: String)
    suspend fun clearActiveDraftAndRestTimer()
    suspend fun markDraftCancelledAndClearActive(draftIds: Set<String>)
    suspend fun unmarkDraftCancelled(draftId: String)
}

interface AnatomyPreferencesGateway {
    val anatomyResetTimeFlow: Flow<Long?>
    suspend fun setAnatomyResetTimeMs(timestampMs: Long?)
}

interface ProgramPlansPreferencesGateway {
    val programPlansFlow: Flow<Map<String, ProgramEnginePlan>>
    suspend fun getProgramPlanSnapshot(programId: String): ProgramEnginePlan?
    suspend fun upsertProgramPlan(plan: ProgramEnginePlan)
    suspend fun deleteProgramPlan(programId: String)
}

data class BackupPreferencesSnapshot(
    val settings: AppSettings = AppSettings(),
    val programPlans: Map<String, ProgramEnginePlan> = emptyMap(),
    val activeDirection: ActiveDirection? = null,
    val anatomyResetTimeMs: Long? = null,
    val activeDraftJson: String? = null,
    val activeRestTimerJson: String? = null,
)

interface ProfilePreferencesGateway {
    val settingsFlow: Flow<AppSettings>
    suspend fun updateSettings(transform: (AppSettings) -> AppSettings)
    suspend fun resetAllPreferences()
    suspend fun exportPreferencesForBackup(): BackupPreferencesSnapshot = BackupPreferencesSnapshot()
    suspend fun restorePreferencesFromBackup(snapshot: BackupPreferencesSnapshot) = Unit
}

interface OnboardingPreferencesGateway {
    val onboardingCompletedFlow: Flow<Boolean>
    val onboardingDraftJsonFlow: Flow<String?>
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun saveOnboardingDraftJson(draftJson: String?)
    suspend fun markOnboardingCompletedAndClearDraft()
    suspend fun resetOnboardingState()
}

@Singleton
class FormPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : WorkoutsPreferencesGateway,
    AnatomyPreferencesGateway,
    ProgramPlansPreferencesGateway,
    ProfilePreferencesGateway,
    OnboardingPreferencesGateway {
    private companion object {
        const val MAX_CANCELLED_DRAFT_IDS = 50
    }

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val ANIMATION_MODE = stringPreferencesKey("animation_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val REFRESH_RATE_HZ = intPreferencesKey("refresh_rate_hz")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val WORKOUT_REMINDERS = booleanPreferencesKey("workout_reminders")
        val SCHEDULED_ACTIVITY_REMINDERS = booleanPreferencesKey("scheduled_activity_reminders")
        val REMINDER_TIME = stringPreferencesKey("reminder_time")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val AUTO_REST_TIMER = booleanPreferencesKey("auto_rest_timer")
        val DEFAULT_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        val VIBRATE_ON_TIMER_END = booleanPreferencesKey("vibrate_on_timer_end")
        val AUTO_ADVANCE_SET = booleanPreferencesKey("auto_advance_set")
        val COMPOUND_WEIGHT_STEP_KG = doublePreferencesKey("compound_weight_step_kg")
        val ISOLATION_WEIGHT_STEP_KG = doublePreferencesKey("isolation_weight_step_kg")

        val ACTIVE_DIRECTION = stringPreferencesKey("active_direction")
        val ANATOMY_RESET_TIME_MS = longPreferencesKey("anatomy_reset_time_ms")
        val ACTIVE_WORKOUT_DRAFT_JSON = stringPreferencesKey("active_workout_draft_json")
        val ACTIVE_REST_TIMER_JSON = stringPreferencesKey("active_rest_timer_json")
        val CANCELLED_DRAFT_IDS = stringPreferencesKey("cancelled_draft_ids")
        val PROGRAM_ENGINE_PLANS_JSON = stringPreferencesKey("program_engine_plans_json")
        val LEGACY_MIGRATION_DONE = booleanPreferencesKey("legacy_migration_done")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ONBOARDING_DRAFT_JSON = stringPreferencesKey("onboarding_draft_json")
    }

    override val settingsFlow: Flow<AppSettings> = context.formPreferencesDataStore.data.map { prefs ->
        AppSettings(
            theme = enumValueOrDefault(prefs[Keys.THEME], ThemeMode.DARK),
            textSize = enumValueOrDefault(prefs[Keys.TEXT_SIZE], TextSizeMode.NORMAL),
            accentColor = enumValueOrDefault(prefs[Keys.ACCENT_COLOR], AccentColorMode.EMERALD),
            animationMode = enumValueOrDefault(prefs[Keys.ANIMATION_MODE], AnimationMode.FULL),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            refreshRateHz = (prefs[Keys.REFRESH_RATE_HZ] ?: 0).coerceAtLeast(0),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            workoutReminders = prefs[Keys.WORKOUT_REMINDERS] ?: true,
            scheduledActivityReminders = prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] ?: true,
            reminderTime = prefs[Keys.REMINDER_TIME] ?: "18:00",
            weightUnit = enumValueOrDefault(prefs[Keys.WEIGHT_UNIT], WeightUnit.KG),
            autoRestTimer = prefs[Keys.AUTO_REST_TIMER] ?: true,
            defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
            vibrateOnTimerEnd = prefs[Keys.VIBRATE_ON_TIMER_END] ?: true,
            autoAdvanceSet = prefs[Keys.AUTO_ADVANCE_SET] ?: true,
            compoundWeightStepKg = (prefs[Keys.COMPOUND_WEIGHT_STEP_KG] ?: 2.5).coerceIn(0.5, 10.0),
            isolationWeightStepKg = (prefs[Keys.ISOLATION_WEIGHT_STEP_KG] ?: 1.25).coerceIn(0.25, 5.0),
        )
    }.distinctUntilChanged()

    override val activeDirectionFlow: Flow<ActiveDirection?> = context.formPreferencesDataStore.data
        .map { it[Keys.ACTIVE_DIRECTION] }
        .distinctUntilChanged()
        .map { raw ->
            raw?.let {
                try {
                    ActiveDirection.valueOf(it)
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
        }
        .distinctUntilChanged()

    override val anatomyResetTimeFlow: Flow<Long?> = context.formPreferencesDataStore.data
        .map { it[Keys.ANATOMY_RESET_TIME_MS] }
        .distinctUntilChanged()

    override val activeDraftJsonFlow: Flow<String?> = context.formPreferencesDataStore.data
        .map { it[Keys.ACTIVE_WORKOUT_DRAFT_JSON] }
        .distinctUntilChanged()

    override val activeRestTimerJsonFlow: Flow<String?> = context.formPreferencesDataStore.data
        .map { it[Keys.ACTIVE_REST_TIMER_JSON] }
        .distinctUntilChanged()

    override val cancelledDraftIdsFlow: Flow<Set<String>> = context.formPreferencesDataStore.data
        .map { it[Keys.CANCELLED_DRAFT_IDS] }
        .distinctUntilChanged()
        .map { decodeCancelledIds(it).toSet() }
        .distinctUntilChanged()

    override val programPlansFlow: Flow<Map<String, ProgramEnginePlan>> = context.formPreferencesDataStore.data
        .map { it[Keys.PROGRAM_ENGINE_PLANS_JSON] }
        .distinctUntilChanged()
        .map { decodeProgramPlans(it) }
        .distinctUntilChanged()

    val legacyMigrationDoneFlow: Flow<Boolean> = context.formPreferencesDataStore.data
        .map { it[Keys.LEGACY_MIGRATION_DONE] ?: false }
        .distinctUntilChanged()

    override val onboardingCompletedFlow: Flow<Boolean> = context.formPreferencesDataStore.data
        .map { it[Keys.ONBOARDING_COMPLETED] ?: false }
        .distinctUntilChanged()

    override val onboardingDraftJsonFlow: Flow<String?> = context.formPreferencesDataStore.data
        .map { it[Keys.ONBOARDING_DRAFT_JSON] }
        .distinctUntilChanged()

    override suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.formPreferencesDataStore.edit { prefs ->
            val current = AppSettings(
                theme = enumValueOrDefault(prefs[Keys.THEME], ThemeMode.DARK),
                textSize = enumValueOrDefault(prefs[Keys.TEXT_SIZE], TextSizeMode.NORMAL),
                accentColor = enumValueOrDefault(prefs[Keys.ACCENT_COLOR], AccentColorMode.EMERALD),
                animationMode = enumValueOrDefault(prefs[Keys.ANIMATION_MODE], AnimationMode.FULL),
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                refreshRateHz = (prefs[Keys.REFRESH_RATE_HZ] ?: 0).coerceAtLeast(0),
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                workoutReminders = prefs[Keys.WORKOUT_REMINDERS] ?: true,
                scheduledActivityReminders = prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] ?: true,
                reminderTime = prefs[Keys.REMINDER_TIME] ?: "18:00",
                weightUnit = enumValueOrDefault(prefs[Keys.WEIGHT_UNIT], WeightUnit.KG),
                autoRestTimer = prefs[Keys.AUTO_REST_TIMER] ?: true,
                defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
                vibrateOnTimerEnd = prefs[Keys.VIBRATE_ON_TIMER_END] ?: true,
                autoAdvanceSet = prefs[Keys.AUTO_ADVANCE_SET] ?: true,
                compoundWeightStepKg = (prefs[Keys.COMPOUND_WEIGHT_STEP_KG] ?: 2.5).coerceIn(0.5, 10.0),
                isolationWeightStepKg = (prefs[Keys.ISOLATION_WEIGHT_STEP_KG] ?: 1.25).coerceIn(0.25, 5.0),
            )
            val updated = transform(current)
            prefs[Keys.THEME] = updated.theme.name
            prefs[Keys.TEXT_SIZE] = updated.textSize.name
            prefs[Keys.ACCENT_COLOR] = updated.accentColor.name
            prefs[Keys.ANIMATION_MODE] = updated.animationMode.name
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.REFRESH_RATE_HZ] = updated.refreshRateHz.coerceAtLeast(0)
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.WORKOUT_REMINDERS] = updated.workoutReminders
            prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] = updated.scheduledActivityReminders
            prefs[Keys.REMINDER_TIME] = updated.reminderTime
            prefs[Keys.WEIGHT_UNIT] = updated.weightUnit.name
            prefs[Keys.AUTO_REST_TIMER] = updated.autoRestTimer
            prefs[Keys.DEFAULT_REST_SECONDS] = updated.defaultRestSeconds
            prefs[Keys.VIBRATE_ON_TIMER_END] = updated.vibrateOnTimerEnd
            prefs[Keys.AUTO_ADVANCE_SET] = updated.autoAdvanceSet
            prefs[Keys.COMPOUND_WEIGHT_STEP_KG] = updated.compoundWeightStepKg.coerceIn(0.5, 10.0)
            prefs[Keys.ISOLATION_WEIGHT_STEP_KG] = updated.isolationWeightStepKg.coerceIn(0.25, 5.0)
        }
    }

    override suspend fun resetAllPreferences() {
        context.formPreferencesDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    override suspend fun exportPreferencesForBackup(): BackupPreferencesSnapshot {
        val prefs = context.formPreferencesDataStore.data.first()
        val dir = prefs[Keys.ACTIVE_DIRECTION]?.let { raw ->
            try {
                ActiveDirection.valueOf(raw)
            } catch (_: IllegalArgumentException) {
                null
            }
        }
        val settings = AppSettings(
            theme = enumValueOrDefault(prefs[Keys.THEME], ThemeMode.DARK),
            textSize = enumValueOrDefault(prefs[Keys.TEXT_SIZE], TextSizeMode.NORMAL),
            accentColor = enumValueOrDefault(prefs[Keys.ACCENT_COLOR], AccentColorMode.EMERALD),
            animationMode = enumValueOrDefault(prefs[Keys.ANIMATION_MODE], AnimationMode.FULL),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            refreshRateHz = (prefs[Keys.REFRESH_RATE_HZ] ?: 0).coerceAtLeast(0),
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            workoutReminders = prefs[Keys.WORKOUT_REMINDERS] ?: true,
            scheduledActivityReminders = prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] ?: true,
            reminderTime = prefs[Keys.REMINDER_TIME] ?: "18:00",
            weightUnit = enumValueOrDefault(prefs[Keys.WEIGHT_UNIT], WeightUnit.KG),
            autoRestTimer = prefs[Keys.AUTO_REST_TIMER] ?: true,
            defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
            vibrateOnTimerEnd = prefs[Keys.VIBRATE_ON_TIMER_END] ?: true,
            autoAdvanceSet = prefs[Keys.AUTO_ADVANCE_SET] ?: true,
            compoundWeightStepKg = (prefs[Keys.COMPOUND_WEIGHT_STEP_KG] ?: 2.5).coerceIn(0.5, 10.0),
            isolationWeightStepKg = (prefs[Keys.ISOLATION_WEIGHT_STEP_KG] ?: 1.25).coerceIn(0.25, 5.0),
        )
        return BackupPreferencesSnapshot(
            settings = settings,
            programPlans = decodeProgramPlans(prefs[Keys.PROGRAM_ENGINE_PLANS_JSON]),
            activeDirection = dir,
            anatomyResetTimeMs = prefs[Keys.ANATOMY_RESET_TIME_MS],
            activeDraftJson = prefs[Keys.ACTIVE_WORKOUT_DRAFT_JSON],
            activeRestTimerJson = prefs[Keys.ACTIVE_REST_TIMER_JSON],
        )
    }

    override suspend fun restorePreferencesFromBackup(snapshot: BackupPreferencesSnapshot) {
        context.formPreferencesDataStore.edit { prefs ->
            prefs.clear()
            val s = snapshot.settings
            prefs[Keys.THEME] = s.theme.name
            prefs[Keys.TEXT_SIZE] = s.textSize.name
            prefs[Keys.ACCENT_COLOR] = s.accentColor.name
            prefs[Keys.ANIMATION_MODE] = s.animationMode.name
            prefs[Keys.REDUCED_MOTION] = s.reducedMotion
            prefs[Keys.REFRESH_RATE_HZ] = s.refreshRateHz.coerceAtLeast(0)
            prefs[Keys.NOTIFICATIONS_ENABLED] = s.notificationsEnabled
            prefs[Keys.WORKOUT_REMINDERS] = s.workoutReminders
            prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] = s.scheduledActivityReminders
            prefs[Keys.REMINDER_TIME] = s.reminderTime
            prefs[Keys.WEIGHT_UNIT] = s.weightUnit.name
            prefs[Keys.AUTO_REST_TIMER] = s.autoRestTimer
            prefs[Keys.DEFAULT_REST_SECONDS] = s.defaultRestSeconds
            prefs[Keys.VIBRATE_ON_TIMER_END] = s.vibrateOnTimerEnd
            prefs[Keys.AUTO_ADVANCE_SET] = s.autoAdvanceSet
            prefs[Keys.COMPOUND_WEIGHT_STEP_KG] = s.compoundWeightStepKg.coerceIn(0.5, 10.0)
            prefs[Keys.ISOLATION_WEIGHT_STEP_KG] = s.isolationWeightStepKg.coerceIn(0.25, 5.0)
            snapshot.activeDirection?.let { prefs[Keys.ACTIVE_DIRECTION] = it.name }
            snapshot.anatomyResetTimeMs?.let { prefs[Keys.ANATOMY_RESET_TIME_MS] = it }
            if (snapshot.programPlans.isNotEmpty()) {
                prefs[Keys.PROGRAM_ENGINE_PLANS_JSON] = json.encodeToString(snapshot.programPlans)
            }
            snapshot.activeDraftJson?.takeIf { it.isNotBlank() }?.let {
                prefs[Keys.ACTIVE_WORKOUT_DRAFT_JSON] = it
            }
            snapshot.activeRestTimerJson?.takeIf { it.isNotBlank() }?.let {
                prefs[Keys.ACTIVE_REST_TIMER_JSON] = it
            }
            prefs[Keys.LEGACY_MIGRATION_DONE] = true
        }
    }

    override suspend fun setActiveDirection(direction: ActiveDirection?) {
        context.formPreferencesDataStore.edit { prefs ->
            if (direction == null) {
                prefs.remove(Keys.ACTIVE_DIRECTION)
            } else {
                prefs[Keys.ACTIVE_DIRECTION] = direction.name
            }
        }
    }

    override suspend fun setAnatomyResetTimeMs(timestampMs: Long?) {
        context.formPreferencesDataStore.edit { prefs ->
            if (timestampMs == null) {
                prefs.remove(Keys.ANATOMY_RESET_TIME_MS)
            } else {
                prefs[Keys.ANATOMY_RESET_TIME_MS] = timestampMs
            }
        }
    }

    override suspend fun saveActiveWorkoutDraftJson(draftJson: String?) {
        context.formPreferencesDataStore.edit { prefs ->
            if (draftJson.isNullOrBlank()) {
                prefs.remove(Keys.ACTIVE_WORKOUT_DRAFT_JSON)
            } else {
                prefs[Keys.ACTIVE_WORKOUT_DRAFT_JSON] = draftJson
            }
        }
    }

    override suspend fun saveActiveRestTimerJson(timerJson: String?) {
        context.formPreferencesDataStore.edit { prefs ->
            if (timerJson.isNullOrBlank()) {
                prefs.remove(Keys.ACTIVE_REST_TIMER_JSON)
            } else {
                prefs[Keys.ACTIVE_REST_TIMER_JSON] = timerJson
            }
        }
    }

    override suspend fun saveActiveDraftAndClearRestTimer(draftJson: String) {
        context.formPreferencesDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_WORKOUT_DRAFT_JSON] = draftJson
            prefs.remove(Keys.ACTIVE_REST_TIMER_JSON)
        }
    }

    override suspend fun clearActiveDraftAndRestTimer() {
        context.formPreferencesDataStore.edit { prefs ->
            prefs.remove(Keys.ACTIVE_WORKOUT_DRAFT_JSON)
            prefs.remove(Keys.ACTIVE_REST_TIMER_JSON)
        }
    }

    override suspend fun markDraftCancelledAndClearActive(draftIds: Set<String>) {
        context.formPreferencesDataStore.edit { prefs ->
            val cleanIds = draftIds.map { it.trim() }.filter { it.isNotEmpty() }
            if (cleanIds.isNotEmpty()) {
                val existing = decodeCancelledIds(prefs[Keys.CANCELLED_DRAFT_IDS]).toMutableList()
                cleanIds.forEach { id ->
                    existing.remove(id)
                    existing.add(id)
                }
                val capped = existing.takeLast(MAX_CANCELLED_DRAFT_IDS)
                prefs[Keys.CANCELLED_DRAFT_IDS] = json.encodeToString(capped)
            }
            prefs.remove(Keys.ACTIVE_WORKOUT_DRAFT_JSON)
            prefs.remove(Keys.ACTIVE_REST_TIMER_JSON)
        }
    }

    override suspend fun unmarkDraftCancelled(draftId: String) {
        if (draftId.isBlank()) return
        context.formPreferencesDataStore.edit { prefs ->
            val existing = decodeCancelledIds(prefs[Keys.CANCELLED_DRAFT_IDS])
            if (draftId in existing) {
                val updated = existing.filterNot { it == draftId }
                if (updated.isEmpty()) {
                    prefs.remove(Keys.CANCELLED_DRAFT_IDS)
                } else {
                    prefs[Keys.CANCELLED_DRAFT_IDS] = json.encodeToString(updated)
                }
            }
        }
    }

    suspend fun markLegacyMigrationDone(done: Boolean) {
        context.formPreferencesDataStore.edit { prefs ->
            prefs[Keys.LEGACY_MIGRATION_DONE] = done
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        context.formPreferencesDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = completed
        }
    }

    override suspend fun saveOnboardingDraftJson(draftJson: String?) {
        context.formPreferencesDataStore.edit { prefs ->
            if (draftJson.isNullOrBlank()) {
                prefs.remove(Keys.ONBOARDING_DRAFT_JSON)
            } else {
                prefs[Keys.ONBOARDING_DRAFT_JSON] = draftJson
            }
        }
    }

    override suspend fun markOnboardingCompletedAndClearDraft() {
        context.formPreferencesDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs.remove(Keys.ONBOARDING_DRAFT_JSON)
        }
    }

    override suspend fun resetOnboardingState() {
        context.formPreferencesDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = false
            prefs.remove(Keys.ONBOARDING_DRAFT_JSON)
        }
    }

    override suspend fun getProgramPlanSnapshot(programId: String): ProgramEnginePlan? {
        return programPlansFlow.first()[programId]
    }

    override suspend fun upsertProgramPlan(plan: ProgramEnginePlan) {
        context.formPreferencesDataStore.edit { prefs ->
            val current = decodeProgramPlans(prefs[Keys.PROGRAM_ENGINE_PLANS_JSON]).toMutableMap()
            current[plan.programId] = plan
            prefs[Keys.PROGRAM_ENGINE_PLANS_JSON] = json.encodeToString(current)
        }
    }

    override suspend fun deleteProgramPlan(programId: String) {
        context.formPreferencesDataStore.edit { prefs ->
            val current = decodeProgramPlans(prefs[Keys.PROGRAM_ENGINE_PLANS_JSON]).toMutableMap()
            if (current.remove(programId) != null) {
                if (current.isEmpty()) {
                    prefs.remove(Keys.PROGRAM_ENGINE_PLANS_JSON)
                } else {
                    prefs[Keys.PROGRAM_ENGINE_PLANS_JSON] = json.encodeToString(current)
                }
            }
        }
    }

    private fun decodeProgramPlans(raw: String?): Map<String, ProgramEnginePlan> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            json.decodeFromString<Map<String, ProgramEnginePlan>>(raw)
        } catch (_: SerializationException) {
            emptyMap()
        } catch (_: IllegalArgumentException) {
            emptyMap()
        }
    }

    private fun decodeCancelledIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            json.decodeFromString<List<String>>(raw)
        } catch (_: SerializationException) {
            emptyList()
        } catch (_: IllegalArgumentException) {
            emptyList()
        }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return try {
            enumValueOf<T>(raw)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }
}
