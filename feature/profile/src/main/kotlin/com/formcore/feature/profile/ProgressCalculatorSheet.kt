package com.formcore.feature.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormInlineEmptyState
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormSwitchRow
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTile
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.CalculatorExerciseInput
import com.formcore.core.domain.CalculatorExerciseRole
import com.formcore.core.domain.CalculatorInput
import com.formcore.core.domain.CalculatorMode
import com.formcore.core.domain.ExperienceLevel
import com.formcore.core.domain.FeasibilityStatus
import com.formcore.core.domain.PeriodizationType
import com.formcore.core.domain.ProgressionCalculatorConfig
import com.formcore.core.domain.ProgressionCalculatorEngine
import com.formcore.core.domain.ProgressionCalculatorResult
import com.formcore.core.domain.ProgressionCalculatorSeed
import com.formcore.core.domain.UnifiedExerciseCatalog
import com.formcore.core.domain.UnifiedExerciseEntry
import com.formcore.core.domain.WeightStepValidation
import com.formcore.core.domain.WeeklyPlanRow
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.ExerciseCategoryKey
import com.formcore.core.model.ExerciseLibraryItem
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

private val CalcJson = Json { ignoreUnknownKeys = true }

private fun formatStepClean(value: Double): String =
    if (value % 1.0 == 0.0) value.roundToInt().toString() else value.toString()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProgressCalculatorDialog(
    onDismissRequest: () -> Unit,
    seed: ProgressionCalculatorSeed = ProgressionCalculatorSeed(),
    customExercises: List<ExerciseLibraryItem> = emptyList(),
) {
    val colors = FormTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val initialStepStr = remember(seed.weightStepKg) {
        formatStepClean(
            seed.weightStepKg.coerceIn(
                ProgressionCalculatorConfig.Bounds.MIN_WEIGHT_STEP_KG,
                ProgressionCalculatorConfig.Bounds.MAX_WEIGHT_STEP_KG,
            ),
        )
    }

    var modeRaw by rememberSaveable { mutableStateOf(CalculatorMode.POWERLIFTING.name) }
    var exercisesJson by rememberSaveable {
        mutableStateOf(CalcJson.encodeToString(seed.exercises))
    }
    var goalExerciseIndex by rememberSaveable { mutableIntStateOf(0) }
    var current1RmStr by rememberSaveable { mutableStateOf("") }
    var targetGoalStr by rememberSaveable { mutableStateOf("") }
    var durationWeeksStr by rememberSaveable { mutableStateOf("12") }
    var experienceRaw by rememberSaveable { mutableStateOf(seed.experienceLevel.name) }
    var workoutsPerWeek by rememberSaveable { mutableIntStateOf(seed.workoutsPerWeek) }
    var muscleGroupFrequency by rememberSaveable { mutableIntStateOf(2) }
    var weightStepStr by rememberSaveable { mutableStateOf(initialStepStr) }
    var periodizationRaw by rememberSaveable { mutableStateOf(PeriodizationType.AUTO.name) }
    var includeAutoAccessories by rememberSaveable { mutableStateOf(true) }

    var showResultView by rememberSaveable { mutableStateOf(false) }
    var isPickerOpen by rememberSaveable { mutableStateOf(false) }
    var pickerEditIndex by rememberSaveable { mutableIntStateOf(-1) } // -1 => add new
    var pickerTargetRoleRaw by rememberSaveable { mutableStateOf(CalculatorExerciseRole.PRIMARY.name) }
    var pickerSearchQuery by rememberSaveable { mutableStateOf("") }
    var pickerCategoryRaw by rememberSaveable { mutableStateOf("ALL") }

    var copyNotice by remember { mutableStateOf(false) }
    val resultListState = rememberLazyListState()

    val mode = remember(modeRaw) {
        CalculatorMode.entries.firstOrNull { it.name == modeRaw } ?: CalculatorMode.POWERLIFTING
    }
    val experienceLevel = remember(experienceRaw) {
        ExperienceLevel.entries.firstOrNull { it.name == experienceRaw } ?: ExperienceLevel.INTERMEDIATE
    }
    val periodizationType = remember(periodizationRaw) {
        PeriodizationType.entries.firstOrNull { it.name == periodizationRaw } ?: PeriodizationType.AUTO
    }

    val exercises = remember(exercisesJson) {
        runCatching { CalcJson.decodeFromString<List<CalculatorExerciseInput>>(exercisesJson) }
            .getOrElse { emptyList() }
    }

    fun updateExercises(updated: List<CalculatorExerciseInput>) {
        exercisesJson = CalcJson.encodeToString(updated)
        copyNotice = false
    }

    val primaryExercises = remember(exercises) {
        exercises.filter { it.role == CalculatorExerciseRole.PRIMARY }.ifEmpty { exercises.take(1) }
    }
    val safeGoalPrimary = remember(primaryExercises, goalExerciseIndex) {
        if (primaryExercises.isEmpty()) {
            null
        } else {
            primaryExercises.getOrNull(goalExerciseIndex.coerceIn(0, primaryExercises.lastIndex))
        }
    }

    val parsed1Rm = remember(current1RmStr) {
        if (current1RmStr.isBlank()) null else current1RmStr.replace(',', '.').toDoubleOrNull()
    }
    val parsedGoal = remember(targetGoalStr) {
        targetGoalStr.replace(',', '.').toDoubleOrNull()
    }
    val parsedWeeks = remember(durationWeeksStr) {
        durationWeeksStr.toIntOrNull()
    }
    val parsedStep = remember(weightStepStr) {
        weightStepStr.replace(',', '.').toDoubleOrNull()
    }
    val stepValidation = remember(parsedStep) {
        parsedStep?.let { ProgressionCalculatorEngine.validateAndNormalizeWeightStep(it) }
    }

    val builtInput = remember(
        mode,
        exercises,
        safeGoalPrimary,
        parsed1Rm,
        parsedGoal,
        parsedWeeks,
        experienceLevel,
        workoutsPerWeek,
        muscleGroupFrequency,
        parsedStep,
        periodizationType,
        includeAutoAccessories,
    ) {
        val goalPrimary = safeGoalPrimary ?: return@remember null
        val goalKg = parsedGoal ?: return@remember null
        val weeks = parsedWeeks ?: return@remember null
        val stepKg = parsedStep ?: return@remember null

        val idxOfGoal = exercises.indexOfFirst { it === goalPrimary }
            .takeIf { it >= 0 }
            ?: exercises.indexOf(goalPrimary)
        val extras = if (idxOfGoal >= 0) exercises.filterIndexed { i, _ -> i != idxOfGoal } else emptyList()

        CalculatorInput(
            mode = mode,
            exerciseName = goalPrimary.name,
            workingWeightKg = goalPrimary.workingWeightKg,
            workingSets = goalPrimary.sets,
            workingReps = goalPrimary.reps,
            current1RmKg = parsed1Rm ?: goalPrimary.explicit1RmKg,
            targetGoalWeightKg = goalKg,
            durationWeeks = weeks,
            experienceLevel = experienceLevel,
            workoutsPerWeek = workoutsPerWeek,
            weightStepKg = stepKg,
            periodizationType = periodizationType,
            primaryExerciseId = goalPrimary.id,
            primaryMuscle = goalPrimary.primaryMuscle,
            secondaryMuscles = goalPrimary.secondaryMuscles,
            repRangeMin = goalPrimary.repRangeMin,
            repRangeMax = goalPrimary.repRangeMax,
            muscleGroupFrequencyPerWeek = muscleGroupFrequency,
            includeAutoAccessories = includeAutoAccessories,
            extraExercises = extras,
        )
    }

    val validationErrors = remember(
        exercises,
        safeGoalPrimary,
        current1RmStr,
        parsed1Rm,
        targetGoalStr,
        parsedGoal,
        durationWeeksStr,
        parsedWeeks,
        weightStepStr,
        parsedStep,
        stepValidation,
        builtInput,
    ) {
        buildList {
            if (exercises.isEmpty() || safeGoalPrimary == null) {
                add("Добавьте хотя бы одно упражнение из каталога.")
            } else {
                if (!safeGoalPrimary.workingWeightKg.isFinite() || safeGoalPrimary.workingWeightKg <= 0.0) {
                    add("Укажите рабочий вес больше 0 кг для «${safeGoalPrimary.name}».")
                }
                if (safeGoalPrimary.sets !in ProgressionCalculatorConfig.Bounds.MIN_SETS..ProgressionCalculatorConfig.Bounds.MAX_SETS) {
                    add("Укажите число подходов от ${ProgressionCalculatorConfig.Bounds.MIN_SETS} до ${ProgressionCalculatorConfig.Bounds.MAX_SETS}.")
                }
                if (safeGoalPrimary.reps !in ProgressionCalculatorConfig.Bounds.MIN_REPS..ProgressionCalculatorConfig.Bounds.MAX_REPS) {
                    add("Укажите число повторений от ${ProgressionCalculatorConfig.Bounds.MIN_REPS} до ${ProgressionCalculatorConfig.Bounds.MAX_REPS}.")
                }
            }
            if (current1RmStr.isNotBlank() && (parsed1Rm == null || !parsed1Rm.isFinite() || parsed1Rm <= 0.0)) {
                add("Текущий 1ПМ должен быть числом больше 0 кг.")
            }
            if (parsedGoal == null || !parsedGoal.isFinite() || parsedGoal <= 0.0) {
                add("Укажите целевой вес больше 0 кг.")
            }
            if (parsedWeeks == null || parsedWeeks !in ProgressionCalculatorConfig.Bounds.MIN_DURATION_WEEKS..ProgressionCalculatorConfig.Bounds.MAX_DURATION_WEEKS) {
                add("Укажите срок цикла от ${ProgressionCalculatorConfig.Bounds.MIN_DURATION_WEEKS} до ${ProgressionCalculatorConfig.Bounds.MAX_DURATION_WEEKS} недель.")
            }
            if (parsedStep == null) {
                add("Укажите шаг веса оборудования (от 0.25 до 20 кг).")
            } else if (stepValidation is WeightStepValidation.Invalid) {
                add(stepValidation.errorMessage)
            }
            builtInput?.let { input ->
                ProgressionCalculatorEngine.validateErrors(input).forEach { err ->
                    if (err !in this) add(err)
                }
            }
        }
    }

    val calculationResult: ProgressionCalculatorResult? = remember(showResultView, builtInput, validationErrors) {
        if (showResultView && validationErrors.isEmpty() && builtInput != null) {
            ProgressionCalculatorEngine.calculateResult(builtInput).getOrNull()
        } else {
            null
        }
    }

    val live1RmPreview = remember(mode, safeGoalPrimary, parsed1Rm) {
        val primary = safeGoalPrimary ?: return@remember null
        if (mode != CalculatorMode.POWERLIFTING || primary.workingWeightKg <= 0.0 || primary.reps < 1) {
            return@remember null
        }
        val explicit = parsed1Rm?.takeIf { it.isFinite() && it > 0.0 }
        ProgressionCalculatorEngine.evaluate1RmDetails(
            workingWeightKg = primary.workingWeightKg,
            workingReps = primary.reps,
            explicit1RmKg = explicit,
        )
    }

    val catalogEntries = remember(customExercises) {
        UnifiedExerciseCatalog.getUnifiedCatalog(customExercises)
    }

    LaunchedEffect(showResultView) {
        if (showResultView) {
            resultListState.scrollToItem(0)
            copyNotice = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        scrimColor = colors.canvasBg.copy(alpha = 0.72f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.borderElevated)
        },
    ) {
        BackHandler(enabled = true) {
            if (isPickerOpen) {
                isPickerOpen = false
            } else {
                onDismissRequest()
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .navigationBarsPadding()
                .imePadding(),
        ) {
            FormSheetHeader(
                title = when {
                    isPickerOpen -> "Выбор упражнения"
                    else -> "Калькулятор прогресса"
                },
                subtitle = when {
                    isPickerOpen -> "Каталог FORM Core (${catalogEntries.size})"
                    showResultView -> "${mode.labelRu} · ${calculationResult?.resolvedPeriodization?.labelRu ?: ""}"
                    else -> "Расчёт периодизации без влияния на историю"
                },
                leadingIcon = if (isPickerOpen) null else Icons.AutoMirrored.Rounded.ShowChart,
                leadingAction = if (isPickerOpen) {
                    {
                        IconButton(onClick = { isPickerOpen = false }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Назад к параметрам",
                                tint = colors.textPrimary,
                            )
                        }
                    }
                } else {
                    null
                },
                onDismiss = onDismissRequest,
            )

            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

            when {
                isPickerOpen -> {
                    CatalogPickerBody(
                        catalog = catalogEntries,
                        searchQuery = pickerSearchQuery,
                        categoryRaw = pickerCategoryRaw,
                        targetRole = CalculatorExerciseRole.entries.firstOrNull { it.name == pickerTargetRoleRaw }
                            ?: CalculatorExerciseRole.PRIMARY,
                        onSearchChange = { pickerSearchQuery = it },
                        onCategoryChange = { pickerCategoryRaw = it },
                        onSelectEntry = { entry ->
                            val targetRole = CalculatorExerciseRole.entries
                                .firstOrNull { it.name == pickerTargetRoleRaw }
                                ?: CalculatorExerciseRole.PRIMARY
                            val isComp = !entry.type.lowercase().contains("изол")
                            val defaultRepMin = if (mode == CalculatorMode.BODYBUILDING) {
                                if (isComp) ProgressionCalculatorConfig.Bodybuilding.COMPOUND_REP_MIN else ProgressionCalculatorConfig.Bodybuilding.ISOLATION_REP_MIN
                            } else {
                                ProgressionCalculatorConfig.Bodybuilding.DEFAULT_REP_MIN
                            }
                            val defaultRepMax = if (mode == CalculatorMode.BODYBUILDING) {
                                if (isComp) ProgressionCalculatorConfig.Bodybuilding.COMPOUND_REP_MAX else ProgressionCalculatorConfig.Bodybuilding.ISOLATION_REP_MAX
                            } else {
                                ProgressionCalculatorConfig.Bodybuilding.DEFAULT_REP_MAX
                            }
                            val seedWeight = when {
                                entry.isBodyweight && entry.requiredEquipment == EquipmentCategory.BODYWEIGHT -> 0.0
                                entry.defaultWeight > 0.0 -> entry.defaultWeight
                                else -> 0.0
                            }
                            val newItem = CalculatorExerciseInput(
                                id = entry.id,
                                name = entry.name,
                                primaryMuscle = entry.primaryMuscle,
                                secondaryMuscles = entry.secondaryMuscles,
                                role = targetRole,
                                workingWeightKg = seedWeight,
                                sets = entry.defaultSets.coerceIn(2, 6),
                                reps = entry.defaultReps.coerceIn(
                                    if (mode == CalculatorMode.POWERLIFTING && targetRole == CalculatorExerciseRole.PRIMARY) 3 else defaultRepMin,
                                    if (mode == CalculatorMode.POWERLIFTING && targetRole == CalculatorExerciseRole.PRIMARY) 8 else defaultRepMax,
                                ),
                                repRangeMin = defaultRepMin,
                                repRangeMax = defaultRepMax,
                                isCompound = isComp,
                            )
                            val updated = if (pickerEditIndex in exercises.indices) {
                                exercises.toMutableList().also { list ->
                                    val old = list[pickerEditIndex]
                                    list[pickerEditIndex] = newItem.copy(role = old.role)
                                }
                            } else {
                                exercises + newItem
                            }
                            updateExercises(updated)
                            if (pickerEditIndex == 0 && mode == CalculatorMode.POWERLIFTING) {
                                current1RmStr = ""
                            }
                            isPickerOpen = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                !showResultView -> {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("calc_input_list")
                            .miuixOverscroll(),
                        contentPadding = PaddingValues(
                            horizontal = FormTokens.sheetContentPaddingHorizontal,
                            vertical = FormTokens.sheetBodyPaddingVertical,
                        ),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // 1. Mode Selection
                        item(key = "mode_selector", contentType = "calc_section") {
                            FormSection(title = "Режим расчёта") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CalculatorMode.entries.forEach { m ->
                                        FormTile(
                                            label = m.labelRu,
                                            sublabel = if (m == CalculatorMode.POWERLIFTING) "% 1ПМ, RPE, пик" else "Двойная прогрессия, объём",
                                            selected = mode == m,
                                            onClick = {
                                                modeRaw = m.name
                                                copyNotice = false
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Program Exercises Header
                        item(key = "exercises_header", contentType = "calc_section") {
                            FormSection(
                                title = "Упражнения программы (${exercises.size})",
                                trailing = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (safeGoalPrimary != null &&
                                            safeGoalPrimary.workingWeightKg > 0.0 &&
                                            exercises.none { it.role == CalculatorExerciseRole.ACCESSORY }
                                        ) {
                                            Surface(
                                                onClick = {
                                                    val stepVal = (stepValidation?.normalizedStepKg)
                                                        ?: ProgressionCalculatorConfig.Bounds.DEFAULT_WEIGHT_STEP_KG
                                                    val suggested = ProgressionCalculatorEngine.suggestAccessoryExercises(
                                                        primaryName = safeGoalPrimary.name,
                                                        primaryMuscle = safeGoalPrimary.primaryMuscle,
                                                        workingWeightKg = safeGoalPrimary.workingWeightKg,
                                                        stepKg = stepVal,
                                                        customExercises = customExercises,
                                                    )
                                                    if (suggested.isNotEmpty()) {
                                                        updateExercises(exercises + suggested.take(2))
                                                    }
                                                },
                                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                                color = colors.surfaceElevated,
                                                border = BorderStroke(1.dp, colors.borderElevated),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.AutoAwesome,
                                                        contentDescription = null,
                                                        tint = colors.mintPrimary,
                                                        modifier = Modifier.size(13.dp),
                                                    )
                                                    Text(
                                                        text = "Подобрать",
                                                        color = colors.mintPrimary,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                pickerEditIndex = -1
                                                pickerTargetRoleRaw = if (exercises.isEmpty()) {
                                                    CalculatorExerciseRole.PRIMARY.name
                                                } else {
                                                    CalculatorExerciseRole.ACCESSORY.name
                                                }
                                                pickerSearchQuery = ""
                                                pickerCategoryRaw = "ALL"
                                                isPickerOpen = true
                                            },
                                            modifier = Modifier.testTag("calc_add_exercise_btn"),
                                            shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                            color = colors.inspectorCompletedBg,
                                            border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = null,
                                                    tint = colors.mintPrimary,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                                Text(
                                                    text = "Добавить",
                                                    color = colors.mintPrimary,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                },
                            ) {}
                        }

                        // 3. Individual Exercises Cards or Empty State
                        if (exercises.isEmpty()) {
                            item(key = "exercises_empty", contentType = "exercise_empty") {
                                FormInlineEmptyState(
                                    title = "Упражнения не выбраны",
                                    subtitle = if (seed.hasWorkoutHistory) {
                                        "Выберите упражнение из каталога и укажите рабочий вес."
                                    } else {
                                        "В истории пока нет завершённых силовых тренировок с весом. Выберите упражнение из каталога и заполните рабочий вес и цель."
                                    },
                                    actionLabel = "Выбрать из каталога",
                                    onAction = {
                                        pickerEditIndex = -1
                                        pickerTargetRoleRaw = CalculatorExerciseRole.PRIMARY.name
                                        pickerSearchQuery = ""
                                        pickerCategoryRaw = "ALL"
                                        isPickerOpen = true
                                    },
                                    modifier = Modifier.testTag("calc_exercises_empty_state"),
                                )
                            }
                        } else {
                            itemsIndexed(
                                items = exercises,
                                key = { idx, ex -> "${idx}_${ex.id}_${ex.role.name}" },
                                contentType = { _, _ -> "exercise_card" },
                            ) { index, ex ->
                                ExerciseInputCard(
                                    index = index,
                                    exercise = ex,
                                    mode = mode,
                                    canRemove = exercises.isNotEmpty(),
                                    onPickFromCatalog = {
                                        pickerEditIndex = index
                                        pickerTargetRoleRaw = ex.role.name
                                        pickerSearchQuery = ""
                                        pickerCategoryRaw = "ALL"
                                        isPickerOpen = true
                                    },
                                    onToggleRole = { newRole ->
                                        updateExercises(
                                            exercises.toMutableList().also { list ->
                                                list[index] = ex.copy(role = newRole)
                                            },
                                        )
                                    },
                                    onUpdate = { updatedEx ->
                                        updateExercises(
                                            exercises.toMutableList().also { list ->
                                                list[index] = updatedEx
                                            },
                                        )
                                    },
                                    onRemove = {
                                        updateExercises(exercises.filterIndexed { i, _ -> i != index })
                                        if (goalExerciseIndex >= exercises.size - 1) {
                                            goalExerciseIndex = 0
                                        }
                                    },
                                )
                            }
                        }

                        // 4. Target Exercise & Goal
                        item(key = "goal_section", contentType = "calc_section") {
                            FormSection(title = "Целевой результат и 1ПМ") {
                                FormSurfaceCard(contentPadding = 12.dp) {
                                    if (primaryExercises.size > 1) {
                                        Text(
                                            text = "Целевое упражнение для оценки прогресса",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            primaryExercises.forEachIndexed { pIdx, pEx ->
                                                FormChoiceChip(
                                                    label = pEx.name,
                                                    selected = safeGoalPrimary === pEx,
                                                    onClick = { goalExerciseIndex = pIdx },
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (mode == CalculatorMode.POWERLIFTING) {
                                            FormSheetTextField(
                                                value = current1RmStr,
                                                onValueChange = { raw ->
                                                    current1RmStr = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                                                    copyNotice = false
                                                },
                                                label = "Текущий 1ПМ (кг, опц.)",
                                                placeholder = live1RmPreview?.let { "~${ProgressionCalculatorEngine.formatKg(it.effective1RmKg)} (оценка)" } ?: "Авто",
                                                keyboardType = KeyboardType.Decimal,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        FormSheetTextField(
                                            value = targetGoalStr,
                                            onValueChange = { raw ->
                                                targetGoalStr = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                                                copyNotice = false
                                            },
                                            label = if (mode == CalculatorMode.POWERLIFTING) "Целевой 1ПМ (кг)" else "Целевой рабочий вес (кг)",
                                            placeholder = "Укажите цель",
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("calc_target_goal_input"),
                                        )
                                    }

                                    if (mode == CalculatorMode.POWERLIFTING && live1RmPreview != null) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (live1RmPreview.isEstimated) {
                                                "Если 1ПМ не указан: оценка ~${ProgressionCalculatorEngine.formatKg(live1RmPreview.effective1RmKg)} кг (${live1RmPreview.formulaName})."
                                            } else {
                                                val impliedStr = live1RmPreview.impliedWorkingIntensityPercent?.let { " · рабочий вес ~${it.roundToInt()}% от 1ПМ" } ?: ""
                                                "Указанный 1ПМ: ${ProgressionCalculatorEngine.formatKg(live1RmPreview.effective1RmKg)} кг$impliedStr"
                                            },
                                            color = if (live1RmPreview.isEstimated) colors.mintPrimary else colors.textSecondary,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                        )
                                    } else if (mode == CalculatorMode.POWERLIFTING) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = "Укажите упражнение и рабочий вес > 0 кг для оценки текущего 1ПМ.",
                                            color = colors.textMuted,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                        )
                                    }
                                }
                            }
                        }

                        // 5. Cycle Duration & Experience & Frequency
                        item(key = "cycle_params", contentType = "calc_section") {
                            FormSection(title = "Параметры цикла") {
                                FormSurfaceCard(contentPadding = 12.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Bottom,
                                    ) {
                                        FormSheetTextField(
                                            value = durationWeeksStr,
                                            onValueChange = { raw ->
                                                durationWeeksStr = raw.filter { it.isDigit() }.take(2)
                                                copyNotice = false
                                            },
                                            label = "Срок (4–24 нед.)",
                                            placeholder = "12",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("calc_duration_weeks_input"),
                                        )
                                        Row(
                                            modifier = Modifier.weight(1.3f),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            listOf(8, 12, 16).forEach { presetW ->
                                                FormChoiceChip(
                                                    label = "$presetW н",
                                                    selected = durationWeeksStr.toIntOrNull() == presetW,
                                                    onClick = {
                                                        durationWeeksStr = presetW.toString()
                                                        copyNotice = false
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = "Стаж тренировок",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ExperienceLevel.entries.forEach { lvl ->
                                            FormChoiceChip(
                                                label = lvl.labelRu,
                                                selected = experienceLevel == lvl,
                                                onClick = {
                                                    experienceRaw = lvl.name
                                                    copyNotice = false
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Text(
                                        text = "Тренировок в неделю",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        (2..6).forEach { freq ->
                                            FormChoiceChip(
                                                label = "$freq",
                                                selected = workoutsPerWeek == freq,
                                                onClick = {
                                                    workoutsPerWeek = freq
                                                    copyNotice = false
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                    }

                                    if (mode == CalculatorMode.BODYBUILDING) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Частота на целевую группу мышц (раз/нед.)",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            (1..3).forEach { gFreq ->
                                                FormChoiceChip(
                                                    label = "$gFreq×/нед.",
                                                    selected = muscleGroupFrequency == gFreq,
                                                    onClick = {
                                                        muscleGroupFrequency = gFreq
                                                        copyNotice = false
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Equipment Step & Periodization Options
                        item(key = "equipment_periodization", contentType = "calc_section") {
                            FormSection(title = "Шаг весов и периодизация") {
                                FormSurfaceCard(contentPadding = 12.dp) {
                                    Text(
                                        text = "Минимальный шаг веса оборудования (кг)",
                                        color = colors.textSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        listOf("1.25", "2.5", "5").forEach { stepPreset ->
                                            val pVal = stepPreset.toDouble()
                                            val currVal = weightStepStr.replace(',', '.').toDoubleOrNull()
                                            FormChoiceChip(
                                                label = "$stepPreset кг",
                                                selected = currVal != null && kotlin.math.abs(currVal - pVal) < 0.01,
                                                onClick = {
                                                    weightStepStr = stepPreset
                                                    copyNotice = false
                                                },
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        FormSheetTextField(
                                            value = weightStepStr,
                                            onValueChange = { raw ->
                                                weightStepStr = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                                                copyNotice = false
                                            },
                                            placeholder = "Шаг",
                                            keyboardType = KeyboardType.Decimal,
                                            modifier = Modifier
                                                .weight(0.85f)
                                                .testTag("calc_weight_step_input"),
                                        )
                                    }

                                    when (val sv = stepValidation) {
                                        is WeightStepValidation.Normalized -> {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = sv.reason,
                                                color = colors.warning,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                            )
                                        }
                                        is WeightStepValidation.Invalid -> {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = sv.errorMessage,
                                                color = colors.danger,
                                                fontSize = 11.sp,
                                                lineHeight = 15.sp,
                                            )
                                        }
                                        else -> Unit
                                    }

                                    if (mode == CalculatorMode.POWERLIFTING) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Тип периодизации",
                                            color = colors.textSecondary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            listOf(
                                                PeriodizationType.AUTO to "Авто",
                                                PeriodizationType.LINEAR to "Линейная",
                                                PeriodizationType.UNDULATING to "Волновая",
                                            ).forEach { (pType, pLabel) ->
                                                FormChoiceChip(
                                                    label = pLabel,
                                                    selected = periodizationType == pType,
                                                    onClick = {
                                                        periodizationRaw = pType.name
                                                        copyNotice = false
                                                    },
                                                    modifier = Modifier.weight(1f),
                                                )
                                            }
                                        }
                                    }
                                }

                                if (exercises.none { it.role == CalculatorExerciseRole.ACCESSORY }) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FormSwitchRow(
                                        title = "Автоподбор подсобки из каталога",
                                        subtitle = "Добавит 2–3 подходящих подсобных движения с лимитом объёма",
                                        checked = includeAutoAccessories,
                                        onCheckedChange = {
                                            includeAutoAccessories = it
                                            copyNotice = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = FormTokens.sheetContentPaddingHorizontal,
                                vertical = FormTokens.sheetFooterPaddingVertical,
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (validationErrors.isNotEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                                color = colors.inspectorSkippedBg,
                                border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("calc_validation_hint"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = colors.inspectorSkippedText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = validationErrors.first(),
                                        color = colors.textPrimary,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        FormPrimaryMintButton(
                            onClick = {
                                if (validationErrors.isEmpty() && builtInput != null) {
                                    showResultView = true
                                    scope.launch { resultListState.scrollToItem(0) }
                                }
                            },
                            enabled = validationErrors.isEmpty() && builtInput != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("calc_calculate_btn"),
                        ) {
                            Text(
                                text = "Рассчитать план",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }

                else -> {
                    val result = calculationResult
                    if (result != null) {
                        LazyColumn(
                            state = resultListState,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("calc_result_list")
                                .miuixOverscroll(),
                            contentPadding = PaddingValues(
                                horizontal = FormTokens.sheetContentPaddingHorizontal,
                                vertical = FormTokens.sheetBodyPaddingVertical,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            // 1. Baseline & 1RM Summary
                            item(key = "res_baseline", contentType = "res_card") {
                                FormSurfaceCard(contentPadding = 12.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = result.goalExerciseName,
                                                color = colors.textPrimary,
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            val oneRm = result.oneRmEvaluation
                                            if (oneRm != null) {
                                                Text(
                                                    text = oneRm.note,
                                                    color = colors.textSecondary,
                                                    fontSize = 11.sp,
                                                    lineHeight = 15.sp,
                                                )
                                            } else {
                                                Text(
                                                    text = "Базовый рабочий вес: ${ProgressionCalculatorEngine.formatKg(result.feasibility.currentBaselineKg)} кг → Цель: ${ProgressionCalculatorEngine.formatKg(result.feasibility.requestedGoalKg)} кг",
                                                    color = colors.textSecondary,
                                                    fontSize = 11.sp,
                                                )
                                            }
                                        }
                                        if (result.oneRmEvaluation?.isEstimated == true) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = colors.inspectorCompletedBg,
                                                border = BorderStroke(1.dp, colors.inspectorCompletedBorder),
                                            ) {
                                                Text(
                                                    text = "оценка",
                                                    color = colors.mintPrimary,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Goal Feasibility Card
                            item(key = "res_feasibility", contentType = "res_card") {
                                val fStatus = result.feasibility.status
                                val badgeColor = when (fStatus) {
                                    FeasibilityStatus.REALISTIC -> colors.mintPrimary
                                    FeasibilityStatus.AMBITIOUS -> colors.warning
                                    FeasibilityStatus.UNLIKELY -> colors.danger
                                }
                                Surface(
                                    shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                                    color = badgeColor.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = when (fStatus) {
                                                    FeasibilityStatus.REALISTIC -> Icons.Rounded.CheckCircle
                                                    FeasibilityStatus.AMBITIOUS -> Icons.Rounded.Info
                                                    FeasibilityStatus.UNLIKELY -> Icons.Rounded.WarningAmber
                                                },
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Text(
                                                text = "Оценка цели: ${fStatus.labelRu}",
                                                color = badgeColor,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        Text(
                                            text = result.feasibility.reasoning,
                                            color = colors.textPrimary,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                        )
                                        if (fStatus != FeasibilityStatus.REALISTIC) {
                                            Text(
                                                text = "Достижимый расчётный ориентир: ~${ProgressionCalculatorEngine.formatKg(result.feasibility.achievableEstimateKg)} кг",
                                                color = badgeColor,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                        Text(
                                            text = result.feasibility.disclaimer,
                                            color = colors.textMuted,
                                            fontSize = 10.sp,
                                            lineHeight = 14.sp,
                                        )
                                    }
                                }
                            }

                            // 3. Validation Warnings
                            if (result.warnings.isNotEmpty()) {
                                item(key = "res_warnings", contentType = "res_card") {
                                    Surface(
                                        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                                        color = colors.inspectorSkippedBg,
                                        border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Text(
                                                text = "Проверка данных и ограничения",
                                                color = colors.inspectorSkippedText,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            result.warnings.forEach { warn ->
                                                Text(
                                                    text = "• $warn",
                                                    color = colors.textPrimary,
                                                    fontSize = 11.sp,
                                                    lineHeight = 16.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Key Decisions
                            if (result.keyDecisions.isNotEmpty()) {
                                item(key = "res_decisions", contentType = "res_card") {
                                    FormSurfaceCard(contentPadding = 12.dp) {
                                        Text(
                                            text = "Ключевые решения плана",
                                            color = colors.textSecondary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            result.keyDecisions.forEach { dec ->
                                                Text(
                                                    text = "• $dec",
                                                    color = colors.textPrimary,
                                                    fontSize = 11.sp,
                                                    lineHeight = 16.sp,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 5. Weekly Plan Header
                            item(key = "res_weeks_hdr", contentType = "res_hdr") {
                                Text(
                                    text = "Недельный план (${result.weeklyPlan.size} нед.)",
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                            }

                            // 6. Weekly Rows
                            items(
                                items = result.weeklyPlan,
                                key = { it.weekNumber },
                                contentType = { "week_row" },
                            ) { row ->
                                WeeklyPlanRowCard(row = row)
                            }
                        }

                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                                    vertical = FormTokens.sheetFooterPaddingVertical,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FormSecondaryButton(
                                onClick = { showResultView = false },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Изменить",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            FormPrimaryMintButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val clip = ClipData.newPlainText("FORM Core Plan", result.summaryPlainText)
                                    clipboard?.setPrimaryClip(clip)
                                    copyNotice = true
                                },
                                isSuccess = copyNotice,
                                modifier = Modifier.weight(1.25f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = if (copyNotice) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = if (copyNotice) "Скопировано!" else "Копировать план",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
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

@Composable
private fun ExerciseInputCard(
    index: Int,
    exercise: CalculatorExerciseInput,
    mode: CalculatorMode,
    canRemove: Boolean,
    onPickFromCatalog: () -> Unit,
    onToggleRole: (CalculatorExerciseRole) -> Unit,
    onUpdate: (CalculatorExerciseInput) -> Unit,
    onRemove: () -> Unit,
) {
    val colors = FormTheme.colors
    var weightText by remember(index, exercise.id) {
        mutableStateOf(
            if (exercise.workingWeightKg > 0.0) formatStepClean(exercise.workingWeightKg) else "",
        )
    }
    var setsText by remember(index, exercise.id) {
        mutableStateOf(if (exercise.sets > 0) exercise.sets.toString() else "")
    }
    var repsText by remember(index, exercise.id) {
        mutableStateOf(if (exercise.reps > 0) exercise.reps.toString() else "")
    }
    var repMinText by remember(index, exercise.id) { mutableStateOf(exercise.repRangeMin.toString()) }
    var repMaxText by remember(index, exercise.id) { mutableStateOf(exercise.repRangeMax.toString()) }

    Surface(
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = colors.surfaceElevated,
        border = BorderStroke(
            1.dp,
            if (exercise.role == CalculatorExerciseRole.PRIMARY) colors.borderElevated else colors.borderSubtle,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    onClick = onPickFromCatalog,
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = colors.mintPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = exercise.name,
                            color = colors.textPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = "Выбрать из каталога",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                if (canRemove) {
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить упражнение",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CalculatorExerciseRole.entries.forEach { roleOpt ->
                    FormChoiceChip(
                        label = roleOpt.labelRu,
                        selected = exercise.role == roleOpt,
                        onClick = { onToggleRole(roleOpt) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormSheetTextField(
                    value = weightText,
                    onValueChange = { raw ->
                        val cleaned = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
                        weightText = cleaned
                        onUpdate(exercise.copy(workingWeightKg = cleaned.toDoubleOrNull() ?: 0.0))
                    },
                    label = "Вес (кг)",
                    placeholder = "Укажите вес",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier
                        .weight(1.1f)
                        .testTag("calc_exercise_weight_input_$index"),
                )
                FormSheetTextField(
                    value = setsText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(2)
                        setsText = cleaned
                        onUpdate(exercise.copy(sets = cleaned.toIntOrNull() ?: 0))
                    },
                    label = "Подходы",
                    placeholder = "Подх.",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("calc_exercise_sets_input_$index"),
                )
                FormSheetTextField(
                    value = repsText,
                    onValueChange = { raw ->
                        val cleaned = raw.filter { it.isDigit() }.take(2)
                        repsText = cleaned
                        onUpdate(exercise.copy(reps = cleaned.toIntOrNull() ?: 0))
                    },
                    label = "Повторы",
                    placeholder = "Повт.",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier
                        .weight(0.85f)
                        .testTag("calc_exercise_reps_input_$index"),
                )
            }

            if (mode == CalculatorMode.BODYBUILDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormSheetTextField(
                        value = repMinText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }.take(2)
                            repMinText = cleaned
                            cleaned.toIntOrNull()?.let { rMin ->
                                val safeMin = rMin.coerceIn(4, 20)
                                onUpdate(
                                    exercise.copy(
                                        repRangeMin = safeMin,
                                        repRangeMax = exercise.repRangeMax.coerceAtLeast(safeMin + 2),
                                    ),
                                )
                            }
                        },
                        label = "Диапазон от",
                        placeholder = "8",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                    FormSheetTextField(
                        value = repMaxText,
                        onValueChange = { raw ->
                            val cleaned = raw.filter { it.isDigit() }.take(2)
                            repMaxText = cleaned
                            cleaned.toIntOrNull()?.let { rMax ->
                                val safeMax = rMax.coerceIn(exercise.repRangeMin + 1, 30)
                                onUpdate(exercise.copy(repRangeMax = safeMax))
                            }
                        },
                        label = "Диапазон до",
                        placeholder = "12",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogPickerBody(
    catalog: List<UnifiedExerciseEntry>,
    searchQuery: String,
    categoryRaw: String,
    targetRole: CalculatorExerciseRole,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onSelectEntry: (UnifiedExerciseEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val selectedCategory = remember(categoryRaw) {
        if (categoryRaw == "ALL") null else ExerciseCategoryKey.entries.firstOrNull { it.name == categoryRaw }
    }
    val filtered = remember(catalog, searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase().replace('ё', 'е')
        catalog.filter { entry ->
            val matchesCat = selectedCategory == null || entry.categoryKey == selectedCategory
            val matchesQuery = q.isEmpty() ||
                entry.name.lowercase().replace('ё', 'е').contains(q) ||
                entry.nameEn.lowercase().contains(q) ||
                entry.categoryNameRu.lowercase().contains(q)
            matchesCat && matchesQuery
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FormTokens.sheetContentPaddingHorizontal, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormSheetTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = "Поиск упражнения (${targetRole.labelRu.lowercase()})...",
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "cat_all") {
                    FormChoiceChip(
                        label = "Все",
                        selected = selectedCategory == null,
                        onClick = { onCategoryChange("ALL") },
                    )
                }
                items(
                    items = ExerciseCategoryKey.entries,
                    key = { it.name },
                ) { cat ->
                    FormChoiceChip(
                        label = cat.nameRu,
                        selected = selectedCategory == cat,
                        onClick = { onCategoryChange(cat.name) },
                    )
                }
            }
        }

        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.padding(16.dp)) {
                FormInlineEmptyState(
                    title = "Ничего не найдено",
                    subtitle = "Попробуйте другой запрос или выберите категорию «Все».",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("calc_picker_list")
                    .miuixOverscroll(),
                contentPadding = PaddingValues(
                    horizontal = FormTokens.sheetContentPaddingHorizontal,
                    vertical = 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "catalog_entry" },
                ) { entry ->
                    Surface(
                        onClick = { onSelectEntry(entry) },
                        shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                        color = colors.surfaceElevated,
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = entry.name,
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${entry.categoryNameRu.ifBlank { "База" }} · ${entry.equipmentNameRu.ifBlank { "Зал" }} · ${entry.type}",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "${entry.defaultSets}×${entry.defaultReps}",
                                style = TabularMetricStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                color = colors.mintPrimary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyPlanRowCard(row: WeeklyPlanRow) {
    val colors = FormTheme.colors
    val cardColor = if (row.isDeload) colors.surfaceElevated.copy(alpha = 0.65f) else colors.surfaceElevated
    val borderColor = when {
        row.isCheckpoint -> colors.mintPrimary
        row.isDeload -> colors.borderSubtle
        else -> colors.borderElevated
    }

    Surface(
        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = row.phaseTitle,
                    color = when {
                        row.isCheckpoint -> colors.mintPrimary
                        row.isDeload -> colors.textSecondary
                        else -> colors.mintPrimary
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )

                if (row.isDeload || row.isCheckpoint) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (row.isCheckpoint) colors.inspectorCompletedBg else colors.surfaceCard,
                        border = BorderStroke(
                            1.dp,
                            if (row.isCheckpoint) colors.inspectorCompletedBorder else colors.borderSubtle,
                        ),
                    ) {
                        Text(
                            text = if (row.isDeload) "Разгрузка" else "Контроль",
                            color = if (row.isCheckpoint) colors.mintPrimary else colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            if (row.exercisePrescriptions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    row.exercisePrescriptions.forEach { ex ->
                        val weightStr = if (ex.targetWeightKg > 0.0) {
                            "${ProgressionCalculatorEngine.formatKg(ex.targetWeightKg)} кг"
                        } else {
                            "Свой вес"
                        }
                        val metricParts = buildList {
                            ex.intensityPercentOf1Rm?.let { add("${it.roundToInt()}% 1ПМ") }
                            ex.targetRpe?.let { add("RPE ${ProgressionCalculatorEngine.formatRpe(it)}") }
                            ex.targetRir?.let { add("RIR $it") }
                        }.joinToString(" · ")

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceCard)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = ex.exerciseName,
                                    color = if (ex.role == CalculatorExerciseRole.PRIMARY) colors.textPrimary else colors.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = if (ex.role == CalculatorExerciseRole.PRIMARY) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val noteLine = listOfNotNull(
                                    metricParts.takeIf { it.isNotBlank() },
                                    ex.volumeNote,
                                ).joinToString(" · ")
                                if (noteLine.isNotBlank()) {
                                    Text(
                                        text = noteLine,
                                        color = colors.textMuted,
                                        fontSize = 10.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Text(
                                text = "$weightStr · ${ex.sets}×${ex.reps}",
                                color = colors.textPrimary,
                                style = TabularMetricStyle.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                    }
                }
            }

            if (row.muscleGroupVolumes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    row.muscleGroupVolumes.forEach { mv ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = colors.surfaceCard,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Text(
                                text = "${mv.muscleNameRu}: ${mv.weeklySets} подх. (${mv.guidelineRangeLabel})",
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Text(
                text = row.rationale,
                color = colors.textSecondary,
                fontSize = 11.sp,
                lineHeight = 15.sp,
            )
        }
    }
}
