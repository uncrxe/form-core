package com.formcore.core.domain

import com.formcore.core.model.CalendarDayStatus
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import java.util.Locale
import kotlin.math.roundToInt

enum class EquipmentPreset(
    val key: String,
    val labelRu: String,
) {
    BODYWEIGHT_ONLY("bodyweight_only", "Только свой вес"),
    HOME_MINIMAL("home_minimal", "Домашний минимум"),
    HOME_DUMBBELLS("home_dumbbells", "Гантели + турник"),
    FULL_GYM("full_gym", "Полный тренажерный зал"),
    CUSTOM("custom", "Свой набор"),
}

enum class ProfileLiftKey(
    val exerciseNameRu: String,
    val shortLabelRu: String,
) {
    BENCH("Жим штанги лежа", "Жим"),
    SQUAT("Приседания со штангой", "Присед"),
    DEADLIFT("Становая тяга", "Тяга"),
    PULLUPS("Подтягивания", "Турник"),
}

data class ProfileLifetimeStats(
    val totalCompletedStrength: Int,
    val totalCompletedSport: Int,
    val totalTonnageKg: Int,
    val totalTonsFormatted: String,
    val avgDurationMinutes: Int,
    val streakDays: Int,
    val complianceRatePercent: Int,
)

data class ProfileLiftProgressionSummary(
    val lift: ProfileLiftKey,
    val points: List<ExerciseProgressPoint>,
    val useRepsChart: Boolean,
    val bestWeightKg: Double?,
    val bestReps: Int,
    val bestVolumeKg: Int,
    val estimated1RMKg: Double?,
    val hasData: Boolean,
)

data class ExerciseProgressKpiStats(
    val bestValue: Double,
    val lastValue: Double,
    val previousValue: Double?,
    val delta: Double?,
    val deltaPercent: Int?,
    val totalSessions: Int,
)

object ProfileEngine {

    private const val KG_TO_LBS = 2.20462262185

    val PROFILE_GOALS: List<String> = listOf(
        "Развитие мышц",
        "Сила",
        "Похудение / Рельеф",
        "Выносливость",
        "Общая форма",
    )

    val PARAMETER_GOALS: List<String> = listOf(
        "Развитие мышц",
        "Сила",
        "Выносливость",
        "Общая физическая подготовка",
        "Улучшение физической формы",
    )

    val EXPERIENCE_LEVELS: List<String> = listOf(
        "Начинающий",
        "Средний",
        "Продвинутый",
    )

    val TRAINING_LOCATIONS: List<String> = listOf(
        "В зале",
        "Дома",
        "На улице",
    )

    val DAYS_OF_WEEK_SHORT: List<String> = listOf(
        "Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс",
    )

    private val HOME_MINIMAL_CATEGORIES: Set<EquipmentCategory> = setOf(
        EquipmentCategory.BODYWEIGHT,
        EquipmentCategory.PULLUP_BAR,
        EquipmentCategory.RESISTANCE_BANDS,
        EquipmentCategory.JUMP_ROPE,
    )

    private val HOME_DUMBBELLS_CATEGORIES: Set<EquipmentCategory> = setOf(
        EquipmentCategory.BODYWEIGHT,
        EquipmentCategory.PULLUP_BAR,
        EquipmentCategory.DIP_BARS,
        EquipmentCategory.DUMBBELLS_ADJUSTABLE,
        EquipmentCategory.BENCH,
        EquipmentCategory.RESISTANCE_BANDS,
    )

    fun mergeEquipmentWithDefaults(stored: List<EquipmentItem>): List<EquipmentItem> {
        if (stored.isEmpty()) return DEFAULT_EQUIPMENT_LIST
        val byId = stored.associateBy { it.id }
        val mergedDefaults = DEFAULT_EQUIPMENT_LIST.map { def ->
            val saved = byId[def.id]
            if (saved == null) {
                def
            } else {
                def.copy(
                    selected = saved.selected || saved.owned == true,
                    owned = saved.owned,
                    minWeightKg = saved.minWeightKg ?: def.minWeightKg,
                    maxWeightKg = saved.maxWeightKg ?: def.maxWeightKg,
                    weightStepKg = saved.weightStepKg ?: def.weightStepKg,
                    singleDumbbellWeightKg = saved.singleDumbbellWeightKg ?: def.singleDumbbellWeightKg,
                    notes = saved.notes,
                )
            }
        }
        val extra = stored.filter { item -> DEFAULT_EQUIPMENT_LIST.none { it.id == item.id } }
        return mergedDefaults + extra
    }

    fun applyEquipmentPreset(
        current: List<EquipmentItem>,
        preset: EquipmentPreset,
    ): List<EquipmentItem> {
        val base = mergeEquipmentWithDefaults(current)
        return base.map { item ->
            val isSelected = when (preset) {
                EquipmentPreset.BODYWEIGHT_ONLY -> item.id == EquipmentCategory.BODYWEIGHT
                EquipmentPreset.HOME_MINIMAL -> item.id in HOME_MINIMAL_CATEGORIES
                EquipmentPreset.HOME_DUMBBELLS -> item.id in HOME_DUMBBELLS_CATEGORIES
                EquipmentPreset.FULL_GYM -> true
                EquipmentPreset.CUSTOM -> item.selected
            }
            item.copy(selected = isSelected, owned = isSelected)
        }
    }

    fun inferEquipmentPreset(items: List<EquipmentItem>): EquipmentPreset {
        val normalized = mergeEquipmentWithDefaults(items)
        val selectedIds = normalized.filter { it.selected || it.owned == true }.map { it.id }.toSet()
        return when {
            selectedIds == setOf(EquipmentCategory.BODYWEIGHT) -> EquipmentPreset.BODYWEIGHT_ONLY
            selectedIds == HOME_MINIMAL_CATEGORIES -> EquipmentPreset.HOME_MINIMAL
            selectedIds == HOME_DUMBBELLS_CATEGORIES -> EquipmentPreset.HOME_DUMBBELLS
            selectedIds.size == normalized.size && normalized.isNotEmpty() -> EquipmentPreset.FULL_GYM
            else -> EquipmentPreset.CUSTOM
        }
    }

    fun computeLifetimeStats(
        workoutSessions: List<WorkoutSession>,
        sportSessions: List<SportSession>,
        weeklySchedule: List<WeeklyScheduleDay>,
        rawActivityMap: Map<String, CalendarDayStatus>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        today: LocalDate = LocalDate.now(),
    ): ProfileLifetimeStats {
        val completedStrength = workoutSessions.filter { it.status == WorkoutSessionStatus.COMPLETED }
        val completedSport = sportSessions.filter {
            it.status == SportSessionStatus.COMPLETED && it.sportType != SportType.REST
        }

        var totalVolume = 0
        var totalMinutes = 0
        for (session in completedStrength) {
            val metrics = StatisticsEngine.resolveStrengthSessionMetrics(
                session = session,
                userProfile = userProfile,
                customExercises = customExercises,
            )
            totalVolume += metrics.volumeKg
            totalMinutes += metrics.durationMinutes
        }

        val count = completedStrength.size
        val avgDuration = if (count > 0) {
            (totalMinutes.toDouble() / count.toDouble()).roundToInt()
        } else {
            0
        }

        val totalTonsFormatted = if (totalVolume > 0) {
            String.format(Locale.US, "%.1f", totalVolume / 1000.0)
        } else {
            "0"
        }

        val yearStats = CalendarCalculator.calculateYearStats(
            year = today.year,
            workoutSessions = workoutSessions,
            sportSessions = sportSessions,
            weeklySchedule = weeklySchedule,
            rawSkipMap = rawActivityMap,
            today = today,
        )

        val compliancePercent = if (yearStats.total > 0) {
            ((yearStats.completed.toDouble() / yearStats.total.toDouble()) * 100.0).roundToInt()
        } else {
            0
        }

        return ProfileLifetimeStats(
            totalCompletedStrength = count,
            totalCompletedSport = completedSport.size,
            totalTonnageKg = totalVolume,
            totalTonsFormatted = totalTonsFormatted,
            avgDurationMinutes = avgDuration,
            streakDays = yearStats.streakDays,
            complianceRatePercent = compliancePercent,
        )
    }

    fun computeLiftProgression(
        lift: ProfileLiftKey,
        workoutSessions: List<WorkoutSession>,
        userProfile: UserProfile?,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): ProfileLiftProgressionSummary {
        val points = StatisticsEngine.getExerciseProgression(
            exerciseName = lift.exerciseNameRu,
            workoutSessions = workoutSessions,
            userProfile = userProfile,
            customExercises = customExercises,
        )

        val useRepsChart = lift == ProfileLiftKey.PULLUPS && points.all { it.maxWeightKg <= 0.0 }
        val bestWeight = points.maxOfOrNull { it.maxWeightKg }?.takeIf { it > 0.0 }
        val bestReps = points.maxOfOrNull { it.maxReps } ?: 0
        val bestVolume = points.maxOfOrNull { it.volumeKg } ?: 0
        val best1RM = points.mapNotNull { it.estimated1RMKg }.maxOrNull()

        return ProfileLiftProgressionSummary(
            lift = lift,
            points = points,
            useRepsChart = useRepsChart,
            bestWeightKg = bestWeight,
            bestReps = bestReps,
            bestVolumeKg = bestVolume,
            estimated1RMKg = best1RM,
            hasData = points.isNotEmpty(),
        )
    }

    fun computeExerciseProgressKpi(
        points: List<ExerciseProgressPoint>,
        metric: ExerciseProgressMetric,
    ): ExerciseProgressKpiStats? {
        if (points.isEmpty()) return null
        val values = points.map { point ->
            when (metric) {
                ExerciseProgressMetric.WEIGHT -> point.maxWeightKg
                ExerciseProgressMetric.ESTIMATED_1RM -> point.estimated1RMKg ?: point.maxWeightKg
                ExerciseProgressMetric.REPS -> point.maxReps.toDouble()
                ExerciseProgressMetric.VOLUME -> point.volumeKg.toDouble()
            }
        }
        val best = values.maxOrNull() ?: 0.0
        val last = values.last()
        val prev = if (values.size >= 2) values[values.size - 2] else null
        val delta = prev?.let { last - it }
        val deltaPercent = if (prev != null && prev > 0.0 && delta != null) {
            ((delta / prev) * 100.0).roundToInt()
        } else {
            null
        }
        return ExerciseProgressKpiStats(
            bestValue = best,
            lastValue = last,
            previousValue = prev,
            delta = delta,
            deltaPercent = deltaPercent,
            totalSessions = points.size,
        )
    }

    fun matchesSettingsSearch(query: String, vararg keywords: String): Boolean {
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return true
        return keywords.any { it.lowercase().contains(clean) }
    }

    fun convertWeightForDisplay(weightKg: Double, unit: WeightUnit): Double =
        when (unit) {
            WeightUnit.KG -> weightKg
            WeightUnit.LBS -> ((weightKg * KG_TO_LBS) * 10.0).roundToInt() / 10.0
        }

    fun formatWeight(weightKg: Double, unit: WeightUnit): String {
        val converted = convertWeightForDisplay(weightKg, unit)
        return if (converted % 1.0 == 0.0) {
            converted.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", converted)
        }
    }

    fun weightUnitLabelRu(unit: WeightUnit): String = when (unit) {
        WeightUnit.KG -> "кг"
        WeightUnit.LBS -> "lbs"
    }
}
