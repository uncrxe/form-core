package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.ExerciseLibraryItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.ProgramExerciseTemplate
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.WorkoutProgram
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProgramEditorSheet(
    program: WorkoutProgram,
    allExercises: List<ExerciseLibraryItem>,
    evaluateCandidate: (ExerciseLibraryItem, Double?) -> ExerciseSafetyBannerInfo,
    onSave: (program: WorkoutProgram, syncToSchedule: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember(program.id) { mutableStateOf(program.name) }
    var description by remember(program.id) { mutableStateOf(program.description) }
    var goal by remember(program.id) { mutableStateOf(program.goal) }
    var days by remember(program.id) {
        mutableStateOf(
            if (program.workouts.isNotEmpty()) program.workouts
            else listOf(
                ProgramWorkoutDay(
                    id = "w_${System.currentTimeMillis()}_0",
                    dayName = "День 1: Тренировка А",
                    targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                    estimatedDuration = 55,
                    exercises = emptyList(),
                )
            )
        )
    }
    var syncToSchedule by remember(program.id) { mutableStateOf(false) }
    var pickerTargetDayIndex by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.emeraldCanvas,
        contentColor = colors.emeraldTextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .miuixOverscroll(allowTop = false)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EmeraldModalHeader(
                title = "Редактор программы",
                subtitle = "Дни, упражнения, подходы, веса и Safety Guard",
                onClose = onDismiss,
            )

            EmeraldInputField(
                value = name,
                onValueChange = { name = it },
                label = "Название программы *",
            )
            EmeraldInputField(
                value = description,
                onValueChange = { description = it },
                label = "Описание",
                singleLine = false,
                maxLines = 3,
            )

            EmeraldSectionLabel("Цель программы")
            GoalChipsSelector(selectedGoal = goal, onSelectGoal = { goal = it })

            EmeraldSectionLabel("Тренировочные дни (${days.size})")

            days.forEachIndexed { dayIdx, day ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.emeraldInset)
                        .border(1.dp, colors.emeraldBorder, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            EmeraldInputField(
                                value = day.dayName,
                                onValueChange = { newTitle ->
                                    days = days.mapIndexed { i, d ->
                                        if (i == dayIdx) d.copy(dayName = newTitle) else d
                                    }
                                },
                                label = "День ${dayIdx + 1}",
                                modifier = Modifier.weight(1f),
                            )
                            if (days.size > 1) {
                                IconButton(
                                    onClick = {
                                        days = days.filterIndexed { i, _ -> i != dayIdx }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Удалить день",
                                        tint = colors.danger,
                                    )
                                }
                            }
                        }

                        day.exercises.forEachIndexed { exIdx, ex ->
                            val matchedCatalog = remember(ex.exerciseId, ex.name, allExercises.size) {
                                allExercises.firstOrNull {
                                    (ex.exerciseId != null && it.id == ex.exerciseId) ||
                                        it.name.equals(ex.name, ignoreCase = true)
                                }
                            }
                            val safetyBanner = remember(ex.exerciseId, ex.name, ex.targetWeight) {
                                matchedCatalog?.let {
                                    evaluateCandidate(it, ex.targetWeight.takeIf { w -> w > 0.0 })
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = colors.emeraldCardBottom,
                                border = BorderStroke(
                                    1.dp,
                                    if (safetyBanner?.decision?.allowed == false) {
                                        colors.danger.copy(alpha = 0.5f)
                                    } else {
                                        colors.emeraldBorder
                                    },
                                ),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ex.name,
                                                color = colors.emeraldTextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey),
                                                color = colors.emeraldSubCaption,
                                                fontSize = 11.sp,
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                enabled = exIdx > 0,
                                                onClick = {
                                                    if (exIdx > 0) {
                                                        val mutable = day.exercises.toMutableList()
                                                        val item = mutable.removeAt(exIdx)
                                                        mutable.add(exIdx - 1, item)
                                                        days = days.mapIndexed { i, d ->
                                                            if (i == dayIdx) d.copy(exercises = mutable) else d
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                                    contentDescription = "Вверх",
                                                    tint = if (exIdx > 0) colors.emeraldTextSecondary else colors.emeraldBorder,
                                                )
                                            }
                                            IconButton(
                                                enabled = exIdx < day.exercises.lastIndex,
                                                onClick = {
                                                    if (exIdx < day.exercises.lastIndex) {
                                                        val mutable = day.exercises.toMutableList()
                                                        val item = mutable.removeAt(exIdx)
                                                        mutable.add(exIdx + 1, item)
                                                        days = days.mapIndexed { i, d ->
                                                            if (i == dayIdx) d.copy(exercises = mutable) else d
                                                        }
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                                    contentDescription = "Вниз",
                                                    tint = if (exIdx < day.exercises.lastIndex) colors.emeraldTextSecondary else colors.emeraldBorder,
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    val remaining = day.exercises.filterIndexed { i, _ -> i != exIdx }
                                                    days = days.mapIndexed { i, d ->
                                                        if (i == dayIdx) d.copy(exercises = remaining) else d
                                                    }
                                                },
                                                modifier = Modifier.size(30.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Delete,
                                                    contentDescription = "Удалить упражнение",
                                                    tint = colors.danger,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        EmeraldInputField(
                                            value = ex.sets.toString(),
                                            onValueChange = { raw ->
                                                val v = raw.filter(Char::isDigit).toIntOrNull() ?: 0
                                                days = updateDayExercise(days, dayIdx, exIdx) {
                                                    it.copy(sets = v.coerceIn(0, 20))
                                                }
                                            },
                                            label = "Подх.",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f),
                                        )
                                        EmeraldInputField(
                                            value = ex.reps.toString(),
                                            onValueChange = { raw ->
                                                val v = raw.filter(Char::isDigit).toIntOrNull() ?: 0
                                                days = updateDayExercise(days, dayIdx, exIdx) {
                                                    it.copy(reps = v.coerceIn(0, 100))
                                                }
                                            },
                                            label = "Повт.",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f),
                                        )
                                        EmeraldInputField(
                                            value = ex.restSeconds.toString(),
                                            onValueChange = { raw ->
                                                val v = raw.filter(Char::isDigit).toIntOrNull() ?: 0
                                                days = updateDayExercise(days, dayIdx, exIdx) {
                                                    it.copy(restSeconds = v.coerceIn(0, 600))
                                                }
                                            },
                                            label = "Отд (с)",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!ex.isBodyweight) {
                                            val weightString = if (ex.targetWeight <= 0.0) {
                                                ""
                                            } else if (ex.targetWeight % 1.0 == 0.0) {
                                                ex.targetWeight.roundToInt().toString()
                                            } else {
                                                ex.targetWeight.toString()
                                            }
                                            EmeraldInputField(
                                                value = weightString,
                                                onValueChange = { raw ->
                                                    val parsed = raw.replace(',', '.').toDoubleOrNull() ?: 0.0
                                                    days = updateDayExercise(days, dayIdx, exIdx) {
                                                        it.copy(
                                                            targetWeight = parsed.coerceAtLeast(0.0),
                                                            targetWeightOrigin = if (parsed > 0.0) "user" else "none",
                                                        )
                                                    }
                                                },
                                                label = "Вес (кг)",
                                                keyboardType = KeyboardType.Decimal,
                                                modifier = Modifier.weight(1.1f),
                                            )
                                        }
                                    }

                                    if (safetyBanner != null) {
                                        if (!safetyBanner.decision.allowed && safetyBanner.decision.vetoReasons.isNotEmpty()) {
                                            Text(
                                                text = "Safety Guard: ${safetyBanner.decision.vetoReasons.first()}",
                                                color = colors.danger,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                            )
                                        } else {
                                            Text(
                                                text = "Ориентир старта: ${safetyBanner.startingWeight.displayLabel}",
                                                color = colors.emeraldAccent,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { pickerTargetDayIndex = dayIdx },
                            shape = RoundedCornerShape(12.dp),
                            color = colors.navActivePill,
                            border = BorderStroke(1.dp, colors.mintGlowBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = colors.emeraldAccent,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Добавить упражнение из каталога",
                                    color = colors.emeraldTextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        val nextNum = days.size + 1
                        val newDay = ProgramWorkoutDay(
                            id = "w_${System.currentTimeMillis()}_$nextNum",
                            dayName = "День $nextNum: Тренировка",
                            targetMuscleGroups = listOf(MuscleGroup.CHEST, MuscleGroup.LATS),
                            estimatedDuration = 55,
                            exercises = emptyList(),
                        )
                        days = days + newDay
                    },
                shape = RoundedCornerShape(14.dp),
                color = colors.emeraldInset,
                border = BorderStroke(1.dp, colors.emeraldBorder),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.emeraldTextPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Добавить тренировочный день",
                        color = colors.emeraldTextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            EmeraldSwitchRow(
                title = "Синхронизировать с расписанием недели",
                subtitle = "Обновит силовые слоты в недельном календаре",
                checked = syncToSchedule,
                onCheckedChange = { syncToSchedule = it },
            )

            FormPrimaryMintButton(
                onClick = {
                    val sanitizedDays = days.map { day ->
                        val muscles = day.exercises.map { it.targetMuscle }.distinct()
                        day.copy(
                            targetMuscleGroups = muscles.ifEmpty { day.targetMuscleGroups },
                            exercises = day.exercises.map { ex ->
                                ex.copy(
                                    sets = ex.sets.coerceAtLeast(1),
                                    reps = ex.reps.coerceAtLeast(1),
                                    restSeconds = ex.restSeconds.coerceAtLeast(15),
                                )
                            },
                        )
                    }
                    onSave(
                        program.copy(
                            name = name.trim().ifEmpty { program.name },
                            description = description.trim(),
                            goal = goal.trim().ifEmpty { program.goal },
                            daysPerWeek = sanitizedDays.size.coerceAtLeast(1),
                            workouts = sanitizedDays,
                        ),
                        syncToSchedule,
                    )
                },
            ) {
                Text(
                    text = "Сохранить программу",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    val targetDayIdx = pickerTargetDayIndex
    if (targetDayIdx != null && targetDayIdx in days.indices) {
        ExercisePickerSheet(
            allExercises = allExercises,
            evaluateCandidate = evaluateCandidate,
            onSelectExercise = { selectedItem ->
                val eval = evaluateCandidate(selectedItem, null)
                val recommendedWeight = eval.startingWeight.workingWeightKg ?: 0.0
                val template = ProgramExerciseTemplate(
                    exerciseId = selectedItem.id,
                    name = selectedItem.name,
                    targetMuscle = selectedItem.primaryMuscle,
                    secondaryMuscles = selectedItem.secondaryMuscles,
                    isBodyweight = selectedItem.isBodyweight,
                    requiredEquipment = selectedItem.requiredEquipment,
                    sets = selectedItem.defaultSets,
                    reps = selectedItem.defaultReps,
                    targetWeight = recommendedWeight,
                    targetWeightOrigin = if (recommendedWeight > 0.0) "auto" else "none",
                    weightRecommendationReason = eval.startingWeight.reason,
                    restSeconds = selectedItem.defaultRestSeconds,
                    technique = selectedItem.technique.takeIf(String::isNotBlank),
                )
                days = days.mapIndexed { idx, d ->
                    if (idx == targetDayIdx) d.copy(exercises = d.exercises + template) else d
                }
                pickerTargetDayIndex = null
            },
            onDismiss = { pickerTargetDayIndex = null },
        )
    }
}

private fun updateDayExercise(
    days: List<ProgramWorkoutDay>,
    dayIndex: Int,
    exerciseIndex: Int,
    transform: (ProgramExerciseTemplate) -> ProgramExerciseTemplate,
): List<ProgramWorkoutDay> = days.mapIndexed { dIdx, day ->
    if (dIdx != dayIndex) day
    else day.copy(
        exercises = day.exercises.mapIndexed { eIdx, ex ->
            if (eIdx == exerciseIndex) transform(ex) else ex
        }
    )
}
