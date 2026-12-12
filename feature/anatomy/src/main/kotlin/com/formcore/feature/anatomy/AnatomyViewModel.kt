package com.formcore.feature.anatomy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.AnatomyRepository
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MusclePeriod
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

@HiltViewModel
class AnatomyViewModel private constructor(
    private val useCases: AnatomyUseCases,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        useCases: AnatomyUseCases,
    ) : this(
        useCases = useCases,
        computeDispatcher = Dispatchers.Default,
    )

    internal constructor(
        anatomyRepository: AnatomyRepository,
        settingsRepository: SettingsRepository,
        computeDispatcher: CoroutineDispatcher,
    ) : this(
        useCases = AnatomyUseCases(anatomyRepository, settingsRepository),
        computeDispatcher = computeDispatcher,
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
        useCases.observeAnatomyData(),
        useCases.observeSettings(),
        selectedPeriod,
        localDateFlow,
    ) { snapshot, settings, period, today ->
        useCases.computeDomainState(
            snapshot = snapshot,
            settings = settings,
            period = period,
            today = today,
            nowMs = nowMsProvider(),
        )
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()

    val uiState: StateFlow<AnatomyUiState> = combine(
        domainComputedFlow,
        controls,
    ) { domain, ctrl ->
        useCases.assembleUiState(domain, ctrl)
    }
        .flowOn(computeDispatcher)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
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
            useCases.resetMuscleStats(nowMs = nowMs)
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
