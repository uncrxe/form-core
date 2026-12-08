package com.formcore.feature.anatomy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.data.AnatomyRepository
import com.formcore.core.data.SettingsRepository
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Collections
import javax.inject.Inject
import kotlin.math.hypot

private data class AnatomyControls(
    val viewMode: AnatomyAtlasViewMode = AnatomyAtlasViewMode.DUAL,
    val selectedMuscleId: String? = null,
    val activeAnchor: AtlasAnchor? = null,
    val isDetailsExpanded: Boolean = false,
    val isDirectoryOpen: Boolean = false,
    val directorySearchQuery: String = "",
    val showResetDialog: Boolean = false,
)

private data class AnatomyDomainComputed(
    val period: MusclePeriod,
    val effectivePercentByRawKey: Map<String, Int>,
    val musclesList: List<AnatomyMuscleItemUi>,
    val topTwoMuscles: List<AnatomyMuscleItemUi>,
    val muscleIdsSet: Set<String>,
    val symmetry: com.formcore.core.domain.MuscleSymmetrySummary,
    val hasActiveReset: Boolean,
    val isMotionReduced: Boolean,
)

@HiltViewModel
class AnatomyViewModel internal constructor(
    private val anatomyRepository: AnatomyRepository,
    settingsRepository: SettingsRepository,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        anatomyRepository: AnatomyRepository,
        settingsRepository: SettingsRepository,
    ) : this(
        anatomyRepository = anatomyRepository,
        settingsRepository = settingsRepository,
        computeDispatcher = Dispatchers.Default,
    )

    internal var nowProvider: () -> LocalDate = { LocalDate.now() }
    internal var nowMsProvider: () -> Long = { System.currentTimeMillis() }

    private val localDateFlow: Flow<LocalDate> = flow {
        while (true) {
            emit(nowProvider())
            val waitMs = DateUtils.millisUntilNextLocalMidnight(nowMsProvider()).coerceAtLeast(1_000L)
            delay(waitMs)
        }
    }.distinctUntilChanged()

    private val selectedPeriod = MutableStateFlow(MusclePeriod.DAYS_7)
    private val controls = MutableStateFlow(AnatomyControls())
    private val inFlightKeys = Collections.synchronizedSet(mutableSetOf<String>())

    private fun launchGuarded(key: String, block: suspend () -> Unit) {
        if (!inFlightKeys.add(key)) return
        viewModelScope.launch {
            try {
                block()
            } catch (ce: CancellationException) {
                throw ce
            } finally {
                inFlightKeys.remove(key)
            }
        }
    }

    private val domainComputedFlow: Flow<AnatomyDomainComputed> = combine(
        anatomyRepository.observeAnatomyData(),
        settingsRepository.observeSettings(),
        selectedPeriod,
        localDateFlow,
    ) { snapshot, settings, period, today ->
        val nowMs = nowMsProvider()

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

        AnatomyDomainComputed(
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
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<AnatomyUiState> = combine(
        domainComputedFlow,
        controls,
    ) { domain, ctrl ->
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

        AnatomyUiState(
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
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AnatomyUiState(),
        )

    fun onSelectPeriod(period: MusclePeriod) {
        selectedPeriod.value = period
    }

    fun onSelectViewMode(viewMode: AnatomyAtlasViewMode) {
        controls.update { it.copy(viewMode = viewMode) }
    }

    fun onSelectMuscle(
        muscle: MuscleGroup,
        mappingData: AtlasMappingData? = null,
    ) {
        controls.update { cur ->
            if (cur.selectedMuscleId == muscle.rawKey) {
                cur.copy(selectedMuscleId = null, activeAnchor = null, isDetailsExpanded = false)
            } else {
                cur.copy(
                    selectedMuscleId = muscle.rawKey,
                    activeAnchor = AnatomyAtlasGeometry.resolveAnchorForMuscle(muscle, mappingData),
                    isDetailsExpanded = false,
                )
            }
        }
    }

    fun onSelectMuscleFromDirectory(
        muscle: MuscleGroup,
        mappingData: AtlasMappingData? = null,
    ) {
        controls.update { cur ->
            cur.copy(
                selectedMuscleId = muscle.rawKey,
                activeAnchor = AnatomyAtlasGeometry.resolveAnchorForMuscle(muscle, mappingData),
                isDetailsExpanded = false,
                isDirectoryOpen = false,
            )
        }
    }

    fun onAtlasRegionTapped(
        region: AtlasRegion?,
        mappingData: AtlasMappingData?,
        clickX: Int,
        clickY: Int,
    ) {
        val target = AnatomyAtlasGeometry.resolveMuscleFromRegion(region) ?: return
        val normalizedTarget = if (target == MuscleGroup.REAR_DELTS_CAMEL) {
            MuscleGroup.REAR_DELTS
        } else {
            target
        }
        val tappedX = region?.center?.x ?: clickX
        val tappedY = region?.center?.y ?: clickY
        controls.update { cur ->
            val currentAnchor = cur.activeAnchor
            val clickedSameSide = cur.selectedMuscleId == normalizedTarget.rawKey &&
                currentAnchor != null &&
                hypot(currentAnchor.x - tappedX.toFloat(), currentAnchor.y - tappedY.toFloat()) < 40f

            if (clickedSameSide) {
                cur.copy(selectedMuscleId = null, activeAnchor = null, isDetailsExpanded = false)
            } else {
                cur.copy(
                    selectedMuscleId = normalizedTarget.rawKey,
                    activeAnchor = AnatomyAtlasGeometry.resolveAnchorForMuscle(
                        muscle = normalizedTarget,
                        mappingData = mappingData,
                        tappedCenterX = tappedX,
                        tappedCenterY = tappedY,
                    ),
                    isDetailsExpanded = false,
                )
            }
        }
    }

    fun onClearSelection() {
        controls.update {
            it.copy(selectedMuscleId = null, activeAnchor = null, isDetailsExpanded = false)
        }
    }

    fun onToggleDetailsExpanded() {
        controls.update { it.copy(isDetailsExpanded = !it.isDetailsExpanded) }
    }

    fun onOpenDirectory() {
        controls.update { it.copy(isDirectoryOpen = true) }
    }

    fun onCloseDirectory() {
        controls.update { it.copy(isDirectoryOpen = false) }
    }

    fun onUpdateDirectorySearch(query: String) {
        controls.update { it.copy(directorySearchQuery = query) }
    }

    fun onOpenResetDialog() {
        controls.update { it.copy(showResetDialog = true) }
    }

    fun onDismissResetDialog() {
        controls.update { it.copy(showResetDialog = false) }
    }

    fun onConfirmResetHeatmap() {
        val nowMs = nowMsProvider()
        launchGuarded("reset_heatmap") {
            anatomyRepository.resetMuscleStats(nowMs = nowMs)
            controls.update {
                it.copy(
                    showResetDialog = false,
                    selectedMuscleId = null,
                    activeAnchor = null,
                    isDetailsExpanded = false,
                )
            }
        }
    }
}
