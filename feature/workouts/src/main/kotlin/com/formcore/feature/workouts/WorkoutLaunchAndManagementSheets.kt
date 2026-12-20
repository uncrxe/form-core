package com.formcore.feature.workouts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormFloatingCard
import com.formcore.core.designsystem.FormSheetHeader
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormListRow
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSection
import com.formcore.core.designsystem.FormSheetTextField
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.MuscleNormalizer
import com.formcore.core.domain.ProfileEngine
import com.formcore.core.domain.ProgressionEngine
import com.formcore.core.domain.StartingWeightRecommendation
import com.formcore.core.model.ProgramStatus
import com.formcore.core.model.WeightUnit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun ProgramManagementSheet(
    sheetState: ProgramManagementSheetState,
    onDismiss: () -> Unit,
    onSetStatus: (ProgramStatus) -> Unit,
    onEditProgram: () -> Unit,
    onOpenChangeGoal: () -> Unit,
    onUpdateGoal: (String) -> Unit,
    onDuplicate: () -> Unit,
    onSyncSchedule: () -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val colors = FormTheme.colors
    val program = sheetState.program
    var goalInput by remember(program.id, sheetState.showChangeGoalDialog) {
        mutableStateOf(program.goal)
    }

    if (sheetState.showConfirmDelete) {
        FormCompactDialog(
            onDismissRequest = onDismiss,
            title = "Удалить программу?",
            icon = Icons.Rounded.Delete,
            iconTint = colors.danger,
            buttons = {
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
                ) {
                    Text("Отмена")
                }
                TextButton(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.danger),
                ) {
                    Text("Удалить", fontWeight = FontWeight.Bold)
                }
            },
        ) {
            Text(
                text = "Программа «${program.name}» будет удалена из списка. Завершённые тренировочные сессии в истории сохранятся.",
                color = colors.textSecondary,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        return
    }

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = program.name,
                subtitle = if (sheetState.showChangeGoalDialog) {
                    "Изменение цели программы"
                } else {
                    "Управление статусом, расписанием и копированием"
                },
                leadingIcon = if (sheetState.showChangeGoalDialog) Icons.Rounded.Tune else Icons.Rounded.Settings,
                onDismiss = onDismiss,
            )
        },
        footer = if (sheetState.showChangeGoalDialog) {
            {
                FormPrimaryMintButton(
                    onClick = { onUpdateGoal(goalInput.trim().ifEmpty { program.goal }) },
                ) {
                    Text(
                        text = "Обновить цель",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        } else {
            null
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
            if (sheetState.showChangeGoalDialog) {
                FormSection(title = "Новая цель программы") {
                    GoalChipsSelector(selectedGoal = goalInput, onSelectGoal = { goalInput = it })
                }
                FormSheetTextField(
                    value = goalInput,
                    onValueChange = { goalInput = it },
                    label = "Текст цели",
                )
            } else {
                if (program.status != ProgramStatus.ACTIVE) {
                    ProgramManagementActionRow(
                        label = "Сделать активной",
                        icon = Icons.Rounded.PlayArrow,
                        accent = colors.mintPrimary,
                        onClick = { onSetStatus(ProgramStatus.ACTIVE) },
                    )
                }
                if (program.status != ProgramStatus.PAUSED) {
                    ProgramManagementActionRow(
                        label = "Поставить на паузу",
                        icon = Icons.Rounded.Pause,
                        accent = colors.warning,
                        onClick = { onSetStatus(ProgramStatus.PAUSED) },
                    )
                }
                if (program.status != ProgramStatus.COMPLETED) {
                    ProgramManagementActionRow(
                        label = "Отметить завершённой",
                        icon = Icons.Rounded.CheckCircle,
                        accent = colors.mintSoft,
                        onClick = { onSetStatus(ProgramStatus.COMPLETED) },
                    )
                }
                if (program.status != ProgramStatus.ARCHIVED) {
                    ProgramManagementActionRow(
                        label = "Перенести в архив",
                        icon = Icons.Rounded.Archive,
                        accent = colors.textSecondary,
                        onClick = { onSetStatus(ProgramStatus.ARCHIVED) },
                    )
                }

                ProgramManagementActionRow(
                    label = "Редактировать дни и упражнения",
                    icon = Icons.Rounded.Edit,
                    accent = colors.textPrimary,
                    onClick = onEditProgram,
                )
                ProgramManagementActionRow(
                    label = "Изменить цель программы",
                    icon = Icons.Rounded.Tune,
                    accent = colors.textPrimary,
                    onClick = onOpenChangeGoal,
                )
                ProgramManagementActionRow(
                    label = "Синхронизировать с расписанием недели",
                    icon = Icons.Rounded.CalendarMonth,
                    accent = colors.mintPrimary,
                    onClick = onSyncSchedule,
                )
                ProgramManagementActionRow(
                    label = "Дублировать программу",
                    icon = Icons.Rounded.ContentCopy,
                    accent = colors.textPrimary,
                    onClick = onDuplicate,
                )
                ProgramManagementActionRow(
                    label = "Удалить программу",
                    icon = Icons.Rounded.Delete,
                    accent = colors.danger,
                    onClick = onRequestDelete,
                )
            }
        }
    }
}

@Composable
private fun ProgramManagementActionRow(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
) {
    FormListRow(
        title = label,
        titleColor = accent,
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
        },
        onClick = onClick,
    )
}

@Composable
internal fun WorkoutLaunchPreviewSheet(
    preview: WorkoutLaunchPreviewState,
    weightUnit: WeightUnit = WeightUnit.KG,
    onAttemptLaunch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val eval = preview.safetyEvaluation
    val blockedByIndex = remember(eval.blockedExercises) {
        eval.blockedExercises.associateBy { it.index }
    }
    val canTapLaunch = eval.allowed || eval.requiresWellbeingUpdate

    FormFloatingCard(
        onDismissRequest = onDismiss,
        maxHeightFraction = FormTokens.TIER_MEDIUM_MAX_FRACTION,
        header = {
            FormSheetHeader(
                title = preview.day.dayName,
                subtitle = "${preview.program.name} · ~${preview.day.estimatedDuration} мин",
                leadingIcon = Icons.Rounded.FitnessCenter,
                onDismiss = onDismiss,
            )
        },
        footer = {
            FormPrimaryMintButton(
                enabled = canTapLaunch,
                onClick = {
                    if (canTapLaunch) onAttemptLaunch()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = if (canTapLaunch) colors.canvasBg else colors.textMuted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        eval.requiresWellbeingUpdate -> "Проверить самочувствие и начать"
                        eval.allowed -> "Начать тренировку"
                        else -> "Запуск заблокирован Safety Guard"
                    },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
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
            SafetyNoticeCard(
                vetoReasons = eval.vetoReasons,
                advisories = eval.advisories,
                conservativeMode = eval.conservativeMode,
            )

            if (preview.program.weeklyProgressionPlan.isNotEmpty()) {
                val firstWeek = preview.program.weeklyProgressionPlan.first()
                Text(
                    text = "${firstWeek.titleRu}: ${firstWeek.noteRu}",
                    color = colors.mintSoft,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }

            FormSection(title = "План упражнений и рабочие веса") {
                preview.day.exercises.forEachIndexed { idx, ex ->
                    val rec: StartingWeightRecommendation? = preview.weightRecommendations[idx]
                    val progRec = preview.progressionRecommendations[idx]
                    val isTimed = ex.isTimed || ProgressionEngine.isTimedExercise(ex.exerciseId, ex.name)
                    val isUnilateral = ProgressionEngine.isUnilateralExercise(ex.exerciseId, ex.name)
                    val setsCount = progRec?.recommendedSets ?: ex.sets
                    val repsTarget = progRec?.recommendedReps ?: ex.reps
                    val blockedItem = blockedByIndex[idx]
                    val isBlocked = blockedItem != null

                    Surface(
                        shape = RoundedCornerShape(FormTokens.cardCornerRadius),
                        color = if (isBlocked) colors.inspectorSkippedBg else colors.surfaceElevated,
                        border = BorderStroke(
                            1.dp,
                            if (isBlocked) colors.danger.copy(alpha = 0.55f) else colors.borderSubtle,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${idx + 1}. ${ex.name}",
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (isTimed) "$setsCount × $repsTarget сек" else "$setsCount × $repsTarget",
                                    color = colors.mintPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = MuscleNormalizer.displayNameRu(ex.targetMuscle.rawKey),
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                            )

                            val weightLabel = when {
                                progRec != null && isTimed -> "На время"
                                progRec != null && progRec.isBodyweightOnly -> "Свой вес"
                                progRec != null && progRec.recommendedWeightKg > 0.0 ->
                                    "${ProfileEngine.formatWeight(progRec.recommendedWeightKg, weightUnit)} ${ProfileEngine.weightUnitLabelRu(weightUnit)}"
                                rec != null -> rec.displayLabel
                                else -> null
                            }

                            if (weightLabel != null || isUnilateral || rec?.usedTrialRamp == true) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (weightLabel != null) {
                                        StatusBadgePill(
                                            label = weightLabel,
                                            accentColor = colors.mintPrimary,
                                        )
                                    }
                                    if (isUnilateral) {
                                        StatusBadgePill(
                                            label = "На сторону",
                                            accentColor = colors.mintSoft,
                                        )
                                    }
                                    if (rec?.usedTrialRamp == true) {
                                        StatusBadgePill(
                                            label = "Пробный старт",
                                            accentColor = colors.warning,
                                        )
                                    }
                                }
                            }
                            val hintText = progRec?.rationaleRu?.takeIf { it.isNotBlank() }
                                ?: rec?.reason?.takeIf { it.isNotBlank() }
                            if (!hintText.isNullOrBlank()) {
                                Text(
                                    text = "Рекомендация: $hintText",
                                    color = colors.textSecondary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                )
                            }

                            if (isBlocked && blockedItem != null && blockedItem.decision.vetoReasons.isNotEmpty()) {
                                Text(
                                    text = "Заблокировано: ${blockedItem.decision.vetoReasons.first()}",
                                    color = colors.danger,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            if (eval.requiresWellbeingUpdate && eval.stalePainAreas.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(FormTokens.controlCornerRadius),
                    color = colors.warning.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, colors.warning.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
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
                            text = "Требуется подтверждение самочувствия: прошлые отметки о боли старше 2 дней.",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun StalePainConfirmationDialog(
    preview: WorkoutLaunchPreviewState,
    onPainCleared: () -> Unit,
    onPainPersists: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    val areasText = preview.safetyEvaluation.stalePainAreas.joinToString("\n") { area ->
        val label = if (area.areaType == "general") {
            "Общая суставная боль"
        } else {
            MuscleNormalizer.displayNameRu(area.zoneKey)
        }
        "• $label: уровень ${area.level}/10 (${area.daysAgo} дн. назад)"
    }

    FormCompactDialog(
        onDismissRequest = onDismiss,
        title = "Обновить статус самочувствия?",
        icon = Icons.Rounded.WarningAmber,
        iconTint = colors.warning,
        buttons = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.textSecondary),
            ) {
                Text("Отмена")
            }
            TextButton(
                onClick = onPainPersists,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.warning),
            ) {
                Text("Боль есть", fontWeight = FontWeight.Bold)
            }
            TextButton(
                onClick = onPainCleared,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.mintPrimary),
            ) {
                Text("Боль прошла", fontWeight = FontWeight.Bold)
            }
        },
    ) {
        Text(
            text = "В недавних чек-инах были отмечены болевые зоны:",
            color = colors.textSecondary,
            fontSize = 13.sp,
        )
        Text(
            text = areasText,
            color = colors.warning,
            fontSize = 12.sp,
            lineHeight = 17.sp,
        )
        Text(
            text = "Подтвердите текущее состояние перед запуском силовой сессии.",
            color = colors.textSecondary,
            fontSize = 12.sp,
        )
    }
}

