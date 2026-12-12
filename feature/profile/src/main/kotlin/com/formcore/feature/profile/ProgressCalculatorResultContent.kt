package com.formcore.feature.profile

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSecondaryButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.FormTokens
import com.formcore.core.designsystem.miuixOverscroll
import com.formcore.core.domain.FeasibilityStatus
import com.formcore.core.domain.ProgressionCalculatorEngine
import com.formcore.core.domain.ProgressionCalculatorResult
import androidx.compose.foundation.lazy.LazyListState

@Composable
internal fun ProgressCalculatorResultContent(
    result: ProgressionCalculatorResult,
    resultListState: LazyListState,
    copyNotice: Boolean,
    onEditParams: () -> Unit,
    onCopyPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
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
                                onClick = onEditParams,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(
                                    text = "Изменить",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            FormPrimaryMintButton(
                                onClick = onCopyPlan,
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
