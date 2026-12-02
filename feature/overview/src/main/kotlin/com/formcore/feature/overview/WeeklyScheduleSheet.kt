package com.formcore.feature.overview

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormEmeraldSheetCard
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.DEFAULT_WEEKLY_SCHEDULE
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay
import java.util.UUID

@Composable
fun WeeklyScheduleSheetContent(
    initialSchedule: List<WeeklyScheduleDay>,
    onSave: (List<WeeklyScheduleDay>) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var schedule by remember(initialSchedule) {
        mutableStateOf(
            if (initialSchedule.size == 7) initialSchedule else DEFAULT_WEEKLY_SCHEDULE,
        )
    }
    var selectedDayIdx by remember { mutableIntStateOf(0) }
    val currentDay = schedule.getOrElse(selectedDayIdx) { DEFAULT_WEEKLY_SCHEDULE[0] }

    val totalWeeklyMinutes = schedule.sumOf { d -> d.activities.sumOf { it.durationMinutes.coerceAtLeast(0) } }
    val totalWeeklySessions = schedule.sumOf { it.activities.size }

    fun updateDayActivities(dayIdx: Int, transform: (List<DayActivityItem>) -> List<DayActivityItem>) {
        schedule = schedule.mapIndexed { idx, day ->
            if (idx == dayIdx) day.copy(activities = transform(day.activities)) else day
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.emeraldInset)
                        .border(1.dp, colors.emeraldBorder, RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Конструктор расписания",
                        color = colors.emeraldTextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Учёт силовой нагрузки, бокса, баскетбола и кардио",
                        color = colors.emeraldSubCaption,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    tint = colors.emeraldTextSecondary,
                )
            }
        }

        // Presets Toolbar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surfaceCard)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ГОТОВЫЕ ШАБЛОНЫ НЕДЕЛИ",
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    text = "Очистить неделю",
                    color = colors.danger,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            schedule = schedule.map { it.copy(activities = emptyList()) }
                        }
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetChip(
                    label = "3 Силовых + 3 Бокса",
                    icon = Icons.Rounded.SportsMma,
                    iconTint = sportTypeColor(SportType.BOXING),
                    onClick = { schedule = buildBoxAndIronPreset() },
                )
                PresetChip(
                    label = "Силовые + Баскетбол",
                    icon = Icons.Rounded.SportsBasketball,
                    iconTint = sportTypeColor(SportType.BASKETBALL),
                    onClick = { schedule = buildBasketAndIronPreset() },
                )
            }
        }

        // 7-Day Tabs (Пн..Вс) with sport indicator dots
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.canvasBg)
                .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            schedule.forEachIndexed { idx, day ->
                val isSelected = selectedDayIdx == idx
                val hasStrength = day.activities.any { it.sportType == SportType.STRENGTH }
                val hasBoxing = day.activities.any { it.sportType == SportType.BOXING }
                val hasBasketball = day.activities.any { it.sportType == SportType.BASKETBALL }
                val hasOther = day.activities.any {
                    it.sportType !in listOf(SportType.STRENGTH, SportType.BOXING, SportType.BASKETBALL, SportType.REST)
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(if (isSelected) colors.sportActionBg else Color.Transparent)
                        .border(
                            width = if (isSelected) 1.dp else 0.dp,
                            color = if (isSelected) colors.sportActionBorder else Color.Transparent,
                            shape = RoundedCornerShape(11.dp),
                        )
                        .clickable { selectedDayIdx = idx }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = day.dayName,
                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.height(6.dp),
                    ) {
                        if (hasStrength) Box(Modifier.size(5.dp).clip(CircleShape).background(colors.mintPrimary))
                        if (hasBoxing) Box(Modifier.size(5.dp).clip(CircleShape).background(sportTypeColor(SportType.BOXING)))
                        if (hasBasketball) Box(Modifier.size(5.dp).clip(CircleShape).background(sportTypeColor(SportType.BASKETBALL)))
                        if (hasOther) Box(Modifier.size(5.dp).clip(CircleShape).background(sportTypeColor(SportType.RUNNING)))
                        if (day.activities.isEmpty()) {
                            Box(Modifier.size(4.dp).clip(CircleShape).background(colors.borderElevated))
                        }
                    }
                }
            }
        }

        // Selected Day Content
        FormEmeraldSheetCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentDay.fullDayName,
                            color = colors.emeraldTextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (currentDay.activities.isEmpty()) {
                                "Нет запланированных занятий"
                            } else {
                                "Запланировано активностей: ${currentDay.activities.size}"
                            },
                            color = colors.emeraldSubCaption,
                            fontSize = 11.sp,
                        )
                    }

                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                updateDayActivities(selectedDayIdx) { list ->
                                    list + DayActivityItem(
                                        id = "act_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                                        sportType = SportType.BOXING,
                                        title = "Бокс: тренировка",
                                        startTime = "19:00",
                                        durationMinutes = 60,
                                        intensity = ActivityIntensity.HIGH,
                                        notes = null,
                                    )
                                }
                            },
                        shape = RoundedCornerShape(12.dp),
                        color = colors.sportActionBg,
                        border = BorderStroke(1.dp, colors.sportActionBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Добавить",
                                color = colors.mintPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                if (currentDay.activities.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.canvasBg)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "В этот день занятий не запланировано",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Добавьте силовую тренировку, бокс, баскетбол, бег или оставьте день для отдыха.",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        currentDay.activities.forEach { act ->
                            ScheduleActivityEditorCard(
                                activity = act,
                                onUpdate = { updated ->
                                    updateDayActivities(selectedDayIdx) { list ->
                                        list.map { if (it.id == act.id) updated else it }
                                    }
                                },
                                onDelete = {
                                    updateDayActivities(selectedDayIdx) { list ->
                                        list.filterNot { it.id == act.id }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        // Weekly Totals & Save/Cancel Footer
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Всего за неделю:",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
                Text(
                    text = "$totalWeeklySessions тренировок • ${totalWeeklyMinutes / 60} ч ${totalWeeklyMinutes % 60} мин",
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onDismiss),
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Отмена",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                FormPrimaryMintButton(
                    onClick = { onSave(schedule) },
                    modifier = Modifier.weight(1.4f),
                ) {
                    Text(
                        text = "Сохранить расписание",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ScheduleActivityEditorCard(
    activity: DayActivityItem,
    onUpdate: (DayActivityItem) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val sportDef = SportDefinitions.of(activity.sportType)
    var sportMenuOpen by remember { mutableStateOf(false) }
    var intensityMenuOpen by remember { mutableStateOf(false) }
    var durationInput by remember(activity.id, activity.durationMinutes) {
        mutableStateOf(activity.durationMinutes.toString())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.canvasBg)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Sport Selector + Delete
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = sportTypeIcon(activity.sportType),
                    contentDescription = null,
                    tint = sportTypeColor(activity.sportType),
                    modifier = Modifier.size(16.dp),
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { sportMenuOpen = true },
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderElevated),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = sportDef.nameRu,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = sportMenuOpen,
                    onDismissRequest = { sportMenuOpen = false },
                    containerColor = colors.surfaceCard,
                ) {
                    SportType.entries.forEach { sType ->
                        val sDef = SportDefinitions.of(sType)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = sDef.nameRu,
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = sportTypeIcon(sType),
                                    contentDescription = null,
                                    tint = sportTypeColor(sType),
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            onClick = {
                                sportMenuOpen = false
                                val shouldReplaceTitle = activity.title.isBlank() ||
                                    activity.title.contains("тренировка") ||
                                    activity.title.contains("занятие") ||
                                    activity.title.contains("Силовая") ||
                                    activity.title.contains("Бокс") ||
                                    activity.title.contains("Баскетбол")
                                val nextTitle = if (shouldReplaceTitle) "${sDef.nameRu}: занятие" else activity.title
                                onUpdate(activity.copy(sportType = sType, title = nextTitle))
                            },
                        )
                    }
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Удалить активность",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        // Title
        OutlinedTextField(
            value = activity.title,
            onValueChange = { onUpdate(activity.copy(title = it)) },
            label = { Text("Название занятия", fontSize = 10.sp) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.borderElevated,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedLabelColor = colors.mintPrimary,
                unfocusedLabelColor = colors.textSecondary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        // StartTime, Duration, Intensity
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = activity.startTime,
                onValueChange = { onUpdate(activity.copy(startTime = it)) },
                label = { Text("Время", fontSize = 10.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceCard,
                    unfocusedContainerColor = colors.surfaceCard,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.borderElevated,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    focusedLabelColor = colors.mintPrimary,
                    unfocusedLabelColor = colors.textSecondary,
                ),
                modifier = Modifier.weight(0.9f),
            )

            OutlinedTextField(
                value = durationInput,
                onValueChange = { next ->
                    if (next.length <= 3 && next.all { it.isDigit() }) {
                        durationInput = next
                        val parsed = next.toIntOrNull()?.coerceIn(0, 240)
                        if (parsed != null) {
                            onUpdate(activity.copy(durationMinutes = parsed))
                        }
                    }
                },
                label = { Text("Мин", fontSize = 10.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceCard,
                    unfocusedContainerColor = colors.surfaceCard,
                    focusedBorderColor = colors.mintPrimary,
                    unfocusedBorderColor = colors.borderElevated,
                    focusedTextColor = colors.textPrimary,
                    unfocusedTextColor = colors.textPrimary,
                    focusedLabelColor = colors.mintPrimary,
                    unfocusedLabelColor = colors.textSecondary,
                ),
                modifier = Modifier.weight(0.75f),
            )

            Box(modifier = Modifier.weight(1.25f)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { intensityMenuOpen = true },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderElevated),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (activity.intensity) {
                                ActivityIntensity.LOW -> "Лёгкая"
                                ActivityIntensity.MEDIUM -> "Средняя"
                                ActivityIntensity.HIGH -> "Высокая"
                            },
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = intensityMenuOpen,
                    onDismissRequest = { intensityMenuOpen = false },
                    containerColor = colors.surfaceCard,
                ) {
                    listOf(
                        ActivityIntensity.LOW to "Лёгкая",
                        ActivityIntensity.MEDIUM to "Средняя",
                        ActivityIntensity.HIGH to "Высокая",
                    ).forEach { (lvl, lbl) ->
                        DropdownMenuItem(
                            text = { Text(lbl, color = colors.textPrimary, fontSize = 13.sp) },
                            onClick = {
                                intensityMenuOpen = false
                                onUpdate(activity.copy(intensity = lvl))
                            },
                        )
                    }
                }
            }
        }

        // Muscle impact info
        if (sportDef.primaryMuscles.isNotEmpty()) {
            val primaryText = sportDef.primaryMuscles
                .map { MuscleNormalizer.displayNameRu(it) }
                .distinct()
                .joinToString(", ")
            val secondaryText = sportDef.secondaryMuscles
                .map { MuscleNormalizer.displayNameRu(it) }
                .distinct()
                .joinToString(", ")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceCard)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(10.dp))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(14.dp).padding(top = 1.dp),
                )
                Text(
                    text = buildString {
                        append("Анатомия: ")
                        append(primaryText)
                        append(" (основные)")
                        if (secondaryText.isNotBlank()) {
                            append(", ")
                            append(secondaryText)
                            append(" (вторичные)")
                        }
                    },
                    color = colors.textSecondary,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                )
            }
        }

        // Notes
        OutlinedTextField(
            value = activity.notes.orEmpty(),
            onValueChange = { next -> onUpdate(activity.copy(notes = next.takeIf { it.isNotBlank() })) },
            placeholder = { Text("Заметки: раунды, веса, экипировка...", fontSize = 11.sp, color = colors.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceCard,
                unfocusedContainerColor = colors.surfaceCard,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.borderSubtle,
                focusedTextColor = colors.textSecondary,
                unfocusedTextColor = colors.textSecondary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun buildBoxAndIronPreset(): List<WeeklyScheduleDay> = listOf(
    WeeklyScheduleDay(
        dayOfWeek = 0,
        dayName = "Пн",
        fullDayName = "Понедельник",
        activities = listOf(
            DayActivityItem(
                id = "act_box_0",
                sportType = SportType.STRENGTH,
                title = "Силовая: Push (Грудь, Плечи, Трицепс)",
                startTime = "18:30",
                durationMinutes = 60,
                intensity = ActivityIntensity.HIGH,
                notes = "Базовый силовой сплит",
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 1,
        dayName = "Вт",
        fullDayName = "Вторник",
        activities = listOf(
            DayActivityItem(
                id = "act_box_1",
                sportType = SportType.BOXING,
                title = "Бокс: Отработка ударов и челнок",
                startTime = "19:00",
                durationMinutes = 75,
                intensity = ActivityIntensity.HIGH,
                notes = "Мешок, лапы, скакалка",
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 2,
        dayName = "Ср",
        fullDayName = "Среда",
        activities = listOf(
            DayActivityItem(
                id = "act_box_2",
                sportType = SportType.STRENGTH,
                title = "Силовая: Pull (Спина, Дельты, Бицепс)",
                startTime = "18:30",
                durationMinutes = 60,
                intensity = ActivityIntensity.HIGH,
                notes = "Тяжёлые тяги и подтягивания",
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 3,
        dayName = "Чт",
        fullDayName = "Четверг",
        activities = listOf(
            DayActivityItem(
                id = "act_box_3",
                sportType = SportType.BOXING,
                title = "Бокс: Спарринги и защита",
                startTime = "19:00",
                durationMinutes = 60,
                intensity = ActivityIntensity.MEDIUM,
                notes = "Техника, работа в парах",
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 4,
        dayName = "Пт",
        fullDayName = "Пятница",
        activities = listOf(
            DayActivityItem(
                id = "act_box_4",
                sportType = SportType.STRENGTH,
                title = "Силовая: Legs & Core (Ноги и Пресс)",
                startTime = "18:30",
                durationMinutes = 65,
                intensity = ActivityIntensity.HIGH,
                notes = "Приседания, выпады, пресс",
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 5,
        dayName = "Сб",
        fullDayName = "Суббота",
        activities = listOf(
            DayActivityItem(
                id = "act_box_5",
                sportType = SportType.BOXING,
                title = "Бокс: Восстановительный кросс-раунд",
                startTime = "11:00",
                durationMinutes = 50,
                intensity = ActivityIntensity.MEDIUM,
                notes = "Бой с тенью, растяжка",
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 6,
        dayName = "Вс",
        fullDayName = "Воскресенье",
        activities = listOf(
            DayActivityItem(
                id = "act_box_6",
                sportType = SportType.REST,
                title = "День отдыха и суперкомпенсации",
                startTime = "10:00",
                durationMinutes = 30,
                intensity = ActivityIntensity.LOW,
                notes = "Восстановление",
            ),
        ),
    ),
)

private fun buildBasketAndIronPreset(): List<WeeklyScheduleDay> = listOf(
    WeeklyScheduleDay(
        dayOfWeek = 0,
        dayName = "Пн",
        fullDayName = "Понедельник",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_0",
                sportType = SportType.STRENGTH,
                title = "Силовая: Верх тела (Грудь и Спина)",
                startTime = "18:00",
                durationMinutes = 60,
                intensity = ActivityIntensity.HIGH,
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 1,
        dayName = "Вт",
        fullDayName = "Вторник",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_1",
                sportType = SportType.BASKETBALL,
                title = "Баскетбол: Тренировка бросков и дриблинга",
                startTime = "19:30",
                durationMinutes = 75,
                intensity = ActivityIntensity.MEDIUM,
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 2,
        dayName = "Ср",
        fullDayName = "Среда",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_2",
                sportType = SportType.STRENGTH,
                title = "Силовая: Низ тела (Ноги и Пресс)",
                startTime = "18:00",
                durationMinutes = 60,
                intensity = ActivityIntensity.HIGH,
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 3,
        dayName = "Чт",
        fullDayName = "Четверг",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_3",
                sportType = SportType.REST,
                title = "Отдых перед игрой",
                startTime = "20:00",
                durationMinutes = 0,
                intensity = ActivityIntensity.LOW,
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 4,
        dayName = "Пт",
        fullDayName = "Пятница",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_4",
                sportType = SportType.STRENGTH,
                title = "Силовая: Плечи и Руки",
                startTime = "18:00",
                durationMinutes = 55,
                intensity = ActivityIntensity.MEDIUM,
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 5,
        dayName = "Сб",
        fullDayName = "Суббота",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_5",
                sportType = SportType.BASKETBALL,
                title = "Баскетбол: Игра на счёт 5×5",
                startTime = "11:00",
                durationMinutes = 90,
                intensity = ActivityIntensity.HIGH,
            ),
        ),
    ),
    WeeklyScheduleDay(
        dayOfWeek = 6,
        dayName = "Вс",
        fullDayName = "Воскресенье",
        activities = listOf(
            DayActivityItem(
                id = "act_bsk_6",
                sportType = SportType.REST,
                title = "Восстановление",
                startTime = "12:00",
                durationMinutes = 0,
                intensity = ActivityIntensity.LOW,
            ),
        ),
    ),
)
