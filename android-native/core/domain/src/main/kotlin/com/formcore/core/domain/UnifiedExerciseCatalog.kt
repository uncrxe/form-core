package com.formcore.core.domain

import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ExerciseLocation
import com.formcore.core.model.MuscleGroup

data class UnifiedExerciseEntry(
    val id: String,
    val name: String,
    val nameEn: String,
    val categoryKey: ExerciseCategoryKey?,
    val categoryNameRu: String,
    val subCategory: String?,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup>,
    val isBodyweight: Boolean,
    val requiredEquipment: EquipmentCategory,
    val equipmentNameRu: String,
    val location: ExerciseLocation,
    val difficulty: String,
    val type: String,
    val homeFriendly: Boolean,
    val defaultSets: Int,
    val defaultReps: Int,
    val defaultWeight: Double,
    val defaultRestSeconds: Int,
    val technique: String,
    val alternatives: List<String>,
    val isCustom: Boolean = false,
)

enum class ExerciseLookupStatus {
    EXACT_ID,
    UNIQUE_NAME,
    DISAMBIGUATED,
    AMBIGUOUS_NAME,
    NOT_FOUND,
}

data class ExerciseLookupResult(
    val status: ExerciseLookupStatus,
    val entry: UnifiedExerciseEntry?,
    val matches: List<UnifiedExerciseEntry>,
)

object UnifiedExerciseCatalog {
    val COMPREHENSIVE_FULL_CATALOG: List<ExerciseLibraryItem> by lazy {
        ExerciseCatalogPart1To3.ITEMS + ExerciseCatalogPart4To7.ITEMS
    }

    private fun normalizeNameKey(name: String): String =
        name.trim().lowercase().replace('ё', 'е')

    private fun normalizeItem(item: ExerciseLibraryItem): UnifiedExerciseEntry {
        val normPrimary = MuscleNormalizer.normalizeMuscleKeyPure(item.primaryMuscle) ?: MuscleGroup.CHEST
        val normSecondaries = MuscleNormalizer.normalizeMuscleListPure(item.secondaryMuscles)
            .filter { it != normPrimary }
        return UnifiedExerciseEntry(
            id = item.id,
            name = item.name,
            nameEn = item.nameEn,
            categoryKey = item.categoryKey,
            categoryNameRu = item.categoryNameRu,
            subCategory = item.subCategory,
            primaryMuscle = normPrimary,
            secondaryMuscles = normSecondaries,
            isBodyweight = item.isBodyweight,
            requiredEquipment = item.requiredEquipment,
            equipmentNameRu = item.equipmentNameRu,
            location = item.location,
            difficulty = item.difficulty,
            type = item.type,
            homeFriendly = item.homeFriendly,
            defaultSets = item.defaultSets,
            defaultReps = item.defaultReps,
            defaultWeight = item.defaultWeight,
            defaultRestSeconds = item.defaultRestSeconds,
            technique = item.technique,
            alternatives = item.alternatives,
            isCustom = item.isCustom,
        )
    }

    private val builtInCatalogData: Triple<
        List<UnifiedExerciseEntry>,
        Map<String, UnifiedExerciseEntry>,
        Map<String, List<UnifiedExerciseEntry>>,
    > by lazy {
        val list = mutableListOf<UnifiedExerciseEntry>()
        val byId = LinkedHashMap<String, UnifiedExerciseEntry>()
        val byName = LinkedHashMap<String, MutableList<UnifiedExerciseEntry>>()

        fun addName(rawName: String, entry: UnifiedExerciseEntry) {
            val key = normalizeNameKey(rawName)
            if (key.isEmpty()) return
            val existing = byName.getOrPut(key) { mutableListOf() }
            if (existing.none { it.id == entry.id }) {
                existing.add(entry)
            }
        }

        for (item in COMPREHENSIVE_FULL_CATALOG) {
            val entry = normalizeItem(item)
            if (!byId.containsKey(entry.id)) {
                list.add(entry)
                byId[entry.id] = entry
                addName(entry.name, entry)
                addName(entry.nameEn, entry)
            }
        }

        for (legacy in ExerciseCatalogLegacy.ITEMS) {
            val nameKey = normalizeNameKey(legacy.name)
            if (!byId.containsKey(legacy.id) && !byName.containsKey(nameKey)) {
                val entry = normalizeItem(legacy)
                list.add(entry)
                byId[entry.id] = entry
                addName(entry.name, entry)
                addName(entry.nameEn, entry)
            }
        }

        Triple(list.toList(), byId.toMap(), byName.mapValues { it.value.toList() })
    }

    val UNIFIED_BUILTIN_CATALOG: List<UnifiedExerciseEntry>
        get() = builtInCatalogData.first

    fun getUnifiedCatalog(customExercises: List<ExerciseLibraryItem> = emptyList()): List<UnifiedExerciseEntry> {
        if (customExercises.isEmpty()) return UNIFIED_BUILTIN_CATALOG
        return UNIFIED_BUILTIN_CATALOG + customExercises.map { normalizeItem(it.copy(isCustom = true)) }
    }

    fun getAllLibraryItems(customExercises: List<ExerciseLibraryItem> = emptyList()): List<ExerciseLibraryItem> =
        COMPREHENSIVE_FULL_CATALOG + customExercises.map { it.copy(isCustom = true) }

    fun resolveExerciseInUnifiedCatalog(
        exerciseId: String? = null,
        exerciseName: String? = null,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        preferredPrimaryMuscle: String? = null,
    ): ExerciseLookupResult {
        val (_, byIdMap, byNameMap) = builtInCatalogData

        if (!exerciseId.isNullOrBlank()) {
            val cleanId = exerciseId.trim()
            val customById = customExercises.firstOrNull { it.id == cleanId }
            if (customById != null) {
                val entry = normalizeItem(customById.copy(isCustom = true))
                return ExerciseLookupResult(ExerciseLookupStatus.EXACT_ID, entry, listOf(entry))
            }
            val builtInById = byIdMap[cleanId]
            if (builtInById != null) {
                return ExerciseLookupResult(ExerciseLookupStatus.EXACT_ID, builtInById, listOf(builtInById))
            }
        }

        if (!exerciseName.isNullOrBlank()) {
            val clean = normalizeNameKey(exerciseName)
            if (clean.isNotEmpty()) {
                val candidates = mutableListOf<UnifiedExerciseEntry>()
                val seenIds = LinkedHashSet<String>()

                for (c in customExercises) {
                    if (normalizeNameKey(c.name) == clean ||
                        (c.nameEn.isNotBlank() && normalizeNameKey(c.nameEn) == clean)
                    ) {
                        val entry = normalizeItem(c.copy(isCustom = true))
                        if (seenIds.add(entry.id)) candidates.add(entry)
                    }
                }

                for (m in byNameMap[clean].orEmpty()) {
                    if (seenIds.add(m.id)) candidates.add(m)
                }

                if (candidates.size == 1) {
                    return ExerciseLookupResult(ExerciseLookupStatus.UNIQUE_NAME, candidates[0], candidates)
                }

                if (candidates.size > 1) {
                    val normPref = MuscleNormalizer.normalizeMuscleKeyPure(preferredPrimaryMuscle)
                    if (normPref != null) {
                        val byMuscle = candidates.filter { it.primaryMuscle == normPref }
                        if (byMuscle.size == 1) {
                            return ExerciseLookupResult(ExerciseLookupStatus.DISAMBIGUATED, byMuscle[0], candidates)
                        }
                    }
                    return ExerciseLookupResult(ExerciseLookupStatus.AMBIGUOUS_NAME, null, candidates)
                }
            }
        }

        return ExerciseLookupResult(ExerciseLookupStatus.NOT_FOUND, null, emptyList())
    }

    fun findExerciseInUnifiedCatalog(
        exerciseId: String? = null,
        exerciseName: String? = null,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
        preferredPrimaryMuscle: String? = null,
    ): UnifiedExerciseEntry? =
        resolveExerciseInUnifiedCatalog(exerciseId, exerciseName, customExercises, preferredPrimaryMuscle).entry

    fun isBodyweightOnlyExercise(
        exerciseId: String? = null,
        name: String? = null,
        targetMuscle: String? = null,
        isBodyweight: Boolean? = null,
        requiredEquipment: String? = null,
        customExercises: List<ExerciseLibraryItem> = emptyList(),
    ): Boolean {
        val catalogEntry = findExerciseInUnifiedCatalog(
            exerciseId = exerciseId,
            exerciseName = name,
            customExercises = customExercises,
            preferredPrimaryMuscle = targetMuscle,
        )

        val rawEquipment = requiredEquipment?.trim()?.takeIf { it.isNotEmpty() }
            ?: catalogEntry?.requiredEquipment?.rawKey

        if (rawEquipment == EquipmentCategory.JUMP_ROPE.rawKey) {
            return true
        }

        val resolvedIsBodyweight = isBodyweight ?: catalogEntry?.isBodyweight ?: false
        if (!resolvedIsBodyweight) return false
        if (rawEquipment.isNullOrBlank()) return true
        return rawEquipment == EquipmentCategory.BODYWEIGHT.rawKey
    }
}
