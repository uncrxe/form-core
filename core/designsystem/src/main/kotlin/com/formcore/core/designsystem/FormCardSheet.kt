package com.formcore.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Centered floating card container for forms, pickers, details, and catalogs (R7a).
 * - Sizes to content (`wrapContentHeight`) up to tier cap (S <= 45%, M <= 70%, L <= 90%).
 * - Horizontal margin 12dp (`FormTokens.sheetHorizontalMargin`), centered up to 560dp width.
 * - Opaque scrim (`colors.canvasBg`) inside Dialog window; never overlapped by bottom navigation bar.
 * - Header and optional Footer remain pinned; only Body scrolls.
 */
@Composable
fun FormCardSheet(
    onDismissRequest: () -> Unit,
    title: String,
    size: FormCardSheetSize,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    FormCardSheet(
        onDismissRequest = onDismissRequest,
        size = size,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        header = {
            FormSheetHeader(
                title = title,
                subtitle = subtitle,
                leadingIcon = leadingIcon,
                leadingAction = leadingAction,
                trailingActions = trailingActions,
                onDismiss = onDismissRequest,
            )
        },
        footer = footer,
        body = body,
    )
}

@Composable
fun FormCardSheet(
    onDismissRequest: () -> Unit,
    size: FormCardSheetSize,
    header: @Composable () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val maxCardHeight = FormCardSheetSizing.maxCardHeightDp(screenHeightDp, size).dp
    val scrimInteraction = remember { MutableInteractionSource() }
    val enterProgress = remember { Animatable(if (animationMode.isOff) 1f else 0f) }

    LaunchedEffect(animationMode) {
        if (animationMode.isOff) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = if (animationMode.allowsFullMotion) FormMotion.SpringSoft else FormMotion.enterTween(160),
            )
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Opaque scrim isolating the floating form card from underlying screen content
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = enterProgress.value.coerceIn(0f, 1f) }
                    .background(colors.canvasBg)
                    .then(
                        if (dismissOnClickOutside) {
                            Modifier.clickable(
                                indication = null,
                                interactionSource = scrimInteraction,
                                onClick = onDismissRequest,
                            )
                        } else {
                            Modifier
                        },
                    ),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .padding(
                        horizontal = FormTokens.sheetHorizontalMargin,
                        vertical = FormTokens.sheetVerticalMargin,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = FormTokens.sheetMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxCardHeight)
                        .graphicsLayer {
                            val p = enterProgress.value.coerceIn(0f, 1f)
                            alpha = p
                            val scale = 0.92f + 0.08f * p
                            scaleX = scale
                            scaleY = scale
                        },
                    shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        header()
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false),
                        ) {
                            body()
                        }

                        if (footer != null) {
                            HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal = FormTokens.sheetContentPaddingHorizontal,
                                        vertical = FormTokens.sheetFooterPaddingVertical,
                                    ),
                            ) {
                                footer()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FormSheetHeader(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color = FormTheme.colors.mintPrimary,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = FormTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (leadingAction != null) 6.dp else FormTokens.sheetContentPaddingHorizontal,
                end = 6.dp,
                top = FormTokens.sheetHeaderPaddingVertical,
                bottom = FormTokens.sheetHeaderPaddingVertical,
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingAction != null) {
                leadingAction()
            } else if (leadingIcon != null) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderElevated, RoundedCornerShape(FormTokens.controlCornerRadius)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = leadingIconTint,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (trailingActions != null) {
                trailingActions()
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Закрыть",
                    tint = colors.textSecondary,
                )
            }
        }
    }
}

/**
 * Compact dialog container for confirmations and single-value pickers (<= 45% screen height).
 * Uses the same opaque scrim and strictly FormTheme tokens with zero gradients or glow borders.
 */
@Composable
fun FormCompactDialog(
    onDismissRequest: () -> Unit,
    title: String,
    icon: ImageVector? = null,
    iconTint: Color = FormTheme.colors.mintPrimary,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = FormTheme.colors
    val animationMode = LocalAnimationMode.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val maxDialogHeight = FormCardSheetSizing.maxCardHeightDp(
        screenHeightDp = screenHeightDp,
        size = FormCardSheetSize.SMALL,
    ).dp
    val scrimInteraction = remember { MutableInteractionSource() }
    val enterProgress = remember { Animatable(if (animationMode.isOff) 1f else 0f) }

    LaunchedEffect(animationMode) {
        if (animationMode.isOff) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = if (animationMode.allowsFullMotion) FormMotion.SpringSoft else FormMotion.enterTween(160),
            )
        }
    }

    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = enterProgress.value.coerceIn(0f, 1f) }
                    .background(colors.canvasBg)
                    .clickable(
                        indication = null,
                        interactionSource = scrimInteraction,
                        onClick = onDismissRequest,
                    ),
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .imePadding()
                    .padding(
                        horizontal = FormTokens.sheetHorizontalMargin,
                        vertical = FormTokens.sheetVerticalMargin,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = FormTokens.compactDialogMaxWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxDialogHeight)
                        .graphicsLayer {
                            val p = enterProgress.value.coerceIn(0f, 1f)
                            alpha = p
                            val scale = 0.92f + 0.08f * p
                            scaleX = scale
                            scaleY = scale
                        },
                    shape = RoundedCornerShape(FormTokens.dialogCornerRadius),
                    color = colors.surfaceCard,
                    border = BorderStroke(1.dp, colors.borderSubtle),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(FormTokens.cardPadding),
                        verticalArrangement = Arrangement.spacedBy(FormTokens.sectionSpacing),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (icon != null) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(FormTokens.controlCornerRadius))
                                        .background(colors.surfaceElevated)
                                        .border(1.dp, colors.borderElevated, RoundedCornerShape(FormTokens.controlCornerRadius)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = iconTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .miuixOverscroll()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
                            content = content,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            buttons()
                        }
                    }
                }
            }
        }
    }
}
