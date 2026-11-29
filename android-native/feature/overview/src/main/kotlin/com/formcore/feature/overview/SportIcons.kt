package com.formcore.feature.overview

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Pool
import androidx.compose.material.icons.rounded.SportsBasketball
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.formcore.core.model.SportDefinitions
import com.formcore.core.model.SportType

internal fun sportTypeIcon(sportType: SportType): ImageVector = when (sportType) {
    SportType.STRENGTH -> Icons.Rounded.FitnessCenter
    SportType.BOXING -> Icons.Rounded.SportsMma
    SportType.BASKETBALL -> Icons.Rounded.SportsBasketball
    SportType.RUNNING -> Icons.Rounded.DirectionsRun
    SportType.CYCLING -> Icons.Rounded.DirectionsBike
    SportType.SWIMMING -> Icons.Rounded.Pool
    SportType.REST -> Icons.Rounded.Bedtime
    SportType.OTHER_SPORT -> Icons.Rounded.Bolt
}

internal fun sportTypeColor(sportType: SportType): Color =
    Color(SportDefinitions.of(sportType).colorHex)

internal fun sportTypeShortLabelRu(sportType: SportType): String = when (sportType) {
    SportType.BOXING -> "Бокс"
    SportType.BASKETBALL -> "Баскетбол"
    SportType.RUNNING -> "Бег"
    SportType.CYCLING -> "Вело"
    SportType.SWIMMING -> "Плавание"
    SportType.STRENGTH -> "Силовая"
    SportType.OTHER_SPORT -> "Другой"
    SportType.REST -> "Отдых"
}
