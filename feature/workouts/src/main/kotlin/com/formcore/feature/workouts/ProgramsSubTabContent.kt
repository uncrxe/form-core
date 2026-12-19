package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.ShimmerBox
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.WorkoutProgram
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun ProgramsSubTabContent(
    state: WorkoutsUiState,
    timersState: StateFlow<WorkoutTimersUiState>,
    computeLiveStats: (WorkoutProgram) -> ProgramCompletionStats,
    onOpenDirections: () -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenCreateProgram: () -> Unit,
    onSelectFilter: (ProgramFilterStatus) -> Unit,
    onSelectProgram: (String) -> Unit,
    onEditProgram: (WorkoutProgram) -> Unit,
    onManageProgram: (String) -> Unit,
    onOpenWorkoutPreview: (WorkoutProgram, ProgramWorkoutDay) -> Unit,
    onResumeActiveDraft: () -> Unit,
    onDiscardActiveDraft: () -> Unit,
    onRepeatWorkout: (WorkoutSession) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    expandedDayId: String? = null,
    onToggleExpandDay: ((String) -> Unit)? = null,
) {
    val colors = FormTheme.colors
    var localExpandedDayId by rememberSaveable(state.selectedProgram?.id) {
        mutableStateOf(state.selectedProgram?.workouts?.firstOrNull()?.id)
    }
    val resolvedExpandedDayId = if (onToggleExpandDay != null) expandedDayId else localExpandedDayId
    val handleToggleExpandDay: (String) -> Unit = onToggleExpandDay ?: { dayId ->
        localExpandedDayId = if (localExpandedDayId == dayId) null else dayId
    }
    var showDiscardDraftDialog by remember { mutableStateOf(false) }

    if (showDiscardDraftDialog && state.activeDraft != null) {
        FormCompactDialog(
            onDismissRequest = { showDiscardDraftDialog = false },
            title = "Удалить незавершённую тренировку?",
            icon = Icons.Rounded.Delete,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = { showDiscardDraftDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Оставить")
                }
                TextButton(
                    onClick = {
                        showDiscardDraftDialog = false
                        onDiscardActiveDraft()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text("Удалить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Черновик «${state.activeDraft.name}» будет удалён без сохранения в историю.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = formBottomNavContentPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick creation tools bar
        item(key = "program_tools_bar", contentType = "tools_bar") {
            QuickCreationToolsRow(
                onOpenDirections = onOpenDirections,
                onOpenGenerator = onOpenGenerator,
                onOpenCreateProgram = onOpenCreateProgram,
            )
        }

        if (state.isLoading && state.programs.isEmpty()) {
            items(3, key = { "prog_skeleton_$it" }, contentType = { "skeleton" }) { idx ->
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (idx == 0) 130.dp else 96.dp),
                    shape = RoundedCornerShape(20.dp),
                )
            }
            return@LazyColumn
        }

        // Active Draft banner with direct resume into Active Workout Player
        state.activeDraft?.let { draft ->
            item(key = "active_draft", contentType = "active_draft") {
                val totalSets = draft.exercises.filter { it.skipped != true }.sumOf { it.sets.size }
                val doneSets = draft.exercises.filter { it.skipped != true }.sumOf { ex -> ex.sets.count { it.completed } }
                FormSurfaceCard(
                    contentPadding = 14.dp,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .animateItem(
                            fadeInSpec = FormMotion.SpringStandard,
                            placementSpec = FormMotion.SpringStandardIntOffset,
                            fadeOutSpec = FormMotion.SpringStandard,
                        )
                        .pressScale(targetScale = 0.985f)
                        .clickable(onClick = onResumeActiveDraft),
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
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "АКТИВНАЯ ТРЕНИРОВКА",
                                    color = colors.mintPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                )
                                ActiveDraftTimerBadge(timersState = timersState)
                            }
                            Text(
                                text = draft.name,
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Выполнено подходов: $doneSets из $totalSets · Упражнений: ${draft.exercises.size}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        IconButton(
                            onClick = { showDiscardDraftDialog = true },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Отменить черновик",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FormPrimaryMintButton(onClick = onResumeActiveDraft) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = colors.canvasBg,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Продолжить тренировку",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // Today's Plan Hero Card
        state.todayPlan?.let { today ->
            if (today.programId != null && today.matchingWorkoutDay != null) {
                val activeProg = state.programs.firstOrNull { it.id == today.programId }
                if (activeProg != null) {
                    item(key = "today_plan_hero", contentType = "today_plan") {
                        TodayProgramLaunchCard(
                            todayPlan = today,
                            program = activeProg,
                            onStartPreview = {
                                onOpenWorkoutPreview(activeProg, today.matchingWorkoutDay)
                            },
                        )
                    }
                }
            }
        }

        // Status filter pills
        item(key = "program_status_filters", contentType = "status_filters") {
            LazyRow(
                modifier = Modifier.preventParentHorizontalSwipe(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ProgramFilterStatus.entries, key = { it.name }) { filterStatus ->
                    val count = state.statusCounts[filterStatus] ?: 0
                    EmeraldSelectChip(
                        label = "${filterStatus.labelRu} ($count)",
                        selected = state.programFilter == filterStatus,
                        onClick = { onSelectFilter(filterStatus) },
                        accentColor = colors.mintPrimary,
                        inModalSheet = false,
                    )
                }
            }
        }

        if (state.filteredPrograms.isEmpty()) {
            item(key = "programs_empty", contentType = "programs_empty") {
                FormSurfaceCard(
                    contentPadding = 20.dp,
                ) {
                    Text(
                        text = if (state.programs.isEmpty()) "Программ пока нет" else "Нет программ в этом статусе",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Выберите готовое направление, запустите алгоритмический генератор под ваш инвентарь или соберите программу вручную.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FormPrimaryMintButton(onClick = onOpenDirections) {
                        Text(
                            text = "Выбрать направление",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        } else {
            // Horizontal selector if multiple programs
            item(key = "program_selector_carousel", contentType = "program_carousel") {
                LazyRow(
                    modifier = Modifier.preventParentHorizontalSwipe(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.filteredPrograms, key = { it.id }) { prog ->
                        val isSelected = prog.id == state.selectedProgram?.id
                        val statusAccent = programStatusColor(prog.status)
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 200.dp, max = 260.dp)
                                .animateItem(
                                    fadeInSpec = FormMotion.SpringStandard,
                                    placementSpec = FormMotion.SpringStandardIntOffset,
                                    fadeOutSpec = FormMotion.SpringStandard,
                                )
                                .pressScale(targetScale = 0.97f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectProgram(prog.id) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) colors.surfaceElevated else colors.surfaceCard,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) colors.mintPrimary else colors.borderSubtle,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusBadgePill(
                                        label = programStatusLabelRu(prog.status),
                                        accentColor = statusAccent,
                                    )
                                    Text(
                                        text = "${prog.workouts.size} дн",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = prog.name,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = prog.goal,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            state.selectedProgram?.let { selectedProg ->
                item(key = "selected_program_header_${selectedProg.id}", contentType = "program_header") {
                    val liveStats = remember(selectedProg, state.completedSessions) {
                        computeLiveStats(selectedProg)
                    }
                    SelectedProgramDetailCard(
                        program = selectedProg,
                        stats = liveStats,
                        onEdit = { onEditProgram(selectedProg) },
                        onManage = { onManageProgram(selectedProg.id) },
                    )
                }

                itemsIndexed(
                    items = selectedProg.workouts,
                    key = { _, it -> "${selectedProg.id}_${it.id}" },
                    contentType = { _, _ -> "program_day" },
                ) { _, day ->
                    val expanded = resolvedExpandedDayId == day.id
                    ProgramDayCard(
                        day = day,
                        expanded = expanded,
                        onToggleExpand = {
                            handleToggleExpandDay(day.id)
                        },
                        onStartPreview = { onOpenWorkoutPreview(selectedProg, day) },
                        modifier = Modifier.animateItem(
                            fadeInSpec = FormMotion.SpringStandard,
                            placementSpec = FormMotion.SpringStandardIntOffset,
                            fadeOutSpec = FormMotion.SpringStandard,
                        ),
                    )
                }
            }
        }

        val recentCompleted = state.completedSessions
            .sortedByDescending { it.completedAt ?: it.occurredAtEpochMs ?: it.startTimestamp ?: 0L }
            .take(3)
        if (recentCompleted.isNotEmpty()) {
            item(key = "recent_completed_header", contentType = "recent_header") {
                Text(
                    text = "Недавние тренировки",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(
                items = recentCompleted,
                key = { "recent_${it.id}" },
                contentType = { "recent_completed_card" },
            ) { session ->
                FormSurfaceCard(contentPadding = 14.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = session.name.ifBlank { "Силовая тренировка" },
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(DateUtils.formatRussianFullDate(session.date))
                                    append(" · ")
                                    append("${session.exercises.size} упр.")
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            onClick = { onRepeatWorkout(session) },
                            shape = RoundedCornerShape(10.dp),
                            color = colors.inspectorCompletedBg,
                            border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                            modifier = Modifier.testTag("repeat_recent_workout_${session.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Replay,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Повторить",
                                    color = colors.mintPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveDraftTimerBadge(
    timersState: StateFlow<WorkoutTimersUiState>,
) {
    val colors = FormTheme.colors
    val timers by timersState.collectAsStateWithLifecycle()
    Text(
        text = WorkoutDurationCalculator.formatStopwatch(timers.activeDraftElapsedSeconds),
        color = colors.mintSoft,
        style = TabularMetricStyle.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        ),
    )
    if (timers.restRemainingSeconds > 0) {
        Text(
            text = "· Отдых ${WorkoutDurationCalculator.formatStopwatch(timers.restRemainingSeconds)}",
            color = colors.warning,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private data class QuickCreationToolSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
internal fun QuickCreationToolsRow(
    onOpenDirections: () -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenCreateProgram: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val cardGap = 6.dp
    val cardHorizontalPadding = 8.dp
    val items = listOf(
        QuickCreationToolSpec(
            title = "Направления",
            subtitle = "15 готовых",
            icon = Icons.Rounded.Explore,
            accent = colors.mintPrimary,
            tag = "quick_tool_directions",
            onClick = onOpenDirections,
        ),
        QuickCreationToolSpec(
            title = "Генератор",
            subtitle = "Авто-сплит",
            icon = Icons.Rounded.Bolt,
            accent = colors.mintSoft,
            tag = "quick_tool_generator",
            onClick = onOpenGenerator,
        ),
        QuickCreationToolSpec(
            title = "Создать",
            subtitle = "Вручную",
            icon = Icons.Rounded.Add,
            accent = colors.mintSoft,
            tag = "quick_tool_create",
            onClick = onOpenCreateProgram,
        ),
    )

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val cardInnerTextWidthPx = with(density) {
            val totalGapPx = (cardGap * 2).toPx()
            val singleCardWidthPx = ((maxWidth.toPx() - totalGapPx) / 3f).coerceAtLeast(1f)
            (singleCardWidthPx - (cardHorizontalPadding * 2).toPx() - 2.dp.toPx())
                .toInt()
                .coerceAtLeast(1)
        }

        val (resolvedTitleSp, titleFitsSingleLine) = remember(
            cardInnerTextWidthPx,
            density.density,
            density.fontScale,
        ) {
            val candidates = listOf(12f, 11.5f, 11f, 10.5f, 10f, 9.5f, 9f, 8.5f)
            var chosen = candidates.last()
            var fits = false
            for (candidate in candidates) {
                val allFit = items.all { spec ->
                    val measured = textMeasurer.measure(
                        text = spec.title,
                        style = TextStyle(
                            fontSize = candidate.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        softWrap = false,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = cardInnerTextWidthPx),
                    )
                    !measured.hasVisualOverflow && measured.lineCount == 1
                }
                if (allFit) {
                    chosen = candidate
                    fits = true
                    break
                }
            }
            chosen.sp to fits
        }

        val (resolvedSubtitleSp, subtitleFitsSingleLine) = remember(
            cardInnerTextWidthPx,
            density.density,
            density.fontScale,
        ) {
            val candidates = listOf(10f, 9.5f, 9f, 8.5f)
            var chosen = candidates.last()
            var fits = false
            for (candidate in candidates) {
                val allFit = items.all { spec ->
                    val measured = textMeasurer.measure(
                        text = spec.subtitle,
                        style = TextStyle(
                            fontSize = candidate.sp,
                            fontWeight = FontWeight.Normal,
                        ),
                        softWrap = false,
                        maxLines = 1,
                        constraints = Constraints(maxWidth = cardInnerTextWidthPx),
                    )
                    !measured.hasVisualOverflow && measured.lineCount == 1
                }
                if (allFit) {
                    chosen = candidate
                    fits = true
                    break
                }
            }
            chosen.sp to fits
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(cardGap),
        ) {
            items.forEach { spec ->
                QuickCreationToolCard(
                    title = spec.title,
                    subtitle = spec.subtitle,
                    icon = spec.icon,
                    accent = spec.accent,
                    titleFontSize = resolvedTitleSp,
                    subtitleFontSize = resolvedSubtitleSp,
                    titleSingleLine = titleFitsSingleLine,
                    subtitleSingleLine = subtitleFitsSingleLine,
                    onClick = spec.onClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag(spec.tag),
                )
            }
        }
    }
}

@Composable
private fun QuickCreationToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    titleFontSize: TextUnit,
    subtitleFontSize: TextUnit,
    titleSingleLine: Boolean,
    subtitleSingleLine: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .pressScale(targetScale = 0.95f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = titleFontSize,
                fontWeight = FontWeight.Bold,
                softWrap = !titleSingleLine,
                maxLines = if (titleSingleLine) 1 else 2,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = subtitleFontSize,
                softWrap = !subtitleSingleLine,
                maxLines = if (subtitleSingleLine) 1 else 2,
            )
        }
    }
}

@Composable
private fun TodayProgramLaunchCard(
    todayPlan: TodayPlanResolved,
    program: WorkoutProgram,
    onStartPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(
        contentPadding = 16.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "ПО ПЛАНУ СЕГОДНЯ",
                    color = colors.mintPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = todayPlan.dayName,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = program.name,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            if (todayPlan.hasCompletedToday) {
                StatusBadgePill(label = "Выполнено", accentColor = colors.mintPrimary)
            } else if (todayPlan.isRestDay) {
                StatusBadgePill(label = "День отдыха", accentColor = colors.textSecondary)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        FormPrimaryMintButton(onClick = onStartPreview) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = colors.canvasBg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (todayPlan.hasCompletedToday) "Повторить тренировку" else "Подготовить и начать",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E11, widthDp = 360)
@Composable
private fun QuickCreationToolsRowNarrowPreview() {
    FormTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            QuickCreationToolsRow(
                onOpenDirections = {},
                onOpenGenerator = {},
                onOpenCreateProgram = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E11, widthDp = 360, fontScale = 1.5f)
@Composable
private fun QuickCreationToolsRowLargeFontPreview() {
    FormTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            QuickCreationToolsRow(
                onOpenDirections = {},
                onOpenGenerator = {},
                onOpenCreateProgram = {},
            )
        }
    }
}


