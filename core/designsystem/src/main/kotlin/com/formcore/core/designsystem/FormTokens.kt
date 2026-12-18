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

    // Floating bottom navigation capsule & wide-screen layout caps
    val bottomNavHeight: Dp = 64.dp
    val bottomNavHorizontalMargin: Dp = 16.dp
    val bottomNavBottomMargin: Dp = 12.dp
    val bottomNavShadowElevation: Dp = 6.dp
    val bottomNavMaxWidth: Dp = 520.dp
    val navRailWidth: Dp = 84.dp
    val contentMaxWidth: Dp = 840.dp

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

object ActivePlayerTokens {
    // Screen & Top Bar
    val screenHorizontalPadding: Dp = 16.dp
    val screenVerticalPadding: Dp = 16.dp
    val cardSpacing: Dp = 16.dp
    val topBarVerticalPadding: Dp = 12.dp
    val topTimerPillHeight: Dp = 33.dp
    val topTimerPillHorizontalPadding: Dp = 12.dp
    val topTimerIconSize: Dp = 15.dp
    val topSavedDotSize: Dp = 6.dp
    val topFinishButtonMinWidth: Dp = 84.dp
    val topFinishButtonHeight: Dp = 32.dp
    val borderThickness: Dp = 1.dp

    // Exercise Card
    val cardCornerRadius: Dp = 28.dp
    val cardPadding: Dp = 16.dp
    val cardSectionSpacing: Dp = 14.dp
    val headerBadgeSize: Dp = 26.dp
    val headerBadgeCornerRadius: Dp = 8.dp
    val visualizePillHeight: Dp = 28.dp
    val visualizePillHorizontalPadding: Dp = 10.dp
    val visualizeIconSize: Dp = 14.dp
    val trashIconSize: Dp = 18.dp
    val trashButtonSize: Dp = 28.dp

    // 3-Column Exercise Summary Block
    val columnsSpacing: Dp = 12.dp
    val weightTileSize: Dp = 110.dp
    val weightTileCornerRadius: Dp = 22.dp
    val weightRingDiameter: Dp = 78.dp
    val weightRingStrokeWidth: Dp = 6.dp
    val middleColumnSpacing: Dp = 7.dp
    val muscleChipCornerRadius: Dp = 12.dp
    val muscleChipHorizontalPadding: Dp = 8.dp
    val muscleChipVerticalPadding: Dp = 4.dp
    val muscleChipIconSize: Dp = 13.dp
    val difficultyBarWidth: Dp = 3.dp
    val difficultyBarSpacing: Dp = 2.dp
    val difficultyBarLowHeight: Dp = 5.dp
    val difficultyBarMidHeight: Dp = 8.dp
    val difficultyBarHighHeight: Dp = 11.dp
    val setColumnWidth: Dp = 36.dp
    val setCircleSize: Dp = 36.dp
    val setCircleSpacing: Dp = 9.dp
    val setCircleStrokeWidth: Dp = 1.5.dp
    val setCurrentDotSize: Dp = 8.dp
    val setCheckIconSize: Dp = 18.dp

    // Stepper Controls & Add-Set Row
    val controlsRowSpacing: Dp = 6.dp
    val stepperGroupHeight: Dp = 36.dp
    val stepperGroupCornerRadius: Dp = 14.dp
    val stepperGroupHorizontalPadding: Dp = 7.dp
    val stepperButtonSize: Dp = 22.dp
    val stepperButtonCornerRadius: Dp = 7.dp
    val addSetButtonHeight: Dp = 36.dp
    val addSetButtonCornerRadius: Dp = 14.dp
    val addSetButtonHorizontalPadding: Dp = 10.dp

    // Rest Row & Bottom Catalog Action
    val restBarHeight: Dp = 40.dp
    val restBarCornerRadius: Dp = 20.dp
    val restBarHorizontalPadding: Dp = 14.dp
    val restIconSize: Dp = 16.dp
    val restChevronSize: Dp = 18.dp
    val addExerciseButtonHeight: Dp = 44.dp
    val addExerciseButtonCornerRadius: Dp = 14.dp
    val bannerCornerRadius: Dp = 14.dp
}

