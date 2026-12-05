package com.formcore.feature.anatomy

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.domain.MuscleLoadLevel
import com.formcore.core.domain.MuscleStateTone
import com.formcore.core.model.MusclePeriod
import java.text.NumberFormat
import java.util.Locale

private data class LoadColorUiSpec(
    val textColor: Color,
    val barBrush: Brush,
    val badgeBorder: Color,
    val badgeBg: Color,
)

private fun loadColorsForLevel(level: MuscleLoadLevel): LoadColorUiSpec = when (level) {
    MuscleLoadLevel.REST -> LoadColorUiSpec(
        textColor = Color(0xFF9CA3AF),
        barBrush = SolidColor(Color(0xFF2A3437)),
        badgeBorder = Color(0xFF263336),
        badgeBg = Color(0xFF121B1D),
    )
    MuscleLoadLevel.LIGHT -> LoadColorUiSpec(
        textColor = Color(0xFFA7C2AF),
        barBrush = SolidColor(Color(0xFF739680)),
        badgeBorder = Color(0xFF2A4234),
        badgeBg = Color(0xFF14231A),
    )
    MuscleLoadLevel.MODERATE -> LoadColorUiSpec(
        textColor = Color(0xFF58C995),
        barBrush = SolidColor(Color(0xFF58C995)),
        badgeBorder = Color(0xFF25573E),
        badgeBg = Color(0xFF122A20),
    )
    MuscleLoadLevel.OPTIMAL -> LoadColorUiSpec(
        textColor = Color(0xFF4ADE80),
        barBrush = SolidColor(Color(0xFF34D399)),
        badgeBorder = Color(0xFF1C5C3D),
        badgeBg = Color(0xFF103422),
    )
    MuscleLoadLevel.HIGH -> LoadColorUiSpec(
        textColor = Color(0xFF58C995),
        barBrush = SolidColor(Color(0xFF58C995)),
        badgeBorder = Color(0xFF1E5638),
        badgeBg = Color(0xFF0E281B),
    )
    MuscleLoadLevel.MAXIMUM, MuscleLoadLevel.OVERLOAD -> LoadColorUiSpec(
        textColor = Color(0xFF00FFA3),
        barBrush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF58C995), Color(0xFF2CE89B), Color(0xFF00FFA3)),
        ),
        badgeBorder = Color(0x6600FFA3),
        badgeBg = Color(0xFF0A2E1D),
    )
}

private data class ToneBadgeColors(
    val textColor: Color,
    val bgColor: Color,
    val borderColor: Color,
)

private fun badgeColorsForTone(tone: MuscleStateTone): ToneBadgeColors = when (tone) {
    MuscleStateTone.NEUTRAL -> ToneBadgeColors(
        textColor = Color(0xFF9CA3AF),
        bgColor = Color(0xFF141C1E),
        borderColor = Color(0xFF252D2F),
    )
    MuscleStateTone.MINT -> ToneBadgeColors(
        textColor = Color(0xFF58C995),
        bgColor = Color(0xFF142E23),
        borderColor = Color(0xFF244F38),
    )
    MuscleStateTone.POSITIVE -> ToneBadgeColors(
        textColor = Color(0xFF34D399),
        bgColor = Color(0xFF103020),
        borderColor = Color(0xFF1C5438),
    )
    MuscleStateTone.AMBER -> ToneBadgeColors(
        textColor = Color(0xFFF59E0B),
        bgColor = Color(0xFF241A0E),
        borderColor = Color(0xFF4A3315),
    )
    MuscleStateTone.ORANGE -> ToneBadgeColors(
        textColor = Color(0xFFF97316),
        bgColor = Color(0xFF28170D),
        borderColor = Color(0xFF4D2813),
    )
    MuscleStateTone.DANGER -> ToneBadgeColors(
        textColor = Color(0xFFEF4444),
        bgColor = Color(0xFF2A1215),
        borderColor = Color(0xFF521B20),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnatomyScreen(
    modifier: Modifier = Modifier,
    viewModel: AnatomyViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors
    var cachedMapping by remember { mutableStateOf<AtlasMappingData?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding()
            .miuixOverscroll(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 1. Header + Action Buttons
        item(key = "anatomy_header") {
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
        item(key = "anatomy_atlas") {
            FormSurfaceCard(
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

        // 3. Top Two Loaded Muscle Cards
        items(
            items = state.topTwoMuscles,
            key = { "top_muscle_${it.key.rawKey}" },
        ) { muscle ->
            TopMuscleCard(
                muscle = muscle,
                isSelected = state.selectedMuscle == muscle.key,
                isMotionReduced = state.isMotionReduced,
                onClick = { viewModel.onSelectMuscle(muscle.key, cachedMapping) },
            )
        }

        // 4. Muscle Cards Entrance Button (single card at the bottom of the Anatomy section)
        item(key = "muscle_cards_entrance") {
            MuscleDirectoryEntranceButton(
                count = state.musclesList.size,
                onClick = viewModel::onOpenDirectory,
            )
        }
    }

    // Selected Muscle Interactive Bottom Sheet
    val selectedMuscle = state.selectedMuscleData
    if (selectedMuscle != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::onClearSelection,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
            SelectedMuscleDetailSheetContent(
                muscle = selectedMuscle,
                periodBadge = state.periodCompactBadgeRu,
                isDetailsExpanded = state.isDetailsExpanded,
                isMotionReduced = state.isMotionReduced,
                onToggleExpand = viewModel::onToggleDetailsExpanded,
                onClose = viewModel::onClearSelection,
            )
        }
    }

    // All Muscles Directory Bottom Sheet
    if (state.isDirectoryOpen) {
        ModalBottomSheet(
            onDismissRequest = viewModel::onCloseDirectory,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.emeraldCanvas,
            contentColor = colors.emeraldTextPrimary,
        ) {
            MuscleDirectorySheetContent(
                state = state,
                isMotionReduced = state.isMotionReduced,
                onSearchChange = viewModel::onUpdateDirectorySearch,
                onSelectMuscle = { key -> viewModel.onSelectMuscleFromDirectory(key, cachedMapping) },
                onClose = viewModel::onCloseDirectory,
            )
        }
    }

    // Heatmap Reset Confirmation Dialog
    if (state.showResetDialog) {
        AlertDialog(
            onDismissRequest = viewModel::onDismissResetDialog,
            containerColor = colors.surfaceCard,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            shape = RoundedCornerShape(24.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.danger.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = colors.danger,
                    )
                }
            },
            title = {
                Text(
                    text = "Сбросить тепловую карту?",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Это действие обнулит накопленный процент нагрузки на все группы мышц и вернёт анатомический атлас в исходное нейтральное состояние.",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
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
            },
            confirmButton = {
                Button(
                    onClick = viewModel::onConfirmResetHeatmap,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Да, сбросить", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::onDismissResetDialog) {
                    Text("Отмена", color = colors.textSecondary, fontWeight = FontWeight.SemiBold)
                }
            },
        )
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
private fun TopMuscleCard(
    muscle: AnatomyMuscleItemUi,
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
        animationSpec = if (isMotionReduced) FormMotion.enterTween(0) else FormMotion.enterTween(240),
        label = "topMuscleBar",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        color = if (isSelected) colors.navActivePill else colors.surfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = muscle.nameRu,
                        color = if (isSelected) colors.mintPrimary else colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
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
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${muscle.percent}%",
                        color = loadColors.textColor,
                        style = TabularMetricStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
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
private fun SelectedMuscleDetailSheetContent(
    muscle: AnatomyMuscleItemUi,
    periodBadge: String,
    isDetailsExpanded: Boolean,
    isMotionReduced: Boolean,
    onToggleExpand: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = FormTheme.colors
    val loadColors = loadColorsForLevel(muscle.loadLevel)
    val toneColors = badgeColorsForTone(muscle.stateTone)
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale("ru", "RU")) }
    val barProgress by animateFloatAsState(
        targetValue = (muscle.percent.coerceIn(0, 100).let {
            if (muscle.percent > 0) maxOf(5, it) else 0
        }) / 100f,
        animationSpec = if (isMotionReduced) FormMotion.enterTween(0) else FormMotion.enterTween(260),
        label = "detailBar",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .miuixOverscroll(allowTop = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 4.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header Badges + Percent + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = muscle.categoryName.uppercase(),
                        color = colors.mintPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(toneColors.bgColor)
                        .border(1.dp, toneColors.borderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = muscle.displayStatus,
                        color = toneColors.textColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(loadColors.badgeBg)
                        .border(1.dp, loadColors.badgeBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "${muscle.percent}%",
                        color = loadColors.textColor,
                        style = TabularMetricStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Black),
                    )
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть карточку мышцы",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        HorizontalDivider(color = colors.borderSubtle)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = muscle.nameRu,
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Восстановление: ",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
                Text(
                    text = muscle.recoveryTime,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(text = "•", color = colors.textSecondary, fontSize = 12.sp)
                Text(
                    text = muscle.displayStatus,
                    color = toneColors.textColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Load Progress Bar (keeps green muscle load brush)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(colors.surfaceElevated),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(barProgress)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(loadColors.barBrush),
            )
        }

        // Trainer Recommendation Box
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.borderElevated),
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
                        text = "РЕКОМЕНДАЦИЯ ТРЕНЕРА",
                        color = colors.mintPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.7.sp,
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
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleExpand),
            shape = RoundedCornerShape(12.dp),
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

        AnimatedVisibility(visible = isDetailsExpanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 2x2 Metrics Grid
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

                // Period History
                Text(
                    text = "ИСТОРИЯ НАГРУЗКИ ЗА ПЕРИОД",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.6.sp,
                )

                if (muscle.history.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        muscle.history.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceCard,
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
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceCard,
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

                // Location & Function reference card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceCard,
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
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceCard,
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 380.dp, max = 640.dp)
            .miuixOverscroll(allowTop = false)
            .padding(bottom = 16.dp),
    ) {
        // Directory Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.emeraldCanvas)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderElevated, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Все карточки мышц",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Сортировка по убыванию нагрузки (${state.periodShortLabelRu})",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть панель",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // Search Input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.canvasBg)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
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
        }

        HorizontalDivider(color = colors.borderSubtle)

        if (state.filteredDirectoryMuscles.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp, horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                    )
                }
                Text(
                    text = "Мышцы не найдены",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "По запросу «${state.directorySearchQuery}» ничего не найдено.",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
                Surface(
                    modifier = Modifier.clickable { onSearchChange("") },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.navActivePill,
                    border = BorderStroke(1.dp, colors.mintGlowBorder),
                ) {
                    Text(
                        text = "Очистить поиск",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        } else if (state.directorySearchQuery.trim().isNotEmpty()) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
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
                items(state.filteredDirectoryMuscles, key = { it.key.rawKey }) { muscle ->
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.groupedDirectoryMuscles.forEach { (category, groupMuscles) ->
                    item(key = "cat_$category") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = category.uppercase(),
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.7.sp,
                            )
                            Text(
                                text = formatMusclesCountRu(groupMuscles.size),
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        HorizontalDivider(color = colors.borderSubtle)
                    }

                    items(groupMuscles, key = { it.key.rawKey }) { muscle ->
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
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) colors.navActivePill else colors.surfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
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
