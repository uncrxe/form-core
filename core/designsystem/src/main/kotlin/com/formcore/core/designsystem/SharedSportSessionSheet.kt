package com.formcore.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.DateUtils
import com.formcore.core.model.ActivityIntensity
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportSession
import com.formcore.core.model.SportSessionStatus
import com.formcore.core.model.SportType
import java.time.LocalDate
import java.util.UUID

fun formSportTypeIcon(sportType: SportType): ImageVector = when (sportType) {
    SportType.STRENGTH -> Icons.Rounded.FitnessCenter
    SportType.BOXING -> Icons.Rounded.SportsMma
    SportType.BASKETBALL -> Icons.Rounded.SportsBasketball
    SportType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
    SportType.CYCLING -> Icons.AutoMirrored.Rounded.DirectionsBike
    SportType.SWIMMING -> Icons.Rounded.Pool
    SportType.REST -> Icons.Rounded.Bedtime
    SportType.OTHER_SPORT -> Icons.Rounded.Bolt
}

fun formSportTypeColor(sportType: SportType): Color =
    Color(SportDefinitions.of(sportType).colorHex)

fun formSportTypeShortLabelRu(sportType: SportType): String = when (sportType) {
    SportType.BOXING -> "Бокс"
    SportType.BASKETBALL -> "Баскетбол"
    SportType.RUNNING -> "Бег"
    SportType.CYCLING -> "Вело"
    SportType.SWIMMING -> "Плавание"
    SportType.STRENGTH -> "Силовая"
    SportType.OTHER_SPORT -> "Другой"
    SportType.REST -> "Отдых"
}

private val MODAL_SPORTS_ORDER: List<SportType> = listOf(
    SportType.BOXING,
    SportType.BASKETBALL,
    SportType.RUNNING,
    SportType.CYCLING,
    SportType.SWIMMING,
    SportType.STRENGTH,
    SportType.OTHER_SPORT,
    SportType.REST,
)

@Composable
fun SharedSportSessionSheetContent(
    initialSession: SportSession?,
    defaultDateIso: String,
    externalError: String?,
    onSave: (SportSession) -> Unit,
    onDelete: ((String) -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val resolvedDefaultDate = defaultDateIso.ifBlank { DateUtils.formatLocalIsoDate(LocalDate.now()) }

    var sportType by remember(initialSession?.id) {
        mutableStateOf(initialSession?.sportType ?: SportType.BOXING)
    }
    var title by remember(initialSession?.id) {
        mutableStateOf(
            initialSession?.title ?: "${SportDefinitions.of(SportType.BOXING).nameRu}: тренировка",
        )
    }
    var date by remember(initialSession?.id) {
        mutableStateOf(initialSession?.date ?: resolvedDefaultDate)
    }
    var startTime by remember(initialSession?.id) {
        mutableStateOf(initialSession?.startTime ?: "19:00")
    }
    var durationInput by remember(initialSession?.id) {
        mutableStateOf(
            (initialSession?.actualDurationMinutes ?: initialSession?.plannedDurationMinutes ?: 60).toString(),
        )
    }
    var intensity by remember(initialSession?.id) {
        mutableStateOf(initialSession?.intensity ?: ActivityIntensity.HIGH)
    }
    var rpe by remember(initialSession?.id) {
        mutableIntStateOf(
            initialSession?.rpe ?: CoreMath.mapLegacySportIntensityToRpe(initialSession?.intensity ?: ActivityIntensity.HIGH),
        )
    }
    var status by remember(initialSession?.id) {
        mutableStateOf(initialSession?.status ?: SportSessionStatus.COMPLETED)
    }
    var notes by remember(initialSession?.id) {
        mutableStateOf(initialSession?.notes.orEmpty())
    }
    var localError by remember(initialSession?.id) { mutableStateOf<String?>(null) }

    val durationMinutes = durationInput.trim().toIntOrNull()
    val sportLoadResult = if (durationMinutes != null) {
        CoreMath.calculateSportLoad(
            durationMinutes = durationMinutes,
            rpe = rpe,
            legacyIntensity = intensity,
        )
    } else {
        null
    }
    val sportDef = SportDefinitions.of(sportType)
    val effectiveError = localError ?: externalError

    FormCardSheet(
        onDismissRequest = onDismiss,
        size = FormCardSheetSize.MEDIUM,
        header = {
            FormSheetHeader(
                title = if (initialSession != null) "Запись спортивного занятия" else "Добавить занятие спортом",
                leadingIcon = formSportTypeIcon(sportType),
                leadingIconTint = formSportTypeColor(sportType),
                onDismiss = onDismiss,
            )
        },
        footer = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (initialSession != null && onDelete != null) {
                    Surface(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                            .clickable { onDelete(initialSession.id) },
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.inspectorSkippedBg,
                        border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Удалить запись",
                                tint = colors.danger,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                FormSecondaryButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "Отмена",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                FormPrimaryMintButton(
                    onClick = {
                        val trimmedTitle = title.trim()
                        if (trimmedTitle.isEmpty()) {
                            localError = "Укажите название активности."
                            return@FormPrimaryMintButton
                        }
                        val trimmedDate = date.trim()
                        if (!DateUtils.isValidIsoDateString(trimmedDate)) {
                            localError = "Укажите дату в формате ГГГГ-ММ-ДД."
                            return@FormPrimaryMintButton
                        }
                        val parsedDuration = durationInput.trim().toIntOrNull()
                        if (parsedDuration == null || parsedDuration !in 0..300) {
                            localError = "Длительность должна быть от 0 до 300 минут."
                            return@FormPrimaryMintButton
                        }
                        val loadRes = CoreMath.calculateSportLoad(
                            durationMinutes = parsedDuration,
                            rpe = rpe,
                            legacyIntensity = intensity,
                        )
                        if (!loadRes.isValid) {
                            localError = loadRes.error ?: "Проверьте корректность длительности и RPE (1–10)."
                            return@FormPrimaryMintButton
                        }

                        val sessionToSave = SportSession(
                            id = initialSession?.id ?: "sport_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                            sportType = sportType,
                            title = trimmedTitle,
                            date = trimmedDate,
                            startTime = startTime.trim().ifEmpty { null },
                            plannedDurationMinutes = parsedDuration,
                            actualDurationMinutes = if (status == SportSessionStatus.COMPLETED) parsedDuration else null,
                            intensity = intensity,
                            rpe = loadRes.usedRpe ?: rpe,
                            status = status,
                            notes = notes.trim().takeIf { it.isNotEmpty() },
                            loadScore = loadRes.loadUnits,
                            strengthSessionId = initialSession?.strengthSessionId,
                            completedAt = if (status == SportSessionStatus.COMPLETED) {
                                initialSession?.completedAt ?: System.currentTimeMillis()
                            } else {
                                null
                            },
                        )
                        onSave(sessionToSave)
                    },
                    modifier = Modifier.weight(1.35f),
                ) {
                    Text(
                        text = if (initialSession != null) "Сохранить" else "Записать",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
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
            verticalArrangement = Arrangement.spacedBy(FormTokens.sectionSpacing),
        ) {
            FormSection(title = "Вид спорта") {
                MODAL_SPORTS_ORDER.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowItems.forEach { itemType ->
                            val selected = sportType == itemType
                            val itemTint = formSportTypeColor(itemType)
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = FormTokens.tileMinHeight)
                                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                    .clickable {
                                        sportType = itemType
                                        localError = null
                                        val def = SportDefinitions.of(itemType)
                                        title = "${def.nameRu}: тренировка"
                                    },
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                color = if (selected) colors.inspectorCompletedBg else colors.surfaceElevated,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (selected) colors.mintPrimary else colors.borderSubtle,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = formSportTypeIcon(itemType),
                                        contentDescription = null,
                                        tint = if (selected) colors.mintPrimary else itemTint,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = formSportTypeShortLabelRu(itemType),
                                        color = if (selected) colors.mintPrimary else colors.textSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            FormSheetTextField(
                value = title,
                onValueChange = {
                    title = it
                    localError = null
                },
                label = "Название активности",
                placeholder = "Например: Бокс: работа на лапах и спарринг",
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSheetTextField(
                    value = date,
                    onValueChange = {
                        date = it
                        localError = null
                    },
                    label = "Дата (ГГГГ-ММ-ДД)",
                    placeholder = "2026-11-25",
                    modifier = Modifier.weight(1.25f),
                )
                FormSheetTextField(
                    value = startTime,
                    onValueChange = { startTime = it },
                    label = "Время начала",
                    placeholder = "19:00",
                    modifier = Modifier.weight(0.75f),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing)) {
                FormSheetTextField(
                    value = durationInput,
                    onValueChange = { next ->
                        if (next.length <= 3 && next.all { it.isDigit() }) {
                            durationInput = next
                            localError = null
                        }
                    },
                    label = "Длительность (минут, 0–300)",
                    placeholder = "60",
                    keyboardType = KeyboardType.Number,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(30, 45, 60, 75, 90).forEach { preset ->
                        FormChoiceChip(
                            label = "$preset м",
                            selected = durationMinutes == preset,
                            onClick = {
                                durationInput = preset.toString()
                                localError = null
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            FormSection(title = "Интенсивность") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(
                        Triple(ActivityIntensity.LOW, "Лёгкая (4)", colors.mintPrimary),
                        Triple(ActivityIntensity.MEDIUM, "Средняя (6)", colors.warning),
                        Triple(ActivityIntensity.HIGH, "Высокая (8)", colors.danger),
                    ).forEach { (itemIntensity, label, accent) ->
                        FormTile(
                            label = label,
                            selected = intensity == itemIntensity,
                            accentColor = accent,
                            onClick = {
                                intensity = itemIntensity
                                rpe = CoreMath.mapLegacySportIntensityToRpe(itemIntensity)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Тяжесть (RPE 1–10)",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.textPrimary,
                            )
                            Text(
                                text = "Нагрузка = длительность × RPE",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SharedSportStepButton(
                                icon = Icons.Rounded.Remove,
                                contentDescription = "Уменьшить RPE",
                                onClick = { rpe = (rpe - 1).coerceAtLeast(1) },
                            )
                            Box(
                                modifier = Modifier.width(28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                AnimatedCountText(
                                    value = rpe,
                                    color = colors.mintPrimary,
                                    style = TabularMetricStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.ExtraBold),
                                )
                            }
                            SharedSportStepButton(
                                icon = Icons.Rounded.Add,
                                contentDescription = "Увеличить RPE",
                                onClick = { rpe = (rpe + 1).coerceAtMost(10) },
                            )
                        }
                    }

                    Slider(
                        value = rpe.toFloat(),
                        onValueChange = { rpe = it.toInt().coerceIn(1, 10) },
                        valueRange = 1f..10f,
                        steps = 8,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.mintPrimary,
                            activeTrackColor = colors.mintPrimary,
                            inactiveTrackColor = colors.surfaceCard,
                        ),
                    )
                }
            }

            FormSection(title = "Статус выполнения") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SharedSportStatusChip(
                        label = "Выполнено",
                        icon = Icons.Rounded.Check,
                        selected = status == SportSessionStatus.COMPLETED,
                        accent = colors.mintPrimary,
                        modifier = Modifier.weight(1f),
                        onClick = { status = SportSessionStatus.COMPLETED },
                    )
                    SharedSportStatusChip(
                        label = "План",
                        icon = Icons.Rounded.Schedule,
                        selected = status == SportSessionStatus.PLANNED,
                        accent = colors.mintSoft,
                        modifier = Modifier.weight(1f),
                        onClick = { status = SportSessionStatus.PLANNED },
                    )
                    SharedSportStatusChip(
                        label = "Пропуск",
                        icon = Icons.Rounded.Close,
                        selected = status == SportSessionStatus.SKIPPED,
                        accent = colors.danger,
                        modifier = Modifier.weight(1f),
                        onClick = { status = SportSessionStatus.SKIPPED },
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.controlCornerRadius))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Расчётная нагрузка (${sportDef.nameRu}):",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (sportLoadResult != null && sportLoadResult.isValid && durationMinutes in 0..300) {
                    AnimatedCountText(
                        value = sportLoadResult.loadUnits,
                        suffix = " у.е.",
                        color = colors.mintPrimary,
                        style = TabularMetricStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                    )
                } else {
                    Text(
                        text = "некорректно",
                        color = colors.danger,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            effectiveError?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .background(colors.inspectorSkippedBg)
                        .border(1.dp, colors.inspectorSkippedBorder, RoundedCornerShape(FormTokens.controlCornerRadius))
                        .padding(10.dp),
                ) {
                    Text(
                        text = msg,
                        color = colors.inspectorSkippedText,
                        fontSize = 12.sp,
                    )
                }
            }

            FormSheetTextField(
                value = notes,
                onValueChange = { notes = it },
                label = "Заметки и самочувствие",
                placeholder = "Например: отличная скорость в 5 раунде, плечи забились к концу",
                singleLine = false,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun SharedSportStepButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.chipCornerRadius),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = colors.textPrimary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun SharedSportStatusChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val container = when {
        selected && accent == colors.danger -> colors.inspectorSkippedBg
        selected -> colors.inspectorCompletedBg
        else -> colors.surfaceElevated
    }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = FormTokens.tileMinHeight)
            .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
        color = container,
        border = BorderStroke(1.dp, if (selected) accent else colors.borderSubtle),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) accent else colors.textSecondary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                color = if (selected) accent else colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
