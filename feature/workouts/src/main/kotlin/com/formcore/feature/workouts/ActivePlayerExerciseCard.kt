package com.formcore.feature.workouts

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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.formcore.core.model.WeightUnit
import com.formcore.core.model.WorkoutExercise

@Composable
internal fun ActiveWorkoutExerciseCard(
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

