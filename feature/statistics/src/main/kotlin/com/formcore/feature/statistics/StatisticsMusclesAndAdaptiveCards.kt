package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.domain.AdaptiveLoadAnalysis
import com.formcore.core.domain.AdaptiveLoadOverallStatus
import com.formcore.core.domain.MuscleCategorySummary
import com.formcore.core.domain.MuscleLoadEngine
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationDecisionStatus
import com.formcore.core.model.AdaptiveRecommendationHistoryEntry
import com.formcore.core.model.AdaptiveRecommendationSeverity
import com.formcore.core.model.MuscleLoadStats
import com.formcore.core.model.MuscleRecoveryStatus
import java.util.Locale

@Composable
internal fun MuscleDistributionCard(
    period: StatisticsPeriod,
    categories: List<MuscleCategorySummary>,
    detailedMuscles: List<MuscleLoadStats>,
    showDetailed: Boolean,
    onToggleDetailed: () -> Unit,
) {
    val colors = FormTheme.colors
    FormSurfaceCard(contentPadding = 16.dp) {
        Text(
            text = "Статистика по мышцам · ${period.labelRu}",
            color = colors.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
        )
        Text(
            text = "Доля тоннажа по крупным зонам и статус восстановления",
            color = colors.textSecondary,
            fontSize = 11.sp,
        )

        Spacer(modifier = Modifier.height(10.dp))

        val activeCategories = categories.filter { it.totalSets > 0 || it.totalVolumeKg > 0 }
        if (activeCategories.isEmpty()) {
            Text(
                text = "Нет зафиксированной мышечной нагрузки за выбранный период.",
                color = colors.textSecondary,
                fontSize = 12.sp,
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                activeCategories.forEach { cat ->
                    val statusColor = when (cat.status) {
                        MuscleRecoveryStatus.FATIGUED -> colors.inspectorSkippedText
                        MuscleRecoveryStatus.RECOVERING -> colors.warning
                        MuscleRecoveryStatus.RECOVERED -> colors.mintPrimary
                    }
                    val statusLabel = when (cat.status) {
                        MuscleRecoveryStatus.FATIGUED -> "Утомлена"
                        MuscleRecoveryStatus.RECOVERING -> "Восст."
                        MuscleRecoveryStatus.RECOVERED -> "Готова"
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = cat.nameRu,
                                color = colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "$statusLabel · ${cat.sharePercent}%",
                                color = statusColor,
                                fontSize = 11.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(colors.borderSubtle),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((cat.sharePercent / 100f).coerceIn(0.04f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(colors.mintPrimary),
                            )
                        }
                        Text(
                            text = "${cat.totalSets} подх. · ${formatVolumeHuman(cat.totalVolumeKg)} · ${cat.distinctExercisesCount} упр.",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            style = TabularMetricStyle,
                        )
                    }
                }
            }
        }

        if (detailedMuscles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onToggleDetailed() }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (showDetailed) "Скрыть детализацию" else "Детализация по мышцам (${detailedMuscles.size})",
                    color = colors.mintPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (showDetailed) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = colors.mintPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }

            if (showDetailed) {
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    detailedMuscles.forEach { stat ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stat.nameRu,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "${stat.setsCount} подх. · ${stat.recentWorkoutsCount} тр.",
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    style = TabularMetricStyle,
                                )
                            }
                            Text(
                                text = "${MuscleLoadEngine.formatLoadPercent(stat.rawPercent)} · ${formatVolumeHuman(stat.weeklyTonnageKg)}",
                                color = colors.mintPrimary,
                                fontSize = 11.sp,
                                style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdaptiveAnalyticsSection(
    analysis: AdaptiveLoadAnalysis,
    history: List<AdaptiveRecommendationHistoryEntry>,
    onAccept: (AdaptiveRecommendation) -> Unit,
    onDismiss: (AdaptiveRecommendation) -> Unit,
) {
    val colors = FormTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FormSurfaceCard(contentPadding = 16.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Адаптивная нагрузка и самочувствие",
                    color = colors.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                val statusLabel = when (analysis.status) {
                    AdaptiveLoadOverallStatus.PAIN_OR_SEVERE_FATIGUE -> "Боль / усталость"
                    AdaptiveLoadOverallStatus.FATIGUE_WARNING -> "Снижение тонуса"
                    AdaptiveLoadOverallStatus.OVERLOAD_WARNING -> "Высокая нагрузка"
                    AdaptiveLoadOverallStatus.NON_TRAINING_FATIGUE -> "Внетрениров. фон"
                    AdaptiveLoadOverallStatus.RECOVERING_POSITIVE -> "Восстановление"
                    AdaptiveLoadOverallStatus.STABLE_NORMAL -> "Стабильно"
                    AdaptiveLoadOverallStatus.INSUFFICIENT_DATA -> "Сбор данных"
                }
                val isAlert = analysis.status == AdaptiveLoadOverallStatus.PAIN_OR_SEVERE_FATIGUE ||
                    analysis.status == AdaptiveLoadOverallStatus.FATIGUE_WARNING ||
                    analysis.status == AdaptiveLoadOverallStatus.OVERLOAD_WARNING
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isAlert) colors.inspectorSkippedBg else colors.inspectorCompletedBg,
                    border = BorderStroke(
                        1.dp,
                        if (isAlert) colors.inspectorSkippedBorder else colors.inspectorCompletedBorder,
                    ),
                ) {
                    Text(
                        text = statusLabel,
                        color = if (isAlert) colors.inspectorSkippedText else colors.mintPrimary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = analysis.summaryMessage,
                color = colors.textBodyAlt,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniMetricPill(
                    label = "Ср. оценка",
                    value = analysis.averageWellbeingScore?.let {
                        "${String.format(Locale.US, "%.1f", it)} / 5"
                    } ?: "—",
                    highlight = (analysis.averageWellbeingScore ?: 0.0) >= 4.0,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Низких (1–2)",
                    value = analysis.lowRatingSessionsCount.toString(),
                    positive = analysis.lowRatingSessionsCount == 0,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricPill(
                    label = "Нагрузка 7д",
                    value = "${analysis.load7dUnits} у.е.",
                    modifier = Modifier.weight(1f),
                )
            }

            if (analysis.wellbeingSeries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Последние оценки после тренировок",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                WellbeingMiniBarChart(points = analysis.wellbeingSeries)
            }

            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = colors.borderSubtle)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "История решений по нагрузке (${history.size})",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    history.sortedByDescending { it.decidedAt }.take(4).forEach { entry ->
                        val accepted = entry.status == AdaptiveRecommendationDecisionStatus.ACCEPTED
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                            ) {
                                Text(
                                    text = entry.title,
                                    color = colors.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.appliedDetails ?: entry.decidedDate,
                                    color = colors.textSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = if (accepted) "Принято" else "Отклонено",
                                color = if (accepted) colors.mintPrimary else colors.textSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }

        analysis.activeRecommendation?.let { rec ->
            StatisticsAdaptiveBanner(
                recommendation = rec,
                onAccept = onAccept,
                onDismiss = onDismiss,
            )
        }
    }
}

@Composable
private fun StatisticsAdaptiveBanner(
    recommendation: AdaptiveRecommendation,
    onAccept: (AdaptiveRecommendation) -> Unit,
    onDismiss: (AdaptiveRecommendation) -> Unit,
) {
    val colors = FormTheme.colors
    val isCritical = recommendation.severity == AdaptiveRecommendationSeverity.CRITICAL
    val isWarning = recommendation.severity == AdaptiveRecommendationSeverity.WARNING

    val borderColor = when {
        isCritical -> Color(0xFF5C2626)
        isWarning -> Color(0xFF4A3B18)
        else -> colors.borderElevated
    }
    val accentTint = when {
        isCritical -> Color(0xFFFCA5A5)
        isWarning -> Color(0xFFFCD34D)
        else -> colors.mintPrimary
    }
    val icon = when {
        isCritical -> Icons.Rounded.Shield
        isWarning -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Info
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentTint,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "АДАПТИВНАЯ РЕКОМЕНДАЦИЯ",
                        color = accentTint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Text(
                        text = recommendation.title,
                        color = colors.textPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Text(
                text = recommendation.explanation,
                color = colors.textBodyAlt,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Text(
                text = recommendation.proposedChange,
                color = colors.mintPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FormPrimaryMintButton(
                    onClick = { onAccept(recommendation) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Принять",
                        color = colors.canvasBg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onDismiss(recommendation) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = colors.textBodyAlt,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Отклонить",
                            color = colors.textBodyAlt,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

