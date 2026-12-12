package com.formcore.feature.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.UnfoldMore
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.DayActivityItem
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType
import com.formcore.core.model.WeeklyScheduleDay

@Composable
internal fun ScheduleActivityEditorCard(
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
            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
            .background(colors.surfaceCard)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surfaceElevated)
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
                    color = colors.surfaceElevated,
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
                            imageVector = Icons.Rounded.UnfoldMore,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = sportMenuOpen,
                    onDismissRequest = { sportMenuOpen = false },
                    containerColor = colors.surfaceElevated,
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

        OutlinedTextField(
            value = activity.title,
            onValueChange = { onUpdate(activity.copy(title = it)) },
            label = { Text("Название занятия", fontSize = 10.sp) },
            singleLine = true,
            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceElevated,
                unfocusedContainerColor = colors.surfaceElevated,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.borderElevated,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                focusedLabelColor = colors.mintPrimary,
                unfocusedLabelColor = colors.textSecondary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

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
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceElevated,
                    unfocusedContainerColor = colors.surfaceElevated,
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
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceElevated,
                    unfocusedContainerColor = colors.surfaceElevated,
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
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .clickable { intensityMenuOpen = true },
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.surfaceElevated,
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
                            imageVector = Icons.Rounded.UnfoldMore,
                            contentDescription = null,
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                DropdownMenu(
                    expanded = intensityMenuOpen,
                    onDismissRequest = { intensityMenuOpen = false },
                    containerColor = colors.surfaceElevated,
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
                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.chipCornerRadius))
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier
                        .size(14.dp)
                        .padding(top = 1.dp),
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

        OutlinedTextField(
            value = activity.notes.orEmpty(),
            onValueChange = { next -> onUpdate(activity.copy(notes = next.takeIf { it.isNotBlank() })) },
            placeholder = { Text("Заметки: раунды, веса, экипировка...", fontSize = 11.sp, color = colors.textSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceElevated,
                unfocusedContainerColor = colors.surfaceElevated,
                focusedBorderColor = colors.mintPrimary,
                unfocusedBorderColor = colors.borderSubtle,
                focusedTextColor = colors.textSecondary,
                unfocusedTextColor = colors.textSecondary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

internal fun buildBoxAndIronPreset(): List<WeeklyScheduleDay> = listOf(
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

internal fun buildBasketAndIronPreset(): List<WeeklyScheduleDay> = listOf(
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
