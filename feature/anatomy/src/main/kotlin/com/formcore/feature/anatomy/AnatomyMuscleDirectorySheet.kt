package com.formcore.feature.anatomy

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION
import com.formcore.core.designsystem.FormFloatingCard
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
import com.formcore.core.domain.MuscleLoadEngine

@Composable
internal fun MuscleDirectorySheetContent(
    state: AnatomyUiState,
    isMotionReduced: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectMuscle: (com.formcore.core.model.MuscleGroup) -> Unit,
    onClose: () -> Unit,
) {
    val colors = FormTheme.colors

    FormFloatingCard(
        onDismissRequest = onClose,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = "Все карточки мышц",
                subtitle = "Сортировка по убыванию нагрузки (${state.periodShortLabelRu})",
                leadingIcon = Icons.Rounded.Layers,
                onDismiss = onClose,
            )
        },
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
internal fun DirectoryMuscleCard(
    muscle: AnatomyMuscleItemUi,
    subtitle: String?,
    isSelected: Boolean,
    isMotionReduced: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion(isMotionReduced)
    val loadColors = colors.anatomy.loadColorsFor(muscle.loadLevel)
    val toneColors = colors.anatomy.loadBadgeColorsFor(muscle.percent)
    val colorAnimSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandardColor)
    val animatedCardBg by animateColorAsState(
        targetValue = if (isSelected) colors.inspectorCompletedBg else colors.surfaceElevated,
        animationSpec = colorAnimSpec,
        label = "dirCardBg",
    )
    val animatedCardBorder by animateColorAsState(
        targetValue = if (isSelected) colors.inspectorCompletedBorder else colors.borderSubtle,
        animationSpec = colorAnimSpec,
        label = "dirCardBorder",
    )
    val animatedTitleColor by animateColorAsState(
        targetValue = if (isSelected) colors.mintPrimary else colors.textPrimary,
        animationSpec = colorAnimSpec,
        label = "dirCardTitle",
    )
    val animatedBadgeBg by animateColorAsState(
        targetValue = loadColors.badgeBg,
        animationSpec = colorAnimSpec,
        label = "dirBadgeBg",
    )
    val animatedBadgeBorder by animateColorAsState(
        targetValue = loadColors.badgeBorder,
        animationSpec = colorAnimSpec,
        label = "dirBadgeBorder",
    )
    val animatedBadgeText by animateColorAsState(
        targetValue = loadColors.textColor,
        animationSpec = colorAnimSpec,
        label = "dirBadgeText",
    )
    val animatedToneText by animateColorAsState(
        targetValue = toneColors.textColor,
        animationSpec = colorAnimSpec,
        label = "dirToneText",
    )
    val progress by animateFloatAsState(
        targetValue = (muscle.percent.coerceIn(0, 100).let {
            if (muscle.percent > 0) maxOf(5, it) else 0
        }) / 100f,
        animationSpec = FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringStandard),
        label = "dirMuscleBar",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = animatedCardBg,
        border = BorderStroke(
            width = 1.dp,
            color = animatedCardBorder,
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
                        color = animatedTitleColor,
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
                        .background(animatedBadgeBg)
                        .border(1.dp, animatedBadgeBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = MuscleLoadEngine.formatLoadPercent(muscle.rawPercent),
                        color = animatedBadgeText,
                        style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                        maxLines = 1,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(colors.surfaceElevated),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = progress
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .clip(RoundedCornerShape(999.dp))
                            .background(loadColors.barBrush),
                    )
                }
                if (muscle.rawPercent > 100.0) {
                    Text(
                        text = ">100%",
                        color = animatedBadgeText,
                        style = TabularMetricStyle.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(animatedBadgeBg)
                            .border(1.dp, animatedBadgeBorder, RoundedCornerShape(5.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
            }

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = muscle.displayStatus,
                    color = animatedToneText,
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
