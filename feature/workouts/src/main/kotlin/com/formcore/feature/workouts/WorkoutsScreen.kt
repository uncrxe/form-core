package com.formcore.feature.workouts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.formScreenInsets
import com.formcore.core.designsystem.iosEdgeSwipeBack
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
import com.formcore.core.model.ActiveDirection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.first

@Composable
fun WorkoutsScreen(
    modifier: Modifier = Modifier,
    showPlayerInline: Boolean = true,
    onPlayerVisibilityChanged: (Boolean) -> Unit = {},
    externalRequest: WorkoutsExternalRequest? = null,
    onConsumeExternalRequest: () -> Unit = {},
    onGoToHistory: () -> Unit = {},
    viewModel: WorkoutsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current

    LaunchedEffect(externalRequest?.requestId) {
        val req = externalRequest ?: return@LaunchedEffect
        viewModel.handleExternalRequest(req)
        onConsumeExternalRequest()
    }

    LaunchedEffect(state.isPlayerOpen, state.completedSummarySession != null) {
        onPlayerVisibilityChanged(state.isPlayerOpen || state.completedSummarySession != null)
    }
    DisposableEffect(Unit) {
        onDispose { onPlayerVisibilityChanged(false) }
    }

    if (showPlayerInline) {
        ActiveWorkoutPlayerOverlay(
            viewModel = viewModel,
            modifier = modifier,
        )
        if (state.isPlayerOpen && state.activePlayerState != null) {
            return
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .formScreenInsets()
                .widthIn(max = FormTokens.contentMaxWidth)
                .fillMaxWidth()
                .fillMaxHeight()
                .miuixOverscroll(),
        ) {
        // Header + Quick action chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            WorkoutsHeaderRow(
                selectedEquipmentCount = state.selectedEquipmentCount,
                onOpenEquipmentSheet = viewModel::onOpenEquipmentSheet,
                onOpenParametersSheet = viewModel::onOpenParametersSheet,
            )

            // Segmented Main Tabs
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = colors.surfaceCard,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WorkoutsMainSubTab.entries.forEach { tab ->
                        val selected = state.activeSubTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .pressScale(targetScale = 0.96f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.onSelectSubTab(tab) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.navActivePill else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 8.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.labelRu,
                                    color = if (selected) colors.mintPrimary else colors.textSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                )
                            }
                        }
                    }
                }
            }

            val noticeReduced = rememberEffectiveReducedMotion()
            val noticeEnter = if (noticeReduced) {
                EnterTransition.None
            } else {
                fadeIn(FormMotion.SpringStandard) + expandVertically(FormMotion.SpringStandardIntSize)
            }
            val noticeExit = if (noticeReduced) {
                ExitTransition.None
            } else {
                fadeOut(FormMotion.SpringStandard) + shrinkVertically(FormMotion.SpringStandardIntSize)
            }

            AnimatedVisibility(
                visible = !state.noticeBanner.isNullOrBlank(),
                enter = noticeEnter,
                exit = noticeExit,
            ) {
                state.noticeBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.inspectorCompletedBg,
                        border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = banner,
                                color = colors.mintSoft,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = viewModel::onDismissNotice,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Скрыть",
                                    tint = colors.mintSoft,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !state.storageWarning.isNullOrBlank(),
                enter = noticeEnter,
                exit = noticeExit,
            ) {
                state.storageWarning?.let { warning ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.warning.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = colors.warning,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = warning,
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        val programsListState = rememberLazyListState()
        val catalogListState = rememberLazyListState()
        var expandedProgramDayId by rememberSaveable(state.selectedProgram?.id) {
            mutableStateOf(state.selectedProgram?.workouts?.firstOrNull()?.id)
        }
        val effectiveReduced = rememberEffectiveReducedMotion()
        var displayedSubTab by remember { mutableStateOf<WorkoutsMainSubTab?>(state.activeSubTab) }
        val subTabTransition = updateTransition(targetState = displayedSubTab, label = "workoutsSubTab")

        LaunchedEffect(state.activeSubTab, effectiveReduced) {
            if (displayedSubTab == state.activeSubTab) return@LaunchedEffect
            if (effectiveReduced) {
                displayedSubTab = state.activeSubTab
                return@LaunchedEffect
            }
            if (displayedSubTab != null) {
                displayedSubTab = null
            }
            snapshotFlow {
                subTabTransition.currentState == null && !subTabTransition.isRunning
            }.first { it }
            displayedSubTab = state.activeSubTab
        }

        subTabTransition.AnimatedContent(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            transitionSpec = {
                when {
                    effectiveReduced -> ContentTransform(
                        targetContentEnter = EnterTransition.None,
                        initialContentExit = ExitTransition.None,
                        sizeTransform = SizeTransform(clip = true),
                    )
                    targetState == null -> ContentTransform(
                        targetContentEnter = EnterTransition.None,
                        initialContentExit = fadeOut(
                            animationSpec = tween(
                                durationMillis = 100,
                                easing = FormMotion.ExitEase,
                            ),
                        ),
                        sizeTransform = SizeTransform(clip = true),
                    )
                    else -> ContentTransform(
                        targetContentEnter = fadeIn(animationSpec = FormMotion.SpringStandard),
                        initialContentExit = ExitTransition.None,
                        sizeTransform = SizeTransform(clip = true),
                    )
                }
            },
            contentKey = { it?.name ?: "empty_subtab_slot" },
        ) { activeSubTab ->
            when (activeSubTab) {
                null -> Box(modifier = Modifier.fillMaxSize())
                WorkoutsMainSubTab.PROGRAMS -> ProgramsSubTabContent(
                    state = state,
                    timersState = viewModel.timersState,
                    computeLiveStats = viewModel::computeLiveStatsFor,
                    onOpenDirections = viewModel::onOpenDirectionsSheet,
                    onOpenGenerator = viewModel::onOpenGeneratorSheet,
                    onOpenCreateProgram = viewModel::onOpenCreateNewProgram,
                    onSelectFilter = viewModel::onSelectProgramFilter,
                    onSelectProgram = viewModel::onSelectProgram,
                    onEditProgram = viewModel::onOpenEditProgram,
                    onManageProgram = viewModel::onOpenManageProgram,
                    onOpenWorkoutPreview = viewModel::onOpenWorkoutPreview,
                    onResumeActiveDraft = viewModel::onResumeActiveDraft,
                    onDiscardActiveDraft = viewModel::onConfirmCancelWorkout,
                    onRepeatWorkout = viewModel::onRepeatWorkout,
                    listState = programsListState,
                    expandedDayId = expandedProgramDayId,
                    onToggleExpandDay = { dayId ->
                        expandedProgramDayId = if (expandedProgramDayId == dayId) null else dayId
                    },
                )

                WorkoutsMainSubTab.CATALOG -> ExerciseCatalogContent(
                    state = state,
                    onSearchChanged = viewModel::onSearchQueryChanged,
                    onSelectCategory = viewModel::onSelectCatalogCategory,
                    onSelectSubCategory = viewModel::onSelectSubCategory,
                    onSelectEquipment = viewModel::onSelectEquipmentFilter,
                    onSelectLocation = viewModel::onSelectLocationFilter,
                    onSelectDifficulty = viewModel::onSelectDifficultyFilter,
                    onToggleFavoritesOnly = viewModel::onToggleFavoritesOnly,
                    onToggleAdvancedFilters = viewModel::onToggleAdvancedFilters,
                    onResetFilters = viewModel::onResetCatalogFilters,
                    onToggleExpandExercise = viewModel::onToggleExpandExercise,
                    onToggleFavorite = viewModel::onToggleFavorite,
                    onOpenCreateCustom = { viewModel.onOpenCustomExerciseSheet(null) },
                    onEditCustomExercise = { viewModel.onOpenCustomExerciseSheet(it) },
                    onDeleteCustomExercise = viewModel::onDeleteCustomExercise,
                    listState = catalogListState,
                )
            }
        }
    }
    }

    // Active Sheets & Dialogs
    if (state.showDirectionsSheet) {
        DirectionsCatalogSheet(
            initialDirection = state.activeDirection ?: ActiveDirection.PROGRAMS,
            preferredDays = state.userParameters.availableDays,
            onAdoptProgram = viewModel::onAdoptDirectionProgram,
            onDismiss = viewModel::onDismissDirectionsSheet,
        )
    }

    if (state.showGeneratorSheet) {
        ProgramGeneratorSheet(
            userParameters = state.userParameters,
            profile = state.profile,
            selectedEquipmentCount = state.selectedEquipmentCount,
            equipmentList = state.equipmentList,
            isGenerating = state.isGenerating,
            errorMessage = state.generatorErrorMessage,
            onOpenEquipment = {
                viewModel.onOpenEquipmentSheet()
            },
            onGenerate = { params, sync ->
                viewModel.onGenerateLocalProgram(params, sync)
            },
            onGenerateWithEquipment = { params, sync, updatedEquipment ->
                viewModel.onGenerateLocalProgram(params, sync, updatedEquipment)
            },
            onDismiss = viewModel::onDismissGeneratorSheet,
        )
    }

    state.editingProgram?.let { programToEdit ->
        ProgramEditorSheet(
            program = programToEdit,
            allExercises = state.allCatalogExercises,
            evaluateCandidate = viewModel::evaluateCandidateForEditor,
            onSave = viewModel::onSaveEditedProgram,
            onDismiss = viewModel::onDismissEditProgram,
        )
    }

    if (state.showEquipmentSheet) {
        EquipmentSheet(
            equipmentList = state.equipmentList,
            onSave = viewModel::onSaveEquipmentList,
            onResetToDefaults = viewModel::onResetEquipment,
            onDismiss = viewModel::onDismissEquipmentSheet,
        )
    }

    if (state.showParametersSheet) {
        UserParametersSheet(
            userParameters = state.userParameters,
            onSave = viewModel::onSaveUserParameters,
            onDismiss = viewModel::onDismissParametersSheet,
        )
    }

    if (state.showCustomExerciseSheet) {
        CustomExerciseCreatorSheet(
            editingItem = state.editingCustomExercise,
            onDismiss = viewModel::onDismissCustomExerciseSheet,
            onSave = viewModel::onSaveCustomExercise,
        )
    }

    state.managementSheet?.let { mgmt ->
        ProgramManagementSheet(
            sheetState = mgmt,
            onDismiss = viewModel::onDismissManageProgram,
            onSetStatus = { status -> viewModel.onSetProgramStatus(mgmt.program.id, status) },
            onEditProgram = { viewModel.onOpenEditProgram(mgmt.program) },
            onOpenChangeGoal = viewModel::onOpenChangeGoalDialog,
            onUpdateGoal = { newGoal -> viewModel.onUpdateProgramGoal(mgmt.program.id, newGoal) },
            onDuplicate = { viewModel.onDuplicateProgram(mgmt.program.id) },
            onSyncSchedule = { viewModel.onSyncProgramToSchedule(mgmt.program.id) },
            onRequestDelete = viewModel::onRequestDeleteProgram,
            onConfirmDelete = { viewModel.onConfirmDeleteProgram(mgmt.program.id) },
        )
    }

    state.launchPreview?.let { preview ->
        WorkoutLaunchPreviewSheet(
            preview = preview,
            weightUnit = state.appSettings.weightUnit,
            onAttemptLaunch = { viewModel.onAttemptLaunchWorkout(preview) },
            onDismiss = viewModel::onDismissWorkoutPreview,
        )

        if (preview.showStalePainDialog && preview.safetyEvaluation.stalePainAreas.isNotEmpty()) {
            StalePainConfirmationDialog(
                preview = preview,
                onPainCleared = {
                    viewModel.onConfirmStalePainAction(
                        preview = preview,
                        staleAreas = preview.safetyEvaluation.stalePainAreas,
                        keepPain = false,
                    )
                },
                onPainPersists = {
                    viewModel.onConfirmStalePainAction(
                        preview = preview,
                        staleAreas = preview.safetyEvaluation.stalePainAreas,
                        keepPain = true,
                    )
                },
                onDismiss = viewModel::onDismissStalePainDialog,
            )
        }
    }

    state.pendingReplaceDraftRequest?.let { (_, newDay) ->
        FormCompactDialog(
            onDismissRequest = viewModel::onDismissReplaceDraftDialog,
            title = "Есть незавершённая тренировка",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.warning,
            buttons = {
                TextButton(
                    onClick = viewModel::onDismissReplaceDraftDialog,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Отмена")
                }
                TextButton(
                    onClick = viewModel::onConfirmReplaceDraftAndStartNew,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.warning),
                ) {
                    Text("Начать новую", fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = viewModel::onContinueExistingDraftInsteadOfReplace,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Продолжить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Сейчас активен черновик «${state.activeDraft?.name.orEmpty()}». Продолжить его или начать «${newDay.dayName}» заново?",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }

    if (state.pendingReplaceQuickStartDate != null) {
        FormCompactDialog(
            onDismissRequest = viewModel::onDismissReplaceQuickStartDialog,
            title = "Есть незавершённая тренировка",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.warning,
            buttons = {
                TextButton(
                    onClick = viewModel::onDismissReplaceQuickStartDialog,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Отмена")
                }
                TextButton(
                    onClick = viewModel::onConfirmReplaceDraftAndQuickStart,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.warning),
                ) {
                    Text("Начать новую", fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = viewModel::onContinueExistingDraftInsteadOfReplace,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Продолжить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Сейчас активен черновик «${state.activeDraft?.name.orEmpty()}». Продолжить его или начать свободную тренировку заново?",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }

    state.pendingReplaceRepeatSession?.let { source ->
        FormCompactDialog(
            onDismissRequest = viewModel::onDismissReplaceRepeatDialog,
            title = "Есть незавершённая тренировка",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.warning,
            buttons = {
                TextButton(
                    onClick = viewModel::onDismissReplaceRepeatDialog,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Отмена")
                }
                TextButton(
                    onClick = viewModel::onConfirmReplaceDraftAndRepeat,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.warning),
                ) {
                    Text("Повторить новую", fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = viewModel::onContinueExistingDraftInsteadOfReplace,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Продолжить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Сейчас активен черновик «${state.activeDraft?.name.orEmpty()}». Продолжить его или начать повтор «${source.name.ifBlank { "Тренировка" }}»?",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }

    state.completedSummarySession?.let { completed ->
        WorkoutCompletionDialog(
            session = completed,
            weightUnit = state.appSettings.weightUnit,
            onSelectWellbeing = { rating -> viewModel.onRecordPostWorkoutWellbeing(rating, skipped = false) },
            onGoToHistory = {
                viewModel.onDismissCompletionScreen()
                onGoToHistory()
            },
            onSkip = viewModel::onDismissCompletionScreen,
        )
    }
}

@Composable
fun ActiveWorkoutPlayerOverlay(
    modifier: Modifier = Modifier,
    viewModel: WorkoutsViewModel = hiltViewModel(),
) {
    val overlayState by viewModel.rootOverlayState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val vibrateOnTimerEnd by rememberUpdatedState(overlayState.vibrateOnTimerEnd)
    val restTimerSoundEnabled = overlayState.soundOnTimerEnd
    val currentSoundEnabled by rememberUpdatedState(restTimerSoundEnabled)
    val restTimerAudioPlayer = rememberRestTimerAudioPlayer()

    DisposableEffect(lifecycleOwner, viewModel) {
        viewModel.onAppForegroundChanged(
            lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED),
        )
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForegroundChanged(true)
                Lifecycle.Event.ON_STOP -> viewModel.onAppForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(viewModel.effects, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    ActiveWorkoutEffect.SetCompletedHaptic -> {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    ActiveWorkoutEffect.RestTimerFinished -> {
                        if (vibrateOnTimerEnd) {
                            val vibrated = triggerRestTimerVibration(context)
                            if (!vibrated) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                        }
                        if (currentSoundEnabled) {
                            restTimerAudioPlayer.playTimerFinishedChime()
                        }
                    }
                    is ActiveWorkoutEffect.ValidationError -> Unit
                }
            }
        }
    }

    val effectiveReduced = rememberEffectiveReducedMotion()
    AnimatedVisibility(
        visible = overlayState.isPlayerOpen,
        enter = if (effectiveReduced) {
            EnterTransition.None
        } else {
            slideInHorizontally(
                animationSpec = FormMotion.SpringSheetOffset,
                initialOffsetX = { fullWidth -> fullWidth },
            ) + fadeIn(animationSpec = FormMotion.SpringSheet, initialAlpha = 0.92f)
        },
        exit = if (effectiveReduced) {
            ExitTransition.None
        } else {
            slideOutHorizontally(
                animationSpec = FormMotion.SpringSheetOffset,
                targetOffsetX = { fullWidth -> fullWidth },
            ) + fadeOut(animationSpec = FormMotion.SpringSheet, targetAlpha = 0.92f)
        },
    ) {
        ActiveWorkoutPlayerOverlayContent(
            viewModel = viewModel,
            restTimerSoundEnabled = restTimerSoundEnabled,
            onToggleSound = viewModel::onToggleRestTimerSound,
            modifier = modifier,
        )
    }
}

private fun triggerRestTimerVibration(context: Context): Boolean = runCatching {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    } ?: return@runCatching false
    if (!vibrator.hasVibrator()) return@runCatching false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(
            VibrationEffect.createOneShot(180L, VibrationEffect.DEFAULT_AMPLITUDE),
        )
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(180L)
    }
    true
}.getOrDefault(false)

@Composable
private fun ActiveWorkoutPlayerOverlayContent(
    viewModel: WorkoutsViewModel,
    restTimerSoundEnabled: Boolean,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveReduced = rememberEffectiveReducedMotion()
    val activePlayer = state.activePlayerState
    if (state.isPlayerOpen && activePlayer != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .iosEdgeSwipeBack(
                    enabled = true,
                    reducedMotion = effectiveReduced,
                    onBack = viewModel::onCollapseWorkoutPlayer,
                )
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                },
        ) {
            ActiveWorkoutPlayerScreen(
                playerState = activePlayer,
                timersState = viewModel.timersState,
                allCatalogExercises = state.allCatalogExercises,
                profileBodyWeightKg = state.profile?.weightKg,
                appSettings = state.appSettings,
                effects = viewModel.effects,
                onCollapse = viewModel::onCollapseWorkoutPlayer,
                onSelectExerciseIndex = viewModel::onSelectExerciseIndex,
                onPreviousExercise = viewModel::onPreviousExercise,
                onNextExercise = viewModel::onNextExercise,
                onToggleWorkoutPause = viewModel::onToggleWorkoutTimerPause,
                onWeightChanged = viewModel::onWeightInputChanged,
                onCommitWeight = viewModel::onCommitSetWeight,
                onAdjustWeight = viewModel::onAdjustSetWeight,
                onConfirmPendingWeightJump = viewModel::onConfirmPendingWeightJump,
                onDismissPendingWeightJump = viewModel::onDismissPendingWeightJump,
                onRepsChanged = viewModel::onRepsInputChanged,
                onAdjustReps = viewModel::onAdjustSetReps,
                onSetNoteChanged = viewModel::onSetNoteChanged,
                onSetRirChanged = viewModel::onSetRirChanged,
                onSetRpeChanged = viewModel::onSetRpeChanged,
                onSetTypeChanged = viewModel::onSetTypeChanged,
                onToggleSetComplete = viewModel::onToggleSetComplete,
                onAddSet = viewModel::onAddSet,
                onDeleteSet = viewModel::onDeleteSet,
                onUndoDeleteSet = viewModel::onUndoDeleteSet,
                onDismissUndoDeleteSet = viewModel::onDismissUndoDeleteSet,
                onDismissSafetyVeto = viewModel::onDismissSafetyVeto,
                onToggleSkipExercise = viewModel::onToggleSkipExercise,
                onUpdateExerciseRestSeconds = viewModel::onUpdateExerciseRestSeconds,
                onStartExerciseRestTimerWithDuration = viewModel::onStartExerciseRestTimerWithDuration,
                onOpenJumpSheet = viewModel::onOpenExerciseJumpSheet,
                onDismissJumpSheet = viewModel::onDismissExerciseJumpSheet,
                onOpenAddExerciseSheet = viewModel::onOpenAddExerciseSheet,
                onDismissAddExerciseSheet = viewModel::onDismissAddExerciseSheet,
                onAddExerciseToWorkout = viewModel::onAddExerciseToActiveWorkout,
                onRemoveExercise = viewModel::onRemoveExerciseFromActiveWorkout,
                onStartRestTimer = viewModel::onStartRestTimer,
                onToggleRestTimerPause = viewModel::onToggleRestTimerPause,
                onAdjustRestTimer = viewModel::onAdjustRestTimer,
                onSetRestTimerPreset = { sec -> viewModel.onSetRestTimerPreset(sec, null) },
                onSkipRestTimer = viewModel::onSkipRestTimer,
                onUpdateNotes = viewModel::onUpdateWorkoutNotes,
                onUpdateSessionRpe = viewModel::onUpdateWorkoutSessionRpe,
                onRequestFinish = viewModel::onRequestFinishWorkout,
                onConfirmFinish = viewModel::onConfirmFinishWorkout,
                onDismissFinish = viewModel::onDismissFinishWorkout,
                onRequestCancel = viewModel::onRequestCancelWorkout,
                onConfirmCancel = viewModel::onConfirmCancelWorkout,
                onDismissCancel = viewModel::onDismissCancelWorkout,
                onFlushState = viewModel::onFlushPlayerState,
                soundEnabled = restTimerSoundEnabled,
                onToggleSound = onToggleSound,
                storageWarning = state.storageWarning,
                equipmentList = state.equipmentList,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkoutsHeaderRow(
    selectedEquipmentCount: Int,
    onOpenEquipmentSheet: () -> Unit,
    onOpenParametersSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val equipmentLabel = "Инвентарь ($selectedEquipmentCount)"
    val paramsLabel = "Параметры"

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val titleWidthPx = remember(density.density, density.fontScale) {
            textMeasurer.measure(
                text = "Тренировки",
                style = TextStyle(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = (-0.4).sp,
                ),
                maxLines = 1,
            ).size.width
        }
        val pillChromePx = with(density) { 40.dp.toPx() }
        val pillsTotalPx = remember(equipmentLabel, paramsLabel, density.density, density.fontScale) {
            val pillTextStyle = TextStyle(
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
            val w1 = textMeasurer.measure(equipmentLabel, style = pillTextStyle, maxLines = 1).size.width + pillChromePx
            val w2 = textMeasurer.measure(paramsLabel, style = pillTextStyle, maxLines = 1).size.width + pillChromePx
            w1 + w2 + with(density) { 6.dp.toPx() }
        }
        val horizontalGapPx = with(density) { 8.dp.toPx() }
        val placePillsInline = titleWidthPx + horizontalGapPx + pillsTotalPx <= maxWidthPx

        if (placePillsInline) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Тренировки",
                        color = colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        modifier = Modifier.testTag("workouts_header_title"),
                    )
                    Text(
                        text = "Программы, генератор и каталог",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        modifier = Modifier.testTag("workouts_header_subtitle"),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderIconPill(
                        label = equipmentLabel,
                        icon = Icons.Rounded.FitnessCenter,
                        onClick = onOpenEquipmentSheet,
                        modifier = Modifier.testTag("workouts_header_equipment_pill"),
                    )
                    HeaderIconPill(
                        label = paramsLabel,
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenParametersSheet,
                        modifier = Modifier.testTag("workouts_header_params_pill"),
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Тренировки",
                        color = colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                        maxLines = 1,
                        modifier = Modifier.testTag("workouts_header_title"),
                    )
                    Text(
                        text = "Программы, генератор и каталог",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        modifier = Modifier.testTag("workouts_header_subtitle"),
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    HeaderIconPill(
                        label = equipmentLabel,
                        icon = Icons.Rounded.FitnessCenter,
                        onClick = onOpenEquipmentSheet,
                        modifier = Modifier.testTag("workouts_header_equipment_pill"),
                    )
                    HeaderIconPill(
                        label = paramsLabel,
                        icon = Icons.Rounded.Tune,
                        onClick = onOpenParametersSheet,
                        modifier = Modifier.testTag("workouts_header_params_pill"),
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderIconPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .pressScale(targetScale = 0.95f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = colors.textPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                softWrap = false,
                maxLines = 1,
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E11, widthDp = 411)
@Composable
private fun WorkoutsHeaderRowStandardPreview() {
    FormTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WorkoutsHeaderRow(
                selectedEquipmentCount = 8,
                onOpenEquipmentSheet = {},
                onOpenParametersSheet = {},
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0E11, widthDp = 360, fontScale = 1.5f)
@Composable
private fun WorkoutsHeaderRowCompactLargeFontPreview() {
    FormTheme {
        Box(modifier = Modifier.padding(16.dp)) {
            WorkoutsHeaderRow(
                selectedEquipmentCount = 12,
                onOpenEquipmentSheet = {},
                onOpenParametersSheet = {},
            )
        }
    }
}


