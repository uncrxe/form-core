package com.formcore.feature.workouts

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.ActivePlayerTokens
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.ActiveWorkoutEngine
import com.formcore.core.domain.KG_TO_LBS
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.ProgressionExerciseCategory
import com.formcore.core.model.AppSettings
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.SetEffortMath
import com.formcore.core.model.SetType
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutExercise
import com.formcore.core.model.effectiveType

@Composable
internal fun ActiveWorkoutExerciseCard(
    exercise: WorkoutExercise,
    exerciseIndex: Int,
    totalExercises: Int,
    catalogMatch: ExerciseLibraryItem?,
    customExercises: List<ExerciseLibraryItem>,
    equipmentList: List<com.formcore.core.model.EquipmentItem> = emptyList(),
    appSettings: AppSettings,
    invalidSetIndex: Int?,
    canRemoveExercise: Boolean,
    conservativeMode: Boolean = false,
    onOpenAnatomy: () -> Unit,
    onRemoveExercise: () -> Unit,
    onToggleSkip: () -> Unit,
    onToggleSetComplete: (Int) -> Unit,
    onWeightChanged: (Int, Double?) -> Unit,
    onCommitWeight: (Int) -> Unit,
    onAdjustWeight: (Int, Double) -> Unit,
    onRepsChanged: (Int, Int) -> Unit,
    onAdjustReps: (Int, Int) -> Unit,
    onSetRirChanged: (Int, Int?) -> Unit = { _, _ -> },
    onSetRpeChanged: (Int, Int?) -> Unit = { _, _ -> },
    onSetTypeChanged: (Int, SetType) -> Unit = { _, _ -> },
    onAddSet: () -> Unit,
    onOpenRestPicker: () -> Unit,
) {
    val colors = FormTheme.colors
    val focusManager = LocalFocusManager.current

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
            equipmentList = equipmentList,
            compoundStepKg = appSettings.compoundWeightStepKg,
            isolationStepKg = appSettings.isolationWeightStepKg,
        ).takeIf { it > 0.0 } ?: appSettings.compoundWeightStepKg
    }

    var manualSelectedSetIdx by remember(exercise.id) { mutableStateOf<Int?>(null) }
    var expandedEffortPicker by remember(exercise.id) { mutableStateOf<ActiveEffortPicker?>(null) }
    LaunchedEffect(exercise.sets.size) {
        val current = manualSelectedSetIdx
        if (current != null && current !in exercise.sets.indices) {
            manualSelectedSetIdx = null
        }
    }

    val firstIncompleteIdx = remember(exercise.sets) {
        exercise.sets.indexOfFirst { !it.completed }
    }
    val activeSetIdx = remember(exercise.sets, firstIncompleteIdx, manualSelectedSetIdx) {
        val manual = manualSelectedSetIdx
        when {
            exercise.sets.isEmpty() -> -1
            manual != null && manual in exercise.sets.indices -> manual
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
    val hasWeightValue = activeWeightKg != null && activeWeightKg > 0.0
    val weightValueText = when {
        bwOnly -> "0"
        isBodyweightZero -> "0"
        !hasWeightValue -> "—"
        else -> ProfileEngine.formatWeight(activeWeightKg!!, appSettings.weightUnit)
    }
    val weightInputInitial = when {
        bwOnly -> "0"
        !hasWeightValue -> ""
        else -> ProfileEngine.formatWeight(activeWeightKg!!, appSettings.weightUnit)
    }
    val weightUnitSublabel = if (isBodyweightZero) {
        "свой вес"
    } else {
        ProfileEngine.weightUnitLabelRu(appSettings.weightUnit)
    }
    val activeRepsValue = activeSet?.reps?.takeIf { it > 0 }
    val repsInputInitial = activeRepsValue?.toString().orEmpty()
    val plannedRepsValue = activeRepsValue
        ?: exercise.sets.firstOrNull()?.reps?.takeIf { it > 0 }
    val repsSummaryText = plannedRepsValue?.toString() ?: "—"
    val stepLabelText = ProfileEngine.formatWeight(
        if (appSettings.weightUnit == WeightUnit.LBS) stepDeltaKg else exerciseStepKg,
        appSettings.weightUnit,
    )

    val weightFocusRequester = remember(exercise.id) { FocusRequester() }
    val repsFocusRequester = remember(exercise.id) { FocusRequester() }
    var weightFocused by remember(exercise.id, activeSetIdx) { mutableStateOf(false) }
    var weightDirtySinceFocus by remember(exercise.id, activeSetIdx) { mutableStateOf(false) }
    var weightInputText by remember(exercise.id, activeSetIdx) { mutableStateOf(weightInputInitial) }
    LaunchedEffect(weightInputInitial, weightFocused, activeSetIdx) {
        if (!weightFocused && weightInputText != weightInputInitial) {
            weightInputText = weightInputInitial
        }
    }

    var repsFocused by remember(exercise.id, activeSetIdx) { mutableStateOf(false) }
    var repsInputText by remember(exercise.id, activeSetIdx) { mutableStateOf(repsInputInitial) }
    LaunchedEffect(repsInputInitial, repsFocused, activeSetIdx) {
        if (!repsFocused && repsInputText != repsInputInitial) {
            repsInputText = repsInputInitial
        }
    }

    val primaryMuscleName = remember(exercise.targetMuscle) {
        MuscleNormalizer.displayNameRu(exercise.targetMuscle.rawKey)
    }
    val difficultyLabel = remember(catalogMatch) {
        catalogMatch?.difficulty?.takeIf { it.isNotBlank() } ?: "Средний"
    }
    val isSkipped = exercise.skipped == true
    val allSetsCompleted = totalSetsCount > 0 && completedSetsCount == totalSetsCount
    val isAutoFilled = activeSet?.isAutoFilled == true
    val activeValueColor = if (isAutoFilled) colors.textSecondary else colors.textPrimary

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
                                weightFocusRequester.requestFocus()
                            }
                        },
                        valueColor = activeValueColor,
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

                        val progressionNote = exercise.progressionRecommendationRu
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                        if (progressionNote != null) {
                            Text(
                                text = progressionNote,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("workout_ex_${exerciseIndex}_progression_note"),
                            )
                        }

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
                            text = "$totalSetsCount  x  $repsSummaryText",
                            color = activeValueColor,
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
                        modifier = Modifier.width(44.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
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
                                setType = set.setType.effectiveType(),
                                onClick = {
                                    if (!set.completed) {
                                        manualSelectedSetIdx = null
                                    }
                                    onToggleSetComplete(setIdx)
                                },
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

                // 3. Large Inline Controls: Weight (+/- step) | Reps + Add Set (+) | SetType/RIR/RPE | 1-Tap Complete
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (exercise.sets.size > 1 || exercise.sets.any { it.completed }) {
                        ActiveSetSelectorStrip(
                            sets = exercise.sets,
                            selectedIdx = activeSetIdx,
                            exerciseIndex = exerciseIndex,
                            onSelectSet = { chosenIdx ->
                                focusManager.clearFocus()
                                manualSelectedSetIdx = chosenIdx
                            },
                        )
                    }

                    // Weight inline numeric input + configured step +/- buttons
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = when {
                                    activeSetIdx >= 0 && activeSet?.completed == true ->
                                        "Вес · Подход ${activeSetIdx + 1} (выполнен · $weightUnitSublabel)"
                                    activeSetIdx >= 0 ->
                                        "Вес · Подход ${activeSetIdx + 1} ($weightUnitSublabel)"
                                    else -> "Вес ($weightUnitSublabel)"
                                },
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!bwOnly && stepDisplay > 0.0) {
                                Text(
                                    text = "шаг $stepLabelText ${ProfileEngine.weightUnitLabelRu(appSettings.weightUnit)}",
                                    color = colors.textSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                )
                            }
                        }

                        InlineNumericStepperField(
                            valueText = weightInputText,
                            placeholder = "—",
                            controlsEnabled = !bwOnly && activeSetIdx >= 0,
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Next,
                            focusRequester = weightFocusRequester,
                            stepperButtonSize = 46.dp,
                            fieldHeight = 52.dp,
                            onValueChange = { raw ->
                                if (activeSetIdx < 0 || bwOnly) return@InlineNumericStepperField
                                val sanitized = sanitizeDecimalInput(raw)
                                weightInputText = sanitized
                                weightDirtySinceFocus = true
                                val parsedKg = when {
                                    sanitized.isEmpty() -> null
                                    sanitized == "." -> return@InlineNumericStepperField
                                    else -> {
                                        val num = sanitized.toDoubleOrNull() ?: return@InlineNumericStepperField
                                        val kg = if (appSettings.weightUnit == WeightUnit.LBS) {
                                            num / KG_TO_LBS
                                        } else {
                                            num
                                        }
                                        kg.coerceIn(0.0, 999.0)
                                    }
                                }
                                onWeightChanged(activeSetIdx, parsedKg)
                            },
                            onFocusChanged = { focused ->
                                if (!focused && weightFocused && weightDirtySinceFocus && activeSetIdx >= 0 && !bwOnly) {
                                    weightDirtySinceFocus = false
                                    onCommitWeight(activeSetIdx)
                                }
                                weightFocused = focused
                            },
                            onKeyboardAction = {
                                repsFocusRequester.requestFocus()
                            },
                            onDecrement = {
                                if (activeSetIdx >= 0 && !bwOnly) {
                                    focusManager.clearFocus()
                                    onAdjustWeight(activeSetIdx, -stepDeltaKg)
                                }
                            },
                            onIncrement = {
                                if (activeSetIdx >= 0 && !bwOnly) {
                                    focusManager.clearFocus()
                                    onAdjustWeight(activeSetIdx, stepDeltaKg)
                                }
                            },
                            decrementTag = "workout_ex_${exerciseIndex}_weight_minus",
                            incrementTag = "workout_ex_${exerciseIndex}_weight_plus",
                            valueTag = "workout_ex_${exerciseIndex}_weight_value",
                            decrementDescription = "Уменьшить вес",
                            incrementDescription = "Увеличить вес",
                            valueColor = activeValueColor,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (!bwOnly && !exercise.isBodyweight && activeSetIdx >= 0 && !hasWeightValue && weightInputText.isEmpty()) {
                            Text(
                                text = "Подберите вес один раз, он запомнится",
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                modifier = Modifier.testTag("workout_ex_${exerciseIndex}_weight_hint"),
                            )
                        }
                    }

                    // Reps inline numeric input + direct "+" add set button
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isTimed) "Время (сек)" else "Повторения",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            InlineNumericStepperField(
                                valueText = repsInputText,
                                placeholder = "—",
                                controlsEnabled = activeSetIdx >= 0,
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done,
                                focusRequester = repsFocusRequester,
                                stepperButtonSize = 44.dp,
                                fieldHeight = 52.dp,
                                onValueChange = { raw ->
                                    if (activeSetIdx < 0) return@InlineNumericStepperField
                                    val sanitized = sanitizeIntegerInput(raw)
                                    repsInputText = sanitized
                                    val parsed = sanitized.toIntOrNull()?.coerceIn(0, 999) ?: 0
                                    onRepsChanged(activeSetIdx, parsed)
                                },
                                onFocusChanged = { focused ->
                                    repsFocused = focused
                                },
                                onKeyboardAction = {
                                    focusManager.clearFocus()
                                },
                                onDecrement = {
                                    if (activeSetIdx >= 0) {
                                        focusManager.clearFocus()
                                        onAdjustReps(activeSetIdx, -repDelta)
                                    }
                                },
                                onIncrement = {
                                    if (activeSetIdx >= 0) {
                                        focusManager.clearFocus()
                                        onAdjustReps(activeSetIdx, repDelta)
                                    }
                                },
                                decrementTag = "workout_ex_${exerciseIndex}_reps_minus",
                                incrementTag = "workout_ex_${exerciseIndex}_reps_plus",
                                valueTag = "workout_ex_${exerciseIndex}_reps_value",
                                decrementDescription = "Уменьшить повторения",
                                incrementDescription = "Увеличить повторения",
                                valueColor = activeValueColor,
                                modifier = Modifier.weight(1f),
                            )

                            Surface(
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("workout_ex_${exerciseIndex}_add_set")
                                    .pressScale(targetScale = 0.94f)
                                    .clip(RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius))
                                    .clickable(
                                        onClickLabel = "Добавить подход",
                                        onClick = {
                                            focusManager.clearFocus()
                                            manualSelectedSetIdx = null
                                            onAddSet()
                                        },
                                    ),
                                shape = RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius),
                                color = colors.activeMintPillBg,
                                border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Добавить подход",
                                        tint = colors.mintPrimary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (activeSetIdx >= 0 && activeSet != null) {
                        val activeSetType = activeSet.setType.effectiveType()
                        ActiveEffortControlBar(
                            setType = activeSetType,
                            rir = activeSet.rir,
                            rpe = activeSet.rpe,
                            expandedPicker = expandedEffortPicker,
                            exerciseIndex = exerciseIndex,
                            enabled = true,
                            onTogglePicker = { target ->
                                focusManager.clearFocus()
                                expandedEffortPicker = if (expandedEffortPicker == target) null else target
                            },
                        )

                        AnimatedVisibility(visible = expandedEffortPicker != null) {
                            expandedEffortPicker?.let { picker ->
                                ActiveEffortPickerPanel(
                                    expandedPicker = picker,
                                    currentType = activeSetType,
                                    currentRir = activeSet.rir,
                                    currentRpe = activeSet.rpe,
                                    exerciseIndex = exerciseIndex,
                                    onSelectType = { chosen ->
                                        onSetTypeChanged(activeSetIdx, chosen)
                                        expandedEffortPicker = null
                                    },
                                    onSelectRir = { chosen ->
                                        onSetRirChanged(activeSetIdx, chosen)
                                        expandedEffortPicker = null
                                    },
                                    onSelectRpe = { chosen ->
                                        onSetRpeChanged(activeSetIdx, chosen)
                                        expandedEffortPicker = null
                                    },
                                    onClose = { expandedEffortPicker = null },
                                )
                            }
                        }

                        SetEffortMath.consistencyHintRu(activeSetType, activeSet.rir, activeSet.rpe)?.let { mismatchHint ->
                            Text(
                                text = mismatchHint,
                                color = colors.warning,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                modifier = Modifier.testTag("workout_ex_${exerciseIndex}_effort_hint"),
                            )
                        }

                        if (conservativeMode &&
                            (activeSetType == SetType.FAILURE || activeSet.rir == 0 || activeSet.rpe == 10)
                        ) {
                            Text(
                                text = "Консервативный режим: при дискомфорте оставляйте RIR 1–2.",
                                color = colors.warning,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                            )
                        }
                    }

                    // 1-Tap Complete Set + Auto-start Rest Timer button
                    if (activeSetIdx >= 0 && activeSet?.completed == false) {
                        val isInvalidActive = invalidSetIndex == activeSetIdx
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("workout_ex_${exerciseIndex}_complete_active_set")
                                .pressScale(targetScale = 0.97f)
                                .clip(RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius))
                                .clickable(
                                    onClickLabel = "Отметить подход ${activeSetIdx + 1}",
                                    onClick = {
                                        focusManager.clearFocus()
                                        manualSelectedSetIdx = null
                                        onToggleSetComplete(activeSetIdx)
                                    },
                                ),
                            shape = RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius),
                            color = colors.mintPrimary,
                            border = if (isInvalidActive) {
                                BorderStroke(ActivePlayerTokens.setCircleStrokeWidth, colors.danger)
                            } else {
                                null
                            },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = colors.canvasBg,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Отметить подход ${activeSetIdx + 1}",
                                    color = colors.canvasBg,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    } else if (activeSetIdx >= 0 && firstIncompleteIdx >= 0 && firstIncompleteIdx != activeSetIdx) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius))
                                .clickable {
                                    focusManager.clearFocus()
                                    manualSelectedSetIdx = null
                                },
                            shape = RoundedCornerShape(ActivePlayerTokens.addSetButtonCornerRadius),
                            color = colors.activeMintPillBg,
                            border = BorderStroke(ActivePlayerTokens.borderThickness, colors.mintGlowBorder),
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "Перейти к подходу ${firstIncompleteIdx + 1}",
                                    color = colors.mintPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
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

