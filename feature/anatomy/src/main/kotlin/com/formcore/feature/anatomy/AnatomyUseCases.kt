package com.formcore.feature.anatomy

import com.formcore.core.domain.AnatomyRepository
import com.formcore.core.domain.AnatomySnapshot
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.domain.MuscleSymmetrySummary
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStatus
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import javax.inject.Inject

internal data class AnatomyControls(
    val viewMode: AnatomyAtlasViewMode = AnatomyAtlasViewMode.DUAL,
    val selectedMuscleId: String? = null,
    val activeAnchor: AtlasAnchor? = null,
    val isDetailsExpanded: Boolean = false,
    val isDirectoryOpen: Boolean = false,
    val directorySearchQuery: String = "",
    val showResetDialog: Boolean = false,
)

internal data class AnatomyDomainComputed(
    val period: MusclePeriod,
    val effectivePercentByRawKey: Map<String, Int>,
    val musclesList: List<AnatomyMuscleItemUi>,
    val topTwoMuscles: List<AnatomyMuscleItemUi>,
    val muscleIdsSet: Set<String>,
    val symmetry: MuscleSymmetrySummary,
    val hasActiveReset: Boolean,
    val isMotionReduced: Boolean,
)

class AnatomyUseCases @Inject constructor(
    private val anatomyRepository: AnatomyRepository,
    private val settingsRepository: SettingsRepository,
) {
    fun observeAnatomyData(): Flow<AnatomySnapshot> = anatomyRepository.observeAnatomyData()

    fun observeSettings(): Flow<AppSettings> = settingsRepository.observeSettings()

    internal fun computeDomainState(
        snapshot: AnatomySnapshot,
        settings: AppSettings,
        period: MusclePeriod,
        today: LocalDate,
        nowMs: Long,
    ): AnatomyDomainComputed {
        val muscleStats = MuscleLoadEngine.calculateMuscleStats(
            workoutSessions = snapshot.workoutSessions,
            sportSessions = snapshot.sportSessions,
            userProfile = snapshot.userProfile,
            customExercises = snapshot.customExercises,
            period = period,
            resetTimeMs = snapshot.anatomyResetTimeMs,
            today = today,
            nowMs = nowMs,
        )

        val effectivePercentByRawKey = buildMap {
            MuscleGroup.entries.forEach { mg ->
                put(mg.rawKey, MuscleLoadEngine.getEffectiveMusclePercent(mg, muscleStats))
            }
        }

        val musclesList = MuscleDefinitions.CANONICAL_ANATOMY_MUSCLES.map { key ->
            val info = MuscleDefinitions.of(key)
            val stat: MuscleLoadStats = muscleStats[key] ?: MuscleLoadStats(
                muscle = key,
                nameRu = info.nameRu,
                percent = 0,
                weeklyTonnageKg = 0,
                recentWorkoutsCount = 0,
                exerciseCount = 0,
                setsCount = 0,
                recoveryTime = "Готов",
                status = MuscleRecoveryStatus.RECOVERED,
                history = emptyList(),
                hasData = false,
            )

            val lastTrainedRaw = MuscleLoadEngine.getMuscleLastTrainedDate(
                muscleKey = key,
                stats = muscleStats,
                allSessions = snapshot.workoutSessions,
                allSports = snapshot.sportSessions,
                customExercises = snapshot.customExercises,
            )

            val extended = MuscleLoadEngine.getExtendedMuscleStateAndRecommendation(
                percent = stat.percent,
                status = stat.status,
                history = stat.history,
                muscleKey = key,
            )

            AnatomyMuscleItemUi(
                key = key,
                nameRu = info.nameRu,
                category = info.category,
                categoryGroup = MuscleDefinitions.categoryGroupOf(key),
                categoryName = info.category.labelRu,
                locationRu = info.locationRu,
                functionRu = info.functionRu,
                percent = stat.percent,
                status = stat.status,
                recoveryTime = stat.recoveryTime ?: "Готов",
                setsCount = stat.setsCount,
                exerciseCount = stat.exerciseCount,
                weeklyTonnageKg = stat.weeklyTonnageKg,
                history = stat.history,
                lastTrainedFormatted = MuscleLoadEngine.formatRussianRelativeDate(lastTrainedRaw, today),
                stateLabel = extended.stateLabel,
                stateTone = extended.tone,
                recommendation = extended.recommendation,
                humorousStatus = extended.humorousStatus,
                displayStatus = extended.displayStatus,
                loadLevel = MuscleLoadEngine.getLoadLevel(stat.percent),
            )
        }.sortedWith(
            compareByDescending<AnatomyMuscleItemUi> { it.percent }
                .thenBy { it.nameRu },
        )

        val symmetry = MuscleLoadEngine.calculateSymmetry(
            workoutSessions = snapshot.workoutSessions,
            stats = muscleStats,
            userProfile = snapshot.userProfile,
            period = period,
            resetTimeMs = snapshot.anatomyResetTimeMs,
            today = today,
        )

        val isMotionReduced = settings.reducedMotion || settings.animationMode == AnimationMode.OFF

        return AnatomyDomainComputed(
            period = period,
            effectivePercentByRawKey = effectivePercentByRawKey,
            musclesList = musclesList,
            topTwoMuscles = musclesList.take(2),
            muscleIdsSet = musclesList.mapTo(HashSet(musclesList.size)) { it.key.rawKey },
            symmetry = symmetry,
            hasActiveReset = (snapshot.anatomyResetTimeMs ?: 0L) > 0L,
            isMotionReduced = isMotionReduced,
        )
    }

    internal fun assembleUiState(
        domain: AnatomyDomainComputed,
        ctrl: AnatomyControls,
    ): AnatomyUiState {
        val trimmedQuery = ctrl.directorySearchQuery.trim().lowercase()
        val filtered = if (trimmedQuery.isEmpty()) {
            domain.musclesList
        } else {
            domain.musclesList.filter { m ->
                m.nameRu.lowercase().contains(trimmedQuery) ||
                    m.categoryGroup.lowercase().contains(trimmedQuery) ||
                    m.displayStatus.lowercase().contains(trimmedQuery)
            }
        }

        val byCategory = filtered.groupBy { it.categoryGroup }
        val grouped = MuscleDefinitions.CATEGORY_ORDER.mapNotNull { cat ->
            val items = byCategory[cat]?.sortedWith(
                compareByDescending<AnatomyMuscleItemUi> { it.percent }.thenBy { it.nameRu },
            )
            if (items.isNullOrEmpty()) null else cat to items
        }

        val validSelectedId = ctrl.selectedMuscleId?.takeIf { it in domain.muscleIdsSet }
        val validAnchor = if (validSelectedId != null) ctrl.activeAnchor else null
        val validDetailsExpanded = if (validSelectedId != null) ctrl.isDetailsExpanded else false

        return AnatomyUiState(
            period = domain.period,
            viewMode = ctrl.viewMode,
            effectivePercentByRawKey = domain.effectivePercentByRawKey,
            musclesList = domain.musclesList,
            topTwoMuscles = domain.topTwoMuscles,
            symmetry = domain.symmetry,
            selectedMuscleId = validSelectedId,
            activeAnchor = validAnchor,
            isDetailsExpanded = validDetailsExpanded,
            isDirectoryOpen = ctrl.isDirectoryOpen,
            directorySearchQuery = ctrl.directorySearchQuery,
            filteredDirectoryMuscles = filtered,
            groupedDirectoryMuscles = grouped,
            showResetDialog = ctrl.showResetDialog,
            hasActiveReset = domain.hasActiveReset,
            isMotionReduced = domain.isMotionReduced,
        )
    }

    suspend fun resetMuscleStats(nowMs: Long) {
        anatomyRepository.resetMuscleStats(nowMs = nowMs)
    }
}
