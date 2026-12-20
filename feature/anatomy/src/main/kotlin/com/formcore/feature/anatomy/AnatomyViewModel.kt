package com.formcore.feature.anatomy

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.formcore.core.domain.AnatomyRepository
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.MuscleRecoveryCalculator
import com.formcore.core.domain.SettingsRepository
import com.formcore.core.domain.SystemTimeProvider
import com.formcore.core.domain.TimeProvider
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MusclePeriod
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Collections
import javax.inject.Inject
import kotlin.math.hypot

@HiltViewModel
class AnatomyViewModel private constructor(
    private val useCases: AnatomyUseCases,
    private val timeProvider: TimeProvider,
    private val computeDispatcher: CoroutineDispatcher,
) : ViewModel() {

    @Inject
    constructor(
        useCases: AnatomyUseCases,
        timeProvider: TimeProvider,
    ) : this(
        useCases = useCases,
        timeProvider = timeProvider,
        computeDispatcher = Dispatchers.Default,
    )

    internal constructor(
        anatomyRepository: AnatomyRepository,
        settingsRepository: SettingsRepository,
        computeDispatcher: CoroutineDispatcher,
        timeProvider: TimeProvider = SystemTimeProvider,
    ) : this(
        useCases = AnatomyUseCases(anatomyRepository, settingsRepository),
        timeProvider = timeProvider,
        computeDispatcher = computeDispatcher,
    )

    internal var nowProvider: () -> LocalDate = { timeProvider.currentLocalDate() }
    internal var nowMsProvider: () -> Long = { timeProvider.currentTimeMillis() }
    internal var zoneIdProvider: () -> ZoneId = { timeProvider.currentZoneId() }

    private val selectedPeriod = MutableStateFlow(MusclePeriod.DAYS_30)
    private val controls = MutableStateFlow(AnatomyControls())
    private val isScreenActive = MutableStateFlow(false)
    private val refreshNonce = MutableStateFlow(0L)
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

    @OptIn(ExperimentalCoroutinesApi::class)
    private val domainComputedFlow: Flow<AnatomyDomainComputed> = combine(
        useCases.observeAnatomyData(),
        useCases.observeSettings(),
        selectedPeriod,
        isScreenActive,
        refreshNonce,
    ) { snapshot, settings, period, active, _ ->
        Triple(Triple(snapshot, settings, period), active, Unit)
    }.transformLatest { (inputs, active, _) ->
        val (snapshot, settings, period) = inputs
        var tickResult = useCases.computeDomainStateWithRecoveryMeta(
            snapshot = snapshot,
            settings = settings,
            period = period,
            today = nowProvider(),
            nowMs = nowMsProvider(),
            zoneId = zoneIdProvider(),
        )
        emit(tickResult.domain)

        if (!active) return@transformLatest

        while (currentCoroutineContext().isActive) {
            val recoveryWait = MuscleRecoveryCalculator.computeNextTickDelayMs(
                recoveryStates = tickResult.activeRecoveryStates,
            )
            val midnightWait = DateUtils.millisUntilNextLocalMidnight(
                nowMs = nowMsProvider(),
                zoneId = zoneIdProvider(),
            ).coerceAtLeast(1_000L)
            val waitMs = if (recoveryWait != null) minOf(recoveryWait, midnightWait) else midnightWait
            delay(waitMs)
            tickResult = useCases.computeDomainStateWithRecoveryMeta(
                snapshot = snapshot,
                settings = settings,
                period = period,
                today = nowProvider(),
                nowMs = nowMsProvider(),
                zoneId = zoneIdProvider(),
            )
            emit(tickResult.domain)
        }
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

    fun setScreenActive(active: Boolean) {
        if (isScreenActive.value != active) {
            isScreenActive.value = active
        } else if (active) {
            refreshRecoveryNow()
        }
    }

    fun refreshRecoveryNow() {
        refreshNonce.update { it + 1L }
    }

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
