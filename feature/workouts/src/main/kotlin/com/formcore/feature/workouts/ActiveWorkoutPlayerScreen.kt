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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.AnimatedCheckmarkIcon
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormElevatedActionButton
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormSurfaceCard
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
import com.formcore.core.model.ExerciseSet
import com.formcore.core.model.MuscleDefinitions
import com.formcore.core.model.POST_WORKOUT_WELLBEING_LABELS
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.RestTimerState
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.WorkoutSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

private val REST_DURATION_PRESETS_SECONDS = listOf(30, 60, 90, 120, 180, 240)

private enum class RestPickerTarget {
    EXERCISE,
    ACTIVE_TIMER,
}

@OptIn(ExperimentalLayoutApi::class)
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
    val currentIdx = playerState.selectedExerciseIndex.coerceIn(0, (exercises.size - 1).coerceAtLeast(0))
    val currentExercise = exercises.getOrNull(currentIdx)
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
    var showTechnique by remember(currentExercise?.id) { mutableStateOf(false) }
    var showAnatomyFocusDialog by remember(currentExercise?.id) { mutableStateOf(false) }
    var focusedSetKey by remember(currentExercise?.id) { mutableStateOf<String?>(null) }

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

    val totalSetsAll = remember(exercises) {
        exercises.filter { it.skipped != true }.sumOf { it.sets.size }
    }
    val completedSetsAll = remember(exercises) {
        exercises.filter { it.skipped != true }.sumOf { ex -> ex.sets.count { it.completed } }
    }

    val customExercises = remember(allCatalogExercises) {
        allCatalogExercises.filter { it.isCustom }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding()
            .imePadding(),
    ) {
        // Top Player Header
        PlayerTopHeaderBar(
            title = session.name,
            exerciseIndex = currentIdx,
            exercisesCount = exercises.size,
            completedSets = completedSetsAll,
            totalSets = totalSetsAll,
            timersState = timersState,
            isPaused = playerState.isWorkoutTimerPaused,
            soundEnabled = soundEnabled,
            onToggleSound = onToggleSound,
            onCollapse = collapseWithBlur,
            onTogglePause = onToggleWorkoutPause,
            onCancel = {
                focusManager.clearFocus()
                onRequestCancel()
            },
            onFinish = {
                focusManager.clearFocus()
                onRequestFinish()
            },
        )

        // Overall session progress bar
        val sessionFraction = if (totalSetsAll > 0) completedSetsAll.toFloat() / totalSetsAll.toFloat() else 0f
        val animatedSessionFraction by animateFloatAsState(
            targetValue = sessionFraction.coerceIn(0f, 1f),
            animationSpec = if (animationMode.isOff) snap() else FormMotion.enterTween(240),
            label = "sessionProgress",
        )
        LinearProgressIndicator(
            progress = { animatedSessionFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp),
            color = colors.mintPrimary,
            trackColor = colors.surfaceElevated,
        )

        // Banners (Storage warning / Safety veto / Deleted Set Undo)
        AnimatedVisibility(
            visible = !storageWarning.isNullOrBlank(),
            enter = bannerEnter,
            exit = bannerExit,
        ) {
            storageWarning?.let { warning ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.warning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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

        AnimatedVisibility(
            visible = !playerState.safetyVetoBanner.isNullOrBlank(),
            enter = bannerEnter,
            exit = bannerExit,
        ) {
            playerState.safetyVetoBanner?.let { veto ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.danger.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = colors.danger,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = veto,
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = onDismissSafetyVeto) {
                            Text("Ок", color = colors.danger, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = playerState.deletedSetUndo != null,
            enter = bannerEnter,
            exit = bannerExit,
        ) {
            playerState.deletedSetUndo?.let {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.mintGlowBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Подход №${it.originalIndex + 1} удалён",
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

        // Exercise Switcher Pills Row
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(exercises, key = { idx, ex -> "${ex.id}_$idx" }) { idx, ex ->
                val isSelected = idx == currentIdx
                val isSkipped = ex.skipped == true
                val allDone = !isSkipped && ex.sets.isNotEmpty() && ex.sets.all { it.completed }
                val bgColor = when {
                    isSelected -> colors.navActivePill
                    allDone -> colors.surfaceElevated
                    isSkipped -> colors.inspectorSkippedBg
                    else -> colors.surfaceCard
                }
                val borderColor = when {
                    isSelected -> colors.mintGlowBorder
                    allDone -> colors.borderElevated
                    else -> colors.borderSubtle
                }
                val labelColor = when {
                    isSelected -> colors.mintPrimary
                    allDone -> colors.mintSoft
                    isSkipped -> colors.textSecondary
                    else -> colors.textPrimary
                }

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .pressScale(targetScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            focusManager.clearFocus()
                            onSelectExerciseIndex(idx)
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = bgColor,
                    border = BorderStroke(1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${idx + 1}. ${ex.name}",
                            color = labelColor,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.defaultMinSize(minWidth = 20.dp),
                        )
                        if (allDone) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.mintPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            item(key = "all_exercises_pill") {
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .pressScale(targetScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            focusManager.clearFocus()
                            onOpenJumpSheet()
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FormatListNumbered,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Все (${exercises.size})",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            item(key = "add_exercise_pill") {
                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 40.dp)
                        .pressScale(targetScale = 0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            focusManager.clearFocus()
                            onOpenAddExerciseSheet()
                        },
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.mintGlowBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "Упражнение",
                            color = colors.mintPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Scrollable Main Exercise Area
        Column(
            modifier = Modifier
                .weight(1f)
                .miuixOverscroll()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (playerState.conservativeMode || playerState.safetyAdvisories.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        val msg = playerState.safetyAdvisories.firstOrNull()
                            ?: "Консервативный режим Safety Guard: работайте с запасом по технике."
                        Text(
                            text = msg,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                        )
                    }
                }
            }

            if (currentExercise == null) {
                FormSurfaceCard(contentPadding = 20.dp) {
                    Text(
                        text = "В этой тренировке пока нет упражнений",
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FormPrimaryMintButton(onClick = onOpenAddExerciseSheet) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.canvasBg)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Добавить упражнение", fontWeight = FontWeight.ExtraBold)
                    }
                }
            } else {
                val catalogMatch = remember(currentExercise.exerciseId, currentExercise.name, allCatalogExercises) {
                    allCatalogExercises.firstOrNull {
                        it.id == currentExercise.exerciseId ||
                            it.name.equals(currentExercise.name, ignoreCase = true)
                    }
                }
                val bwOnly = remember(currentExercise, customExercises) {
                    ActiveWorkoutEngine.isExerciseBodyweightOnly(currentExercise, customExercises)
                }
                val isTimed = remember(currentExercise) {
                    currentExercise.isTimed || ProgressionEngine.isTimedExercise(currentExercise.exerciseId, currentExercise.name)
                }
                val isUnilateral = remember(currentExercise) {
                    ProgressionEngine.isUnilateralExercise(currentExercise.exerciseId, currentExercise.name)
                }
                val exerciseCategory = remember(currentExercise, isTimed, bwOnly, catalogMatch, customExercises) {
                    when {
                        isTimed -> ProgressionExerciseCategory.TIMED
                        bwOnly -> ProgressionExerciseCategory.BODYWEIGHT_ONLY
                        currentExercise.isBodyweight -> ProgressionExerciseCategory.WEIGHTED_BODYWEIGHT
                        else -> {
                            val typeLower = (catalogMatch?.type ?: "").lowercase()
                            when {
                                typeLower.contains("изол") -> ProgressionExerciseCategory.ISOLATION
                                typeLower.contains("базов") || typeLower.contains("силов") ||
                                    currentExercise.requiredEquipment == EquipmentCategory.BARBELL ->
                                    ProgressionExerciseCategory.COMPOUND
                                else -> ProgressionEngine.classifyExerciseCategory(
                                    ProgramExerciseTemplate(
                                        exerciseId = currentExercise.exerciseId,
                                        name = currentExercise.name,
                                        targetMuscle = currentExercise.targetMuscle,
                                        secondaryMuscles = currentExercise.secondaryMuscles,
                                        isBodyweight = currentExercise.isBodyweight,
                                        requiredEquipment = currentExercise.requiredEquipment,
                                        sets = currentExercise.sets.size.coerceAtLeast(1),
                                        reps = 10,
                                        isTimed = isTimed,
                                    ),
                                    customExercises = customExercises,
                                )
                            }
                        }
                    }
                }
                val exerciseStepKg = remember(exerciseCategory, currentExercise.requiredEquipment, appSettings) {
                    ProgressionEngine.resolveWeightStepKg(
                        category = exerciseCategory,
                        requiredEquipment = currentExercise.requiredEquipment,
                        equipmentList = emptyList(),
                        compoundStepKg = appSettings.compoundWeightStepKg,
                        isolationStepKg = appSettings.isolationWeightStepKg,
                    ).takeIf { it > 0.0 } ?: appSettings.compoundWeightStepKg
                }
                val recommendationText = currentExercise.progressionRecommendationRu?.takeIf { it.isNotBlank() }
                    ?: playerState.recommendationsByExerciseIndex[currentIdx]?.rationaleRu?.takeIf { it.isNotBlank() }

                val prevSets = playerState.previousSetsByExerciseIndex[currentIdx]
                val completedInEx = currentExercise.sets.count { it.completed }
                val totalInEx = currentExercise.sets.size
                val isSkipped = currentExercise.skipped == true
                val techniqueText = currentExercise.technique?.takeIf { it.isNotBlank() }
                    ?: catalogMatch?.technique?.takeIf { it.isNotBlank() }

                // Exercise Detail Card
                FormSurfaceCard(contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = currentExercise.name,
                                color = colors.textPrimary,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 24.sp,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                StatusBadgePill(
                                    label = MuscleNormalizer.displayNameRu(currentExercise.targetMuscle.rawKey),
                                    accentColor = colors.mintPrimary,
                                )
                                currentExercise.secondaryMuscles.take(2).forEach { sec ->
                                    StatusBadgePill(
                                        label = MuscleNormalizer.displayNameRu(sec),
                                        accentColor = colors.textSecondary,
                                    )
                                }
                                val eqLabel = catalogMatch?.equipmentNameRu
                                    ?: if (bwOnly) "Свой вес" else null
                                if (!eqLabel.isNullOrBlank()) {
                                    StatusBadgePill(
                                        label = eqLabel,
                                        accentColor = colors.mintSoft,
                                    )
                                }
                                if (isUnilateral) {
                                    StatusBadgePill(
                                        label = "На сторону",
                                        accentColor = colors.mintSoft,
                                    )
                                }
                                if (isTimed) {
                                    StatusBadgePill(
                                        label = "На время",
                                        accentColor = colors.mintPrimary,
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "$completedInEx / $totalInEx",
                                color = if (completedInEx == totalInEx && totalInEx > 0) colors.mintPrimary else colors.textPrimary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                ),
                            )
                            Text(
                                text = "подходов",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }

                    if (!prevSets.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        val unitLabel = ProfileEngine.weightUnitLabelRu(appSettings.weightUnit)
                        val prevSummary = prevSets.take(4).joinToString(" · ") { st ->
                            val w = st.weightKg?.takeIf { it > 0.0 }
                            when {
                                isTimed -> "${st.reps} сек"
                                bwOnly || w == null -> "${st.reps} повт"
                                else -> "${ProfileEngine.formatWeight(w, appSettings.weightUnit)} $unitLabel×${st.reps}"
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Text(
                                text = "В прошлый раз: $prevSummary",
                                color = colors.mintSoft,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }

                    if (!recommendationText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = colors.mintPrimary.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, colors.mintGlowBorder),
                        ) {
                            Text(
                                text = "Рекомендация: $recommendationText",
                                color = colors.mintPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 16.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallExerciseActionChip(
                            label = "Отдых ${currentExercise.restSeconds}с",
                            icon = Icons.Rounded.Timer,
                            accent = colors.mintPrimary,
                            onClick = { restPickerTarget = RestPickerTarget.EXERCISE },
                        )
                        SmallExerciseActionChip(
                            label = "Мышцы",
                            icon = Icons.Rounded.AccessibilityNew,
                            accent = colors.mintSoft,
                            onClick = { showAnatomyFocusDialog = true },
                        )
                        if (!techniqueText.isNullOrBlank()) {
                            SmallExerciseActionChip(
                                label = if (showTechnique) "Скрыть технику" else "Техника",
                                icon = if (showTechnique) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                accent = colors.textPrimary,
                                onClick = { showTechnique = !showTechnique },
                            )
                        }
                        SmallExerciseActionChip(
                            label = if (isSkipped) "Вернуть" else "Пропустить",
                            icon = if (isSkipped) Icons.Rounded.Undo else Icons.Rounded.SkipNext,
                            accent = if (isSkipped) colors.mintPrimary else colors.warning,
                            onClick = {
                                focusManager.clearFocus()
                                onToggleSkipExercise(currentIdx)
                            },
                        )
                    }

                    AnimatedVisibility(
                        visible = showTechnique && !techniqueText.isNullOrBlank(),
                        enter = bannerEnter,
                        exit = bannerExit,
                    ) {
                        if (!techniqueText.isNullOrBlank()) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = colors.surfaceElevated,
                                    border = BorderStroke(1.dp, colors.borderElevated),
                                ) {
                                    Text(
                                        text = techniqueText,
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Sets Section
                if (isSkipped) {
                    FormSurfaceCard(contentPadding = 18.dp) {
                        Text(
                            text = "Упражнение пропущено",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Пропущенное упражнение не учитывается в выполненном тоннаже и не блокирует завершение тренировки.",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        FormElevatedActionButton(onClick = { onToggleSkipExercise(currentIdx) }) {
                            Icon(Icons.Rounded.Undo, contentDescription = null, tint = colors.mintPrimary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Вернуть в тренировку", fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    // Column headers for sets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "№",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(34.dp),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (bwOnly) "Нагрузка" else "Вес (${ProfileEngine.weightUnitLabelRu(appSettings.weightUnit)})",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1.1f),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = if (isTimed) "Сек." else "Повт.",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(0.9f),
                            textAlign = TextAlign.Center,
                        )
                        Text(
                            text = "Готово",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(78.dp),
                            textAlign = TextAlign.Center,
                        )
                    }

                    val firstIncompleteIndex = currentExercise.sets.indexOfFirst { !it.completed }
                    currentExercise.sets.forEachIndexed { setIdx, set ->
                        val setStableKey = set.setId ?: "${currentExercise.id}_slot_$setIdx"
                        key(currentExercise.id, setStableKey) {
                            val isInvalid = invalidSetPair == (currentIdx to setIdx)
                            val isFocused = focusedSetKey == setStableKey
                            LaunchedEffect(set.reps) {
                                if (isInvalid && set.reps > 0) {
                                    invalidSetPair = null
                                }
                            }

                            ActiveSetRowCard(
                                exerciseKey = currentExercise.id,
                                setKey = setStableKey,
                                set = set,
                                setIndex = setIdx,
                                bodyweightOnly = bwOnly,
                                allowExtraWeight = currentExercise.isBodyweight && !bwOnly,
                                isTimed = isTimed,
                                weightUnit = appSettings.weightUnit,
                                weightStepKg = exerciseStepKg,
                                canDelete = currentExercise.sets.size > 1,
                                isInvalid = isInvalid,
                                showQuickSteppers = isFocused || (!set.completed && setIdx == firstIncompleteIndex),
                                onFocus = { focusedSetKey = setStableKey },
                                onBlur = {
                                    if (focusedSetKey == setStableKey) {
                                        focusedSetKey = null
                                    }
                                },
                                onWeightChanged = { w -> onWeightChanged(currentIdx, setIdx, w) },
                                onCommitWeight = { onCommitWeight(currentIdx, setIdx) },
                                onAdjustWeight = { delta -> onAdjustWeight(currentIdx, setIdx, delta) },
                                onRepsChanged = { r -> onRepsChanged(currentIdx, setIdx, r) },
                                onAdjustReps = { delta -> onAdjustReps(currentIdx, setIdx, delta) },
                                onSetNoteChanged = { note -> onSetNoteChanged(currentIdx, setIdx, note) },
                                onToggleComplete = { onToggleSetComplete(currentIdx, setIdx) },
                                onDeleteSet = {
                                    if (focusedSetKey == setStableKey) {
                                        focusedSetKey = null
                                    }
                                    onDeleteSet(currentIdx, setIdx)
                                },
                            )
                        }
                    }

                    FormElevatedActionButton(onClick = { onAddSet(currentIdx) }) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Добавить подход",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    val allSetsCompleted = currentExercise.sets.isNotEmpty() && currentExercise.sets.all { it.completed }
                    if (allSetsCompleted && currentIdx < exercises.lastIndex) {
                        val nextEx = exercises[currentIdx + 1]
                        val bannerScale = remember(currentExercise.id, allSetsCompleted) {
                            Animatable(if (animationMode.allowsFullMotion) 0.95f else 1f)
                        }
                        LaunchedEffect(currentExercise.id, allSetsCompleted, animationMode) {
                            if (animationMode.allowsFullMotion) {
                                bannerScale.animateTo(1f, animationSpec = FormMotion.SpringSnappy)
                            } else {
                                bannerScale.snapTo(1f)
                            }
                        }
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    val s = bannerScale.value
                                    scaleX = s
                                    scaleY = s
                                }
                                .pressScale(targetScale = 0.98f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    focusManager.clearFocus()
                                    onNextExercise()
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = colors.inspectorCompletedBg,
                            border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Все подходы выполнены!",
                                        color = colors.mintPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Далее: ${nextEx.name}",
                                        color = colors.textPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Следующее упражнение",
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Sticky Bottom Rest Timer + One-Handed Navigation Controls
        Surface(
            color = colors.surfaceCard,
            border = BorderStroke(1.dp, colors.borderSubtle),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (playerState.restTimer != null) {
                    ActiveRestTimerCard(
                        timer = playerState.restTimer,
                        timersState = timersState,
                        isRestTimerPaused = playerState.isRestTimerPaused,
                        soundEnabled = soundEnabled,
                        onToggleSound = onToggleSound,
                        onToggleRestTimerPause = onToggleRestTimerPause,
                        onAdjustRestTimer = onAdjustRestTimer,
                        onOpenTimePicker = { restPickerTarget = RestPickerTarget.ACTIVE_TIMER },
                        onSkipRestTimer = onSkipRestTimer,
                    )
                }

                // One-Handed Prev / Rest Start / Next Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FooterNavButton(
                        label = "Пред.",
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        enabled = currentIdx > 0,
                        onClick = {
                            focusManager.clearFocus()
                            onPreviousExercise()
                        },
                        modifier = Modifier.weight(1f),
                    )

                    if (playerState.restTimer == null && currentExercise != null) {
                        Surface(
                            modifier = Modifier
                                .weight(1.2f)
                                .defaultMinSize(minHeight = 46.dp)
                                .pressScale(targetScale = 0.96f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onStartRestTimer(currentIdx) },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.navActivePill,
                            border = BorderStroke(1.dp, colors.mintGlowBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Timer,
                                    contentDescription = null,
                                    tint = colors.mintPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Отдых ${currentExercise.restSeconds}с",
                                    color = colors.mintPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    val isLast = exercises.isEmpty() || currentIdx >= exercises.lastIndex
                    FooterNavButton(
                        label = if (isLast) "Финиш" else "След.",
                        icon = if (isLast) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        iconAfterText = true,
                        highlighted = isLast,
                        enabled = true,
                        onClick = {
                            focusManager.clearFocus()
                            if (isLast) onRequestFinish() else onNextExercise()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    // Rest Duration Picker Dialog (strictly separated: exercise rest vs active footer timer)
    restPickerTarget?.let { target ->
        val initialSeconds = when (target) {
            RestPickerTarget.EXERCISE -> currentExercise?.restSeconds ?: appSettings.defaultRestSeconds
            RestPickerTarget.ACTIVE_TIMER -> playerState.restTimer?.totalSeconds ?: appSettings.defaultRestSeconds
        }
        RestDurationPickerDialog(
            target = target,
            currentSeconds = initialSeconds,
            onSelectSeconds = { sec ->
                when (target) {
                    RestPickerTarget.EXERCISE -> {
                        if (currentExercise != null) {
                            onUpdateExerciseRestSeconds(currentIdx, sec)
                        }
                    }
                    RestPickerTarget.ACTIVE_TIMER -> {
                        onSetRestTimerPreset(sec)
                    }
                }
                restPickerTarget = null
            },
            onStartTimerWithSeconds = { sec ->
                when (target) {
                    RestPickerTarget.EXERCISE -> {
                        if (currentExercise != null) {
                            onStartExerciseRestTimerWithDuration(currentIdx, sec)
                        } else {
                            onSetRestTimerPreset(sec)
                        }
                    }
                    RestPickerTarget.ACTIVE_TIMER -> {
                        onSetRestTimerPreset(sec)
                    }
                }
                restPickerTarget = null
            },
            onDismiss = { restPickerTarget = null },
        )
    }

    // Exercise Jump List Bottom Sheet
    if (playerState.showExerciseJumpSheet) {
        ExerciseJumpBottomSheet(
            exercises = exercises,
            selectedIndex = currentIdx,
            onSelectIndex = { idx ->
                focusManager.clearFocus()
                onSelectExerciseIndex(idx)
            },
            onRemoveExercise = onRemoveExercise,
            onOpenAddExercise = onOpenAddExerciseSheet,
            onDismiss = onDismissJumpSheet,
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

    if (showAnatomyFocusDialog && currentExercise != null) {
        val primaryDef = MuscleDefinitions.ALL[currentExercise.targetMuscle]
        val secondaryDefs = currentExercise.secondaryMuscles.mapNotNull { raw ->
            val group = MuscleNormalizer.normalizeMuscleKeyPure(raw)
            val label = MuscleNormalizer.displayNameRu(raw)
            val def = group?.let { MuscleDefinitions.ALL[it] }
            Triple(label, def?.locationRu, def?.functionRu)
        }
        FormCardSheet(
            onDismissRequest = { showAnatomyFocusDialog = false },
            title = "Анатомический фокус",
            subtitle = currentExercise.name,
            size = FormCardSheetSize.MEDIUM,
            leadingIcon = Icons.Rounded.AccessibilityNew,
            footer = {
                FormPrimaryMintButton(onClick = { showAnatomyFocusDialog = false }) {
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
                    border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "Основная мышца: ${primaryDef?.nameRu ?: MuscleNormalizer.displayNameRu(currentExercise.targetMuscle.rawKey)}",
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
                                border = BorderStroke(1.dp, colors.borderSubtle),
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
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.mintGlowBorder),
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
                        imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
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
                    modifier = Modifier.weight(0.75f),
                )
            }
        }
    }
}

@Composable
private fun PlayerTopHeaderBar(
    title: String,
    exerciseIndex: Int,
    exercisesCount: Int,
    completedSets: Int,
    totalSets: Int,
    timersState: StateFlow<WorkoutTimersUiState>,
    isPaused: Boolean,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onCollapse: () -> Unit,
    onTogglePause: () -> Unit,
    onCancel: () -> Unit,
    onFinish: () -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(
            onClick = onCollapse,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Свернуть плеер",
                tint = colors.textPrimary,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = title,
                color = colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (exercisesCount > 0) {
                    "Упр. ${exerciseIndex + 1}/$exercisesCount · $completedSets/$totalSets подх."
                } else {
                    "Нет упражнений"
                },
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }

        // Live Stopwatch Chip (leaf observer for 1 Hz timer updates)
        PlayerStopwatchChip(
            timersState = timersState,
            isPaused = isPaused,
            onTogglePause = onTogglePause,
        )

        IconButton(
            onClick = onToggleSound,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                imageVector = if (soundEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                contentDescription = if (soundEnabled) "Звук таймера включён" else "Звук таймера выключен",
                tint = if (soundEnabled) colors.mintPrimary else colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
        }

        IconButton(
            onClick = onCancel,
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Отменить тренировку",
                tint = colors.textSecondary,
                modifier = Modifier.size(19.dp),
            )
        }

        Button(
            onClick = onFinish,
            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.mintPrimary,
                contentColor = colors.canvasBg,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Готово",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}

@Composable
private fun PlayerStopwatchChip(
    timersState: StateFlow<WorkoutTimersUiState>,
    isPaused: Boolean,
    onTogglePause: () -> Unit,
) {
    val colors = FormTheme.colors
    val timers by timersState.collectAsStateWithLifecycle()
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 40.dp)
            .pressScale(targetScale = 0.95f)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onTogglePause),
        shape = RoundedCornerShape(12.dp),
        color = if (isPaused) colors.warning.copy(alpha = 0.14f) else colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (isPaused) colors.warning.copy(alpha = 0.55f) else colors.borderElevated,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = if (isPaused) "Возобновить время" else "Пауза времени",
                tint = if (isPaused) colors.warning else colors.mintPrimary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = WorkoutDurationCalculator.formatStopwatch(timers.activeDraftElapsedSeconds),
                color = if (isPaused) colors.warning else colors.textPrimary,
                style = TabularMetricStyle.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
    }
}

@Composable
private fun ActiveSetRowCard(
    exerciseKey: String,
    setKey: String,
    set: ExerciseSet,
    setIndex: Int,
    bodyweightOnly: Boolean,
    allowExtraWeight: Boolean,
    isTimed: Boolean,
    weightUnit: WeightUnit,
    weightStepKg: Double,
    canDelete: Boolean,
    isInvalid: Boolean,
    showQuickSteppers: Boolean,
    onFocus: () -> Unit,
    onBlur: () -> Unit,
    onWeightChanged: (Double?) -> Unit,
    onCommitWeight: () -> Unit,
    onAdjustWeight: (Double) -> Unit,
    onRepsChanged: (Int) -> Unit,
    onAdjustReps: (Int) -> Unit,
    onSetNoteChanged: (String) -> Unit,
    onToggleComplete: () -> Unit,
    onDeleteSet: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val focusManager = LocalFocusManager.current

    fun displayWeightText(weightKg: Double?): String {
        if (weightKg == null) return ""
        if ((bodyweightOnly || allowExtraWeight) && weightKg <= 0.0) return ""
        return ProfileEngine.formatWeight(weightKg, weightUnit)
    }

    var weightText by remember(exerciseKey, setKey) {
        mutableStateOf(displayWeightText(set.weightKg))
    }
    var weightFocused by remember(exerciseKey, setKey) { mutableStateOf(false) }
    var lastObservedWeightKg by remember(exerciseKey, setKey) { mutableStateOf(set.weightKg) }
    var isDeleting by remember(exerciseKey, setKey) { mutableStateOf(false) }
    var noteText by remember(exerciseKey, setKey) { mutableStateOf(set.note.orEmpty()) }
    var noteFocused by remember(exerciseKey, setKey) { mutableStateOf(false) }
    var showNoteInput by remember(exerciseKey, setKey) { mutableStateOf(!set.note.isNullOrBlank()) }
    var prevCompleted by remember(exerciseKey, setKey) { mutableStateOf(set.completed) }
    val completionFlashAlpha = remember(exerciseKey, setKey) { Animatable(0f) }

    LaunchedEffect(set.completed, animationMode) {
        if (set.completed && !prevCompleted && animationMode.allowsFullMotion) {
            completionFlashAlpha.snapTo(0.28f)
            completionFlashAlpha.animateTo(0f, animationSpec = FormMotion.enterTween(340))
        } else if (!set.completed) {
            completionFlashAlpha.snapTo(0f)
        }
        prevCompleted = set.completed
    }

    LaunchedEffect(exerciseKey, setKey, set.note, noteFocused) {
        if (!noteFocused && noteText != set.note.orEmpty()) {
            noteText = set.note.orEmpty()
        }
        if (!set.note.isNullOrBlank() && !showNoteInput) {
            showNoteInput = true
        }
    }

    LaunchedEffect(exerciseKey, setKey, set.weightKg, weightFocused, bodyweightOnly, allowExtraWeight, weightUnit) {
        val prev = lastObservedWeightKg
        val next = set.weightKg
        lastObservedWeightKg = next
        if (!weightFocused) {
            val targetText = displayWeightText(next)
            if (weightText != targetText) {
                weightText = targetText
            }
        } else {
            val typedDisplay = weightText.toDoubleOrNull()
            val nextDisplay = next?.let { ProfileEngine.convertWeightForDisplay(it, weightUnit) }
            val differsFromTyped = when {
                typedDisplay == null && nextDisplay == null -> false
                typedDisplay == null || nextDisplay == null -> true
                else -> abs(typedDisplay - nextDisplay) > 0.25
            }
            if (prev != next && differsFromTyped) {
                weightText = displayWeightText(next)
            }
        }
    }

    var repsText by remember(exerciseKey, setKey) {
        mutableStateOf(if (set.reps > 0) set.reps.toString() else "")
    }
    var repsFocused by remember(exerciseKey, setKey) { mutableStateOf(false) }
    var lastObservedReps by remember(exerciseKey, setKey) { mutableIntStateOf(set.reps) }

    LaunchedEffect(exerciseKey, setKey, set.reps, repsFocused) {
        val externalChange = set.reps != lastObservedReps
        lastObservedReps = set.reps
        if (!repsFocused || externalChange) {
            val currentParsed = repsText.toIntOrNull() ?: 0
            if (!repsFocused || currentParsed != set.reps) {
                repsText = if (set.reps > 0) set.reps.toString() else ""
            }
        }
    }

    val containerColor by animateColorAsState(
        targetValue = when {
            isInvalid -> colors.danger.copy(alpha = 0.12f)
            set.completed -> colors.inspectorCompletedBg
            else -> colors.surfaceCard
        },
        animationSpec = FormMotion.tweenFor(animationMode, FormMotion.DURATION_FAST_MS),
        label = "setRowBg",
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isInvalid -> colors.danger
            set.completed -> colors.inspectorCompletedBorder
            showQuickSteppers -> colors.mintGlowBorder
            else -> colors.borderSubtle
        },
        animationSpec = FormMotion.tweenFor(animationMode, FormMotion.DURATION_FAST_MS),
        label = "setRowBorder",
    )
    val flashTint = colors.mintPrimary

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier
                .drawWithCache {
                    onDrawBehind {
                        val flash = completionFlashAlpha.value
                        if (flash > 0.002f) {
                            drawRect(color = flashTint.copy(alpha = flash))
                        }
                    }
                }
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Set Number Badge
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (set.completed) colors.mintPrimary else colors.surfaceElevated),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "${setIndex + 1}",
                        color = if (set.completed) colors.canvasBg else colors.textPrimary,
                        style = TabularMetricStyle.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                }

                // Weight Input or Bodyweight Pill
                Box(
                    modifier = Modifier
                        .weight(1.1f)
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (bodyweightOnly) {
                        Text(
                            text = "Свой вес",
                            color = colors.mintSoft,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    } else {
                        BasicTextField(
                            value = weightText,
                            onValueChange = { raw ->
                                val filtered = raw.replace(',', '.').filterIndexed { idx, ch ->
                                    ch.isDigit() || (ch == '.' && raw.replace(',', '.').indexOf('.') == idx)
                                }
                                if (filtered.length <= 6) {
                                    weightText = filtered
                                    if (filtered.isBlank()) {
                                        lastObservedWeightKg = null
                                        onWeightChanged(null)
                                    } else {
                                        filtered.toDoubleOrNull()?.let { parsed ->
                                            val weightKg = if (weightUnit == WeightUnit.LBS) {
                                                parsed / KG_TO_LBS
                                            } else {
                                                parsed
                                            }
                                            lastObservedWeightKg = weightKg
                                            onWeightChanged(weightKg)
                                        }
                                    }
                                }
                            },
                            singleLine = true,
                            textStyle = TabularMetricStyle.copy(
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                            ),
                            cursorBrush = SolidColor(colors.mintPrimary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    onCommitWeight()
                                    focusManager.clearFocus()
                                },
                                onDone = {
                                    onCommitWeight()
                                    focusManager.clearFocus()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { state ->
                                    val wasFocused = weightFocused
                                    weightFocused = state.isFocused
                                    if (state.isFocused) {
                                        onFocus()
                                    } else if (wasFocused) {
                                        if (!repsFocused) {
                                            onBlur()
                                        }
                                        if (!isDeleting) {
                                            onCommitWeight()
                                        }
                                    }
                                },
                            decorationBox = { innerTextField ->
                                Box(contentAlignment = Alignment.Center) {
                                    if (weightText.isEmpty()) {
                                        val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)
                                        Text(
                                            text = if (allowExtraWeight) "+ доп. $unitLabel" else "Подберите",
                                            color = colors.textSecondary,
                                            fontSize = 12.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    innerTextField()
                                }
                            },
                        )
                    }
                }

                // Reps Input
                Box(
                    modifier = Modifier
                        .weight(0.9f)
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceElevated)
                        .border(
                            1.dp,
                            if (isInvalid) colors.danger else colors.borderElevated,
                            RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    BasicTextField(
                        value = repsText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            repsText = digits
                            val parsedReps = digits.toIntOrNull() ?: 0
                            lastObservedReps = parsedReps
                            onRepsChanged(parsedReps)
                        },
                        singleLine = true,
                        textStyle = TabularMetricStyle.copy(
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                        cursorBrush = SolidColor(colors.mintPrimary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { state ->
                                val wasFocused = repsFocused
                                repsFocused = state.isFocused
                                if (state.isFocused) {
                                    onFocus()
                                } else if (wasFocused && !weightFocused) {
                                    onBlur()
                                }
                            },
                        decorationBox = { innerTextField ->
                            Box(contentAlignment = Alignment.Center) {
                                if (repsText.isEmpty()) {
                                    Text(
                                        text = "0",
                                        color = colors.textSecondary,
                                        fontSize = 14.sp,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }

                // Complete Checkmark Button (>= 44dp touch target)
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .pressScale(targetScale = 0.92f)
                        .clip(CircleShape)
                        .background(if (set.completed) colors.mintPrimary else colors.surfaceElevated)
                        .border(
                            width = 1.5.dp,
                            color = if (set.completed) colors.mintPrimary else colors.borderElevated,
                            shape = CircleShape,
                        )
                        .clickable {
                            focusManager.clearFocus()
                            onToggleComplete()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedCheckmarkIcon(
                        checked = set.completed,
                        tint = if (set.completed) colors.canvasBg else colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (canDelete) {
                    IconButton(
                        onClick = {
                            isDeleting = true
                            onBlur()
                            focusManager.clearFocus()
                            onDeleteSet()
                        },
                        modifier = Modifier.size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить подход",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.width(34.dp))
                }
            }

            if (showQuickSteppers) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!bodyweightOnly) {
                        val stepDisplay = if (weightUnit == WeightUnit.LBS) {
                            if (weightStepKg <= 1.5) 2.5 else 5.0
                        } else {
                            weightStepKg
                        }
                        val stepDeltaKg = if (weightUnit == WeightUnit.LBS) {
                            stepDisplay / KG_TO_LBS
                        } else {
                            stepDisplay
                        }
                        val unitLabel = ProfileEngine.weightUnitLabelRu(weightUnit)
                        val stepStr = formatWeightValue(stepDisplay)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniStepperPill(
                                label = "-$stepStr $unitLabel",
                                onClick = { onAdjustWeight(-stepDeltaKg) },
                            )
                            MiniStepperPill(
                                label = "+$stepStr $unitLabel",
                                onClick = { onAdjustWeight(stepDeltaKg) },
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(4.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val repDelta = if (isTimed) 5 else 1
                        val repLabel = if (isTimed) "сек" else "повт"
                        MiniStepperPill(
                            label = "-$repDelta $repLabel",
                            onClick = { onAdjustReps(-repDelta) },
                        )
                        MiniStepperPill(
                            label = "+$repDelta $repLabel",
                            onClick = { onAdjustReps(repDelta) },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { showNoteInput = !showNoteInput },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            tint = if (showNoteInput || !set.note.isNullOrBlank()) colors.mintPrimary else colors.textSecondary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (showNoteInput) "Скрыть заметку" else "Заметка к подходу",
                            color = if (!set.note.isNullOrBlank()) colors.mintSoft else colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showNoteInput,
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
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { raw ->
                        val next = raw.take(160)
                        noteText = next
                        onSetNoteChanged(next)
                    },
                    placeholder = {
                        Text(
                            text = "Техника, ощущения, пауза, запас...",
                            color = colors.textMuted,
                            fontSize = 11.sp,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.mintPrimary,
                        unfocusedBorderColor = colors.borderElevated,
                        focusedContainerColor = colors.surfaceElevated,
                        unfocusedContainerColor = colors.surfaceElevated,
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { fs -> noteFocused = fs.isFocused },
                )
            }
        }
    }
}

@Composable
private fun MiniStepperPill(
    label: String,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 32.dp)
            .pressScale(targetScale = 0.94f)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun SmallExerciseActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .defaultMinSize(minHeight = 36.dp)
            .pressScale(targetScale = 0.95f)
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(11.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                color = accent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RestCompactControlButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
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
        border = BorderStroke(1.dp, colors.borderElevated),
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

@Composable
private fun FooterNavButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconAfterText: Boolean = false,
    highlighted: Boolean = false,
) {
    val colors = FormTheme.colors
    val container = when {
        highlighted -> colors.mintPrimary
        else -> colors.surfaceElevated
    }
    val content = when {
        highlighted -> colors.canvasBg
        enabled -> colors.textPrimary
        else -> colors.textSecondary.copy(alpha = 0.45f)
    }
    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 46.dp)
            .pressScale(enabled = enabled, targetScale = 0.95f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = container,
        border = if (highlighted) null else BorderStroke(1.dp, colors.borderElevated),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!iconAfterText) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                color = content,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            if (iconAfterText) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(18.dp),
                )
            }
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
            RestPickerTarget.EXERCISE -> "Длительность отдыха"
            RestPickerTarget.ACTIVE_TIMER -> "Время таймера отдыха"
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
            if (target == RestPickerTarget.ACTIVE_TIMER) {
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
private fun ExerciseJumpBottomSheet(
    exercises: List<WorkoutExercise>,
    selectedIndex: Int,
    onSelectIndex: (Int) -> Unit,
    onRemoveExercise: (Int) -> Unit,
    onOpenAddExercise: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors

    FormCardSheet(
        onDismissRequest = onDismiss,
        title = "Упражнения тренировки",
        subtitle = "Выберите упражнение для быстрого перехода",
        size = FormCardSheetSize.MEDIUM,
        leadingIcon = Icons.Rounded.FormatListNumbered,
        footer = {
            FormPrimaryMintButton(onClick = onOpenAddExercise) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.canvasBg)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Добавить упражнение из каталога", fontWeight = FontWeight.ExtraBold)
            }
        },
    ) {
        if (exercises.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = FormTokens.sheetContentPaddingHorizontal,
                        vertical = FormTokens.sheetBodyPaddingVertical,
                    ),
            ) {
                FormInlineEmptyState(
                    title = "Список упражнений пуст",
                    subtitle = "Добавьте упражнение из каталога ниже.",
                    icon = Icons.Rounded.FitnessCenter,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .miuixOverscroll()
                    .padding(
                        horizontal = FormTokens.sheetContentPaddingHorizontal,
                        vertical = FormTokens.sheetBodyPaddingVertical,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(
                    items = exercises,
                    key = { idx, ex -> "${ex.id}_$idx" },
                    contentType = { _, _ -> "jump_exercise" },
                ) { idx, ex ->
                    val isCurrent = idx == selectedIndex
                    val doneSets = ex.sets.count { it.completed }
                    val isSkipped = ex.skipped == true
                    val statusSubtitle = when {
                        isSkipped -> "Пропущено"
                        doneSets == ex.sets.size && ex.sets.isNotEmpty() -> "Выполнено ($doneSets/${ex.sets.size})"
                        else -> "${MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey)} · $doneSets/${ex.sets.size} подх."
                    }
                    FormListRow(
                        title = "${idx + 1}. ${ex.name}",
                        subtitle = statusSubtitle,
                        selected = isCurrent,
                        titleColor = if (isCurrent) colors.mintPrimary else colors.textPrimary,
                        modifier = Modifier
                            .animateItem()
                            .pressScale(targetScale = 0.98f),
                        trailingContent = if (exercises.size > 1) {
                            {
                                IconButton(
                                    onClick = { onRemoveExercise(idx) },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Удалить упражнение",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        onClick = { onSelectIndex(idx) },
                    )
                }
            }
        }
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
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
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
                    border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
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
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.5f)),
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
                    .border(1.dp, colors.borderSubtle, RoundedCornerShape(FormTokens.cardCornerRadius))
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
                                1.dp,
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

private fun formatWeightValue(weight: Double): String {
    val rounded = (weight * 10.0).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        rounded.roundToInt().toString()
    } else {
        rounded.toString()
    }
}
