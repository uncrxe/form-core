package com.formcore.feature.anatomy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.model.MusclePeriod
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

private data class LoadColorUiSpec(
    val textColor: Color,
    val barBrush: Brush,
    val badgeBorder: Color,
    val badgeBg: Color,
)

private val MAXIMUM_BAR_BRUSH = Brush.horizontalGradient(
    colors = listOf(Color(0xFF58C995), Color(0xFF2CE89B), Color(0xFF00FFA3)),
)

private val LOAD_COLORS_BY_LEVEL: Map<MuscleLoadLevel, LoadColorUiSpec> = mapOf(
    MuscleLoadLevel.REST to LoadColorUiSpec(
        textColor = Color(0xFF9CA3AF),
        barBrush = SolidColor(Color(0xFF2A3437)),
        badgeBorder = Color(0xFF263336),
        badgeBg = Color(0xFF121B1D),
    ),
    MuscleLoadLevel.LIGHT to LoadColorUiSpec(
        textColor = Color(0xFFA7C2AF),
        barBrush = SolidColor(Color(0xFF739680)),
        badgeBorder = Color(0xFF2A4234),
        badgeBg = Color(0xFF14231A),
    ),
    MuscleLoadLevel.MODERATE to LoadColorUiSpec(
        textColor = Color(0xFF58C995),
        barBrush = SolidColor(Color(0xFF58C995)),
        badgeBorder = Color(0xFF25573E),
        badgeBg = Color(0xFF122A20),
    ),
    MuscleLoadLevel.OPTIMAL to LoadColorUiSpec(
        textColor = Color(0xFF4ADE80),
        barBrush = SolidColor(Color(0xFF34D399)),
        badgeBorder = Color(0xFF1C5C3D),
        badgeBg = Color(0xFF103422),
    ),
    MuscleLoadLevel.HIGH to LoadColorUiSpec(
        textColor = Color(0xFF58C995),
        barBrush = SolidColor(Color(0xFF58C995)),
        badgeBorder = Color(0xFF1E5638),
        badgeBg = Color(0xFF0E281B),
    ),
    MuscleLoadLevel.MAXIMUM to LoadColorUiSpec(
        textColor = Color(0xFF00FFA3),
        barBrush = MAXIMUM_BAR_BRUSH,
        badgeBorder = Color(0x6600FFA3),
        badgeBg = Color(0xFF0A2E1D),
    ),
    MuscleLoadLevel.OVERLOAD to LoadColorUiSpec(
        textColor = Color(0xFF00FFA3),
        barBrush = MAXIMUM_BAR_BRUSH,
        badgeBorder = Color(0x6600FFA3),
        badgeBg = Color(0xFF0A2E1D),
    ),
)

private fun loadColorsForLevel(level: MuscleLoadLevel): LoadColorUiSpec =
    LOAD_COLORS_BY_LEVEL.getValue(level)

private data class ToneBadgeColors(
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color,
)

private val BADGE_COLORS_BY_TONE: Map<MuscleStateTone, ToneBadgeColors> = mapOf(
    MuscleStateTone.NEUTRAL to ToneBadgeColors(
        textColor = Color(0xFF9CA3AF),
        bgColor = Color(0xFF141C1E),
        borderColor = Color(0xFF252D2F),
    ),
    MuscleStateTone.MINT to ToneBadgeColors(
        textColor = Color(0xFF58C995),
        bgColor = Color(0xFF142E23),
        borderColor = Color(0xFF244F38),
    ),
    MuscleStateTone.POSITIVE to ToneBadgeColors(
        textColor = Color(0xFF34D399),
        bgColor = Color(0xFF103020),
        borderColor = Color(0xFF1C5438),
    ),
    MuscleStateTone.AMBER to ToneBadgeColors(
        textColor = Color(0xFFF59E0B),
        bgColor = Color(0xFF241A0E),
        borderColor = Color(0xFF4A3315),
    ),
    MuscleStateTone.ORANGE to ToneBadgeColors(
        textColor = Color(0xFFF97316),
        bgColor = Color(0xFF28170D),
        borderColor = Color(0xFF4D2813),
    ),
    MuscleStateTone.DANGER to ToneBadgeColors(
        textColor = Color(0xFFEF4444),
        bgColor = Color(0xFF2A1215),
        borderColor = Color(0xFF521B20),
    ),
)

private fun badgeColorsForTone(tone: MuscleStateTone): ToneBadgeColors =
    BADGE_COLORS_BY_TONE.getValue(tone)

@Composable
fun AnatomyScreen(
    modifier: Modifier = Modifier,
    viewModel: AnatomyViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var cachedMapping by remember { mutableStateOf<AtlasMappingData?>(null) }

    val topMuscles = remember(state.topTwoMuscles) {
        state.topTwoMuscles.filter { it.percent > 0 || it.setsCount > 0 }
    }
    val selectedMuscle = state.selectedMuscleData
    val isSelectedInTop = selectedMuscle != null && topMuscles.any { it.key == selectedMuscle.key }
    val selectedNonTopMuscle = if (selectedMuscle != null && !isSelectedInTop) selectedMuscle else null
    var lastNonTopMuscle by remember { mutableStateOf<AnatomyMuscleItemUi?>(null) }
    if (selectedNonTopMuscle != null) {
        lastNonTopMuscle = selectedNonTopMuscle
    }

    val bottomContentPadding = formBottomNavContentPadding()
    val bottomClearancePx = with(density) { bottomContentPadding.toPx() }
    val itemSpacingPx = with(density) { 12.dp.toPx() }
    var lazyViewportBottomInRoot by remember { mutableFloatStateOf(0f) }
    var atlasBottomInRoot by remember { mutableFloatStateOf(0f) }
    var selectedSummaryHeightPx by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(state.selectedMuscleId) {
        if (state.selectedMuscleId == null) return@LaunchedEffect
        withFrameNanos { }
        withFrameNanos { }
        val safeBottom = lazyViewportBottomInRoot - bottomClearancePx
        if (safeBottom <= 0f) return@LaunchedEffect

        val isAtlasVisible = listState.layoutInfo.visibleItemsInfo.any { it.key == "anatomy_atlas" }
        if (!isAtlasVisible) {
            if (state.isMotionReduced) {
                listState.scrollToItem(1)
            } else {
                listState.animateScrollToItem(1)
            }
            withFrameNanos { }
        }

        if (selectedSummaryHeightPx <= 0f) {
            withFrameNanos { }
        }
        if (atlasBottomInRoot > 0f && selectedSummaryHeightPx > 0f) {
            val expectedSummaryBottom = atlasBottomInRoot + itemSpacingPx + selectedSummaryHeightPx
            val scrollDelta = expectedSummaryBottom - safeBottom
            if (scrollDelta > 2f) {
                if (state.isMotionReduced) {
                    listState.scrollBy(scrollDelta)
                } else {
                    listState.animateScrollBy(
                        value = scrollDelta,
                        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                    )
                }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding()
            .miuixOverscroll()
            .onGloballyPositioned { coords ->
                lazyViewportBottomInRoot = coords.positionInRoot().y + coords.size.height
            },
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Header + Action Buttons
        item(key = "anatomy_header", contentType = "anatomy_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccessibilityNew,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Анатомия мышц",
                                color = colors.textPrimary,
                                fontSize = 21.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp,
                            )
                        }
                    }
                }

                // Controls Row: Reset + Active Reset Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = viewModel::onOpenResetDialog),
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Сбросить тепловую карту",
                                tint = colors.danger,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Сбросить",
                                color = colors.danger,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }

                    if (state.hasActiveReset) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderElevated),
                        ) {
                            Text(
                                text = "Сброс активен",
                                color = colors.mintPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            )
                        }
                    }
                }

                // Period Selector Bar: Сессия / 7 дней / 30 дней / Всё время
                PeriodSegmentedSelector(
                    selectedPeriod = state.period,
                    onSelectPeriod = viewModel::onSelectPeriod,
                )
            }
        }

        // 2. Interactive 2D Front & Back Muscle Atlas
        item(key = "anatomy_atlas", contentType = "anatomy_atlas") {
            FormSurfaceCard(
                modifier = Modifier.onGloballyPositioned { coords ->
                    atlasBottomInRoot = coords.positionInRoot().y + coords.size.height
                },
                contentPadding = 10.dp,
                shape = RoundedCornerShape(22.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Атлас нагрузки (${state.periodShortLabelRu})",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                AnatomyMapCanvas(
                    viewMode = AnatomyAtlasViewMode.DUAL,
                    effectivePercentByRawKey = state.effectivePercentByRawKey,
                    selectedMuscleData = state.selectedMuscleData,
                    activeAnchor = state.activeAnchor,
                    isMotionReduced = state.isMotionReduced,
                    onAssetsReady = { cachedMapping = it },
                    onRegionTapped = { region, mapping, x, y ->
                        viewModel.onAtlasRegionTapped(region, mapping, x, y)
                    },
                )
            }
        }

        // 3. Inline Card for Non-Top-2 Muscle Tapped on Body (stable key for in-place updates)
        item(key = "selected_non_top_muscle", contentType = "anatomy_selected_muscle") {
            AnimatedVisibility(
                visible = selectedNonTopMuscle != null,
                enter = if (state.isMotionReduced) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                        expandVertically(tween(280, easing = FastOutSlowInEasing))
                },
                exit = if (state.isMotionReduced) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(220, easing = FastOutSlowInEasing)) +
                        shrinkVertically(tween(260, easing = FastOutSlowInEasing))
                },
            ) {
                lastNonTopMuscle?.let { muscle ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TopMuscleCard(
                            muscle = muscle,
                            isSelected = true,
                            isCompactSideBySide = false,
                            isMotionReduced = state.isMotionReduced,
                            onClick = { viewModel.onSelectMuscle(muscle.key, cachedMapping) },
                            modifier = Modifier.onGloballyPositioned { coords ->
                                if (selectedNonTopMuscle != null) {
                                    selectedSummaryHeightPx = coords.size.height.toFloat()
                                }
                            },
                        )
                        MuscleDetailsBody(
                            muscle = muscle,
                            periodBadge = state.periodCompactBadgeRu,
                            isDetailsExpanded = state.isDetailsExpanded,
                            isMotionReduced = state.isMotionReduced,
                            onToggleExpand = viewModel::onToggleDetailsExpanded,
                        )
                    }
                }
            }
        }

        // 4. Top Two Loaded Muscle Cards (side-by-side -> animated expand & details)
        item(key = "top_muscles_block", contentType = "anatomy_top_muscles") {
            TopMusclesSection(
                topMuscles = topMuscles,
                selectedMuscleId = state.selectedMuscleId,
                periodBadge = state.periodCompactBadgeRu,
                isDetailsExpanded = state.isDetailsExpanded,
                isMotionReduced = state.isMotionReduced,
                onSelectMuscle = { key -> viewModel.onSelectMuscle(key, cachedMapping) },
                onToggleDetailsExpanded = viewModel::onToggleDetailsExpanded,
                onSelectedSummaryHeightMeasured = { heightPx ->
                    if (isSelectedInTop) {
                        selectedSummaryHeightPx = heightPx
                    }
                },
            )
        }

        // 5. Muscle Cards Entrance Button (single card at the bottom of the Anatomy section)
        item(key = "muscle_cards_entrance", contentType = "anatomy_directory_button") {
            MuscleDirectoryEntranceButton(
                count = state.musclesList.size,
                onClick = viewModel::onOpenDirectory,
            )
        }
    }

    // All Muscles Directory Card Sheet
    if (state.isDirectoryOpen) {
        MuscleDirectorySheetContent(
            state = state,
            isMotionReduced = state.isMotionReduced,
            onSearchChange = viewModel::onUpdateDirectorySearch,
            onSelectMuscle = { key -> viewModel.onSelectMuscleFromDirectory(key, cachedMapping) },
            onClose = viewModel::onCloseDirectory,
        )
    }

    // Heatmap Reset Confirmation Dialog
    if (state.showResetDialog) {
        FormCompactDialog(
            onDismissRequest = viewModel::onDismissResetDialog,
            title = "Сбросить тепловую карту?",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.danger,
            buttons = {
                TextButton(onClick = viewModel::onDismissResetDialog) {
                    Text("Отмена", color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = viewModel::onConfirmResetHeatmap) {
                    Text("Да, сбросить", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Это действие обнулит накопленный процент нагрузки на все группы мышц и вернёт анатомический атлас в исходное нейтральное состояние.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            Surface(
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
            ) {
                Text(
                    text = "История ваших тренировок, выполненные упражнения и программы сохранятся в полной сохранности.",
                    color = colors.mintPrimary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }
    }
}

@Composable
private fun PeriodSegmentedSelector(
    selectedPeriod: MusclePeriod,
    onSelectPeriod: (MusclePeriod) -> Unit,
) {
    val colors = FormTheme.colors
    val periods = remember {
        listOf(
            MusclePeriod.SESSION to "Сессия",
            MusclePeriod.DAYS_7 to "7 дней",
            MusclePeriod.DAYS_30 to "30 дней",
            MusclePeriod.ALL to "Всё время",
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            periods.forEach { (period, label) ->
                val isSelected = selectedPeriod == period
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPeriod(period) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) colors.navActivePill else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopMusclesSection(
    topMuscles: List<AnatomyMuscleItemUi>,
    selectedMuscleId: String?,
    periodBadge: String,
    isDetailsExpanded: Boolean,
    isMotionReduced: Boolean,
    onSelectMuscle: (com.formcore.core.model.MuscleGroup) -> Unit,
    onToggleDetailsExpanded: () -> Unit,
    onSelectedSummaryHeightMeasured: (Float) -> Unit,
) {
    when {
        topMuscles.isEmpty() -> {
            FormInlineEmptyState(
                title = "Нет нагрузки за выбранный период",
                subtitle = "Завершите тренировку или выберите другой период, чтобы увидеть нагруженные мышцы.",
                icon = Icons.Rounded.AccessibilityNew,
            )
        }
        topMuscles.size == 1 -> {
            val single = topMuscles[0]
            val isSelected = selectedMuscleId == single.key.rawKey
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TopMuscleCard(
                    muscle = single,
                    isSelected = isSelected,
                    isCompactSideBySide = false,
                    isMotionReduced = isMotionReduced,
                    onClick = { onSelectMuscle(single.key) },
                    modifier = Modifier.onGloballyPositioned { coords ->
                        if (isSelected) {
                            onSelectedSummaryHeightMeasured(coords.size.height.toFloat())
                        }
                    },
                )
                AnimatedVisibility(
                    visible = isSelected,
                    enter = if (isMotionReduced) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(280, easing = FastOutSlowInEasing))
                    },
                    exit = if (isMotionReduced) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                            shrinkVertically(tween(260, easing = FastOutSlowInEasing))
                    },
                ) {
                    MuscleDetailsBody(
                        muscle = single,
                        periodBadge = periodBadge,
                        isDetailsExpanded = isDetailsExpanded,
                        isMotionReduced = isMotionReduced,
                        onToggleExpand = onToggleDetailsExpanded,
                    )
                }
            }
        }
        else -> {
            val leftMuscle = topMuscles[0]
            val rightMuscle = topMuscles[1]
            val selectedIndex = when (selectedMuscleId) {
                leftMuscle.key.rawKey -> 0
                rightMuscle.key.rawKey -> 1
                else -> -1
            }
            var lastSelectedTopMuscle by remember { mutableStateOf<AnatomyMuscleItemUi?>(null) }
            if (selectedIndex == 0) lastSelectedTopMuscle = leftMuscle
            if (selectedIndex == 1) lastSelectedTopMuscle = rightMuscle

            val animSpec = if (isMotionReduced) {
                snap()
            } else {
                tween<Float>(durationMillis = 280, easing = FastOutSlowInEasing)
            }
            val leftProgress by animateFloatAsState(
                targetValue = if (selectedIndex == 0) 1f else 0f,
                animationSpec = animSpec,
                label = "topLeftExpand",
            )
            val rightProgress by animateFloatAsState(
                targetValue = if (selectedIndex == 1) 1f else 0f,
                animationSpec = animSpec,
                label = "topRightExpand",
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val gapDp = 10.dp
                    val offScreenExtraDp = 24.dp
                    val totalW = maxWidth
                    val halfW = ((totalW - gapDp) / 2f).coerceAtLeast(1.dp)

                    val leftWidthDp = lerp(halfW, totalW, leftProgress)
                    val rightWidthDp = lerp(halfW, totalW, rightProgress)
                    val leftAlpha = (1f - rightProgress).coerceIn(0f, 1f)
                    val rightAlpha = (1f - leftProgress).coerceIn(0f, 1f)

                    Layout(
                        content = {
                            TopMuscleCard(
                                muscle = leftMuscle,
                                isSelected = selectedIndex == 0,
                                isCompactSideBySide = leftProgress < 0.35f,
                                isMotionReduced = isMotionReduced,
                                onClick = { onSelectMuscle(leftMuscle.key) },
                                modifier = Modifier
                                    .zIndex(if (selectedIndex == 0 || leftProgress > rightProgress) 1f else 0f)
                                    .graphicsLayer { alpha = leftAlpha }
                                    .onGloballyPositioned { coords ->
                                        if (selectedIndex == 0) {
                                            onSelectedSummaryHeightMeasured(coords.size.height.toFloat())
                                        }
                                    },
                            )
                            TopMuscleCard(
                                muscle = rightMuscle,
                                isSelected = selectedIndex == 1,
                                isCompactSideBySide = rightProgress < 0.35f,
                                isMotionReduced = isMotionReduced,
                                onClick = { onSelectMuscle(rightMuscle.key) },
                                modifier = Modifier
                                    .zIndex(if (selectedIndex == 1 || rightProgress > leftProgress) 1f else 0f)
                                    .graphicsLayer { alpha = rightAlpha }
                                    .onGloballyPositioned { coords ->
                                        if (selectedIndex == 1) {
                                            onSelectedSummaryHeightMeasured(coords.size.height.toFloat())
                                        }
                                    },
                            )
                        },
                    ) { measurables, constraints ->
                        val totalWPx = constraints.maxWidth
                        val gapPx = gapDp.roundToPx()
                        val offScreenPx = offScreenExtraDp.roundToPx()
                        val halfWPx = ((totalWPx - gapPx) / 2).coerceAtLeast(1)

                        val leftWPx = leftWidthDp.roundToPx().coerceIn(1, totalWPx)
                        val rightWPx = rightWidthDp.roundToPx().coerceIn(1, totalWPx)

                        val naturalLeftH = measurables[0].maxIntrinsicHeight(halfWPx)
                        val naturalRightH = measurables[1].maxIntrinsicHeight(halfWPx)
                        val sideBySideH = maxOf(naturalLeftH, naturalRightH)

                        val combinedExpand = (leftProgress + rightProgress).coerceIn(0f, 1f)
                        val minRowH = if (combinedExpand == 0f) sideBySideH else 0

                        val leftPlaceable = measurables[0].measure(
                            Constraints(
                                minWidth = leftWPx,
                                maxWidth = leftWPx,
                                minHeight = minRowH,
                            ),
                        )
                        val rightPlaceable = measurables[1].measure(
                            Constraints(
                                minWidth = rightWPx,
                                maxWidth = rightWPx,
                                minHeight = minRowH,
                            ),
                        )

                        val selectedH = when {
                            selectedIndex == 0 -> leftPlaceable.height
                            selectedIndex == 1 -> rightPlaceable.height
                            leftProgress >= rightProgress -> leftPlaceable.height
                            else -> rightPlaceable.height
                        }
                        val layoutH = (sideBySideH + (selectedH - sideBySideH) * combinedExpand)
                            .roundToInt()
                            .coerceAtLeast(1)

                        val leftX = -((halfWPx + offScreenPx) * rightProgress).roundToInt()
                        val baseRightX = halfWPx + gapPx
                        val rightBaseToExpanded = (baseRightX * (1f - rightProgress)).roundToInt()
                        val rightExitShift = ((halfWPx + offScreenPx) * leftProgress).roundToInt()
                        val rightX = rightBaseToExpanded + rightExitShift

                        layout(width = totalWPx, height = layoutH) {
                            leftPlaceable.placeRelative(x = leftX, y = 0)
                            rightPlaceable.placeRelative(x = rightX, y = 0)
                        }
                    }
                }

                AnimatedVisibility(
                    visible = selectedIndex != -1,
                    enter = if (isMotionReduced) {
                        EnterTransition.None
                    } else {
                        fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                            expandVertically(tween(280, easing = FastOutSlowInEasing))
                    },
                    exit = if (isMotionReduced) {
                        ExitTransition.None
                    } else {
                        fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                            shrinkVertically(tween(260, easing = FastOutSlowInEasing))
                    },
                ) {
                    lastSelectedTopMuscle?.let { muscle ->
                        MuscleDetailsBody(
                            muscle = muscle,
                            periodBadge = periodBadge,
                            isDetailsExpanded = isDetailsExpanded,
                            isMotionReduced = isMotionReduced,
                            onToggleExpand = onToggleDetailsExpanded,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopMuscleCard(
    muscle: AnatomyMuscleItemUi,
    isSelected: Boolean,
    isCompactSideBySide: Boolean,
    isMotionReduced: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val loadColors = loadColorsForLevel(muscle.loadLevel)
    val toneColors = badgeColorsForTone(muscle.stateTone)
    val progress by animateFloatAsState(
        targetValue = (muscle.percent.coerceIn(0, 100).let {
            if (muscle.percent > 0) maxOf(5, it) else 0
        }) / 100f,
        animationSpec = if (isMotionReduced) FormMotion.enterTween(0) else FormMotion.enterTween(240),
        label = "topMuscleBar",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormTokens.sheetCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
        color = if (isSelected) colors.navActivePill else colors.surfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier.padding(if (isCompactSideBySide) 12.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = muscle.nameRu,
                        color = if (isSelected) colors.mintPrimary else colors.textPrimary,
                        fontSize = if (isCompactSideBySide) 13.sp else 15.sp,
                        lineHeight = if (isCompactSideBySide) 16.sp else 19.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = muscle.categoryName,
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(loadColors.badgeBg)
                        .border(1.dp, loadColors.badgeBorder, RoundedCornerShape(9.dp))
                        .padding(
                            horizontal = if (isCompactSideBySide) 7.dp else 9.dp,
                            vertical = 4.dp,
                        ),
                ) {
                    Text(
                        text = "${muscle.percent}%",
                        color = loadColors.textColor,
                        style = TabularMetricStyle.copy(
                            fontSize = if (isCompactSideBySide) 12.sp else 13.sp,
                            fontWeight = FontWeight.Black,
                        ),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surfaceElevated),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(loadColors.barBrush),
                )
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            if (isCompactSideBySide) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = muscle.displayStatus,
                        color = toneColors.textColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (muscle.setsCount > 0) {
                            "${muscle.setsCount} подх. • ${muscle.recoveryTime}"
                        } else {
                            muscle.recoveryTime
                        },
                        color = colors.textSecondary,
                        style = TabularMetricStyle.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = muscle.displayStatus,
                        color = toneColors.textColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = 8.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (muscle.setsCount > 0) {
                            Text(
                                text = "${muscle.setsCount} подх.",
                                color = colors.textSecondary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                            )
                            Text(
                                text = "•",
                                color = colors.textMuted,
                                fontSize = 11.sp,
                            )
                        }
                        Text(
                            text = muscle.recoveryTime,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MuscleDirectoryEntranceButton(
    count: Int,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Карточки мышц",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Все мышцы анатомического атласа ($count)",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                }
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MuscleDetailsBody(
    muscle: AnatomyMuscleItemUi,
    periodBadge: String,
    isDetailsExpanded: Boolean,
    isMotionReduced: Boolean,
    onToggleExpand: () -> Unit,
) {
    val colors = FormTheme.colors
    val toneColors = badgeColorsForTone(muscle.stateTone)
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale("ru", "RU")) }

    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Recovery status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Восстановление:",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                    )
                    Text(
                        text = muscle.recoveryTime,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(toneColors.bgColor)
                        .border(1.dp, toneColors.borderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = muscle.displayStatus,
                        color = toneColors.textColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Trainer Recommendation Box
            Surface(
                shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Рекомендация тренера",
                            color = colors.mintPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = muscle.recommendation,
                            color = colors.textBodyAlt,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                    }
                }
            }

            // Expand/Collapse Detailed Indicators Button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .clickable(onClick = onToggleExpand),
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = if (isDetailsExpanded) {
                                "Скрыть подробные показатели"
                            } else {
                                "Подробные показатели нагрузки"
                            },
                            color = colors.mintPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Icon(
                        imageVector = if (isDetailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            AnimatedVisibility(
                visible = isDetailsExpanded,
                enter = if (isMotionReduced) {
                    EnterTransition.None
                } else {
                    fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        expandVertically(tween(260, easing = FastOutSlowInEasing))
                },
                exit = if (isMotionReduced) {
                    ExitTransition.None
                } else {
                    fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        shrinkVertically(tween(240, easing = FastOutSlowInEasing))
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DetailMetricTile(
                            label = "Посл. тренировка",
                            value = muscle.lastTrainedFormatted,
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        DetailMetricTile(
                            label = "Подходы",
                            value = "${muscle.setsCount} подх. ($periodBadge)",
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DetailMetricTile(
                            label = "Упражнения",
                            value = "${muscle.exerciseCount} упр.",
                            valueColor = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        DetailMetricTile(
                            label = "Тоннаж",
                            value = if (muscle.weeklyTonnageKg > 0) {
                                "${numberFmt.format(muscle.weeklyTonnageKg)} кг"
                            } else {
                                "—"
                            },
                            valueColor = colors.mintPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    FormSection(title = "История нагрузки за период") {
                        if (muscle.history.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                muscle.history.forEach { item ->
                                    Surface(
                                        shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                        color = colors.surfaceElevated,
                                        border = BorderStroke(1.dp, colors.borderSubtle),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = item.exerciseName,
                                                color = colors.textPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp),
                                            )
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = MuscleLoadEngine.formatRussianRelativeDate(item.date),
                                                    color = colors.textSecondary,
                                                    fontSize = 11.sp,
                                                )
                                                Text(
                                                    text = "${item.sets} подх.",
                                                    color = colors.mintPrimary,
                                                    style = TabularMetricStyle.copy(
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                color = colors.surfaceElevated,
                            ) {
                                Text(
                                    text = "За выбранный период нагрузка не зафиксирована.",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Локация: ${muscle.locationRu}",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                            Text(
                                text = "Функция: ${muscle.functionRu}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetricTile(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 10.sp,
            )
            Text(
                text = value,
                color = valueColor,
                style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MuscleDirectorySheetContent(
    state: AnatomyUiState,
    isMotionReduced: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectMuscle: (com.formcore.core.model.MuscleGroup) -> Unit,
    onClose: () -> Unit,
) {
    val colors = FormTheme.colors

    FormCardSheet(
        onDismissRequest = onClose,
        title = "Все карточки мышц",
        subtitle = "Сортировка по убыванию нагрузки (${state.periodShortLabelRu})",
        leadingIcon = Icons.Rounded.Layers,
        size = FormCardSheetSize.LARGE,
        footer = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = FormTokens.sheetBodyPaddingVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Fixed Search Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(FormTokens.controlCornerRadius))
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (state.directorySearchQuery.isEmpty()) {
                        Text(
                            text = "Поиск мышцы (грудь, бицепс, квадрицепс)...",
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = state.directorySearchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = TextStyle(color = colors.textPrimary, fontSize = 12.sp),
                        cursorBrush = SolidColor(colors.mintPrimary),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (state.directorySearchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Очистить поиск",
                        tint = colors.textSecondary,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable { onSearchChange("") },
                    )
                }
            }

            if (state.filteredDirectoryMuscles.isEmpty()) {
                FormInlineEmptyState(
                    title = "Мышцы не найдены",
                    subtitle = "По запросу «${state.directorySearchQuery}» ничего не найдено.",
                    icon = Icons.Rounded.Search,
                    actionLabel = "Очистить поиск",
                    onAction = { onSearchChange("") },
                )
            } else if (state.directorySearchQuery.trim().isNotEmpty()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .miuixOverscroll(),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
                ) {
                    item(key = "search_results_header", contentType = "dir_header") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Результаты поиска (${state.filteredDirectoryMuscles.size})",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Сбросить",
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                modifier = Modifier.clickable { onSearchChange("") },
                            )
                        }
                    }
                    items(
                        items = state.filteredDirectoryMuscles,
                        key = { it.key.rawKey },
                        contentType = { "dir_muscle_card" },
                    ) { muscle ->
                        DirectoryMuscleCard(
                            muscle = muscle,
                            subtitle = muscle.categoryGroup,
                            isSelected = state.selectedMuscle == muscle.key,
                            isMotionReduced = isMotionReduced,
                            onClick = { onSelectMuscle(muscle.key) },
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .miuixOverscroll(),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
                ) {
                    state.groupedDirectoryMuscles.forEach { (category, groupMuscles) ->
                        item(key = "cat_$category", contentType = "dir_category_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = category,
                                    color = colors.mintPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = formatMusclesCountRu(groupMuscles.size),
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            HorizontalDivider(color = colors.borderSubtle)
                        }

                        items(
                            items = groupMuscles,
                            key = { it.key.rawKey },
                            contentType = { "dir_muscle_card" },
                        ) { muscle ->
                            DirectoryMuscleCard(
                                muscle = muscle,
                                subtitle = null,
                                isSelected = state.selectedMuscle == muscle.key,
                                isMotionReduced = isMotionReduced,
                                onClick = { onSelectMuscle(muscle.key) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectoryMuscleCard(
    muscle: AnatomyMuscleItemUi,
    subtitle: String?,
    isSelected: Boolean,
    isMotionReduced: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val loadColors = loadColorsForLevel(muscle.loadLevel)
    val toneColors = badgeColorsForTone(muscle.stateTone)
    val progress by animateFloatAsState(
        targetValue = (muscle.percent.coerceIn(0, 100).let {
            if (muscle.percent > 0) maxOf(5, it) else 0
        }) / 100f,
        animationSpec = if (isMotionReduced) FormMotion.enterTween(0) else FormMotion.enterTween(220),
        label = "dirMuscleBar",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) colors.inspectorCompletedBorder else colors.borderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = muscle.nameRu,
                        color = if (isSelected) colors.mintPrimary else colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(loadColors.badgeBg)
                        .border(1.dp, loadColors.badgeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${muscle.percent}%",
                        color = loadColors.textColor,
                        style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colors.surfaceElevated),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(999.dp))
                        .background(loadColors.barBrush),
                )
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = muscle.displayStatus,
                    color = toneColors.textColor,
                    fontSize = 11.sp,
                )
                Text(
                    text = muscle.recoveryTime,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

private fun formatMusclesCountRu(count: Int): String = when {
    count == 1 -> "1 мышца"
    count in 2..4 -> "$count мышцы"
    else -> "$count мышц"
}
