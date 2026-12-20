package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.DirectionsCatalog
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.WorkoutProgram

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DirectionsCatalogSheet(
    initialDirection: ActiveDirection,
    preferredDays: List<String>,
    onAdoptProgram: (template: WorkoutProgram, syncToSchedule: Boolean, selectedDayIndices: List<Int>?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors

    var activeDirection by remember(initialDirection) { mutableStateOf(initialDirection) }
    var previewProgram by remember { mutableStateOf<WorkoutProgram?>(null) }
    var syncToSchedule by remember { mutableStateOf(true) }
    var selectedDayIndices by remember(previewProgram?.id) {
        mutableStateOf(
            previewProgram?.let {
                ProgramStatsCalculator.pickRecommendedScheduleSlots(
                    daysCount = it.workouts.size,
                    preferredDays = preferredDays,
                )
            }.orEmpty(),
        )
    }

    val directionMeta = DirectionsCatalog.DIRECTIONS_CONFIG.getValue(activeDirection)
    val accent = Color(directionMeta.accentHex)
    val programs = remember(activeDirection) {
        DirectionsCatalog.programsForDirection(activeDirection)
    }

    val currentPreview = previewProgram

    FormCardSheet(
        onDismissRequest = onDismiss,
        size = FormCardSheetSize.LARGE,
        header = {
            if (currentPreview == null) {
                FormSheetHeader(
                    title = "Каталог направлений",
                    subtitle = "15 готовых программ для силы, выносливости и мобильности",
                    leadingIcon = Icons.Rounded.Explore,
                    onDismiss = onDismiss,
                )
            } else {
                FormSheetHeader(
                    title = currentPreview.name,
                    subtitle = "${currentPreview.workouts.size} тренировок в неделю · ${currentPreview.goal}",
                    leadingAction = {
                        IconButton(onClick = { previewProgram = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = colors.textPrimary,
                            )
                        }
                    },
                    onDismiss = onDismiss,
                )
            }
        },
        footer = if (currentPreview != null) {
            {
                FormPrimaryMintButton(
                    onClick = {
                        onAdoptProgram(
                            currentPreview,
                            syncToSchedule,
                            if (syncToSchedule) selectedDayIndices.ifEmpty { null } else null,
                        )
                    },
                ) {
                    Text(
                        text = "Активировать программу",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        } else {
            null
        },
    ) {
        if (currentPreview == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = FormTokens.sheetContentPaddingHorizontal,
                        end = FormTokens.sheetContentPaddingHorizontal,
                        top = FormTokens.sheetBodyPaddingVertical,
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Direction switcher (remains pinned below header)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .testTag("directions_switcher"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DirectionsCatalog.DIRECTIONS_CONFIG.values.forEach { meta ->
                        val metaAccent = Color(meta.accentHex)
                        val isSelected = meta.id == activeDirection
                        Surface(
                            onClick = { activeDirection = meta.id },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("direction_tab_${meta.id.name}")
                                .semantics { selected = isSelected },
                            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                            color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) metaAccent else colors.borderSubtle,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = meta.name,
                                    color = if (isSelected) metaAccent else colors.textPrimary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                )
                                Text(
                                    text = meta.badge,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }
                }

                key(activeDirection) {
                    val listState = remember(activeDirection) { LazyListState() }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .testTag("directions_lazy_list")
                            .miuixOverscroll(),
                        contentPadding = PaddingValues(bottom = FormTokens.sheetBodyPaddingVertical),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                    item(
                        key = "direction_summary_${activeDirection.name}",
                        contentType = "direction_summary",
                    ) {
                        Surface(
                            modifier = Modifier.testTag("direction_summary_card"),
                            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Explore,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = directionMeta.subtitle,
                                        color = colors.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = directionMeta.description,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    directionMeta.tags.forEach { tag ->
                                        StatusBadgePill(label = tag, accentColor = accent)
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = programs,
                        key = { it.id },
                        contentType = { "direction_program" },
                    ) { program ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("direction_program_${program.id}")
                                .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                                .clickable {
                                    previewProgram = program
                                    selectedDayIndices = ProgramStatsCalculator.pickRecommendedScheduleSlots(
                                        daysCount = program.workouts.size,
                                        preferredDays = preferredDays,
                                    )
                                },
                            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = program.name,
                                        color = colors.textPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = program.description,
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${program.workouts.size} дн/нед · ${program.goal}",
                                        color = accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Открыть",
                                    tint = accent,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .miuixOverscroll()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = FormTokens.sheetContentPaddingHorizontal,
                        vertical = FormTokens.sheetBodyPaddingVertical,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = currentPreview.description,
                    color = colors.textSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )

                currentPreview.workouts.forEach { day ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = day.dayName,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "~${day.estimatedDuration} мин",
                                    color = accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            day.exercises.forEach { ex ->
                                Text(
                                    text = "• ${ex.name} — ${ex.sets}×${ex.reps} (отдых ${ex.restSeconds}с)",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                        }
                    }
                }

                EmeraldSwitchRow(
                    title = "Добавить в недельное расписание",
                    subtitle = "Автоматически распределит дни программы по календарю",
                    checked = syncToSchedule,
                    onCheckedChange = { syncToSchedule = it },
                )

                if (syncToSchedule) {
                    FormSection(title = "Выберите дни недели (рекомендуемо ${currentPreview.workouts.size})") {
                        WeekdayIndicesSelector(
                            selectedIndices = selectedDayIndices,
                            onToggleDayIndex = { dayIdx ->
                                selectedDayIndices = if (dayIdx in selectedDayIndices) {
                                    selectedDayIndices - dayIdx
                                } else {
                                    (selectedDayIndices + dayIdx).sorted()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
