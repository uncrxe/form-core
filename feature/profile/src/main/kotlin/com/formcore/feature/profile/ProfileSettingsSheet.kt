package com.formcore.feature.profile

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTile
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.domain.StorageHealthSummary
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.getRefreshRateCapabilities
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ReminderScheduleCalculator
import com.formcore.core.model.AppSettings

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    searchQuery: String,
    storageHealth: StorageHealthSummary,
    isBackupBusy: Boolean = false,
    onSearchChange: (String) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onImportExternalCsv: () -> Unit = {},
    onRequestReopenOnboarding: () -> Unit = {},
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun checkPostPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    var hasPostPermission by remember { mutableStateOf(checkPostPermission()) }
    var osNotificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var refreshCapabilities by remember {
        mutableStateOf(context.getRefreshRateCapabilities())
    }
    var showCustomTimeDialog by remember { mutableStateOf(false) }

    LaunchedEffect(settings.refreshRateHz, refreshCapabilities) {
        if (settings.refreshRateHz != 0 &&
            refreshCapabilities.supportedRatesHz.isNotEmpty() &&
            !refreshCapabilities.supportsHz(settings.refreshRateHz)
        ) {
            onUpdateSettings { it.copy(refreshRateHz = 0) }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPostPermission = checkPostPermission()
                osNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                refreshCapabilities = context.getRefreshRateCapabilities()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPostPermission = granted
        osNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Настройки",
        subtitle = "form core · Native Android",
        leadingIcon = Icons.Rounded.Tune,
        size = FormCardSheetSize.LARGE,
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            FormSheetTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = "Поиск в настройках...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )

            // 1. Interface, Theme & Accent
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "интерфейс", "оформление", "тема", "тёмная", "светлая", "акцент", "цвет",
                    "изумруд", "мята", "янтарь", "размер шрифта", "шрифт", "текст", "движение", "анимация",
                    "частота", "гц", "hz", "экран", "обновление", "герцовка", "плавность", "энергосбережение",
                )
            ) {
                SettingsAppearanceSection(
                    settings = settings,
                    refreshCapabilities = refreshCapabilities,
                    onUpdateSettings = onUpdateSettings,
                )
            }

            // 2. Workout settings
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "тренировки", "параметры", "вес", "отдых", "таймер", "подход", "вибрация", "звук",
                    "прогрессия", "шаг", "базовые", "изоляция",
                )
            ) {
                SettingsWorkoutSection(
                    settings = settings,
                    onUpdateSettings = onUpdateSettings,
                )
            }

            // 3. Notifications
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "уведомления", "напоминания", "время", "силовые", "спорт", "расписание",
                )
            ) {
                FormSection(title = "Уведомления") {
                    Surface(
                        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SettingSwitchRow(
                                icon = Icons.Rounded.Notifications,
                                title = "Напоминания о тренировках",
                                subtitle = "Локальные напоминания по расписанию",
                                checked = settings.notificationsEnabled,
                                onCheckedChange = { checked ->
                                    onUpdateSettings { it.copy(notificationsEnabled = checked) }
                                    if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasPostPermission) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                            )

                            if (settings.notificationsEnabled && (!hasPostPermission || !osNotificationsEnabled)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.warning.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = colors.warning,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = if (!hasPostPermission) {
                                                "Разрешите отправку уведомлений для получения напоминаний."
                                            } else {
                                                "Уведомления для приложения отключены в системных настройках."
                                            },
                                            color = colors.textPrimary,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(
                                            onClick = {
                                                if (!hasPostPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                } else {
                                                    runCatching {
                                                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        }
                                                        context.startActivity(intent)
                                                    }
                                                }
                                            },
                                        ) {
                                            Text(
                                                text = if (!hasPostPermission) "Разрешить" else "Настройки",
                                                color = colors.mintPrimary,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = settings.notificationsEnabled) {
                                val presetTimes = listOf("09:00", "13:00", "18:00", "20:00")
                                val isCustomTime = settings.reminderTime !in presetTimes
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    HorizontalDivider(color = colors.borderSubtle)
                                    SettingSwitchRow(
                                        icon = Icons.Rounded.FitnessCenter,
                                        title = "Силовые тренировки",
                                        subtitle = "Напоминать о силовых сессиях из расписания",
                                        checked = settings.workoutReminders,
                                        onCheckedChange = { checked ->
                                            onUpdateSettings { it.copy(workoutReminders = checked) }
                                        },
                                    )
                                    HorizontalDivider(color = colors.borderSubtle)
                                    SettingSwitchRow(
                                        icon = Icons.Rounded.DirectionsRun,
                                        title = "Спорт и расписание",
                                        subtitle = "Напоминать о кардио и спортивных занятиях",
                                        checked = settings.scheduledActivityReminders,
                                        onCheckedChange = { checked ->
                                            onUpdateSettings { it.copy(scheduledActivityReminders = checked) }
                                        },
                                    )
                                    HorizontalDivider(color = colors.borderSubtle)
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = colors.mintPrimary,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Время напоминания",
                                                color = colors.textPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            presetTimes.forEach { preset ->
                                                FormChoiceChip(
                                                    label = preset,
                                                    selected = settings.reminderTime == preset,
                                                    onClick = {
                                                        onUpdateSettings { it.copy(reminderTime = preset) }
                                                    },
                                                )
                                            }
                                            FormChoiceChip(
                                                label = if (isCustomTime) "${settings.reminderTime} (своё)" else "Другое...",
                                                selected = isCustomTime,
                                                onClick = { showCustomTimeDialog = true },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showCustomTimeDialog) {
                val parsed = remember(settings.reminderTime) {
                    ReminderScheduleCalculator.parseReminderTime(settings.reminderTime)
                }
                var hour by remember(settings.reminderTime) { mutableIntStateOf(parsed.hour) }
                var minute by remember(settings.reminderTime) { mutableIntStateOf(parsed.minute) }

                FormCompactDialog(
                    onDismissRequest = { showCustomTimeDialog = false },
                    title = "Время напоминания",
                    icon = Icons.Rounded.Schedule,
                    buttons = {
                        TextButton(
                            onClick = { showCustomTimeDialog = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                        ) {
                            Text("Отмена")
                        }
                        TextButton(
                            onClick = {
                                val formatted = ReminderScheduleCalculator.formatReminderTime(hour, minute)
                                onUpdateSettings { it.copy(reminderTime = formatted) }
                                showCustomTimeDialog = false
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                        ) {
                            Text("Применить", fontWeight = FontWeight.Bold)
                        }
                    },
                ) {
                    Text(
                        text = ReminderScheduleCalculator.formatReminderTime(hour, minute),
                        color = colors.mintPrimary,
                        style = TabularMetricStyle.copy(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Black,
                        ),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Часы", fontSize = 11.sp, color = colors.textSecondary)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FormTile(
                                    label = "−",
                                    selected = false,
                                    onClick = { hour = (hour + 23) % 24 },
                                    modifier = Modifier.weight(1f),
                                )
                                FormTile(
                                    label = "+",
                                    selected = false,
                                    onClick = { hour = (hour + 1) % 24 },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("Минуты", fontSize = 11.sp, color = colors.textSecondary)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                FormTile(
                                    label = "−5",
                                    selected = false,
                                    onClick = { minute = (minute + 55) % 60 },
                                    modifier = Modifier.weight(1f),
                                )
                                FormTile(
                                    label = "+5",
                                    selected = false,
                                    onClick = { minute = (minute + 5) % 60 },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FormTile(
                            label = "−1 мин",
                            selected = false,
                            onClick = { minute = (minute + 59) % 60 },
                            modifier = Modifier.weight(1f),
                        )
                        FormTile(
                            label = "+1 мин",
                            selected = false,
                            onClick = { minute = (minute + 1) % 60 },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 4. Data Diagnostics & Full Reset
            if (ProfileEngine.matchesSettingsSearch(
                    searchQuery,
                    "данные", "безопасность", "сброс", "диагностика", "хранилище", "память",
                    "бэкап", "резервная", "копия", "экспорт", "импорт", "json",
                    "csv", "strong", "hevy", "приложение", "перенос",
                    "онбординг", "настройка", "повторно", "мастер",
                )
            ) {
                SettingsDataManagementSection(
                    storageHealth = storageHealth,
                    isBackupBusy = isBackupBusy,
                    onExportBackup = onExportBackup,
                    onImportBackup = onImportBackup,
                    onImportExternalCsv = onImportExternalCsv,
                    onRequestReopenOnboarding = onRequestReopenOnboarding,
                    onRequestReset = onRequestReset,
                )
            }
        }
    }
}
