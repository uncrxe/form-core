package com.formcore.feature.workouts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Shield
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.model.AppSettings
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.SetType
import com.formcore.core.model.WorkoutExercise
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal sealed interface RestPickerTarget {
    data class Exercise(val exerciseIndex: Int) : RestPickerTarget
    data object ActiveTimer : RestPickerTarget
}

@Suppress("UNUSED_PARAMETER")
@Composable
fun ActiveWorkoutPlayerScreen(
    playerState: ActiveWorkoutPlayerUiState,
    timersState: StateFlow<WorkoutTimersUiState>,
    allCatalogExercises: List<ExerciseLibraryItem>,
    profileBodyWeightKg: Double?,
    appSettings: AppSettings,
    effects: Flow<ActiveWorkoutEffect>,
    onCollapse: () -> Unit,
    onSelectExerciseIndex: (Int) -> Unit,
    onPreviousExercise: () -> Unit,
    onNextExercise: () -> Unit,
    onToggleWorkoutPause: () -> Unit,
    onWeightChanged: (Int, Int, Double?) -> Unit,
    onCommitWeight: (Int, Int) -> Unit,
    onAdjustWeight: (Int, Int, Double) -> Unit,
    onConfirmPendingWeightJump: () -> Unit,
    onDismissPendingWeightJump: () -> Unit,
    onRepsChanged: (Int, Int, Int) -> Unit,
    onAdjustReps: (Int, Int, Int) -> Unit,
    onSetNoteChanged: (Int, Int, String) -> Unit = { _, _, _ -> },
    onSetRirChanged: (Int, Int, Int?) -> Unit = { _, _, _ -> },
    onSetRpeChanged: (Int, Int, Int?) -> Unit = { _, _, _ -> },
    onSetTypeChanged: (Int, Int, SetType) -> Unit = { _, _, _ -> },
    onToggleSetComplete: (Int, Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onDeleteSet: (Int, Int) -> Unit,
    onUndoDeleteSet: () -> Unit,
    onDismissUndoDeleteSet: () -> Unit,
    onDismissSafetyVeto: () -> Unit,
    onToggleSkipExercise: (Int) -> Unit,
    onUpdateExerciseRestSeconds: (Int, Int) -> Unit,
    onStartExerciseRestTimerWithDuration: (Int, Int) -> Unit,
    onOpenJumpSheet: () -> Unit,
    onDismissJumpSheet: () -> Unit,
    onOpenAddExerciseSheet: () -> Unit,
    onDismissAddExerciseSheet: () -> Unit,
    onAddExerciseToWorkout: (ExerciseLibraryItem) -> Unit,
    onRemoveExercise: (Int) -> Unit,
    onStartRestTimer: (Int) -> Unit,
    onToggleRestTimerPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onSetRestTimerPreset: (Int) -> Unit,
    onSkipRestTimer: () -> Unit,
    onUpdateNotes: (String) -> Unit,
    onUpdateSessionRpe: (Int?) -> Unit,
    onRequestFinish: () -> Unit,
    onConfirmFinish: (String?, Int?) -> Unit,
    onDismissFinish: () -> Unit,
    onRequestCancel: () -> Unit,
    onConfirmCancel: () -> Unit,
    onDismissCancel: () -> Unit,
    onFlushState: () -> Unit,
    soundEnabled: Boolean = true,
    onToggleSound: () -> Unit = {},
    modifier: Modifier = Modifier,
    storageWarning: String? = null,
    equipmentList: List<com.formcore.core.model.EquipmentItem> = emptyList(),
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val session = playerState.session
    val exercises = session.exercises
    val listState = rememberLazyListState()

    val bannerEnter = when {
        animationMode.isOff -> EnterTransition.None
        !animationMode.allowsFullMotion -> fadeIn(FormMotion.enterTween(140))
        else -> fadeIn(FormMotion.enterTween(FormMotion.DURATION_FAST_MS)) + expandVertically()
    }
    val bannerExit = when {
        animationMode.isOff -> ExitTransition.None
        !animationMode.allowsFullMotion -> fadeOut(FormMotion.exitTween(110))
        else -> fadeOut(FormMotion.exitTween(120)) + shrinkVertically()
    }

    var invalidSetPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var restPickerTarget by remember { mutableStateOf<RestPickerTarget?>(null) }
    var anatomyExerciseIndex by remember { mutableStateOf<Int?>(null) }
    var previousExercisesCount by remember(session.id) { mutableIntStateOf(exercises.size) }

    val collapseWithBlur = {
        focusManager.clearFocus()
        onCollapse()
    }

    BackHandler(onBack = collapseWithBlur)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                if (event == Lifecycle.Event.ON_STOP) {
                    focusManager.clearFocus()
                }
                onFlushState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            onFlushState()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(effects) {
        effects.collect { effect ->
            if (effect is ActiveWorkoutEffect.ValidationError) {
                invalidSetPair = effect.exerciseIndex to effect.setIndex
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    LaunchedEffect(exercises, invalidSetPair) {
        val pair = invalidSetPair ?: return@LaunchedEffect
        val reps = exercises.getOrNull(pair.first)?.sets?.getOrNull(pair.second)?.reps ?: 0
        if (reps > 0) {
            invalidSetPair = null
        }
    }

    LaunchedEffect(exercises.size) {
        if (exercises.size > previousExercisesCount && exercises.isNotEmpty()) {
            listState.animateScrollToItem(exercises.lastIndex)
        }
        previousExercisesCount = exercises.size
    }

    val catalogLookup = remember(allCatalogExercises) {
        CatalogLookup(
            byId = allCatalogExercises.associateBy { it.id },
            byNameLower = allCatalogExercises.associateBy { it.name.trim().lowercase() },
            customExercises = allCatalogExercises.filter { it.isCustom },
        )
    }

    val navBarBottomPadding = if (playerState.restTimer == null) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .statusBarsPadding()
            .imePadding(),
    ) {
        ActivePlayerTopBar(
            timersState = timersState,
            isPaused = playerState.isWorkoutTimerPaused,
            isSaving = playerState.isSavingFinish,
            onTogglePause = onToggleWorkoutPause,
            onFinish = {
                focusManager.clearFocus()
                onRequestFinish()
            },
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(ActivePlayerTokens.borderThickness)
                .background(colors.borderSubtle),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .miuixOverscroll(),
            contentPadding = PaddingValues(
                start = ActivePlayerTokens.screenHorizontalPadding,
                end = ActivePlayerTokens.screenHorizontalPadding,
                top = ActivePlayerTokens.screenVerticalPadding,
                bottom = ActivePlayerTokens.screenVerticalPadding + navBarBottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(ActivePlayerTokens.cardSpacing),
        ) {
            if (!storageWarning.isNullOrBlank()) {
                item(key = "banner_storage", contentType = "banner") {
                    AnimatedVisibility(visible = true, enter = bannerEnter, exit = bannerExit) {
                        PlayerAlertBanner(
                            text = storageWarning,
                            icon = Icons.Rounded.WarningAmber,
                            accent = colors.warning,
                        )
                    }
                }
            }

            if (!playerState.safetyVetoBanner.isNullOrBlank()) {
                item(key = "banner_safety_veto", contentType = "banner") {
                    AnimatedVisibility(visible = true, enter = bannerEnter, exit = bannerExit) {
                        PlayerAlertBanner(
                            text = playerState.safetyVetoBanner,
                            icon = Icons.Rounded.WarningAmber,
                            accent = colors.danger,
                            actionLabel = "Ок",
                            onAction = onDismissSafetyVeto,
                        )
                    }
                }
            }

            if (playerState.deletedSetUndo != null) {
                item(key = "banner_undo_set", contentType = "banner") {
                    val undo = playerState.deletedSetUndo
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(ActivePlayerTokens.bannerCornerRadius),
                        color = colors.surfaceCard,
                        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Подход №${undo.originalIndex + 1} удалён",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = onUndoDeleteSet) {
                                    Text("Вернуть", color = colors.mintPrimary, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = onDismissUndoDeleteSet,
                                    modifier = Modifier.size(32.dp),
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

            if (playerState.conservativeMode || playerState.safetyAdvisories.isNotEmpty()) {
                item(key = "banner_advisory", contentType = "banner") {
                    val msg = playerState.safetyAdvisories.firstOrNull()
                        ?: "Консервативный режим Safety Guard: работайте с запасом по технике."
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(ActivePlayerTokens.bannerCornerRadius),
                        color = colors.surfaceCard,
                        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderSubtle),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = msg,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                            )
                        }
                    }
                }
            }

            if (exercises.isEmpty()) {
                item(key = "empty_workout", contentType = "empty") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(ActivePlayerTokens.cardCornerRadius),
                        color = colors.surfaceCard,
                        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderSubtle),
                    ) {
                        Column(
                            modifier = Modifier.padding(ActivePlayerTokens.cardPadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "В этой тренировке пока нет упражнений",
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Выберите упражнение из каталога ниже, чтобы начать тренировку.",
                                color = colors.textSecondary,
                                fontSize = 13.sp,
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = exercises,
                    key = { idx, ex -> "${ex.id}_$idx" },
                    contentType = { _, _ -> "workout_exercise_card" },
                ) { idx, ex ->
                    val catalogMatch = remember(ex.exerciseId, ex.name, catalogLookup) {
                        catalogLookup.find(ex)
                    }
                    ActiveWorkoutExerciseCard(
                        exercise = ex,
                        exerciseIndex = idx,
                        totalExercises = exercises.size,
                        catalogMatch = catalogMatch,
                        customExercises = catalogLookup.customExercises,
                        equipmentList = equipmentList,
                        appSettings = appSettings,
                        invalidSetIndex = invalidSetPair?.takeIf { it.first == idx }?.second,
                        canRemoveExercise = exercises.size > 1,
                        conservativeMode = playerState.conservativeMode,
                        onOpenAnatomy = { anatomyExerciseIndex = idx },
                        onRemoveExercise = {
                            focusManager.clearFocus()
                            onRemoveExercise(idx)
                        },
                        onToggleSkip = {
                            focusManager.clearFocus()
                            onToggleSkipExercise(idx)
                        },
                        onToggleSetComplete = { setIdx ->
                            focusManager.clearFocus()
                            onToggleSetComplete(idx, setIdx)
                        },
                        onWeightChanged = { setIdx, newWeightKg ->
                            onWeightChanged(idx, setIdx, newWeightKg)
                        },
                        onCommitWeight = { setIdx ->
                            onCommitWeight(idx, setIdx)
                        },
                        onAdjustWeight = { setIdx, deltaKg ->
                            focusManager.clearFocus()
                            onAdjustWeight(idx, setIdx, deltaKg)
                        },
                        onRepsChanged = { setIdx, newReps ->
                            onRepsChanged(idx, setIdx, newReps)
                        },
                        onAdjustReps = { setIdx, deltaReps ->
                            focusManager.clearFocus()
                            onAdjustReps(idx, setIdx, deltaReps)
                        },
                        onSetRirChanged = { setIdx, rir ->
                            focusManager.clearFocus()
                            onSetRirChanged(idx, setIdx, rir)
                        },
                        onSetRpeChanged = { setIdx, rpe ->
                            focusManager.clearFocus()
                            onSetRpeChanged(idx, setIdx, rpe)
                        },
                        onSetTypeChanged = { setIdx, setType ->
                            focusManager.clearFocus()
                            onSetTypeChanged(idx, setIdx, setType)
                        },
                        onAddSet = {
                            focusManager.clearFocus()
                            onAddSet(idx)
                        },
                        onOpenRestPicker = {
                            focusManager.clearFocus()
                            restPickerTarget = RestPickerTarget.Exercise(idx)
                        },
                    )
                }
            }

            item(key = "add_exercise_catalog_button", contentType = "footer_button") {
                AddExerciseFromCatalogButton(
                    onClick = {
                        focusManager.clearFocus()
                        onOpenAddExerciseSheet()
                    },
                )
            }
        }

        var lastRestTimer by remember { mutableStateOf<RestTimerState?>(playerState.restTimer) }
        if (playerState.restTimer != null) {
            lastRestTimer = playerState.restTimer
        }
        val activeTimerAnimationMode = LocalAnimationMode.current
        AnimatedVisibility(
            visible = playerState.restTimer != null,
            enter = if (activeTimerAnimationMode.isOff) {
                EnterTransition.None
            } else {
                slideInVertically(
                    animationSpec = FormMotion.SpringSheetOffset,
                    initialOffsetY = { it },
                ) + fadeIn(animationSpec = FormMotion.SpringSheet)
            },
            exit = if (activeTimerAnimationMode.isOff) {
                ExitTransition.None
            } else {
                slideOutVertically(
                    animationSpec = FormMotion.SpringSheetOffset,
                    targetOffsetY = { it },
                ) + fadeOut(animationSpec = FormMotion.SpringSheet)
            },
        ) {
            lastRestTimer?.let { restTimer ->
                Surface(
                    color = colors.surfaceCard,
                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderSubtle),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(
                                horizontal = ActivePlayerTokens.screenHorizontalPadding,
                                vertical = 10.dp,
                            ),
                    ) {
                        ActiveRestTimerCard(
                            timer = restTimer,
                            timersState = timersState,
                            isRestTimerPaused = playerState.isRestTimerPaused,
                            soundEnabled = soundEnabled,
                            onToggleSound = onToggleSound,
                            onToggleRestTimerPause = onToggleRestTimerPause,
                            onAdjustRestTimer = onAdjustRestTimer,
                            onOpenTimePicker = { restPickerTarget = RestPickerTarget.ActiveTimer },
                            onSkipRestTimer = onSkipRestTimer,
                        )
                    }
                }
            }
        }
    }

    // Rest Duration Picker Dialog (strictly separated: exercise rest vs active footer timer)
    restPickerTarget?.let { target ->
        val targetExercise = (target as? RestPickerTarget.Exercise)?.let { exercises.getOrNull(it.exerciseIndex) }
        val initialSeconds = when (target) {
            is RestPickerTarget.Exercise -> targetExercise?.restSeconds ?: appSettings.defaultRestSeconds
            RestPickerTarget.ActiveTimer -> playerState.restTimer?.totalSeconds ?: appSettings.defaultRestSeconds
        }
        RestDurationPickerDialog(
            target = target,
            currentSeconds = initialSeconds,
            onSelectSeconds = { sec ->
                when (target) {
                    is RestPickerTarget.Exercise -> {
                        if (targetExercise != null) {
                            onUpdateExerciseRestSeconds(target.exerciseIndex, sec)
                        }
                    }
                    RestPickerTarget.ActiveTimer -> onSetRestTimerPreset(sec)
                }
                restPickerTarget = null
            },
            onStartTimerWithSeconds = { sec ->
                when (target) {
                    is RestPickerTarget.Exercise -> {
                        if (targetExercise != null) {
                            onStartExerciseRestTimerWithDuration(target.exerciseIndex, sec)
                        } else {
                            onSetRestTimerPreset(sec)
                        }
                    }
                    RestPickerTarget.ActiveTimer -> onSetRestTimerPreset(sec)
                }
                restPickerTarget = null
            },
            onDismiss = { restPickerTarget = null },
        )
    }

    // Add Exercise Catalog Bottom Sheet
    if (playerState.showAddExerciseSheet) {
        AddExerciseToWorkoutBottomSheet(
            allExercises = allCatalogExercises,
            onSelectExercise = onAddExerciseToWorkout,
            onDismiss = onDismissAddExerciseSheet,
        )
    }

    // Safety Guard Weight Jump Confirmation
    playerState.pendingWeightConfirmation?.let { pending ->
        val refWeight = pending.baselineWeightKg.takeIf { it > 0.0 } ?: pending.fallbackWeightKg
        FormCompactDialog(
            onDismissRequest = onDismissPendingWeightJump,
            title = "Подтвердить скачок веса?",
            icon = Icons.Rounded.WarningAmber,
            iconTint = colors.warning,
            buttons = {
                TextButton(
                    onClick = onDismissPendingWeightJump,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Оставить")
                }
                TextButton(
                    onClick = onConfirmPendingWeightJump,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Подтвердить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            val unitLabel = ProfileEngine.weightUnitLabelRu(appSettings.weightUnit)
            Text(
                text = "${pending.exerciseName}: ${ProfileEngine.formatWeight(pending.newWeightKg, appSettings.weightUnit)} $unitLabel",
                color = colors.mintPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            if (refWeight != null && refWeight > 0.0) {
                Text(
                    text = "Предыдущий ориентир: ${ProfileEngine.formatWeight(refWeight, appSettings.weightUnit)} $unitLabel",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            pending.reasons.forEach { reason ->
                Text(
                    text = "• $reason",
                    color = colors.warning,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }

    // Finish Workout Summary Modal
    if (playerState.showFinishSummaryModal) {
        FinishWorkoutSummaryDialog(
            playerState = playerState,
            timersState = timersState,
            profileBodyWeightKg = profileBodyWeightKg,
            weightUnit = appSettings.weightUnit,
            onUpdateNotes = onUpdateNotes,
            onUpdateSessionRpe = onUpdateSessionRpe,
            onConfirmFinish = onConfirmFinish,
            onDismiss = onDismissFinish,
            onRequestCancel = {
                onDismissFinish()
                onRequestCancel()
            },
        )
    }

    // Cancel Confirmation Dialog
    if (playerState.showCancelConfirmDialog) {
        FormCompactDialog(
            onDismissRequest = onDismissCancel,
            title = "Отменить тренировку?",
            icon = Icons.Rounded.DeleteOutline,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = onDismissCancel,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Продолжить")
                }
                TextButton(
                    onClick = onConfirmCancel,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text("Отменить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Черновик «${session.name}» и текущий прогресс этой сессии будут удалены. Завершённые ранее тренировки в истории останутся нетронутыми.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
    }

    // Muscle Anatomy Focus Sheet ("visualize")
    anatomyExerciseIndex?.let { exIdx ->
        val ex = exercises.getOrNull(exIdx)
        if (ex == null) {
            anatomyExerciseIndex = null
        } else {
            val primaryDef = MuscleDefinitions.ALL[ex.targetMuscle]
            val secondaryDefs = ex.secondaryMuscles.mapNotNull { raw ->
                val group = MuscleNormalizer.normalizeMuscleKeyPure(raw)
                val label = MuscleNormalizer.displayNameRu(raw)
                val def = group?.let { MuscleDefinitions.ALL[it] }
                Triple(label, def?.locationRu, def?.functionRu)
            }
            FormCardSheet(
                onDismissRequest = { anatomyExerciseIndex = null },
                title = "Анатомический фокус",
                subtitle = ex.name,
                size = FormCardSheetSize.MEDIUM,
                leadingIcon = Icons.Rounded.AccessibilityNew,
                footer = {
                    FormPrimaryMintButton(onClick = { anatomyExerciseIndex = null }) {
                        Text("Понятно", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.inspectorCompletedBg,
                        border = BorderStroke(
                            ActivePlayerTokens.borderThickness,
                            colors.inspectorCompletedBorder,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Основная мышца: ${primaryDef?.nameRu ?: MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey)}",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            if (primaryDef != null) {
                                Text(
                                    text = primaryDef.locationRu,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                                Text(
                                    text = "Функция: ${primaryDef.functionRu}",
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                    }

                    if (secondaryDefs.isNotEmpty()) {
                        FormSection(title = "Вторичные / синергисты") {
                            secondaryDefs.forEach { (label, _, fn) ->
                                Surface(
                                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                    color = colors.surfaceElevated,
                                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderSubtle),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = label,
                                            color = colors.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        if (!fn.isNullOrBlank()) {
                                            Text(
                                                text = fn,
                                                color = colors.textSecondary,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

internal class CatalogLookup(
    private val byId: Map<String, ExerciseLibraryItem>,
    private val byNameLower: Map<String, ExerciseLibraryItem>,
    val customExercises: List<ExerciseLibraryItem>,
) {
    fun find(ex: WorkoutExercise): ExerciseLibraryItem? =
        byId[ex.exerciseId] ?: byNameLower[ex.name.trim().lowercase()]
}

