package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.ExerciseMovementType
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.math.BigDecimal
import java.math.RoundingMode
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DateTimeParseException
import java.util.Locale
import kotlin.math.round
import kotlin.math.roundToInt

enum class CsvImportFormat(val labelRu: String) {
    STRONG("Strong"),
    HEVY("Hevy"),
}

data class CsvImportResult(
    val format: CsvImportFormat,
    val addedWorkouts: Int,
    val addedSets: Int,
    val createdExercises: Int,
    val skippedRows: Int,
    val skippedDuplicates: Int,
)

data class CsvImportPlan(
    val format: CsvImportFormat,
    val sessionsToInsert: List<WorkoutSession>,
    val customExercisesToCreate: List<ExerciseLibraryItem>,
    val addedSets: Int,
    val skippedRows: Int,
    val skippedDuplicates: Int,
)

object CsvWorkoutImporter {
    const val MAX_CSV_CHARS = 10 * 1024 * 1024
    const val OTHER_CATEGORY_NAME_RU = "Прочее"
    const val LBS_TO_KG: Double = 0.45359237
    const val WEIGHT_DECIMAL_SCALE: Int = 2

    /** Rounds parsed or converted weights to 2 decimal places using HALF_UP. */
    internal fun roundWeightKg(value: Double): Double =
        BigDecimal.valueOf(value).setScale(WEIGHT_DECIMAL_SCALE, RoundingMode.HALF_UP).toDouble()

    /** Converts pounds to kilograms and rounds to 2 decimal places using HALF_UP. */
    internal fun convertLbsToKg(lbs: Double): Double =
        roundWeightKg(lbs * LBS_TO_KG)

    /**
     * MuscleGroup enum has no dedicated OTHER/GENERAL entry. To avoid altering anatomy rendering,
     * load, or recovery calculations, unmatched imported exercises use an existing MuscleGroup
     * fallback while keeping categoryKey = null and categoryNameRu = "Прочее".
     */
    val FALLBACK_CUSTOM_MUSCLE: MuscleGroup = MuscleGroup.ABS

    private data class ColumnMap(
        val format: CsvImportFormat,
        val dateIdx: Int,
        val endTimeIdx: Int?,
        val workoutNameIdx: Int,
        val exerciseNameIdx: Int,
        val setOrderIdx: Int,
        val setTypeIdx: Int?,
        val weightIdx: Int,
        val weightInLbs: Boolean,
        val repsIdx: Int,
        val durationIdx: Int?,
        val notesIdx: Int?,
        val workoutNotesIdx: Int?,
        val rirIdx: Int? = null,
        val rpeIdx: Int? = null,
    )

    private data class ParsedRow(
        val dedupKey: String,
        val dateIso: String,
        val startTimeHHmm: String,
        val startEpochMs: Long,
        val endEpochMs: Long?,
        val workoutName: String,
        val workoutDurationMinutes: Int,
        val workoutNotes: String?,
        val exerciseName: String,
        val setNumber: Int,
        val setType: SetType,
        val weightKg: Double?,
        val reps: Int,
        val rir: Int?,
        val rpe: Int?,
        val setNote: String?,
        val rowOrder: Int,
    )

    private data class WorkoutBucketKey(
        val dedupKey: String,
    )

    private class ExerciseAccumulator(
        val index: Int,
        val resolvedItem: ExerciseLibraryItem?,
        val resolvedPrimaryMuscle: MuscleGroup,
        val resolvedSecondaryMuscles: List<String>,
        val resolvedIsBodyweight: Boolean,
        val resolvedEquipment: EquipmentCategory?,
        val resolvedId: String,
        val displayName: String,
        val sets: MutableList<ExerciseSet> = mutableListOf(),
    )

    fun buildImportPlan(
        rawCsv: String,
        existingSessions: List<WorkoutSession>,
        existingCustomExercises: List<ExerciseLibraryItem>,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Result<CsvImportPlan> = runCatching {
        require(rawCsv.length <= MAX_CSV_CHARS) {
            "Файл CSV слишком большой (максимум 10 МБ)."
        }
        val cleaned = rawCsv.removePrefix("\uFEFF")
        require(cleaned.isNotBlank()) {
            "Выбранный CSV-файл пуст."
        }

        val delimiter = detectDelimiter(cleaned)
        val rows = parseCsvRows(cleaned, delimiter)
        require(rows.isNotEmpty()) {
            "Не удалось прочитать строки CSV."
        }

        val headerIndex = rows.indexOfFirst { row -> row.any { it.isNotBlank() } }
        require(headerIndex >= 0) {
            "В файле отсутствует строка заголовков."
        }
        val headerRow = rows[headerIndex]
        val columns = detectFormatAndColumns(headerRow)
            ?: throw IllegalArgumentException(
                "Не удалось определить формат файла. Поддерживаются выгрузки CSV из Strong и Hevy.",
            )

        val existingDedupKeys = existingSessions
            .mapTo(HashSet()) { buildDedupKey(it.date, it.startTime, it.name) }

        val customPool = existingCustomExercises.toMutableList()
        val createdCustomByKey = LinkedHashMap<String, ExerciseLibraryItem>()

        var skippedRows = 0
        val parsedRows = mutableListOf<ParsedRow>()

        for (i in (headerIndex + 1) until rows.size) {
            val row = rows[i]
            if (row.all { it.isBlank() }) continue

            val parsed = parseDataRow(
                row = row,
                columns = columns,
                rowOrder = i,
                zoneId = zoneId,
            )
            if (parsed == null) {
                skippedRows++
            } else {
                parsedRows.add(parsed)
            }
        }

        val grouped = LinkedHashMap<WorkoutBucketKey, MutableList<ParsedRow>>()
        for (p in parsedRows) {
            grouped.getOrPut(WorkoutBucketKey(p.dedupKey)) { mutableListOf() }.add(p)
        }

        val sessionsToInsert = mutableListOf<WorkoutSession>()
        var skippedDuplicates = 0
        var totalAddedSets = 0

        for ((bucketKey, workoutRows) in grouped) {
            if (bucketKey.dedupKey in existingDedupKeys) {
                skippedDuplicates++
                continue
            }
            existingDedupKeys.add(bucketKey.dedupKey)

            val first = workoutRows.first()
            val workoutId = "csv_${columns.format.name.lowercase(Locale.ROOT)}_${shortHash(bucketKey.dedupKey)}"
            val exerciseMap = LinkedHashMap<String, ExerciseAccumulator>()

            for (row in workoutRows.sortedBy { it.rowOrder }) {
                val exKey = normalizeKey(row.exerciseName)
                val acc = exerciseMap.getOrPut(exKey) {
                    val matchedEntry = resolveCatalogEntry(
                        rawName = row.exerciseName,
                        customPool = customPool,
                    )
                    val stableIndex = exerciseMap.size + 1
                    if (matchedEntry != null) {
                        ExerciseAccumulator(
                            index = stableIndex,
                            resolvedItem = null,
                            resolvedPrimaryMuscle = matchedEntry.primaryMuscle,
                            resolvedSecondaryMuscles = matchedEntry.secondaryMuscles.map { it.rawKey },
                            resolvedIsBodyweight = matchedEntry.isBodyweight,
                            resolvedEquipment = matchedEntry.requiredEquipment,
                            resolvedId = matchedEntry.id,
                            displayName = matchedEntry.name,
                        )
                    } else {
                        val customItem = createdCustomByKey.getOrPut(exKey) {
                            val newItem = buildCustomExerciseItem(row.exerciseName, exKey)
                            customPool.add(newItem)
                            newItem
                        }
                        ExerciseAccumulator(
                            index = stableIndex,
                            resolvedItem = customItem,
                            resolvedPrimaryMuscle = customItem.primaryMuscle,
                            resolvedSecondaryMuscles = customItem.secondaryMuscles,
                            resolvedIsBodyweight = customItem.isBodyweight,
                            resolvedEquipment = customItem.requiredEquipment,
                            resolvedId = customItem.id,
                            displayName = customItem.name,
                        )
                    }
                }

                val setNumber = if (row.setNumber > 0) row.setNumber else acc.sets.size + 1
                val setId = "${workoutId}_e${acc.index}_s${acc.sets.size + 1}"
                acc.sets.add(
                    ExerciseSet(
                        setNumber = setNumber,
                        weightKg = row.weightKg,
                        reps = row.reps,
                        rir = row.rir,
                        rpe = row.rpe,
                        completed = true,
                        note = row.setNote,
                        setType = row.setType,
                        setId = setId,
                    ),
                )
            }

            val workoutExercises = exerciseMap.values.mapIndexed { idx, acc ->
                val sortedSets = acc.sets.mapIndexed { sIdx, set ->
                    if (set.setNumber <= 0) set.copy(setNumber = sIdx + 1) else set
                }
                WorkoutExercise(
                    id = "${workoutId}_ex_$idx",
                    exerciseId = acc.resolvedId,
                    name = acc.displayName,
                    targetMuscle = acc.resolvedPrimaryMuscle,
                    secondaryMuscles = acc.resolvedSecondaryMuscles,
                    isBodyweight = acc.resolvedIsBodyweight,
                    requiredEquipment = acc.resolvedEquipment,
                    sets = sortedSets,
                )
            }

            val importedSetsCount = workoutExercises.sumOf { ex ->
                ex.sets.count { CoreMath.isSetCompletedPure(it) }
            }
            if (importedSetsCount <= 0) {
                skippedRows += workoutRows.size
                continue
            }

            val metrics = CoreMath.calculateWorkoutMetrics(
                exercises = workoutExercises,
                userBodyWeightKg = null,
            )

            val workoutNotes = workoutRows.firstNotNullOfOrNull { it.workoutNotes }
            val explicitEndEpochMs = workoutRows.mapNotNull { it.endEpochMs }.maxOrNull()
            val spanDurationMinutes = if (explicitEndEpochMs != null && explicitEndEpochMs > first.startEpochMs) {
                ((explicitEndEpochMs - first.startEpochMs) / 60_000L).toInt().coerceAtLeast(1)
            } else {
                0
            }
            val maxDurationMinutes = workoutRows.maxOfOrNull { it.workoutDurationMinutes } ?: 0
            val durationMinutes = when {
                spanDurationMinutes > 0 -> spanDurationMinutes
                maxDurationMinutes > 0 -> maxDurationMinutes
                else -> (importedSetsCount * 3).coerceAtLeast(10)
            }

            totalAddedSets += importedSetsCount
            sessionsToInsert.add(
                WorkoutSession(
                    id = workoutId,
                    name = first.workoutName,
                    date = first.dateIso,
                    startTime = first.startTimeHHmm,
                    startTimestamp = first.startEpochMs,
                    endTimestamp = first.startEpochMs + durationMinutes * 60_000L,
                    durationMinutes = durationMinutes,
                    durationSeconds = durationMinutes * 60,
                    exercises = workoutExercises,
                    totalVolumeKg = metrics.totalVolumeKg.toDouble(),
                    completedSets = metrics.completedSets,
                    totalReps = metrics.totalReps,
                    notes = workoutNotes,
                    status = WorkoutSessionStatus.COMPLETED,
                    completedAt = first.startEpochMs + durationMinutes * 60_000L,
                    occurredAtEpochMs = first.startEpochMs,
                ),
            )
        }

        CsvImportPlan(
            format = columns.format,
            sessionsToInsert = sessionsToInsert,
            customExercisesToCreate = createdCustomByKey.values.toList(),
            addedSets = totalAddedSets,
            skippedRows = skippedRows,
            skippedDuplicates = skippedDuplicates,
        )
    }

    private fun detectFormatAndColumns(rawHeaders: List<String>): ColumnMap? {
        val headers = rawHeaders.map { normalizeHeader(it) }

        fun findIndex(vararg candidates: String): Int =
            headers.indexOfFirst { h -> candidates.any { c -> h == c } }

        fun findOptionalIndex(vararg candidates: String): Int? =
            findIndex(*candidates).takeIf { it >= 0 }

        // Hevy standard headers:
        // title, start_time, end_time, description, exercise_title, superset_id,
        // exercise_notes, set_index, set_type, weight_kg (or weight_lbs), reps, ...
        val hevyTitle = findIndex("title")
        val hevyStartTime = findIndex("start_time")
        val hevyExercise = findIndex("exercise_title")
        val hevySetIndex = findIndex("set_index")
        val hevyWeightKg = findIndex("weight_kg")
        val hevyWeightLbs = findIndex("weight_lbs")
        val hevyReps = findIndex("reps")

        if (hevyTitle >= 0 && hevyStartTime >= 0 && hevyExercise >= 0 && hevySetIndex >= 0 &&
            (hevyWeightKg >= 0 || hevyWeightLbs >= 0) && hevyReps >= 0
        ) {
            return ColumnMap(
                format = CsvImportFormat.HEVY,
                dateIdx = hevyStartTime,
                endTimeIdx = findOptionalIndex("end_time"),
                workoutNameIdx = hevyTitle,
                exerciseNameIdx = hevyExercise,
                setOrderIdx = hevySetIndex,
                setTypeIdx = findOptionalIndex("set_type"),
                weightIdx = if (hevyWeightKg >= 0) hevyWeightKg else hevyWeightLbs,
                weightInLbs = hevyWeightKg < 0 && hevyWeightLbs >= 0,
                repsIdx = hevyReps,
                durationIdx = null,
                notesIdx = findOptionalIndex("exercise_notes", "notes"),
                workoutNotesIdx = findOptionalIndex("description"),
                rirIdx = findOptionalIndex("rir"),
                rpeIdx = findOptionalIndex("rpe"),
            )
        }

        // Strong standard headers:
        // Date, Workout Name, Duration, Exercise Name, Set Order, Weight (or Weight (kg)/(lbs)), Reps, ...
        val strongDate = findIndex("date")
        val strongWorkoutName = findIndex("workout name", "workout_name")
        val strongExercise = findIndex("exercise name", "exercise_name")
        val strongSetOrder = findIndex("set order", "set_order")
        val strongWeightIdx = headers.indexOfFirst { h ->
            h == "weight" || h == "weight (kg)" || h == "weight (lbs)" || h == "weight (lb)" ||
                h == "weight_kg" || h == "weight_lbs"
        }
        val strongReps = findIndex("reps")

        if (strongDate >= 0 && strongWorkoutName >= 0 && strongExercise >= 0 &&
            strongSetOrder >= 0 && strongWeightIdx >= 0 && strongReps >= 0
        ) {
            val weightHeader = headers[strongWeightIdx]
            val weightInLbs = weightHeader.contains("lbs") || weightHeader.contains("(lb)")
            return ColumnMap(
                format = CsvImportFormat.STRONG,
                dateIdx = strongDate,
                endTimeIdx = null,
                workoutNameIdx = strongWorkoutName,
                exerciseNameIdx = strongExercise,
                setOrderIdx = strongSetOrder,
                setTypeIdx = findOptionalIndex("set_type", "set type"),
                weightIdx = strongWeightIdx,
                weightInLbs = weightInLbs,
                repsIdx = strongReps,
                durationIdx = findOptionalIndex("duration", "workout duration"),
                notesIdx = findOptionalIndex("notes"),
                workoutNotesIdx = findOptionalIndex("workout notes", "workout_notes"),
                rirIdx = findOptionalIndex("rir"),
                rpeIdx = findOptionalIndex("rpe"),
            )
        }

        return null
    }

    private fun parseDataRow(
        row: List<String>,
        columns: ColumnMap,
        rowOrder: Int,
        zoneId: ZoneId,
    ): ParsedRow? {
        val rawDate = row.getOrNull(columns.dateIdx)?.trim().orEmpty()
        val rawWorkoutName = row.getOrNull(columns.workoutNameIdx)?.trim().orEmpty()
        val rawExerciseName = row.getOrNull(columns.exerciseNameIdx)?.trim().orEmpty()
        val rawSetOrder = row.getOrNull(columns.setOrderIdx)?.trim().orEmpty()
        val rawSetType = columns.setTypeIdx?.let { row.getOrNull(it)?.trim().orEmpty() }.orEmpty()
        val rawWeight = row.getOrNull(columns.weightIdx)?.trim().orEmpty()
        val rawReps = row.getOrNull(columns.repsIdx)?.trim().orEmpty()

        if (rawDate.isEmpty() || rawExerciseName.isEmpty()) return null

        val dateTime = parseDateTime(rawDate, zoneId) ?: return null
        val dateIso = DateUtils.formatLocalIsoDate(dateTime.toLocalDate())
        val startTimeHHmm = dateTime.toLocalTime().format(TIME_FORMATTER)
        val startEpochMs = dateTime.atZone(zoneId).toInstant().toEpochMilli()
        val endEpochMs = columns.endTimeIdx
            ?.let { idx -> row.getOrNull(idx)?.trim() }
            ?.takeIf { it.isNotEmpty() }
            ?.let { rawEnd -> parseDateTime(rawEnd, zoneId)?.atZone(zoneId)?.toInstant()?.toEpochMilli() }

        val workoutName = rawWorkoutName.ifBlank { "Импортированная тренировка" }

        // Skip Strong non-set comment rows if set order indicates "Rest Timer" / "Note"
        val normalizedSetOrder = rawSetOrder.lowercase(Locale.ROOT)
        if (normalizedSetOrder == "note" || normalizedSetOrder == "rest timer") {
            return null
        }

        val setType = parseCsvSetType(
            rawSetType = rawSetType,
            normalizedSetOrder = normalizedSetOrder,
        )
        val rir = columns.rirIdx?.let { idx -> parseCsvRir(row.getOrNull(idx)) }
        val rpe = columns.rpeIdx?.let { idx -> parseCsvRpe(row.getOrNull(idx)) }

        val parsedSetNumber = when (columns.format) {
            CsvImportFormat.HEVY -> rawSetOrder.toIntOrNull()?.let { it + 1 } ?: 0
            CsvImportFormat.STRONG -> rawSetOrder.toIntOrNull() ?: 0
        }

        val parsedWeightRaw = parseNullableDouble(rawWeight)
        val weightKg = when {
            parsedWeightRaw == null -> null
            parsedWeightRaw < 0.0 || !parsedWeightRaw.isFinite() -> return null
            parsedWeightRaw == 0.0 -> 0.0
            columns.weightInLbs -> convertLbsToKg(parsedWeightRaw)
            else -> roundWeightKg(parsedWeightRaw)
        }

        val reps = parseReps(rawReps) ?: return null
        if (reps <= 0) return null

        val durationMinutes = columns.durationIdx?.let { idx ->
            parseDurationMinutes(row.getOrNull(idx)?.trim().orEmpty(), columns.format)
        } ?: 0

        val setNote = columns.notesIdx?.let { row.getOrNull(it)?.trim()?.takeIf { n -> n.isNotEmpty() } }
        val workoutNotes = columns.workoutNotesIdx?.let { row.getOrNull(it)?.trim()?.takeIf { n -> n.isNotEmpty() } }

        return ParsedRow(
            dedupKey = buildDedupKey(dateIso, startTimeHHmm, workoutName),
            dateIso = dateIso,
            startTimeHHmm = startTimeHHmm,
            startEpochMs = startEpochMs,
            endEpochMs = endEpochMs,
            workoutName = workoutName,
            workoutDurationMinutes = durationMinutes,
            workoutNotes = workoutNotes,
            exerciseName = rawExerciseName,
            setNumber = parsedSetNumber,
            setType = setType,
            weightKg = weightKg,
            reps = reps,
            rir = rir,
            rpe = rpe,
            setNote = setNote,
            rowOrder = rowOrder,
        )
    }

    private fun parseCsvSetType(
        rawSetType: String,
        normalizedSetOrder: String,
    ): SetType {
        val candidates = listOf(
            rawSetType.trim().lowercase(Locale.ROOT),
            normalizedSetOrder.trim(),
        ).filter { it.isNotEmpty() }
        for (token in candidates) {
            when (token) {
                "warmup", "warm up", "warm-up", "w", "р" -> return SetType.WARMUP
                "drop_set", "dropset", "drop set", "drop", "d", "др" -> return SetType.DROP_SET
                "failure", "fail", "f", "отк", "до отказа" -> return SetType.FAILURE
                "amrap", "a" -> return SetType.AMRAP
                "back_off", "backoff", "back off", "b", "ол", "облегченный", "облегчённый" -> return SetType.BACK_OFF
                "normal", "working", "раб", "рабочий" -> return SetType.WORKING
            }
        }
        return SetType.WORKING
    }

    private fun parseCsvRir(raw: String?): Int? {
        val value = raw?.let(::parseNullableDouble) ?: return null
        if (!value.isFinite()) return null
        return SetEffortMath.sanitizeRir(value.roundToInt())
    }

    private fun parseCsvRpe(raw: String?): Int? {
        val value = raw?.let(::parseNullableDouble) ?: return null
        if (!value.isFinite()) return null
        return SetEffortMath.sanitizeRpe(value.roundToInt())
    }

    internal fun buildDedupKey(dateIso: String, startTimeHHmm: String, workoutName: String): String {
        val normalizedDate = dateIso.trim()
        val normalizedTime = startTimeHHmm.trim().take(5).ifBlank { "00:00" }
        val normalizedName = normalizeKey(workoutName)
        return "$normalizedDate|$normalizedTime|$normalizedName"
    }

    internal fun resolveCatalogEntry(
        rawName: String,
        customPool: List<ExerciseLibraryItem>,
    ): UnifiedExerciseEntry? {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return null

        val direct = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseName = trimmed,
            customExercises = customPool,
        )
        (direct.entry ?: direct.matches.firstOrNull())?.let { return it }

        // Strong exports names as "Exercise Name (Equipment)", e.g. "Bench Press (Barbell)",
        // whereas the built-in English catalog stores "Barbell Bench Press".
        val parenMatch = STRONG_PAREN_NAME_REGEX.matchEntire(trimmed)
        if (parenMatch != null) {
            val baseName = parenMatch.groupValues[1].trim()
            val equipment = parenMatch.groupValues[2].trim()
            if (baseName.isNotEmpty() && equipment.isNotEmpty()) {
                val reordered = "$equipment $baseName"
                val reorderedLookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                    exerciseName = reordered,
                    customExercises = customPool,
                )
                (reorderedLookup.entry ?: reorderedLookup.matches.firstOrNull())?.let { return it }
            }
        }

        return null
    }

    private fun buildCustomExerciseItem(rawName: String, normalizedKey: String): ExerciseLibraryItem {
        val cleanName = rawName.trim()
        val id = "custom_csv_${shortHash(normalizedKey)}"
        return ExerciseLibraryItem(
            id = id,
            name = cleanName,
            nameEn = "",
            categoryKey = null,
            categoryNameRu = OTHER_CATEGORY_NAME_RU,
            subCategory = null,
            primaryMuscle = FALLBACK_CUSTOM_MUSCLE,
            secondaryMuscles = emptyList(),
            isBodyweight = false,
            requiredEquipment = EquipmentCategory.OTHER,
            equipmentNameRu = "Другой инвентарь",
            location = ExerciseLocation.BOTH,
            type = ExerciseMovementType.STRENGTH.labelRu,
            difficulty = "Средний",
            homeFriendly = false,
            defaultSets = 3,
            defaultReps = 10,
            defaultWeight = 0.0,
            defaultRestSeconds = 90,
            technique = "",
            alternatives = emptyList(),
            isCustom = true,
        )
    }

    private fun parseDateTime(raw: String, zoneId: ZoneId): LocalDateTime? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        // Offset / ISO date-time (e.g. 2025-02-14T18:30:00Z): convert to target zone instead of dropping offset.
        runCatching {
            return OffsetDateTime.parse(trimmed).atZoneSameInstant(zoneId).toLocalDateTime()
        }

        for (formatter in DATE_TIME_FORMATTERS) {
            try {
                return LocalDateTime.parse(trimmed, formatter)
            } catch (_: DateTimeParseException) {
                // try next format
            }
        }

        for (formatter in DATE_ONLY_FORMATTERS) {
            try {
                return LocalDate.parse(trimmed, formatter).atTime(LocalTime.MIDNIGHT)
            } catch (_: DateTimeParseException) {
                // try next format
            }
        }

        return null
    }

    private fun parseNullableDouble(raw: String): Double? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty() || cleaned == "-" || cleaned.equals("null", ignoreCase = true)) {
            return null
        }
        return cleaned.toDoubleOrNull()
    }

    private fun parseReps(raw: String): Int? {
        val cleaned = raw.trim().replace(',', '.')
        if (cleaned.isEmpty()) return null
        cleaned.toIntOrNull()?.let { return it }
        val asDouble = cleaned.toDoubleOrNull() ?: return null
        if (!asDouble.isFinite()) return null
        return round(asDouble).toInt()
    }

    private fun parseDurationMinutes(raw: String, format: CsvImportFormat): Int {
        if (raw.isBlank()) return 0
        if (format == CsvImportFormat.HEVY) {
            val seconds = raw.toDoubleOrNull() ?: return 0
            return (seconds / 60.0).toInt().coerceAtLeast(0)
        }
        // Strong formats: "1h 12m", "45m", "30s", "5400"
        val lower = raw.lowercase(Locale.ROOT)
        var totalMinutes = 0
        val hoursMatch = Regex("""(\d+)\s*h""").find(lower)
        val minsMatch = Regex("""(\d+)\s*m""").find(lower)
        if (hoursMatch != null || minsMatch != null) {
            totalMinutes += (hoursMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0) * 60
            totalMinutes += minsMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
            return totalMinutes
        }
        val colonParts = lower.split(':')
        if (colonParts.size >= 2) {
            val first = colonParts[0].trim().toIntOrNull() ?: return 0
            val second = colonParts[1].trim().toIntOrNull() ?: return 0
            return if (colonParts.size == 3) first * 60 + second else first
        }
        val numeric = lower.toDoubleOrNull() ?: return 0
        return if (numeric > 180.0) (numeric / 60.0).toInt() else numeric.toInt()
    }

    private fun detectDelimiter(content: String): Char {
        val firstLine = content.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
        var inQuotes = false
        var commas = 0
        var semicolons = 0
        for (ch in firstLine) {
            when (ch) {
                '"' -> inQuotes = !inQuotes
                ',' -> if (!inQuotes) commas++
                ';' -> if (!inQuotes) semicolons++
            }
        }
        return if (semicolons > commas) ';' else ','
    }

    private fun parseCsvRows(input: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val len = input.length

        while (i < len) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < len && input[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == delimiter -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                ch == '\r' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                    rows.add(currentRow.toList())
                    currentRow.clear()
                    if (i + 1 < len && input[i + 1] == '\n') {
                        i++
                    }
                }
                ch == '\n' -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                    rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow.toList())
        }

        return rows
    }

    private fun normalizeHeader(raw: String): String =
        raw.removePrefix("\uFEFF")
            .trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("""\s+"""), " ")

    private fun normalizeKey(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace('ё', 'е')
            .replace(Regex("""\s+"""), " ")

    private fun shortHash(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(StandardCharsets.UTF_8))
        return buildString(12) {
            for (i in 0 until 6) {
                val b = digest[i].toInt() and 0xFF
                append(HEX_CHARS[b ushr 4])
                append(HEX_CHARS[b and 0x0F])
            }
        }
    }

    private const val HEX_CHARS = "0123456789abcdef"
    private val STRONG_PAREN_NAME_REGEX = Regex("""^(.+?)\s*\(([^()]+)\)\s*$""")
    private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private val DATE_TIME_FORMATTERS: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
        DateTimeFormatter.ISO_LOCAL_DATE_TIME,
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy, HH:mm")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy HH:mm")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMM yyyy, HH:mm:ss")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("MMM d, yyyy, HH:mm")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatterBuilder()
            .parseCaseInsensitive()
            .appendPattern("d MMMM yyyy, HH:mm")
            .toFormatter(Locale.ENGLISH),
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm:ss"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy HH:mm"),
    )

    private val DATE_ONLY_FORMATTERS: List<DateTimeFormatter> = listOf(
        DateTimeFormatter.ISO_LOCAL_DATE,
        DateTimeFormatter.ofPattern("dd.MM.yyyy"),
        DateTimeFormatter.ofPattern("MM/dd/yyyy"),
    )
}
