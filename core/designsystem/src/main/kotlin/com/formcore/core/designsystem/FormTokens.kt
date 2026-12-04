package com.formcore.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Immutable
data class FormDesignTokens(
    // Radii (~16-20dp dense HyperOS cards, capsule controls)
    val cardRadius: Dp = 18.dp,
    val compactCardRadius: Dp = 16.dp,
    val sheetRadius: Dp = 22.dp,
    val controlRadius: Dp = 12.dp,
    val chipRadius: Dp = 10.dp,

    // Compact Paddings & Spacing
    val screenHorizontalPadding: Dp = 16.dp,
    val screenTopPadding: Dp = 10.dp,
    val screenBottomPadding: Dp = 108.dp,
    val cardPadding: Dp = 14.dp,
    val compactCardPadding: Dp = 12.dp,
    val sectionGap: Dp = 10.dp,
    val itemGap: Dp = 8.dp,

    // Typography sizes (compact HyperOS titles & hierarchy)
    val screenTitleSize: TextUnit = 21.sp,
    val sectionTitleSize: TextUnit = 13.sp,
    val cardTitleSize: TextUnit = 15.sp,
    val bodySize: TextUnit = 13.sp,
    val captionSize: TextUnit = 11.sp,
)

val LocalFormTokens = staticCompositionLocalOf { FormDesignTokens() }
