package com.formcore.feature.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.formcore.core.designsystem.FormSwitchRow
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.TabularMetricStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun SettingSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    FormSwitchRow(
        title = title,
        subtitle = subtitle,
        icon = icon,
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
internal fun HealthStatCol(
    label: String,
    count: Int,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            color = colors.textMuted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = count.toString(),
            color = colors.textPrimary,
            style = TabularMetricStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
        )
    }
}

@Composable
internal fun NumericCompactField(
    label: String?,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) {
            Text(
                text = label,
                color = colors.textSecondary,
                fontSize = 10.sp,
            )
        }
        OutlinedTextField(
            value = value,
            onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' }) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp),
        )
    }
}

@Composable
internal fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = FormTheme.colors.textPrimary,
    unfocusedTextColor = FormTheme.colors.textPrimary,
    focusedContainerColor = FormTheme.colors.surfaceElevated,
    unfocusedContainerColor = FormTheme.colors.surfaceElevated,
    focusedBorderColor = FormTheme.colors.mintPrimary,
    unfocusedBorderColor = FormTheme.colors.borderElevated,
    cursorColor = FormTheme.colors.mintPrimary,
)


internal fun formatPointNumber(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
