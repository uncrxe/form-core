package com.formcore.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * Floating card container for forms, pickers, details, and catalogs.
 * Delegates to [FormFloatingCard] so all windows share the same 16dp outer margins,
 * all-round rounded corners, 85% max height cap, safe-drawing insets, and spring animation.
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
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val maxCardHeight = minOf(
        FormCardSheetSizing.maxCardHeightDp(screenHeightDp, size),
        screenHeightDp * FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
    ).dp

    FormFloatingCard(
        onDismissRequest = onDismissRequest,
        placement = FormFloatingCardPlacement.BOTTOM,
        maxWidth = FormTokens.sheetMaxWidth,
        maxHeight = maxCardHeight,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = dismissOnClickOutside,
        enableSwipeToDismiss = true,
        dragHandle = { FormFloatingCardDragHandle() },
        header = header,
        showHeaderDivider = true,
        footer = footer,
        showFooterDivider = footer != null,
    ) {
        body()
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
            val animatedSheetDismiss = LocalFormSheetDismiss.current
            IconButton(onClick = { animatedSheetDismiss?.invoke() ?: onDismiss() }) {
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
 * Centered compact dialog container for confirmations and 2–4 option pickers.
 * Delegates to the shared [FormFloatingCard] centered on screen with content-wrapped height.
 */
@OptIn(ExperimentalLayoutApi::class)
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

    FormFloatingCard(
        onDismissRequest = onDismissRequest,
        placement = FormFloatingCardPlacement.CENTER,
        maxWidth = FormTokens.compactDialogMaxWidth,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        shape = RoundedCornerShape(FormTokens.dialogCornerRadius),
        containerColor = colors.surfaceCard,
        contentColor = colors.textPrimary,
        enableSwipeToDismiss = false,
        dragHandle = null,
        showHeaderDivider = false,
        showFooterDivider = false,
        header = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = FormTokens.cardPadding,
                        end = FormTokens.cardPadding,
                        top = FormTokens.cardPadding,
                        bottom = FormTokens.sectionSpacing,
                    ),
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
        },
        footer = {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                buttons()
            }
        },
        footerContentPadding = PaddingValues(
            start = FormTokens.cardPadding,
            end = FormTokens.cardPadding,
            top = FormTokens.sectionSpacing,
            bottom = FormTokens.cardPadding,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FormTokens.cardPadding)
                .miuixOverscroll()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(FormTokens.itemSpacing),
            content = content,
        )
    }
}

/**
 * Legacy full-screen sheet wrapper kept for compatibility; renders inside the shared
 * [FormFloatingCard] with 16dp outer margins, all-round rounded corners, 85% max height,
 * dimmed scrim, and tap-outside dismiss.
 */
@Composable
fun FormFullScreenSheet(
    onDismissRequest: () -> Unit,
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingAction: (@Composable () -> Unit)? = null,
    trailingActions: (@Composable RowScope.() -> Unit)? = null,
    dismissOnBackPress: Boolean = true,
    footer: (@Composable () -> Unit)? = null,
    body: @Composable () -> Unit,
) {
    FormFloatingCard(
        onDismissRequest = onDismissRequest,
        placement = FormFloatingCardPlacement.BOTTOM,
        maxWidth = FormTokens.sheetMaxWidth,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        dismissOnBackPress = dismissOnBackPress,
        dismissOnClickOutside = true,
        enableSwipeToDismiss = true,
        dragHandle = { FormFloatingCardDragHandle() },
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
        showHeaderDivider = true,
        footer = footer,
        showFooterDivider = footer != null,
    ) {
        body()
    }
}

/**
 * Compatibility wrapper kept for existing callers/tests; renders inside the shared
 * [FormFloatingCard] instead of an edge-attached Material3 ModalBottomSheet.
 */
@Suppress("UNUSED_PARAMETER")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape: Shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
    containerColor: Color = FormTheme.colors.surfaceCard,
    contentColor: Color = FormTheme.colors.textPrimary,
    dragHandle: (@Composable () -> Unit)? = {
        BottomSheetDefaults.DragHandle(color = FormTheme.colors.borderElevated)
    },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit,
) {
    FormFloatingCard(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        placement = FormFloatingCardPlacement.BOTTOM,
        maxWidth = FormTokens.sheetMaxWidth,
        maxHeightFraction = FORM_FLOATING_CARD_MAX_HEIGHT_FRACTION,
        shape = RoundedCornerShape(FormTokens.sheetCornerRadius),
        containerColor = containerColor,
        contentColor = contentColor,
        dismissOnBackPress = properties.shouldDismissOnBackPress,
        dismissOnClickOutside = properties.shouldDismissOnBackPress,
        enableSwipeToDismiss = true,
        dragHandle = dragHandle,
        header = null,
        footer = null,
        content = content,
    )
}
