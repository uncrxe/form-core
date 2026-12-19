package com.formcore.core.domain

import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.SportType
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.WorkoutProgram
import java.time.LocalDate
import kotlin.math.roundToInt

enum class TrainingEnvironment { GYM, HOME, OUTDOOR, MIXED }
enum class ExperienceTier { BEGINNER, INTERMEDIATE, ADVANCED }
enum class GoalFocus { STRENGTH, HYPERTROPHY, ENDURANCE, GENERAL, EXPLOSIVE_POWER }

enum class ExerciseValidationRejectionReason {
    MISSING_IDENTIFIER,
    NOT_IN_CATALOG,
    ID_NAME_MISMATCH,
    INVALID_CATALOG_FIELDS,
    DUPLICATE_IN_DAY,
    EQUIPMENT_UNAVAILABLE,
    SAFETY_GUARD_VETO,
    INVALID_OUTPUT_FIELDS,
}

data class GeneratorParams(
    val goal: String,
    val daysPerWeek: Int,
    val duration: Int,
    val experience: String,
    val preferredDays: List<String> = emptyList(),
    val location: String? = null,
    val notes: String? = null,
    val age: Int? = null,
    val excludedExercises: List<String>? = null,
    val healthRestrictions: List<String>? = null,
    val preferredMuscles: List<MuscleGroup> = emptyList(),
    val trainingExperienceMonths: Int? = null,
    val priorSports: List<SportType>? = null,
)

data class ProposedProgramExercise(
    val exerciseId: String? = null,
    val name: String? = null,
    val targetMuscle: String? = null,
    val sets: Int? = null,
    val reps: Int? = null,
    val repsMin: Int? = null,
    val repsMax: Int? = null,
    val isTimed: Boolean = false,
    val restSeconds: Int? = null,
)

data class UnifiedValidationContext(
    val params: GeneratorParams,
    val customExercises: List<ExerciseLibraryItem>,
    val availableEquipmentSet: Set<String>,
    val safetyContext: SafetyUserContext,
    val usedExerciseIds: Set<String> = emptySet(),
    val usedExerciseNames: Set<String> = emptySet(),
    val programUseCounts: Map<String, Int> = emptyMap(),
)

data class ExerciseValidationResult(
    val valid: Boolean,
    val exercise: ProgramExerciseTemplate?,
    val catalogEntry: UnifiedExerciseEntry?,
    val reason: ExerciseValidationRejectionReason? = null,
)

data class CandidateScoringOptions(
    val slotIndexForMuscle: Int = 0,
    val preferWeightedOnly: Boolean = false,
    val isFallbackLevel: Boolean = false,
)

object LocalProgramGenerator {

    private val CORE_MUSCLE_GROUPS = setOf(
        MuscleGroup.ABS,
        MuscleGroup.OBLIQUES,
        MuscleGroup.LOWERBACK,
    )

    private val MUSCLE_FAMILY_EXPANSION: Map<MuscleGroup, List<MuscleGroup>> = mapOf(
        MuscleGroup.CHEST to listOf(
            MuscleGroup.CHEST,
            MuscleGroup.CHEST_UPPER,
            MuscleGroup.CHEST_MID,
            MuscleGroup.CHEST_LOWER,
        ),
        MuscleGroup.SHOULDERS to listOf(
            MuscleGroup.SHOULDERS,
            MuscleGroup.FRONT_DELTS,
            MuscleGroup.SIDE_DELTS,
        ),
        MuscleGroup.QUADS to listOf(
            MuscleGroup.QUADS,
            MuscleGroup.QUADS_RECTUS,
            MuscleGroup.QUADS_LATERALIS,
            MuscleGroup.QUADS_MEDIALIS,
        ),
        MuscleGroup.TRAPS to listOf(
            MuscleGroup.TRAPS,
            MuscleGroup.TRAPS_UPPER,
            MuscleGroup.TRAPS_MID,
            MuscleGroup.TRAPS_LOWER,
        ),
    )

    private fun normalizeNameForSet(name: String): String =
        name.trim().lowercase().replace('ё', 'е')

    fun buildAvailableEquipmentSet(equipmentIds: List<String>): Set<String> =
        equipmentIds.mapNotNull { it.trim().lowercase().takeIf(String::isNotEmpty) }.toSet()

    fun isEquipmentAvailable(
        requiredEquipment: String?,
        availableEquipmentSet: Set<String>,
    ): Boolean {
        if (requiredEquipment.isNullOrBlank() || availableEquipmentSet.isEmpty()) return false
        return when (requiredEquipment.trim().lowercase()) {
            "bodyweight" -> "bodyweight" in availableEquipmentSet
            "barbell" -> "barbell" in availableEquipmentSet
            "dumbbells_adjustable", "dumbbells_fixed" ->
                "dumbbells_adjustable" in availableEquipmentSet || "dumbbells_fixed" in availableEquipmentSet
            "pullup_bar" -> "pullup_bar" in availableEquipmentSet
            "dip_bars" -> "dip_bars" in availableEquipmentSet
            "bench" -> "bench" in availableEquipmentSet
            "gym_machines" -> "gym_machines" in availableEquipmentSet
            "crossover" -> "crossover" in availableEquipmentSet || "gym_machines" in availableEquipmentSet
            "kettlebells" -> "kettlebells" in availableEquipmentSet
            "resistance_bands" -> "resistance_bands" in availableEquipmentSet
            "jump_rope" -> "jump_rope" in availableEquipmentSet
            "other" -> "other" in availableEquipmentSet
            else -> false
        }
    }

    fun parseExperienceTier(experience: String?): ExperienceTier {
        val norm = (experience ?: "").trim().lowercase().replace('ё', 'е')
        if (norm.contains("нович") || norm.contains("начина") || norm == "beginner") return ExperienceTier.BEGINNER
        if (norm.contains("опыт") || norm.contains("продвин") || norm.contains("сложн") || norm.contains("3+") || norm == "advanced") {
            return ExperienceTier.ADVANCED
        }
        return ExperienceTier.INTERMEDIATE
    }

    fun parseGoalFocus(goal: String?): GoalFocus {
        val norm = (goal ?: "").trim().lowercase().replace('ё', 'е')
        if (norm == "athletic_performance" ||
            norm.contains("спорт") ||
            norm.contains("результ") ||
            norm.contains("взрыв") ||
            norm.contains("мощн") ||
            norm.contains("плиометр") ||
            norm.contains("скорост")
        ) {
            return GoalFocus.EXPLOSIVE_POWER
        }
        if (norm == "strength" || norm.contains("сил")) return GoalFocus.STRENGTH
        if (norm.contains("мышц") || norm.contains("масс") || norm.contains("гипертроф")) {
            return GoalFocus.HYPERTROPHY
        }
        if (norm == "endurance" || norm.contains("вынослив") || norm.contains("рельеф") || norm.contains("похуд")) {
            return GoalFocus.ENDURANCE
        }
        return GoalFocus.GENERAL
    }

    fun hasWeightedGymEquipment(availableEquipmentSet: Set<String>): Boolean =
        "gym_machines" in availableEquipmentSet ||
            "crossover" in availableEquipmentSet ||
            "barbell" in availableEquipmentSet ||
            "dumbbells_adjustable" in availableEquipmentSet ||
            "dumbbells_fixed" in availableEquipmentSet

    fun resolveTrainingEnvironment(
        location: String?,
        availableEquipmentSet: Set<String>,
    ): TrainingEnvironment {
        val norm = (location ?: "").trim().lowercase().replace('ё', 'е')
        if (norm.contains("смеш") || norm == "mixed") return TrainingEnvironment.MIXED
        if (norm.contains("зал") || norm == "gym") return TrainingEnvironment.GYM
        if (norm.contains("улиц") || norm == "outdoor") return TrainingEnvironment.OUTDOOR
        if (norm.contains("дом") || norm == "home") return TrainingEnvironment.HOME

        val hasGymMachines = "gym_machines" in availableEquipmentSet || "crossover" in availableEquipmentSet
        val hasBarbellSetup = "barbell" in availableEquipmentSet && (
            "bench" in availableEquipmentSet ||
                "dumbbells_adjustable" in availableEquipmentSet ||
                "dumbbells_fixed" in availableEquipmentSet ||
                availableEquipmentSet.size == 1
            )
        return if (hasGymMachines || hasBarbellSetup) TrainingEnvironment.GYM else TrainingEnvironment.HOME
    }

    private fun isPushupOrCalisthenicFloorPattern(entry: UnifiedExerciseEntry): Boolean {
        val id = entry.id.lowercase()
        val name = entry.name.lowercase()
        return id.startsWith("pushups_") ||
            id == "bodyweight_squats" ||
            id == "glute_bridge_bodyweight" ||
            id == "standing_calf_raise_bodyweight" ||
            id == "single_leg_calf_raise" ||
            id == "air_punches_speed" ||
            id == "shadow_boxing_round" ||
            name.contains("отжимания от пола") ||
            name.contains("приседания с собственным весом")
    }

    fun isSimpleBodyweightExercise(entry: UnifiedExerciseEntry): Boolean {
        if (entry.requiredEquipment == EquipmentCategory.BODYWEIGHT) return true
        if (entry.isBodyweight &&
            entry.requiredEquipment != EquipmentCategory.PULLUP_BAR &&
            entry.requiredEquipment != EquipmentCategory.GYM_MACHINES &&
            entry.requiredEquipment != EquipmentCategory.DIP_BARS
        ) {
            return true
        }
        return isPushupOrCalisthenicFloorPattern(entry) && entry.requiredEquipment != EquipmentCategory.DIP_BARS
    }

    private fun isCompoundStrengthType(entry: UnifiedExerciseEntry): Boolean {
        val t = entry.type.lowercase()
        return t.contains("силов") || t.contains("базов")
    }

    private fun isIsolationType(entry: UnifiedExerciseEntry): Boolean =
        entry.type.lowercase().contains("изол")

    private fun isFunctionalCardioType(entry: UnifiedExerciseEntry): Boolean =
        entry.type.lowercase().contains("функц")

    private fun scoreDifficultyMatch(entryDifficulty: String?, tier: ExperienceTier): Int {
        val diff = (entryDifficulty ?: "").trim().lowercase()
        val isBeg = diff.contains("начин") || diff.contains("нович")
        val isAdv = diff.contains("слож") || diff.contains("опыт") || diff.contains("продв")
        return when (tier) {
            ExperienceTier.BEGINNER -> if (isBeg) 22 else if (isAdv) -28 else 6
            ExperienceTier.ADVANCED -> if (isAdv) 18 else if (isBeg) -6 else 12
            ExperienceTier.INTERMEDIATE -> if (isAdv) 6 else if (isBeg) 4 else 14
        }
    }

    private fun hasSimilarMovementPatternInDay(
        entry: UnifiedExerciseEntry,
        usedExerciseNames: Set<String>,
    ): Boolean {
        if (usedExerciseNames.isEmpty()) return false
        val nameNorm = normalizeNameForSet(entry.name)
        val patternStems = listOf(
            "болгарск",
            "румынск",
            "ягодичный мост",
            "армейский жим",
            "жим штанги",
            "жим гантелей",
            "французский жим",
            "подъем ног в висе",
            "подъем коленей в висе",
        )
        for (stem in patternStems) {
            if (nameNorm.contains(stem) && usedExerciseNames.any { it.contains(stem) }) {
                return true
            }
        }
        return false
    }

    fun scoreProgramExerciseCandidate(
        entry: UnifiedExerciseEntry,
        requestedMuscle: MuscleGroup,
        ctx: UnifiedValidationContext,
        options: CandidateScoringOptions = CandidateScoringOptions(),
    ): Int {
        val environment = resolveTrainingEnvironment(ctx.params.location, ctx.availableEquipmentSet)
        val tier = parseExperienceTier(ctx.params.experience)
        val goalFocus = parseGoalFocus(ctx.params.goal)
        val hasGymWeights = hasWeightedGymEquipment(ctx.availableEquipmentSet)
        val isPrimaryMuscleSlot = options.slotIndexForMuscle == 0
        val isCoreSlot = requestedMuscle in CORE_MUSCLE_GROUPS
        val eq = entry.requiredEquipment

        var score = 0

        if (!options.isFallbackLevel) {
            score += if (entry.primaryMuscle == requestedMuscle) 24 else if (isPrimaryMuscleSlot) 8 else 18
        }

        if (environment == TrainingEnvironment.GYM) {
            val isMajorCompoundMuscle = requestedMuscle in setOf(
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.QUADS,
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.GLUTES,
            )
            when (eq) {
                EquipmentCategory.BARBELL -> {
                    score += when (goalFocus) {
                        GoalFocus.STRENGTH -> if (tier == ExperienceTier.BEGINNER) 115 else 148
                        GoalFocus.EXPLOSIVE_POWER -> if (tier == ExperienceTier.BEGINNER) 110 else 142
                        GoalFocus.HYPERTROPHY ->
                            if (tier == ExperienceTier.BEGINNER) 105 else if (isMajorCompoundMuscle) 139 else 126
                        GoalFocus.ENDURANCE -> 102
                        GoalFocus.GENERAL -> if (tier == ExperienceTier.BEGINNER) 102 else 126
                    }
                }
                EquipmentCategory.DUMBBELLS_ADJUSTABLE, EquipmentCategory.DUMBBELLS_FIXED -> {
                    score += if (isPushupOrCalisthenicFloorPattern(entry) || entry.isBodyweight) {
                        if (isPrimaryMuscleSlot && hasGymWeights) -30 else 25
                    } else {
                        when (goalFocus) {
                            GoalFocus.STRENGTH -> 122
                            GoalFocus.HYPERTROPHY -> if (isMajorCompoundMuscle) 128 else 132
                            else -> 118
                        }
                    }
                }
                EquipmentCategory.GYM_MACHINES, EquipmentCategory.CROSSOVER -> {
                    score += when (goalFocus) {
                        GoalFocus.STRENGTH -> if (tier == ExperienceTier.BEGINNER) 124 else 112
                        GoalFocus.HYPERTROPHY -> if (tier == ExperienceTier.BEGINNER) 130 else 124
                        else -> if (tier == ExperienceTier.BEGINNER) 128 else 118
                    }
                }
                EquipmentCategory.KETTLEBELLS -> score += 95
                EquipmentCategory.BENCH -> score += if (entry.isBodyweight) 35 else 92
                EquipmentCategory.PULLUP_BAR -> {
                    score += if (isCoreSlot) {
                        if (tier == ExperienceTier.BEGINNER) 85 else 108
                    } else {
                        if (tier == ExperienceTier.BEGINNER) 55
                        else if (isPrimaryMuscleSlot) if (goalFocus == GoalFocus.STRENGTH) 92 else 102
                        else 112
                    }
                }
                EquipmentCategory.DIP_BARS -> score += if (isPrimaryMuscleSlot) 75 else 95
                EquipmentCategory.RESISTANCE_BANDS -> score += if (isPrimaryMuscleSlot) 35 else 55
                EquipmentCategory.JUMP_ROPE -> score += if (goalFocus == GoalFocus.ENDURANCE) 60 else 20
                EquipmentCategory.BODYWEIGHT -> {
                    score += when {
                        isCoreSlot -> if (isPrimaryMuscleSlot) 65 else 85
                        hasGymWeights -> if (isPrimaryMuscleSlot) -120 else -45
                        else -> 40
                    }
                }
                EquipmentCategory.OTHER -> {}
            }

            if (options.preferWeightedOnly && isSimpleBodyweightExercise(entry) && !isCoreSlot) {
                score -= 150
            }
        } else if (environment == TrainingEnvironment.MIXED) {
            when (eq) {
                EquipmentCategory.BARBELL -> score += if (goalFocus == GoalFocus.STRENGTH || goalFocus == GoalFocus.EXPLOSIVE_POWER) 128 else 112
                EquipmentCategory.DUMBBELLS_ADJUSTABLE, EquipmentCategory.DUMBBELLS_FIXED ->
                    score += if (isPushupOrCalisthenicFloorPattern(entry) || entry.isBodyweight) 50 else 116
                EquipmentCategory.GYM_MACHINES, EquipmentCategory.CROSSOVER -> score += 102
                EquipmentCategory.KETTLEBELLS -> score += 98
                EquipmentCategory.PULLUP_BAR -> score += if (tier == ExperienceTier.BEGINNER) 78 else 104
                EquipmentCategory.DIP_BARS -> score += if (tier == ExperienceTier.BEGINNER) 70 else 94
                EquipmentCategory.BENCH -> score += 82
                EquipmentCategory.RESISTANCE_BANDS -> score += 80
                EquipmentCategory.BODYWEIGHT -> score += if (isCoreSlot || goalFocus == GoalFocus.ENDURANCE || goalFocus == GoalFocus.GENERAL) 78 else 48
                EquipmentCategory.JUMP_ROPE -> score += if (goalFocus == GoalFocus.ENDURANCE || goalFocus == GoalFocus.EXPLOSIVE_POWER) 80 else 28
                EquipmentCategory.OTHER -> {}
            }
        } else {
            when (eq) {
                EquipmentCategory.DUMBBELLS_ADJUSTABLE, EquipmentCategory.DUMBBELLS_FIXED -> {
                    score += if (isPushupOrCalisthenicFloorPattern(entry) || entry.isBodyweight) 55
                    else if (goalFocus == GoalFocus.STRENGTH || goalFocus == GoalFocus.HYPERTROPHY) 115 else 90
                }
                EquipmentCategory.BARBELL ->
                    score += if (goalFocus == GoalFocus.STRENGTH || goalFocus == GoalFocus.HYPERTROPHY) 118 else 92
                EquipmentCategory.KETTLEBELLS -> score += 95
                EquipmentCategory.PULLUP_BAR -> score += if (tier == ExperienceTier.BEGINNER) 70 else 102
                EquipmentCategory.DIP_BARS -> score += if (tier == ExperienceTier.BEGINNER) 65 else 92
                EquipmentCategory.RESISTANCE_BANDS -> score += if (tier == ExperienceTier.BEGINNER) 88 else 80
                EquipmentCategory.BENCH -> score += 78
                EquipmentCategory.GYM_MACHINES, EquipmentCategory.CROSSOVER ->
                    score += if (entry.homeFriendly) 80 else 40
                EquipmentCategory.BODYWEIGHT -> {
                    score += when {
                        goalFocus == GoalFocus.ENDURANCE || goalFocus == GoalFocus.GENERAL -> 78
                        tier == ExperienceTier.BEGINNER -> 72
                        else -> 58
                    }
                }
                EquipmentCategory.JUMP_ROPE -> score += if (goalFocus == GoalFocus.ENDURANCE) 85 else 30
                EquipmentCategory.OTHER -> {}
            }
            if (entry.homeFriendly) score += 12
        }

        if (isPrimaryMuscleSlot) {
            if (isCompoundStrengthType(entry)) {
                score += if (goalFocus == GoalFocus.STRENGTH) 32 else 22
            } else if (isIsolationType(entry)) {
                val smallMuscles = setOf(
                    MuscleGroup.BICEPS,
                    MuscleGroup.TRICEPS,
                    MuscleGroup.REAR_DELTS,
                    MuscleGroup.REAR_DELTS_CAMEL,
                    MuscleGroup.CALVES,
                    MuscleGroup.ABS,
                    MuscleGroup.FOREARMS,
                )
                score += if (requestedMuscle in smallMuscles) 10 else -14
            } else if (isFunctionalCardioType(entry)) {
                score += if (isCoreSlot) -8 else -18
            } else {
                score += if (eq == EquipmentCategory.BODYWEIGHT) 12 else if (isCoreSlot) 10 else 0
            }
        } else {
            if (requestedMuscle == MuscleGroup.LATS || requestedMuscle == MuscleGroup.QUADS) {
                if (isCompoundStrengthType(entry)) score += 14
            } else if (isIsolationType(entry) || entry.primaryMuscle != requestedMuscle) {
                score += 18
            }
        }

        score += scoreDifficultyMatch(entry.difficulty, tier)

        if (isPrimaryMuscleSlot && requestedMuscle == MuscleGroup.CHEST && entry.id == "barbell_bench_press_close_grip") {
            score -= 18
        }
        if (isPrimaryMuscleSlot && requestedMuscle == MuscleGroup.QUADS && entry.id == "barbell_back_squats" && tier != ExperienceTier.BEGINNER) {
            score += 18
        }
        if (requestedMuscle == MuscleGroup.CALVES && entry.id in setOf(
                "standing_calf_raise_bodyweight",
                "standing_machine_calf_raise",
                "standing_calf_raise_dumbbells",
            )
        ) {
            score += 18
        }
        if (entry.id == "pushups_classic") score += 24
        if (entry.id == "bodyweight_squats") score += 18

        if (entry.primaryMuscle in ctx.params.preferredMuscles) {
            score += 10
        }

        if (hasSimilarMovementPatternInDay(entry, ctx.usedExerciseNames)) {
            score -= 60
        }

        val usedCount = ctx.programUseCounts[entry.id] ?: 0
        if (usedCount > 0) {
            score -= usedCount * 35
        }

        return score
    }

    private fun sortCandidatesByScore(
        candidates: List<UnifiedExerciseEntry>,
        requestedMuscle: MuscleGroup,
        ctx: UnifiedValidationContext,
        options: CandidateScoringOptions,
    ): List<UnifiedExerciseEntry> =
        candidates.mapIndexed { idx, entry ->
            Triple(entry, idx, scoreProgramExerciseCandidate(entry, requestedMuscle, ctx, options))
        }.sortedWith { a, b ->
            val cmp = b.third.compareTo(a.third)
            if (cmp != 0) cmp else a.second.compareTo(b.second)
        }.map { it.first }

    private fun parsePositiveIntInRange(value: Int?, minVal: Int, maxVal: Int): Int? {
        if (value == null) return null
        return if (value in minVal..maxVal) value else null
    }

    private fun isValidCatalogEntryFields(entry: UnifiedExerciseEntry): Boolean {
        if (entry.id.isBlank() || entry.name.isBlank()) return false
        if (entry.primaryMuscle !in MuscleNormalizer.CANONICAL_MUSCLE_KEYS) return false
        if (entry.defaultSets < 1 || entry.defaultReps < 1 || entry.defaultRestSeconds < 0) return false
        return true
    }

    private fun isValidTemplateFields(template: ProgramExerciseTemplate): Boolean {
        if (template.exerciseId.isNullOrBlank() || template.name.isBlank()) return false
        if (template.targetMuscle !in MuscleNormalizer.CANONICAL_MUSCLE_KEYS) return false
        if (template.requiredEquipment == null) return false
        if (template.sets < 1 || template.reps < 1 || !template.targetWeight.isFinite() || template.targetWeight < 0.0) {
            return false
        }
        if (template.restSeconds < 0 || template.technique.isNullOrBlank()) return false
        return true
    }

    fun validateProgramExerciseCandidate(
        proposed: ProposedProgramExercise,
        ctx: UnifiedValidationContext,
    ): ExerciseValidationResult {
        val rawId = proposed.exerciseId?.trim().orEmpty()
        val rawName = proposed.name?.trim().orEmpty()
        if (rawId.isEmpty() && rawName.isEmpty()) {
            return ExerciseValidationResult(false, null, null, ExerciseValidationRejectionReason.MISSING_IDENTIFIER)
        }

        val lookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
            exerciseId = rawId.ifEmpty { null },
            exerciseName = rawName.ifEmpty { null },
            customExercises = ctx.customExercises,
            preferredPrimaryMuscle = proposed.targetMuscle,
        )
        val entry = lookup.entry
            ?: return ExerciseValidationResult(false, null, null, ExerciseValidationRejectionReason.NOT_IN_CATALOG)

        if (lookup.status == ExerciseLookupStatus.EXACT_ID && rawName.isNotEmpty()) {
            val nameLookup = UnifiedExerciseCatalog.resolveExerciseInUnifiedCatalog(
                exerciseId = null,
                exerciseName = rawName,
                customExercises = ctx.customExercises,
                preferredPrimaryMuscle = proposed.targetMuscle,
            )
            if (nameLookup.entry != null && nameLookup.entry.id != entry.id) {
                return ExerciseValidationResult(false, null, null, ExerciseValidationRejectionReason.ID_NAME_MISMATCH)
            }
        }

        if (!isValidCatalogEntryFields(entry)) {
            return ExerciseValidationResult(false, null, entry, ExerciseValidationRejectionReason.INVALID_CATALOG_FIELDS)
        }

        val normalizedEntryName = normalizeNameForSet(entry.name)
        if (entry.id in ctx.usedExerciseIds || normalizedEntryName in ctx.usedExerciseNames) {
            return ExerciseValidationResult(false, null, entry, ExerciseValidationRejectionReason.DUPLICATE_IN_DAY)
        }

        if (!isEquipmentAvailable(entry.requiredEquipment.rawKey, ctx.availableEquipmentSet)) {
            return ExerciseValidationResult(false, null, entry, ExerciseValidationRejectionReason.EQUIPMENT_UNAVAILABLE)
        }

        val safetyDecision = SafetyGuard.evaluateExerciseSafety(
            exercise = ExerciseSafetyCandidate(
                exerciseId = entry.id,
                name = entry.name,
                targetMuscle = entry.primaryMuscle.rawKey,
                secondaryMuscles = entry.secondaryMuscles.map { it.rawKey },
                requiredEquipment = entry.requiredEquipment.rawKey,
                isBodyweight = entry.isBodyweight,
            ),
            context = ctx.safetyContext,
        )
        if (!safetyDecision.allowed) {
            return ExerciseValidationResult(false, null, entry, ExerciseValidationRejectionReason.SAFETY_GUARD_VETO)
        }

        val sets = parsePositiveIntInRange(proposed.sets, 1, 20) ?: entry.defaultSets
        val reps = parsePositiveIntInRange(proposed.reps, 1, 200) ?: entry.defaultReps
        val isTimed = proposed.isTimed || ProgressionEngine.isTimedExercise(entry.id, entry.name)
        val repsMin = proposed.repsMin ?: if (isTimed) maxOf(15, reps - 15) else maxOf(1, reps - 2)
        val repsMax = proposed.repsMax ?: if (isTimed) maxOf(repsMin, reps + 15) else maxOf(repsMin, reps + 2)
        val restSeconds = parsePositiveIntInRange(proposed.restSeconds, 0, 600) ?: entry.defaultRestSeconds
        val technique = entry.technique.trim().ifEmpty {
            "Выполняйте в контролируемом темпе с правильной осанкой."
        }

        val template = ProgramExerciseTemplate(
            exerciseId = entry.id,
            name = entry.name,
            targetMuscle = entry.primaryMuscle,
            secondaryMuscles = entry.secondaryMuscles.map { it.rawKey },
            isBodyweight = entry.isBodyweight,
            requiredEquipment = entry.requiredEquipment,
            sets = sets,
            reps = reps,
            repsMin = repsMin,
            repsMax = repsMax,
            isTimed = isTimed,
            targetWeight = 0.0,
            targetWeightOrigin = "none",
            restSeconds = restSeconds,
            technique = technique,
        )

        if (!isValidTemplateFields(template)) {
            return ExerciseValidationResult(false, null, entry, ExerciseValidationRejectionReason.INVALID_OUTPUT_FIELDS)
        }

        return ExerciseValidationResult(true, template, entry)
    }

    private data class SlotProgrammingSpec(
        val sets: Int,
        val reps: Int,
        val repsMin: Int,
        val repsMax: Int,
        val restSeconds: Int,
        val isTimed: Boolean,
    )

    private fun computeSlotProgramming(
        entry: UnifiedExerciseEntry,
        params: GeneratorParams,
    ): SlotProgrammingSpec {
        val isTimed = ProgressionEngine.isTimedExercise(entry.id, entry.name)
        if (isTimed) {
            val baseSec = entry.defaultReps.coerceIn(20, 60)
            return SlotProgrammingSpec(
                sets = entry.defaultSets.coerceIn(2, 4),
                reps = baseSec,
                repsMin = (baseSec - 10).coerceAtLeast(15),
                repsMax = (baseSec + 15).coerceAtMost(90),
                restSeconds = entry.defaultRestSeconds.coerceIn(30, 90),
                isTimed = true,
            )
        }

        val effectiveAge = params.age ?: 0
        val goalFocus = parseGoalFocus(params.goal)
        val tier = parseExperienceTier(experience = params.experience)
        val isCompound = isCompoundStrengthType(entry)

        return when (goalFocus) {
            GoalFocus.STRENGTH -> if (isCompound) {
                val r = if (effectiveAge > 50) 6 else 5
                SlotProgrammingSpec(
                    sets = if (tier == ExperienceTier.BEGINNER) 3 else 4,
                    reps = r,
                    repsMin = maxOf(3, r - 1),
                    repsMax = r + 2,
                    restSeconds = 120,
                    isTimed = false,
                )
            } else {
                val r = if (effectiveAge > 50) 10 else 8
                SlotProgrammingSpec(
                    sets = 3,
                    reps = r,
                    repsMin = maxOf(6, r - 2),
                    repsMax = r + 2,
                    restSeconds = 90,
                    isTimed = false,
                )
            }
            GoalFocus.EXPLOSIVE_POWER -> if (isCompound) {
                val r = if (effectiveAge > 50) 5 else 4
                SlotProgrammingSpec(
                    sets = if (tier == ExperienceTier.BEGINNER) 3 else 4,
                    reps = r,
                    repsMin = maxOf(3, r - 1),
                    repsMax = r + 2,
                    restSeconds = 150,
                    isTimed = false,
                )
            } else {
                SlotProgrammingSpec(
                    sets = 3,
                    reps = if (effectiveAge > 50) 8 else 6,
                    repsMin = 5,
                    repsMax = 8,
                    restSeconds = 90,
                    isTimed = false,
                )
            }
            GoalFocus.ENDURANCE -> SlotProgrammingSpec(
                sets = 3,
                reps = 15,
                repsMin = 12,
                repsMax = 18,
                restSeconds = 45,
                isTimed = false,
            )
            GoalFocus.HYPERTROPHY -> if (isCompound) {
                SlotProgrammingSpec(
                    sets = if (tier != ExperienceTier.BEGINNER) 4 else entry.defaultSets.coerceAtLeast(3),
                    reps = 8,
                    repsMin = 8,
                    repsMax = 12,
                    restSeconds = 90,
                    isTimed = false,
                )
            } else {
                SlotProgrammingSpec(
                    sets = entry.defaultSets.coerceAtLeast(3),
                    reps = 10,
                    repsMin = 10,
                    repsMax = 15,
                    restSeconds = 60,
                    isTimed = false,
                )
            }
            GoalFocus.GENERAL -> SlotProgrammingSpec(
                sets = entry.defaultSets.coerceAtLeast(3),
                reps = 10,
                repsMin = 8,
                repsMax = 12,
                restSeconds = entry.defaultRestSeconds.coerceAtLeast(75),
                isTimed = false,
            )
        }
    }

    private fun pickValidatedExerciseForMuscle(
        requestedMuscle: MuscleGroup,
        catalog: List<UnifiedExerciseEntry>,
        ctx: UnifiedValidationContext,
        scoringOptions: CandidateScoringOptions,
    ): ProgramExerciseTemplate? {
        val normMuscle = MuscleNormalizer.normalizeMuscleKeyPure(requestedMuscle) ?: return null
        val primaryTargets = (MUSCLE_FAMILY_EXPANSION[normMuscle] ?: listOf(normMuscle)).toSet()

        val primaryCandidates = catalog.filter { it.primaryMuscle in primaryTargets }
        val rankedPrimary = sortCandidatesByScore(
            candidates = primaryCandidates,
            requestedMuscle = normMuscle,
            ctx = ctx,
            options = scoringOptions.copy(isFallbackLevel = false),
        )
        for (candidate in rankedPrimary) {
            val spec = computeSlotProgramming(candidate, ctx.params)
            val res = validateProgramExerciseCandidate(
                proposed = ProposedProgramExercise(
                    exerciseId = candidate.id,
                    name = candidate.name,
                    targetMuscle = candidate.primaryMuscle.rawKey,
                    sets = spec.sets,
                    reps = spec.reps,
                    repsMin = spec.repsMin,
                    repsMax = spec.repsMax,
                    isTimed = spec.isTimed,
                    restSeconds = spec.restSeconds,
                ),
                ctx = ctx,
            )
            if (res.valid && res.exercise != null) return res.exercise
        }

        val alternativeHints = primaryCandidates.flatMap { it.alternatives }
            .mapNotNull { it.trim().takeIf(String::isNotEmpty) }
            .toSet()

        val safeFallbackCandidates = catalog.filter { entry ->
            if (entry.primaryMuscle in primaryTargets) return@filter false
            entry.secondaryMuscles.any { it in primaryTargets } ||
                entry.id in alternativeHints ||
                entry.name in alternativeHints
        }
        val rankedFallbacks = sortCandidatesByScore(
            candidates = safeFallbackCandidates,
            requestedMuscle = normMuscle,
            ctx = ctx,
            options = scoringOptions.copy(isFallbackLevel = true),
        )
        for (fallback in rankedFallbacks) {
            val spec = computeSlotProgramming(fallback, ctx.params)
            val res = validateProgramExerciseCandidate(
                proposed = ProposedProgramExercise(
                    exerciseId = fallback.id,
                    name = fallback.name,
                    targetMuscle = fallback.primaryMuscle.rawKey,
                    sets = spec.sets,
                    reps = spec.reps,
                    repsMin = spec.repsMin,
                    repsMax = spec.repsMax,
                    isTimed = spec.isTimed,
                    restSeconds = spec.restSeconds,
                ),
                ctx = ctx,
            )
            if (res.valid && res.exercise != null) return res.exercise
        }

        return null
    }

    private fun buildFullBodyMuscleSlots(
        dayIndex: Int,
        safeDuration: Int,
    ): List<MuscleGroup> = when {
        safeDuration >= 75 -> when (dayIndex) {
            0 -> listOf(
                MuscleGroup.QUADS,
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.SHOULDERS,
                MuscleGroup.BICEPS,
                MuscleGroup.ABS,
            )
            1 -> listOf(
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.GLUTES,
                MuscleGroup.LATS,
                MuscleGroup.CHEST,
                MuscleGroup.SHOULDERS,
                MuscleGroup.TRICEPS,
                MuscleGroup.ABS,
            )
            else -> listOf(
                MuscleGroup.QUADS,
                MuscleGroup.CALVES,
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.SHOULDERS,
                MuscleGroup.REAR_DELTS,
                MuscleGroup.ABS,
            )
        }
        safeDuration >= 60 -> when (dayIndex) {
            0 -> listOf(
                MuscleGroup.QUADS,
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.SHOULDERS,
                MuscleGroup.ABS,
            )
            1 -> listOf(
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.GLUTES,
                MuscleGroup.LATS,
                MuscleGroup.CHEST,
                MuscleGroup.SHOULDERS,
                MuscleGroup.ABS,
            )
            else -> listOf(
                MuscleGroup.QUADS,
                MuscleGroup.GLUTES,
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.SHOULDERS,
                MuscleGroup.ABS,
            )
        }
        else -> when (dayIndex) {
            0 -> listOf(
                MuscleGroup.QUADS,
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.SHOULDERS,
                MuscleGroup.ABS,
            )
            1 -> listOf(
                MuscleGroup.HAMSTRINGS,
                MuscleGroup.LATS,
                MuscleGroup.CHEST,
                MuscleGroup.SHOULDERS,
                MuscleGroup.ABS,
            )
            else -> listOf(
                MuscleGroup.GLUTES,
                MuscleGroup.CHEST,
                MuscleGroup.LATS,
                MuscleGroup.SHOULDERS,
                MuscleGroup.ABS,
            )
        }
    }

    private fun buildFullBodyWorkouts(
        daysPerWeek: Int,
        safeDuration: Int,
        timestampMillis: Long,
        buildDayExercises: (List<MuscleGroup>) -> List<ProgramExerciseTemplate>,
    ): List<ProgramWorkoutDay> {
        val dayMeta = listOf(
            "a" to "Фулбади А",
            "b" to "Фулбади Б",
            "c" to "Фулбади В",
        ).take(daysPerWeek)
        return dayMeta.mapIndexed { idx, (suffix, title) ->
            val slots = buildFullBodyMuscleSlots(dayIndex = idx, safeDuration = safeDuration)
            ProgramWorkoutDay(
                id = "w_gen_fb_${suffix}_$timestampMillis",
                dayName = title,
                targetMuscleGroups = slots.distinct(),
                estimatedDuration = safeDuration,
                exercises = buildDayExercises(slots),
            )
        }
    }

    fun generateLocalTemplateProgram(
        params: GeneratorParams,
        availableEquipmentIds: List<String>,
        snapshot: StartingWeightSnapshot = StartingWeightSnapshot(),
        now: LocalDate = LocalDate.now(),
        timestampMillis: Long = System.currentTimeMillis(),
        compoundStepKg: Double = 2.5,
        isolationStepKg: Double = 1.25,
    ): WorkoutProgram {
        val baseUserParams = snapshot.userParameters
        val resolvedLocation = params.location?.trim()?.takeIf { it.isNotEmpty() }
            ?: baseUserParams?.location?.trim().orEmpty()
        val resolvedExperience = params.experience.trim().takeIf { it.isNotEmpty() }
            ?: baseUserParams?.level?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Средний"
        val resolvedGoal = params.goal.trim().takeIf { it.isNotEmpty() }
            ?: "Общая физическая подготовка"

        val effectiveParams = params.copy(
            goal = resolvedGoal,
            location = resolvedLocation,
            experience = resolvedExperience,
            age = params.age ?: snapshot.profile?.age,
            excludedExercises = params.excludedExercises ?: baseUserParams?.excludedExercises,
            healthRestrictions = params.healthRestrictions ?: baseUserParams?.healthRestrictions,
        )

        val customExercises = snapshot.customExercises
        val catalog = UnifiedExerciseCatalog.getUnifiedCatalog(customExercises)
        val availableEquipmentSet = buildAvailableEquipmentSet(availableEquipmentIds)
        if (availableEquipmentSet.isEmpty()) {
            throw IllegalStateException(
                "Не удалось составить программу: не указан доступный инвентарь. Выберите хотя бы один тип оборудования в разделе «Мой инвентарь».",
            )
        }

        val liveSafety = SafetyGuard.buildSafetyContextFromData(
            SafetyStorageSnapshot(
                profile = snapshot.profile,
                userParameters = baseUserParams,
                checkins = snapshot.checkins,
                sessions = snapshot.sessions,
                activeDraft = snapshot.activeDraft,
                customExercises = customExercises,
            ),
            now = now,
        )
        val effectiveSafety = liveSafety.copy(
            age = effectiveParams.age ?: liveSafety.age,
            excludedExercises = effectiveParams.excludedExercises ?: liveSafety.excludedExercises,
            healthRestrictions = effectiveParams.healthRestrictions ?: liveSafety.healthRestrictions,
        )

        val programUseCounts = HashMap<String, Int>()

        fun buildDayExercises(muscleSlots: List<MuscleGroup>): List<ProgramExerciseTemplate> {
            val result = mutableListOf<ProgramExerciseTemplate>()
            val usedIds = HashSet<String>()
            val usedNames = HashSet<String>()
            val slotCountsByMuscle = HashMap<MuscleGroup, Int>()

            for (slot in muscleSlots) {
                val normSlot = MuscleNormalizer.normalizeMuscleKeyPure(slot) ?: slot
                val slotIndexForMuscle = slotCountsByMuscle[normSlot] ?: 0
                val ctx = UnifiedValidationContext(
                    params = effectiveParams,
                    customExercises = customExercises,
                    availableEquipmentSet = availableEquipmentSet,
                    safetyContext = effectiveSafety,
                    usedExerciseIds = usedIds,
                    usedExerciseNames = usedNames,
                    programUseCounts = programUseCounts,
                )
                val picked = pickValidatedExerciseForMuscle(
                    requestedMuscle = slot,
                    catalog = catalog,
                    ctx = ctx,
                    scoringOptions = CandidateScoringOptions(slotIndexForMuscle = slotIndexForMuscle),
                )
                if (picked != null) {
                    picked.exerciseId?.let { id ->
                        usedIds.add(id)
                        programUseCounts[id] = (programUseCounts[id] ?: 0) + 1
                    }
                    usedNames.add(normalizeNameForSet(picked.name))
                    slotCountsByMuscle[normSlot] = slotIndexForMuscle + 1
                    result.add(picked)
                }
            }
            return result
        }

        val safeDuration = if (effectiveParams.duration > 0) effectiveParams.duration else 60
        val daysPerWeek = effectiveParams.daysPerWeek.coerceIn(2, 6)
        val experienceTier = parseExperienceTier(effectiveParams.experience)

        val rawWorkouts: List<ProgramWorkoutDay> = when (daysPerWeek) {
            2 -> if (experienceTier == ExperienceTier.BEGINNER) {
                buildFullBodyWorkouts(
                    daysPerWeek = 2,
                    safeDuration = safeDuration,
                    timestampMillis = timestampMillis,
                    buildDayExercises = { slots -> buildDayExercises(slots) },
                )
            } else {
                val upperSlots = if (safeDuration >= 75) {
                    listOf(MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.REAR_DELTS)
                } else {
                    listOf(MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)
                }
                val lowerSlots = if (safeDuration >= 60) {
                    listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.ABS)
                } else {
                    listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.ABS)
                }
                listOf(
                    ProgramWorkoutDay(
                        id = "w_gen_u_$timestampMillis",
                        dayName = "День 1: Верх тела (Грудь, Спина, Плечи, Руки)",
                        targetMuscleGroups = upperSlots.distinct(),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(upperSlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_l_$timestampMillis",
                        dayName = "День 2: Низ тела и Кор (Квадрицепсы, Бедра, Пресс)",
                        targetMuscleGroups = lowerSlots.distinct(),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(lowerSlots),
                    ),
                )
            }
            3 -> if (experienceTier == ExperienceTier.BEGINNER) {
                buildFullBodyWorkouts(
                    daysPerWeek = 3,
                    safeDuration = safeDuration,
                    timestampMillis = timestampMillis,
                    buildDayExercises = { slots -> buildDayExercises(slots) },
                )
            } else {
                val pushSlots = when {
                    safeDuration >= 75 -> listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.ABS)
                    safeDuration >= 60 -> listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.ABS)
                    else -> listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.ABS)
                }
                val pullSlots = when {
                    safeDuration >= 75 -> listOf(MuscleGroup.LATS, MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.TRAPS, MuscleGroup.BICEPS)
                    safeDuration >= 60 -> listOf(MuscleGroup.LATS, MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS)
                    else -> listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS)
                }
                val legsSlots = when {
                    safeDuration >= 75 -> listOf(MuscleGroup.QUADS, MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.ABS)
                    safeDuration >= 60 -> listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.ABS)
                    else -> listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.ABS)
                }
                listOf(
                    ProgramWorkoutDay(
                        id = "w_gen_push_$timestampMillis",
                        dayName = "День 1: Push (Грудь, Плечи, Трицепс)",
                        targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(pushSlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_pull_$timestampMillis",
                        dayName = "День 2: Pull (Спина, Задние дельты, Бицепс)",
                        targetMuscleGroups = listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(pullSlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_legs_$timestampMillis",
                        dayName = "День 3: Legs (Квадрицепсы, Бедра, Икры)",
                        targetMuscleGroups = listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(legsSlots),
                    ),
                )
            }
            4 -> {
                val u1Slots = if (safeDuration >= 60) listOf(MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.SHOULDERS) else listOf(MuscleGroup.CHEST, MuscleGroup.LATS, MuscleGroup.SHOULDERS)
                val l1Slots = if (safeDuration >= 60) listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.ABS) else listOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.ABS)
                val u2Slots = if (safeDuration >= 60) listOf(MuscleGroup.SHOULDERS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS) else listOf(MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)
                val l2Slots = if (safeDuration >= 60) listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.LOWERBACK, MuscleGroup.ABS) else listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.ABS)
                listOf(
                    ProgramWorkoutDay(
                        id = "w_gen_u1_$timestampMillis",
                        dayName = "День 1: Верх А (Сила — Грудь и Спина)",
                        targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(u1Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_l1_$timestampMillis",
                        dayName = "День 2: Низ А (Квадрицепсы и Икры)",
                        targetMuscleGroups = listOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.ABS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(l1Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_u2_$timestampMillis",
                        dayName = "День 3: Верх Б (Плечи и Руки)",
                        targetMuscleGroups = listOf(MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(u2Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_l2_$timestampMillis",
                        dayName = "День 4: Низ Б (Задняя поверхность бедра и Кор)",
                        targetMuscleGroups = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.ABS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(l2Slots),
                    ),
                )
            }
            5 -> {
                val d1Slots = if (safeDuration >= 60) listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.TRICEPS, MuscleGroup.ABS) else listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS, MuscleGroup.ABS)
                val d2Slots = if (safeDuration >= 60) listOf(MuscleGroup.LATS, MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS) else listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS)
                val d3Slots = if (safeDuration >= 60) listOf(MuscleGroup.QUADS, MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.ABS) else listOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.ABS)
                val d4Slots = if (safeDuration >= 60) listOf(MuscleGroup.SHOULDERS, MuscleGroup.SHOULDERS, MuscleGroup.REAR_DELTS, MuscleGroup.TRAPS) else listOf(MuscleGroup.SHOULDERS, MuscleGroup.REAR_DELTS, MuscleGroup.TRAPS)
                val d5Slots = if (safeDuration >= 60) listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.LOWERBACK, MuscleGroup.ABS) else listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.ABS)
                listOf(
                    ProgramWorkoutDay(
                        id = "w_gen_d1_$timestampMillis",
                        dayName = "День 1: Грудь и Трицепс",
                        targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS, MuscleGroup.ABS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(d1Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_d2_$timestampMillis",
                        dayName = "День 2: Спина и Бицепс",
                        targetMuscleGroups = listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(d2Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_d3_$timestampMillis",
                        dayName = "День 3: Ноги (Квадрицепсы и Икры)",
                        targetMuscleGroups = listOf(MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.ABS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(d3Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_d4_$timestampMillis",
                        dayName = "День 4: Плечи и Верх спины",
                        targetMuscleGroups = listOf(MuscleGroup.SHOULDERS, MuscleGroup.REAR_DELTS, MuscleGroup.TRAPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(d4Slots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_d5_$timestampMillis",
                        dayName = "День 5: Задняя цепь, Ягодицы и Кор",
                        targetMuscleGroups = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.ABS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(d5Slots),
                    ),
                )
            }
            else -> {
                val pushASlots = if (safeDuration >= 60) listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.ABS) else listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)
                val pullASlots = if (safeDuration >= 60) listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS, MuscleGroup.TRAPS) else listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS)
                val legsASlots = if (safeDuration >= 60) listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES, MuscleGroup.ABS) else listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES)
                val pushBSlots = if (safeDuration >= 60) listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS) else listOf(MuscleGroup.CHEST, MuscleGroup.TRICEPS)
                val pullBSlots = if (safeDuration >= 60) listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS) else listOf(MuscleGroup.LATS, MuscleGroup.BICEPS)
                val legsBSlots = if (safeDuration >= 60) listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.CALVES, MuscleGroup.ABS) else listOf(MuscleGroup.GLUTES, MuscleGroup.HAMSTRINGS, MuscleGroup.ABS)
                listOf(
                    ProgramWorkoutDay(
                        id = "w_gen_p6_1_$timestampMillis",
                        dayName = "День 1: Push A (Грудь, Плечи, Трицепс)",
                        targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(pushASlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_p6_2_$timestampMillis",
                        dayName = "День 2: Pull A (Спина, Задние дельты, Бицепс)",
                        targetMuscleGroups = listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(pullASlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_p6_3_$timestampMillis",
                        dayName = "День 3: Legs A (Квадрицепсы и Икры)",
                        targetMuscleGroups = listOf(MuscleGroup.QUADS, MuscleGroup.HAMSTRINGS, MuscleGroup.CALVES),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(legsASlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_p6_4_$timestampMillis",
                        dayName = "День 4: Push B (Акцент на плечи и трицепс)",
                        targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(pushBSlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_p6_5_$timestampMillis",
                        dayName = "День 5: Pull B (Ширина и толщина спины)",
                        targetMuscleGroups = listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(pullBSlots),
                    ),
                    ProgramWorkoutDay(
                        id = "w_gen_p6_6_$timestampMillis",
                        dayName = "День 6: Legs B (Ягодицы, Бицепс бедра, Кор)",
                        targetMuscleGroups = listOf(MuscleGroup.HAMSTRINGS, MuscleGroup.GLUTES, MuscleGroup.ABS),
                        estimatedDuration = safeDuration,
                        exercises = buildDayExercises(legsBSlots),
                    ),
                )
            }
        }

        val workouts = rawWorkouts.filter { it.exercises.isNotEmpty() }
        if (workouts.isEmpty()) {
            throw IllegalStateException(
                "Не удалось составить программу: для выбранного инвентаря и ограничений безопасности (Safety Guard) не найдено подходящих упражнений в каталоге.",
            )
        }

        val weightSnapshot = snapshot.copy(
            profile = snapshot.profile?.copy(age = effectiveParams.age ?: snapshot.profile.age),
            userParameters = (snapshot.userParameters ?: UserFitnessParameters()).copy(
                goal = effectiveParams.goal,
                level = effectiveParams.experience,
                trainingExperienceMonths = effectiveParams.trainingExperienceMonths ?: snapshot.userParameters?.trainingExperienceMonths,
                priorSports = effectiveParams.priorSports ?: snapshot.userParameters?.priorSports.orEmpty(),
                excludedExercises = effectiveParams.excludedExercises ?: snapshot.userParameters?.excludedExercises.orEmpty(),
                healthRestrictions = effectiveParams.healthRestrictions ?: snapshot.userParameters?.healthRestrictions.orEmpty(),
            ),
        )

        val weightedWorkouts = applyStartingWeightsToWorkouts(
            workouts = workouts,
            params = effectiveParams,
            snapshot = weightSnapshot,
            now = now,
            compoundStepKg = compoundStepKg,
            isolationStepKg = isolationStepKg,
        )

        val displayGoal = OnboardingEngine.displayGoalRu(effectiveParams.goal)
        val displayExp = OnboardingEngine.displayExperienceRu(effectiveParams.experience)

        return WorkoutProgram(
            id = "prog_gen_$timestampMillis",
            name = "$displayGoal: $daysPerWeek дня ($displayExp)",
            description = "Составлена из упражнений каталога с учетом вашего инвентаря и восстановления. Длительность: $safeDuration мин.",
            goal = displayGoal,
            daysPerWeek = weightedWorkouts.size,
            workouts = weightedWorkouts,
            weeklyProgressionPlan = ProgressionEngine.buildWeeklyProgressionPlan(
                totalWeeks = 4,
                deloadEveryWeeks = 4,
                isMobility = false,
            ),
            isCustom = true,
            createdAt = DateUtils.formatLocalIsoDate(now),
            status = ProgramStatus.ACTIVE,
            direction = ActiveDirection.PROGRAMS,
        )
    }

    /**
     * Separate post-generation step: delegates all starting/progressive weights & rationales
     * strictly to the unified [ProgressionEngine] rather than inventing weights inside structure selection.
     */
    fun applyStartingWeightsToWorkouts(
        workouts: List<ProgramWorkoutDay>,
        params: GeneratorParams? = null,
        snapshot: StartingWeightSnapshot,
        now: LocalDate = LocalDate.now(),
        compoundStepKg: Double = 2.5,
        isolationStepKg: Double = 1.25,
    ): List<ProgramWorkoutDay> {
        val programType = ProgramPeriodizationEngine.inferProgramTypeFromGoal(
            goal = params?.goal ?: snapshot.userParameters?.goal,
        )
        return workouts.map { day ->
            day.copy(
                exercises = day.exercises.mapIndexed { idx, ex ->
                    val rec = ProgressionEngine.recommendExercise(
                        dayId = day.id,
                        dayName = day.dayName,
                        exerciseIndex = idx,
                        exercise = ex,
                        programType = programType,
                        compoundStepKg = compoundStepKg,
                        isolationStepKg = isolationStepKg,
                        snapshot = snapshot,
                        now = now,
                    )
                    if (rec.isBodyweightOnly || rec.recommendedWeightKg <= 0.0) {
                        ex.copy(
                            sets = rec.recommendedSets.coerceAtLeast(1),
                            reps = rec.recommendedReps.coerceAtLeast(1),
                            targetWeight = 0.0,
                            targetWeightOrigin = "none",
                            weightRecommendationReason = rec.rationaleRu,
                        )
                    } else {
                        ex.copy(
                            sets = rec.recommendedSets.coerceAtLeast(1),
                            reps = rec.recommendedReps.coerceAtLeast(1),
                            targetWeight = rec.recommendedWeightKg,
                            targetWeightOrigin = "auto",
                            weightRecommendationReason = rec.rationaleRu,
                        )
                    }
                },
            )
        }
    }
}
