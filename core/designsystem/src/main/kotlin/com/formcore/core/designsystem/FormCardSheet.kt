package com.formcore.core.designsystem

import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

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
 * Full-screen modal editor container with status-bar, navigation-bar, and IME insets.
 * Header and optional footer stay pinned; body fills remaining vertical space and scrolls.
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
    val colors = FormTheme.colors
    val effectiveReduced = rememberEffectiveReducedMotion()
    val density = LocalDensity.current
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.toFloat()
    val fallbackSlideDistancePx = with(density) { (screenHeightDp * 0.12f).dp.toPx() }
    val blurController = LocalFormOverlayBlurController.current
    var isDismissing by remember { mutableStateOf(false) }
    val enterProgress = remember { Animatable(if (effectiveReduced) 1f else 0f) }
    val coroutineScope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)

    val requestAnimatedDismiss: () -> Unit = {
        if (!isDismissing) {
            isDismissing = true
            coroutineScope.launch {
                if (!effectiveReduced) {
                    enterProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = FormMotion.SpringSheet,
                    )
                }
                currentOnDismiss()
                yield()
                isDismissing = false
            }
        }
    }

    LaunchedEffect(effectiveReduced) {
        if (effectiveReduced) {
            enterProgress.snapTo(1f)
        } else {
            enterProgress.animateTo(
                targetValue = 1f,
                animationSpec = FormMotion.SpringSheet,
            )
        }
    }

    if (blurController != null) {
        DisposableEffect(blurController) {
            val unregister = blurController.registerProgressProvider {
                enterProgress.value.coerceIn(0f, 1f)
            }
            onDispose { unregister() }
        }
    }

    RegisterFormOverlayEffect()

    Dialog(
        onDismissRequest = requestAnimatedDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = false,
        ),
    ) {
        ClearDialogWindowDimEffect()

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = enterProgress.value.coerceIn(0f, 1f)
                    alpha = p
                    translationY = (1f - p) * fallbackSlideDistancePx
                },
            color = colors.canvasBg,
        ) {
            CompositionLocalProvider(LocalFormSheetDismiss provides requestAnimatedDismiss) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .displayCutoutPadding()
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                        .imePadding(),
                ) {
                    FormSheetHeader(
                        title = title,
                        subtitle = subtitle,
                        leadingIcon = leadingIcon,
                        leadingAction = leadingAction,
                        trailingActions = trailingActions,
                        onDismiss = requestAnimatedDismiss,
                    )
                    HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .then(if (footer == null) Modifier.navigationBarsPadding() else Modifier),
                    ) {
                        body()
                    }

                    if (footer != null) {
                        HorizontalDivider(color = colors.borderSubtle, thickness = 1.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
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
