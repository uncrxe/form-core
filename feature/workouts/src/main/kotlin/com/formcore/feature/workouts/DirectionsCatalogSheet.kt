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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormEmeraldSheetCard
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.DirectionsCatalog
import com.formcore.core.domain.ProgramStatsCalculator
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.WorkoutProgram

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DirectionsCatalogSheet(
    initialDirection: ActiveDirection,
    preferredDays: List<String>,
    onAdoptProgram: (template: WorkoutProgram, syncToSchedule: Boolean, selectedDayIndices: List<Int>?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            }.orEmpty()
        )
    }

    val directionMeta = DirectionsCatalog.DIRECTIONS_CONFIG.getValue(activeDirection)
    val accent = Color(directionMeta.accentHex)
    val programs = remember(activeDirection) {
        DirectionsCatalog.programsForDirection(activeDirection)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.emeraldCanvas,
        contentColor = colors.emeraldTextPrimary,
    ) {
        val currentPreview = previewProgram
        if (currentPreview == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .miuixOverscroll(allowTop = false)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp),
            ) {
                EmeraldModalHeader(
                    title = "Каталог направлений",
                    subtitle = "15 готовых программ для силы, выносливости и мобильности",
                    onClose = onDismiss,
                )

                // Direction switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DirectionsCatalog.DIRECTIONS_CONFIG.values.forEach { meta ->
                        val metaAccent = Color(meta.accentHex)
                        val isSelected = meta.id == activeDirection
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { activeDirection = meta.id },
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) colors.navActivePill else colors.emeraldInset,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) metaAccent else colors.emeraldBorder,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = meta.name,
                                    color = if (isSelected) metaAccent else colors.emeraldTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = meta.badge,
                                    color = colors.emeraldSubCaption,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                FormEmeraldSheetCard {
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
                            color = colors.emeraldTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = directionMeta.description,
                        color = colors.emeraldTextSecondary,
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

                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(programs, key = { it.id }) { program ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    previewProgram = program
                                    selectedDayIndices = ProgramStatsCalculator.pickRecommendedScheduleSlots(
                                        daysCount = program.workouts.size,
                                        preferredDays = preferredDays,
                                    )
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.emeraldInset,
                            border = BorderStroke(1.dp, colors.emeraldBorder),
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
                                        color = colors.emeraldTextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = program.description,
                                        color = colors.emeraldTextSecondary,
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
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .miuixOverscroll(allowTop = false)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                EmeraldModalHeader(
                    title = currentPreview.name,
                    subtitle = "${currentPreview.workouts.size} тренировок в неделю · ${currentPreview.goal}",
                    onClose = onDismiss,
                    leadingAction = {
                        IconButton(onClick = { previewProgram = null }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = colors.emeraldTextPrimary,
                            )
                        }
                    },
                )

                Text(
                    text = currentPreview.description,
                    color = colors.emeraldTextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )

                currentPreview.workouts.forEach { day ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.emeraldInset)
                            .border(1.dp, colors.emeraldBorder, RoundedCornerShape(16.dp))
                            .padding(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = day.dayName,
                                    color = colors.emeraldTextPrimary,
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
                                    color = colors.emeraldTextSecondary,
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
                    EmeraldSectionLabel("Выберите дни недели (рекомендуемо ${currentPreview.workouts.size})")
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
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
