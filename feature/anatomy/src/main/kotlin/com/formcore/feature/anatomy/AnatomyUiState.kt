package com.formcore.feature.anatomy

import androidx.compose.runtime.Immutable
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.domain.MuscleSymmetrySummary
import com.formcore.core.model.MuscleCategory
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.MuscleLoadHistoryItem
import com.formcore.core.model.MusclePeriod
import com.formcore.core.model.MuscleRecoveryStage
import com.formcore.core.model.MuscleRecoveryStatus

enum class AnatomyAtlasViewMode(val labelRu: String) {
    DUAL("Оба"),
    FRONT("Спереди"),
    BACK("Сзади"),
}

@Immutable
data class AnatomyMuscleItemUi(
    val key: MuscleGroup,
    val nameRu: String,
    val category: MuscleCategory,
    val categoryGroup: String,
    val categoryName: String,
    val locationRu: String,
    val functionRu: String,
    val percent: Int,
    val rawPercent: Double = percent.toDouble(),
    val status: MuscleRecoveryStatus,
    val recoveryStage: MuscleRecoveryStage = MuscleRecoveryStage.UNTRAINED,
    val recoveryProgress: Float = 1f,
    val recoveryTime: String,
    val setsCount: Int,
    val exerciseCount: Int,
    val weeklyTonnageKg: Int,
    val history: List<MuscleLoadHistoryItem>,
    val lastTrainedFormatted: String,
    val stateLabel: String,
    val stateTone: MuscleStateTone,
    val recommendation: String,
    val humorousStatus: String?,
    val displayStatus: String,
    val loadLevel: MuscleLoadLevel,
)

@Immutable
data class AnatomyUiState(
    val period: MusclePeriod = MusclePeriod.DAYS_30,
    val viewMode: AnatomyAtlasViewMode = AnatomyAtlasViewMode.DUAL,
    val effectivePercentByRawKey: Map<String, Int> = emptyMap(),
    val effectiveTintArgbByRawKey: Map<String, Int> = emptyMap(),
    val musclesList: List<AnatomyMuscleItemUi> = emptyList(),
    val topTwoMuscles: List<AnatomyMuscleItemUi> = emptyList(),
    val symmetry: MuscleSymmetrySummary = MuscleSymmetrySummary(
        leftPercent = 50.0,
        rightPercent = 50.0,
        leftTonnageKg = 0,
        rightTonnageKg = 0,
        diffPercentText = "0.0",
    ),
    val selectedMuscleId: String? = null,
    val activeAnchor: AtlasAnchor? = null,
    val isDetailsExpanded: Boolean = false,
    val isDirectoryOpen: Boolean = false,
    val directorySearchQuery: String = "",
    val filteredDirectoryMuscles: List<AnatomyMuscleItemUi> = emptyList(),
    val groupedDirectoryMuscles: List<Pair<String, List<AnatomyMuscleItemUi>>> = emptyList(),
    val showResetDialog: Boolean = false,
    val hasActiveReset: Boolean = false,
    val isMotionReduced: Boolean = false,
) {
    val selectedMuscle: MuscleGroup?
        get() = selectedMuscleId?.let { MuscleGroup.fromRaw(it) }

    val selectedMuscleData: AnatomyMuscleItemUi?
        get() = selectedMuscle?.let { target -> musclesList.firstOrNull { it.key == target } }

    val periodShortLabelRu: String
        get() = when (period) {
            MusclePeriod.SESSION -> "сессия"
            MusclePeriod.DAYS_7 -> "7 дней"
            MusclePeriod.DAYS_30 -> "30 дней"
            MusclePeriod.DAYS_90 -> "90 дней"
            MusclePeriod.ALL -> "всё время"
        }

    val periodCompactBadgeRu: String
        get() = when (period) {
            MusclePeriod.SESSION -> "сессия"
            MusclePeriod.DAYS_7 -> "7д"
            MusclePeriod.DAYS_30 -> "30д"
            MusclePeriod.DAYS_90 -> "90д"
            MusclePeriod.ALL -> "всё"
        }
}
