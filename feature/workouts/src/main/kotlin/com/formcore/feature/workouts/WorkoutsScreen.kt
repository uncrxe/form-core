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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormElevatedActionButton
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.ShimmerBox
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.formBottomNavContentPadding
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.designsystem.staggeredAppear
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.StartingWeightRecommendation
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutProgram
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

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

@Composable
private fun ProgramsSubTabContent(
    state: WorkoutsUiState,
    timersState: StateFlow<WorkoutTimersUiState>,
    computeLiveStats: (WorkoutProgram) -> ProgramCompletionStats,
    onOpenDirections: () -> Unit,
    onOpenGenerator: () -> Unit,
    onOpenCreateProgram: () -> Unit,
    onSelectFilter: (ProgramFilterStatus) -> Unit,
    onSelectProgram: (String) -> Unit,
    onEditProgram: (WorkoutProgram) -> Unit,
    onManageProgram: (String) -> Unit,
    onOpenWorkoutPreview: (WorkoutProgram, ProgramWorkoutDay) -> Unit,
    onResumeActiveDraft: () -> Unit,
    onDiscardActiveDraft: () -> Unit,
) {
    val colors = FormTheme.colors
    var expandedDayId by rememberSaveable(state.selectedProgram?.id) {
        mutableStateOf(state.selectedProgram?.workouts?.firstOrNull()?.id)
    }
    var showDiscardDraftDialog by remember { mutableStateOf(false) }

    if (showDiscardDraftDialog && state.activeDraft != null) {
        FormCompactDialog(
            onDismissRequest = { showDiscardDraftDialog = false },
            title = "Удалить незавершённую тренировку?",
            icon = Icons.Rounded.Delete,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = { showDiscardDraftDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Оставить")
                }
                TextButton(
                    onClick = {
                        showDiscardDraftDialog = false
                        onDiscardActiveDraft()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text("Удалить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Черновик «${state.activeDraft.name}» будет удалён без сохранения в историю.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = formBottomNavContentPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick creation tools bar
        item(key = "program_tools_bar", contentType = "tools_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem()
                    .staggeredAppear(index = 0, key = "workouts_tools"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickCreationToolCard(
                    title = "Направления",
                    subtitle = "15 готовых",
                    icon = Icons.Rounded.Explore,
                    accent = colors.mintPrimary,
                    onClick = onOpenDirections,
                    modifier = Modifier.weight(1f),
                )
                QuickCreationToolCard(
                    title = "Генератор",
                    subtitle = "Авто-сплит",
                    icon = Icons.Rounded.Bolt,
                    accent = colors.mintSoft,
                    onClick = onOpenGenerator,
                    modifier = Modifier.weight(1f),
                )
                QuickCreationToolCard(
                    title = "Создать",
                    subtitle = "Вручную",
                    icon = Icons.Rounded.Add,
                    accent = colors.mintSoft,
                    onClick = onOpenCreateProgram,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (state.isLoading && state.programs.isEmpty()) {
            items(3, key = { "prog_skeleton_$it" }, contentType = { "skeleton" }) { idx ->
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (idx == 0) 130.dp else 96.dp)
                        .animateItem(),
                    shape = RoundedCornerShape(20.dp),
                )
            }
            return@LazyColumn
        }

        // Active Draft banner with direct resume into Active Workout Player
        state.activeDraft?.let { draft ->
            item(key = "active_draft", contentType = "active_draft") {
                val totalSets = draft.exercises.filter { it.skipped != true }.sumOf { it.sets.size }
                val doneSets = draft.exercises.filter { it.skipped != true }.sumOf { ex -> ex.sets.count { it.completed } }
                FormSurfaceCard(
                    contentPadding = 14.dp,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(index = 1, key = "workouts_draft")
                        .pressScale(targetScale = 0.985f)
                        .clickable(onClick = onResumeActiveDraft),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "АКТИВНАЯ ТРЕНИРОВКА",
                                    color = colors.mintPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                )
                                ActiveDraftTimerBadge(timersState = timersState)
                            }
                            Text(
                                text = draft.name,
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Выполнено подходов: $doneSets из $totalSets · Упражнений: ${draft.exercises.size}",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        IconButton(
                            onClick = { showDiscardDraftDialog = true },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "Отменить черновик",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FormPrimaryMintButton(onClick = onResumeActiveDraft) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = colors.canvasBg,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Продолжить тренировку",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        }

        // Today's Plan Hero Card
        state.todayPlan?.let { today ->
            if (today.programId != null && today.matchingWorkoutDay != null) {
                val activeProg = state.programs.firstOrNull { it.id == today.programId }
                if (activeProg != null) {
                    item(key = "today_plan_hero", contentType = "today_plan") {
                        TodayProgramLaunchCard(
                            todayPlan = today,
                            program = activeProg,
                            onStartPreview = {
                                onOpenWorkoutPreview(activeProg, today.matchingWorkoutDay)
                            },
                            modifier = Modifier
                                .animateItem()
                                .staggeredAppear(index = 2, key = "workouts_today"),
                        )
                    }
                }
            }
        }

        // Status filter pills
        item(key = "program_status_filters", contentType = "status_filters") {
            LazyRow(
                modifier = Modifier
                    .animateItem()
                    .staggeredAppear(index = 3, key = "workouts_filters")
                    .preventParentHorizontalSwipe(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(ProgramFilterStatus.entries, key = { it.name }) { filterStatus ->
                    val count = state.statusCounts[filterStatus] ?: 0
                    EmeraldSelectChip(
                        label = "${filterStatus.labelRu} ($count)",
                        selected = state.programFilter == filterStatus,
                        onClick = { onSelectFilter(filterStatus) },
                        accentColor = colors.mintPrimary,
                        inModalSheet = false,
                    )
                }
            }
        }

        if (state.filteredPrograms.isEmpty()) {
            item(key = "programs_empty", contentType = "programs_empty") {
                FormSurfaceCard(
                    contentPadding = 20.dp,
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(index = 4, key = "workouts_empty"),
                ) {
                    Text(
                        text = if (state.programs.isEmpty()) "Программ пока нет" else "Нет программ в этом статусе",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Выберите готовое направление, запустите алгоритмический генератор под ваш инвентарь или соберите программу вручную.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FormPrimaryMintButton(onClick = onOpenDirections) {
                        Text(
                            text = "Выбрать направление",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }
            }
        } else {
            // Horizontal selector if multiple programs
            item(key = "program_selector_carousel", contentType = "program_carousel") {
                LazyRow(
                    modifier = Modifier
                        .animateItem()
                        .staggeredAppear(index = 4, key = "workouts_carousel")
                        .preventParentHorizontalSwipe(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.filteredPrograms, key = { it.id }) { prog ->
                        val isSelected = prog.id == state.selectedProgram?.id
                        val statusAccent = programStatusColor(prog.status)
                        Surface(
                            modifier = Modifier
                                .width(220.dp)
                                .animateItem()
                                .pressScale(targetScale = 0.97f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onSelectProgram(prog.id) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) colors.surfaceElevated else colors.surfaceCard,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isSelected) colors.mintPrimary else colors.borderSubtle,
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusBadgePill(
                                        label = programStatusLabelRu(prog.status),
                                        accentColor = statusAccent,
                                    )
                                    Text(
                                        text = "${prog.workouts.size} дн",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                Text(
                                    text = prog.name,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = prog.goal,
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }

            state.selectedProgram?.let { selectedProg ->
                item(key = "selected_program_header_${selectedProg.id}", contentType = "program_header") {
                    val liveStats = remember(selectedProg, state.completedSessions) {
                        computeLiveStats(selectedProg)
                    }
                    SelectedProgramDetailCard(
                        program = selectedProg,
                        stats = liveStats,
                        onEdit = { onEditProgram(selectedProg) },
                        onManage = { onManageProgram(selectedProg.id) },
                        modifier = Modifier
                            .animateItem()
                            .staggeredAppear(index = 5, key = "workouts_prog_${selectedProg.id}"),
                    )
                }

                itemsIndexed(
                    items = selectedProg.workouts,
                    key = { _, it -> "${selectedProg.id}_${it.id}" },
                    contentType = { _, _ -> "program_day" },
                ) { idx, day ->
                    val expanded = expandedDayId == day.id
                    ProgramDayCard(
                        day = day,
                        expanded = expanded,
                        onToggleExpand = {
                            expandedDayId = if (expanded) null else day.id
                        },
                        onStartPreview = { onOpenWorkoutPreview(selectedProg, day) },
                        modifier = Modifier
                            .animateItem()
                            .staggeredAppear(index = 6 + idx, key = "workouts_day_${selectedProg.id}_${day.id}"),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveDraftTimerBadge(
    timersState: StateFlow<WorkoutTimersUiState>,
) {
    val colors = FormTheme.colors
    val timers by timersState.collectAsStateWithLifecycle()
    Text(
        text = WorkoutDurationCalculator.formatStopwatch(timers.activeDraftElapsedSeconds),
        color = colors.mintSoft,
        style = TabularMetricStyle.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        ),
    )
    if (timers.restRemainingSeconds > 0) {
        Text(
            text = "· Отдых ${WorkoutDurationCalculator.formatStopwatch(timers.restRemainingSeconds)}",
            color = colors.warning,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun QuickCreationToolCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .pressScale(targetScale = 0.95f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TodayProgramLaunchCard(
    todayPlan: TodayPlanResolved,
    program: WorkoutProgram,
    onStartPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(
        contentPadding = 16.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "ПО ПЛАНУ СЕГОДНЯ",
                    color = colors.mintPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    text = todayPlan.dayName,
                    color = colors.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = program.name,
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            if (todayPlan.hasCompletedToday) {
                StatusBadgePill(label = "Выполнено", accentColor = colors.mintPrimary)
            } else if (todayPlan.isRestDay) {
                StatusBadgePill(label = "День отдыха", accentColor = colors.textSecondary)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        FormPrimaryMintButton(onClick = onStartPreview) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = colors.canvasBg,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (todayPlan.hasCompletedToday) "Повторить тренировку" else "Подготовить и начать",
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun SelectedProgramDetailCard(
    program: WorkoutProgram,
    stats: ProgramCompletionStats,
    onEdit: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val statusColor = programStatusColor(program.status)

    FormSurfaceCard(
        contentPadding = 18.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadgePill(
                        label = programStatusLabelRu(program.status),
                        accentColor = statusColor,
                    )
                    if (program.direction != null) {
                        StatusBadgePill(
                            label = if (program.direction == ActiveDirection.MOBILITY) "Мобильность" else "Программы",
                            accentColor = if (program.direction == ActiveDirection.MOBILITY) colors.mintPrimary else colors.mintSoft,
                        )
                    }
                }
                Text(
                    text = program.name,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = program.goal,
                    color = colors.mintSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (program.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = program.description,
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        if (program.weeklyProgressionPlan.isNotEmpty()) {
            val deloadWeeks = program.weeklyProgressionPlan
                .filter { it.isDeload }
                .joinToString(", ") { "${it.weekNumber}-й" }
            val cycleSummary = buildString {
                append("Цикл прогрессии: ${program.weeklyProgressionPlan.size} нед.")
                if (deloadWeeks.isNotEmpty()) append(" · разгрузка на $deloadWeeks нед.")
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = cycleSummary,
                color = colors.mintSoft,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderElevated, RoundedCornerShape(14.dp))
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ProgramStatMetric(
                label = "Сессии",
                value = stats.totalWorkoutsCompleted,
                modifier = Modifier.weight(1f),
            )
            ProgramStatMetric(
                label = "Тоннаж кг",
                value = stats.totalVolumeKg.roundToInt(),
                modifier = Modifier.weight(1f),
            )
            ProgramStatMetric(
                label = "Минуты",
                value = stats.totalDurationMinutes,
                modifier = Modifier.weight(1f),
            )
            ProgramStatMetric(
                label = "Рекорды",
                value = stats.personalRecordsCount,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormElevatedActionButton(
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Редактировать",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            FormElevatedActionButton(
                onClick = onManage,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Управление",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun ProgramStatMetric(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AnimatedCountText(
            value = value,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProgramDayCard(
    day: ProgramWorkoutDay,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onStartPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    FormSurfaceCard(
        contentPadding = 16.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .pressScale(targetScale = 0.985f)
            .clickable(onClick = onToggleExpand),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = day.dayName,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${day.exercises.size} упражнений · ~${day.estimatedDuration} мин",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textSecondary,
            )
        }

        if (day.targetMuscleGroups.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                day.targetMuscleGroups.forEach { muscle ->
                    StatusBadgePill(
                        label = MuscleNormalizer.displayNameRu(muscle.rawKey),
                        accentColor = colors.mintSoft,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = when {
                animationMode.isOff -> EnterTransition.None
                !animationMode.allowsFullMotion -> fadeIn(FormMotion.enterTween(140))
                else -> fadeIn(FormMotion.enterTween(FormMotion.DURATION_FAST_MS)) + expandVertically()
            },
            exit = when {
                animationMode.isOff -> ExitTransition.None
                !animationMode.allowsFullMotion -> fadeOut(FormMotion.exitTween(110))
                else -> fadeOut(FormMotion.exitTween(120)) + shrinkVertically()
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                day.exercises.forEachIndexed { idx, ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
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
                                text = "${idx + 1}. ${ex.name}",
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey),
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${ex.sets} × ${ex.reps}",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            val subtitle = if (ex.isBodyweight) {
                                "${ex.restSeconds}с"
                            } else if (ex.targetWeight > 0.0) {
                                "${formatWeightKg(ex.targetWeight)} · ${ex.restSeconds}с"
                            } else {
                                "авто · ${ex.restSeconds}с"
                            }
                            Text(
                                text = subtitle,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                FormPrimaryMintButton(onClick = onStartPreview) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Начать тренировку",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgramManagementSheet(
    sheetState: ProgramManagementSheetState,
    onDismiss: () -> Unit,
    onSetStatus: (ProgramStatus) -> Unit,
    onEditProgram: () -> Unit,
    onOpenChangeGoal: () -> Unit,
    onUpdateGoal: (String) -> Unit,
    onDuplicate: () -> Unit,
    onSyncSchedule: () -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val program = sheetState.program
    var goalInput by remember(program.id, sheetState.showChangeGoalDialog) {
        mutableStateOf(program.goal)
    }

    if (sheetState.showConfirmDelete) {
        FormCompactDialog(
            onDismissRequest = onDismiss,
            title = "Удалить программу?",
            icon = Icons.Rounded.Delete,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Отмена")
                }
                TextButton(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text("Удалить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Программа «${program.name}» будет удалена из списка. Завершённые тренировочные сессии в истории сохранятся.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        return
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = program.name,
        subtitle = if (sheetState.showChangeGoalDialog) {
            "Изменение цели программы"
        } else {
            "Управление статусом, расписанием и копированием"
        },
        size = FormCardSheetSize.MEDIUM,
        leadingIcon = if (sheetState.showChangeGoalDialog) Icons.Rounded.Tune else Icons.Rounded.Settings,
        footer = if (sheetState.showChangeGoalDialog) {
            {
                FormPrimaryMintButton(
                    onClick = { onUpdateGoal(goalInput.trim().ifEmpty { program.goal }) },
                ) {
                    Text(
                        text = "Обновить цель",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        } else {
            null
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (sheetState.showChangeGoalDialog) {
                FormSection(title = "Новая цель программы") {
                    GoalChipsSelector(selectedGoal = goalInput, onSelectGoal = { goalInput = it })
                }
                FormSheetTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it },
                    label = "Текст цели",
                )
            } else {
                if (program.status != ProgramStatus.ACTIVE) {
                    ProgramManagementActionRow(
                        label = "Сделать активной",
                        icon = Icons.Rounded.PlayArrow,
                        accent = colors.mintPrimary,
                        onClick = { onSetStatus(ProgramStatus.ACTIVE) },
                    )
                }
                if (program.status != ProgramStatus.PAUSED) {
                    ProgramManagementActionRow(
                        label = "Поставить на паузу",
                        icon = Icons.Rounded.Pause,
                        accent = colors.warning,
                        onClick = { onSetStatus(ProgramStatus.PAUSED) },
                    )
                }
                if (program.status != ProgramStatus.COMPLETED) {
                    ProgramManagementActionRow(
                        label = "Отметить завершённой",
                        icon = Icons.Rounded.CheckCircle,
                        accent = colors.mintSoft,
                        onClick = { onSetStatus(ProgramStatus.COMPLETED) },
                    )
                }
                if (program.status != ProgramStatus.ARCHIVED) {
                    ProgramManagementActionRow(
                        label = "Перенести в архив",
                        icon = Icons.Rounded.Archive,
                        accent = colors.textSecondary,
                        onClick = { onSetStatus(ProgramStatus.ARCHIVED) },
                    )
                }

                ProgramManagementActionRow(
                    label = "Редактировать дни и упражнения",
                    icon = Icons.Rounded.Edit,
                    accent = colors.textPrimary,
                    onClick = onEditProgram,
                )
                ProgramManagementActionRow(
                    label = "Изменить цель программы",
                    icon = Icons.Rounded.Tune,
                    accent = colors.textPrimary,
                    onClick = onOpenChangeGoal,
                )
                ProgramManagementActionRow(
                    label = "Синхронизировать с расписанием недели",
                    icon = Icons.Rounded.CalendarMonth,
                    accent = colors.mintPrimary,
                    onClick = onSyncSchedule,
                )
                ProgramManagementActionRow(
                    label = "Дублировать программу",
                    icon = Icons.Rounded.ContentCopy,
                    accent = colors.textPrimary,
                    onClick = onDuplicate,
                )
                ProgramManagementActionRow(
                    label = "Удалить программу",
                    icon = Icons.Rounded.Delete,
                    accent = colors.danger,
                    onClick = onRequestDelete,
                )
            }
        }
    }
}

@Composable
private fun ProgramManagementActionRow(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    FormListRow(
        title = label,
        titleColor = accent,
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun WorkoutLaunchPreviewSheet(
    preview: WorkoutLaunchPreviewState,
    weightUnit: WeightUnit = WeightUnit.KG,
    onAttemptLaunch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val eval = preview.safetyEvaluation
    val blockedByIndex = remember(eval.blockedExercises) {
        eval.blockedExercises.associateBy { it.index }
    }
    val canTapLaunch = eval.allowed || eval.requiresWellbeingUpdate

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = preview.day.dayName,
        subtitle = "${preview.program.name} · ~${preview.day.estimatedDuration} мин",
        size = FormCardSheetSize.MEDIUM,
        leadingIcon = Icons.Rounded.FitnessCenter,
        footer = {
            FormPrimaryMintButton(
                enabled = canTapLaunch,
                onClick = {
                    if (canTapLaunch) onAttemptLaunch()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (canTapLaunch) colors.canvasBg else colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        eval.requiresWellbeingUpdate -> "Проверить самочувствие и начать"
                        eval.allowed -> "Начать тренировку"
                        else -> "Запуск заблокирован Safety Guard"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SafetyNoticeCard(
                vetoReasons = eval.vetoReasons,
                advisories = eval.advisories,
                conservativeMode = eval.conservativeMode,
            )

            if (preview.program.weeklyProgressionPlan.isNotEmpty()) {
                val firstWeek = preview.program.weeklyProgressionPlan.first()
                Text(
                    text = "${firstWeek.titleRu}: ${firstWeek.noteRu}",
                    color = colors.mintSoft,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }

            FormSection(title = "План упражнений и рабочие веса") {
                preview.day.exercises.forEachIndexed { idx, ex ->
                    val rec: StartingWeightRecommendation? = preview.weightRecommendations[idx]
                    val progRec = preview.progressionRecommendations[idx]
                    val isTimed = ex.isTimed || ProgressionEngine.isTimedExercise(ex.exerciseId, ex.name)
                    val isUnilateral = ProgressionEngine.isUnilateralExercise(ex.exerciseId, ex.name)
                    val setsCount = progRec?.recommendedSets ?: ex.sets
                    val repsTarget = progRec?.recommendedReps ?: ex.reps
                    val blockedItem = blockedByIndex[idx]
                    val isBlocked = blockedItem != null

                    Surface(
                        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                        color = if (isBlocked) colors.inspectorSkippedBg else colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isBlocked) colors.danger.copy(alpha = 0.55f) else colors.borderSubtle,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${ex.name}",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (isTimed) "$setsCount × $repsTarget сек" else "$setsCount × $repsTarget",
                                    color = colors.mintPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey),
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )

                            val weightLabel = when {
                                progRec != null && isTimed -> "На время"
                                progRec != null && progRec.isBodyweightOnly -> "Свой вес"
                                progRec != null && progRec.recommendedWeightKg > 0.0 ->
                                    "${ProfileEngine.formatWeight(progRec.recommendedWeightKg, weightUnit)} ${ProfileEngine.weightUnitLabelRu(weightUnit)}"
                                rec != null -> rec.displayLabel
                                else -> null
                            }

                            if (weightLabel != null || isUnilateral || rec?.usedTrialRamp == true) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (weightLabel != null) {
                                        StatusBadgePill(
                                            label = weightLabel,
                                            accentColor = colors.mintPrimary,
                                        )
                                    }
                                    if (isUnilateral) {
                                        StatusBadgePill(
                                            label = "На сторону",
                                            accentColor = colors.mintSoft,
                                        )
                                    }
                                    if (rec?.usedTrialRamp == true) {
                                        StatusBadgePill(
                                            label = "Пробный старт",
                                            accentColor = colors.warning,
                                        )
                                    }
                                }
                            }
                            val hintText = progRec?.rationaleRu?.takeIf { it.isNotBlank() }
                                ?: rec?.reason?.takeIf { it.isNotBlank() }
                            if (!hintText.isNullOrBlank()) {
                                Text(
                                    text = "Рекомендация: $hintText",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                )
                            }

                            if (isBlocked && blockedItem != null && blockedItem.decision.vetoReasons.isNotEmpty()) {
                                Text(
                                    text = "Заблокировано: ${blockedItem.decision.vetoReasons.first()}",
                                    color = colors.danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            if (eval.requiresWellbeingUpdate && eval.stalePainAreas.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.warning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                            text = "Требуется подтверждение самочувствия: прошлые отметки о боли старше 2 дней.",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StalePainConfirmationDialog(
    preview: WorkoutLaunchPreviewState,
    onPainCleared: () -> Unit,
    onPainPersists: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val areasText = preview.safetyEvaluation.stalePainAreas.joinToString("\n") { area ->
        val label = if (area.areaType == "general") {
            "Общая суставная боль"
        } else {
            MuscleNormalizer.displayNameRu(area.zoneKey)
        }
        "• $label: уровень ${area.level}/10 (${area.daysAgo} дн. назад)"
    }

    FormCompactDialog(
        onDismissRequest = onDismiss,
        title = "Обновить статус самочувствия?",
        icon = Icons.Rounded.WarningAmber,
        iconTint = colors.warning,
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text("Отмена")
            }
            TextButton(
                onClick = onPainPersists,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.warning),
            ) {
                Text("Боль есть", fontWeight = FontWeight.Bold)
            }
            TextButton(
                onClick = onPainCleared,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
            ) {
                Text("Боль прошла", fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Text(
            text = "В недавних чек-инах были отмечены болевые зоны:",
            color = colors.textSecondary,
            fontSize = 13.sp,
        )
        Text(
            text = areasText,
            color = colors.warning,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        Text(
            text = "Подтвердите текущее состояние перед запуском силовой сессии.",
            color = colors.textSecondary,
            fontSize = 12.sp,
        )
    }
}

private fun programStatusLabelRu(status: ProgramStatus): String = when (status) {
    ProgramStatus.ACTIVE -> "Активна"
    ProgramStatus.PAUSED -> "На паузе"
    ProgramStatus.COMPLETED -> "Завершена"
    ProgramStatus.ARCHIVED -> "В архиве"
}

@Composable
private fun programStatusColor(status: ProgramStatus): Color {
    val colors = FormTheme.colors
    return when (status) {
        ProgramStatus.ACTIVE -> colors.mintPrimary
        ProgramStatus.PAUSED -> colors.warning
        ProgramStatus.COMPLETED -> colors.mintSoft
        ProgramStatus.ARCHIVED -> colors.textSecondary
    }
}

private fun formatWeightKg(weight: Double): String =
    if (weight % 1.0 == 0.0) "${weight.roundToInt()} кг" else "${(weight * 10.0).roundToInt() / 10.0} кг"
