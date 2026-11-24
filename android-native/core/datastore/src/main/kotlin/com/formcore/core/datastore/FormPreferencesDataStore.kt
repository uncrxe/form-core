package com.formcore.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.TextSizeMode
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.WeightUnit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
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

    suspend fun setActiveDirection(direction: ActiveDirection?)
    suspend fun saveActiveWorkoutDraftJson(draftJson: String?)
    suspend fun saveActiveRestTimerJson(timerJson: String?)
}

@Singleton
class FormPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context,
) : WorkoutsPreferencesGateway {
    private object Keys {
        val THEME = stringPreferencesKey("theme")
        val TEXT_SIZE = stringPreferencesKey("text_size")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val ANIMATION_MODE = stringPreferencesKey("animation_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val WORKOUT_REMINDERS = booleanPreferencesKey("workout_reminders")
        val SCHEDULED_ACTIVITY_REMINDERS = booleanPreferencesKey("scheduled_activity_reminders")
        val REMINDER_TIME = stringPreferencesKey("reminder_time")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val AUTO_REST_TIMER = booleanPreferencesKey("auto_rest_timer")
        val DEFAULT_REST_SECONDS = intPreferencesKey("default_rest_seconds")
        val VIBRATE_ON_TIMER_END = booleanPreferencesKey("vibrate_on_timer_end")
        val AUTO_ADVANCE_SET = booleanPreferencesKey("auto_advance_set")

        val ACTIVE_DIRECTION = stringPreferencesKey("active_direction")
        val ANATOMY_RESET_TIME_MS = longPreferencesKey("anatomy_reset_time_ms")
        val ACTIVE_WORKOUT_DRAFT_JSON = stringPreferencesKey("active_workout_draft_json")
        val ACTIVE_REST_TIMER_JSON = stringPreferencesKey("active_rest_timer_json")
        val LEGACY_MIGRATION_DONE = booleanPreferencesKey("legacy_migration_done")
    }

    override val settingsFlow: Flow<AppSettings> = context.formPreferencesDataStore.data.map { prefs ->
        AppSettings(
            theme = enumValueOrDefault(prefs[Keys.THEME], ThemeMode.DARK),
            textSize = enumValueOrDefault(prefs[Keys.TEXT_SIZE], TextSizeMode.NORMAL),
            accentColor = enumValueOrDefault(prefs[Keys.ACCENT_COLOR], AccentColorMode.EMERALD),
            animationMode = enumValueOrDefault(prefs[Keys.ANIMATION_MODE], AnimationMode.FULL),
            reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            workoutReminders = prefs[Keys.WORKOUT_REMINDERS] ?: true,
            scheduledActivityReminders = prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] ?: true,
            reminderTime = prefs[Keys.REMINDER_TIME] ?: "18:00",
            weightUnit = enumValueOrDefault(prefs[Keys.WEIGHT_UNIT], WeightUnit.KG),
            autoRestTimer = prefs[Keys.AUTO_REST_TIMER] ?: true,
            defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
            vibrateOnTimerEnd = prefs[Keys.VIBRATE_ON_TIMER_END] ?: true,
            autoAdvanceSet = prefs[Keys.AUTO_ADVANCE_SET] ?: true,
        )
    }

    override val activeDirectionFlow: Flow<ActiveDirection?> = context.formPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_DIRECTION]?.let { raw ->
            runCatching { ActiveDirection.valueOf(raw) }.getOrNull()
        }
    }

    val anatomyResetTimeFlow: Flow<Long?> = context.formPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ANATOMY_RESET_TIME_MS]
    }

    override val activeDraftJsonFlow: Flow<String?> = context.formPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_WORKOUT_DRAFT_JSON]
    }

    override val activeRestTimerJsonFlow: Flow<String?> = context.formPreferencesDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_REST_TIMER_JSON]
    }

    val legacyMigrationDoneFlow: Flow<Boolean> = context.formPreferencesDataStore.data.map { prefs ->
        prefs[Keys.LEGACY_MIGRATION_DONE] ?: false
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.formPreferencesDataStore.edit { prefs ->
            val current = AppSettings(
                theme = enumValueOrDefault(prefs[Keys.THEME], ThemeMode.DARK),
                textSize = enumValueOrDefault(prefs[Keys.TEXT_SIZE], TextSizeMode.NORMAL),
                accentColor = enumValueOrDefault(prefs[Keys.ACCENT_COLOR], AccentColorMode.EMERALD),
                animationMode = enumValueOrDefault(prefs[Keys.ANIMATION_MODE], AnimationMode.FULL),
                reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
                notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
                workoutReminders = prefs[Keys.WORKOUT_REMINDERS] ?: true,
                scheduledActivityReminders = prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] ?: true,
                reminderTime = prefs[Keys.REMINDER_TIME] ?: "18:00",
                weightUnit = enumValueOrDefault(prefs[Keys.WEIGHT_UNIT], WeightUnit.KG),
                autoRestTimer = prefs[Keys.AUTO_REST_TIMER] ?: true,
                defaultRestSeconds = prefs[Keys.DEFAULT_REST_SECONDS] ?: 90,
                vibrateOnTimerEnd = prefs[Keys.VIBRATE_ON_TIMER_END] ?: true,
                autoAdvanceSet = prefs[Keys.AUTO_ADVANCE_SET] ?: true,
            )
            val updated = transform(current)
            prefs[Keys.THEME] = updated.theme.name
            prefs[Keys.TEXT_SIZE] = updated.textSize.name
            prefs[Keys.ACCENT_COLOR] = updated.accentColor.name
            prefs[Keys.ANIMATION_MODE] = updated.animationMode.name
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.NOTIFICATIONS_ENABLED] = updated.notificationsEnabled
            prefs[Keys.WORKOUT_REMINDERS] = updated.workoutReminders
            prefs[Keys.SCHEDULED_ACTIVITY_REMINDERS] = updated.scheduledActivityReminders
            prefs[Keys.REMINDER_TIME] = updated.reminderTime
            prefs[Keys.WEIGHT_UNIT] = updated.weightUnit.name
            prefs[Keys.AUTO_REST_TIMER] = updated.autoRestTimer
            prefs[Keys.DEFAULT_REST_SECONDS] = updated.defaultRestSeconds
            prefs[Keys.VIBRATE_ON_TIMER_END] = updated.vibrateOnTimerEnd
            prefs[Keys.AUTO_ADVANCE_SET] = updated.autoAdvanceSet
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

    suspend fun setAnatomyResetTimeMs(timestampMs: Long?) {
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

    suspend fun markLegacyMigrationDone(done: Boolean) {
        context.formPreferencesDataStore.edit { prefs ->
            prefs[Keys.LEGACY_MIGRATION_DONE] = done
        }
    }

    private inline fun <reified T : Enum<T>> enumValueOrDefault(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
