package com.formcore.feature.overview

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.formcore.core.designsystem.formSportTypeColor
import com.formcore.core.designsystem.formSportTypeIcon
import com.formcore.core.designsystem.formSportTypeShortLabelRu
import com.formcore.core.model.SportType

internal fun sportTypeIcon(sportType: SportType): ImageVector = formSportTypeIcon(sportType)

internal fun sportTypeColor(sportType: SportType): Color = formSportTypeColor(sportType)

internal fun sportTypeShortLabelRu(sportType: SportType): String = formSportTypeShortLabelRu(sportType)
