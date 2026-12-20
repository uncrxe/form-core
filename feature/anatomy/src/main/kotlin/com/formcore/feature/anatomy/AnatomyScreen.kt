package com.formcore.feature.anatomy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.formScreenInsets
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
import com.formcore.core.model.MusclePeriod
import kotlin.math.abs

@Composable
fun AnatomyScreen(
    modifier: Modifier = Modifier,
    isPageVisible: Boolean = true,
    viewModel: AnatomyViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion(state.isMotionReduced)
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var cachedMapping by remember { mutableStateOf<AtlasMappingData?>(null) }

    DisposableEffect(lifecycleOwner, viewModel) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setScreenActive(true)
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.setScreenActive(true)
                    viewModel.refreshRecoveryNow()
                }
                Lifecycle.Event.ON_STOP -> viewModel.setScreenActive(false)
                else -> Unit
            }
        }
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.setScreenActive(true)
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            viewModel.setScreenActive(false)
        }
    }

    LaunchedEffect(isPageVisible, viewModel) {
        if (isPageVisible) {
            viewModel.refreshRecoveryNow()
        }
    }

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
            if (effectiveReduced) {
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
                if (effectiveReduced) {
                    listState.scrollBy(scrollDelta)
                } else {
                    listState.animateScrollBy(
                        value = scrollDelta,
                        animationSpec = tween(durationMillis = 280, easing = FormMotion.EaseInOut),
                    )
                }
            }
        }
    }

    val headerSection: @Composable () -> Unit = {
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
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = viewModel::onOpenResetDialog),
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                isMotionReduced = effectiveReduced,
                onSelectPeriod = viewModel::onSelectPeriod,
            )
        }
    }

    val atlasCard: @Composable (Modifier) -> Unit = { cardModifier ->
        FormSurfaceCard(
            modifier = cardModifier,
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
                    text = "Атлас восстановления (${state.periodShortLabelRu})",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            AnatomyMapCanvas(
                viewMode = AnatomyAtlasViewMode.DUAL,
                effectiveTintArgbByRawKey = state.effectiveTintArgbByRawKey,
                selectedMuscleData = state.selectedMuscleData,
                activeAnchor = state.activeAnchor,
                isMotionReduced = state.isMotionReduced,
                isPageVisible = isPageVisible,
                onAssetsReady = { cachedMapping = it },
                onRegionTapped = { region, mapping, x, y ->
                    viewModel.onAtlasRegionTapped(region, mapping, x, y)
                },
            )
        }
    }

    val selectedNonTopSection: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = selectedNonTopMuscle != null,
            enter = if (effectiveReduced) {
                EnterTransition.None
            } else {
                fadeIn(tween(260, easing = FormMotion.EaseInOut)) +
                    expandVertically(tween(280, easing = FormMotion.EaseInOut))
            },
            exit = if (effectiveReduced) {
                ExitTransition.None
            } else {
                fadeOut(tween(220, easing = FormMotion.EaseInOut)) +
                    shrinkVertically(tween(260, easing = FormMotion.EaseInOut))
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
                                val next = coords.size.height.toFloat()
                                if (abs(next - selectedSummaryHeightPx) > 0.5f) {
                                    selectedSummaryHeightPx = next
                                }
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

    val topMusclesSection: @Composable () -> Unit = {
        TopMusclesSection(
            topMuscles = topMuscles,
            selectedMuscleId = state.selectedMuscleId,
            periodBadge = state.periodCompactBadgeRu,
            isDetailsExpanded = state.isDetailsExpanded,
            isMotionReduced = state.isMotionReduced,
            onSelectMuscle = { key -> viewModel.onSelectMuscle(key, cachedMapping) },
            onToggleDetailsExpanded = viewModel::onToggleDetailsExpanded,
            onSelectedSummaryHeightMeasured = { heightPx ->
                if (isSelectedInTop && abs(heightPx - selectedSummaryHeightPx) > 0.5f) {
                    selectedSummaryHeightPx = heightPx
                }
            },
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWideTwoColumn = maxWidth >= 600.dp

        if (isWideTwoColumn) {
            Row(
                modifier = Modifier
                    .formScreenInsets()
                    .widthIn(max = 1120.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    atlasCard(Modifier.fillMaxWidth())
                }

                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight()
                        .miuixOverscroll()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    headerSection()
                    selectedNonTopSection()
                    topMusclesSection()
                    MuscleDirectoryEntranceButton(
                        count = state.musclesList.size,
                        onClick = viewModel::onOpenDirectory,
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .formScreenInsets()
                    .widthIn(max = FormTokens.contentMaxWidth)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .miuixOverscroll()
                    .onGloballyPositioned { coords ->
                        val next = coords.positionInRoot().y + coords.size.height
                        if (abs(next - lazyViewportBottomInRoot) > 0.5f) {
                            lazyViewportBottomInRoot = next
                        }
                    },
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomContentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "anatomy_header", contentType = "anatomy_header") {
                    headerSection()
                }
                item(key = "anatomy_atlas", contentType = "anatomy_atlas") {
                    atlasCard(
                        Modifier.onGloballyPositioned { coords ->
                            val next = coords.positionInRoot().y + coords.size.height
                            if (abs(next - atlasBottomInRoot) > 0.5f) {
                                atlasBottomInRoot = next
                            }
                        },
                    )
                }
                item(key = "selected_non_top_muscle", contentType = "anatomy_selected_muscle") {
                    selectedNonTopSection()
                }
                item(key = "top_muscles_block", contentType = "anatomy_top_muscles") {
                    topMusclesSection()
                }
                item(key = "muscle_cards_entrance", contentType = "anatomy_directory_button") {
                    MuscleDirectoryEntranceButton(
                        count = state.musclesList.size,
                        onClick = viewModel::onOpenDirectory,
                    )
                }
            }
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
    isMotionReduced: Boolean,
    onSelectPeriod: (MusclePeriod) -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion(isMotionReduced)
    val colorAnimSpec = FormMotion.easeInOutTween<Color>(
        reducedMotion = effectiveReduced,
        durationMs = 260,
    )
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
                .height(IntrinsicSize.Max)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            periods.forEach { (period, label) ->
                val isSelected = selectedPeriod == period
                val pillBg by animateColorAsState(
                    targetValue = if (isSelected) colors.navActivePill else Color.Transparent,
                    animationSpec = colorAnimSpec,
                    label = "periodPillBg_$period",
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (isSelected) colors.mintGlowBorder else Color.Transparent,
                    animationSpec = colorAnimSpec,
                    label = "periodPillBorder_$period",
                )
                val pillText by animateColorAsState(
                    targetValue = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    animationSpec = colorAnimSpec,
                    label = "periodPillText_$period",
                )
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectPeriod(period) },
                    shape = RoundedCornerShape(10.dp),
                    color = pillBg,
                    border = BorderStroke(1.dp, pillBorder),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = pillText,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

@Preview(name = "PeriodSelector 360dp Font 2.0", widthDp = 360, heightDp = 96, fontScale = 2.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Preview(name = "PeriodSelector 411dp Font 1.0", widthDp = 411, heightDp = 72, fontScale = 1.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Preview(name = "PeriodSelector Tablet 600dp", widthDp = 600, heightDp = 72, fontScale = 1.0f, backgroundColor = 0xFF0A0D10, showBackground = true)
@Composable
private fun PeriodSegmentedSelectorPreview() {
    FormTheme(darkTheme = true) {
        Box(modifier = Modifier.padding(12.dp)) {
            PeriodSegmentedSelector(
                selectedPeriod = MusclePeriod.DAYS_7,
                isMotionReduced = false,
                onSelectPeriod = {},
            )
        }
    }
}


internal fun formatMusclesCountRu(count: Int): String = when {
    count == 1 -> "1 мышца"
    count in 2..4 -> "$count мышцы"
    else -> "$count мышц"
}
