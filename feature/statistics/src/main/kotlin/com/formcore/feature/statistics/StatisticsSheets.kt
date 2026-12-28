package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.PostWorkoutWellbeingStatus
import com.formcore.core.model.SetType
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.effectiveType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun ExercisePickerSheetContent(
    exercises: List<String>,
    selectedExercise: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var search by rememberSaveable { mutableStateOf("") }
    val filtered = remember(exercises, search) {
        if (search.isBlank()) {
            exercises
        } else {
            val q = search.trim().lowercase()
            exercises.filter { it.lowercase().contains(q) }
        }
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Выбор упражнения",
        subtitle = "Доступно: ${exercises.size}",
        size = FormCardSheetSize.LARGE,
        leadingIcon = Icons.Rounded.Search,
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
                value = search,
                onValueChange = { search = it },
                placeholder = "Найти упражнение...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                },
                trailingIcon = if (search.isNotEmpty()) {
                    {
                        IconButton(onClick = { search = "" }) {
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

            if (filtered.isEmpty()) {
                FormInlineEmptyState(
                    title = "Ничего не найдено",
                    subtitle = "Попробуйте изменить поисковый запрос.",
                    icon = Icons.Rounded.Search,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .miuixOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(
                        items = filtered,
                        key = { it },
                        contentType = { "exercise_picker_row" },
                    ) { name ->
                        val isSelected = name.equals(selectedExercise, ignoreCase = true)
                        FormListRow(
                            title = name,
                            selected = isSelected,
                            titleColor = if (isSelected) colors.mintPrimary else colors.textPrimary,
                            trailingContent = if (isSelected) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = colors.mintPrimary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            onClick = { onSelect(name) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StrengthSessionDetailsSheetContent(
    entry: HistoryEntryItem.Strength,
    onInspectExercise: (String) -> Unit,
    onRepeat: () -> Unit = {},
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session
    val durationFormatted = if (entry.durationSecondsResolved > 0) {
        val m = entry.durationSecondsResolved / 60
        val s = entry.durationSecondsResolved % 60
        if (m >= 60) {
            "${m / 60} ч ${m % 60} мин"
        } else {
            "$m:${s.toString().padStart(2, '0')}"
        }
    } else {
        "${entry.durationMinutesResolved} мин"
    }

    val headerSubtitle = buildString {
        append(DateUtils.formatRussianFullDate(session.date))
        if (session.startTime.isNotBlank()) append(" · ${session.startTime}")
        if (!session.programName.isNullOrBlank()) append(" · ${session.programName}")
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = session.name.ifBlank { "Силовая тренировка" },
        subtitle = headerSubtitle,
        size = FormCardSheetSize.MEDIUM,
        leadingIcon = Icons.Rounded.FitnessCenter,
        trailingActions = {
            IconButton(onClick = onRepeat) {
                Icon(
                    imageVector = Icons.Rounded.Replay,
                    contentDescription = "Повторить",
                    tint = colors.mintPrimary,
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Редактировать",
                    tint = colors.mintPrimary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Удалить",
                    tint = colors.danger,
                )
            }
        },
        footer = null,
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
            // Summary KPIs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniMetricPill(
                    label = "Объём",
                    value = "${formatIntegerRu(entry.computedVolumeKg)} кг",
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Подходы / Повт.",
                    value = "${entry.computedSetsCount} / ${entry.computedRepsCount}",
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Время",
                    value = durationFormatted,
                    modifier = Modifier.weight(1f),
                )
            }

            // Athlete context (BW, RPE, Wellbeing)
            if (session.bodyWeightKgAtWorkout != null || session.sessionRpe != null || session.postWorkoutWellbeing != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    session.bodyWeightKgAtWorkout?.takeIf { it > 0.0 }?.let { bw ->
                        SmallInfoTag(
                            text = "Вес тела: ${formatWeightKgClean(bw)} кг",
                            bg = colors.surfaceElevated,
                            border = colors.borderSubtle,
                            fg = colors.textSecondary,
                        )
                    }
                    session.sessionRpe?.let { rpe ->
                        SmallInfoTag(
                            text = "RPE сессии: $rpe/10",
                            bg = colors.surfaceElevated,
                            border = colors.borderSubtle,
                            fg = colors.textSecondary,
                        )
                    }
                    if (session.postWorkoutWellbeingStatus == PostWorkoutWellbeingStatus.RATED &&
                        session.postWorkoutWellbeing != null
                    ) {
                        val sc = session.postWorkoutWellbeing!!
                        SmallInfoTag(
                            text = "Самочувствие: $sc/5 (${POST_WORKOUT_WELLBEING_LABELS[sc].orEmpty()})",
                            bg = colors.sportActionBg,
                            border = colors.sportActionBorder,
                            fg = colors.mintPrimary,
                        )
                    }
                }
            }

            // Personal Records Earned
            if (session.personalRecords.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                        .background(colors.sportActionBg)
                        .border(1.dp, colors.sportActionBorder, RoundedCornerShape(FormTokens.cardCornerRadius))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEvents,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Личные рекорды в этой тренировке",
                            color = colors.mintPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    session.personalRecords.forEach { pr ->
                        val wLabel = pr.weightKg?.takeIf { it > 0.0 }?.let { "${formatWeightKgClean(it)} кг × " } ?: ""
                        Text(
                            text = "• ${pr.exerciseName}: $wLabel${pr.reps} повт.",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            style = TabularMetricStyle,
                        )
                    }
                }
            }

            // Notes
            session.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
                        .padding(12.dp),
                ) {
                    Text(
                        text = "Заметка к тренировке",
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = notes,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }

            // Exercises & Sets breakdown
            session.exercises.forEach { ex ->
                val muscleName = MuscleDefinitions.ALL[ex.targetMuscle]?.nameRu ?: ex.targetMuscle.rawKey
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = ex.name,
                                color = colors.textPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (ex.skipped == true) "$muscleName · Пропущено" else muscleName,
                                color = if (ex.skipped == true) colors.inspectorSkippedText else colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                            color = colors.sportActionBg,
                            border = BorderStroke(1.dp, colors.sportActionBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                .clickable { onInspectExercise(ex.name) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShowChart,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = "График",
                                    color = colors.mintPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    ex.sets.forEachIndexed { idx, st ->
                        val setNum = if (st.setNumber > 0) st.setNumber else idx + 1
                        val w = st.weightKg ?: 0.0
                        val weightText = when {
                            ex.isBodyweight && w > 0.0 -> "СВ + ${formatWeightKgClean(w)} кг"
                            ex.isBodyweight -> "Собств. вес"
                            w > 0.0 -> "${formatWeightKgClean(w)} кг"
                            else -> "0 кг"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (st.completed) colors.inspectorCompletedBg else colors.surfaceCard,
                                )
                                .border(
                                    1.dp,
                                    if (st.completed) colors.inspectorCompletedBorder else colors.borderSubtle,
                                    RoundedCornerShape(10.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "#$setNum",
                                    color = if (st.completed) colors.mintPrimary else colors.textSecondary,
                                    fontSize = 11.sp,
                                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                                )
                                val resolvedType = st.setType.effectiveType()
                                if (resolvedType != SetType.WORKING) {
                                    val badgeColor = when (resolvedType) {
                                        SetType.WARMUP -> colors.warning
                                        SetType.FAILURE -> colors.danger
                                        SetType.DROP_SET, SetType.AMRAP -> colors.mintPrimary
                                        SetType.BACK_OFF, SetType.WORKING -> colors.textSecondary
                                    }
                                    Text(
                                        text = resolvedType.labelRu,
                                        color = badgeColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append("$weightText × ${st.reps}")
                                    if (st.rir != null) append(" · RIR ${st.rir}")
                                    if (st.rpe != null) append(" · RPE ${st.rpe}")
                                    if (!st.completed) append(" (не отм.)")
                                },
                                color = if (st.completed) colors.textPrimary else colors.textSecondary,
                                fontSize = 12.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                            )
                        }
                        st.note?.takeIf { it.isNotBlank() }?.let { setNote ->
                            Text(
                                text = "↳ $setNote",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SportSessionDetailsSheetContent(
    entry: HistoryEntryItem.Sport,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session
    val def = SportDefinitions.of(session.sportType)
    val sportColor = Color(entry.colorHex)
    val muscles = if (session.manualMuscles.isNotEmpty()) {
        session.manualMuscles
    } else {
        def.primaryMuscles
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        size = FormCardSheetSize.MEDIUM,
        header = {
            FormSheetHeader(
                title = session.title.ifBlank { entry.sportLabelRu },
                subtitle = "${DateUtils.formatRussianFullDate(session.date)} · ${entry.sportLabelRu}",
                leadingAction = {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                            .background(sportColor.copy(alpha = 0.16f))
                            .border(1.dp, sportColor.copy(alpha = 0.45f), RoundedCornerShape(FormTokens.controlCornerRadius)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = statisticsSportTypeIcon(session.sportType),
                            contentDescription = null,
                            tint = sportColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                trailingActions = {
                    IconButton(onClick = onEdit) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Редактировать",
                            tint = colors.mintPrimary,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить",
                            tint = colors.danger,
                        )
                    }
                },
                onDismiss = onDismiss,
            )
        },
        footer = null,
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniMetricPill(
                    label = "Длительность",
                    value = "${entry.durationMinutesResolved} мин",
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Нагрузка",
                    value = "${entry.loadUnitsResolved} у.е.",
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Интенсивность",
                    value = session.rpe?.let { "RPE $it/10" } ?: session.intensity.labelRu(),
                    modifier = Modifier.weight(1f),
                )
            }

            if (muscles.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Задействованные мышцы",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = muscles.mapNotNull { MuscleDefinitions.ALL[it]?.nameRu }.joinToString(" · "),
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            session.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
                        .padding(12.dp),
                ) {
                    Text(
                        text = "Заметка",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = notes,
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }
        }
    }
}

