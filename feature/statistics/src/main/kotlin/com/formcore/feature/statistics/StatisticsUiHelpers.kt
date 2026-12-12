package com.formcore.feature.statistics

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import com.formcore.core.designsystem.preventParentHorizontalSwipe
import com.formcore.core.domain.StatisticsPeriod
import com.formcore.core.model.SportType
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun PeriodSelectorRow(
    selected: StatisticsPeriod,
    onSelect: (StatisticsPeriod) -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .preventParentHorizontalSwipe()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StatisticsPeriod.entries.forEach { period ->
            val isSelected = period == selected
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) colors.inspectorCompletedBg else colors.surfaceCard,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) colors.mintGlowBorder else colors.borderSubtle,
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelect(period) },
            ) {
                Text(
                    text = period.labelRu,
                    color = if (isSelected) colors.mintPrimary else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}


@Composable
internal fun MiniMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    positive: Boolean? = null,
) {
    val colors = FormTheme.colors
    val valColor = when {
        highlight -> colors.mintPrimary
        positive == true -> colors.mintPrimary
        positive == false -> colors.inspectorSkippedText
        else -> colors.textPrimary
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceElevated)
            .border(1.dp, colors.borderSubtle, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            color = colors.textSecondary,
            fontSize = 10.sp,
            maxLines = 1,
        )
        Text(
            text = value,
            color = valColor,
            fontSize = 12.sp,
            style = TabularMetricStyle.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


@Composable
internal fun SmallInfoTag(
    text: String,
    bg: Color,
    border: Color,
    fg: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border),
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
        )
    }
}


internal fun statisticsSportTypeIcon(sportType: SportType): ImageVector = when (sportType) {
    SportType.STRENGTH -> Icons.Rounded.FitnessCenter
    SportType.BOXING -> Icons.Rounded.SportsMma
    SportType.BASKETBALL -> Icons.Rounded.SportsBasketball
    SportType.RUNNING -> Icons.Rounded.DirectionsRun
    SportType.CYCLING -> Icons.Rounded.DirectionsBike
    SportType.SWIMMING -> Icons.Rounded.Pool
    SportType.REST -> Icons.Rounded.Bedtime
    SportType.OTHER_SPORT -> Icons.Rounded.Bolt
}

internal fun formatIntegerRu(value: Int): String =
    NumberFormat.getIntegerInstance(Locale("ru", "RU")).format(value)

internal fun formatVolumeHuman(kg: Int): String = when {
    kg >= 1000 -> String.format(Locale.US, "%.1f т", kg / 1000.0)
    else -> "$kg кг"
}

internal fun formatDurationRu(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0 мин"
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return if (hours > 0) "${hours} ч ${mins} мин" else "$mins мин"
}

internal fun formatWeightKgClean(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
