package com.formcore.feature.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.staggeredAppear
import com.formcore.core.domain.EquipmentPreset
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProfileLiftKey
import com.formcore.core.domain.ProfileLiftProgressionSummary
import com.formcore.core.model.WeightUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val context = LocalContext.current
    var isProgressCalculatorOpen by rememberSaveable { mutableStateOf(false) }
    val ioScope = rememberCoroutineScope()
    val unit = state.settings.weightUnit
    val unitLabel = ProfileEngine.weightUnitLabelRu(unit)

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        viewModel.exportBackupJson { rawJson ->
            withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openOutputStream(uri, "wt")
                        ?: context.contentResolver.openOutputStream(uri)
                        ?: error("Не удалось открыть выбранный файл для записи.")
                    stream.use { output ->
                        output.write(rawJson.toByteArray(Charsets.UTF_8))
                        output.flush()
                    }
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        ioScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri)
                        ?: error("Не удалось открыть выбранный файл.")
                    stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
            }
            readResult
                .onSuccess(viewModel::onBackupFileSelected)
                .onFailure { err ->
                    viewModel.onBackupIoError(err.message ?: "Ошибка чтения файла резервной копии.")
                }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding(),
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .miuixOverscroll(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = formBottomNavContentPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            item(key = "header", contentType = "profile_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .staggeredAppear(0, key = "profile_hdr")
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Профиль",
                        color = colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                    )

                    Surface(
                        onClick = viewModel::onOpenEditProfile,
                        modifier = Modifier.pressScale(targetScale = 0.96f),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderElevated),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Изменить профиль",
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Изменить",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // Status Notice Banner
            item(key = "notice", contentType = "profile_notice") {
                AnimatedVisibility(
                    visible = state.statusNotice != null,
                    enter = when {
                        animationMode.isOff -> EnterTransition.None
                        !animationMode.allowsFullMotion -> fadeIn(FormMotion.enterTween(160))
                        else -> fadeIn(FormMotion.enterTween(180)) + expandVertically(FormMotion.enterTween(200))
                    },
                    exit = when {
                        animationMode.isOff -> ExitTransition.None
                        !animationMode.allowsFullMotion -> fadeOut(FormMotion.exitTween(110))
                        else -> fadeOut(FormMotion.exitTween(130)) + shrinkVertically(FormMotion.exitTween(160))
                    },
                ) {
                    val notice = state.statusNotice
                    if (notice != null) {
                        val isError = notice.type == ProfileNoticeType.ERROR
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isError) colors.inspectorSkippedBg else colors.inspectorCompletedBg,
                            border = BorderStroke(
                                1.dp,
                                if (isError) colors.inspectorSkippedBorder else colors.inspectorCompletedBorder,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_notice_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = if (isError) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (isError) colors.inspectorSkippedText else colors.mintPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = notice.message,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = viewModel::onDismissNotice,
                                    modifier = Modifier.size(24.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Закрыть",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Athlete Bio Card
            item(key = "bio_card", contentType = "profile_bio") {
                FormSurfaceCard(
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(1, key = "profile_bio"),
                    contentPadding = 18.dp,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderElevated, RoundedCornerShape(18.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(34.dp),
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = colors.surfaceElevated,
                                border = BorderStroke(1.dp, colors.borderElevated),
                            ) {
                                Text(
                                    text = state.userProfile.experienceLevel.ifBlank { "Средний" },
                                    color = colors.mintPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }

                            Text(
                                text = state.userProfile.name.ifBlank { "Атлет FORM Core" },
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )

                            Text(
                                text = "Цель: ${state.userProfile.fitnessGoal.ifBlank { "Развитие силы и выносливости" }}",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderElevated),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            BioStatItem(
                                label = "Возраст",
                                value = if (state.userProfile.age > 0) "${state.userProfile.age}" else "—",
                                modifier = Modifier.weight(1f),
                            )
                            BioStatItem(
                                label = "Рост",
                                value = if (state.userProfile.heightCm > 0) "${state.userProfile.heightCm} см" else "—",
                                modifier = Modifier.weight(1f),
                            )
                            BioStatItem(
                                label = "Вес ($unitLabel)",
                                value = if (state.userProfile.weightKg > 0.0) {
                                    ProfileEngine.formatWeight(state.userProfile.weightKg, unit)
                                } else {
                                    "—"
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "Сессий",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                AnimatedCountText(
                                    value = state.lifetimeStats.totalCompletedStrength,
                                    style = TabularMetricStyle.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = colors.mintPrimary,
                                )
                            }
                        }
                    }
                }
            }

            // Equipment Entrances
            item(key = "personal_config_header", contentType = "profile_section_label") {
                Text(
                    text = "Инвентарь",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(2, key = "profile_cfg")
                        .padding(horizontal = 4.dp),
                )
            }

            item(key = "equipment_card", contentType = "profile_equipment") {
                EquipmentEntranceCard(
                    activeCount = state.activeEquipmentCount,
                    preset = state.activeEquipmentPreset,
                    onClick = viewModel::onOpenEquipment,
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(2, key = "profile_eq"),
                )
            }

            // Body Measurements & Wellbeing Check-ins Row
            item(key = "tracking_row", contentType = "profile_trackers") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem()
                        .staggeredAppear(3, key = "profile_track"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val latestMeas = state.bodyMeasurements.firstOrNull()
                    val latestMeasText = when {
                        latestMeas?.weightKg != null ->
                            "${ProfileEngine.formatWeight(latestMeas.weightKg!!, unit)} $unitLabel · ${latestMeas.date}"
                        latestMeas != null -> latestMeas.date
                        else -> "Добавить замер"
                    }
                    QuickTrackerCard(
                        title = "Замеры тела",
                        subtitle = latestMeasText,
                        icon = Icons.Rounded.MonitorWeight,
                        badgeCount = state.bodyMeasurements.size,
                        onClick = viewModel::onOpenMeasurementsSheet,
                        modifier = Modifier.weight(1f),
                    )

                    val latestCheckin = state.wellbeingCheckins.firstOrNull()
                    val latestCheckinText = when {
                        latestCheckin?.sleepHours != null ->
                            "Сон ${ProfileEngine.formatWeight(latestCheckin.sleepHours!!, WeightUnit.KG)} ч · ${latestCheckin.date}"
                        latestCheckin != null -> latestCheckin.date
                        else -> "Оценить состояние"
                    }
                    QuickTrackerCard(
                        title = "Самочувствие",
                        subtitle = latestCheckinText,
                        icon = Icons.Rounded.Bedtime,
                        badgeCount = state.wellbeingCheckins.size,
                        onClick = viewModel::onOpenWellbeingSheet,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Working Weight Progression (Bench / Squat / Deadlift / Pullups)
            item(key = "lift_progression", contentType = "profile_lift_chart") {
                LiftProgressionCard(
                    selectedLift = state.selectedLift,
                    progression = state.liftProgression,
                    unit = unit,
                    onSelectLift = viewModel::onSelectLift,
                    onOpenDetails = viewModel::onOpenDetailedProgress,
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(4, key = "profile_lift"),
                )
            }

            // Overall Activity & Real Lifetime Stats
            item(key = "overall_activity", contentType = "profile_lifetime_stats") {
                FormSurfaceCard(
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(5, key = "profile_stats"),
                    contentPadding = 16.dp,
                ) {
                    Text(
                        text = "ОБЩАЯ СТАТИСТИКА АКТИВНОСТИ",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActivityKpiBox(
                            icon = Icons.Rounded.EmojiEvents,
                            iconTint = colors.mintPrimary,
                            label = "Общий тоннаж",
                            valueText = "${state.lifetimeStats.totalTonsFormatted} тонн",
                            modifier = Modifier.weight(1f),
                        )
                        ActivityKpiBox(
                            icon = Icons.Rounded.Bolt,
                            iconTint = colors.mintPrimary,
                            label = "Регулярность",
                            valueText = "${state.lifetimeStats.complianceRatePercent}%",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ActivityKpiBox(
                            icon = Icons.Rounded.Schedule,
                            iconTint = colors.textSecondary,
                            label = "Ср. длительность",
                            valueText = if (state.lifetimeStats.avgDurationMinutes > 0) {
                                "${state.lifetimeStats.avgDurationMinutes} мин"
                            } else {
                                "—"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ActivityKpiBox(
                            icon = Icons.Rounded.CheckCircle,
                            iconTint = colors.mintPrimary,
                            label = "Дней без пропуска",
                            valueText = "${state.lifetimeStats.streakDays} дней",
                            valueColor = colors.mintPrimary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // App Settings Entrance
            item(key = "settings_entrance", contentType = "profile_settings_link") {
                FormSurfaceCard(
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(6, key = "profile_settings"),
                    contentPadding = 12.dp,
                ) {
                    Surface(
                        onClick = viewModel::onOpenSettings,
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderElevated),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(targetScale = 0.985f)
                            .testTag("profile_settings_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceCard)
                                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Настройки приложения",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Тема, акцент, шрифт, таймер отдыха, данные",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Progress Calculator Entrance
            item(key = "progress_calculator_entrance", contentType = "profile_calc_link") {
                FormSurfaceCard(
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(7, key = "profile_calc"),
                    contentPadding = 12.dp,
                ) {
                    Surface(
                        onClick = { isProgressCalculatorOpen = true },
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderElevated),
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressScale(targetScale = 0.985f)
                            .testTag("profile_progress_calculator_btn"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceCard)
                                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ShowChart,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Калькулятор прогресса",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Периодизированный расчётный план под цели",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    // Sheets & Dialogs
    if (isProgressCalculatorOpen) {
        ProgressCalculatorDialog(
            seed = state.progressionCalculatorSeed,
            customExercises = state.customExercises,
            onDismissRequest = { isProgressCalculatorOpen = false },
        )
    }

    if (state.isEditProfileSheetOpen) {
        EditProfileSheet(
            profile = state.userProfile,
            onDismiss = viewModel::onDismissEditProfile,
            onSave = viewModel::onSaveProfile,
        )
    }

    if (state.isEquipmentSheetOpen) {
        EquipmentSheet(
            equipmentList = state.equipmentList,
            activePreset = state.activeEquipmentPreset,
            onDismiss = viewModel::onDismissEquipment,
            onSave = viewModel::onSaveEquipment,
        )
    }

    if (state.isSettingsSheetOpen) {
        SettingsSheet(
            settings = state.settings,
            searchQuery = state.settingsSearchQuery,
            storageHealth = state.storageHealth,
            isBackupBusy = state.isBackupBusy,
            onSearchChange = viewModel::onUpdateSettingsSearch,
            onUpdateSettings = viewModel::onUpdateSettings,
            onExportBackup = {
                createBackupLauncher.launch(viewModel.suggestedBackupFileName())
            },
            onImportBackup = {
                openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onRequestReset = viewModel::onRequestResetAllData,
            onDismiss = viewModel::onDismissSettings,
        )
    }

    if (state.isDetailedProgressOpen) {
        ProfileExerciseProgressSheet(
            liftSummary = state.liftProgression,
            metric = state.detailedProgressMetric,
            selectedPointIndex = state.detailedSelectedPointIndex,
            kpiStats = state.detailedProgressKpi,
            weightUnit = unit,
            onSelectMetric = viewModel::onSelectDetailedMetric,
            onSelectPoint = viewModel::onSelectDetailedPoint,
            onDismiss = viewModel::onDismissDetailedProgress,
        )
    }

    if (state.isMeasurementsSheetOpen) {
        BodyMeasurementsSheet(
            measurements = state.bodyMeasurements,
            weightUnit = unit,
            onSave = viewModel::onSaveBodyMeasurement,
            onDismiss = viewModel::onDismissMeasurementsSheet,
        )
    }

    if (state.isWellbeingSheetOpen) {
        WellbeingCheckinSheet(
            checkins = state.wellbeingCheckins,
            onSave = viewModel::onSaveWellbeingCheckin,
            onDismiss = viewModel::onDismissWellbeingSheet,
        )
    }

    state.pendingBackupImport?.let { pending ->
        val summary = pending.summary
        val formattedDate = Instant.ofEpochMilli(summary.exportedAtMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm", Locale.getDefault()))

        FormCompactDialog(
            onDismissRequest = viewModel::onDismissPendingBackupImport,
            title = "Восстановить из копии?",
            icon = Icons.Rounded.Download,
            iconTint = colors.mintPrimary,
            buttons = {
                TextButton(
                    onClick = viewModel::onDismissPendingBackupImport,
                    enabled = !state.isBackupBusy,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text(text = "Отмена", fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = viewModel::onConfirmBackupImport,
                    enabled = !state.isBackupBusy,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                    modifier = Modifier.testTag("backup_confirm_import_btn"),
                ) {
                    Text(text = "Восстановить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "SHA-256 проверка пройдена. Копия от $formattedDate (схема БД v${summary.dbSchemaVersion}).",
                    color = colors.textPrimary,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Text(
                    text = "Содержит: ${summary.workoutSessionsCount} трен., ${summary.programsCount} прогр., " +
                        "${summary.sportSessionsCount} спорт, ${summary.measurementsCount} замеров, " +
                        "${summary.checkinsCount} чек-инов" +
                        if (summary.hasActiveDraft) ", активный черновик" else "",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Text(
                    text = "Текущие данные перед заменой будут автоматически сохранены в локальную страховочную копию.",
                    color = colors.textMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }

    if (state.isResetConfirmOpen) {
        FormCompactDialog(
            onDismissRequest = viewModel::onDismissResetAllData,
            title = "Сбросить все данные?",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = viewModel::onDismissResetAllData,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text(text = "Отмена", fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = viewModel::onConfirmResetAllData,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text(text = "Удалить всё", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Все ваши тренировки, программы, профиль, параметры, инвентарь, замеры и настройки будут безвозвратно удалены.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )
        }
    }
}

@Composable
private fun BioStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}



@Composable
private fun EquipmentEntranceCard(
    activeCount: Int,
    preset: EquipmentPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(
        contentPadding = 16.dp,
        modifier = modifier
            .pressScale(targetScale = 0.985f)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderElevated, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = "Мой инвентарь",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Text(
                    text = if (activeCount > 0) {
                        "Выбрано: $activeCount предметов · ${preset.labelRu}"
                    } else {
                        "Инвентарь не выбран (0 предметов)"
                    },
                    color = if (activeCount > 0) colors.mintPrimary else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (activeCount > 0) FontWeight.SemiBold else FontWeight.Normal,
                )
            }

            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun QuickTrackerCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(
        modifier = modifier
            .pressScale(targetScale = 0.975f)
            .clickable(onClick = onClick),
        contentPadding = 14.dp,
        shape = RoundedCornerShape(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
            if (badgeCount > 0) {
                Text(
                    text = "$badgeCount",
                    color = colors.mintPrimary,
                    style = TabularMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = colors.textSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiftProgressionCard(
    selectedLift: ProfileLiftKey,
    progression: ProfileLiftProgressionSummary,
    unit: WeightUnit,
    onSelectLift: (ProfileLiftKey) -> Unit,
    onOpenDetails: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val unitLabel = ProfileEngine.weightUnitLabelRu(unit)

    val bestWeightKg = progression.bestWeightKg
    val prBadgeText = when {
        bestWeightKg != null && bestWeightKg > 0.0 -> {
            val formatted = ProfileEngine.formatWeight(bestWeightKg, unit)
            val prefix = if (selectedLift == ProfileLiftKey.PULLUPS) "+" else ""
            "$prefix$formatted $unitLabel (макс)"
        }
        progression.bestReps > 0 -> "${progression.bestReps} повт (макс)"
        else -> "Пока нет рекорда"
    }

    FormSurfaceCard(modifier = modifier, contentPadding = 16.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShowChart,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Динамика рабочих весов",
                    color = colors.textPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = prBadgeText,
                color = if (progression.hasData) colors.mintPrimary else colors.textMuted,
                style = TabularMetricStyle.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Lift Selector Tabs
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colors.surfaceElevated,
            border = BorderStroke(1.dp, colors.borderElevated),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ProfileLiftKey.entries.forEach { lift ->
                    val isSelected = lift == selectedLift
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .pressScale(targetScale = 0.96f)
                            .clickable { onSelectLift(lift) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) colors.navActivePill else Color.Transparent,
                        border = if (isSelected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lift.shortLabelRu,
                                color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (progression.hasData) {
            val recentPoints = progression.points.takeLast(6)
            val maxVal = recentPoints.maxOfOrNull { pt ->
                if (progression.useRepsChart) pt.maxReps.toDouble()
                else ProfileEngine.convertWeightForDisplay(pt.maxWeightKg, unit)
            }?.coerceAtLeast(1.0) ?: 1.0

            Surface(
                onClick = onOpenDetails,
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(targetScale = 0.985f),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${selectedLift.exerciseNameRu} — прогресс",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ShowChart,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "Подробный график",
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        recentPoints.forEachIndexed { idx, pt ->
                            val rawVal = if (progression.useRepsChart) {
                                pt.maxReps.toDouble()
                            } else {
                                ProfileEngine.convertWeightForDisplay(pt.maxWeightKg, unit)
                            }
                            val labelVal = if (rawVal % 1.0 == 0.0) {
                                rawVal.roundToInt().toString()
                            } else {
                                String.format(java.util.Locale.US, "%.1f", rawVal)
                            }
                            val fraction = max(0.18f, (rawVal / maxVal).toFloat().coerceIn(0f, 1f))
                            val animFraction by animateFloatAsState(
                                targetValue = fraction,
                                animationSpec = FormMotion.tweenFor(
                                    mode = animationMode,
                                    durationMs = 340,
                                    delayMs = idx.coerceAtMost(5) * 35,
                                ),
                                label = "profileLiftBar_$idx",
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                            ) {
                                Text(
                                    text = labelVal,
                                    color = colors.textPrimary,
                                    style = TabularMetricStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.68f)
                                        .weight(1f),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight()
                                            .graphicsLayer {
                                                scaleY = animFraction.coerceIn(0.18f, 1f)
                                                transformOrigin = TransformOrigin(0.5f, 1f)
                                            }
                                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                            .background(colors.mintPrimary),
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = pt.shortDate,
                                    color = colors.textMuted,
                                    style = TabularMetricStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.Normal),
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderElevated),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "Пока нет данных для «${selectedLift.exerciseNameRu}»",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = "Проведите тренировку с записью рабочих подходов в этом упражнении, чтобы увидеть динамику и рекорды.",
                        color = colors.textMuted,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActivityKpiBox(
    icon: ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    label: String,
    valueText: String,
    valueColor: androidx.compose.ui.graphics.Color = FormTheme.colors.textPrimary,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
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
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = valueText,
                color = valueColor,
                style = TabularMetricStyle.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
