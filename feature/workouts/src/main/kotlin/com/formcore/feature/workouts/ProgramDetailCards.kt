package com.formcore.feature.workouts

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.AnimatedCountText
import com.formcore.core.designsystem.FormElevatedActionButton
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalAnimationMode
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.allowsFullMotion
import com.formcore.core.designsystem.isOff
import com.formcore.core.designsystem.pressScale
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.model.ActiveDirection
import com.formcore.core.model.ProgramCompletionStats
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.ProgramWorkoutDay
import com.formcore.core.model.WorkoutProgram
import kotlin.math.roundToInt

@Composable
internal fun SelectedProgramDetailCard(
    program: WorkoutProgram,
    stats: ProgramCompletionStats,
    onEdit: () -> Unit,
    onManage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val statusColor = programStatusColor(program.status)

    FormSurfaceCard(
        contentPadding = 18.dp,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusBadgePill(
                        label = programStatusLabelRu(program.status),
                        accentColor = statusColor,
                    )
                    if (program.direction != null) {
                        StatusBadgePill(
                            label = if (program.direction == ActiveDirection.MOBILITY) "Мобильность" else "Программы",
                            accentColor = if (program.direction == ActiveDirection.MOBILITY) colors.mintPrimary else colors.mintSoft,
                        )
                    }
                }
                Text(
                    text = program.name,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                )
                Text(
                    text = program.goal,
                    color = colors.mintSoft,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (program.description.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = program.description,
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        if (program.weeklyProgressionPlan.isNotEmpty()) {
            val deloadWeeks = program.weeklyProgressionPlan
                .filter { it.isDeload }
                .joinToString(", ") { "${it.weekNumber}-й" }
            val cycleSummary = buildString {
                append("Цикл прогрессии: ${program.weeklyProgressionPlan.size} нед.")
                if (deloadWeeks.isNotEmpty()) append(" · разгрузка на $deloadWeeks нед.")
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = cycleSummary,
                color = colors.mintSoft,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderElevated, RoundedCornerShape(14.dp))
                .padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            ProgramStatMetric(
                label = "Сессии",
                value = stats.totalWorkoutsCompleted,
                modifier = Modifier.weight(1f),
            )
            ProgramStatMetric(
                label = "Тоннаж кг",
                value = stats.totalVolumeKg.roundToInt(),
                modifier = Modifier.weight(1f),
            )
            ProgramStatMetric(
                label = "Минуты",
                value = stats.totalDurationMinutes,
                modifier = Modifier.weight(1f),
            )
            ProgramStatMetric(
                label = "Рекорды",
                value = stats.personalRecordsCount,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FormElevatedActionButton(
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = colors.textPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Редактировать",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            FormElevatedActionButton(
                onClick = onManage,
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Управление",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
internal fun ProgramStatMetric(
    label: String,
    value: Int,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        AnimatedCountText(
            value = value,
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
        )
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProgramDayCard(
    day: ProgramWorkoutDay,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onStartPreview: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    FormSurfaceCard(
        contentPadding = 16.dp,
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .pressScale(targetScale = 0.985f)
            .clickable(onClick = onToggleExpand),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = day.dayName,
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${day.exercises.size} упражнений · ~${day.estimatedDuration} мин",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = null,
                tint = colors.textSecondary,
            )
        }

        if (day.targetMuscleGroups.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                day.targetMuscleGroups.forEach { muscle ->
                    StatusBadgePill(
                        label = MuscleNormalizer.displayNameRu(muscle.rawKey),
                        accentColor = colors.mintSoft,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = when {
                animationMode.isOff -> EnterTransition.None
                !animationMode.allowsFullMotion -> fadeIn(FormMotion.SpringStandard)
                else -> fadeIn(FormMotion.SpringStandard) + expandVertically(FormMotion.SpringStandardIntSize)
            },
            exit = when {
                animationMode.isOff -> ExitTransition.None
                !animationMode.allowsFullMotion -> fadeOut(FormMotion.SpringStandard)
                else -> fadeOut(FormMotion.SpringStandard) + shrinkVertically(FormMotion.SpringStandardIntSize)
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                day.exercises.forEachIndexed { idx, ex ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = "${idx + 1}. ${ex.name}",
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey),
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${ex.sets} × ${ex.reps}",
                                color = colors.mintPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            val subtitle = if (ex.isBodyweight) {
                                "${ex.restSeconds}с"
                            } else if (ex.targetWeight > 0.0) {
                                "${formatWeightKg(ex.targetWeight)} · ${ex.restSeconds}с"
                            } else {
                                "авто · ${ex.restSeconds}с"
                            }
                            Text(
                                text = subtitle,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                FormPrimaryMintButton(onClick = onStartPreview) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Начать тренировку",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}


internal fun programStatusLabelRu(status: ProgramStatus): String = when (status) {
    ProgramStatus.ACTIVE -> "Активна"
    ProgramStatus.PAUSED -> "На паузе"
    ProgramStatus.COMPLETED -> "Завершена"
    ProgramStatus.ARCHIVED -> "В архиве"
}

@Composable
internal fun programStatusColor(status: ProgramStatus): Color {
    val colors = FormTheme.colors
    return when (status) {
        ProgramStatus.ACTIVE -> colors.mintPrimary
        ProgramStatus.PAUSED -> colors.warning
        ProgramStatus.COMPLETED -> colors.mintSoft
        ProgramStatus.ARCHIVED -> colors.textSecondary
    }
}

internal fun formatWeightKg(weight: Double): String =
    if (weight % 1.0 == 0.0) "${weight.roundToInt()} кг" else "${(weight * 10.0).roundToInt() / 10.0} кг"
