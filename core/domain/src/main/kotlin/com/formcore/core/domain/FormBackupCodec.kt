package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AppSettings
import com.formcore.core.model.BodyMeasurement
import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ProgramEnginePlan
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SportSession
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

@Serializable
data class FormBackupPayload(
    val userProfile: UserProfile? = null,
    val userParameters: UserFitnessParameters? = null,
    val equipmentList: List<EquipmentItem> = emptyList(),
    val workoutPrograms: List<WorkoutProgram> = emptyList(),
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val activeDraft: WorkoutSession? = null,
    val activeRestTimer: RestTimerState? = null,
    val sportSessions: List<SportSession> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
    val customActivityDays: Map<String, CalendarDayStatus> = emptyMap(),
    val wellbeingCheckins: List<WellbeingCheckin> = emptyList(),
    val bodyMeasurements: List<BodyMeasurement> = emptyList(),
    val adaptiveHistory: List<AdaptiveRecommendationHistoryEntry> = emptyList(),
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val favoriteExerciseIds: List<String> = emptyList(),
    val appSettings: AppSettings = AppSettings(),
    val programPlans: Map<String, ProgramEnginePlan> = emptyMap(),
    val activeDirection: ActiveDirection? = null,
    val anatomyResetTimeMs: Long? = null,
    val onboardingCompleted: Boolean? = null,
)

@Serializable
data class FormBackupEnvelope(
    val format: String = FORMAT_ID,
    val backupVersion: Int = BACKUP_FORMAT_VERSION,
    val dbSchemaVersion: Int,
    val exportedAtMs: Long,
    val sha256Checksum: String,
    val payload: FormBackupPayload,
) {
    companion object {
        const val FORMAT_ID = "form_core_backup"
        const val BACKUP_FORMAT_VERSION = 1
    }
}

data class BackupInspectionSummary(
    val exportedAtMs: Long,
    val dbSchemaVersion: Int,
    val workoutSessionsCount: Int,
    val sportSessionsCount: Int,
    val programsCount: Int,
    val measurementsCount: Int,
    val checkinsCount: Int,
    val customExercisesCount: Int,
    val hasActiveDraft: Boolean,
)

data class ValidatedBackup(
    val envelope: FormBackupEnvelope,
    val summary: BackupInspectionSummary,
)

object FormBackupCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val canonicalJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    const val MAX_BACKUP_JSON_CHARS = 25 * 1024 * 1024

    fun encode(
        payload: FormBackupPayload,
        dbSchemaVersion: Int,
        exportedAtMs: Long = System.currentTimeMillis(),
    ): String {
        val checksum = computePayloadSha256(payload)
        val envelope = FormBackupEnvelope(
            format = FormBackupEnvelope.FORMAT_ID,
            backupVersion = FormBackupEnvelope.BACKUP_FORMAT_VERSION,
            dbSchemaVersion = dbSchemaVersion,
            exportedAtMs = exportedAtMs,
            sha256Checksum = checksum,
            payload = payload,
        )
        return json.encodeToString(envelope)
    }

    fun decodeAndValidate(
        rawJson: String,
        maxSupportedDbSchemaVersion: Int,
    ): Result<ValidatedBackup> {
        if (rawJson.isBlank()) {
            return Result.failure(IllegalArgumentException("Выбранный файл резервной копии пуст."))
        }
        if (rawJson.length > MAX_BACKUP_JSON_CHARS) {
            return Result.failure(
                IllegalArgumentException("Файл резервной копии слишком большой (${rawJson.length / (1024 * 1024)} МБ)."),
            )
        }
        val envelope = try {
            json.decodeFromString<FormBackupEnvelope>(rawJson)
        } catch (_: SerializationException) {
            return Result.failure(
                IllegalArgumentException("Файл не является корректной резервной копией FORM Core (ошибка JSON)."),
            )
        } catch (_: IllegalArgumentException) {
            return Result.failure(
                IllegalArgumentException("Файл резервной копии повреждён или имеет неверный формат."),
            )
        }

        if (envelope.format != FormBackupEnvelope.FORMAT_ID) {
            return Result.failure(
                IllegalArgumentException("Неподдерживаемый формат файла резервной копии: ${envelope.format}."),
            )
        }
        if (envelope.backupVersion !in 1..FormBackupEnvelope.BACKUP_FORMAT_VERSION) {
            return Result.failure(
                IllegalArgumentException(
                    "Версия формата резервной копии (${envelope.backupVersion}) не поддерживается. Обновите приложение.",
                ),
            )
        }
        if (envelope.dbSchemaVersion <= 0 || envelope.dbSchemaVersion > maxSupportedDbSchemaVersion) {
            return Result.failure(
                IllegalArgumentException(
                    "Резервная копия создана в более новой или некорректной версии базы данных (v${envelope.dbSchemaVersion}).",
                ),
            )
        }
        if (envelope.exportedAtMs < 0L) {
            return Result.failure(
                IllegalArgumentException("Некорректная метка времени экспорта в файле резервной копии."),
            )
        }

        val expectedChecksum = computePayloadSha256(envelope.payload)
        if (!envelope.sha256Checksum.equals(expectedChecksum, ignoreCase = true)) {
            return Result.failure(
                IllegalArgumentException("Контрольная сумма SHA-256 не совпадает — файл повреждён или изменён."),
            )
        }

        val payloadError = validatePayload(envelope.payload)
        if (payloadError != null) {
            return Result.failure(
                IllegalArgumentException("Резервная копия содержит повреждённые данные: $payloadError"),
            )
        }

        val payload = envelope.payload
        val summary = BackupInspectionSummary(
            exportedAtMs = envelope.exportedAtMs,
            dbSchemaVersion = envelope.dbSchemaVersion,
            workoutSessionsCount = payload.workoutSessions.size,
            sportSessionsCount = payload.sportSessions.size,
            programsCount = payload.workoutPrograms.size,
            measurementsCount = payload.bodyMeasurements.size,
            checkinsCount = payload.wellbeingCheckins.size,
            customExercisesCount = payload.customExercises.size,
            hasActiveDraft = payload.activeDraft != null,
        )
        return Result.success(ValidatedBackup(envelope = envelope, summary = summary))
    }

    private fun validatePayload(payload: FormBackupPayload): String? {
        payload.userProfile?.let { p ->
            if (p.age < 0 || p.heightCm < 0 || !p.weightKg.isFinite() || p.weightKg < 0.0 || p.streakDays < 0) {
                return "некорректные параметры профиля"
            }
        }
        payload.userParameters?.let { params ->
            if (params.daysPerWeek < 0 || params.durationMinutes < 0) {
                return "некорректные тренировочные параметры"
            }
        }
        payload.equipmentList.forEach { eq ->
            if (eq.name.isBlank()) return "пустое название инвентаря"
            val optWeights = listOf(eq.minWeightKg, eq.maxWeightKg, eq.weightStepKg, eq.singleDumbbellWeightKg)
            if (optWeights.any { w -> w != null && (!w.isFinite() || w < 0.0) }) {
                return "некорректный вес инвентаря «${eq.name}»"
            }
        }
        payload.workoutPrograms.forEach { prog ->
            if (prog.id.isBlank() || prog.name.isBlank() || prog.daysPerWeek < 0) {
                return "некорректная структура программы тренировок"
            }
        }
        fun validateSession(session: WorkoutSession, label: String): String? {
            if (session.id.isBlank() || session.date.isBlank() || session.durationMinutes < 0 ||
                session.completedSets < 0 || !session.totalVolumeKg.isFinite() || session.totalVolumeKg < 0.0
            ) {
                return "некорректные поля $label"
            }
            session.exercises.forEach { ex ->
                if (ex.id.isBlank() || ex.name.isBlank()) {
                    return "упражнение без идентификатора или названия в $label"
                }
                ex.sets.forEach { set ->
                    val w = set.weightKg
                    if (set.setNumber < 1 || set.reps < 0 || (w != null && (!w.isFinite() || w < 0.0))) {
                        return "некорректный подход в упражнении «${ex.name}»"
                    }
                    if (!SetEffortMath.isValidRir(set.rir) || !SetEffortMath.isValidRpe(set.rpe)) {
                        return "некорректный RIR/RPE подхода в упражнении «${ex.name}»"
                    }
                }
            }
            return null
        }
        payload.workoutSessions.forEach { session ->
            validateSession(session, "сессии тренировки")?.let { return it }
        }
        payload.activeDraft?.let { draft ->
            validateSession(draft, "активного черновика")?.let { return it }
        }
        payload.activeRestTimer?.let { timer ->
            if (timer.totalSeconds <= 0) {
                return "некорректное время таймера отдыха"
            }
        }
        payload.sportSessions.forEach { sport ->
            if (sport.id.isBlank() || sport.date.isBlank() || sport.plannedDurationMinutes < 0) {
                return "некорректная спортивная сессия"
            }
        }
        payload.wellbeingCheckins.forEach { checkin ->
            if (checkin.id.isBlank() || checkin.date.isBlank()) {
                return "некорректный чек-ин самочувствия"
            }
            val sleep = checkin.sleepHours
            if (sleep != null && (!sleep.isFinite() || sleep < 0.0)) {
                return "некорректное время сна в чек-ине"
            }
        }
        payload.bodyMeasurements.forEach { bm ->
            if (bm.id.isBlank() || bm.date.isBlank()) {
                return "некорректный замер тела"
            }
            val fields = listOf(bm.weightKg, bm.waistCm, bm.chestCm, bm.armCm, bm.thighCm)
            if (fields.any { v -> v != null && (!v.isFinite() || v <= 0.0) }) {
                return "некорректные числовые значения замера тела"
            }
        }
        payload.adaptiveHistory.forEach { entry ->
            if (entry.id.isBlank() || entry.recommendationId.isBlank()) {
                return "некорректная запись истории адаптации"
            }
        }
        payload.customExercises.forEach { ex ->
            if (ex.id.isBlank() || ex.name.isBlank() || ex.defaultSets < 0 || ex.defaultReps < 0 ||
                !ex.defaultWeight.isFinite() || ex.defaultWeight < 0.0
            ) {
                return "некорректное пользовательское упражнение"
            }
        }
        val settings = payload.appSettings
        if (!settings.compoundWeightStepKg.isFinite() || settings.compoundWeightStepKg <= 0.0 ||
            !settings.isolationWeightStepKg.isFinite() || settings.isolationWeightStepKg <= 0.0 ||
            settings.defaultRestSeconds < 0 || settings.refreshRateHz < 0
        ) {
            return "некорректные настройки приложения"
        }
        return null
    }

    internal fun computePayloadSha256(payload: FormBackupPayload): String {
        val canonicalString = canonicalJson.encodeToString(payload)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonicalString.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString(separator = "") { byte -> "%02x".format(byte) }
    }
}
