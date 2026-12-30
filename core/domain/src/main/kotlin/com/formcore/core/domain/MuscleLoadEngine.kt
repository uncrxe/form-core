package com.formcore.core.domain

import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MuscleLoadHistoryItem
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStage
import com.formcore.core.model.MuscleRecoveryStatus
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class MuscleParticipationResult(
    val isPrimary: Boolean,
    val isSecondary: Boolean,
    val normPrimary: MuscleGroup?,
    val normSecondaries: List<MuscleGroup>,
)

data class MuscleTintRgba(
    val r: Int,
    val g: Int,
    val b: Int,
    val alpha: Float,
)

enum class MuscleLoadLevel {
    REST,
    LIGHT,
    MODERATE,
    OPTIMAL,
    HIGH,
    MAXIMUM,
    OVERLOAD,
}

enum class MuscleStateTone {
    NEUTRAL,
    MINT,
    POSITIVE,
    AMBER,
    ORANGE,
    DANGER,
}

data class MuscleExtendedStateInfo(
    val stateLabel: String,
    val tone: MuscleStateTone,
    val recommendation: String,
    val humorousStatus: String?,
    val displayStatus: String,
)

data class MuscleSymmetrySummary(
    val leftPercent: Double,
    val rightPercent: Double,
    val leftTonnageKg: Int,
    val rightTonnageKg: Int,
    val diffPercentText: String,
    val isMeasured: Boolean = false,
)

data class EffectiveMuscleRecovery(
    val stage: MuscleRecoveryStage,
    val progress: Float,
    val percent: Int,
)

object MuscleLoadEngine {

    /**
     * Effective tonnage (kg) corresponding to 75% muscle load on the anatomy scale.
     * Adjust this single constant to tune load percentage sensitivity globally.
     */
    const val MUSCLE_LOAD_SATURATION_KG: Double = 8000.0

    /** Multiplier applied to (effectiveTonnageKg / MUSCLE_LOAD_SATURATION_KG). */
    const val MUSCLE_LOAD_SCALE_FACTOR: Double = 75.0

    /**
     * Upper load threshold (%) at which the atlas mint tint saturates.
     * Values above this threshold render identically to the threshold to avoid sharp jumps.
     */
    const val MUSCLE_COLOR_SATURATION_PERCENT: Int = 150

    /**
     * Computes unclamped muscle load percentage:
     *   effectiveTonnageKg / MUSCLE_LOAD_SATURATION_KG * MUSCLE_LOAD_SCALE_FACTOR
     * Returns 0.0 when hasData is false or effectiveTonnageKg <= 0.
     */
    fun calculateLoadPercent(effectiveTonnageKg: Double, hasData: Boolean = true): Double {
        if (!hasData || !effectiveTonnageKg.isFinite() || effectiveTonnageKg <= 0.0) return 0.0
        return (effectiveTonnageKg / MUSCLE_LOAD_SATURATION_KG) * MUSCLE_LOAD_SCALE_FACTOR
    }

    /**
     * Formats an unclamped muscle load percentage using comma decimal separator,
     * trimming trailing ".0" (e.g. 37.5 -> "37,5%", 150.0 -> "150%", 0.0 -> "0%").
     */
    fun formatLoadPercent(percent: Double): String {
        if (!percent.isFinite() || percent <= 0.0) return "0%"
        val rounded = BigDecimal.valueOf(percent)
            .setScale(1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
        val text = if (rounded.scale() <= 0) {
            rounded.toBigInteger().toString()
        } else {
            rounded.toPlainString().replace('.', ',')
        }
        return "$text%"
    }

    private val EMBEDDED_ID_TS_REGEX = Regex("""(?:session|sport)[_-](\d{12,14})""")
    private val TIME_HH_MM_REGEX = Regex("""^\d{1,2}:\d{2}""")

    private val PARENT_MAP: Map<MuscleGroup, MuscleGroup> = mapOf(
        MuscleGroup.CHEST_UPPER to MuscleGroup.CHEST,
        MuscleGroup.CHEST_MID to MuscleGroup.CHEST,
        MuscleGroup.CHEST_LOWER to MuscleGroup.CHEST,
        MuscleGroup.FRONT_DELTS to MuscleGroup.SHOULDERS,
        MuscleGroup.SIDE_DELTS to MuscleGroup.SHOULDERS,
        MuscleGroup.REAR_DELTS to MuscleGroup.SHOULDERS,
        MuscleGroup.REAR_DELTS_CAMEL to MuscleGroup.SHOULDERS,
        MuscleGroup.BRACHIALIS to MuscleGroup.BICEPS,
        MuscleGroup.TRAPS_UPPER to MuscleGroup.TRAPS,
        MuscleGroup.TRAPS_MID to MuscleGroup.TRAPS,
        MuscleGroup.TRAPS_LOWER to MuscleGroup.TRAPS,
        MuscleGroup.RHOMBOIDS to MuscleGroup.TRAPS,
        MuscleGroup.QUADS_RECTUS to MuscleGroup.QUADS,
        MuscleGroup.QUADS_LATERALIS to MuscleGroup.QUADS,
        MuscleGroup.QUADS_MEDIALIS to MuscleGroup.QUADS,
        MuscleGroup.TIBIALIS to MuscleGroup.CALVES,
    )

    private val CHILDREN_MAP: Map<MuscleGroup, List<MuscleGroup>> = mapOf(
        MuscleGroup.CHEST to listOf(MuscleGroup.CHEST_MID, MuscleGroup.CHEST_UPPER, MuscleGroup.CHEST_LOWER),
        MuscleGroup.SHOULDERS to listOf(
            MuscleGroup.FRONT_DELTS,
            MuscleGroup.SIDE_DELTS,
            MuscleGroup.REAR_DELTS,
            MuscleGroup.REAR_DELTS_CAMEL,
        ),
        MuscleGroup.BICEPS to listOf(MuscleGroup.BRACHIALIS),
        MuscleGroup.TRAPS to listOf(
            MuscleGroup.TRAPS_UPPER,
            MuscleGroup.TRAPS_MID,
            MuscleGroup.TRAPS_LOWER,
            MuscleGroup.RHOMBOIDS,
        ),
        MuscleGroup.QUADS to listOf(
            MuscleGroup.QUADS_RECTUS,
            MuscleGroup.QUADS_LATERALIS,
            MuscleGroup.QUADS_MEDIALIS,
        ),
        MuscleGroup.CALVES to listOf(MuscleGroup.TIBIALIS),
    )

    private val HUMOROUS_STATUSES_OVER_150: List<String> = listOf(
        "Просит отпуск",
        "Ей конец",
        "Кто это разрешил?",
        "Слишком много энтузиазма",
        "Вышла из чата",
        "Работает за троих",
        "Пора остановиться",
        "Она не подписывалась",
        "Режим выживания",
        "Тренер, это законно?",
        "Мышца в шоке",
        "Отправьте её отдыхать",
        "SOS! Требуется диван",
        "Где огнетушитель?",
        "Молит о пощаде",
        "Просит анестезию",
        "Лимит исчерпан",
        "Ушла на больничный",
        "Парашют раскрыт",
        "Работа на пределе",
    )

    private val SHORT_MONTHS_RU = listOf(
        "янв", "фев", "мар", "апр", "мая", "июн",
        "июл", "авг", "сен", "окт", "ноя", "дек",
    )

    fun resolveSessionTimestampMs(
        completedAt: Long?,
        occurredAtEpochMs: Long? = null,
        endTimestamp: Long? = null,
        startTimestamp: Long? = null,
        id: String? = null,
        endTime: String? = null,
        startTime: String? = null,
        date: String? = null,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long? {
        if (occurredAtEpochMs != null && occurredAtEpochMs > 0L) return occurredAtEpochMs
        if (completedAt != null && completedAt > 0L) return completedAt
        if (endTimestamp != null && endTimestamp > 0L) return endTimestamp
        if (startTimestamp != null && startTimestamp > 0L) return startTimestamp

        if (!id.isNullOrBlank()) {
            val match = EMBEDDED_ID_TS_REGEX.find(id)
            val idTs = match?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (idTs != null && idTs > 0L) return idTs
        }

        val timeStr = endTime?.takeIf { it.isNotBlank() } ?: startTime?.takeIf { it.isNotBlank() }
        if (timeStr != null && TIME_HH_MM_REGEX.containsMatchIn(timeStr)) {
            val parts = timeStr.split(":")
            val hh = parts.getOrNull(0)?.toIntOrNull()
            val mm = parts.getOrNull(1)?.take(2)?.toIntOrNull()
            val localDate = DateUtils.parseIsoDateLocal(date)
            if (localDate != null && hh != null && mm != null && hh in 0..23 && mm in 0..59) {
                return localDate.atTime(hh, mm).atZone(zoneId).toInstant().toEpochMilli()
            }
        }

        val localDate = DateUtils.parseIsoDateLocal(date) ?: return null
        return localDate.atTime(12, 0).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun isSessionAfterReset(
        completedAt: Long?,
        id: String?,
        endTime: String?,
        startTime: String?,
        date: String?,
        resetTimeMs: Long?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        occurredAtEpochMs: Long? = null,
        endTimestamp: Long? = null,
        startTimestamp: Long? = null,
    ): Boolean {
        if (resetTimeMs == null || resetTimeMs <= 0L) return true

        val explicitTs = when {
            occurredAtEpochMs != null && occurredAtEpochMs > 0L -> occurredAtEpochMs
            completedAt != null && completedAt > 0L -> completedAt
            endTimestamp != null && endTimestamp > 0L -> endTimestamp
            startTimestamp != null && startTimestamp > 0L -> startTimestamp
            else -> null
        }
        if (explicitTs != null) {
            return explicitTs >= resetTimeMs
        }

        if (!id.isNullOrBlank()) {
            val match = EMBEDDED_ID_TS_REGEX.find(id)
            val idTs = match?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (idTs != null && idTs > 0L) {
                return idTs >= resetTimeMs
            }
        }

        val timeStr = endTime?.takeIf { it.isNotBlank() } ?: startTime?.takeIf { it.isNotBlank() }
        if (timeStr != null && TIME_HH_MM_REGEX.containsMatchIn(timeStr)) {
            val parts = timeStr.split(":")
            val hh = parts.getOrNull(0)?.toIntOrNull()
            val mm = parts.getOrNull(1)?.take(2)?.toIntOrNull()
            val localDate = DateUtils.parseIsoDateLocal(date)
            if (localDate != null && hh != null && mm != null && hh in 0..23 && mm in 0..59) {
                val epochMs = localDate.atTime(hh, mm).atZone(zoneId).toInstant().toEpochMilli()
                return epochMs >= resetTimeMs
            }
        }

        val sessionDate = date?.take(10).orEmpty()
        if (sessionDate.isEmpty()) return false
        val resetIso = DateUtils.formatLocalIsoDate(
            Instant.ofEpochMilli(resetTimeMs).atZone(zoneId).toLocalDate(),
        )
        return when {
            sessionDate > resetIso -> true
            sessionDate < resetIso -> false
            else -> false
        }
    }

    fun resolveSessionBodyWeightKg(
        session: WorkoutSession,
        fallbackActiveBodyWeightKg: Double?,
    ): Double? {
        val snapshot = session.bodyWeightKgAtWorkout
        if (snapshot != null) {
            return if (snapshot.isFinite() && snapshot > 0.0) snapshot else null
        }
        if (session.status != WorkoutSessionStatus.COMPLETED) {
            val active = fallbackActiveBodyWeightKg
            return if (active != null && active.isFinite() && active > 0.0) active else null
        }
        return null
    }

    fun resolveExerciseIsBodyweight(
        exercise: WorkoutExercise,
        customExercises: List<ExerciseLibraryItem>,
    ): Boolean {
        if (exercise.isBodyweight) return true
        val catalogItem = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            customExercises = customExercises,
            preferredPrimaryMuscle = exercise.targetMuscle.rawKey,
        )
        return catalogItem?.isBodyweight == true
    }

    fun resolveMuscleParticipation(
        muscle: MuscleGroup,
        exercise: WorkoutExercise,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): MuscleParticipationResult {
        val catalogItem = UnifiedExerciseCatalog.findExerciseInUnifiedCatalog(
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            customExercises = customExercises,
            preferredPrimaryMuscle = exercise.targetMuscle.rawKey,
        )

        val normPrimary = MuscleNormalizer.normalizeMuscleKeyPure(exercise.targetMuscle)
            ?: catalogItem?.primaryMuscle
        val normSecondaries = if (exercise.secondaryMuscles.isNotEmpty()) {
            MuscleNormalizer.normalizeMuscleListPure(exercise.secondaryMuscles)
        } else {
            catalogItem?.secondaryMuscles.orEmpty()
        }

        val targetNorm = MuscleNormalizer.normalizeMuscleKeyPure(muscle) ?: muscle
        var isPrimary = normPrimary == targetNorm ||
            (isRearDelt(targetNorm) && normPrimary != null && isRearDelt(normPrimary))
        var isSecondary = normSecondaries.contains(targetNorm) ||
            (isRearDelt(targetNorm) && normSecondaries.any(::isRearDelt))

        if (!isPrimary && !isSecondary) {
            val exNameLow = exercise.name.trim().lowercase().replace('ё', 'е')
            val key = targetNorm.rawKey
            val primKey = normPrimary?.rawKey

            if (targetNorm == MuscleGroup.CHEST &&
                (primKey?.startsWith("chest") == true || normSecondaries.any { it.rawKey.startsWith("chest") })
            ) {
                if (primKey?.startsWith("chest") == true) isPrimary = true else isSecondary = true
            } else if (normPrimary == MuscleGroup.CHEST || normSecondaries.contains(MuscleGroup.CHEST)) {
                val isPrim = normPrimary == MuscleGroup.CHEST
                when {
                    targetNorm == MuscleGroup.CHEST_UPPER &&
                        (exNameLow.contains("наклон") || exNameLow.contains("вверх") || exNameLow.contains("incline")) -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }

                    targetNorm == MuscleGroup.CHEST_MID &&
                        (exNameLow.contains("лежа") || exNameLow.contains("отжимания") || exNameLow.contains("кроссовер")) -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }

                    targetNorm == MuscleGroup.CHEST_LOWER &&
                        (exNameLow.contains("брусь") || exNameLow.contains("dips") || exNameLow.contains("вниз")) -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }

                    key.startsWith("chest_") -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }
                }
            } else if (targetNorm == MuscleGroup.SHOULDERS &&
                (primKey?.endsWith("_delts") == true || normPrimary == MuscleGroup.REAR_DELTS_CAMEL ||
                    normSecondaries.any { it.rawKey.endsWith("_delts") || it == MuscleGroup.REAR_DELTS_CAMEL })
            ) {
                if (primKey?.endsWith("_delts") == true || normPrimary == MuscleGroup.REAR_DELTS_CAMEL) {
                    isPrimary = true
                } else {
                    isSecondary = true
                }
            } else if (
                (normPrimary == MuscleGroup.SHOULDERS || normSecondaries.contains(MuscleGroup.SHOULDERS)) &&
                !(
                    normPrimary?.rawKey?.endsWith("_delts") == true ||
                        normPrimary == MuscleGroup.REAR_DELTS_CAMEL ||
                        normSecondaries.any { it.rawKey.endsWith("_delts") || it == MuscleGroup.REAR_DELTS_CAMEL }
                    )
            ) {
                val isPrim = normPrimary == MuscleGroup.SHOULDERS
                val isRearName = exNameLow.contains("задн") ||
                    exNameLow.contains("face pull") ||
                    exNameLow.contains("лицу") ||
                    exNameLow.contains("в наклоне") ||
                    exNameLow.contains("обратн") ||
                    exNameLow.contains("rear")
                val isSideName = !isRearName && (
                    exNameLow.contains("мах") ||
                        exNameLow.contains("сторон") ||
                        exNameLow.contains("боков") ||
                        exNameLow.contains("латерал") ||
                        exNameLow.contains("подбородк") ||
                        exNameLow.contains("отведени") ||
                        exNameLow.contains("lateral")
                    )
                val isFrontName = !isRearName && (
                    exNameLow.contains("перед") ||
                        exNameLow.contains("армей") ||
                        exNameLow.contains("вверх") ||
                        exNameLow.contains("арнольд") ||
                        exNameLow.contains("жим") ||
                        exNameLow.contains("отжимани") ||
                        exNameLow.contains("толчок") ||
                        exNameLow.contains("швунг") ||
                        exNameLow.contains("press")
                    )
                val hasSpecificHeadCue = isRearName || isSideName || isFrontName

                when {
                    targetNorm == MuscleGroup.FRONT_DELTS && (isFrontName || !hasSpecificHeadCue) -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }

                    targetNorm == MuscleGroup.SIDE_DELTS &&
                        (isSideName || exNameLow.contains("арнольд") || (isPrim && !hasSpecificHeadCue)) -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }

                    targetNorm == MuscleGroup.SIDE_DELTS &&
                        isPrim &&
                        (exNameLow.contains("жим") || exNameLow.contains("press")) &&
                        !isRearName -> {
                        isSecondary = true
                    }

                    isRearDelt(targetNorm) && (isRearName || (isPrim && !hasSpecificHeadCue)) -> {
                        if (isPrim) isPrimary = true else isSecondary = true
                    }
                }
            } else if (targetNorm == MuscleGroup.TRAPS &&
                (primKey?.startsWith("traps_") == true || normPrimary == MuscleGroup.RHOMBOIDS ||
                    normSecondaries.any { it.rawKey.startsWith("traps_") || it == MuscleGroup.RHOMBOIDS })
            ) {
                if (primKey?.startsWith("traps_") == true || normPrimary == MuscleGroup.RHOMBOIDS) {
                    isPrimary = true
                } else {
                    isSecondary = true
                }
            } else if ((normPrimary == MuscleGroup.TRAPS || normSecondaries.contains(MuscleGroup.TRAPS)) &&
                (key.startsWith("traps_") || targetNorm == MuscleGroup.RHOMBOIDS)
            ) {
                if (normPrimary == MuscleGroup.TRAPS) isPrimary = true else isSecondary = true
            } else if (targetNorm == MuscleGroup.QUADS &&
                (primKey?.startsWith("quads_") == true || normSecondaries.any { it.rawKey.startsWith("quads_") })
            ) {
                if (primKey?.startsWith("quads_") == true) isPrimary = true else isSecondary = true
            } else if ((normPrimary == MuscleGroup.QUADS || normSecondaries.contains(MuscleGroup.QUADS)) &&
                key.startsWith("quads_")
            ) {
                if (normPrimary == MuscleGroup.QUADS) isPrimary = true else isSecondary = true
            }
        }

        return MuscleParticipationResult(
            isPrimary = isPrimary,
            isSecondary = isSecondary,
            normPrimary = normPrimary,
            normSecondaries = normSecondaries,
        )
    }

    fun calculateMuscleStats(
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        period: MusclePeriod = MusclePeriod.DAYS_7,
        resetTimeMs: Long? = null,
        today: LocalDate = LocalDate.now(),
        nowMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Map<MuscleGroup, MuscleLoadStats> {
        val todayIso = DateUtils.formatLocalIsoDate(today)

        val completedWorkoutsAll = workoutSessions.filter { s ->
            s.status == WorkoutSessionStatus.COMPLETED && isSessionAfterReset(
                completedAt = s.completedAt,
                id = s.id,
                endTime = s.endTime,
                startTime = s.startTime,
                date = s.date,
                resetTimeMs = resetTimeMs,
                zoneId = zoneId,
                occurredAtEpochMs = s.occurredAtEpochMs,
                endTimestamp = s.endTimestamp,
                startTimestamp = s.startTimestamp,
            )
        }
        val latestSessionDate = completedWorkoutsAll
            .maxByOrNull { it.date }
            ?.date
            ?: todayIso

        fun matchesPeriod(itemDate: String): Boolean {
            if (period == MusclePeriod.SESSION) return itemDate == latestSessionDate
            if (period == MusclePeriod.ALL) return true
            if (itemDate == todayIso) return true
            val daysDiff = DateUtils.getCalendarDaysAgo(itemDate, today) ?: return false
            return when (period) {
                MusclePeriod.DAYS_7 -> daysDiff in 0..7
                MusclePeriod.DAYS_30 -> daysDiff in 0..30
                MusclePeriod.DAYS_90 -> daysDiff in 0..90
                MusclePeriod.SESSION, MusclePeriod.ALL -> true
            }
        }

        val completedSessions = completedWorkoutsAll.filter { s ->
            matchesPeriod(s.date)
        }

        val completedSports = sportSessions.filter { sp ->
            sp.status == SportSessionStatus.COMPLETED &&
                matchesPeriod(sp.date) &&
                isSessionAfterReset(
                    completedAt = sp.completedAt,
                    id = sp.id,
                    endTime = null,
                    startTime = sp.startTime,
                    date = sp.date,
                    resetTimeMs = resetTimeMs,
                    zoneId = zoneId,
                    occurredAtEpochMs = sp.occurredAtEpochMs,
                )
        }

        val result = LinkedHashMap<MuscleGroup, MuscleLoadStats>(MuscleGroup.entries.size)
        val fallbackWeight = userProfile?.weightKg

        for (muscle in MuscleGroup.entries) {
            val def = MuscleDefinitions.of(muscle)

            var strengthVolume = 0.0
            var strengthHits = 0
            var totalSets = 0
            var latestLoadTimestampMs: Long? = null
            var latestLoadEffectiveKg = 0.0
            val distinctExercises = LinkedHashSet<String>()
            val historyWithTs = mutableListOf<Pair<Long, MuscleLoadHistoryItem>>()

            for (session in completedSessions) {
                var sessionMuscleVol = 0.0
                var sessionMuscleSets = 0
                val sessionBodyWeight = resolveSessionBodyWeightKg(session, fallbackWeight)

                for (ex in session.exercises) {
                    if (ex.skipped == true) continue
                    val participation = resolveMuscleParticipation(muscle, ex, customExercises)
                    if (!participation.isPrimary && !participation.isSecondary) continue

                    distinctExercises.add(ex.name)
                    val multiplier = if (participation.isPrimary) 1.0 else 0.45
                    val isBw = resolveExerciseIsBodyweight(ex, customExercises)

                    for (st in ex.sets) {
                        if (!CoreMath.isSetCompletedPure(st) || !CoreMath.isWorkingSet(st)) continue
                        totalSets++
                        sessionMuscleSets++
                        val load = CoreMath.calculateSetLoad(
                            isBodyweight = isBw,
                            weightKg = st.weightKg,
                            reps = st.reps,
                            userBodyWeightKg = sessionBodyWeight,
                        )
                        val vol = load.volumeKg * multiplier
                        strengthVolume += vol
                        sessionMuscleVol += vol
                    }
                }

                if (sessionMuscleSets > 0) {
                    strengthHits++
                    val sessionTs = resolveSessionTimestampMs(
                        completedAt = session.completedAt,
                        occurredAtEpochMs = session.occurredAtEpochMs,
                        endTimestamp = session.endTimestamp,
                        startTimestamp = session.startTimestamp,
                        id = session.id,
                        endTime = session.endTime,
                        startTime = session.startTime,
                        date = session.date,
                        zoneId = zoneId,
                    ) ?: 0L
                    if (sessionTs > 0L && (latestLoadTimestampMs == null || sessionTs > latestLoadTimestampMs)) {
                        latestLoadTimestampMs = sessionTs
                        latestLoadEffectiveKg = sessionMuscleVol
                    }
                    historyWithTs.add(
                        sessionTs to MuscleLoadHistoryItem(
                            date = session.date,
                            volumeKg = sessionMuscleVol.roundToInt(),
                            sets = sessionMuscleSets,
                            exerciseName = session.name,
                        ),
                    )
                }
            }

            var sportLoadPoints = 0.0
            var sportHits = 0

            for (sp in completedSports) {
                val spDef = SportDefinitions.of(sp.sportType)
                val targetNorm = canonicalKey(muscle)
                val isPrimary = spDef.primaryMuscles.any { canonicalKey(it) == targetNorm } ||
                    sp.manualMuscles.any { canonicalKey(it) == targetNorm }
                val isSecondary = !isPrimary && spDef.secondaryMuscles.any { canonicalKey(it) == targetNorm }

                if (isPrimary || isSecondary) {
                    sportHits++
                    val rawDuration = sp.actualDurationMinutes ?: sp.plannedDurationMinutes
                    val duration = if (rawDuration > 0) rawDuration else 45
                    val intensityMult = sp.rpe
                        ?.takeIf { it in 1..10 }
                        ?.let { rpe -> rpe / 4.0 }
                        ?: when (sp.intensity.name) {
                            "HIGH" -> 2.2
                            "MEDIUM" -> 1.5
                            else -> 1.0
                        }
                    val weight = if (isPrimary) 1.0 else 0.5
                    val points = duration * intensityMult * weight
                    sportLoadPoints += points
                    val sportEffectiveKg = points * 20.0
                    val sportTs = resolveSessionTimestampMs(
                        completedAt = sp.completedAt,
                        occurredAtEpochMs = sp.occurredAtEpochMs,
                        endTimestamp = null,
                        startTimestamp = null,
                        id = sp.id,
                        endTime = null,
                        startTime = sp.startTime,
                        date = sp.date,
                        zoneId = zoneId,
                    ) ?: 0L
                    if (sportTs > 0L && (latestLoadTimestampMs == null || sportTs > latestLoadTimestampMs)) {
                        latestLoadTimestampMs = sportTs
                        latestLoadEffectiveKg = sportEffectiveKg
                    }
                    historyWithTs.add(
                        sportTs to MuscleLoadHistoryItem(
                            date = sp.date,
                            volumeKg = sportEffectiveKg.roundToInt(),
                            sets = 1,
                            exerciseName = sp.title.ifBlank { spDef.nameRu },
                        ),
                    )
                }
            }

            val totalHits = strengthHits + sportHits
            val totalEffectiveKg = (strengthVolume + sportLoadPoints * 20.0).roundToInt()
            val hasRealData = totalHits > 0 && (totalSets > 0 || sportHits > 0)

            val sortedHistory = historyWithTs
                .sortedWith(
                    compareByDescending<Pair<Long, MuscleLoadHistoryItem>> { it.second.date }
                        .thenByDescending { it.first },
                )
                .map { it.second }

            val rawPercent: Double
            val effectivePercent: Int
            val recoveryDays: Int?
            val recoveryTime: String?
            val status: MuscleRecoveryStatus
            val finalTonnage: Int
            val finalHits: Int
            val recoveryProgress: Float
            val recoveryStage: MuscleRecoveryStage
            val recoveryDurationMs: Long
            val remainingRecoveryMs: Long

            if (hasRealData) {
                rawPercent = calculateLoadPercent(
                    effectiveTonnageKg = totalEffectiveKg.toDouble(),
                    hasData = true,
                )
                effectivePercent = rawPercent.roundToInt()
                finalTonnage = totalEffectiveKg
                finalHits = totalHits

                val baseHours = def.recoveryHours
                val recoveryBasisKg = if (latestLoadEffectiveKg > 0.0) {
                    latestLoadEffectiveKg.roundToInt()
                } else {
                    totalEffectiveKg
                }
                val volumeMultiplier = when {
                    recoveryBasisKg > 6000 -> 1.25
                    recoveryBasisKg > 3000 -> 1.1
                    recoveryBasisKg < 1200 -> 0.75
                    else -> 1.0
                }
                val totalNeededHours = if (baseHours > 0) {
                    (baseHours * volumeMultiplier).roundToInt().coerceAtLeast(1)
                } else {
                    0
                }
                recoveryDurationMs = totalNeededHours.toLong() * 3_600_000L

                val fallbackDateTs = sortedHistory.firstOrNull()?.date?.let { dateStr ->
                    DateUtils.parseIsoDateLocal(dateStr)
                        ?.atTime(12, 0)
                        ?.atZone(zoneId)
                        ?.toInstant()
                        ?.toEpochMilli()
                }
                val effectiveLastLoadMs = latestLoadTimestampMs ?: fallbackDateTs
                val recoveryState = MuscleRecoveryCalculator.calculateProgress(
                    lastLoadTimestampMs = effectiveLastLoadMs,
                    currentTimeMs = nowMs,
                    recoveryDurationMs = recoveryDurationMs,
                )

                recoveryProgress = recoveryState.progress
                recoveryStage = recoveryState.stage
                remainingRecoveryMs = recoveryState.remainingMs
                recoveryDays = MuscleRecoveryCalculator.remainingDaysCeil(recoveryState)
                recoveryTime = MuscleRecoveryCalculator.formatRemainingTimeRu(recoveryState)
                status = MuscleRecoveryCalculator.toLegacyStatus(recoveryState.stage)
                latestLoadTimestampMs = effectiveLastLoadMs
            } else {
                rawPercent = 0.0
                effectivePercent = 0
                finalTonnage = 0
                finalHits = 0
                recoveryDays = null
                recoveryTime = null
                status = MuscleRecoveryStatus.RECOVERED
                recoveryProgress = 1f
                recoveryStage = MuscleRecoveryStage.UNTRAINED
                recoveryDurationMs = def.recoveryHours.coerceAtLeast(0).toLong() * 3_600_000L
                remainingRecoveryMs = 0L
                latestLoadTimestampMs = null
            }

            result[muscle] = MuscleLoadStats(
                muscle = muscle,
                nameRu = def.nameRu,
                percent = effectivePercent,
                weeklyTonnageKg = finalTonnage,
                recentWorkoutsCount = finalHits,
                exerciseCount = if (hasRealData) distinctExercises.size else 0,
                setsCount = if (hasRealData) totalSets else 0,
                recoveryDays = recoveryDays,
                recoveryTime = recoveryTime,
                status = status,
                history = sortedHistory,
                hasData = hasRealData,
                recoveryProgress = recoveryProgress,
                recoveryStage = recoveryStage,
                lastLoadTimestampMs = latestLoadTimestampMs,
                recoveryDurationMs = recoveryDurationMs,
                remainingRecoveryMs = remainingRecoveryMs,
                rawPercent = rawPercent,
            )
        }

        return result
    }

    fun getEffectiveMusclePercent(
        muscleKey: MuscleGroup?,
        stats: Map<MuscleGroup, MuscleLoadStats>,
    ): Int {
        if (muscleKey == null) return 0
        val canon = canonicalKey(muscleKey)
        var maxVal = max(stats[muscleKey]?.percent ?: 0, stats[canon]?.percent ?: 0)

        if (isRearDelt(muscleKey)) {
            maxVal = max(maxVal, stats[MuscleGroup.REAR_DELTS]?.percent ?: 0)
            maxVal = max(maxVal, stats[MuscleGroup.REAR_DELTS_CAMEL]?.percent ?: 0)
        }

        // 1. Generic Parent -> Child fallback ONLY when NO sibling sub-head carries direct load
        val parentKey = PARENT_MAP[muscleKey] ?: PARENT_MAP[canon]
        val parentPct = if (parentKey != null) (stats[parentKey]?.percent ?: 0) else 0
        if (parentKey != null && parentPct > 0) {
            val siblings = CHILDREN_MAP[parentKey].orEmpty()
            val hasSpecificChildLoad = siblings.any { sibling -> (stats[sibling]?.percent ?: 0) > 0 }
            if (!hasSpecificChildLoad) {
                maxVal = max(maxVal, parentPct)
            }
        }

        // 2. Children rollup (Child -> Parent when querying generic parent group)
        val children = CHILDREN_MAP[muscleKey] ?: CHILDREN_MAP[canon]
        children?.forEach { child ->
            maxVal = max(maxVal, stats[child]?.percent ?: 0)
        }

        return maxVal
    }

    fun getEffectiveMusclePercent(
        rawMuscleKey: String?,
        stats: Map<MuscleGroup, MuscleLoadStats>,
    ): Int {
        if (rawMuscleKey.isNullOrBlank() || rawMuscleKey == "background") return 0
        val parsed = MuscleGroup.fromRaw(rawMuscleKey)
            ?: MuscleNormalizer.normalizeMuscleKeyPure(rawMuscleKey)
            ?: return 0
        return getEffectiveMusclePercent(parsed, stats)
    }

    fun getEffectiveMuscleRecovery(
        muscleKey: MuscleGroup?,
        stats: Map<MuscleGroup, MuscleLoadStats>,
    ): EffectiveMuscleRecovery {
        if (muscleKey == null) {
            return EffectiveMuscleRecovery(
                stage = MuscleRecoveryStage.UNTRAINED,
                progress = 1f,
                percent = 0,
            )
        }
        val canon = canonicalKey(muscleKey)
        val candidates = mutableListOf<MuscleLoadStats>()

        fun collectIfActive(stat: MuscleLoadStats?) {
            if (stat != null && stat.hasData) {
                candidates.add(stat)
            }
        }

        collectIfActive(stats[muscleKey])
        if (canon != muscleKey) collectIfActive(stats[canon])
        if (isRearDelt(muscleKey)) {
            collectIfActive(stats[MuscleGroup.REAR_DELTS])
            collectIfActive(stats[MuscleGroup.REAR_DELTS_CAMEL])
        }

        // Parent -> Child fallback ONLY when NO sibling sub-head carries direct load
        val parentKey = PARENT_MAP[muscleKey] ?: PARENT_MAP[canon]
        val parentStat = parentKey?.let { stats[it] }
        if (parentKey != null && parentStat != null && parentStat.hasData) {
            val siblings = CHILDREN_MAP[parentKey].orEmpty()
            val hasSpecificChildLoad = siblings.any { sibling -> stats[sibling]?.hasData == true }
            if (!hasSpecificChildLoad) {
                candidates.add(parentStat)
            }
        }

        // Child -> Parent rollup when querying a generic parent group
        val children = CHILDREN_MAP[muscleKey] ?: CHILDREN_MAP[canon]
        children?.forEach { child ->
            collectIfActive(stats[child])
        }

        if (candidates.isEmpty()) {
            return EffectiveMuscleRecovery(
                stage = MuscleRecoveryStage.UNTRAINED,
                progress = 1f,
                percent = 0,
            )
        }

        // Choose the most-fatigued active state (lowest progress, tie-broken by highest load percent)
        val chosen = candidates.minWith(
            compareBy<MuscleLoadStats> { it.recoveryProgress }
                .thenByDescending { it.percent },
        )
        val maxPct = candidates.maxOf { it.percent }
        return EffectiveMuscleRecovery(
            stage = chosen.recoveryStage,
            progress = chosen.recoveryProgress,
            percent = maxPct,
        )
    }

    fun getEffectiveMuscleRecoveryTintArgb(
        muscleKey: MuscleGroup,
        stats: Map<MuscleGroup, MuscleLoadStats>,
    ): Int? {
        val eff = getEffectiveMuscleRecovery(muscleKey, stats)
        return MuscleRecoveryCalculator.getRecoveryColorPackedArgb(
            stage = eff.stage,
            progress = eff.progress,
            loadPercent = eff.percent,
        )
    }

    fun getEffectiveMuscleTintArgb(
        muscleKey: MuscleGroup,
        stats: Map<MuscleGroup, MuscleLoadStats>,
    ): Int? = getMuscleColorPackedArgb(getEffectiveMusclePercent(muscleKey, stats))

    fun getMuscleColorPackedArgb(percent: Int): Int? {
        val tint = getMuscleColorRgbAlpha(percent) ?: return null
        val alphaInt = (tint.alpha * 255f).roundToInt().coerceIn(0, 255)
        if (alphaInt <= 0) return null
        return (alphaInt shl 24) or
            ((tint.r and 0xFF) shl 16) or
            ((tint.g and 0xFF) shl 8) or
            (tint.b and 0xFF)
    }

    /**
     * FORM Core muted load-based Mint Accent scale derived strictly from existing design-system tokens:
     *   - Mint Accent (MintDarkPrimary): #00FFA3 (0, 255, 163)
     *   - Neutral Gray (textSecondary):  #9CA3AF (156, 163, 175)
     * Attenuates saturation and lightness so active muscles stay calm and never look neon on #000,
     * preserving contour contrast and shading across both front and back projections:
     * - 0%: null (renders neutral gray from atlas_master.png)
     * - 1..25% (low): alpha 0.25..0.35, low saturation muted mint
     * - 26..75% (mid): alpha 0.35..0.65, medium saturation muted mint
     * - 76..MUSCLE_COLOR_SATURATION_PERCENT (high): alpha 0.65..0.80, calm Mint Accent cap
     * - >MUSCLE_COLOR_SATURATION_PERCENT: identical to threshold (no jumps)
     */
    fun getMuscleColorRgbAlpha(percent: Int): MuscleTintRgba? {
        if (percent <= 0) return null
        val p = min(percent, MUSCLE_COLOR_SATURATION_PERCENT).toFloat()

        val mintWeight: Float
        val brightness: Float
        val alpha: Float

        when {
            p <= 25f -> {
                val k = p / 25f
                mintWeight = 0.32f + (0.44f - 0.32f) * k
                brightness = 0.56f + (0.60f - 0.56f) * k
                alpha = 0.25f + (0.35f - 0.25f) * k
            }

            p <= 75f -> {
                val k = (p - 25f) / 50f
                mintWeight = 0.44f + (0.64f - 0.44f) * k
                brightness = 0.60f + (0.68f - 0.60f) * k
                alpha = 0.35f + (0.65f - 0.35f) * k
            }

            else -> {
                val span = (MUSCLE_COLOR_SATURATION_PERCENT - 75f).coerceAtLeast(1f)
                val k = ((p - 75f) / span).coerceIn(0f, 1f)
                mintWeight = 0.64f + (0.74f - 0.64f) * k
                brightness = 0.68f + (0.72f - 0.68f) * k
                alpha = 0.65f + (0.80f - 0.65f) * k
            }
        }

        // Mix Mint Accent (#00FFA3) with neutral gray (#9CA3AF) and reduce lightness to avoid neon glare
        val neutralWeight = 1f - mintWeight
        val tintR = ((0f * mintWeight + 156f * neutralWeight) * brightness).roundToInt().coerceIn(0, 255)
        val tintG = ((255f * mintWeight + 163f * neutralWeight) * brightness).roundToInt().coerceIn(0, 255)
        val tintB = ((163f * mintWeight + 175f * neutralWeight) * brightness).roundToInt().coerceIn(0, 255)

        return MuscleTintRgba(r = tintR, g = tintG, b = tintB, alpha = alpha)
    }

    fun getLoadLevel(percent: Int): MuscleLoadLevel = when {
        percent <= 0 -> MuscleLoadLevel.REST
        percent <= 25 -> MuscleLoadLevel.LIGHT
        percent <= 50 -> MuscleLoadLevel.MODERATE
        percent <= 75 -> MuscleLoadLevel.OPTIMAL
        percent <= 100 -> MuscleLoadLevel.HIGH
        percent <= 150 -> MuscleLoadLevel.MAXIMUM
        else -> MuscleLoadLevel.OVERLOAD
    }

    fun getHumorousStatus(muscleKey: String, percent: Int): String {
        var hash = 0
        for (ch in muscleKey) {
            hash = (hash shl 5) - hash + ch.code
        }
        val index = abs((hash + (percent * 10.0).roundToInt()) % HUMOROUS_STATUSES_OVER_150.size)
        return HUMOROUS_STATUSES_OVER_150[index]
    }

    fun getExtendedMuscleStateAndRecommendation(
        percent: Int,
        status: MuscleRecoveryStatus,
        history: List<MuscleLoadHistoryItem>,
        muscleKey: MuscleGroup,
        hasData: Boolean = history.isNotEmpty() || percent > 0,
        recoveryProgress: Float = when (status) {
            MuscleRecoveryStatus.FATIGUED -> 0.2f
            MuscleRecoveryStatus.RECOVERING -> 0.65f
            MuscleRecoveryStatus.RECOVERED -> 1f
        },
    ): MuscleExtendedStateInfo {
        var stateLabel: String
        var tone: MuscleStateTone
        var recommendation: String

        when {
            !hasData || (percent == 0 && history.isEmpty()) -> {
                stateLabel = "Не задействована"
                tone = MuscleStateTone.NEUTRAL
                recommendation = "Мышца не задействована. Отличный кандидат для нагрузки."
            }

            percent > 140 -> {
                stateLabel = "Перегружена"
                tone = MuscleStateTone.DANGER
                recommendation = "Сегодня лучше не нагружать."
            }

            status == MuscleRecoveryStatus.FATIGUED -> {
                stateLabel = if (recoveryProgress < 0.25f) {
                    "Сильно утомлена"
                } else {
                    "Требует восстановления"
                }
                tone = if (recoveryProgress < 0.25f || percent > 120) {
                    MuscleStateTone.DANGER
                } else {
                    MuscleStateTone.ORANGE
                }
                recommendation = "Дай мышце отдохнуть до завершения восстановления."
            }

            status == MuscleRecoveryStatus.RECOVERING -> {
                stateLabel = "Восстанавливается"
                tone = MuscleStateTone.AMBER
                recommendation = "Восстановление в процессе. Лучше избегать пиковой нагрузки."
            }

            else -> {
                stateLabel = "Восстановлена"
                tone = MuscleStateTone.POSITIVE
                recommendation = "Мышца восстановлена и готова к новой тренировке."
            }
        }

        var humorousStatus: String? = null
        var displayStatus = stateLabel
        if (percent > 150) {
            humorousStatus = getHumorousStatus(muscleKey.rawKey, percent)
            displayStatus = humorousStatus
            recommendation = "Сегодня лучше не нагружать."
            tone = MuscleStateTone.DANGER
        }

        return MuscleExtendedStateInfo(
            stateLabel = stateLabel,
            tone = tone,
            recommendation = recommendation,
            humorousStatus = humorousStatus,
            displayStatus = displayStatus,
        )
    }

    fun getMuscleLastTrainedDate(
        muscleKey: MuscleGroup,
        stats: Map<MuscleGroup, MuscleLoadStats>,
        allSessions: List<WorkoutSession>,
        allSports: List<SportSession>,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): String? {
        val stat = stats[muscleKey]
        if (stat != null && stat.history.isNotEmpty()) {
            return stat.history[0].date
        }

        val sortedSessions = allSessions
            .filter { it.status == WorkoutSessionStatus.COMPLETED }
            .sortedByDescending { it.date }

        for (session in sortedSessions) {
            val touched = session.exercises.any { ex ->
                if (ex.skipped == true) return@any false
                val participation = resolveMuscleParticipation(muscleKey, ex, customExercises)
                participation.isPrimary || participation.isSecondary
            }
            if (touched) return session.date
        }

        val sortedSports = allSports
            .filter { it.status == SportSessionStatus.COMPLETED }
            .sortedByDescending { it.date }

        val targetCanon = canonicalKey(muscleKey)
        for (sp in sortedSports) {
            val spDef = SportDefinitions.of(sp.sportType)
            val hit = spDef.primaryMuscles.any { canonicalKey(it) == targetCanon } ||
                spDef.secondaryMuscles.any { canonicalKey(it) == targetCanon } ||
                sp.manualMuscles.any { canonicalKey(it) == targetCanon }
            if (hit) return sp.date
        }

        return null
    }

    fun calculateSymmetry(
        workoutSessions: List<WorkoutSession>,
        stats: Map<MuscleGroup, MuscleLoadStats>,
        userProfile: UserProfile?,
        period: MusclePeriod,
        resetTimeMs: Long?,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): MuscleSymmetrySummary {
        val todayIso = DateUtils.formatLocalIsoDate(today)
        val completedAfterReset = workoutSessions.filter { s ->
            s.status == WorkoutSessionStatus.COMPLETED && isSessionAfterReset(
                completedAt = s.completedAt,
                id = s.id,
                endTime = s.endTime,
                startTime = s.startTime,
                date = s.date,
                resetTimeMs = resetTimeMs,
                zoneId = zoneId,
                occurredAtEpochMs = s.occurredAtEpochMs,
                endTimestamp = s.endTimestamp,
                startTimestamp = s.startTimestamp,
            )
        }
        val latestSessionDate = completedAfterReset
            .maxByOrNull { it.date }
            ?.date
            ?: todayIso
        val completed = completedAfterReset.filter { s ->
            when (period) {
                MusclePeriod.SESSION -> s.date == latestSessionDate
                MusclePeriod.ALL -> true
                MusclePeriod.DAYS_7 -> (DateUtils.getCalendarDaysAgo(s.date, today) ?: -1L) in 0L..7L
                MusclePeriod.DAYS_30 -> (DateUtils.getCalendarDaysAgo(s.date, today) ?: -1L) in 0L..30L
                MusclePeriod.DAYS_90 -> (DateUtils.getCalendarDaysAgo(s.date, today) ?: -1L) in 0L..90L
            }
        }

        var totalTonnage = completed.sumOf { session ->
            val bw = resolveSessionBodyWeightKg(session, userProfile?.weightKg)
            if (session.exercises.isNotEmpty()) {
                CoreMath.calculateWorkoutMetrics(session.exercises, bw).totalVolumeKg
            } else {
                session.totalVolumeKg.roundToInt()
            }
        }
        if (totalTonnage == 0) {
            totalTonnage = stats.values.sumOf { it.weeklyTonnageKg }
        }
        if (totalTonnage <= 0) {
            return MuscleSymmetrySummary(
                leftPercent = 50.0,
                rightPercent = 50.0,
                leftTonnageKg = 0,
                rightTonnageKg = 0,
                diffPercentText = "0.0",
                isMeasured = false,
            )
        }

        // Current workout logs do not track separate left/right unilateral tonnage.
        // Never fabricate an artificial asymmetry percentage from bilateral volume.
        val leftTonnage = totalTonnage / 2
        val rightTonnage = totalTonnage - leftTonnage
        return MuscleSymmetrySummary(
            leftPercent = 50.0,
            rightPercent = 50.0,
            leftTonnageKg = leftTonnage,
            rightTonnageKg = rightTonnage,
            diffPercentText = "0.0",
            isMeasured = false,
        )
    }

    fun formatRussianRelativeDate(dateStr: String?, today: LocalDate = LocalDate.now()): String {
        if (dateStr.isNullOrBlank()) return "Нет записей"
        val parsed = DateUtils.parseIsoDateLocal(dateStr) ?: return dateStr
        return when (parsed) {
            today -> "Сегодня"
            today.minusDays(1) -> "Вчера"
            else -> "${parsed.dayOfMonth} ${SHORT_MONTHS_RU[parsed.monthValue - 1]} ${parsed.year}"
        }
    }

    private fun isRearDelt(muscle: MuscleGroup): Boolean =
        muscle == MuscleGroup.REAR_DELTS || muscle == MuscleGroup.REAR_DELTS_CAMEL

    private fun canonicalKey(muscle: MuscleGroup): MuscleGroup =
        if (muscle == MuscleGroup.REAR_DELTS_CAMEL) MuscleGroup.REAR_DELTS else muscle
}
