package com.formcore.core.domain

import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WeeklyScheduleDay
import com.formcore.core.model.WellbeingCheckin
import com.formcore.core.model.WorkoutSession
import com.formcore.core.model.WorkoutSessionStatus
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class StartingWeightSource {
    BODYWEIGHT_ONLY,
    USER_TARGET,
    EXACT_HISTORY,
    SIMILAR_EXERCISE,
    PROFILE_ESTIMATE,
    NEEDS_SELECTION,
}

enum class ResolvedLevelTier {
    BEGINNER,
    INTERMEDIATE,
    ADVANCED,
    UNKNOWN,
}

enum class GoalFocusType {
    STRENGTH,
    HYPERTROPHY,
    ENDURANCE,
    GENERAL,
    EXPLOSIVE_POWER,
}

data class ResolvedAthleteExperience(
    val levelTier: ResolvedLevelTier,
    val experienceMonths: Int?,
    val hasVerifiedStrengthHistory: Boolean,
    val strengthSessionsCount: Int,
    val nonStrengthSports: List<SportType>,
    val hasRecentNonStrengthFatigue: Boolean,
)

data class StartingWeightRequest(
    val exerciseName: String,
    val exerciseId: String? = null,
    val targetMuscle: String? = null,
    val secondaryMuscles: List<String>? = null,
    val requiredEquipment: String? = null,
    val isBodyweight: Boolean? = null,
    val setsCount: Int = 3,
    val targetReps: Int = 10,
    val explicitTargetWeight: Double? = null,
    val explicitTargetWeightOrigin: String? = null, // "user" | "auto" | "none"
    val goal: String? = null,
    val experience: String? = null,
    val trainingExperienceMonths: Int? = null,
    val priorSports: List<SportType>? = null,
    val now: LocalDate = LocalDate.now(),
)

data class StartingWeightSnapshot(
    val profile: UserProfile? = null,
    val userParameters: UserFitnessParameters? = null,
    val checkins: List<WellbeingCheckin> = emptyList(),
    val sessions: List<WorkoutSession> = emptyList(),
    val activeDraft: WorkoutSession? = null,
    val customExercises: List<ExerciseLibraryItem> = emptyList(),
    val equipmentList: List<EquipmentItem> = emptyList(),
    val sportSessions: List<SportSession> = emptyList(),
    val weeklySchedule: List<WeeklyScheduleDay> = emptyList(),
)

data class StartingWeightRecommendation(
    val source: StartingWeightSource,
    val workingWeightKg: Double?,
    val sets: List<ExerciseSet>,
    val displayLabel: String,
    val reason: String,
    val usedTrialRamp: Boolean,
    val similarSourceExerciseName: String? = null,
)

enum class EquipmentModality {
    BARBELL,
    DUMBBELLS,
    MACHINE,
    CABLE,
    KETTLEBELL,
    BODYWEIGHT,
    BAND,
    OTHER,
}

enum class MovementPattern {
    HORIZONTAL_PRESS,
    CHEST_FLY,
    VERTICAL_PRESS,
    LATERAL_RAISE,
    FRONT_RAISE,
    REAR_DELT_FLY,
    VERTICAL_PULL,
    HORIZONTAL_ROW,
    BACK_PULLOVER,
    KNEE_SQUAT_BILATERAL,
    KNEE_LUNGE_UNILATERAL,
    LEG_PRESS_SLED,
    LEG_EXTENSION,
    HIP_HINGE,
    HIP_THRUST,
    LEG_CURL,
    GLUTE_ABDUCTION,
    BICEPS_CURL,
    TRICEPS_EXTENSION,
    WRIST_ISOLATION,
    GRIP_CARRY,
    CALF_RAISE,
    SHRUG,
    CORE_WEIGHTED,
}

data class BiomechanicalProfile(
    val pattern: MovementPattern?,
    val modality: EquipmentModality,
    val isUnilateral: Boolean,
    val isCompound: Boolean,
    val minFloorKg: Double,
    val defaultStepKg: Double,
)

private data class EquipmentBounds(
    val minKg: Double,
    val maxKg: Double?,
    val stepKg: Double,
)

private data class ExactHistoryMatch(
    val sessionId: String,
    val sessionDate: String,
    val sets: List<ExerciseSet>,
    val lastWeightKg: Double,
)

private data class SimilarTransferResult(
    val workingWeightKg: Double,
    val sourceName: String,
    val reason: String,
)

private data class ProfileEstimateResult(
    val workingWeightKg: Double,
    val reason: String,
)

data class ParsedLevelText(
    val tier: ResolvedLevelTier,
    val parsedMonths: Int?,
)

object StartingWeightRecommender {

    private val POSITIONAL_ID_REGEX = Regex("^ex_\\d+(_\\d+)?$", RegexOption.IGNORE_CASE)
    private val TIME_HH_MM_REGEX = Regex("^(\\d{1,2}):(\\d{2})$")
    private val YEARS_PLUS_REGEX = Regex("(\\d+(?:[.,]\\d+)?)\\s*\\+?\\s*(?:г|год|лет)")
    private val YEARS_RANGE_REGEX = Regex("(\\d+)\\s*[-–]\\s*(\\d+)\\s*(?:г|год|лет)")
    private val MONTHS_REGEX = Regex("(?:до\\s*)?(\\d+)\\s*мес")

    private val COMPOUND_BARBELL_MIN_20KG_IDS = setOf(
        "barbell_bench_press_flat",
        "barbell_bench_press_incline",
        "barbell_bench_press_close_grip",
        "close_grip_bench_press_triceps",
        "bench_press",
        "barbell_row",
        "barbell_row_bent_over",
        "deadlift_classic",
        "deadlift",
        "barbell_back_squats",
        "barbell_front_squats",
        "pause_squats",
        "squat_barbell",
        "romanian_deadlift_barbell",
        "barbell_overhead_press_standing",
        "barbell_overhead_press_seated",
        "military_press",
        "glute_bridge_barbell",
        "hip_thrust_barbell",
    )

    private val LIGHT_BARBELL_10KG_IDS = setOf(
        "barbell_curl_straight",
        "ez_bar_curl",
        "skull_crusher_flat",
        "french_press_seated",
        "reverse_barbell_curl_forearms",
        "barbell_upright_row",
        "good_morning_light",
        "shrugs_barbell",
        "preacher_bench_curl",
    )

    private val UNILATERAL_EXERCISE_IDS = setOf(
        "dumbbell_row_single_arm",
        "cable_single_arm_curl",
        "concentration_curl",
        "overhead_dumbbell_tricep_extension_single",
        "cable_single_arm_tricep_extension",
        "bulgarian_split_squats",
        "bulgarian_split_squats_glutes",
        "forward_lunges",
        "reverse_lunges_quads",
        "reverse_lunges_glutes",
        "step_ups_box",
        "single_leg_romanian_deadlift",
    )

    private fun toSafetySnapshot(snapshot: StartingWeightSnapshot): SafetyStorageSnapshot =
        SafetyStorageSnapshot(
            profile = snapshot.profile,
            userParameters = snapshot.userParameters,
            checkins = snapshot.checkins,
            sessions = snapshot.sessions,
            activeDraft = snapshot.activeDraft,
            customExercises = snapshot.customExercises,
        )

    private fun isPositionalSyntheticId(rawId: String?): Boolean {
        if (rawId.isNullOrBlank()) return true
        return POSITIONAL_ID_REGEX.matches(rawId.trim())
    }

    private fun normalizeToken(value: String?): String =
        (value ?: "").trim().lowercase().replace('ё', 'е')

    private fun clampDouble(value: Double, minVal: Double, maxVal: Double): Double =
        min(maxVal, max(minVal, value))

    private fun roundToStep(rawWeight: Double, stepKg: Double, minFloor: Double): Double {
        val safeStep = if (stepKg > 0.0) stepKg else 2.5
        val rounded = (rawWeight / safeStep).roundToInt() * safeStep
        val normalized = (rounded * 100.0).roundToInt() / 100.0
        return max(minFloor, normalized)
    }

    private fun parseSessionStartTime(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val match = TIME_HH_MM_REGEX.matchEntire(raw.trim()) ?: return ""
        val hh = match.groupValues[1].toIntOrNull() ?: return ""
        val mm = match.groupValues[2].toIntOrNull() ?: return ""
        if (hh !in 0..23 || mm !in 0..59) return ""
        return "${hh.toString().padStart(2, '0')}:${mm.toString().padStart(2, '0')}"
    }

    fun resolveLevelFromText(raw: String?): ParsedLevelText {
        val norm = normalizeToken(raw)
        if (norm.isEmpty()) return ParsedLevelText(ResolvedLevelTier.UNKNOWN, null)

        var parsedMonths: Int? = null
        val yearsRange = YEARS_RANGE_REGEX.find(norm)
        val yearsPlus = YEARS_PLUS_REGEX.find(norm)
        val monthsMatch = MONTHS_REGEX.find(norm)

        if (yearsRange != null) {
            val low = yearsRange.groupValues[1].toDoubleOrNull()
            val high = yearsRange.groupValues[2].toDoubleOrNull()
            if (low != null && high != null) {
                parsedMonths = (((low + high) / 2.0) * 12.0).roundToInt()
            }
        } else if (yearsPlus != null) {
            val yrs = yearsPlus.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (yrs != null) {
                parsedMonths = (yrs * 12.0).roundToInt() + if (norm.contains('+')) 6 else 0
            }
        } else if (monthsMatch != null) {
            val m = monthsMatch.groupValues[1].toIntOrNull()
            if (m != null) {
                parsedMonths = if (norm.contains("до")) max(1, (m / 2.0).roundToInt()) else m
            }
        }

        if (norm.contains("нович") || norm.contains("начина") || norm.contains("beginner")) {
            return ParsedLevelText(ResolvedLevelTier.BEGINNER, parsedMonths ?: 3)
        }
        if (
            norm.contains("продвин") ||
            norm.contains("опыт") ||
            norm.contains("advanced") ||
            norm.contains("3+")
        ) {
            return ParsedLevelText(ResolvedLevelTier.ADVANCED, parsedMonths ?: 42)
        }
        if (
            norm.contains("средн") ||
            norm.contains("продолж") ||
            norm.contains("intermediate") ||
            norm.contains("1-3")
        ) {
            return ParsedLevelText(ResolvedLevelTier.INTERMEDIATE, parsedMonths ?: 18)
        }

        return ParsedLevelText(ResolvedLevelTier.UNKNOWN, parsedMonths)
    }

    private fun resolveGoalFocus(rawGoal: String?): GoalFocusType {
        val norm = normalizeToken(rawGoal)
        if (norm.isEmpty()) return GoalFocusType.GENERAL
        if (
            norm == "athletic_performance" ||
            norm.contains("спорт") ||
            norm.contains("результ") ||
            norm.contains("взрыв") ||
            norm.contains("мощн") ||
            norm.contains("плиометр") ||
            norm.contains("скорост")
        ) {
            return GoalFocusType.EXPLOSIVE_POWER
        }
        if (norm == "strength" || norm.contains("сил")) return GoalFocusType.STRENGTH
        if (norm.contains("мышц") || norm.contains("масс") || norm.contains("гипертроф")) {
            return GoalFocusType.HYPERTROPHY
        }
        if (norm == "endurance" || norm.contains("вынослив") || norm.contains("рельеф") || norm.contains("похуд")) {
            return GoalFocusType.ENDURANCE
        }
        return GoalFocusType.GENERAL
    }

    private fun detectSportsInNotes(notes: String?): List<SportType> {
        val norm = normalizeToken(notes)
        if (norm.isEmpty()) return emptyList()
        val found = mutableListOf<SportType>()
        if (norm.contains("бокс") || norm.contains("единобор") || norm.contains("мма") || norm.contains("борьб")) {
            found.add(SportType.BOXING)
        }
        if (norm.contains("бег") || norm.contains("марафон")) found.add(SportType.RUNNING)
        if (norm.contains("плаван") || norm.contains("бассейн")) found.add(SportType.SWIMMING)
        if (norm.contains("баскетбол")) found.add(SportType.BASKETBALL)
        if (norm.contains("вело")) found.add(SportType.CYCLING)
        return found
    }

    fun resolveTrainingExperienceProfile(
        snapshot: StartingWeightSnapshot,
        experience: String? = null,
        trainingExperienceMonths: Int? = null,
        priorSports: List<SportType>? = null,
        now: LocalDate = LocalDate.now(),
    ): ResolvedAthleteExperience {
        val profile = snapshot.profile
        val userParams = snapshot.userParameters
        val sessions = snapshot.sessions
        val sportSessions = snapshot.sportSessions
        val weeklySchedule = snapshot.weeklySchedule

        val fromReq = resolveLevelFromText(experience)
        val fromParams = resolveLevelFromText(userParams?.level)
        val fromProfile = resolveLevelFromText(profile?.experienceLevel)

        val chosenLevel = when {
            fromReq.tier != ResolvedLevelTier.UNKNOWN -> fromReq
            fromParams.tier != ResolvedLevelTier.UNKNOWN -> fromParams
            else -> fromProfile
        }

        val explicitMonths = listOfNotNull(
            trainingExperienceMonths?.takeIf { it >= 0 },
            userParams?.trainingExperienceMonths?.takeIf { it >= 0 },
            profile?.trainingExperienceMonths?.takeIf { it >= 0 },
        ).firstOrNull()

        var experienceMonths: Int? = explicitMonths ?: chosenLevel.parsedMonths

        var resolvedTier = chosenLevel.tier
        if (resolvedTier == ResolvedLevelTier.UNKNOWN && explicitMonths != null) {
            resolvedTier = when {
                explicitMonths < 9 -> ResolvedLevelTier.BEGINNER
                explicitMonths < 30 -> ResolvedLevelTier.INTERMEDIATE
                else -> ResolvedLevelTier.ADVANCED
            }
        }

        val completedStrengthSessions = sessions.filter { session ->
            session.status == WorkoutSessionStatus.COMPLETED &&
                session.exercises.any { ex ->
                    ex.skipped != true && ex.sets.any { st ->
                        val w = st.weightKg
                        st.completed && w != null && w.isFinite() && w > 0.0
                    }
                }
        }

        val hasVerifiedStrengthHistory = completedStrengthSessions.isNotEmpty()

        if (experienceMonths == null && hasVerifiedStrengthHistory) {
            val oldestDate = completedStrengthSessions.mapNotNull { it.date.takeIf(String::isNotBlank) }.minOrNull()
            val oldestAgo = oldestDate?.let { DateUtils.getCalendarDaysAgo(it, now) }
            if (oldestAgo != null && oldestAgo > 0L) {
                experienceMonths = max(1, (oldestAgo / 30.0).roundToInt())
            }
        }

        val sportSet = LinkedHashSet<SportType>()
        fun addSport(st: SportType?) {
            if (st != null && st != SportType.STRENGTH && st != SportType.REST) {
                sportSet.add(st)
            }
        }
        priorSports.orEmpty().forEach(::addSport)
        userParams?.priorSports.orEmpty().forEach(::addSport)
        profile?.priorSports.orEmpty().forEach(::addSport)
        sportSessions.forEach { addSport(it.sportType) }
        weeklySchedule.forEach { day -> day.activities.forEach { addSport(it.sportType) } }
        detectSportsInNotes(userParams?.notes).forEach(::addSport)

        val hasRecentNonStrengthFatigue = sportSessions.any { sp ->
            if (sp.status != SportSessionStatus.COMPLETED) return@any false
            if (sp.sportType == SportType.STRENGTH || sp.sportType == SportType.REST) return@any false
            val daysAgo = if (sp.date.isNotBlank()) DateUtils.getCalendarDaysAgo(sp.date, now) else null
            if (daysAgo == null || daysAgo < 0L || daysAgo > 2L) return@any false
            val rpe = sp.rpe
            sp.intensity == com.formcore.core.model.ActivityIntensity.HIGH ||
                (rpe != null && rpe >= 7) ||
                (sp.actualDurationMinutes ?: sp.plannedDurationMinutes) >= 60
        }

        return ResolvedAthleteExperience(
            levelTier = resolvedTier,
            experienceMonths = experienceMonths,
            hasVerifiedStrengthHistory = hasVerifiedStrengthHistory,
            strengthSessionsCount = completedStrengthSessions.size,
            nonStrengthSports = sportSet.toList(),
            hasRecentNonStrengthFatigue = hasRecentNonStrengthFatigue,
        )
    }

    private fun resolveEquipmentModality(eq: String?, isBodyweight: Boolean): EquipmentModality {
        val clean = (eq ?: "").trim().lowercase()
        return when (clean) {
            "barbell" -> EquipmentModality.BARBELL
            "dumbbells_adjustable", "dumbbells_fixed" -> EquipmentModality.DUMBBELLS
            "gym_machines" -> EquipmentModality.MACHINE
            "crossover" -> EquipmentModality.CABLE
            "kettlebells" -> EquipmentModality.KETTLEBELL
            "resistance_bands" -> EquipmentModality.BAND
            "bodyweight", "pullup_bar", "dip_bars" -> EquipmentModality.BODYWEIGHT
            "bench" -> if (isBodyweight) EquipmentModality.BODYWEIGHT else EquipmentModality.BARBELL
            "jump_rope", "other" -> EquipmentModality.OTHER
            else -> if (isBodyweight) EquipmentModality.BODYWEIGHT else EquipmentModality.OTHER
        }
    }

    fun getExerciseBiomechanicalProfile(
        exerciseId: String? = null,
        name: String? = null,
        targetMuscle: String? = null,
        isBodyweight: Boolean? = null,
        requiredEquipment: String? = null,
        catalogEntry: UnifiedExerciseEntry? = null,
    ): BiomechanicalProfile {
        val id = (catalogEntry?.id ?: exerciseId ?: "").trim().lowercase()
        val normName = normalizeToken(catalogEntry?.name ?: name)
        val reqEq = requiredEquipment?.trim()?.takeIf { it.isNotEmpty() }
            ?: catalogEntry?.requiredEquipment?.rawKey
            ?: ""
        val resolvedBw = isBodyweight ?: catalogEntry?.isBodyweight ?: false
        val modality = resolveEquipmentModality(reqEq, resolvedBw)
        val muscle = MuscleNormalizer.normalizeMuscleKeyPure(targetMuscle ?: catalogEntry?.primaryMuscle?.rawKey)
        val typeNorm = normalizeToken(catalogEntry?.type)
        val isCompound = !typeNorm.contains("изоляц") && !typeNorm.contains("функц")
        val isUnilateral = id in UNILATERAL_EXERCISE_IDS

        var minFloorKg = 2.0
        var defaultStepKg = 2.5
        when (modality) {
            EquipmentModality.BARBELL -> {
                minFloorKg = when {
                    id in COMPOUND_BARBELL_MIN_20KG_IDS -> 20.0
                    id in LIGHT_BARBELL_10KG_IDS -> 10.0
                    id == "plate_front_raise" -> 5.0
                    else -> 15.0
                }
                defaultStepKg = 2.5
            }
            EquipmentModality.DUMBBELLS -> {
                minFloorKg = 2.0
                defaultStepKg = 2.0
            }
            EquipmentModality.KETTLEBELL -> {
                minFloorKg = 4.0
                defaultStepKg = 4.0
            }
            EquipmentModality.MACHINE, EquipmentModality.CABLE -> {
                minFloorKg = 5.0
                defaultStepKg = 2.5
            }
            else -> {}
        }

        var pattern: MovementPattern? = null
        when {
            id == "preacher_bench_curl" -> {
                pattern = MovementPattern.BICEPS_CURL
                minFloorKg = 10.0
                defaultStepKg = 2.5
            }
            id.contains("bench_press") ||
                id == "bench_press" ||
                id == "incline_dumbbells" ||
                id == "machine_chest_press_seated" ||
                id == "close_grip_bench_press_triceps" ||
                normName.contains("жим лежа") ||
                (normName.contains("жим гантелей") && (muscle == MuscleGroup.CHEST || muscle == MuscleGroup.CHEST_UPPER || muscle == MuscleGroup.CHEST_LOWER)) -> {
                pattern = MovementPattern.HORIZONTAL_PRESS
            }
            id.contains("flyes") || id == "cable_crossover" || id == "machine_pec_deck" -> {
                pattern = MovementPattern.CHEST_FLY
            }
            id.contains("shoulder_press") || id.contains("overhead_press") || id == "military_press" || id == "seated_dumbbell_press" -> {
                pattern = MovementPattern.VERTICAL_PRESS
            }
            id.contains("lateral_raise") || id == "lateral_raises" -> {
                pattern = MovementPattern.LATERAL_RAISE
            }
            id.contains("front_raise") -> {
                pattern = MovementPattern.FRONT_RAISE
            }
            id.contains("rear_delt") || id == "machine_reverse_fly_pec_deck" || id == "cable_face_pull" || id == "face_pull_traps" -> {
                pattern = MovementPattern.REAR_DELT_FLY
            }
            id.contains("lat_pulldown") -> {
                pattern = MovementPattern.VERTICAL_PULL
            }
            id.contains("_row") || id.contains("row_") || id == "barbell_row" || id == "dumbbell_row_single" || id == "t_bar_row" -> {
                pattern = MovementPattern.HORIZONTAL_ROW
            }
            id.contains("pullover") -> {
                pattern = MovementPattern.BACK_PULLOVER
            }
            id == "leg_press_machine" || id == "leg_press_calf_raise" -> {
                pattern = if (id == "leg_press_calf_raise") MovementPattern.CALF_RAISE else MovementPattern.LEG_PRESS_SLED
            }
            id == "leg_extensions_seated" -> {
                pattern = MovementPattern.LEG_EXTENSION
            }
            id in setOf(
                "barbell_back_squats", "barbell_front_squats", "pause_squats",
                "goblet_squats", "dumbbell_squats", "sumo_squats_dumbbell",
                "hack_squats", "smith_machine_squats",
            ) -> {
                pattern = MovementPattern.KNEE_SQUAT_BILATERAL
            }
            id.contains("lunges") || id.contains("split_squats") || id == "step_ups_box" -> {
                pattern = MovementPattern.KNEE_LUNGE_UNILATERAL
            }
            id.contains("romanian_deadlift") || id.contains("deadlift") || id == "good_morning_light" -> {
                pattern = MovementPattern.HIP_HINGE
            }
            id.contains("glute_bridge") || id.contains("hip_thrust") -> {
                pattern = MovementPattern.HIP_THRUST
            }
            id.contains("leg_curls") -> {
                pattern = MovementPattern.LEG_CURL
            }
            id == "seated_hip_abduction_machine" -> {
                pattern = MovementPattern.GLUTE_ABDUCTION
            }
            id.contains("curl") && (muscle == MuscleGroup.BICEPS || muscle == MuscleGroup.BRACHIALIS || id.contains("reverse_barbell_curl")) -> {
                pattern = MovementPattern.BICEPS_CURL
            }
            id.contains("tricep") || id == "skull_crusher_flat" || id == "french_press_seated" -> {
                pattern = MovementPattern.TRICEPS_EXTENSION
            }
            id.contains("wrist_") || id.contains("forearm_") -> {
                pattern = MovementPattern.WRIST_ISOLATION
            }
            id == "farmers_walk" || id == "dumbbell_hold_grip" -> {
                pattern = MovementPattern.GRIP_CARRY
            }
            id.contains("calf_raise") || id == "tibialis_raise_seated" -> {
                pattern = MovementPattern.CALF_RAISE
            }
            id.contains("shrugs") -> {
                pattern = MovementPattern.SHRUG
            }
            id in setOf("cable_kneeling_crunch", "machine_ab_crunch", "pallof_press", "dumbbell_side_bends") -> {
                pattern = MovementPattern.CORE_WEIGHTED
            }
        }

        return BiomechanicalProfile(
            pattern = pattern,
            modality = modality,
            isUnilateral = isUnilateral,
            isCompound = isCompound,
            minFloorKg = minFloorKg,
            defaultStepKg = defaultStepKg,
        )
    }

    private fun getEquipmentAdjustment(
        requiredEquipment: String?,
        equipmentList: List<EquipmentItem>,
        modality: EquipmentModality,
        fallbackStepKg: Double,
        fallbackMinKg: Double,
    ): EquipmentBounds {
        val clean = (requiredEquipment ?: "").trim()
        val matched = equipmentList.firstOrNull { it.id.rawKey == clean }

        val minKg = matched?.minWeightKg?.takeIf { it.isFinite() && it > 0.0 }?.let { max(fallbackMinKg, it) }
            ?: fallbackMinKg

        val matchedMaxKg = matched?.maxWeightKg
        val matchedSingleDbKg = matched?.singleDumbbellWeightKg
        val maxKg = when {
            matchedMaxKg != null && matchedMaxKg.isFinite() && matchedMaxKg > 0.0 -> matchedMaxKg
            matchedSingleDbKg != null && matchedSingleDbKg.isFinite() && matchedSingleDbKg > 0.0 && modality == EquipmentModality.DUMBBELLS ->
                matchedSingleDbKg
            else -> null
        }

        val stepKg = matched?.weightStepKg?.takeIf { it.isFinite() && it > 0.0 } ?: fallbackStepKg
        return EquipmentBounds(minKg = minKg, maxKg = maxKg, stepKg = stepKg)
    }

    private fun clampToEquipmentBounds(weightKg: Double, bounds: EquipmentBounds): Double {
        val effectiveStep = if (bounds.stepKg == 2.0 && weightKg < 6.0) 1.0 else bounds.stepKg
        var adjusted = roundToStep(weightKg, effectiveStep, bounds.minKg)
        if (bounds.maxKg != null && adjusted > bounds.maxKg) {
            adjusted = max(bounds.minKg, roundToStep(bounds.maxKg, effectiveStep, bounds.minKg))
        }
        return adjusted
    }

    fun buildTrialRampWeights(
        workingWeightKg: Double,
        setsCount: Int,
        minFloorKg: Double,
        maxCapKg: Double?,
        stepKg: Double,
    ): List<Double> {
        val count = max(1, setsCount)
        val target = clampToEquipmentBounds(
            workingWeightKg,
            EquipmentBounds(minKg = minFloorKg, maxKg = maxCapKg, stepKg = stepKg),
        )

        if (count == 1) return listOf(target)

        if (count == 2) {
            val probe1 = min(
                target,
                clampToEquipmentBounds(
                    target * 0.75,
                    EquipmentBounds(minKg = minFloorKg, maxKg = target, stepKg = stepKg),
                ),
            )
            return listOf(probe1, target)
        }

        val probe1 = min(
            target,
            clampToEquipmentBounds(
                target * 0.65,
                EquipmentBounds(minKg = minFloorKg, maxKg = target, stepKg = stepKg),
            ),
        )
        val probe2 = min(
            target,
            max(
                probe1,
                clampToEquipmentBounds(
                    target * 0.85,
                    EquipmentBounds(minKg = minFloorKg, maxKg = target, stepKg = stepKg),
                ),
            ),
        )

        return List(count) { idx ->
            when (idx) {
                0 -> probe1
                1 -> probe2
                else -> target
            }
        }
    }

    private fun getSortedCompletedSessionsNewestFirst(sessions: List<WorkoutSession>): List<WorkoutSession> =
        sessions.withIndex()
            .filter { (_, s) -> s.status == WorkoutSessionStatus.COMPLETED && s.exercises.isNotEmpty() }
            .sortedWith { a, b ->
                val dateA = a.value.date.trim()
                val dateB = b.value.date.trim()
                if (dateA != dateB) return@sortedWith dateB.compareTo(dateA)

                val timeA = parseSessionStartTime(a.value.startTime)
                val timeB = parseSessionStartTime(b.value.startTime)
                if (timeA.isNotEmpty() && timeB.isNotEmpty() && timeA != timeB) return@sortedWith timeB.compareTo(timeA)

                val compA = a.value.completedAt ?: 0L
                val compB = b.value.completedAt ?: 0L
                if (compA != compB) return@sortedWith compB.compareTo(compA)
                if (timeA != timeB) return@sortedWith timeB.compareTo(timeA)
                a.index.compareTo(b.index)
            }
            .map { it.value }

    private fun findExactReliableHistory(
        request: StartingWeightRequest,
        snapshot: StartingWeightSnapshot,
        targetCatalog: UnifiedExerciseEntry?,
    ): ExactHistoryMatch? {
        val sorted = getSortedCompletedSessionsNewestFirst(snapshot.sessions)
        val customExercises = snapshot.customExercises

        val rawTargetId = if (isPositionalSyntheticId(request.exerciseId)) null else request.exerciseId?.trim()
        val targetNormName = normalizeToken(request.exerciseName)
        val targetNormMuscle = MuscleNormalizer.normalizeMuscleKeyPure(
            request.targetMuscle ?: targetCatalog?.primaryMuscle?.rawKey,
        )
        val isAmbiguousName = rawTargetId == null &&
            targetNormName.isNotEmpty() &&
            UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                exerciseId = null,
                exerciseName = request.exerciseName,
                customExercises = customExercises,
                preferredPrimaryMuscle = null,
            ).status == ExerciseLookupStatus.AMBIGUOUS_NAME

        val allowZeroWeight = request.isBodyweight ?: targetCatalog?.isBodyweight ?: false

        for (session in sorted) {
            for (ex in session.exercises) {
                if (ex.skipped == true || ex.sets.isEmpty()) continue

                val rawExId = if (isPositionalSyntheticId(ex.exerciseId)) null else ex.exerciseId.trim()
                val exLookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                    exerciseId = rawExId,
                    exerciseName = ex.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = ex.targetMuscle.rawKey,
                )
                val exNormName = normalizeToken(ex.name)
                val exNormMuscle = MuscleNormalizer.normalizeMuscleKeyPure(
                    ex.targetMuscle.rawKey.ifBlank { exLookup.entry?.primaryMuscle?.rawKey },
                )

                var isMatch = when {
                    rawTargetId != null && rawExId != null -> rawTargetId == rawExId
                    targetCatalog != null && exLookup.entry != null -> targetCatalog.id == exLookup.entry.id
                    else -> targetNormName.isNotEmpty() && exNormName == targetNormName
                }
                if (isMatch && rawTargetId == null && targetCatalog == null && isAmbiguousName &&
                    targetNormMuscle != null && exNormMuscle != null
                ) {
                    isMatch = targetNormMuscle == exNormMuscle
                }
                if (!isMatch) continue

                val completedSets = ex.sets.filter { st ->
                    val w = st.weightKg ?: return@filter false
                    st.completed && w.isFinite() && w >= 0.0 && (allowZeroWeight || w > 0.0)
                }
                if (completedSets.isEmpty()) continue

                val normalizedSets = completedSets.mapIndexed { idx, st ->
                    val w = st.weightKg ?: 0.0
                    val r = st.reps.coerceAtLeast(0)
                    ExerciseSet(
                        setNumber = if (st.setNumber > 0) st.setNumber else idx + 1,
                        weightKg = w,
                        reps = r,
                        completed = false,
                        previousWeightKg = w,
                        previousReps = r,
                    )
                }
                val lastW = normalizedSets.last().weightKg ?: 0.0
                return ExactHistoryMatch(
                    sessionId = session.id,
                    sessionDate = session.date,
                    sets = normalizedSets,
                    lastWeightKg = lastW,
                )
            }
        }
        return null
    }

    private fun getCrossModalityTransferFactor(
        sourceModality: EquipmentModality,
        targetModality: EquipmentModality,
        targetPattern: MovementPattern?,
        sourcePattern: MovementPattern?,
    ): Double? {
        if (sourceModality == EquipmentModality.BODYWEIGHT ||
            targetModality == EquipmentModality.BODYWEIGHT ||
            sourceModality == EquipmentModality.BAND ||
            targetModality == EquipmentModality.BAND ||
            sourceModality == EquipmentModality.OTHER ||
            targetModality == EquipmentModality.OTHER
        ) {
            return null
        }

        // Никогда не переносим вес из тренажёров нижней части тела (жим ногами, гакк) в свободные приседания/тяги со штангой
        if ((sourceModality == EquipmentModality.MACHINE || sourcePattern == MovementPattern.LEG_PRESS_SLED) &&
            targetModality == EquipmentModality.BARBELL &&
            (targetPattern == MovementPattern.KNEE_SQUAT_BILATERAL || targetPattern == MovementPattern.HIP_HINGE)
        ) {
            return null
        }

        if (sourceModality == targetModality) return 0.85
        if (sourceModality == EquipmentModality.BARBELL && targetModality == EquipmentModality.DUMBBELLS) return 0.34
        if (sourceModality == EquipmentModality.DUMBBELLS && targetModality == EquipmentModality.BARBELL) return 1.85

        if ((sourceModality == EquipmentModality.BARBELL && (targetModality == EquipmentModality.MACHINE || targetModality == EquipmentModality.CABLE)) ||
            ((sourceModality == EquipmentModality.MACHINE || sourceModality == EquipmentModality.CABLE) && targetModality == EquipmentModality.BARBELL)
        ) {
            return if (sourceModality == EquipmentModality.BARBELL) 0.72 else 0.78
        }

        if ((sourceModality == EquipmentModality.DUMBBELLS && (targetModality == EquipmentModality.MACHINE || targetModality == EquipmentModality.CABLE)) ||
            ((sourceModality == EquipmentModality.MACHINE || sourceModality == EquipmentModality.CABLE) && targetModality == EquipmentModality.DUMBBELLS)
        ) {
            return if (sourceModality == EquipmentModality.DUMBBELLS) 1.8 else 0.42
        }

        if ((sourceModality == EquipmentModality.MACHINE && targetModality == EquipmentModality.CABLE) ||
            (sourceModality == EquipmentModality.CABLE && targetModality == EquipmentModality.MACHINE)
        ) {
            return 0.8
        }

        return null
    }

    private fun findSimilarExerciseTransfer(
        request: StartingWeightRequest,
        snapshot: StartingWeightSnapshot,
        targetCatalog: UnifiedExerciseEntry?,
        targetBio: BiomechanicalProfile,
        bounds: EquipmentBounds,
        experience: ResolvedAthleteExperience,
        now: LocalDate,
    ): SimilarTransferResult? {
        if (targetBio.pattern == null ||
            targetBio.modality == EquipmentModality.BODYWEIGHT ||
            targetBio.modality == EquipmentModality.BAND
        ) {
            return null
        }
        val targetIsBw = request.isBodyweight ?: targetCatalog?.isBodyweight ?: false
        if (targetIsBw) return null

        val customExercises = snapshot.customExercises
        val sorted = getSortedCompletedSessionsNewestFirst(snapshot.sessions)
        val targetPrimaryMuscle = MuscleNormalizer.normalizeMuscleKeyPure(
            request.targetMuscle ?: targetCatalog?.primaryMuscle?.rawKey,
        )
        val targetAltNames = targetCatalog?.alternatives.orEmpty().map(::normalizeToken).toSet()

        for (session in sorted) {
            for (ex in session.exercises) {
                if (ex.skipped == true || ex.sets.isEmpty()) continue

                val rawExId = if (isPositionalSyntheticId(ex.exerciseId)) null else ex.exerciseId.trim()
                val exCatalog = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                    exerciseId = rawExId,
                    exerciseName = ex.name,
                    customExercises = customExercises,
                    preferredPrimaryMuscle = ex.targetMuscle.rawKey,
                ).entry

                if (targetCatalog != null && exCatalog != null && targetCatalog.id == exCatalog.id) continue

                val sourceBwOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    customExercises = customExercises,
                )
                val sourceIsBw = ex.isBodyweight
                if (sourceBwOnly || sourceIsBw) continue

                val sourceBio = getExerciseBiomechanicalProfile(
                    exerciseId = ex.exerciseId,
                    name = ex.name,
                    targetMuscle = ex.targetMuscle.rawKey,
                    isBodyweight = ex.isBodyweight,
                    requiredEquipment = ex.requiredEquipment?.rawKey,
                    catalogEntry = exCatalog,
                )
                if (sourceBio.pattern == null) continue
                if (sourceBio.isUnilateral != targetBio.isUnilateral) continue

                val samePattern = sourceBio.pattern == targetBio.pattern
                val sourcePrimaryMuscle = MuscleNormalizer.normalizeMuscleKeyPure(
                    ex.targetMuscle.rawKey.ifBlank { exCatalog?.primaryMuscle?.rawKey },
                )
                val sourceAltNames = exCatalog?.alternatives.orEmpty().map(::normalizeToken).toSet()
                val isDirectAlternative =
                    (targetCatalog != null && normalizeToken(targetCatalog.name) in sourceAltNames) ||
                        (exCatalog != null && normalizeToken(exCatalog.name) in targetAltNames) ||
                        (exCatalog != null && normalizeToken(exCatalog.id) in targetAltNames)
                val sameBroadClass = sourceBio.isCompound == targetBio.isCompound
                val sameMuscle = targetPrimaryMuscle != null && sourcePrimaryMuscle != null && targetPrimaryMuscle == sourcePrimaryMuscle

                if (!samePattern && !(isDirectAlternative && sameBroadClass && sameMuscle)) continue

                val transferFactor = getCrossModalityTransferFactor(
                    sourceModality = sourceBio.modality,
                    targetModality = targetBio.modality,
                    targetPattern = targetBio.pattern,
                    sourcePattern = sourceBio.pattern,
                ) ?: continue

                val validSets = ex.sets.filter { st ->
                    val w = st.weightKg
                    st.completed && w != null && w.isFinite() && w > 0.0 && st.reps > 0
                }
                if (validSets.isEmpty()) continue

                val weights = validSets.mapNotNull { it.weightKg }.sorted()
                val representativeWeight = weights[(weights.size - 1) / 2]
                val avgReps = validSets.sumOf { max(1, it.reps) }.toDouble() / validSets.size

                var converted = representativeWeight * transferFactor
                val targetReps = max(1, request.targetReps).toDouble()
                if (abs(targetReps - avgReps) >= 2.0) {
                    val repFactor = if (avgReps <= 12.0 && targetReps <= 12.0) {
                        (1.0 + avgReps / 30.0) / (1.0 + targetReps / 30.0)
                    } else {
                        sqrt(avgReps / targetReps)
                    }
                    converted *= clampDouble(repFactor, 0.75, 1.08)
                }

                val daysAgo = if (session.date.isNotBlank()) DateUtils.getCalendarDaysAgo(session.date, now) else null
                if (daysAgo != null && daysAgo > 21L) {
                    converted *= 0.85
                }

                if (CoreMath.isConservativeAgeMode(snapshot.profile?.age)) {
                    converted *= 0.85
                }

                val refWeight = targetCatalog?.defaultWeight ?: 0.0
                if (refWeight > 0.0) {
                    val capRatio = if (experience.levelTier == ResolvedLevelTier.BEGINNER) 0.65 else 0.88
                    converted = min(converted, refWeight * capRatio)
                }

                val finalWorking = clampToEquipmentBounds(converted, bounds)
                val safety = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                    exercise = ExerciseSafetyCandidate(
                        exerciseId = request.exerciseId ?: targetCatalog?.id,
                        name = request.exerciseName,
                        targetMuscle = request.targetMuscle ?: targetCatalog?.primaryMuscle?.rawKey,
                        secondaryMuscles = request.secondaryMuscles
                            ?: targetCatalog?.secondaryMuscles?.map { it.rawKey }.orEmpty(),
                        requiredEquipment = request.requiredEquipment ?: targetCatalog?.requiredEquipment?.rawKey,
                        isBodyweight = targetIsBw,
                    ),
                    proposedWeightKg = finalWorking,
                    currentSetWeightKg = null,
                    data = toSafetySnapshot(snapshot),
                    now = now,
                )
                if (!safety.allowed) continue

                val repWDisplay = if (representativeWeight % 1.0 == 0.0) {
                    representativeWeight.toInt().toString()
                } else {
                    representativeWeight.toString()
                }
                return SimilarTransferResult(
                    workingWeightKg = finalWorking,
                    sourceName = ex.name,
                    reason = "На основе похожего упражнения «${ex.name}» ($repWDisplay кг × ${avgReps.roundToInt()}) с учётом оборудования и пробных подходов",
                )
            }
        }
        return null
    }

    private fun estimateConservativeProfileWeight(
        request: StartingWeightRequest,
        snapshot: StartingWeightSnapshot,
        targetCatalog: UnifiedExerciseEntry?,
        targetBio: BiomechanicalProfile,
        bounds: EquipmentBounds,
        experience: ResolvedAthleteExperience,
        now: LocalDate,
    ): ProfileEstimateResult? {
        if (experience.levelTier == ResolvedLevelTier.UNKNOWN) return null

        val targetIsBw = request.isBodyweight ?: targetCatalog?.isBodyweight ?: false
        if (targetIsBw) return null
        if (targetBio.modality == EquipmentModality.BAND || targetBio.modality == EquipmentModality.OTHER) return null

        val refWeight = targetCatalog?.defaultWeight ?: 0.0
        if (!refWeight.isFinite() || refWeight <= 0.0) return null

        val rawBodyWeight = snapshot.profile?.weightKg ?: 0.0
        val hasValidBodyWeight = rawBodyWeight.isFinite() && rawBodyWeight >= 35.0
        if (!hasValidBodyWeight && !experience.hasVerifiedStrengthHistory) return null

        val effectiveBw = if (hasValidBodyWeight) rawBodyWeight else 68.0
        val bwFactor = clampDouble(effectiveBw / 75.0, 0.65, 1.25)

        val levelFactor = when (experience.levelTier) {
            ResolvedLevelTier.BEGINNER -> {
                val m = experience.experienceMonths ?: 3
                when {
                    m <= 2 -> 0.28
                    m <= 6 -> 0.34
                    else -> 0.40
                }
            }
            ResolvedLevelTier.INTERMEDIATE -> if (experience.hasVerifiedStrengthHistory) 0.56 else 0.44
            ResolvedLevelTier.ADVANCED -> if (experience.hasVerifiedStrengthHistory) 0.68 else 0.48
            ResolvedLevelTier.UNKNOWN -> 0.34
        }

        val effectiveGoal = request.goal ?: snapshot.userParameters?.goal ?: snapshot.profile?.fitnessGoal
        val goalFocus = resolveGoalFocus(effectiveGoal)
        val goalFactor = when (goalFocus) {
            GoalFocusType.ENDURANCE -> 0.80
            GoalFocusType.GENERAL -> 0.90
            GoalFocusType.STRENGTH -> if (experience.levelTier == ResolvedLevelTier.BEGINNER) 0.94 else 1.06
            GoalFocusType.HYPERTROPHY -> 1.0
            GoalFocusType.EXPLOSIVE_POWER -> if (experience.levelTier == ResolvedLevelTier.BEGINNER) 0.85 else 0.92
        }

        val defaultReps = max(1, targetCatalog?.defaultReps ?: 10).toDouble()
        val targetReps = max(1, request.targetReps).toDouble()
        val repScale = clampDouble((defaultReps / targetReps).pow(0.45), 0.78, 1.08)

        var rawEstimate = refWeight * bwFactor * levelFactor * goalFactor * repScale

        if (experience.hasRecentNonStrengthFatigue) {
            rawEstimate *= 0.90
        }
        if (CoreMath.isConservativeAgeMode(snapshot.profile?.age)) {
            rawEstimate *= 0.85
        }

        val hardMaxRatio = if (CoreMath.isConservativeAgeMode(snapshot.profile?.age)) 0.55 else 0.78
        rawEstimate = min(rawEstimate, refWeight * hardMaxRatio)

        val workingWeightKg = clampToEquipmentBounds(rawEstimate, bounds)
        val safety = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
            exercise = ExerciseSafetyCandidate(
                exerciseId = request.exerciseId ?: targetCatalog?.id,
                name = request.exerciseName,
                targetMuscle = request.targetMuscle ?: targetCatalog?.primaryMuscle?.rawKey,
                secondaryMuscles = request.secondaryMuscles
                    ?: targetCatalog?.secondaryMuscles?.map { it.rawKey }.orEmpty(),
                requiredEquipment = request.requiredEquipment ?: targetCatalog?.requiredEquipment?.rawKey,
                isBodyweight = targetIsBw,
            ),
            proposedWeightKg = workingWeightKg,
            currentSetWeightKg = null,
            data = toSafetySnapshot(snapshot),
            now = now,
        )
        if (!safety.allowed) return null

        val tierLabel = when (experience.levelTier) {
            ResolvedLevelTier.BEGINNER -> "новичка"
            ResolvedLevelTier.INTERMEDIATE -> "среднего уровня"
            ResolvedLevelTier.ADVANCED -> "опытного атлета"
            ResolvedLevelTier.UNKNOWN -> "пользователя"
        }
        val sportNote = when {
            experience.nonStrengthSports.isNotEmpty() && !experience.hasVerifiedStrengthHistory ->
                "; учтён несиловой спортивный опыт без завышения силовых весов"
            experience.hasRecentNonStrengthFatigue ->
                "; учтена недавняя нагрузка в других видах спорта"
            else -> ""
        }
        val weightLabel = if (workingWeightKg % 1.0 == 0.0) "${workingWeightKg.toInt()}" else "$workingWeightKg"
        return ProfileEstimateResult(
            workingWeightKg = workingWeightKg,
            reason = "Осторожный стартовый ориентир для $tierLabel ($weightLabel кг) с постепенным выходом через пробные подходы$sportNote",
        )
    }

    private fun formatKgLabel(kg: Double): String =
        if (kg % 1.0 == 0.0) "${kg.toInt()} кг" else "$kg кг"

    fun recommendStartingWeight(
        request: StartingWeightRequest,
        snapshot: StartingWeightSnapshot,
    ): StartingWeightRecommendation {
        val safeSetsCount = max(1, request.setsCount)
        val safeReps = max(1, request.targetReps)
        val customExercises = snapshot.customExercises

        val targetCatalog = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseId = if (isPositionalSyntheticId(request.exerciseId)) null else request.exerciseId,
            exerciseName = request.exerciseName,
            customExercises = customExercises,
            preferredPrimaryMuscle = request.targetMuscle,
        ).entry

        val bodyweightOnly = UnifiedExerciseCatalog.isBodyweightOnlyExercise(
            exerciseId = request.exerciseId,
            name = request.exerciseName,
            targetMuscle = request.targetMuscle,
            isBodyweight = request.isBodyweight,
            requiredEquipment = request.requiredEquipment,
            customExercises = customExercises,
        )

        val exactHistory = findExactReliableHistory(request, snapshot, targetCatalog)

        // 0. Strictly bodyweight-only: всегда 0 кг («Собственный вес»)
        if (bodyweightOnly) {
            val fallbackReps = exactHistory?.sets?.lastOrNull()?.reps
            val sets = List(safeSetsCount) { sIdx ->
                val matched = exactHistory?.sets?.getOrNull(sIdx)
                val prevReps = matched?.reps ?: fallbackReps
                ExerciseSet(
                    setNumber = sIdx + 1,
                    weightKg = 0.0,
                    reps = safeReps,
                    completed = false,
                    previousReps = prevReps,
                )
            }
            return StartingWeightRecommendation(
                source = StartingWeightSource.BODYWEIGHT_ONLY,
                workingWeightKg = 0.0,
                sets = sets,
                displayLabel = "Собственный вес",
                reason = "Упражнение выполняется строго с собственным весом тела",
                usedTrialRamp = false,
            )
        }

        // 0b. Ручной пользовательский targetWeight из редактора программы
        val isManualUserTarget =
            request.explicitTargetWeightOrigin != "auto" &&
                request.explicitTargetWeight != null &&
                request.explicitTargetWeight.isFinite() &&
                request.explicitTargetWeight > 0.0

        if (isManualUserTarget) {
            val explicitW = request.explicitTargetWeight!!
            val safetyDecision = SafetyGuard.evaluateWeightIncreaseSafetyFromData(
                exercise = ExerciseSafetyCandidate(
                    exerciseId = request.exerciseId ?: targetCatalog?.id,
                    name = request.exerciseName,
                    targetMuscle = request.targetMuscle ?: targetCatalog?.primaryMuscle?.rawKey,
                    secondaryMuscles = request.secondaryMuscles
                        ?: targetCatalog?.secondaryMuscles?.map { it.rawKey }.orEmpty(),
                    requiredEquipment = request.requiredEquipment ?: targetCatalog?.requiredEquipment?.rawKey,
                    isBodyweight = request.isBodyweight == true,
                ),
                proposedWeightKg = explicitW,
                currentSetWeightKg = null,
                data = toSafetySnapshot(snapshot),
                now = request.now,
            )

            if (safetyDecision.allowed) {
                return StartingWeightRecommendation(
                    source = StartingWeightSource.USER_TARGET,
                    workingWeightKg = explicitW,
                    sets = List(safeSetsCount) { sIdx ->
                        ExerciseSet(
                            setNumber = sIdx + 1,
                            weightKg = explicitW,
                            reps = safeReps,
                            completed = false,
                        )
                    },
                    displayLabel = formatKgLabel(explicitW),
                    reason = "Использован вес, заданный пользователем в программе",
                    usedTrialRamp = false,
                )
            }
        }

        // 1. Приоритет 1: последний достоверный рабочий вес этого же упражнения
        if (exactHistory != null && exactHistory.sets.isNotEmpty()) {
            val fallbackReps = exactHistory.sets.lastOrNull()?.reps
            val sets = List(safeSetsCount) { sIdx ->
                val matched = exactHistory.sets.getOrNull(sIdx)
                val rawW = matched?.weightKg ?: exactHistory.lastWeightKg
                val weightKg = rawW.takeIf { it.isFinite() && it >= 0.0 }
                val prevReps = matched?.reps ?: fallbackReps
                ExerciseSet(
                    setNumber = sIdx + 1,
                    weightKg = weightKg,
                    reps = safeReps,
                    completed = false,
                    previousWeightKg = weightKg,
                    previousReps = prevReps,
                )
            }
            val repWeights = sets.mapNotNull { it.weightKg?.takeIf(Double::isFinite) }
            val workingWeight = repWeights.lastOrNull() ?: exactHistory.lastWeightKg
            return StartingWeightRecommendation(
                source = StartingWeightSource.EXACT_HISTORY,
                workingWeightKg = workingWeight,
                sets = sets,
                displayLabel = if (workingWeight == 0.0) "Свой вес (0 кг)" else formatKgLabel(workingWeight),
                reason = "Последний сохранённый рабочий вес (${exactHistory.sessionDate})",
                usedTrialRamp = false,
            )
        }

        val targetBio = getExerciseBiomechanicalProfile(
            exerciseId = request.exerciseId,
            name = request.exerciseName,
            targetMuscle = request.targetMuscle,
            isBodyweight = request.isBodyweight,
            requiredEquipment = request.requiredEquipment,
            catalogEntry = targetCatalog,
        )

        val resolvedReqEq = request.requiredEquipment?.trim()?.takeIf { it.isNotEmpty() }
            ?: targetCatalog?.requiredEquipment?.rawKey
        val bounds = getEquipmentAdjustment(
            requiredEquipment = resolvedReqEq,
            equipmentList = snapshot.equipmentList,
            modality = targetBio.modality,
            fallbackStepKg = targetBio.defaultStepKg,
            fallbackMinKg = targetBio.minFloorKg,
        )
        val experience = resolveTrainingExperienceProfile(
            snapshot = snapshot,
            experience = request.experience,
            trainingExperienceMonths = request.trainingExperienceMonths,
            priorSports = request.priorSports,
            now = request.now,
        )

        // 2. Приоритет 2: история обоснованно похожих упражнений
        val similar = findSimilarExerciseTransfer(
            request = request,
            snapshot = snapshot,
            targetCatalog = targetCatalog,
            targetBio = targetBio,
            bounds = bounds,
            experience = experience,
            now = request.now,
        )
        if (similar != null) {
            val ramp = buildTrialRampWeights(
                workingWeightKg = similar.workingWeightKg,
                setsCount = safeSetsCount,
                minFloorKg = bounds.minKg,
                maxCapKg = bounds.maxKg,
                stepKg = bounds.stepKg,
            )
            val usedTrialRamp = ramp.size >= 2 && ramp.first() < ramp.last()
            val sets = ramp.mapIndexed { sIdx, w ->
                ExerciseSet(
                    setNumber = sIdx + 1,
                    weightKg = w,
                    reps = safeReps,
                    completed = false,
                    isAutoFilled = true,
                    note = if (usedTrialRamp && sIdx < ramp.lastIndex) {
                        "Пробный подход ${sIdx + 1}: плавный подбор нагрузки"
                    } else {
                        "Целевой ориентир по похожему упражнению"
                    },
                )
            }
            return StartingWeightRecommendation(
                source = StartingWeightSource.SIMILAR_EXERCISE,
                workingWeightKg = similar.workingWeightKg,
                sets = sets,
                displayLabel = formatKgLabel(similar.workingWeightKg),
                reason = similar.reason,
                usedTrialRamp = usedTrialRamp,
                similarSourceExerciseName = similar.sourceName,
            )
        }

        // 3. Приоритет 3: уровень подготовки, стаж и профиль (консервативный диапазон)
        val estimate = estimateConservativeProfileWeight(
            request = request,
            snapshot = snapshot,
            targetCatalog = targetCatalog,
            targetBio = targetBio,
            bounds = bounds,
            experience = experience,
            now = request.now,
        )
        if (estimate != null) {
            val ramp = buildTrialRampWeights(
                workingWeightKg = estimate.workingWeightKg,
                setsCount = safeSetsCount,
                minFloorKg = bounds.minKg,
                maxCapKg = bounds.maxKg,
                stepKg = bounds.stepKg,
            )
            val usedTrialRamp = ramp.size >= 2 && ramp.first() < ramp.last()
            val sets = ramp.mapIndexed { sIdx, w ->
                ExerciseSet(
                    setNumber = sIdx + 1,
                    weightKg = w,
                    reps = safeReps,
                    completed = false,
                    isAutoFilled = true,
                    note = if (usedTrialRamp && sIdx < ramp.lastIndex) {
                        "Пробный подход ${sIdx + 1}: проверка техники и запаса сил"
                    } else {
                        "Осторожный стартовый ориентир (подберите при необходимости)"
                    },
                )
            }
            return StartingWeightRecommendation(
                source = StartingWeightSource.PROFILE_ESTIMATE,
                workingWeightKg = estimate.workingWeightKg,
                sets = sets,
                displayLabel = formatKgLabel(estimate.workingWeightKg),
                reason = estimate.reason,
                usedTrialRamp = usedTrialRamp,
            )
        }

        // 4. Приоритет 4: недостаточно данных — не выдумываем вес
        return StartingWeightRecommendation(
            source = StartingWeightSource.NEEDS_SELECTION,
            workingWeightKg = null,
            sets = List(safeSetsCount) { sIdx ->
                ExerciseSet(
                    setNumber = sIdx + 1,
                    weightKg = null,
                    reps = safeReps,
                    completed = false,
                )
            },
            displayLabel = "Подберите вес",
            reason = "Недостаточно данных о силовом опыте и истории — начните с лёгкого пробного подхода и подберите вес вручную",
            usedTrialRamp = false,
        )
    }
}
