package com.formcore.feature.workouts

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION
import com.formcore.core.designsystem.FormFloatingCard
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun AddExerciseToWorkoutBottomSheet(
    allExercises: List<ExerciseLibraryItem>,
    onSelectExercise: (ExerciseLibraryItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }

    val filtered = remember(allExercises, query, selectedCategory) {
        val q = query.trim().lowercase()
        allExercises.filter { item ->
            val matchesCat = selectedCategory == "all" || item.categoryKey?.rawKey == selectedCategory
            val matchesQ = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.categoryNameRu.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        header = {
            FormSheetHeader(
                title = "Добавить упражнение",
                subtitle = "Стартовый вес подберётся автоматически",
                leadingIcon = Icons.Rounded.Search,
                onDismiss = onDismiss,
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
            FormSheetTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Поиск по названию или мышце...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    null
                },
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "cat_all") {
                    EmeraldSelectChip(
                        label = "Все",
                        selected = selectedCategory == "all",
                        onClick = { selectedCategory = "all" },
                    )
                }
                items(ExerciseCategoryKey.entries, key = { it.rawKey }) { cat ->
                    EmeraldSelectChip(
                        label = cat.nameRu,
                        selected = selectedCategory == cat.rawKey,
                        onClick = { selectedCategory = cat.rawKey },
                    )
                }
            }

            if (filtered.isEmpty()) {
                FormInlineEmptyState(
                    title = "Ничего не найдено",
                    subtitle = "Измените поисковый запрос или категорию.",
                    icon = Icons.Rounded.Search,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .miuixOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = filtered.take(80),
                        key = { it.id },
                        contentType = { "add_exercise_row" },
                    ) { item ->
                        FormListRow(
                            title = item.name,
                            subtitle = "${MuscleNormalizer.displayNameRu(item.primaryMuscle.rawKey)} · ${item.equipmentNameRu}",
                            modifier = Modifier
                                .animateItem()
                                .pressScale(targetScale = 0.98f),
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Добавить",
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = { onSelectExercise(item) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FinishWorkoutSummaryDialog(
    playerState: ActiveWorkoutPlayerUiState,
    timersState: StateFlow<WorkoutTimersUiState>,
    profileBodyWeightKg: Double?,
    weightUnit: WeightUnit = WeightUnit.KG,
    onUpdateNotes: (String) -> Unit,
    onUpdateSessionRpe: (Int?) -> Unit,
    onConfirmFinish: (String?, Int?) -> Unit,
    onDismiss: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = playerState.session
    val metrics = remember(session.exercises, profileBodyWeightKg) {
        CoreMath.calculateWorkoutMetrics(
            exercises = session.exercises,
            userBodyWeightKg = profileBodyWeightKg,
        )
    }
    val totalSetsCount = remember(session.exercises) {
        session.exercises.filter { it.skipped != true }.sumOf { it.sets.size }
    }
    var notesText by remember(session.id) { mutableStateOf(session.notes.orEmpty()) }
    var selectedRpe by remember(session.id) { mutableStateOf(session.sessionRpe) }
    LaunchedEffect(session.sessionRpe) {
        selectedRpe = session.sessionRpe
    }
    val hasCompletedSets = metrics.completedSets > 0

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = "Завершение тренировки",
                subtitle = session.name,
                leadingIcon = Icons.Rounded.Check,
                onDismiss = onDismiss,
            )
        },
        footer = {
            if (hasCompletedSets) {
                FormPrimaryMintButton(
                    enabled = !playerState.isSavingFinish,
                    onClick = {
                        if (!playerState.isSavingFinish) {
                            onConfirmFinish(notesText.trim().takeIf { it.isNotEmpty() }, selectedRpe)
                        }
                    },
                ) {
                    Text(
                        text = if (playerState.isSavingFinish) "Сохраняем..." else "Завершить и сохранить",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            } else {
                FormSecondaryButton(
                    onClick = onRequestCancel,
                    textColor = colors.danger,
                    containerColor = colors.inspectorSkippedBg,
                    borderColor = colors.inspectorSkippedBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Отменить черновик тренировки",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    ) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(
                        ActivePlayerTokens.borderThickness,
                        colors.borderSubtle,
                        RoundedCornerShape(FormTokens.cardCornerRadius),
                    )
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val timers by timersState.collectAsStateWithLifecycle()
                val volumeDisplay = ProfileEngine.convertWeightForDisplay(metrics.totalVolumeKg.toDouble(), weightUnit).roundToInt()
                SummaryStatItem(
                    label = "Время",
                    value = WorkoutDurationCalculator.formatDurationCompactRu(timers.activeDraftElapsedSeconds),
                )
                SummaryStatCountItem(
                    label = "Подходы",
                    value = metrics.completedSets,
                    suffix = "/$totalSetsCount",
                )
                SummaryStatCountItem(
                    label = "Тоннаж",
                    value = volumeDisplay,
                    suffix = " ${ProfileEngine.weightUnitLabelRu(weightUnit)}",
                )
            }

            if (playerState.previewPersonalRecords.isNotEmpty()) {
                val animationMode = LocalAnimationMode.current
                val prScale = remember(playerState.previewPersonalRecords.size) {
                    Animatable(if (animationMode.allowsFullMotion) 0.94f else 1f)
                }
                LaunchedEffect(playerState.previewPersonalRecords.size, animationMode) {
                    if (animationMode.allowsFullMotion) {
                        prScale.animateTo(1.03f, animationSpec = FormMotion.enterTween(160))
                        prScale.animateTo(1f, animationSpec = FormMotion.SpringSnappy)
                    } else {
                        prScale.snapTo(1f)
                    }
                }
                Surface(
                    modifier = Modifier.graphicsLayer {
                        val s = prScale.value
                        scaleX = s
                        scaleY = s
                    },
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.inspectorCompletedBg,
                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.inspectorCompletedBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Новые рекорды (${playerState.previewPersonalRecords.size})",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        playerState.previewPersonalRecords.take(3).forEach { pr ->
                            val weightKg = pr.weightKg
                            val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)
                            val detail = if (weightKg != null && weightKg > 0.0) {
                                "${ProfileEngine.formatWeight(weightKg, weightUnit)} $unitLabel × ${pr.reps}"
                            } else {
                                "${pr.reps} повторений"
                            }
                            Text(
                                text = "• ${pr.exerciseName}: $detail",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            if (!hasCompletedSets) {
                Surface(
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.warning.copy(alpha = 0.14f),
                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.warning.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "Не отмечен ни один выполненный подход. Отметьте хотя бы один подход, чтобы сохранить тренировку в историю, либо отмените черновик.",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            playerState.finishErrorMessage?.let { err ->
                Text(
                    text = err,
                    color = colors.danger,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            FormSection(title = "Тяжесть тренировки (RPE)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(6, 7, 8, 9, 10).forEach { rpe ->
                        EmeraldSelectChip(
                            label = "RPE $rpe",
                            selected = selectedRpe == rpe,
                            onClick = {
                                val nextRpe = if (selectedRpe == rpe) null else rpe
                                selectedRpe = nextRpe
                                onUpdateSessionRpe(nextRpe)
                            },
                        )
                    }
                }
            }

            FormSheetTextField(
                value = notesText,
                onValueChange = {
                    notesText = it
                    onUpdateNotes(it)
                },
                label = "Заметки к тренировке (необязательно)",
                placeholder = "Самочувствие, техника, запас по весу...",
                singleLine = false,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun SummaryStatItem(
    label: String,
    value: String,
) {
    val colors = FormTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = value,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun SummaryStatCountItem(
    label: String,
    value: Int,
    suffix: String = "",
) {
    val colors = FormTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AnimatedCountText(
            value = value,
            suffix = suffix,
            fromZero = true,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun WorkoutCompletionDialog(
    session: WorkoutSession,
    weightUnit: WeightUnit = WeightUnit.KG,
    onSelectWellbeing: (Int) -> Unit,
    onGoToHistory: () -> Unit = {},
    onSkip: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    var selectedRating by rememberSaveable(session.id) { mutableIntStateOf(4) }
    val durationSec = session.durationSeconds ?: (session.durationMinutes * 60)
    val heroScale = remember(session.id) {
        Animatable(if (animationMode.allowsFullMotion) 0.94f else 1f)
    }
    LaunchedEffect(session.id, animationMode) {
        if (animationMode.allowsFullMotion) {
            heroScale.animateTo(1.02f, animationSpec = FormMotion.enterTween(160))
            heroScale.animateTo(1f, animationSpec = FormMotion.SpringSnappy)
        } else {
            heroScale.snapTo(1f)
        }
    }

    FormFloatingCard(
        onDismissRequest = onSkip,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = "Тренировка завершена!",
                subtitle = session.name,
                leadingIcon = Icons.Rounded.FitnessCenter,
                onDismiss = onSkip,
            )
        },
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormPrimaryMintButton(onClick = { onSelectWellbeing(selectedRating) }) {
                    Text("Сохранить оценку", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormSecondaryButton(
                        onClick = onSkip,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Пропустить",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    FormSecondaryButton(
                        onClick = onGoToHistory,
                        textColor = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "История",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        },
    ) {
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = heroScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(
                        ActivePlayerTokens.borderThickness,
                        colors.borderSubtle,
                        RoundedCornerShape(FormTokens.cardCornerRadius),
                    )
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val volumeDisplay = ProfileEngine.convertWeightForDisplay(session.totalVolumeKg, weightUnit).roundToInt()
                SummaryStatItem(
                    label = "Время",
                    value = WorkoutDurationCalculator.formatDurationCompactRu(durationSec),
                )
                SummaryStatCountItem(
                    label = "Подходы",
                    value = session.completedSets,
                )
                SummaryStatCountItem(
                    label = "Тоннаж",
                    value = volumeDisplay,
                    suffix = " ${ProfileEngine.weightUnitLabelRu(weightUnit)}",
                )
            }

            FormSection(title = "Как вы себя чувствуете после тренировки?") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (1..5).forEach { score ->
                        val active = selectedRating == score
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = FormTokens.tileMinHeight)
                                .pressScale(targetScale = 0.93f)
                                .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                .clickable { selectedRating = score },
                            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                            color = if (active) colors.mintPrimary else colors.surfaceElevated,
                            border = BorderStroke(
                                ActivePlayerTokens.borderThickness,
                                if (active) colors.mintPrimary else colors.borderSubtle,
                            ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$score",
                                    color = if (active) colors.canvasBg else colors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Оценка $selectedRating/5 — ${POST_WORKOUT_WELLBEING_LABELS[selectedRating].orEmpty()}",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
