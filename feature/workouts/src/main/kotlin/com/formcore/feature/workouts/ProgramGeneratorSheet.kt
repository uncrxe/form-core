package com.formcore.feature.workouts

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.AnimationMode
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.TrainingEquipmentSelector
import com.formcore.core.designsystem.TrainingExperienceSelector
import com.formcore.core.designsystem.TrainingFrequencySelector
import com.formcore.core.designsystem.TrainingGoalSelector
import com.formcore.core.designsystem.TrainingLocationSelector
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.GeneratorParams
import com.formcore.core.domain.HealthRestrictionPresets
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.model.DEFAULT_EQUIPMENT_LIST
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.MuscleGroup
import com.formcore.core.model.UserFitnessParameters
import com.formcore.core.model.UserProfile
import com.formcore.core.model.AnimationMode

internal enum class GeneratorWizardStep(
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
) {
    GOAL(
        stepNumber = 1,
        title = "Какая основная цель?",
        subtitle = "Цель определяет подбор упражнений, интенсивность и стратегию периодизации.",
    ),
    EXPERIENCE(
        stepNumber = 2,
        title = "Какой у вас опыт?",
        subtitle = "Опыт влияет на объём нагрузки, частоту и стартовые рекомендации.",
    ),
    LOCATION(
        stepNumber = 3,
        title = "Где будете тренироваться?",
        subtitle = "Мы отфильтруем список оборудования и подберём подходящие варианты упражнений.",
    ),
    EQUIPMENT(
        stepNumber = 4,
        title = "Какое оборудование доступно?",
        subtitle = "Генератор и подбор весов учитывают отмеченный инвентарь.",
    ),
    DAYS_PER_WEEK(
        stepNumber = 5,
        title = "Сколько тренировок в неделю?",
        subtitle = "Выберите от 2 до 6 дней — от этого зависит структура сплита.",
    ),
    SUMMARY(
        stepNumber = 6,
        title = "Параметры программы готовы",
        subtitle = "Проверьте выбранные значения и запустите генерацию.",
    );

    fun next(): GeneratorWizardStep? = entries.getOrNull(ordinal + 1)

    fun previous(): GeneratorWizardStep? = if (ordinal > 0) entries[ordinal - 1] else null
}

private val GENERATOR_FOCUS_MUSCLES: List<MuscleGroup> = listOf(
    MuscleGroup.CHEST,
    MuscleGroup.LATS,
    MuscleGroup.SHOULDERS,
    MuscleGroup.BICEPS,
    MuscleGroup.TRICEPS,
    MuscleGroup.QUADS,
    MuscleGroup.HAMSTRINGS,
    MuscleGroup.GLUTES,
    MuscleGroup.CALVES,
    MuscleGroup.ABS,
    MuscleGroup.LOWERBACK,
    MuscleGroup.TRAPS,
)

internal fun formatGeneratorProfileContext(profile: UserProfile?): String? {
    if (profile == null) return null
    val parts = buildList {
        if (profile.age > 0) {
            val ageText = OnboardingEngine.formatAgeRu(profile.age)
            if (ageText != OnboardingEngine.UNSET_LABEL_RU) {
                add(ageText)
            }
        }
        if (profile.weightKg > 0.0) {
            val weightText = OnboardingEngine.formatWeightKgRu(profile.weightKg)
            if (weightText != OnboardingEngine.UNSET_LABEL_RU) {
                add(weightText)
            }
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgramGeneratorSheet(
    userParameters: UserFitnessParameters,
    profile: UserProfile?,
    selectedEquipmentCount: Int,
    equipmentList: List<EquipmentItem> = DEFAULT_EQUIPMENT_LIST,
    isGenerating: Boolean,
    errorMessage: String?,
    onOpenEquipment: () -> Unit,
    onGenerate: (params: GeneratorParams, syncToSchedule: Boolean) -> Unit,
    onGenerateWithEquipment: ((params: GeneratorParams, syncToSchedule: Boolean, updatedEquipment: List<EquipmentItem>) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current

    val initialGoal = remember(userParameters.goal) {
        OnboardingEngine.resolveTrainingGoal(userParameters.goal)
    }
    val initialExperience = remember(userParameters.level) {
        OnboardingEngine.resolveTrainingExperience(userParameters.level)
    }
    val initialLocation = remember(userParameters.location) {
        OnboardingEngine.resolveTrainingLocation(userParameters.location)
    }
    val initialEquipment = remember(equipmentList) {
        equipmentList
            .filter { it.selected || it.owned == true }
            .map { it.id }
            .toSet()
    }
    val initialDaysPerWeek = remember(userParameters.daysPerWeek) {
        userParameters.daysPerWeek.takeIf {
            it in OnboardingEngine.MIN_WORKOUTS_PER_WEEK..OnboardingEngine.MAX_WORKOUTS_PER_WEEK
        }
    }

    var currentStep by remember { mutableStateOf(GeneratorWizardStep.GOAL) }
    var transitionForward by remember { mutableStateOf(true) }

    var selectedGoal by remember(userParameters.goal) { mutableStateOf(initialGoal) }
    var isGoalFromProfile by remember(userParameters.goal) { mutableStateOf(initialGoal != null) }

    var selectedExperience by remember(userParameters.level) { mutableStateOf(initialExperience) }
    var isExperienceFromProfile by remember(userParameters.level) { mutableStateOf(initialExperience != null) }

    var selectedLocation by remember(userParameters.location) { mutableStateOf(initialLocation) }
    var isLocationFromProfile by remember(userParameters.location) { mutableStateOf(initialLocation != null) }

    var selectedEquipment by remember(initialEquipment) { mutableStateOf(initialEquipment) }
    var isEquipmentFromProfile by remember(initialEquipment) { mutableStateOf(initialEquipment.isNotEmpty()) }

    var daysPerWeek by remember(userParameters.daysPerWeek) { mutableStateOf(initialDaysPerWeek) }
    var isDaysFromProfile by remember(userParameters.daysPerWeek) { mutableStateOf(initialDaysPerWeek != null) }

    var duration by remember(userParameters.durationMinutes) {
        mutableIntStateOf(userParameters.durationMinutes.takeIf { it > 0 } ?: 60)
    }
    var preferredDays by remember(userParameters.availableDays) {
        mutableStateOf(userParameters.availableDays)
    }
    var preferredMuscles by remember(userParameters.preferredMuscles) {
        mutableStateOf(userParameters.preferredMuscles)
    }
    var healthRestrictions by remember(userParameters.healthRestrictions) {
        mutableStateOf(userParameters.healthRestrictions)
    }
    var customRestrictionText by remember { mutableStateOf("") }
    var excludedExercises by remember(userParameters.excludedExercises) {
        mutableStateOf(userParameters.excludedExercises)
    }
    var excludedInput by remember { mutableStateOf("") }
    var syncToSchedule by remember { mutableStateOf(true) }
    var showAdvancedOptions by remember { mutableStateOf(false) }

    val availableEquipmentForLocation = remember(selectedLocation, equipmentList) {
        val byId = equipmentList.associateBy { it.id }
        OnboardingEngine.equipmentForLocation(selectedLocation).map { def ->
            byId[def.id] ?: def
        }
    }
    val activeEquipmentForLocation = remember(selectedEquipment, availableEquipmentForLocation) {
        val visibleIds = availableEquipmentForLocation.map { it.id }.toSet()
        selectedEquipment.intersect(visibleIds)
    }

    val profileContextLine = remember(profile) { formatGeneratorProfileContext(profile) }
    val totalSteps = GeneratorWizardStep.entries.size
    val progressFraction = currentStep.stepNumber.toFloat() / totalSteps.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = FormMotion.tweenFor(animationMode, 220),
        label = "generatorProgress",
    )

    val canProceed = when (currentStep) {
        GeneratorWizardStep.GOAL -> selectedGoal != null
        GeneratorWizardStep.EXPERIENCE -> selectedExperience != null
        GeneratorWizardStep.LOCATION -> selectedLocation != null
        GeneratorWizardStep.EQUIPMENT -> activeEquipmentForLocation.isNotEmpty()
        GeneratorWizardStep.DAYS_PER_WEEK ->
            daysPerWeek != null &&
                daysPerWeek!! in OnboardingEngine.MIN_WORKOUTS_PER_WEEK..OnboardingEngine.MAX_WORKOUTS_PER_WEEK
        GeneratorWizardStep.SUMMARY ->
            selectedGoal != null &&
                selectedExperience != null &&
                selectedLocation != null &&
                activeEquipmentForLocation.isNotEmpty() &&
                daysPerWeek != null &&
                daysPerWeek!! in OnboardingEngine.MIN_WORKOUTS_PER_WEEK..OnboardingEngine.MAX_WORKOUTS_PER_WEEK
    }

    fun launchGeneration() {
        val chosenGoal = selectedGoal ?: return
        val chosenExperience = selectedExperience ?: return
        val chosenLocation = selectedLocation ?: return
        val chosenDays = daysPerWeek ?: return
        if (isGenerating || activeEquipmentForLocation.isEmpty()) return

        val params = GeneratorParams(
            goal = OnboardingEngine.displayGoalRu(chosenGoal),
            daysPerWeek = chosenDays,
            duration = duration,
            experience = OnboardingEngine.displayExperienceRu(chosenExperience),
            preferredDays = preferredDays,
            location = OnboardingEngine.displayLocationRu(chosenLocation),
            age = profile?.age?.takeIf { it > 0 },
            excludedExercises = excludedExercises,
            healthRestrictions = healthRestrictions,
            preferredMuscles = preferredMuscles,
            trainingExperienceMonths = userParameters.trainingExperienceMonths
                ?: profile?.trainingExperienceMonths,
            priorSports = userParameters.priorSports.ifEmpty {
                profile?.priorSports ?: emptyList()
            },
        )
        val updatedEquipment = equipmentList.map { item ->
            val active = item.id in activeEquipmentForLocation
            item.copy(selected = active, owned = active)
        }
        if (onGenerateWithEquipment != null) {
            onGenerateWithEquipment(params, syncToSchedule, updatedEquipment)
        } else {
            onGenerate(params, syncToSchedule)
        }
    }

    FormCardSheet(
        onDismissRequest = onDismiss,
        size = FormCardSheetSize.LARGE,
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FormSheetHeader(
                    title = "Генератор программ",
                    subtitle = "Шаг ${currentStep.stepNumber} из $totalSteps",
                    leadingIcon = Icons.Rounded.Bolt,
                    onDismiss = onDismiss,
                )
                if (profileContextLine != null) {
                    Text(
                        text = profileContextLine,
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .padding(
                                start = FormTokens.sheetContentPaddingHorizontal,
                                end = FormTokens.sheetContentPaddingHorizontal,
                                bottom = 8.dp,
                            )
                            .testTag("generator_profile_context"),
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = FormTokens.sheetContentPaddingHorizontal,
                            end = FormTokens.sheetContentPaddingHorizontal,
                            bottom = 10.dp,
                        )
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceElevated),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(colors.mintPrimary),
                    )
                }
            }
        },
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!errorMessage.isNullOrBlank()) {
                    SafetyNoticeCard(
                        vetoReasons = listOf(errorMessage),
                        advisories = emptyList(),
                    )
                }

                val prevStep = currentStep.previous()
                val nextStep = currentStep.next()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (prevStep != null) {
                        FormSecondaryButton(
                            onClick = {
                                transitionForward = false
                                currentStep = prevStep
                            },
                            enabled = !isGenerating,
                            modifier = Modifier
                                .weight(if (currentStep == GeneratorWizardStep.SUMMARY) 0.85f else 1f)
                                .testTag("generator_back_btn"),
                        ) {
                            Text(
                                text = "Назад",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (nextStep != null) {
                        FormPrimaryMintButton(
                            onClick = {
                                if (!canProceed) return@FormPrimaryMintButton
                                transitionForward = true
                                currentStep = nextStep
                            },
                            enabled = canProceed && !isGenerating,
                            modifier = Modifier
                                .weight(if (prevStep != null) 1.4f else 1f)
                                .testTag("generator_next_btn"),
                        ) {
                            Text(
                                text = "Далее",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        FormPrimaryMintButton(
                            onClick = { launchGeneration() },
                            enabled = canProceed && !isGenerating,
                            modifier = Modifier
                                .weight(1.6f)
                                .testTag("generator_submit_btn"),
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(
                                    color = colors.canvasBg,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Подбор сплита...",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = colors.canvasBg,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Сгенерировать программу",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) {
        AnimatedContent(
            targetState = currentStep,
            transitionSpec = {
                if (animationMode == AnimationMode.REDUCED) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else if (transitionForward) {
                    (slideInHorizontally(
                        animationSpec = tween(220, easing = FormMotion.IosEase),
                        initialOffsetX = { it / 4 },
                    ) + fadeIn(tween(180))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(170, easing = FormMotion.ExitEase),
                        targetOffsetX = { -it / 5 },
                    ) + fadeOut(tween(130)))
                } else {
                    (slideInHorizontally(
                        animationSpec = tween(220, easing = FormMotion.IosEase),
                        initialOffsetX = { -it / 4 },
                    ) + fadeIn(tween(180))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(170, easing = FormMotion.ExitEase),
                        targetOffsetX = { it / 5 },
                    ) + fadeOut(tween(130)))
                }
            },
            label = "generatorStepTransition",
        ) { step ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .miuixOverscroll()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        horizontal = FormTokens.sheetContentPaddingHorizontal,
                        vertical = FormTokens.sheetBodyPaddingVertical,
                    ),
                verticalArrangement = Arrangement.spacedBy(FormTokens.sectionSpacing),
            ) {
                val showFromProfile = when (step) {
                    GeneratorWizardStep.GOAL -> isGoalFromProfile
                    GeneratorWizardStep.EXPERIENCE -> isExperienceFromProfile
                    GeneratorWizardStep.LOCATION -> isLocationFromProfile
                    GeneratorWizardStep.EQUIPMENT -> isEquipmentFromProfile
                    GeneratorWizardStep.DAYS_PER_WEEK -> isDaysFromProfile
                    GeneratorWizardStep.SUMMARY -> false
                }

                GeneratorStepHeader(
                    title = step.title,
                    subtitle = step.subtitle,
                    showFromProfile = showFromProfile,
                )

                when (step) {
                    GeneratorWizardStep.GOAL -> {
                        TrainingGoalSelector(
                            selectedGoal = selectedGoal,
                            onSelectGoal = { goal ->
                                if (goal != selectedGoal) {
                                    selectedGoal = goal
                                    isGoalFromProfile = false
                                }
                            },
                            compact = true,
                        )
                    }

                    GeneratorWizardStep.EXPERIENCE -> {
                        TrainingExperienceSelector(
                            selectedExperience = selectedExperience,
                            onSelectExperience = { exp ->
                                if (exp != selectedExperience) {
                                    selectedExperience = exp
                                    isExperienceFromProfile = false
                                }
                            },
                            compact = true,
                        )
                    }

                    GeneratorWizardStep.LOCATION -> {
                        TrainingLocationSelector(
                            selectedLocation = selectedLocation,
                            onSelectLocation = { loc ->
                                if (loc != selectedLocation) {
                                    selectedLocation = loc
                                    isLocationFromProfile = false
                                }
                            },
                            compact = true,
                        )
                    }

                    GeneratorWizardStep.EQUIPMENT -> {
                        TrainingEquipmentSelector(
                            items = availableEquipmentForLocation,
                            selectedIds = activeEquipmentForLocation,
                            onToggleEquipment = { category ->
                                val next = if (category in selectedEquipment) {
                                    selectedEquipment - category
                                } else {
                                    selectedEquipment + category
                                }
                                selectedEquipment = next
                                isEquipmentFromProfile = false
                            },
                            compact = true,
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                .clickable(onClick = onOpenEquipment),
                            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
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
                                        text = "Веса инвентаря ($selectedEquipmentCount поз.)",
                                        color = colors.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Text(
                                    text = "Настроить",
                                    color = colors.mintPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    GeneratorWizardStep.DAYS_PER_WEEK -> {
                        TrainingFrequencySelector(
                            selectedDays = daysPerWeek,
                            onSelectDays = { days ->
                                if (days != daysPerWeek) {
                                    daysPerWeek = days
                                    isDaysFromProfile = false
                                }
                            },
                            showGeneratorHint = true,
                        )
                    }

                    GeneratorWizardStep.SUMMARY -> {
                        val summaryRows = listOf(
                            "Цель" to (selectedGoal?.let(OnboardingEngine::displayGoalRu)
                                ?: OnboardingEngine.UNSET_LABEL_RU),
                            "Опыт" to (selectedExperience?.let(OnboardingEngine::displayExperienceRu)
                                ?: OnboardingEngine.UNSET_LABEL_RU),
                            "Место" to (selectedLocation?.let(OnboardingEngine::displayLocationRu)
                                ?: OnboardingEngine.UNSET_LABEL_RU),
                            "Инвентарь" to OnboardingEngine.formatEquipmentSummaryRu(
                                activeEquipmentForLocation,
                            ),
                            "Частота" to OnboardingEngine.formatWorkoutsPerWeekRu(daysPerWeek),
                        )

                        FormSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                summaryRows.forEachIndexed { idx, (label, value) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("generator_summary_row_$idx"),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textSecondary,
                                            modifier = Modifier
                                                .weight(0.4f)
                                                .padding(end = 8.dp),
                                        )
                                        Text(
                                            text = value,
                                            style = MaterialTheme.typography.bodyMedium.merge(TabularMetricStyle).copy(
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            color = colors.textPrimary,
                                            textAlign = TextAlign.End,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(0.6f),
                                        )
                                    }
                                    if (idx < summaryRows.lastIndex) {
                                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                                    }
                                }
                            }
                        }

                        EmeraldSwitchRow(
                            title = "Разместить в недельном расписании",
                            subtitle = "Учтёт выбранные дни недели и не затронет другой спорт",
                            checked = syncToSchedule,
                            onCheckedChange = { syncToSchedule = it },
                        )

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                .clickable { showAdvancedOptions = !showAdvancedOptions },
                            shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                            color = colors.surfaceElevated,
                            border = BorderStroke(1.dp, colors.borderSubtle),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Дополнительные настройки",
                                    color = colors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(
                                    imageVector = if (showAdvancedOptions) {
                                        Icons.Rounded.ExpandLess
                                    } else {
                                        Icons.Rounded.ExpandMore
                                    },
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        if (showAdvancedOptions) {
                            FormSection(title = "Длительность сессии") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    listOf(40, 55, 60, 75, 90).forEach { mins ->
                                        EmeraldSelectChip(
                                            label = "$mins мин",
                                            selected = duration == mins,
                                            onClick = { duration = mins },
                                        )
                                    }
                                }
                            }

                            FormSection(title = "Предпочитаемые дни недели") {
                                WeekdayNamesSelector(
                                    selectedNames = preferredDays,
                                    onToggleDayName = { day ->
                                        preferredDays = if (preferredDays.any { it.equals(day, ignoreCase = true) }) {
                                            preferredDays.filterNot { it.equals(day, ignoreCase = true) }
                                        } else {
                                            preferredDays + day
                                        }
                                    },
                                )
                            }

                            FormSection(title = "Акцент на мышцы (необязательно)") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    GENERATOR_FOCUS_MUSCLES.forEach { muscle ->
                                        val selected = muscle in preferredMuscles
                                        EmeraldSelectChip(
                                            label = MuscleNormalizer.displayNameRu(muscle.rawKey),
                                            selected = selected,
                                            onClick = {
                                                preferredMuscles = if (selected) {
                                                    preferredMuscles - muscle
                                                } else {
                                                    preferredMuscles + muscle
                                                }
                                            },
                                        )
                                    }
                                }
                            }

                            FormSection(title = "Ограничения здоровья (Safety Guard)") {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    HealthRestrictionPresets.ALL.forEach { preset ->
                                        val active = healthRestrictions.any { it.equals(preset, ignoreCase = true) }
                                        EmeraldSelectChip(
                                            label = preset,
                                            selected = active,
                                            onClick = {
                                                healthRestrictions = if (active) {
                                                    healthRestrictions.filterNot { it.equals(preset, ignoreCase = true) }
                                                } else {
                                                    healthRestrictions + preset
                                                }
                                            },
                                            accentColor = colors.warning,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FormSheetTextField(
                                        value = customRestrictionText,
                                        onValueChange = { customRestrictionText = it },
                                        label = "Своё ограничение",
                                        placeholder = "Например: боль в запястье",
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            val trimmed = customRestrictionText.trim()
                                            if (trimmed.isNotEmpty() && trimmed !in healthRestrictions) {
                                                healthRestrictions = healthRestrictions + trimmed
                                                customRestrictionText = ""
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Добавить",
                                            tint = colors.mintPrimary,
                                        )
                                    }
                                }
                            }

                            FormSection(title = "Исключить упражнения") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FormSheetTextField(
                                        value = excludedInput,
                                        onValueChange = { excludedInput = it },
                                        label = "Название упражнения",
                                        placeholder = "Например: Становая тяга",
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            val trimmed = excludedInput.trim()
                                            if (trimmed.isNotEmpty() && trimmed !in excludedExercises) {
                                                excludedExercises = excludedExercises + trimmed
                                                excludedInput = ""
                                            }
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "Добавить",
                                            tint = colors.mintPrimary,
                                        )
                                    }
                                }
                                if (excludedExercises.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        excludedExercises.forEach { ex ->
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(FormTokens.chipCornerRadius))
                                                    .clickable { excludedExercises = excludedExercises - ex },
                                                shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                                                color = colors.inspectorSkippedBg,
                                                border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.45f)),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                ) {
                                                    Text(
                                                        text = ex,
                                                        color = colors.textPrimary,
                                                        fontSize = 11.sp,
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Rounded.Close,
                                                        contentDescription = "Удалить",
                                                        tint = colors.danger,
                                                        modifier = Modifier.size(13.dp),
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
    }
}

@Composable
private fun GeneratorStepHeader(
    title: String,
    subtitle: String,
    showFromProfile: Boolean,
) {
    val colors = FormTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (showFromProfile) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    modifier = Modifier.testTag("generator_from_profile_badge"),
                    shape = RoundedCornerShape(FormTokens.chipCornerRadius),
                    color = colors.inspectorCompletedBg,
                    border = BorderStroke(1.dp, colors.mintPrimary.copy(alpha = 0.45f)),
                ) {
                    Text(
                        text = "из профиля",
                        color = colors.mintPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
        )
    }
}
