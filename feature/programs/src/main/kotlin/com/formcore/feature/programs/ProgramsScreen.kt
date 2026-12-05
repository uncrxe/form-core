package com.formcore.feature.programs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormElevatedActionButton
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.DayProgressionPlan
import com.formcore.core.domain.ExerciseProgressionRecommendation
import com.formcore.core.domain.MesocycleWeekPrescription
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProgramAdherenceReport
import com.formcore.core.domain.ProgressionActionType
import com.formcore.core.domain.ScheduledSlotStatus
import com.formcore.core.model.MesocyclePhase
import com.formcore.core.model.PeriodizationType
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramType
import com.formcore.core.model.ProgressionStrategy
import kotlin.math.roundToInt

private val WEEKDAYS_RU = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")

@Composable
fun ProgramsScreen(
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onStartWorkoutDay: (programId: String, dayId: String, dateIso: String?) -> Unit = { _, _, _ -> },
    viewModel: ProgramsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .miuixOverscroll(),
        ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Движок программ",
                            color = colors.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-0.3).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Планы, периодизация, прогрессия и пропуски",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderToolButton(
                        label = "Генератор",
                        icon = Icons.Rounded.Bolt,
                        accent = colors.mintSoft,
                        onClick = viewModel::openAdaptiveGenerator,
                    )
                    HeaderToolButton(
                        label = "Создать",
                        icon = Icons.Rounded.Add,
                        accent = colors.mintPrimary,
                        onClick = { viewModel.openNewProgramBuilder() },
                    )
                }
            }

            AnimatedVisibility(visible = !state.noticeBanner.isNullOrBlank()) {
                state.noticeBanner?.let { banner ->
                    BannerMessageRow(
                        text = banner,
                        isError = false,
                        onDismiss = viewModel::dismissNotice,
                    )
                }
            }

            AnimatedVisibility(visible = !state.errorMessage.isNullOrBlank()) {
                state.errorMessage?.let { err ->
                    BannerMessageRow(
                        text = err,
                        isError = true,
                        onDismiss = viewModel::dismissNotice,
                    )
                }
            }
        }

        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = colors.mintPrimary)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "workspace_summary") {
                    WorkspaceSummaryCard(summary = state.summary)
                }

                item(key = "filters") {
                    FiltersSection(
                        statusFilter = state.statusFilter,
                        typeFilter = state.typeFilter,
                        statusCounts = state.statusCounts,
                        onSelectStatus = viewModel::selectStatusFilter,
                        onSelectType = viewModel::selectTypeFilter,
                    )
                }

                if (state.filteredPrograms.isEmpty()) {
                    item(key = "empty_programs") {
                        EmptyProgramsStateCard(
                            hasAnyPrograms = state.programs.isNotEmpty(),
                            onCreate = { viewModel.openNewProgramBuilder() },
                            onGenerate = viewModel::openAdaptiveGenerator,
                        )
                    }
                } else {
                    item(key = "programs_strip") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(state.filteredPrograms, key = { it.program.id }) { item ->
                                ProgramSelectorCard(
                                    analysis = item,
                                    isSelected = item.program.id == state.selectedProgram?.program?.id,
                                    onSelect = { viewModel.selectProgram(item.program.id) },
                                )
                            }
                        }
                    }

                    state.selectedProgram?.let { selected ->
                        item(key = "selected_header_${selected.program.id}") {
                            SelectedProgramHeaderCard(
                                analysis = selected,
                                onEdit = { viewModel.openEditProgramBuilder(selected) },
                                onDuplicate = { viewModel.duplicateProgram(selected.program.id) },
                                onDelete = {
                                    viewModel.requestDeleteProgram(selected.program.id, selected.program.name)
                                },
                                onSetStatus = { status -> viewModel.setProgramStatus(selected.program.id, status) },
                            )
                        }

                        item(key = "detail_tabs") {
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
                                    ProgramsDetailTab.entries.forEach { tab ->
                                        val selected = state.selectedDetailTab == tab
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.selectDetailTab(tab) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) colors.navActivePill else Color.Transparent,
                                            border = if (selected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = tab.labelRu,
                                                    color = if (selected) colors.mintPrimary else colors.textSecondary,
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        when (state.selectedDetailTab) {
                            ProgramsDetailTab.OVERVIEW -> {
                                item(key = "schedule_slots_${selected.program.id}") {
                                    ProgramWeekdayMappingCard(
                                        analysis = selected,
                                        onToggleWeekday = { dow ->
                                            val cur = selected.plan.scheduledWeekdays
                                            val updated = if (dow in cur) {
                                                cur.filterNot { it == dow }
                                            } else {
                                                (cur + dow).distinct().sorted()
                                            }
                                            viewModel.updateProgramEngineConfig(
                                                analysis = selected,
                                                scheduledWeekdays = updated,
                                                syncToSchedule = true,
                                            )
                                        },
                                    )
                                }

                                items(
                                    items = selected.program.workouts,
                                    key = { "day_${selected.program.id}_${it.id}" },
                                ) { day ->
                                    ProgramWorkoutDayCard(
                                        day = day,
                                        profileBodyWeightKg = state.profile?.weightKg,
                                        onStartDay = {
                                            onStartWorkoutDay(selected.program.id, day.id, null)
                                        },
                                    )
                                }
                            }

                            ProgramsDetailTab.PERIODIZATION -> {
                                item(key = "periodization_config_${selected.program.id}") {
                                    PeriodizationConfiguratorCard(
                                        analysis = selected,
                                        isApplying = state.isApplyingProgression,
                                        onUpdatePeriodization = { nextPer ->
                                            viewModel.updateProgramEngineConfig(
                                                analysis = selected,
                                                periodization = nextPer,
                                            )
                                        },
                                        onUpdateType = { nextType ->
                                            viewModel.updateProgramEngineConfig(
                                                analysis = selected,
                                                programType = nextType,
                                                adaptRepRangesToType = true,
                                            )
                                        },
                                        onApplyWeek = { week ->
                                            viewModel.applyMesocycleWeekAndProgression(
                                                analysis = selected,
                                                targetWeek = week,
                                                applyWeightProgression = false,
                                            )
                                        },
                                    )
                                }

                                item(key = "mesocycle_timeline_${selected.program.id}") {
                                    MesocycleTimelineCard(
                                        weeks = selected.mesocycleWeeks,
                                        currentWeek = selected.plan.periodization.currentWeek,
                                        onSelectWeek = { week ->
                                            viewModel.updateProgramEngineConfig(
                                                analysis = selected,
                                                periodization = selected.plan.periodization.copy(currentWeek = week),
                                            )
                                        },
                                    )
                                }
                            }

                            ProgramsDetailTab.PROGRESSION -> {
                                item(key = "progression_config_${selected.program.id}") {
                                    ProgressionConfiguratorCard(
                                        analysis = selected,
                                        isApplying = state.isApplyingProgression,
                                        onUpdateProgression = { nextProg ->
                                            viewModel.updateProgramEngineConfig(
                                                analysis = selected,
                                                progression = nextProg,
                                            )
                                        },
                                        onApplyProgression = {
                                            viewModel.applyMesocycleWeekAndProgression(
                                                analysis = selected,
                                                targetWeek = selected.plan.periodization.currentWeek,
                                                applyWeightProgression = true,
                                            )
                                        },
                                    )
                                }

                                items(
                                    items = selected.progressionDays,
                                    key = { "prog_day_${selected.program.id}_${it.dayId}" },
                                ) { dayPlan ->
                                    DayProgressionCard(
                                        dayPlan = dayPlan,
                                        profileBodyWeightKg = state.profile?.weightKg,
                                    )
                                }
                            }

                            ProgramsDetailTab.ADHERENCE -> {
                                item(key = "adherence_report_${selected.program.id}") {
                                    AdherenceSummaryCard(
                                        report = selected.adherence,
                                        onCatchUpMissed = { slot ->
                                            val fallbackDayId = selected.program.workouts.firstOrNull()?.id
                                            val dayId = slot.plannedDay?.id ?: fallbackDayId
                                            if (dayId != null) {
                                                onStartWorkoutDay(selected.program.id, dayId, slot.dateIso)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }

    // Builder Sheet
    state.builderDraft?.let { draft ->
        ProgramBuilderSheet(
            draft = draft,
            allExercises = state.allCatalogExercises,
            onUpdateMeta = viewModel::updateBuilderMeta,
            onToggleWeekday = viewModel::toggleBuilderWeekday,
            onSelectDay = viewModel::selectBuilderDay,
            onAddDay = viewModel::addBuilderDay,
            onRemoveDay = viewModel::removeBuilderDay,
            onRenameDay = viewModel::renameBuilderDay,
            onAddExerciseToDay = viewModel::addExerciseToBuilderDay,
            onUpdateExercise = viewModel::updateBuilderExercise,
            onRemoveExercise = viewModel::removeExerciseFromBuilderDay,
            onMoveExercise = viewModel::moveExerciseInBuilderDay,
            onSave = viewModel::saveBuilderProgram,
            onDismiss = viewModel::dismissBuilder,
        )
    }

    // Generator Sheet
    state.generatorDraft?.let { genDraft ->
        AdaptiveGeneratorSheet(
            draft = genDraft,
            selectedEquipmentCount = state.selectedEquipmentCount,
            experienceMonths = state.userParameters.trainingExperienceMonths,
            completedHistoryCount = state.summary.totalCompletedWorkouts,
            isGenerating = state.isGenerating,
            errorMessage = state.generatorErrorMessage,
            onUpdateDraft = viewModel::updateGeneratorDraft,
            onGenerate = viewModel::generateProgram,
            onDismiss = viewModel::dismissGenerator,
        )
    }

    // Delete Confirmation Dialog
    state.confirmDeleteProgramId?.let {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            containerColor = colors.emeraldCanvas,
            titleContentColor = colors.emeraldTextPrimary,
            textContentColor = colors.emeraldTextSecondary,
            title = {
                Text(
                    text = "Удалить программу?",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    text = "Программа «${state.confirmDeleteProgramName.orEmpty()}» и её настройки периодизации будут удалены. Завершённая история тренировок сохранится.",
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmDeleteProgram,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text("Удалить", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialog,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.emeraldTextPrimary),
                ) {
                    Text("Отмена")
                }
            },
        )
    }
}

@Composable
private fun HeaderToolButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun BannerMessageRow(
    text: String,
    isError: Boolean,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isError) colors.inspectorSkippedBg else colors.inspectorCompletedBg,
        border = BorderStroke(1.dp, if (isError) colors.inspectorSkippedBorder else colors.inspectorCompletedBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = text,
                color = if (isError) colors.inspectorSkippedText else colors.mintSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Скрыть",
                    tint = if (isError) colors.inspectorSkippedText else colors.mintSoft,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun WorkspaceSummaryCard(summary: ProgramsWorkspaceSummary) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 14.dp, shape = RoundedCornerShape(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SummaryMetricColumn(
                label = "Активных",
                value = summary.activePrograms,
                suffix = "",
                color = colors.mintPrimary,
                modifier = Modifier.weight(1f),
            )
            SummaryMetricColumn(
                label = "Выполнение",
                value = summary.averageAdherencePercent,
                suffix = "%",
                color = if (summary.averageAdherencePercent >= 75) colors.mintSoft else colors.warning,
                modifier = Modifier.weight(1f),
            )
            SummaryMetricColumn(
                label = "Завершено",
                value = summary.totalCompletedWorkouts,
                suffix = "",
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            SummaryMetricColumn(
                label = "Пропусков",
                value = summary.totalMissedWorkouts,
                suffix = "",
                color = if (summary.totalMissedWorkouts > 0) colors.danger else colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryMetricColumn(
    label: String,
    value: Int,
    suffix: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val palette = FormTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AnimatedCountText(
            value = value,
            suffix = suffix,
            color = color,
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Black,
                fontSize = 19.sp,
            ),
        )
        Text(
            text = label,
            color = palette.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun FiltersSection(
    statusFilter: ProgramStatusFilter,
    typeFilter: ProgramTypeFilter,
    statusCounts: Map<ProgramStatusFilter, Int>,
    onSelectStatus: (ProgramStatusFilter) -> Unit,
    onSelectType: (ProgramTypeFilter) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ProgramStatusFilter.entries.forEach { filter ->
                val count = statusCounts[filter] ?: 0
                FilterTabChip(
                    label = "${filter.labelRu} ($count)",
                    selected = filter == statusFilter,
                    onClick = { onSelectStatus(filter) },
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ProgramTypeFilter.entries.forEach { filter ->
                FilterTabChip(
                    label = filter.labelRu,
                    selected = filter == typeFilter,
                    onClick = { onSelectType(filter) },
                )
            }
        }
    }
}

@Composable
private fun FilterTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = if (selected) colors.navActivePill else colors.surfaceCard,
        border = BorderStroke(1.dp, if (selected) colors.mintGlowBorder else colors.borderSubtle),
    ) {
        Text(
            text = label,
            color = if (selected) colors.mintPrimary else colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            maxLines = 1,
        )
    }
}

@Composable
private fun EmptyProgramsStateCard(
    hasAnyPrograms: Boolean,
    onCreate: () -> Unit,
    onGenerate: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 18.dp) {
        Text(
            text = if (hasAnyPrograms) "Нет программ по выбранному фильтру" else "Пока нет тренировочных программ",
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Создайте собственный недельный план или запустите умный генератор с учётом вашего инвентаря, опыта и истории весов.",
            color = colors.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormElevatedActionButton(
                onClick = onCreate,
                modifier = Modifier.weight(1f),
            ) {
                Text("Конструктор", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            FormPrimaryMintButton(
                onClick = onGenerate,
                modifier = Modifier.weight(1f),
            ) {
                Text("Генератор", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ProgramSelectorCard(
    analysis: ProgramItemAnalysis,
    isSelected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = FormTheme.colors
    val statusColor = when (analysis.program.status) {
        ProgramStatus.ACTIVE -> colors.mintPrimary
        ProgramStatus.PAUSED -> colors.warning
        ProgramStatus.COMPLETED -> colors.mintSoft
        ProgramStatus.ARCHIVED -> colors.textMuted
    }
    Surface(
        modifier = Modifier
            .width(235.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) colors.navActivePill else colors.surfaceCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = analysis.plan.programType.labelRu.uppercase(),
                    color = colors.mintSoft,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                Text(
                    text = "${analysis.adherence.adherencePercent}%",
                    color = statusColor,
                    fontSize = 12.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                )
            }
            Text(
                text = analysis.program.name,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${analysis.program.workouts.size} дн./нед • Нед. ${analysis.plan.periodization.currentWeek}/${analysis.plan.periodization.cycleWeeks}",
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedProgramHeaderCard(
    analysis: ProgramItemAnalysis,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onSetStatus: (ProgramStatus) -> Unit,
) {
    val colors = FormTheme.colors
    val program = analysis.program
    FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(22.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = program.name,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                if (program.description.isNotBlank()) {
                    Text(
                        text = program.description,
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ProgramTagBadge(
                text = analysis.plan.programType.labelRu,
                accent = colors.mintPrimary,
            )
            ProgramTagBadge(
                text = analysis.plan.periodization.type.labelRu,
                accent = colors.mintSoft,
            )
            analysis.currentWeekPrescription?.let { week ->
                ProgramTagBadge(
                    text = week.headlineRu,
                    accent = if (week.isDeload) colors.warning else colors.mintSoft,
                )
            }
            ProgramTagBadge(
                text = when (program.status) {
                    ProgramStatus.ACTIVE -> "Активна"
                    ProgramStatus.PAUSED -> "На паузе"
                    ProgramStatus.COMPLETED -> "Завершена"
                    ProgramStatus.ARCHIVED -> "Архив"
                },
                accent = colors.textSecondary,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SmallActionPill(
                label = "Редактор",
                icon = Icons.Rounded.Edit,
                accent = colors.mintPrimary,
                onClick = onEdit,
            )
            SmallActionPill(
                label = "Копия",
                icon = Icons.Rounded.ContentCopy,
                accent = colors.textPrimary,
                onClick = onDuplicate,
            )
            if (program.status != ProgramStatus.ACTIVE) {
                SmallActionPill(
                    label = "Активировать",
                    icon = Icons.Rounded.PlayArrow,
                    accent = colors.mintPrimary,
                    onClick = { onSetStatus(ProgramStatus.ACTIVE) },
                )
            }
            if (program.status == ProgramStatus.ACTIVE) {
                SmallActionPill(
                    label = "Пауза",
                    icon = Icons.Rounded.Pause,
                    accent = colors.warning,
                    onClick = { onSetStatus(ProgramStatus.PAUSED) },
                )
                SmallActionPill(
                    label = "Завершить",
                    icon = Icons.Rounded.CheckCircle,
                    accent = colors.mintSoft,
                    onClick = { onSetStatus(ProgramStatus.COMPLETED) },
                )
            }
            if (program.status != ProgramStatus.ARCHIVED) {
                SmallActionPill(
                    label = "Архив",
                    icon = Icons.Rounded.Archive,
                    accent = colors.textSecondary,
                    onClick = { onSetStatus(ProgramStatus.ARCHIVED) },
                )
            }
            SmallActionPill(
                label = "Удалить",
                icon = Icons.Rounded.Delete,
                accent = colors.danger,
                onClick = onDelete,
            )
        }
    }
}

@Composable
private fun ProgramTagBadge(
    text: String,
    accent: Color,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun SmallActionPill(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun ProgramWeekdayMappingCard(
    analysis: ProgramItemAnalysis,
    onToggleWeekday: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 14.dp, shape = RoundedCornerShape(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Недельное расписание слотов",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "${analysis.plan.scheduledWeekdays.size} дн./нед",
                color = colors.textSecondary,
                fontSize = 11.sp,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            WEEKDAYS_RU.forEachIndexed { idx, label ->
                val active = idx in analysis.plan.scheduledWeekdays
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleWeekday(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) colors.mintPrimary else colors.surfaceElevated,
                    border = BorderStroke(1.dp, if (active) colors.mintPrimary else colors.borderSubtle),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (active) colors.canvasBg else colors.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgramWorkoutDayCard(
    day: com.formcore.core.model.ProgramWorkoutDay,
    profileBodyWeightKg: Double?,
    onStartDay: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = day.dayName,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                val muscles = day.targetMuscleGroups.joinToString(", ") {
                    MuscleNormalizer.displayNameRu(it)
                }
                Text(
                    text = "$muscles • ~${day.estimatedDuration} мин",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onStartDay),
                shape = RoundedCornerShape(12.dp),
                color = colors.mintPrimary,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Начать",
                        color = colors.canvasBg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        day.exercises.forEachIndexed { idx, ex ->
            val setLoad = CoreMath.calculateSetLoad(
                isBodyweight = ex.isBodyweight,
                weightKg = ex.targetWeight,
                reps = ex.reps,
                userBodyWeightKg = profileBodyWeightKg,
            )
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp),
                shape = RoundedCornerShape(12.dp),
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
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = "${idx + 1}. ${ex.name}",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val repsText = if (ex.repsMin != null && ex.repsMax != null && ex.repsMin != ex.repsMax) {
                            "${ex.sets}×${ex.repsMin}–${ex.repsMax}"
                        } else {
                            "${ex.sets}×${ex.reps}"
                        }
                        val weightLabel = when {
                            ex.isBodyweight && ex.targetWeight > 0.0 ->
                                "вес тела + ${formatKgText(ex.targetWeight)} кг (итого ${formatKgText(setLoad.effectiveWeightKg)} кг)"
                            ex.isBodyweight ->
                                "свой вес (~${setLoad.bodyweightEquivalentKg} кг экв.)"
                            ex.targetWeight > 0.0 ->
                                "${formatKgText(ex.targetWeight)} кг"
                            else -> "вес по самочувствию"
                        }
                        Text(
                            text = "$repsText • отдых ${ex.restSeconds}с • $weightLabel",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeriodizationConfiguratorCard(
    analysis: ProgramItemAnalysis,
    isApplying: Boolean,
    onUpdatePeriodization: (com.formcore.core.model.PeriodizationConfig) -> Unit,
    onUpdateType: (ProgramType) -> Unit,
    onApplyWeek: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    val per = analysis.plan.periodization
    FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
        Text(
            text = "Тип и периодизация нагрузки",
            color = colors.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Тип программы (адаптация диапазонов повторов и отдыха)",
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ProgramType.entries.forEach { pType ->
                FilterTabChip(
                    label = pType.labelRu,
                    selected = analysis.plan.programType == pType,
                    onClick = { onUpdateType(pType) },
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Модель периодизации",
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            PeriodizationType.entries.forEach { pModel ->
                FilterTabChip(
                    label = pModel.labelRu,
                    selected = per.type == pModel,
                    onClick = { onUpdatePeriodization(per.copy(type = pModel)) },
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = per.type.descriptionRu,
            color = colors.textMuted,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Длина цикла",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(4, 6, 8, 12).forEach { w ->
                        FilterTabChip(
                            label = "$w нед",
                            selected = per.cycleWeeks == w,
                            onClick = {
                                onUpdatePeriodization(
                                    per.copy(
                                        cycleWeeks = w,
                                        currentWeek = per.currentWeek.coerceIn(1, w),
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Разгрузка (Deload)",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0, 3, 4, 5).forEach { dw ->
                        FilterTabChip(
                            label = if (dw == 0) "Нет" else "Кажд. $dw",
                            selected = per.deloadEveryWeeks == dw,
                            onClick = { onUpdatePeriodization(per.copy(deloadEveryWeeks = dw)) },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        FormPrimaryMintButton(
            onClick = { onApplyWeek(per.currentWeek) },
            enabled = !isApplying,
        ) {
            Text(
                text = "Применить неделю ${per.currentWeek} к упражнениям",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun MesocycleTimelineCard(
    weeks: List<MesocycleWeekPrescription>,
    currentWeek: Int,
    onSelectWeek: (Int) -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
        Text(
            text = "Волна мезоцикла (${weeks.size} нед.)",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Visual intensity & volume bars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            weeks.forEach { w ->
                val isSelected = w.weekNumber == currentWeek
                val barFraction = ((w.intensityMultiplier - 0.65) / 0.55).toFloat().coerceIn(0.25f, 1f)
                val barColor = when (w.phase) {
                    MesocyclePhase.DELOAD -> colors.warning
                    MesocyclePhase.REALIZATION -> Color(0xFFE06D53)
                    MesocyclePhase.INTENSIFICATION -> colors.mintPrimary
                    MesocyclePhase.ACCUMULATION -> colors.mintSoft
                    MesocyclePhase.STEADY -> colors.mintSoft
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onSelectWeek(w.weekNumber) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                ) {
                    Text(
                        text = "${(w.intensityMultiplier * 100).roundToInt()}%",
                        color = if (isSelected) colors.textPrimary else colors.textMuted,
                        fontSize = 9.sp,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.75f)
                                .fillMaxHeight(barFraction)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (isSelected) barColor else barColor.copy(alpha = 0.45f))
                                .border(
                                    width = if (isSelected) 1.5.dp else 0.dp,
                                    color = if (isSelected) colors.textPrimary else Color.Transparent,
                                    shape = RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp),
                                ),
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Н${w.weekNumber}",
                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        weeks.forEach { w ->
            val selected = w.weekNumber == currentWeek
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectWeek(w.weekNumber) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) colors.navActivePill else colors.surfaceElevated,
                border = BorderStroke(1.dp, if (selected) colors.mintGlowBorder else colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = w.headlineRu,
                            color = if (selected) colors.mintPrimary else colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = w.notesRu,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Объём ${(w.volumeMultiplier * 100).roundToInt()}%",
                            color = colors.textPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "RIR ${w.targetRir}",
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgressionConfiguratorCard(
    analysis: ProgramItemAnalysis,
    isApplying: Boolean,
    onUpdateProgression: (com.formcore.core.model.ProgressionConfig) -> Unit,
    onApplyProgression: () -> Unit,
) {
    val colors = FormTheme.colors
    val prog = analysis.plan.progression
    FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.TrendingUp,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "Планирование прогрессии весов",
                color = colors.textPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ProgressionStrategy.entries.forEach { strategy ->
                FilterTabChip(
                    label = strategy.labelRu,
                    selected = prog.strategy == strategy,
                    onClick = { onUpdateProgression(prog.copy(strategy = strategy)) },
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = prog.strategy.descriptionRu,
            color = colors.textSecondary,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Шаг прогрессии веса (кг)",
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1.25, 2.0, 2.5, 5.0).forEach { step ->
                FilterTabChip(
                    label = "+${formatKgText(step)} кг",
                    selected = kotlin.math.abs(prog.defaultWeightStepKg - step) < 0.05,
                    onClick = {
                        onUpdateProgression(
                            prog.copy(
                                defaultWeightStepKg = step,
                                bodyweightAddStepKg = step,
                            ),
                        )
                    },
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Доп. отягощение в упражнениях со своим весом",
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Добавлять вес на пояс для турника/брусьев при пробитии потолка повторений",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                )
            }
            Switch(
                checked = prog.autoApplyBodyweightExternalLoad,
                onCheckedChange = { checked ->
                    onUpdateProgression(prog.copy(autoApplyBodyweightExternalLoad = checked))
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.canvasBg,
                    checkedTrackColor = colors.mintPrimary,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.surfaceElevated,
                    uncheckedBorderColor = colors.borderElevated,
                ),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        FormPrimaryMintButton(
            onClick = onApplyProgression,
            enabled = !isApplying,
        ) {
            Text(
                text = "Применить прогрессию к неделе ${analysis.plan.periodization.currentWeek}",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun DayProgressionCard(
    dayPlan: DayProgressionPlan,
    profileBodyWeightKg: Double?,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 14.dp, shape = RoundedCornerShape(18.dp)) {
        Text(
            text = dayPlan.dayName,
            color = colors.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(8.dp))

        dayPlan.recommendations.forEach { rec ->
            ProgressionRecommendationRow(rec = rec, profileBodyWeightKg = profileBodyWeightKg)
        }
    }
}

@Composable
private fun ProgressionRecommendationRow(
    rec: ExerciseProgressionRecommendation,
    profileBodyWeightKg: Double?,
) {
    val colors = FormTheme.colors
    val actionColor = when (rec.actionType) {
        ProgressionActionType.INCREASE_WEIGHT,
        ProgressionActionType.INCREASE_ADDED_WEIGHT -> colors.mintPrimary
        ProgressionActionType.INCREASE_REPS -> colors.mintSoft
        ProgressionActionType.SET_STARTING_WEIGHT -> colors.mintPrimary
        ProgressionActionType.DELOAD_REDUCE -> colors.warning
        ProgressionActionType.SAFETY_HOLD -> colors.danger
        ProgressionActionType.HOLD_CONSOLIDATE -> colors.textSecondary
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, if (rec.safetyBlocked) colors.danger.copy(alpha = 0.45f) else colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = rec.exerciseName,
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                ProgramTagBadge(text = rec.actionType.labelRu, accent = actionColor)
            }

            val currentTargetText = if (rec.isBodyweightOnly) {
                "${rec.currentSets}×${rec.currentReps} (свой вес)"
            } else if (rec.isBodyweight) {
                "${rec.currentSets}×${rec.currentReps} (+${formatKgText(rec.currentWeightKg)} кг)"
            } else {
                "${rec.currentSets}×${rec.currentReps} (${formatKgText(rec.currentWeightKg)} кг)"
            }
            val nextTargetText = if (rec.isBodyweightOnly) {
                "${rec.recommendedSets}×${rec.recommendedReps} (свой вес)"
            } else if (rec.isBodyweight) {
                val bwEq = CoreMath.getBodyweightEquivalentKg(profileBodyWeightKg)
                "${rec.recommendedSets}×${rec.recommendedReps} (+${formatKgText(rec.recommendedWeightKg)} кг, экв. ${bwEq + rec.recommendedWeightKg.roundToInt()} кг)"
            } else {
                "${rec.recommendedSets}×${rec.recommendedReps} (${formatKgText(rec.recommendedWeightKg)} кг)"
            }

            Text(
                text = "$currentTargetText  →  $nextTargetText",
                color = colors.mintSoft,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )

            rec.lastSessionDate?.let { date ->
                val lastReps = rec.lastAvgReps?.roundToInt() ?: 0
                val lastW = rec.lastWorkingWeightKg ?: 0.0
                val rirText = rec.lastAvgRir?.let { " • ср. RIR ${String.format("%.1f", it)}" }.orEmpty()
                Text(
                    text = "Последняя (${DateUtils.formatRussianFullDate(date)}): ${formatKgText(lastW)} кг × $lastReps повт.$rirText",
                    color = colors.textMuted,
                    fontSize = 11.sp,
                )
            }

            Text(
                text = rec.rationaleRu,
                color = colors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun AdherenceSummaryCard(
    report: ProgramAdherenceReport,
    onCatchUpMissed: (com.formcore.core.domain.ProgramScheduleSlotStatus) -> Unit,
) {
    val colors = FormTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Дисциплина и выполнение",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${report.trackingStartDateIso} — ${report.trackingEndDateIso}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                    )
                }
                Text(
                    text = "${report.adherencePercent}%",
                    color = if (report.adherencePercent >= 75) colors.mintPrimary else colors.warning,
                    fontSize = 24.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Black),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AdherenceStatTile(
                    label = "По плану",
                    value = "${report.completedScheduledCount}/${report.scheduledCount}",
                    color = colors.mintPrimary,
                    modifier = Modifier.weight(1f),
                )
                AdherenceStatTile(
                    label = "Пропущено",
                    value = "${report.missedCount}",
                    color = if (report.missedCount > 0) colors.danger else colors.textSecondary,
                    modifier = Modifier.weight(1f),
                )
                AdherenceStatTile(
                    label = "Серия",
                    value = "${report.currentStreakWorkouts} (макс ${report.bestStreakWorkouts})",
                    color = colors.mintSoft,
                    modifier = Modifier.weight(1f),
                )
            }

            if (report.offScheduleCompletedCount > 0 || report.liveStats.totalVolumeKg > 0.0) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Всего объём по программе: ${report.liveStats.totalVolumeKg.roundToInt()} кг • " +
                        "Внеплановых завершено: ${report.offScheduleCompletedCount} • PR: ${report.liveStats.personalRecordsCount}",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                )
            }
        }

        if (report.missedSlots.isNotEmpty()) {
            FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EventBusy,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "Пропущенные тренировки (${report.missedSlots.size})",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))

                report.missedSlots.take(10).forEach { slot ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.inspectorSkippedBg,
                        border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${WEEKDAYS_RU.getOrElse(slot.dayOfWeek) { "" }} • ${DateUtils.formatRussianFullDate(slot.dateIso)}",
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = slot.plannedDay?.dayName ?: "Запланированная тренировка",
                                    color = colors.inspectorSkippedText,
                                    fontSize = 11.sp,
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onCatchUpMissed(slot) },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.mintPrimary,
                            ) {
                                Text(
                                    text = "Наверстать",
                                    color = colors.canvasBg,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        if (report.recentTimeline.isNotEmpty()) {
            FormSurfaceCard(contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
                Text(
                    text = "Недавняя история слотов",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                report.recentTimeline.forEach { slot ->
                    val statusColor = when (slot.status) {
                        ScheduledSlotStatus.COMPLETED -> colors.mintPrimary
                        ScheduledSlotStatus.MISSED -> colors.danger
                        ScheduledSlotStatus.SCHEDULED_TODAY -> colors.mintSoft
                        ScheduledSlotStatus.REST -> colors.textMuted
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${WEEKDAYS_RU.getOrElse(slot.dayOfWeek) { "" }} • ${slot.dateIso}",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = slot.plannedDay?.dayName ?: "Внеплановая сессия",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        ProgramTagBadge(text = slot.status.labelRu, accent = statusColor)
                    }
                }
            }
        }
    }
}

@Composable
private fun AdherenceStatTile(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val palette = FormTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = palette.surfaceElevated,
        border = BorderStroke(1.dp, palette.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                color = palette.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
            )
            Text(
                text = value,
                color = color,
                fontSize = 13.sp,
                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun formatKgText(kg: Double): String =
    if (kg % 1.0 == 0.0) kg.toInt().toString() else String.format("%.1f", kg)
