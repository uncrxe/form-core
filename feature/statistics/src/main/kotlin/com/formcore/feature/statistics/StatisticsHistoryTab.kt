package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.DateUtils
import com.formcore.core.domain.HistoryActivityFilter
import com.formcore.core.domain.HistoryEntryItem
import com.formcore.core.domain.HistorySortOrder
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType

@Composable
internal fun HistorySubTabContent(
    state: StatisticsUiState,
    onUpdateSearch: (String) -> Unit,
    onSelectHistoryPeriod: (StatisticsPeriod) -> Unit,
    onSelectActivityFilter: (HistoryActivityFilter) -> Unit,
    onSelectSportType: (SportType?) -> Unit,
    onSelectSortOrder: (HistorySortOrder) -> Unit,
    onResetFilters: () -> Unit,
    onInspectStrength: (String) -> Unit,
    onInspectSport: (String) -> Unit,
    onEditStrength: (com.formcore.core.model.WorkoutSession) -> Unit,
    onEditSport: (com.formcore.core.model.SportSession) -> Unit,
    onRepeatStrength: (com.formcore.core.model.WorkoutSession) -> Unit = {},
    onRequestDelete: (HistoryEntryItem) -> Unit,
) {
    val colors = FormTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = formBottomNavContentPadding()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Search + Filters Card
        item(key = "history_filters", contentType = "history_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Search Bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.historySearchQuery.isEmpty()) {
                                Text(
                                    text = "Поиск по названию, программе, упражнению...",
                                    color = colors.textSecondary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            BasicTextField(
                                value = state.historySearchQuery,
                                onValueChange = onUpdateSearch,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                cursorBrush = SolidColor(colors.mintPrimary),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (state.historySearchQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить поиск",
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onUpdateSearch("") },
                            )
                        }
                    }
                }

                // Period Filter Pills
                PeriodSelectorRow(
                    selected = state.historyPeriod,
                    onSelect = onSelectHistoryPeriod,
                )

                // Activity Filter + Sort Order Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .preventParentHorizontalSwipe()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HistoryActivityFilter.entries.forEach { filter ->
                        val isSelected = filter == state.historyActivityFilter
                        FilterChipPill(
                            text = filter.labelRu,
                            selected = isSelected,
                            onClick = { onSelectActivityFilter(filter) },
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )

                    HistorySortOrder.entries.forEach { sortOrder ->
                        val isSelected = sortOrder == state.historySortOrder
                        FilterChipPill(
                            text = sortOrder.labelRu,
                            selected = isSelected,
                            onClick = { onSelectSortOrder(sortOrder) },
                        )
                    }
                }

                // Specific Sport Type Filter Chips
                if (state.historyActivityFilter != HistoryActivityFilter.STRENGTH &&
                    state.availableSportTypesInHistory.isNotEmpty()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .preventParentHorizontalSwipe()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        state.availableSportTypesInHistory.forEach { sportType ->
                            val isSelected = state.historySportTypeFilter == sportType
                            val def = SportDefinitions.of(sportType)
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable { onSelectSportType(sportType) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = statisticsSportTypeIcon(sportType),
                                        contentDescription = null,
                                        tint = Color(def.colorHex),
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = def.nameRu,
                                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }

                // Count + Reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Найдено записей: ${state.historyEntries.size}",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        style = TabularMetricStyle,
                    )
                    if (state.hasActiveHistoryFilters) {
                        Text(
                            text = "Сбросить фильтры",
                            color = colors.mintPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onResetFilters() },
                        )
                    }
                }
            }
        }

        if (state.historyEntries.isEmpty()) {
            item(key = "history_empty", contentType = "history_empty") {
                FormSurfaceCard(contentPadding = 22.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                        Text(
                            text = if (state.hasAnyCompletedData) {
                                "По выбранным фильтрам ничего не найдено"
                            } else {
                                "История тренировок пока пуста"
                            },
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (state.hasAnyCompletedData) {
                                "Измените период, тип активности или поисковый запрос."
                            } else {
                                "Завершённые силовые и спортивные тренировки появятся здесь автоматически."
                            },
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                        )
                        if (state.hasActiveHistoryFilters) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Сбросить фильтры",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onResetFilters() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        } else {
            items(
                items = state.historyEntries,
                key = { it.id },
                contentType = { entry ->
                    when (entry) {
                        is HistoryEntryItem.Strength -> "history_strength_card"
                        is HistoryEntryItem.Sport -> "history_sport_card"
                    }
                },
            ) { entry ->
                when (entry) {
                    is HistoryEntryItem.Strength -> StrengthHistoryCard(
                        entry = entry,
                        onOpenDetails = { onInspectStrength(entry.session.id) },
                        onRepeat = { onRepeatStrength(entry.session) },
                        onEdit = { onEditStrength(entry.session) },
                        onDelete = { onRequestDelete(entry) },
                    )
                    is HistoryEntryItem.Sport -> SportHistoryCard(
                        entry = entry,
                        onOpenDetails = { onInspectSport(entry.session.id) },
                        onEdit = { onEditSport(entry.session) },
                        onDelete = { onRequestDelete(entry) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (selected) colors.inspectorCompletedBg else colors.surfaceCard,
        border = BorderStroke(1.dp, if (selected) colors.mintGlowBorder else colors.borderSubtle),
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = text,
            color = if (selected) colors.mintPrimary else colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun StrengthHistoryCard(
    entry: HistoryEntryItem.Strength,
    onOpenDetails: () -> Unit,
    onRepeat: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session

    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenDetails() },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Duration Squircle
            Column(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.inspectorCompletedBg)
                    .border(1.dp, colors.inspectorCompletedBorder, RoundedCornerShape(14.dp)),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = entry.durationMinutesResolved.toString(),
                    color = colors.mintPrimary,
                    fontSize = 16.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Black),
                )
                Text(
                    text = "мин",
                    color = colors.mintPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = session.name.ifBlank { "Силовая тренировка" },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Редактировать тренировку",
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить тренировку",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Text(
                    text = buildString {
                        append(DateUtils.formatRussianFullDate(session.date))
                        if (!session.programName.isNullOrBlank()) {
                            append(" · ")
                            append(session.programName)
                        }
                    },
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                // Metrics strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${formatIntegerRu(entry.computedVolumeKg)} кг",
                        color = colors.mintPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${entry.computedSetsCount} подх.",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                    Text(
                        text = "${entry.computedRepsCount} повт.",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                }

                // Badges: PR / Wellbeing / RPE
                if (session.personalRecords.isNotEmpty() || session.postWorkoutWellbeing != null || session.sessionRpe != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (session.personalRecords.isNotEmpty()) {
                            SmallInfoTag(
                                text = "PR: ${session.personalRecords.size}",
                                bg = colors.sportActionBg,
                                border = colors.sportActionBorder,
                                fg = colors.mintPrimary,
                            )
                        }
                        session.postWorkoutWellbeing?.let { score ->
                            val lbl = POST_WORKOUT_WELLBEING_LABELS[score] ?: "$score/5"
                            SmallInfoTag(
                                text = "Самочувствие: $score/5 ($lbl)",
                                bg = colors.surfaceElevated,
                                border = colors.borderSubtle,
                                fg = colors.textBodyAlt,
                            )
                        }
                        session.sessionRpe?.let { rpe ->
                            SmallInfoTag(
                                text = "RPE $rpe",
                                bg = colors.surfaceElevated,
                                border = colors.borderSubtle,
                                fg = colors.textSecondary,
                            )
                        }
                    }
                }

                // Repeat past workout action
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Surface(
                        onClick = onRepeat,
                        shape = RoundedCornerShape(10.dp),
                        color = colors.inspectorCompletedBg,
                        border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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

@Composable
private fun SportHistoryCard(
    entry: HistoryEntryItem.Sport,
    onOpenDetails: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = entry.session
    val sportColor = Color(entry.colorHex)

    FormSurfaceCard(
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable { onOpenDetails() },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(sportColor.copy(alpha = 0.16f))
                    .border(1.dp, sportColor.copy(alpha = 0.45f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = statisticsSportTypeIcon(session.sportType),
                    contentDescription = null,
                    tint = sportColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = session.title.ifBlank { entry.sportLabelRu },
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Редактировать активность",
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить активность",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Text(
                    text = "${DateUtils.formatRussianFullDate(session.date)} · ${entry.sportLabelRu}",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "${entry.durationMinutesResolved} мин",
                        color = sportColor,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "${entry.loadUnitsResolved} у.е.",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle.copy(fontWeight = FontWeight.SemiBold),
                    )
                    Text(
                        text = session.rpe?.let { "RPE $it" } ?: session.intensity.labelRu(),
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        style = TabularMetricStyle,
                    )
                }
            }
        }
    }
}

