package com.formcore.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun FormSurfaceCard(
    modifier: Modifier = Modifier,
    contentPadding: Dp = 18.dp,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.45f),
            ),
        shape = shape,
        color = colors.surfaceCard,
        border = BorderStroke(1.dp, colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun FormEmeraldSheetCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(colors.emeraldCardTop, colors.emeraldCardBottom)
                )
            )
            .border(1.dp, colors.emeraldAccent.copy(alpha = 0.25f), shape)
            .padding(20.dp),
    ) {
        Column(content = content)
    }
}

@Composable
fun FormElevatedActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) 0.975f else 1f,
        animationSpec = FormMotion.enterTween(FormMotion.DURATION_INSTANT_MS),
        label = "elevatedBtnScale",
    )

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.surfaceElevated,
            contentColor = colors.textPrimary,
        ),
        border = BorderStroke(1.dp, colors.borderElevated),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        content = content,
    )
}

@Composable
fun FormPrimaryMintButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && !reducedMotion) 0.98f else 1f,
        animationSpec = FormMotion.enterTween(FormMotion.DURATION_INSTANT_MS),
        label = "mintBtnScale",
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.mintPrimary,
            contentColor = colors.canvasBg,
        ),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        content = content,
    )
}

@Composable
fun AnimatedCountText(
    value: Int,
    modifier: Modifier = Modifier,
    suffix: String = "",
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    color: Color = FormTheme.colors.textPrimary,
) {
    val reducedMotion = LocalReducedMotion.current
    val displayed by animateIntAsState(
        targetValue = value,
        animationSpec = if (reducedMotion) {
            FormMotion.enterTween(0)
        } else {
            FormMotion.enterTween(FormMotion.DURATION_SHEET_MS)
        },
        label = "animatedCount",
    )
    Text(
        text = "$displayed$suffix",
        modifier = modifier,
        style = style.merge(TabularMetricStyle),
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

data class FormNavTabItem<T>(
    val route: T,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun <T> FormBottomNavigationBar(
    tabs: List<FormNavTabItem<T>>,
    currentRoute: T,
    onSelectTab: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current

    val isDenseBar = tabs.size >= 5

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = if (isDenseBar) 8.dp else 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 16.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.65f),
                    spotColor = Color.Black.copy(alpha = 0.65f),
                ),
            shape = CircleShape,
            color = colors.surfaceCard.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, colors.borderSubtle),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isDenseBar) 2.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab.route == currentRoute
                    val pillColor by animateColorAsState(
                        targetValue = if (isSelected) colors.navActivePill else Color.Transparent,
                        animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(180),
                        label = "tabPillBg",
                    )
                    val borderColor by animateColorAsState(
                        targetValue = if (isSelected) colors.mintGlowBorder else Color.Transparent,
                        animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(180),
                        label = "tabPillBorder",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) colors.mintPrimary else colors.textSecondary,
                        animationSpec = if (reducedMotion) FormMotion.enterTween(0) else FormMotion.enterTween(160),
                        label = "tabContentColor",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected && !reducedMotion) 1.06f else 1f,
                        animationSpec = FormMotion.enterTween(180),
                        label = "tabIconScale",
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 46.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                            .border(1.dp, borderColor, CircleShape)
                            .clickable(
                                role = Role.Tab,
                                onClick = { onSelectTab(tab.route) },
                            )
                            .padding(horizontal = if (isDenseBar) 2.dp else 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                            Text(
                                text = tab.label,
                                color = contentColor,
                                fontSize = if (isDenseBar) 9.sp else 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
