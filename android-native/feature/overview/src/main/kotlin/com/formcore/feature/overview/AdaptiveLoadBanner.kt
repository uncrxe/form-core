package com.formcore.feature.overview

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.model.AdaptiveRecommendation
import com.formcore.core.model.AdaptiveRecommendationSeverity

@Composable
fun AdaptiveLoadBanner(
    recommendation: AdaptiveRecommendation,
    onAccept: (AdaptiveRecommendation) -> Unit,
    onDismiss: (AdaptiveRecommendation) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val isCritical = recommendation.severity == AdaptiveRecommendationSeverity.CRITICAL
    val isWarning = recommendation.severity == AdaptiveRecommendationSeverity.WARNING

    val borderColor = when {
        isCritical -> Color(0xFF5C2626)
        isWarning -> Color(0xFF4A3B18)
        else -> colors.borderElevated
    }
    val iconBgColor = when {
        isCritical -> Color(0xFF2B1414)
        isWarning -> Color(0xFF1F1A10)
        else -> Color(0xFF13201C)
    }
    val iconBorderColor = when {
        isCritical -> Color(0xFF5C2626)
        isWarning -> Color(0xFF4A3B18)
        else -> Color(0xFF243D32)
    }
    val accentTint = when {
        isCritical -> Color(0xFFFCA5A5)
        isWarning -> Color(0xFFFCD34D)
        else -> colors.mintPrimary
    }
    val labelText = when {
        isCritical -> "FORM ADAPTIVE LOAD · ВНИМАНИЕ"
        isWarning -> "FORM ADAPTIVE LOAD · НАГРУЗКА"
        else -> "FORM ADAPTIVE LOAD · НАБЛЮДЕНИЕ"
    }
    val icon = when {
        isCritical -> Icons.Rounded.Shield
        isWarning -> Icons.Rounded.WarningAmber
        else -> Icons.Rounded.Info
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(24.dp),
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f),
            ),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconBgColor)
                        .border(1.dp, iconBorderColor, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentTint,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = labelText,
                        color = accentTint,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = recommendation.title,
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }

            // Explanation
            Text(
                text = recommendation.explanation,
                color = colors.textBodyAlt,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )

            // Evidence
            if (recommendation.evidence.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderSubtle, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Зафиксированные факты",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    recommendation.evidence.forEach { fact ->
                        Text(
                            text = "• $fact",
                            color = colors.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            style = TabularMetricStyle.copy(fontWeight = FontWeight.Normal),
                        )
                    }
                }
            }

            // Proposed change + diffs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF131D20))
                    .border(1.dp, colors.borderElevated, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Предлагаемое изменение",
                    color = colors.mintPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = recommendation.proposedChange,
                    color = colors.textPrimary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )

                if (recommendation.exerciseDiffs.isNotEmpty()) {
                    HorizontalDivider(thickness = 1.dp, color = colors.borderSubtle)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        recommendation.exerciseDiffs.forEach { diff ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = diff.exerciseName,
                                    color = colors.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${formatWeightKg(diff.currentWeightKg)} кг",
                                        color = colors.textPrimary,
                                        fontSize = 12.sp,
                                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                                    )
                                    Text(
                                        text = "→ ${formatWeightKg(diff.proposedWeightKg)} кг",
                                        color = colors.mintPrimary,
                                        fontSize = 12.sp,
                                        style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Medical notice (Scenario 9 / critical joint pain)
            recommendation.medicalNotice?.takeIf { it.isNotBlank() }?.let { notice ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF2B1414).copy(alpha = 0.65f))
                        .border(1.dp, Color(0xFF5C2626), RoundedCornerShape(16.dp))
                        .padding(12.dp),
                ) {
                    Text(
                        text = notice,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }

            // Actions
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FormPrimaryMintButton(onClick = { onAccept(recommendation) }) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.canvasBg,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Принять рекомендацию",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onDismiss(recommendation) },
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceElevated,
                    border = BorderStroke(1.dp, colors.borderElevated),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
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
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

private fun formatWeightKg(value: Double): String =
    if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
