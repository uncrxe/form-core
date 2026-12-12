package com.formcore.feature.workouts

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.AnimatedCheckmarkIcon
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.RollingCounterText
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.CoreMath
import com.formcore.core.domain.KG_TO_LBS
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.ProgressionExerciseCategory
import com.formcore.core.domain.RestTimerEngine
import com.formcore.core.domain.WorkoutDurationCalculator
import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

private val REST_DURATION_PRESETS_SECONDS = listOf(30, 60, 90, 120, 180, 240)

private sealed interface RestPickerTarget {
    data class Exercise(val exerciseIndex: Int) : RestPickerTarget
    data object ActiveTimer : RestPickerTarget
}

private enum class NumericEditField {
    WEIGHT,
    REPS,
}

private data class NumericEditTarget(
    val exerciseIndex: Int,
    val setIndex: Int,
    val field: NumericEditField,
    val exerciseName: String,
    val isTimed: Boolean,
)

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
    var numericEditTarget by remember { mutableStateOf<NumericEditTarget?>(null) }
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
                        appSettings = appSettings,
                        invalidSetIndex = invalidSetPair?.takeIf { it.first == idx }?.second,
                        canRemoveExercise = exercises.size > 1,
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
                        onAdjustWeight = { setIdx, deltaKg ->
                            focusManager.clearFocus()
                            onAdjustWeight(idx, setIdx, deltaKg)
                        },
                        onAdjustReps = { setIdx, deltaReps ->
                            focusManager.clearFocus()
                            onAdjustReps(idx, setIdx, deltaReps)
                        },
                        onOpenNumericEdit = { setIdx, field, isTimed ->
                            focusManager.clearFocus()
                            numericEditTarget = NumericEditTarget(
                                exerciseIndex = idx,
                                setIndex = setIdx,
                                field = field,
                                exerciseName = ex.name,
                                isTimed = isTimed,
                            )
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

        if (playerState.restTimer != null) {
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
                        timer = playerState.restTimer,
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

    // Direct Weight / Reps Input Dialog on tap
    numericEditTarget?.let { editTarget ->
        val ex = exercises.getOrNull(editTarget.exerciseIndex)
        val set = ex?.sets?.getOrNull(editTarget.setIndex)
        if (ex == null || set == null) {
            numericEditTarget = null
        } else {
            NumericSetValueDialog(
                target = editTarget,
                currentWeightKg = set.weightKg,
                currentReps = set.reps,
                weightUnit = appSettings.weightUnit,
                onApplyWeight = { newKg ->
                    onWeightChanged(editTarget.exerciseIndex, editTarget.setIndex, newKg)
                    onCommitWeight(editTarget.exerciseIndex, editTarget.setIndex)
                    numericEditTarget = null
                },
                onApplyReps = { newReps ->
                    onRepsChanged(editTarget.exerciseIndex, editTarget.setIndex, newReps)
                    numericEditTarget = null
                },
                onDismiss = { numericEditTarget = null },
            )
        }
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

private class CatalogLookup(
    private val byId: Map<String, ExerciseLibraryItem>,
    private val byNameLower: Map<String, ExerciseLibraryItem>,
    val customExercises: List<ExerciseLibraryItem>,
) {
    fun find(ex: WorkoutExercise): ExerciseLibraryItem? =
        byId[ex.exerciseId] ?: byNameLower[ex.name.trim().lowercase()]
}

@Composable
private fun ActivePlayerTopBar(
    timersState: StateFlow<WorkoutTimersUiState>,
    isPaused: Boolean,
    isSaving: Boolean,
    onTogglePause: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = FormTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = ActivePlayerTokens.screenHorizontalPadding,
                vertical = ActivePlayerTokens.topBarVerticalPadding,
            ),
    ) {
        // Left: Stopwatch Pill (leaf collector avoids full-screen 1 Hz recompositions)
        PlayerStopwatchPill(
            timersState = timersState,
            isPaused = isPaused,
            onTogglePause = onTogglePause,
            modifier = Modifier.align(Alignment.CenterStart),
        )

        // Center: Saved Indicator
        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(ActivePlayerTokens.topSavedDotSize)
                    .clip(CircleShape)
                    .background(if (isSaving) colors.warning else colors.mintPrimary),
            )
            Text(
                text = if (isSaving) "Сохранение" else "Сохранено",
                color = if (isSaving) colors.warning else colors.mintPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }

        // Right: Primary Finish Pill ("ГОТОВО")
        Surface(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .defaultMinSize(minWidth = ActivePlayerTokens.topFinishButtonMinWidth)
                .height(ActivePlayerTokens.topFinishButtonHeight)
                .pressScale(targetScale = 0.95f)
                .clip(CircleShape)
                .clickable(onClick = onFinish),
            shape = CircleShape,
            color = colors.mintPrimary,
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "ГОТОВО",
                    color = colors.canvasBg,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PlayerStopwatchPill(
    timersState: StateFlow<WorkoutTimersUiState>,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val timers by timersState.collectAsStateWithLifecycle()
    val borderColor = if (isPaused) colors.warning.copy(alpha = 0.55f) else colors.activeInsetBorder
    val contentTint = if (isPaused) colors.warning else colors.mintPrimary

    Surface(
        modifier = modifier
            .height(ActivePlayerTokens.topTimerPillHeight)
            .pressScale(targetScale = 0.95f)
            .clip(CircleShape)
            .clickable(onClick = onTogglePause),
        shape = CircleShape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = ActivePlayerTokens.topTimerPillHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Timer,
                contentDescription = if (isPaused) "Возобновить таймер" else "Пауза таймера",
                tint = contentTint,
                modifier = Modifier.size(ActivePlayerTokens.topTimerIconSize),
            )
            Text(
                text = WorkoutDurationCalculator.formatStopwatch(timers.activeDraftElapsedSeconds),
                color = contentTint,
                style = TabularMetricStyle.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ActiveWorkoutExerciseCard(
    exercise: WorkoutExercise,
    exerciseIndex: Int,
    totalExercises: Int,
    catalogMatch: ExerciseLibraryItem?,
    customExercises: List<ExerciseLibraryItem>,
    appSettings: AppSettings,
    invalidSetIndex: Int?,
    canRemoveExercise: Boolean,
    onOpenAnatomy: () -> Unit,
    onRemoveExercise: () -> Unit,
    onToggleSkip: () -> Unit,
    onToggleSetComplete: (Int) -> Unit,
    onAdjustWeight: (Int, Double) -> Unit,
    onAdjustReps: (Int, Int) -> Unit,
    onOpenNumericEdit: (Int, NumericEditField, Boolean) -> Unit,
    onAddSet: () -> Unit,
    onOpenRestPicker: () -> Unit,
) {
    val colors = FormTheme.colors

    val bwOnly = remember(exercise, customExercises) {
        ActiveWorkoutEngine.isExerciseBodyweightOnly(exercise, customExercises)
    }
    val isTimed = remember(exercise) {
        exercise.isTimed || ProgressionEngine.isTimedExercise(exercise.exerciseId, exercise.name)
    }
    val exerciseStepKg = remember(exercise, isTimed, bwOnly, catalogMatch, customExercises, appSettings) {
        val category = when {
            isTimed -> ProgressionExerciseCategory.TIMED
            bwOnly -> ProgressionExerciseCategory.BODYWEIGHT_ONLY
            exercise.isBodyweight -> ProgressionExerciseCategory.WEIGHTED_BODYWEIGHT
            else -> {
                val typeLower = (catalogMatch?.type ?: "").lowercase()
                when {
                    typeLower.contains("изол") -> ProgressionExerciseCategory.ISOLATION
                    typeLower.contains("базов") || typeLower.contains("силов") ||
                        exercise.requiredEquipment == EquipmentCategory.BARBELL ->
                        ProgressionExerciseCategory.COMPOUND
                    else -> ProgressionEngine.classifyExerciseCategory(
                        ProgramExerciseTemplate(
                            exerciseId = exercise.exerciseId,
                            name = exercise.name,
                            targetMuscle = exercise.targetMuscle,
                            secondaryMuscles = exercise.secondaryMuscles,
                            isBodyweight = exercise.isBodyweight,
                            requiredEquipment = exercise.requiredEquipment,
                            sets = exercise.sets.size.coerceAtLeast(1),
                            reps = 10,
                            isTimed = isTimed,
                        ),
                        customExercises = customExercises,
                    )
                }
            }
        }
        ProgressionEngine.resolveWeightStepKg(
            category = category,
            requiredEquipment = exercise.requiredEquipment,
            equipmentList = emptyList(),
            compoundStepKg = appSettings.compoundWeightStepKg,
            isolationStepKg = appSettings.isolationWeightStepKg,
        ).takeIf { it > 0.0 } ?: appSettings.compoundWeightStepKg
    }

    val firstIncompleteIdx = remember(exercise.sets) {
        exercise.sets.indexOfFirst { !it.completed }
    }
    val activeSetIdx = remember(exercise.sets, firstIncompleteIdx) {
        when {
            exercise.sets.isEmpty() -> -1
            firstIncompleteIdx >= 0 -> firstIncompleteIdx
            else -> exercise.sets.lastIndex
        }
    }
    val activeSet = exercise.sets.getOrNull(activeSetIdx)
    val completedSetsCount = remember(exercise.sets) {
        exercise.sets.count { it.completed }
    }
    val totalSetsCount = exercise.sets.size
    val progressFraction = if (totalSetsCount > 0) {
        (completedSetsCount.toFloat() / totalSetsCount.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val stepDisplay = if (appSettings.weightUnit == WeightUnit.LBS) {
        if (exerciseStepKg <= 1.5) 2.5 else 5.0
    } else {
        exerciseStepKg
    }
    val stepDeltaKg = if (appSettings.weightUnit == WeightUnit.LBS) {
        stepDisplay / KG_TO_LBS
    } else {
        stepDisplay
    }
    val repDelta = if (isTimed) 5 else 1

    val activeWeightKg = activeSet?.weightKg
    val isBodyweightZero = bwOnly || (exercise.isBodyweight && (activeWeightKg == null || activeWeightKg <= 0.0))
    val weightValueText = when {
        isBodyweightZero -> "0"
        activeWeightKg == null || activeWeightKg <= 0.0 -> "0"
        else -> ProfileEngine.formatWeight(activeWeightKg, appSettings.weightUnit)
    }
    val weightUnitSublabel = if (isBodyweightZero) {
        "свой вес"
    } else {
        ProfileEngine.weightUnitLabelRu(appSettings.weightUnit)
    }
    val plannedRepsValue = activeSet?.reps?.takeIf { it > 0 }
        ?: exercise.sets.firstOrNull()?.reps?.takeIf { it > 0 }
        ?: 0
    val primaryMuscleName = remember(exercise.targetMuscle) {
        MuscleNormalizer.displayNameRu(exercise.targetMuscle.rawKey)
    }
    val difficultyLabel = remember(catalogMatch) {
        catalogMatch?.difficulty?.takeIf { it.isNotBlank() } ?: "Средний"
    }
    val isSkipped = exercise.skipped == true

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ActivePlayerTokens.cardCornerRadius),
        color = colors.surfaceCard,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(ActivePlayerTokens.cardPadding),
            verticalArrangement = Arrangement.spacedBy(ActivePlayerTokens.cardSectionSpacing),
        ) {
            // 1. Card Header + Divider
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(ActivePlayerTokens.headerBadgeSize)
                                .clip(RoundedCornerShape(ActivePlayerTokens.headerBadgeCornerRadius))
                                .background(colors.activeMintPillBg)
                                .border(
                                    ActivePlayerTokens.borderThickness,
                                    colors.mintGlowBorder,
                                    RoundedCornerShape(ActivePlayerTokens.headerBadgeCornerRadius),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${exerciseIndex + 1}",
                                color = colors.mintPrimary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Text(
                            text = "УПРАЖНЕНИЕ ${exerciseIndex + 1} ИЗ $totalExercises",
                            color = colors.textSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .height(ActivePlayerTokens.visualizePillHeight)
                                .pressScale(targetScale = 0.95f)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenAnatomy),
                            shape = CircleShape,
                            color = colors.activeMintPillBg,
                            border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = ActivePlayerTokens.visualizePillHorizontalPadding,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = "Анатомия мышц",
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(ActivePlayerTokens.visualizeIconSize),
                                )
                                Text(
                                    text = "visualize",
                                    color = colors.mintPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(ActivePlayerTokens.trashButtonSize)
                                .graphicsLayer { alpha = if (canRemoveExercise) 1f else 0.35f }
                                .clip(CircleShape)
                                .clickable(enabled = canRemoveExercise, onClick = onRemoveExercise),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Удалить упражнение",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(ActivePlayerTokens.trashIconSize),
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ActivePlayerTokens.borderThickness)
                        .background(colors.borderSubtle),
                )
            }

            if (isSkipped) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(ActivePlayerTokens.stepperGroupCornerRadius),
                    color = colors.activeInsetBg,
                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = exercise.name,
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Упражнение пропущено",
                                color = colors.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .pressScale(targetScale = 0.95f)
                                .clip(RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius))
                                .clickable(onClick = onToggleSkip),
                            shape = RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius),
                            color = colors.activeMintPillBg,
                            border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Undo,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "Вернуть",
                                    color = colors.mintPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            } else {
                // 2. Main 3-Column Exercise Summary & Set Circles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(ActivePlayerTokens.columnsSpacing),
                ) {
                    // Left Column: Weight Tile + Circular Progress Ring
                    WeightProgressTile(
                        weightText = weightValueText,
                        unitSublabel = weightUnitSublabel,
                        progressFraction = progressFraction,
                        clickable = !bwOnly && activeSetIdx >= 0,
                        onClick = {
                            if (activeSetIdx >= 0) {
                                onOpenNumericEdit(activeSetIdx, NumericEditField.WEIGHT, isTimed)
                            }
                        },
                    )

                    // Middle Column: Title, Muscle Chip, Sets x Reps, Difficulty
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(ActivePlayerTokens.middleColumnSpacing),
                    ) {
                        Text(
                            text = exercise.name,
                            color = colors.textPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 21.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )

                        Surface(
                            shape = RoundedCornerShape(ActivePlayerTokens.muscleChipCornerRadius),
                            color = colors.activeMintPillBg,
                            border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = ActivePlayerTokens.muscleChipHorizontalPadding,
                                    vertical = ActivePlayerTokens.muscleChipVerticalPadding,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitnessCenter,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(ActivePlayerTokens.muscleChipIconSize),
                                )
                                Text(
                                    text = primaryMuscleName,
                                    color = colors.mintPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Text(
                            text = "$totalSetsCount  x  $plannedRepsValue",
                            color = colors.textPrimary,
                            style = TabularMetricStyle.copy(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 28.sp,
                            ),
                            maxLines = 1,
                        )

                        ExerciseDifficultyIndicator(difficultyLabel = difficultyLabel)
                    }

                    // Right Column: Vertical Set Circles
                    Column(
                        modifier = Modifier.width(ActivePlayerTokens.setColumnWidth),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(ActivePlayerTokens.setCircleSpacing),
                    ) {
                        exercise.sets.forEachIndexed { setIdx, set ->
                            val isDone = set.completed
                            val isCurrent = !isDone && setIdx == firstIncompleteIdx
                            val isInvalid = invalidSetIndex == setIdx
                            SetStatusCircle(
                                completed = isDone,
                                current = isCurrent,
                                invalid = isInvalid,
                                setNumber = setIdx + 1,
                                onClick = { onToggleSetComplete(setIdx) },
                                modifier = Modifier.testTag("workout_ex_${exerciseIndex}_set_${setIdx}_toggle"),
                            )
                        }
                    }
                }

                // Divider before stepper controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ActivePlayerTokens.borderThickness)
                        .background(colors.borderSubtle),
                )

                // 3. Controls Row: Вес | Повт | + Сет
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(ActivePlayerTokens.controlsRowSpacing),
                ) {
                    CompactStepperGroup(
                        label = "Вес:",
                        valueText = weightValueText,
                        controlsEnabled = !bwOnly && activeSetIdx >= 0,
                        onDecrement = {
                            if (activeSetIdx >= 0) onAdjustWeight(activeSetIdx, -stepDeltaKg)
                        },
                        onIncrement = {
                            if (activeSetIdx >= 0) onAdjustWeight(activeSetIdx, stepDeltaKg)
                        },
                        onValueClick = {
                            if (!bwOnly && activeSetIdx >= 0) {
                                onOpenNumericEdit(activeSetIdx, NumericEditField.WEIGHT, isTimed)
                            }
                        },
                        decrementTag = "workout_ex_${exerciseIndex}_weight_minus",
                        incrementTag = "workout_ex_${exerciseIndex}_weight_plus",
                        valueTag = "workout_ex_${exerciseIndex}_weight_value",
                        modifier = Modifier.weight(1f),
                    )

                    CompactStepperGroup(
                        label = if (isTimed) "Сек:" else "Повт:",
                        valueText = "${activeSet?.reps ?: 0}",
                        controlsEnabled = activeSetIdx >= 0,
                        onDecrement = {
                            if (activeSetIdx >= 0) onAdjustReps(activeSetIdx, -repDelta)
                        },
                        onIncrement = {
                            if (activeSetIdx >= 0) onAdjustReps(activeSetIdx, repDelta)
                        },
                        onValueClick = {
                            if (activeSetIdx >= 0) {
                                onOpenNumericEdit(activeSetIdx, NumericEditField.REPS, isTimed)
                            }
                        },
                        decrementTag = "workout_ex_${exerciseIndex}_reps_minus",
                        incrementTag = "workout_ex_${exerciseIndex}_reps_plus",
                        valueTag = "workout_ex_${exerciseIndex}_reps_value",
                        modifier = Modifier.weight(1f),
                    )

                    Surface(
                        modifier = Modifier
                            .height(ActivePlayerTokens.addSetButtonHeight)
                            .pressScale(targetScale = 0.95f)
                            .clip(RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius))
                            .clickable(onClick = onAddSet),
                        shape = RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius),
                        color = colors.activeMintPillBg,
                        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = ActivePlayerTokens.addSetButtonHorizontalPadding,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Сет",
                                color = colors.mintPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // 4. Rest Timer Picker Row
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ActivePlayerTokens.restBarHeight)
                    .pressScale(targetScale = 0.98f)
                    .clip(RoundedCornerShape(ActivePlayerTokens.restBarCornerRadius))
                    .clickable(onClick = onOpenRestPicker),
                shape = RoundedCornerShape(ActivePlayerTokens.restBarCornerRadius),
                color = colors.activeInsetBg,
                border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = ActivePlayerTokens.restBarHorizontalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(ActivePlayerTokens.restIconSize),
                        )
                        Text(
                            text = "Отдых ${exercise.restSeconds} сек",
                            color = colors.textPrimary,
                            style = TabularMetricStyle.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Настроить отдых",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(ActivePlayerTokens.restChevronSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun WeightProgressTile(
    weightText: String,
    unitSublabel: String,
    progressFraction: Float,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val animatedSweepFraction by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = if (animationMode.isOff) snap() else FormMotion.enterTween(260),
        label = "exerciseRingProgress",
    )
    val trackColor = colors.activeRingTrack
    val arcColor = colors.mintPrimary
    val tileShape = RoundedCornerShape(ActivePlayerTokens.weightTileCornerRadius)

    Box(
        modifier = Modifier
            .size(ActivePlayerTokens.weightTileSize)
            .clip(tileShape)
            .background(colors.activeInsetBg)
            .border(ActivePlayerTokens.borderThickness, colors.activeInsetBorder, tileShape)
            .clickable(enabled = clickable, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(ActivePlayerTokens.weightRingDiameter)
                .drawWithCache {
                    val strokePx = ActivePlayerTokens.weightRingStrokeWidth.toPx()
                    val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                    onDrawBehind {
                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = stroke,
                        )
                        val sweep = 360f * animatedSweepFraction
                        if (sweep > 0.5f) {
                            drawArc(
                                color = arcColor,
                                startAngle = -90f,
                                sweepAngle = sweep,
                                useCenter = false,
                                style = stroke,
                            )
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = weightText,
                    color = colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontSize = if (weightText.length >= 4) 16.sp else 20.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 22.sp,
                    ),
                    maxLines = 1,
                )
                Text(
                    text = unitSublabel,
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ExerciseDifficultyIndicator(
    difficultyLabel: String,
) {
    val colors = FormTheme.colors
    val filledBars = remember(difficultyLabel) { resolveDifficultyBarsCount(difficultyLabel) }
    val barHeights = listOf(
        ActivePlayerTokens.difficultyBarLowHeight,
        ActivePlayerTokens.difficultyBarMidHeight,
        ActivePlayerTokens.difficultyBarHighHeight,
    )

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(ActivePlayerTokens.difficultyBarSpacing),
        ) {
            barHeights.forEachIndexed { idx, height ->
                val isFilled = idx < filledBars
                Box(
                    modifier = Modifier
                        .width(ActivePlayerTokens.difficultyBarWidth)
                        .height(height)
                        .clip(CircleShape)
                        .background(if (isFilled) colors.mintPrimary else colors.activeRingTrack),
                )
            }
        }
        Text(
            text = difficultyLabel,
            color = colors.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

internal fun resolveDifficultyBarsCount(difficulty: String): Int {
    val normalized = difficulty.trim().lowercase()
    return when {
        normalized.contains("слож") ||
            normalized.contains("прод") ||
            normalized.contains("выс") ||
            normalized.contains("эксперт") -> 3
        normalized.contains("нач") ||
            normalized.contains("лег") ||
            normalized.contains("лёг") ||
            normalized.contains("нов") ||
            normalized.contains("базов") -> 1
        else -> 2
    }
}

@Composable
private fun SetStatusCircle(
    completed: Boolean,
    current: Boolean,
    invalid: Boolean,
    setNumber: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val fillColor by animateColorAsState(
        targetValue = when {
            completed -> colors.mintPrimary
            else -> colors.activeInsetBg
        },
        animationSpec = FormMotion.tweenFor(animationMode, FormMotion.DURATION_FAST_MS),
        label = "setCircleFill",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            invalid -> colors.danger
            completed || current -> colors.mintPrimary
            else -> colors.activeRingTrack
        },
        animationSpec = FormMotion.tweenFor(animationMode, FormMotion.DURATION_FAST_MS),
        label = "setCircleBorder",
    )

    Box(
        modifier = modifier
            .size(ActivePlayerTokens.setCircleSize)
            .pressScale(targetScale = 0.90f)
            .clip(CircleShape)
            .background(fillColor)
            .border(
                width = ActivePlayerTokens.setCircleStrokeWidth,
                color = borderColor,
                shape = CircleShape,
            )
            .clickable(
                onClickLabel = "Отметить подход $setNumber",
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            completed -> {
                AnimatedCheckmarkIcon(
                    checked = true,
                    tint = colors.canvasBg,
                    modifier = Modifier.size(ActivePlayerTokens.setCheckIconSize),
                )
            }
            current -> {
                Box(
                    modifier = Modifier
                        .size(ActivePlayerTokens.setCurrentDotSize)
                        .clip(CircleShape)
                        .background(if (invalid) colors.danger else colors.mintPrimary),
                )
            }
        }
    }
}

@Composable
private fun CompactStepperGroup(
    label: String,
    valueText: String,
    controlsEnabled: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onValueClick: () -> Unit,
    modifier: Modifier = Modifier,
    decrementTag: String = "",
    incrementTag: String = "",
    valueTag: String = "",
) {
    val colors = FormTheme.colors
    val containerShape = RoundedCornerShape(ActivePlayerTokens.stepperGroupCornerRadius)
    val buttonShape = RoundedCornerShape(ActivePlayerTokens.stepperButtonCornerRadius)

    Surface(
        modifier = modifier.height(ActivePlayerTokens.stepperGroupHeight),
        shape = containerShape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ActivePlayerTokens.stepperGroupHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
            )

            Box(
                modifier = Modifier
                    .size(ActivePlayerTokens.stepperButtonSize)
                    .then(if (decrementTag.isNotEmpty()) Modifier.testTag(decrementTag) else Modifier)
                    .graphicsLayer { alpha = if (controlsEnabled) 1f else 0.4f }
                    .pressScale(enabled = controlsEnabled, targetScale = 0.90f)
                    .clip(buttonShape)
                    .background(colors.activeControlBg)
                    .clickable(enabled = controlsEnabled, onClick = onDecrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Уменьшить",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (valueTag.isNotEmpty()) Modifier.testTag(valueTag) else Modifier)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(enabled = controlsEnabled, onClick = onValueClick),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = valueText,
                    color = colors.textPrimary,
                    style = TabularMetricStyle.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    softWrap = false,
                )
            }

            Box(
                modifier = Modifier
                    .size(ActivePlayerTokens.stepperButtonSize)
                    .then(if (incrementTag.isNotEmpty()) Modifier.testTag(incrementTag) else Modifier)
                    .graphicsLayer { alpha = if (controlsEnabled) 1f else 0.4f }
                    .pressScale(enabled = controlsEnabled, targetScale = 0.90f)
                    .clip(buttonShape)
                    .background(colors.activeMintPillBg)
                    .clickable(enabled = controlsEnabled, onClick = onIncrement),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Увеличить",
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(13.dp),
                )
            }
        }
    }
}

@Composable
private fun AddExerciseFromCatalogButton(
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    val shape = RoundedCornerShape(ActivePlayerTokens.addExerciseButtonCornerRadius)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(ActivePlayerTokens.addExerciseButtonHeight)
            .pressScale(targetScale = 0.98f)
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        color = colors.activeInsetBg,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.activeInsetBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Добавить упражнение из каталога",
                color = colors.mintPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PlayerAlertBanner(
    text: String,
    icon: ImageVector,
    accent: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(ActivePlayerTokens.bannerCornerRadius),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(ActivePlayerTokens.borderThickness, accent.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                color = colors.textPrimary,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                modifier = Modifier.weight(1f),
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                TextButton(onClick = onAction) {
                    Text(actionLabel, color = accent, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NumericSetValueDialog(
    target: NumericEditTarget,
    currentWeightKg: Double?,
    currentReps: Int,
    weightUnit: WeightUnit,
    onApplyWeight: (Double?) -> Unit,
    onApplyReps: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)
    val initialText = remember(target, currentWeightKg, currentReps, weightUnit) {
        when (target.field) {
            NumericEditField.WEIGHT -> {
                currentWeightKg?.takeIf { it > 0.0 }?.let {
                    ProfileEngine.formatWeight(it, weightUnit)
                }.orEmpty()
            }
            NumericEditField.REPS -> {
                if (currentReps > 0) currentReps.toString() else ""
            }
        }
    }
    var inputText by remember(target, initialText) { mutableStateOf(initialText) }

    FormCompactDialog(
        onDismissRequest = onDismiss,
        title = when (target.field) {
            NumericEditField.WEIGHT -> "Рабочий вес ($unitLabel)"
            NumericEditField.REPS -> if (target.isTimed) "Время (сек)" else "Повторения"
        },
        icon = Icons.Rounded.FitnessCenter,
        iconTint = colors.mintPrimary,
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text("Отмена")
            }
            TextButton(
                onClick = {
                    when (target.field) {
                        NumericEditField.WEIGHT -> {
                            val parsed = inputText.replace(',', '.').toDoubleOrNull()
                            val weightKg = parsed?.let {
                                if (weightUnit == WeightUnit.LBS) it / KG_TO_LBS else it
                            }
                            onApplyWeight(weightKg)
                        }
                        NumericEditField.REPS -> {
                            val parsed = (inputText.toIntOrNull() ?: 0).coerceIn(0, 999)
                            onApplyReps(parsed)
                        }
                    }
                },
                colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
            ) {
                Text("Применить", fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Text(
            text = "${target.exerciseName} · Подход ${target.setIndex + 1}",
            color = colors.textSecondary,
            fontSize = 12.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        FormSheetTextField(
            value = inputText,
            onValueChange = { raw ->
                inputText = when (target.field) {
                    NumericEditField.WEIGHT -> {
                        val normalized = raw.replace(',', '.')
                        normalized.filterIndexed { idx, ch ->
                            ch.isDigit() || (ch == '.' && normalized.indexOf('.') == idx)
                        }.take(6)
                    }
                    NumericEditField.REPS -> raw.filter { it.isDigit() }.take(3)
                }
            },
            label = when (target.field) {
                NumericEditField.WEIGHT -> "Вес ($unitLabel)"
                NumericEditField.REPS -> if (target.isTimed) "Секунды" else "Количество повторений"
            },
            placeholder = "0",
            keyboardType = if (target.field == NumericEditField.WEIGHT) {
                KeyboardType.Decimal
            } else {
                KeyboardType.Number
            },
        )
    }
}

@Composable
private fun ActiveRestTimerCard(
    timer: RestTimerState,
    timersState: StateFlow<WorkoutTimersUiState>,
    isRestTimerPaused: Boolean,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onToggleRestTimerPause: () -> Unit,
    onAdjustRestTimer: (Int) -> Unit,
    onOpenTimePicker: () -> Unit,
    onSkipRestTimer: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val timers by timersState.collectAsStateWithLifecycle()
    val targetProgress = if (timer.totalSeconds > 0) {
        (timers.restRemainingSeconds.toFloat() / timer.totalSeconds.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (animationMode.isOff) snap() else tween(durationMillis = 300, easing = LinearEasing),
        label = "restProgress",
    )
    Surface(
        modifier = Modifier.testTag("active_rest_timer_card"),
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRestTimerPaused) "ОТДЫХ НА ПАУЗЕ" else "ТАЙМЕР ОТДЫХА",
                        color = colors.mintSoft,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    if (timer.exerciseName.isNotBlank()) {
                        Text(
                            text = timer.exerciseName,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val ringTrack = colors.surfaceCard
                    val ringMint = colors.mintPrimary
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .drawWithCache {
                                val strokePx = 3.dp.toPx()
                                val stroke = Stroke(width = strokePx, cap = StrokeCap.Round)
                                onDrawBehind {
                                    drawArc(
                                        color = ringTrack,
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                    val sweep = 360f * progress.coerceIn(0f, 1f)
                                    if (sweep > 0.5f) {
                                        drawArc(
                                            color = ringMint,
                                            startAngle = -90f,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            style = stroke,
                                        )
                                    }
                                }
                            },
                    )
                    RollingCounterText(
                        text = WorkoutDurationCalculator.formatStopwatch(timers.restRemainingSeconds),
                        color = colors.mintPrimary,
                        style = TabularMetricStyle.copy(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                        ),
                    )
                }
                IconButton(
                    onClick = onToggleSound,
                    modifier = Modifier.size(34.dp),
                ) {
                    Icon(
                        imageVector = if (soundEnabled) {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        },
                        contentDescription = if (soundEnabled) "Отключить звук таймера" else "Включить звук таймера",
                        tint = if (soundEnabled) colors.mintPrimary else colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape),
                color = colors.mintPrimary,
                trackColor = colors.surfaceCard,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RestCompactControlButton(
                    label = if (isRestTimerPaused) "Старт" else "Пауза",
                    icon = if (isRestTimerPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    onClick = onToggleRestTimerPause,
                    modifier = Modifier.weight(1f),
                )
                RestCompactControlButton(
                    label = "-15с",
                    onClick = { onAdjustRestTimer(-15) },
                    modifier = Modifier.weight(0.75f),
                )
                RestCompactControlButton(
                    label = "+15с",
                    onClick = { onAdjustRestTimer(15) },
                    modifier = Modifier.weight(0.75f),
                )
                RestCompactControlButton(
                    label = "Время",
                    onClick = onOpenTimePicker,
                    modifier = Modifier.weight(0.85f),
                )
                RestCompactControlButton(
                    label = "Скип",
                    accent = colors.warning,
                    onClick = onSkipRestTimer,
                    modifier = Modifier
                        .weight(0.75f)
                        .testTag("active_rest_timer_skip"),
                )
            }
        }
    }
}

@Composable
private fun RestCompactControlButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = FormTheme.colors.textPrimary,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .pressScale(targetScale = 0.94f)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = colors.surfaceCard,
        border = BorderStroke(ActivePlayerTokens.borderThickness, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = label,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestDurationPickerDialog(
    target: RestPickerTarget,
    currentSeconds: Int,
    onSelectSeconds: (Int) -> Unit,
    onStartTimerWithSeconds: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var customInput by remember(target, currentSeconds) { mutableStateOf(currentSeconds.toString()) }
    val parsed = (customInput.toIntOrNull() ?: currentSeconds)
        .coerceIn(RestTimerEngine.MIN_REST_SECONDS, RestTimerEngine.MAX_REST_SECONDS)

    FormCompactDialog(
        onDismissRequest = onDismiss,
        title = when (target) {
            is RestPickerTarget.Exercise -> "Длительность отдыха"
            RestPickerTarget.ActiveTimer -> "Время таймера отдыха"
        },
        icon = Icons.Rounded.Timer,
        iconTint = colors.mintPrimary,
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text("Отмена")
            }
            if (target is RestPickerTarget.ActiveTimer) {
                TextButton(
                    onClick = { onSelectSeconds(parsed) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Применить", fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(
                    onClick = { onSelectSeconds(parsed) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textPrimary),
                ) {
                    Text("Сохранить", fontWeight = FontWeight.SemiBold)
                }
                TextButton(
                    onClick = { onStartTimerWithSeconds(parsed) },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
                ) {
                    Text("Запустить", fontWeight = FontWeight.Bold)
                }
            }
        },
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            REST_DURATION_PRESETS_SECONDS.forEach { sec ->
                val selected = customInput.toIntOrNull() == sec
                EmeraldSelectChip(
                    label = if (sec >= 60 && sec % 60 == 0) "${sec / 60} мин" else "${sec}с",
                    selected = selected,
                    onClick = { customInput = sec.toString() },
                )
            }
        }
        FormSheetTextField(
            value = customInput,
            onValueChange = { raw -> customInput = raw.filter { it.isDigit() }.take(4) },
            label = "Секунды (5–3600)",
            keyboardType = KeyboardType.Number,
        )
    }
}

@Composable
private fun AddExerciseToWorkoutBottomSheet(
    allExercises: List<ExerciseLibraryItem>,
    onSelectExercise: (ExerciseLibraryItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("all") }

    val filtered = remember(allExercises, query, selectedCategory) {
        val q = query.trim().lowercase()
        allExercises.filter { item ->
            val matchesCat = selectedCategory == "all" || item.categoryKey?.rawKey == selectedCategory
            val matchesQ = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.categoryNameRu.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Добавить упражнение",
        subtitle = "Стартовый вес подберётся автоматически",
        size = FormCardSheetSize.LARGE,
        leadingIcon = Icons.Rounded.Search,
        footer = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = FormTokens.sheetBodyPaddingVertical,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FormSheetTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = "Поиск по названию или мышце...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp),
                    )
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Очистить",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    null
                },
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item(key = "cat_all") {
                    EmeraldSelectChip(
                        label = "Все",
                        selected = selectedCategory == "all",
                        onClick = { selectedCategory = "all" },
                    )
                }
                items(ExerciseCategoryKey.entries, key = { it.rawKey }) { cat ->
                    EmeraldSelectChip(
                        label = cat.nameRu,
                        selected = selectedCategory == cat.rawKey,
                        onClick = { selectedCategory = cat.rawKey },
                    )
                }
            }

            if (filtered.isEmpty()) {
                FormInlineEmptyState(
                    title = "Ничего не найдено",
                    subtitle = "Измените поисковый запрос или категорию.",
                    icon = Icons.Rounded.Search,
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .miuixOverscroll(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(
                        items = filtered.take(80),
                        key = { it.id },
                        contentType = { "add_exercise_row" },
                    ) { item ->
                        FormListRow(
                            title = item.name,
                            subtitle = "${MuscleNormalizer.displayNameRu(item.primaryMuscle.rawKey)} · ${item.equipmentNameRu}",
                            modifier = Modifier
                                .animateItem()
                                .pressScale(targetScale = 0.98f),
                            trailingContent = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Добавить",
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = { onSelectExercise(item) },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FinishWorkoutSummaryDialog(
    playerState: ActiveWorkoutPlayerUiState,
    timersState: StateFlow<WorkoutTimersUiState>,
    profileBodyWeightKg: Double?,
    weightUnit: WeightUnit = WeightUnit.KG,
    onUpdateNotes: (String) -> Unit,
    onUpdateSessionRpe: (Int?) -> Unit,
    onConfirmFinish: (String?, Int?) -> Unit,
    onDismiss: () -> Unit,
    onRequestCancel: () -> Unit,
) {
    val colors = FormTheme.colors
    val session = playerState.session
    val metrics = remember(session.exercises, profileBodyWeightKg) {
        CoreMath.calculateWorkoutMetrics(
            exercises = session.exercises,
            userBodyWeightKg = profileBodyWeightKg,
        )
    }
    val totalSetsCount = remember(session.exercises) {
        session.exercises.filter { it.skipped != true }.sumOf { it.sets.size }
    }
    var notesText by remember(session.id) { mutableStateOf(session.notes.orEmpty()) }
    var selectedRpe by remember(session.id) { mutableStateOf(session.sessionRpe) }
    LaunchedEffect(session.sessionRpe) {
        selectedRpe = session.sessionRpe
    }
    val hasCompletedSets = metrics.completedSets > 0

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Завершение тренировки",
        subtitle = session.name,
        size = FormCardSheetSize.MEDIUM,
        leadingIcon = Icons.Rounded.Check,
        footer = {
            if (hasCompletedSets) {
                FormPrimaryMintButton(
                    enabled = !playerState.isSavingFinish,
                    onClick = {
                        if (!playerState.isSavingFinish) {
                            onConfirmFinish(notesText.trim().takeIf { it.isNotEmpty() }, selectedRpe)
                        }
                    },
                ) {
                    Text(
                        text = if (playerState.isSavingFinish) "Сохраняем..." else "Завершить и сохранить",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            } else {
                FormSecondaryButton(
                    onClick = onRequestCancel,
                    textColor = colors.danger,
                    containerColor = colors.inspectorSkippedBg,
                    borderColor = colors.inspectorSkippedBorder,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Отменить черновик тренировки",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(
                        ActivePlayerTokens.borderThickness,
                        colors.borderSubtle,
                        RoundedCornerShape(FormTokens.cardCornerRadius),
                    )
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val timers by timersState.collectAsStateWithLifecycle()
                val volumeDisplay = ProfileEngine.convertWeightForDisplay(metrics.totalVolumeKg.toDouble(), weightUnit).roundToInt()
                SummaryStatItem(
                    label = "Время",
                    value = WorkoutDurationCalculator.formatDurationCompactRu(timers.activeDraftElapsedSeconds),
                )
                SummaryStatCountItem(
                    label = "Подходы",
                    value = metrics.completedSets,
                    suffix = "/$totalSetsCount",
                )
                SummaryStatCountItem(
                    label = "Тоннаж",
                    value = volumeDisplay,
                    suffix = " ${ProfileEngine.weightUnitLabelRu(weightUnit)}",
                )
            }

            if (playerState.previewPersonalRecords.isNotEmpty()) {
                val animationMode = LocalAnimationMode.current
                val prScale = remember(playerState.previewPersonalRecords.size) {
                    Animatable(if (animationMode.allowsFullMotion) 0.94f else 1f)
                }
                LaunchedEffect(playerState.previewPersonalRecords.size, animationMode) {
                    if (animationMode.allowsFullMotion) {
                        prScale.animateTo(1.03f, animationSpec = FormMotion.enterTween(160))
                        prScale.animateTo(1f, animationSpec = FormMotion.SpringSnappy)
                    } else {
                        prScale.snapTo(1f)
                    }
                }
                Surface(
                    modifier = Modifier.graphicsLayer {
                        val s = prScale.value
                        scaleX = s
                        scaleY = s
                    },
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.inspectorCompletedBg,
                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.inspectorCompletedBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Новые рекорды (${playerState.previewPersonalRecords.size})",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        playerState.previewPersonalRecords.take(3).forEach { pr ->
                            val weightKg = pr.weightKg
                            val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)
                            val detail = if (weightKg != null && weightKg > 0.0) {
                                "${ProfileEngine.formatWeight(weightKg, weightUnit)} $unitLabel × ${pr.reps}"
                            } else {
                                "${pr.reps} повторений"
                            }
                            Text(
                                text = "• ${pr.exerciseName}: $detail",
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            if (!hasCompletedSets) {
                Surface(
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.warning.copy(alpha = 0.14f),
                    border = BorderStroke(ActivePlayerTokens.borderThickness, colors.warning.copy(alpha = 0.5f)),
                ) {
                    Text(
                        text = "Не отмечен ни один выполненный подход. Отметьте хотя бы один подход, чтобы сохранить тренировку в историю, либо отмените черновик.",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            playerState.finishErrorMessage?.let { err ->
                Text(
                    text = err,
                    color = colors.danger,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            FormSection(title = "Тяжесть тренировки (RPE)") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(6, 7, 8, 9, 10).forEach { rpe ->
                        EmeraldSelectChip(
                            label = "RPE $rpe",
                            selected = selectedRpe == rpe,
                            onClick = {
                                val nextRpe = if (selectedRpe == rpe) null else rpe
                                selectedRpe = nextRpe
                                onUpdateSessionRpe(nextRpe)
                            },
                        )
                    }
                }
            }

            FormSheetTextField(
                value = notesText,
                onValueChange = {
                    notesText = it
                    onUpdateNotes(it)
                },
                label = "Заметки к тренировке (необязательно)",
                placeholder = "Самочувствие, техника, запас по весу...",
                singleLine = false,
                maxLines = 3,
            )
        }
    }
}

@Composable
private fun SummaryStatItem(
    label: String,
    value: String,
) {
    val colors = FormTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Text(
            text = value,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun SummaryStatCountItem(
    label: String,
    value: Int,
    suffix: String = "",
) {
    val colors = FormTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        AnimatedCountText(
            value = value,
            suffix = suffix,
            fromZero = true,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 11.sp,
        )
    }
}

@Composable
fun WorkoutCompletionDialog(
    session: WorkoutSession,
    weightUnit: WeightUnit = WeightUnit.KG,
    onSelectWellbeing: (Int) -> Unit,
    onGoToHistory: () -> Unit = {},
    onSkip: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    var selectedRating by rememberSaveable(session.id) { mutableIntStateOf(4) }
    val durationSec = session.durationSeconds ?: (session.durationMinutes * 60)
    val heroScale = remember(session.id) {
        Animatable(if (animationMode.allowsFullMotion) 0.94f else 1f)
    }
    LaunchedEffect(session.id, animationMode) {
        if (animationMode.allowsFullMotion) {
            heroScale.animateTo(1.02f, animationSpec = FormMotion.enterTween(160))
            heroScale.animateTo(1f, animationSpec = FormMotion.SpringSnappy)
        } else {
            heroScale.snapTo(1f)
        }
    }

    FormCardSheet(
        onDismissRequest = onSkip,
        title = "Тренировка завершена!",
        subtitle = session.name,
        size = FormCardSheetSize.MEDIUM,
        leadingIcon = Icons.Rounded.FitnessCenter,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormPrimaryMintButton(onClick = { onSelectWellbeing(selectedRating) }) {
                    Text("Сохранить оценку", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormSecondaryButton(
                        onClick = onSkip,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = "Пропустить",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    FormSecondaryButton(
                        onClick = onGoToHistory,
                        textColor = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "История",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        val s = heroScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(RoundedCornerShape(FormTokens.cardCornerRadius))
                    .background(colors.surfaceElevated)
                    .border(
                        ActivePlayerTokens.borderThickness,
                        colors.borderSubtle,
                        RoundedCornerShape(FormTokens.cardCornerRadius),
                    )
                    .padding(vertical = 12.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                val volumeDisplay = ProfileEngine.convertWeightForDisplay(session.totalVolumeKg, weightUnit).roundToInt()
                SummaryStatItem(
                    label = "Время",
                    value = WorkoutDurationCalculator.formatDurationCompactRu(durationSec),
                )
                SummaryStatCountItem(
                    label = "Подходы",
                    value = session.completedSets,
                )
                SummaryStatCountItem(
                    label = "Тоннаж",
                    value = volumeDisplay,
                    suffix = " ${ProfileEngine.weightUnitLabelRu(weightUnit)}",
                )
            }

            FormSection(title = "Как вы себя чувствуете после тренировки?") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (1..5).forEach { score ->
                        val active = selectedRating == score
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = FormTokens.tileMinHeight)
                                .pressScale(targetScale = 0.93f)
                                .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                .clickable { selectedRating = score },
                            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                            color = if (active) colors.mintPrimary else colors.surfaceElevated,
                            border = BorderStroke(
                                ActivePlayerTokens.borderThickness,
                                if (active) colors.mintPrimary else colors.borderSubtle,
                            ),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$score",
                                    color = if (active) colors.canvasBg else colors.textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "Оценка $selectedRating/5 — ${POST_WORKOUT_WELLBEING_LABELS[selectedRating].orEmpty()}",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
