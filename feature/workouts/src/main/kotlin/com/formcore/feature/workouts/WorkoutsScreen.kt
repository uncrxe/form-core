package com.formcore.feature.workouts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.model.ActiveDirection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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
            .background(colors.canvasBg)
            .statusBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .miuixOverscroll(),
        ) {
        // Header + Quick action chips
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Тренировки",
                        color = colors.textPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.4).sp,
                    )
                    Text(
                        text = "Программы, генератор и каталог (${state.allCatalogExercises.size})",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HeaderIconPill(
                        label = "Инвентарь (${state.selectedEquipmentCount})",
                        icon = Icons.Rounded.FitnessCenter,
                        onClick = viewModel::onOpenEquipmentSheet,
                    )
                    HeaderIconPill(
                        label = "Параметры",
                        icon = Icons.Rounded.Tune,
                        onClick = viewModel::onOpenParametersSheet,
                    )
                }
            }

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
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    WorkoutsMainSubTab.entries.forEach { tab ->
                        val selected = state.activeSubTab == tab
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .pressScale(targetScale = 0.96f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { viewModel.onSelectSubTab(tab) },
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) colors.navActivePill else Color.Transparent,
                            border = if (selected) BorderStroke(1.dp, colors.mintGlowBorder) else null,
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.labelRu,
                                    color = if (selected) colors.mintPrimary else colors.textSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            val noticeEnter = when {
                animationMode.isOff -> EnterTransition.None
                !animationMode.allowsFullMotion -> fadeIn(FormMotion.enterTween(140))
                else -> fadeIn(FormMotion.enterTween(FormMotion.DURATION_FAST_MS)) + expandVertically()
            }
            val noticeExit = when {
                animationMode.isOff -> ExitTransition.None
                !animationMode.allowsFullMotion -> fadeOut(FormMotion.exitTween(110))
                else -> fadeOut(FormMotion.exitTween(120)) + shrinkVertically()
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
                                modifier = Modifier.size(26.dp),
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

        AnimatedContent(
            targetState = state.activeSubTab,
            transitionSpec = {
                FormMotion.sharedAxisContentTransform(
                    forward = targetState.ordinal >= initialState.ordinal,
                    mode = animationMode,
                )
            },
            label = "workoutsSubTab",
        ) { activeSubTab ->
            when (activeSubTab) {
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
            isGenerating = state.isGenerating,
            errorMessage = state.generatorErrorMessage,
            onOpenEquipment = {
                viewModel.onOpenEquipmentSheet()
            },
            onGenerate = viewModel::onGenerateLocalProgram,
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
    val haptic = LocalHapticFeedback.current
    val vibrateOnTimerEnd by rememberUpdatedState(overlayState.vibrateOnTimerEnd)
    var restTimerSoundEnabled by rememberSaveable { mutableStateOf(true) }
    val currentSoundEnabled by rememberUpdatedState(restTimerSoundEnabled)
    val restTimerAudioPlayer = rememberRestTimerAudioPlayer()

    LaunchedEffect(viewModel.effects) {
        viewModel.effects.collect { effect ->
            when (effect) {
                ActiveWorkoutEffect.SetCompletedHaptic -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                ActiveWorkoutEffect.RestTimerFinished -> {
                    if (vibrateOnTimerEnd) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    if (currentSoundEnabled) {
                        restTimerAudioPlayer.playTimerFinishedChime()
                    }
                }
                is ActiveWorkoutEffect.ValidationError -> Unit
            }
        }
    }

    if (overlayState.isPlayerOpen) {
        ActiveWorkoutPlayerOverlayContent(
            viewModel = viewModel,
            restTimerSoundEnabled = restTimerSoundEnabled,
            onToggleSound = { restTimerSoundEnabled = !restTimerSoundEnabled },
            modifier = modifier,
        )
    }
}

@Composable
private fun ActiveWorkoutPlayerOverlayContent(
    viewModel: WorkoutsViewModel,
    restTimerSoundEnabled: Boolean,
    onToggleSound: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activePlayer = state.activePlayerState
    if (state.isPlayerOpen && activePlayer != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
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
            )
        }
    }
}

@Composable
private fun HeaderIconPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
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
                maxLines = 1,
            )
        }
    }
}

