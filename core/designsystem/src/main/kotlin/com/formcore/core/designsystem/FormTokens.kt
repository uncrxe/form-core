package com.formcore.core.designsystem

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class FormCardSheetSize(
    val maxHeightFraction: Float,
) {
    /** Короткие формы (1–3 поля), подтверждения, одиночный выбор (<= 45% высоты экрана) */
    SMALL(FormTokens.TIER_SMALL_MAX_FRACTION),

    /** Средние формы, детали сессий и превью запуска (<= 70% высоты экрана) */
    MEDIUM(FormTokens.TIER_MEDIUM_MAX_FRACTION),

    /** Длинные списки, инвентарь, каталоги, генераторы и конструкторы (<= 90% высоты экрана) */
    LARGE(FormTokens.TIER_LARGE_MAX_FRACTION),
}

object FormTokens {
    // Card-sheet & compact dialog window geometry
    val sheetHorizontalMargin: Dp = 12.dp
    val sheetVerticalMargin: Dp = 16.dp
    val sheetMaxWidth: Dp = 560.dp
    val compactDialogMaxWidth: Dp = 420.dp

    // Corner radii
    val sheetCornerRadius: Dp = 22.dp
    val dialogCornerRadius: Dp = 22.dp
    val cardCornerRadius: Dp = 16.dp
    val controlCornerRadius: Dp = 12.dp
    val chipCornerRadius: Dp = 10.dp

    // Spacing & padding
    val cardPadding: Dp = 16.dp
    val sheetContentPaddingHorizontal: Dp = 16.dp
    val sheetBodyPaddingVertical: Dp = 12.dp
    val sheetHeaderPaddingVertical: Dp = 12.dp
    val sheetFooterPaddingVertical: Dp = 12.dp
    val sectionSpacing: Dp = 12.dp
    val itemSpacing: Dp = 8.dp

    // Interactive density
    val listRowMinHeight: Dp = 54.dp
    val tileMinHeight: Dp = 46.dp

    // Floating bottom navigation capsule
    val bottomNavHeight: Dp = 64.dp
    val bottomNavHorizontalMargin: Dp = 16.dp
    val bottomNavBottomMargin: Dp = 12.dp
    val bottomNavShadowElevation: Dp = 6.dp

    // R7 tier height caps
    const val TIER_SMALL_MAX_FRACTION: Float = 0.45f
    const val TIER_MEDIUM_MAX_FRACTION: Float = 0.70f
    const val TIER_LARGE_MAX_FRACTION: Float = 0.90f
}

internal object FormCardSheetSizing {
    fun maxCardHeightDp(
        screenHeightDp: Float,
        size: FormCardSheetSize,
    ): Float {
        val safeHeight = screenHeightDp.coerceAtLeast(280f)
        return safeHeight * size.maxHeightFraction
    }

    fun resolvedCardWidthDp(
        screenWidthDp: Float,
        horizontalMarginDp: Float = 12f,
        maxWidthDp: Float = 560f,
    ): Float {
        val available = (screenWidthDp - horizontalMarginDp * 2f).coerceAtLeast(0f)
        return minOf(available, maxWidthDp)
    }
}
