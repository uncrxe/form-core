package com.formcore.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.RefreshRateCapabilities
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.domain.StorageHealthSummary
import com.formcore.core.model.AccentColorMode
import com.formcore.core.model.AnimationMode
import com.formcore.core.model.AppSettings
import com.formcore.core.model.TextSizeMode
import com.formcore.core.model.ThemeMode
import com.formcore.core.model.WeightUnit
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsAppearanceSection(
    settings: AppSettings,
    refreshCapabilities: RefreshRateCapabilities,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    val colors = FormTheme.colors
    FormSection(title = "Интерфейс и оформление") {
        Surface(
            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Тема интерфейса",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            ThemeMode.DARK to "Тёмная",
                            ThemeMode.LIGHT to "Светлая",
                            ThemeMode.SYSTEM to "Авто",
                        ).forEach { (mode, label) ->
                            FormChoiceChip(
                                label = label,
                                selected = settings.theme == mode,
                                onClick = { onUpdateSettings { it.copy(theme = mode) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Акцентный цвет",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            Triple(AccentColorMode.EMERALD, "Изумруд", Color(0xFF10B981)),
                            Triple(AccentColorMode.MINT, "Мята", Color(0xFF2DD4BF)),
                            Triple(AccentColorMode.AMBER, "Янтарь", Color(0xFFF59E0B)),
                        ).forEach { (accentMode, label, dotColor) ->
                            val isSelected = settings.accentColor == accentMode
                            Surface(
                                onClick = { onUpdateSettings { it.copy(accentColor = accentMode) } },
                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceCard,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) colors.mintPrimary else colors.borderSubtle,
                                ),
                                modifier = Modifier.weight(1f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextFields,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Размер шрифта",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            TextSizeMode.COMPACT to "Комп.",
                            TextSizeMode.NORMAL to "Станд.",
                            TextSizeMode.LARGE to "Крупн.",
                        ).forEach { (sizeMode, label) ->
                            FormChoiceChip(
                                label = label,
                                selected = settings.textSize == sizeMode,
                                onClick = { onUpdateSettings { it.copy(textSize = sizeMode) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Анимации",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            AnimationMode.FULL to "Полные",
                            AnimationMode.REDUCED to "Упрощ.",
                            AnimationMode.OFF to "Выкл.",
                        ).forEach { (animMode, label) ->
                            FormChoiceChip(
                                label = label,
                                selected = settings.animationMode == animMode,
                                onClick = {
                                    onUpdateSettings {
                                        it.copy(
                                            animationMode = animMode,
                                            reducedMotion = animMode != AnimationMode.FULL,
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    Text(
                        text = when (settings.animationMode) {
                            AnimationMode.FULL -> "Все переходы, плавные графики и микроанимации"
                            AnimationMode.REDUCED -> "Базовые переходы и нажатия без волн и задержек"
                            AnimationMode.OFF -> "Анимации отключены (мгновенные переключения)"
                        },
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    )
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Частота обновления экрана",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (!refreshCapabilities.isMultiRefreshRateSupported) {
                        val onlyHz = refreshCapabilities.supportedRatesHz.firstOrNull() ?: 60
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FormChoiceChip(
                                label = "Авто ($onlyHz Гц)",
                                selected = true,
                                enabled = false,
                                onClick = {},
                            )
                        }
                        Text(
                            text = "Устройство поддерживает только $onlyHz Гц",
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    } else {
                        val effectiveSelectedHz = if (refreshCapabilities.supportsHz(settings.refreshRateHz)) {
                            settings.refreshRateHz
                        } else {
                            0
                        }
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            FormChoiceChip(
                                label = "Авто",
                                selected = effectiveSelectedHz == 0,
                                onClick = { onUpdateSettings { it.copy(refreshRateHz = 0) } },
                            )
                            refreshCapabilities.supportedRatesHz.forEach { hz ->
                                FormChoiceChip(
                                    label = "$hz Гц",
                                    selected = effectiveSelectedHz == hz,
                                    onClick = { onUpdateSettings { it.copy(refreshRateHz = hz) } },
                                )
                            }
                        }
                    }

                    Text(
                        text = "Система может ограничить частоту в режиме энергосбережения",
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingsWorkoutSection(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
    val colors = FormTheme.colors
    FormSection(title = "Параметры тренировок") {
        Surface(
            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "Единица веса",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            WeightUnit.KG to "Килограммы (кг)",
                            WeightUnit.LBS to "Фунты (lbs)",
                        ).forEach { (unitOption, label) ->
                            FormChoiceChip(
                                label = label,
                                selected = settings.weightUnit == unitOption,
                                onClick = { onUpdateSettings { it.copy(weightUnit = unitOption) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Шаг прогрессии (базовые)",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(1.25 to "1.25 кг", 2.5 to "2.5 кг", 5.0 to "5 кг").forEach { (stepVal, label) ->
                            FormChoiceChip(
                                label = label,
                                selected = kotlin.math.abs(settings.compoundWeightStepKg - stepVal) < 0.01,
                                onClick = { onUpdateSettings { it.copy(compoundWeightStepKg = stepVal) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Шаг прогрессии (изоляция)",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(0.5 to "0.5 кг", 1.0 to "1 кг", 1.25 to "1.25 кг", 2.5 to "2.5 кг").forEach { (stepVal, label) ->
                            FormChoiceChip(
                                label = label,
                                selected = kotlin.math.abs(settings.isolationWeightStepKg - stepVal) < 0.01,
                                onClick = { onUpdateSettings { it.copy(isolationWeightStepKg = stepVal) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.borderSubtle)

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(18.dp),
                            )
                            Column {
                                Text(
                                    text = "Отдых по умолчанию",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Таймер между подходами",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        Text(
                            text = "${settings.defaultRestSeconds} с",
                            color = colors.mintPrimary,
                            style = TabularMetricStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Slider(
                        value = settings.defaultRestSeconds.toFloat().coerceIn(30f, 180f),
                        onValueChange = { raw ->
                            val snapped = ((raw / 15f).roundToInt() * 15).coerceIn(30, 180)
                            onUpdateSettings { it.copy(defaultRestSeconds = snapped) }
                        },
                        valueRange = 30f..180f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = colors.mintPrimary,
                            activeTrackColor = colors.mintPrimary,
                            inactiveTrackColor = colors.borderElevated,
                        ),
                    )
                }

                HorizontalDivider(color = colors.borderSubtle)

                SettingSwitchRow(
                    icon = Icons.Rounded.CheckCircle,
                    title = "Автопереход к подходу",
                    subtitle = "Фокус на следующем подходе",
                    checked = settings.autoAdvanceSet,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(autoAdvanceSet = checked) }
                    },
                )

                HorizontalDivider(color = colors.borderSubtle)

                SettingSwitchRow(
                    icon = Icons.Rounded.Vibration,
                    title = "Вибрация таймера",
                    subtitle = "Тактильный сигнал окончания отдыха",
                    checked = settings.vibrateOnTimerEnd,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(vibrateOnTimerEnd = checked) }
                    },
                )

                HorizontalDivider(color = colors.borderSubtle)

                SettingSwitchRow(
                    icon = Icons.Rounded.VolumeUp,
                    title = "Звук таймера",
                    subtitle = "Звуковой сигнал окончания отдыха",
                    checked = settings.soundOnTimerEnd,
                    onCheckedChange = { checked ->
                        onUpdateSettings { it.copy(soundOnTimerEnd = checked) }
                    },
                )
            }
        }
    }
}

@Composable
internal fun SettingsDataManagementSection(
    storageHealth: StorageHealthSummary,
    isBackupBusy: Boolean,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onImportExternalCsv: () -> Unit = {},
    onRequestReopenOnboarding: () -> Unit = {},
    onRequestReset: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSection(title = "Управление данными и диагностика") {
        Surface(
            shape = RoundedCornerShape(FormTokens.cardCornerRadius),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = colors.mintPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                    Column {
                        Text(
                            text = "Локальное хранилище Room (v${storageHealth.schemaVersion})",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Данные хранятся локально на вашем устройстве",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        HealthStatCol("Тренировок", storageHealth.workoutSessionsCount, Modifier.weight(1f))
                        HealthStatCol("Программ", storageHealth.programsCount, Modifier.weight(1f))
                        HealthStatCol("Спорт", storageHealth.sportSessionsCount, Modifier.weight(1f))
                        HealthStatCol("Замеров", storageHealth.bodyMeasurementsCount, Modifier.weight(1f))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        onClick = onExportBackup,
                        enabled = !isBackupBusy,
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.borderElevated),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_export_backup_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 11.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Upload,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Экспорт JSON",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        onClick = onImportBackup,
                        enabled = !isBackupBusy,
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.surfaceCard,
                        border = BorderStroke(1.dp, colors.borderElevated),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_import_backup_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 11.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Импорт JSON",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Surface(
                    onClick = onImportExternalCsv,
                    enabled = !isBackupBusy,
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_import_csv_btn"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 11.dp, horizontal = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Импорт из другого приложения",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Text(
                    text = "Поддерживаются выгрузки CSV из Strong и Hevy. Авто-копия БД сохраняется локально. Экспорт в JSON включает SHA-256 контроль целостности.",
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )

                Surface(
                    onClick = onRequestReopenOnboarding,
                    enabled = !isBackupBusy,
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_reopen_onboarding_btn"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Пройти настройку заново",
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Surface(
                    onClick = onRequestReset,
                    enabled = !isBackupBusy,
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.inspectorSkippedBg,
                    border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            tint = colors.inspectorSkippedText,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Сбросить все данные",
                            color = colors.inspectorSkippedText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
