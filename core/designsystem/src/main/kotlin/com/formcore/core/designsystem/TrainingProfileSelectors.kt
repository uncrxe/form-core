package com.formcore.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsBike
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SportsGymnastics
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.domain.OnboardingEngine
import com.formcore.core.model.EquipmentCategory
import com.formcore.core.model.EquipmentItem
import com.formcore.core.model.SportDefinition
import com.formcore.core.model.SportType
import com.formcore.core.model.TrainingExperience
import com.formcore.core.model.TrainingGoal
import com.formcore.core.model.TrainingLocation

@Composable
fun TrainingGoalSelector(
    selectedGoal: TrainingGoal?,
    onSelectGoal: (TrainingGoal) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        TrainingGoal.entries.forEach { goal ->
            SelectorOptionCard(
                title = OnboardingEngine.displayGoalRu(goal),
                subtitle = if (compact) null else OnboardingEngine.goalDescriptionRu(goal),
                icon = goalIcon(goal),
                selected = selectedGoal == goal,
                onClick = { onSelectGoal(goal) },
                compact = compact,
                modifier = Modifier.testTag("goal_card_${goal.rawKey}"),
            )
        }
    }
}

@Composable
fun TrainingExperienceSelector(
    selectedExperience: TrainingExperience?,
    onSelectExperience: (TrainingExperience) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        TrainingExperience.entries.forEach { experience ->
            SelectorOptionCard(
                title = OnboardingEngine.displayExperienceRu(experience),
                subtitle = if (compact) null else OnboardingEngine.experienceDescriptionRu(experience),
                icon = experienceIcon(experience),
                selected = selectedExperience == experience,
                onClick = { onSelectExperience(experience) },
                compact = compact,
                modifier = Modifier.testTag("experience_card_${experience.rawKey}"),
            )
        }
    }
}

@Composable
fun TrainingLocationSelector(
    selectedLocation: TrainingLocation?,
    onSelectLocation: (TrainingLocation) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        TrainingLocation.entries.forEach { location ->
            SelectorOptionCard(
                title = OnboardingEngine.displayLocationRu(location),
                subtitle = if (compact) null else OnboardingEngine.locationDescriptionRu(location),
                icon = locationIcon(location),
                selected = selectedLocation == location,
                onClick = { onSelectLocation(location) },
                compact = compact,
                modifier = Modifier.testTag("location_card_${location.rawKey}"),
            )
        }
    }
}

@Composable
fun TrainingEquipmentSelector(
    items: List<EquipmentItem>,
    selectedIds: Set<EquipmentCategory>,
    onToggleEquipment: (EquipmentCategory) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        items.forEach { item ->
            val isSelected = item.id in selectedIds
            SelectorOptionCard(
                title = item.name,
                subtitle = if (compact || item.notes.isNullOrBlank()) null else item.notes,
                icon = equipmentIcon(item.id),
                selected = isSelected,
                onClick = { onToggleEquipment(item.id) },
                compact = compact,
                modifier = Modifier.testTag("equipment_card_${item.id.name}"),
            )
        }
    }
}

@Composable
fun TrainingFrequencySelector(
    selectedDays: Int?,
    onSelectDays: (Int) -> Unit,
    modifier: Modifier = Modifier,
    showGeneratorHint: Boolean = true,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OnboardingEngine.WORKOUT_FREQUENCY_OPTIONS.forEach { days ->
                val isSelected = selectedDays == days
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 64.dp)
                        .testTag("frequency_chip_$days")
                        .pressScale(targetScale = 0.96f)
                        .clip(RoundedCornerShape(14.dp))
                        .semantics { selected = isSelected }
                        .clickable(role = Role.Button) { onSelectDays(days) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceElevated,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) colors.mintPrimary else colors.borderSubtle,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = days.toString(),
                            style = MaterialTheme.typography.titleLarge.merge(TabularMetricStyle),
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) colors.mintPrimary else colors.textPrimary,
                        )
                        Text(
                            text = dayWordShortRu(days),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) colors.mintSoft else colors.textSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        if (showGeneratorHint) {
            val isRecommended = selectedDays == null || selectedDays <= OnboardingEngine.RECOMMENDED_GENERATOR_MAX_WORKOUTS_PER_WEEK
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceElevated,
                border = BorderStroke(1.dp, colors.borderSubtle),
            ) {
                Text(
                    text = if (isRecommended) {
                        "Оптимальный диапазон для автоматического генератора программ — 2–5 тренировок в неделю. Выбор можно изменить позже в профиле."
                    } else {
                        "Вы выбрали 6-дневный сплит — генератор построит шестидневную схему с балансом восстановления."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }
    }
}

@Composable
fun AdditionalSportsSelector(
    options: List<SportDefinition>,
    selectedSports: Set<SportType>,
    onToggleSport: (SportType) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp),
    ) {
        options.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { sport ->
                    val isSelected = sport.type in selectedSports
                    SelectorTileCard(
                        title = sport.nameRu,
                        icon = sportIcon(sport.type),
                        selected = isSelected,
                        onClick = { onToggleSport(sport.type) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sport_card_${sport.type.name}"),
                    )
                }
                if (pair.size == 1) {
                    Box(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SelectorOptionCard(
    title: String,
    subtitle: String?,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.inspectorCompletedBg else colors.surfaceElevated,
        animationSpec = FormMotion.tweenFor(animationMode, 160),
        label = "selectorCardBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.mintPrimary else colors.borderSubtle,
        animationSpec = FormMotion.tweenFor(animationMode, 160),
        label = "selectorCardBorder",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compact) 54.dp else 64.dp)
            .pressScale(targetScale = 0.985f)
            .clip(RoundedCornerShape(16.dp))
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = if (compact) 11.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (compact) 34.dp else 40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (selected) colors.mintPrimary.copy(alpha = 0.16f) else colors.surfaceCard)
                    .border(
                        1.dp,
                        if (selected) colors.mintPrimary.copy(alpha = 0.4f) else colors.borderElevated,
                        RoundedCornerShape(11.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) colors.mintPrimary else colors.textSecondary,
                    modifier = Modifier.size(if (compact) 18.dp else 20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            SelectionIndicatorCircle(selected = selected)
        }
    }
}

@Composable
private fun SelectorTileCard(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val containerColor by animateColorAsState(
        targetValue = if (selected) colors.inspectorCompletedBg else colors.surfaceElevated,
        animationSpec = FormMotion.tweenFor(animationMode, 160),
        label = "selectorTileBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.mintPrimary else colors.borderSubtle,
        animationSpec = FormMotion.tweenFor(animationMode, 160),
        label = "selectorTileBorder",
    )

    Surface(
        modifier = modifier
            .defaultMinSize(minHeight = 56.dp)
            .pressScale(targetScale = 0.975f)
            .clip(RoundedCornerShape(14.dp))
            .semantics { this.selected = selected }
            .clickable(role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) colors.mintPrimary else colors.textSecondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) colors.textPrimary else colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            SelectionIndicatorCircle(selected = selected, small = true)
        }
    }
}

@Composable
private fun SelectionIndicatorCircle(
    selected: Boolean,
    small: Boolean = false,
) {
    val colors = FormTheme.colors
    val size = if (small) 18.dp else 22.dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (selected) colors.mintPrimary else colors.surfaceCard)
            .border(
                width = 1.dp,
                color = if (selected) colors.mintPrimary else colors.borderElevated,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = colors.canvasBg,
                modifier = Modifier.size(if (small) 12.dp else 14.dp),
            )
        }
    }
}

private fun goalIcon(goal: TrainingGoal): ImageVector = when (goal) {
    TrainingGoal.STRENGTH -> Icons.Rounded.FitnessCenter
    TrainingGoal.ENDURANCE -> Icons.Rounded.Bolt
    TrainingGoal.ATHLETIC_PERFORMANCE -> Icons.Rounded.EmojiEvents
    TrainingGoal.GENERAL_FITNESS -> Icons.Rounded.AutoAwesome
}

private fun experienceIcon(experience: TrainingExperience): ImageVector = when (experience) {
    TrainingExperience.BEGINNER -> Icons.Rounded.SportsGymnastics
    TrainingExperience.INTERMEDIATE -> Icons.AutoMirrored.Rounded.TrendingUp
    TrainingExperience.ADVANCED -> Icons.Rounded.WorkspacePremium
}

private fun locationIcon(location: TrainingLocation): ImageVector = when (location) {
    TrainingLocation.HOME -> Icons.Rounded.Home
    TrainingLocation.GYM -> Icons.Rounded.FitnessCenter
    TrainingLocation.OUTDOOR -> Icons.Rounded.Landscape
    TrainingLocation.MIXED -> Icons.Rounded.SwapHoriz
}

private fun equipmentIcon(category: EquipmentCategory): ImageVector = when (category) {
    EquipmentCategory.GYM_MACHINES,
    EquipmentCategory.CROSSOVER,
    EquipmentCategory.BARBELL,
    EquipmentCategory.DUMBBELLS_FIXED,
    EquipmentCategory.DUMBBELLS_ADJUSTABLE,
    EquipmentCategory.KETTLEBELLS,
    -> Icons.Rounded.FitnessCenter
    EquipmentCategory.BODYWEIGHT,
    EquipmentCategory.PULLUP_BAR,
    EquipmentCategory.DIP_BARS,
    -> Icons.Rounded.SportsGymnastics
    EquipmentCategory.BENCH,
    EquipmentCategory.RESISTANCE_BANDS,
    EquipmentCategory.JUMP_ROPE,
    EquipmentCategory.OTHER,
    -> Icons.Rounded.Layers
}

private fun sportIcon(type: SportType): ImageVector = when (type) {
    SportType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
    SportType.SWIMMING -> Icons.Rounded.Pool
    SportType.CYCLING -> Icons.AutoMirrored.Rounded.DirectionsBike
    SportType.BOXING -> Icons.Rounded.SportsMartialArts
    SportType.BASKETBALL -> Icons.Rounded.SportsSoccer
    SportType.OTHER_SPORT -> Icons.Rounded.SportsGymnastics
    SportType.STRENGTH,
    SportType.REST,
    -> Icons.Rounded.FitnessCenter
}

private fun dayWordShortRu(days: Int): String = when (days) {
    1 -> "день"
    in 2..4 -> "дня"
    else -> "дней"
}
