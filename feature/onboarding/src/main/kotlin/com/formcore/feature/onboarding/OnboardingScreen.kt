package com.formcore.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.core.designsystem.AdditionalSportsSelector
import com.formcore.core.designsystem.FormBrandLogo
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.TrainingEquipmentSelector
import com.formcore.core.designsystem.TrainingExperienceSelector
import com.formcore.core.designsystem.TrainingFrequencySelector
import com.formcore.core.designsystem.TrainingGoalSelector
import com.formcore.core.designsystem.TrainingLocationSelector
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.OnboardingStepId
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation

@Composable
fun OnboardingRoute(
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    OnboardingScreen(
        state = state,
        onStart = viewModel::onStart,
        onSelectGoal = viewModel::onSelectGoal,
        onSelectExperience = viewModel::onSelectExperience,
        onAgeInputChange = viewModel::onAgeInputChange,
        onWeightInputChange = viewModel::onWeightInputChange,
        onSelectLocation = viewModel::onSelectLocation,
        onToggleEquipment = viewModel::onToggleEquipment,
        onSelectWorkoutsPerWeek = viewModel::onSelectWorkoutsPerWeek,
        onToggleAdditionalSport = viewModel::onToggleAdditionalSport,
        onNextStep = viewModel::onNextStep,
        onSkipStep = viewModel::onSkipStep,
        onPreviousStep = viewModel::onPreviousStep,
        onCompleteOnboarding = viewModel::onCompleteOnboarding,
        modifier = modifier,
    )
}

@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onStart: () -> Unit,
    onSelectGoal: (TrainingGoal) -> Unit,
    onSelectExperience: (TrainingExperience) -> Unit,
    onSelectLocation: (TrainingLocation) -> Unit,
    onToggleEquipment: (EquipmentCategory) -> Unit,
    onSelectWorkoutsPerWeek: (Int) -> Unit,
    onToggleAdditionalSport: (SportType) -> Unit,
    onNextStep: () -> Unit,
    onSkipStep: () -> Unit,
    onPreviousStep: () -> Unit,
    onCompleteOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    onAgeInputChange: (String) -> Unit = {},
    onWeightInputChange: (String) -> Unit = {},
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current

    BackHandler(enabled = state.canGoBack && !state.isSubmitting) {
        onPreviousStep()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxSize()
                .padding(horizontal = 20.dp),
        ) {
            OnboardingHeaderBar(
                state = state,
                onBack = onPreviousStep,
                onSkip = onSkipStep,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                AnimatedContent(
                    targetState = state.currentStep,
                    transitionSpec = {
                        when {
                            animationMode.isOff -> EnterTransition.None togetherWith ExitTransition.None
                            !animationMode.allowsFullMotion -> FormMotion.fadeThroughContentTransform(animationMode)
                            state.transitionForward -> {
                                (slideInHorizontally(
                                    animationSpec = tween(220, easing = FormMotion.IosEase),
                                    initialOffsetX = { it / 4 },
                                ) + fadeIn(tween(180))) togetherWith (slideOutHorizontally(
                                    animationSpec = tween(170, easing = FormMotion.ExitEase),
                                    targetOffsetX = { -it / 5 },
                                ) + fadeOut(tween(130)))
                            }
                            else -> {
                                (slideInHorizontally(
                                    animationSpec = tween(220, easing = FormMotion.IosEase),
                                    initialOffsetX = { -it / 4 },
                                ) + fadeIn(tween(180))) togetherWith (slideOutHorizontally(
                                    animationSpec = tween(170, easing = FormMotion.ExitEase),
                                    targetOffsetX = { it / 5 },
                                ) + fadeOut(tween(130)))
                            }
                        }
                    },
                    label = "onboardingStepTransition",
                ) { step ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .miuixOverscroll()
                            .verticalScroll(rememberScrollState())
                            .padding(top = 12.dp, bottom = 20.dp),
                    ) {
                        when (step) {
                            OnboardingStepId.WELCOME -> WelcomeStepContent()
                            OnboardingStepId.GOAL -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_goal_title),
                                subtitle = stringResource(R.string.onboarding_goal_subtitle),
                            ) {
                                TrainingGoalSelector(
                                    selectedGoal = state.selectedGoal,
                                    onSelectGoal = onSelectGoal,
                                )
                            }
                            OnboardingStepId.EXPERIENCE -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_experience_title),
                                subtitle = stringResource(R.string.onboarding_experience_subtitle),
                            ) {
                                TrainingExperienceSelector(
                                    selectedExperience = state.selectedExperience,
                                    onSelectExperience = onSelectExperience,
                                )
                            }
                            OnboardingStepId.AGE -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_age_title),
                                subtitle = stringResource(R.string.onboarding_age_subtitle),
                            ) {
                                AgeStepContent(
                                    ageInput = state.ageInput,
                                    ageError = state.ageError,
                                    showChildNotice = state.showChildNotice,
                                    showMinorNotice = state.showMinorNotice,
                                    onAgeInputChange = onAgeInputChange,
                                )
                            }
                            OnboardingStepId.WEIGHT -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_weight_title),
                                subtitle = stringResource(R.string.onboarding_weight_subtitle),
                            ) {
                                WeightStepContent(
                                    weightInput = state.weightInput,
                                    weightError = state.weightError,
                                    onWeightInputChange = onWeightInputChange,
                                )
                            }
                            OnboardingStepId.LOCATION -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_location_title),
                                subtitle = stringResource(R.string.onboarding_location_subtitle),
                            ) {
                                TrainingLocationSelector(
                                    selectedLocation = state.selectedLocation,
                                    onSelectLocation = onSelectLocation,
                                )
                            }
                            OnboardingStepId.EQUIPMENT -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_equipment_title),
                                subtitle = stringResource(R.string.onboarding_equipment_subtitle),
                            ) {
                                TrainingEquipmentSelector(
                                    items = state.availableEquipment,
                                    selectedIds = state.selectedEquipment,
                                    onToggleEquipment = onToggleEquipment,
                                )
                            }
                            OnboardingStepId.WORKOUTS_PER_WEEK -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_frequency_title),
                                subtitle = stringResource(R.string.onboarding_frequency_subtitle),
                            ) {
                                TrainingFrequencySelector(
                                    selectedDays = state.workoutsPerWeek,
                                    onSelectDays = onSelectWorkoutsPerWeek,
                                    showGeneratorHint = true,
                                )
                            }
                            OnboardingStepId.ADDITIONAL_SPORTS -> QuestionStepContainer(
                                title = stringResource(R.string.onboarding_sports_title),
                                subtitle = stringResource(R.string.onboarding_sports_subtitle),
                            ) {
                                AdditionalSportsSelector(
                                    options = state.additionalSportOptions,
                                    selectedSports = state.selectedAdditionalSports,
                                    onToggleSport = onToggleAdditionalSport,
                                )
                            }
                            OnboardingStepId.SUMMARY -> SummaryStepContent(
                                items = state.summaryItems,
                                showChildNotice = state.showChildNotice,
                                showMinorNotice = state.showMinorNotice,
                            )
                        }
                    }
                }
            }

            OnboardingFooterBar(
                state = state,
                onStart = onStart,
                onNext = onNextStep,
                onComplete = onCompleteOnboarding,
            )
        }
    }
}

@Composable
private fun OnboardingHeaderBar(
    state: OnboardingUiState,
    onBack: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction.coerceIn(0f, 1f),
        animationSpec = FormMotion.tweenFor(animationMode, 220),
        label = "onboardingProgress",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (state.canGoBack) {
                IconButton(
                    onClick = onBack,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.testTag("onboarding_back_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.onboarding_back),
                        tint = colors.textPrimary,
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(44.dp))
            }

            Text(
                text = "Шаг ${state.stepIndex + 1} из ${state.totalSteps}",
                style = MaterialTheme.typography.labelMedium.merge(TabularMetricStyle),
                color = colors.textSecondary,
                modifier = Modifier.testTag("onboarding_step_indicator"),
            )

            if (state.isOptionalStep) {
                TextButton(
                    onClick = onSkip,
                    enabled = !state.isSubmitting,
                    modifier = Modifier.testTag("onboarding_skip_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_skip),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.mintPrimary,
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(44.dp))
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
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
}

@Composable
private fun WelcomeStepContent() {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        FormBrandLogo(
            size = 86.dp,
            cornerRadius = 22.dp,
            contentDescription = stringResource(R.string.onboarding_brand_name),
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_brand_name),
                style = MaterialTheme.typography.labelLarge.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = colors.mintPrimary,
            )
            Text(
                text = stringResource(R.string.onboarding_welcome_title),
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.onboarding_welcome_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        FormSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                WelcomeHighlightRow(
                    icon = Icons.Rounded.FitnessCenter,
                    title = "Персональная структура",
                    subtitle = "Учёт цели, опыта и доступного инвентаря при подборе программ.",
                )
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                WelcomeHighlightRow(
                    icon = Icons.Rounded.AutoGraph,
                    title = "Умная прогрессия",
                    subtitle = "Рекомендации стартовых весов и темпа роста под ваш уровень.",
                )
                HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                WelcomeHighlightRow(
                    icon = Icons.Rounded.Schedule,
                    title = "Гибкое расписание",
                    subtitle = "Комфортная частота от 2 до 6 тренировок в неделю и смежный спорт.",
                )
            }
        }
    }
}

@Composable
private fun WelcomeHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.inspectorCompletedBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.mintPrimary,
                modifier = Modifier.size(18.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
            )
        }
    }
}

@Composable
private fun QuestionStepContainer(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        content()
    }
}

@Composable
private fun AgeStepContent(
    ageInput: String,
    ageError: String?,
    showChildNotice: Boolean,
    showMinorNotice: Boolean,
    onAgeInputChange: (String) -> Unit,
) {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FormSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormSheetTextField(
                    label = "Возраст (лет)",
                    value = ageInput,
                    onValueChange = onAgeInputChange,
                    placeholder = "Например, 25",
                    keyboardType = KeyboardType.Number,
                    modifier = Modifier.fillMaxWidth(),
                    inputModifier = Modifier.testTag("onboarding_age_input"),
                )
                if (ageError != null) {
                    Text(
                        text = ageError,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.danger,
                        modifier = Modifier.testTag("onboarding_age_error"),
                    )
                } else if (showChildNotice) {
                    Text(
                        text = OnboardingEngine.CHILD_AGE_NOTICE_RU,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.testTag("onboarding_child_notice"),
                    )
                } else {
                    Text(
                        text = "Допустимый диапазон: ${OnboardingEngine.MIN_AGE_YEARS}–${OnboardingEngine.MAX_AGE_YEARS} лет",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        if (showMinorNotice) {
            MinorDisclaimerNoticeCard()
        }
    }
}

@Composable
private fun WeightStepContent(
    weightInput: String,
    weightError: String?,
    onWeightInputChange: (String) -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FormSheetTextField(
                label = "Вес тела (кг)",
                value = weightInput,
                onValueChange = onWeightInputChange,
                placeholder = "Например, 72",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.fillMaxWidth(),
                inputModifier = Modifier.testTag("onboarding_weight_input"),
            )
            if (weightError != null) {
                Text(
                    text = weightError,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger,
                    modifier = Modifier.testTag("onboarding_weight_error"),
                )
            } else {
                Text(
                    text = "Допустимый диапазон: ${OnboardingEngine.MIN_WEIGHT_KG.toInt()}–${OnboardingEngine.MAX_WEIGHT_KG.toInt()} кг",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun MinorDisclaimerNoticeCard() {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_minor_notice"),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Text(
            text = stringResource(R.string.onboarding_minor_notice),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun ChildAgeNoticeCard() {
    val colors = FormTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("onboarding_child_notice"),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        border = BorderStroke(1.dp, colors.borderElevated),
    ) {
        Text(
            text = OnboardingEngine.CHILD_AGE_NOTICE_RU,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}

@Composable
private fun SummaryStepContent(
    items: List<OnboardingSummaryItem>,
    showChildNotice: Boolean = false,
    showMinorNotice: Boolean = false,
) {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.inspectorCompletedBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.onboarding_summary_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                )
                Text(
                    text = stringResource(R.string.onboarding_summary_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                )
            }
        }

        FormSurfaceCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_summary_row_$idx"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            modifier = Modifier
                                .weight(0.44f)
                                .padding(end = 8.dp),
                        )
                        Text(
                            text = item.value,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (item.isUnset) FontWeight.Normal else FontWeight.SemiBold,
                            ),
                            color = if (item.isUnset) colors.textMuted else colors.textPrimary,
                            textAlign = TextAlign.End,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(0.56f),
                        )
                    }
                    if (idx < items.lastIndex) {
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                    }
                }
            }
        }

        if (showChildNotice) {
            ChildAgeNoticeCard()
        } else if (showMinorNotice) {
            MinorDisclaimerNoticeCard()
        }
    }
}

@Composable
private fun OnboardingFooterBar(
    state: OnboardingUiState,
    onStart: () -> Unit,
    onNext: () -> Unit,
    onComplete: () -> Unit,
) {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!state.errorMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_error_banner"),
                shape = RoundedCornerShape(12.dp),
                color = colors.inspectorSkippedBg,
                border = BorderStroke(1.dp, colors.inspectorSkippedBorder),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = colors.danger,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inspectorSkippedText,
                    )
                }
            }
        }

        when (state.currentStep) {
            OnboardingStepId.WELCOME -> {
                FormPrimaryMintButton(
                    onClick = onStart,
                    modifier = Modifier.testTag("onboarding_start_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_start),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            OnboardingStepId.SUMMARY -> {
                FormPrimaryMintButton(
                    onClick = onComplete,
                    isLoading = state.isSubmitting,
                    modifier = Modifier.testTag("onboarding_complete_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_complete),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
            }
            else -> {
                FormPrimaryMintButton(
                    onClick = onNext,
                    enabled = state.canProceed && !state.isSubmitting,
                    modifier = Modifier.testTag("onboarding_next_btn"),
                ) {
                    Text(
                        text = stringResource(R.string.onboarding_next),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
