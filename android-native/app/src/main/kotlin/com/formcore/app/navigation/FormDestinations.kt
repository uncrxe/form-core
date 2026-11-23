package com.formcore.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShowChart
import com.formcore.core.designsystem.FormNavTabItem
import kotlinx.serialization.Serializable

@Serializable
sealed interface FormDestination

@Serializable
data object OverviewRoute : FormDestination

@Serializable
data object WorkoutsRoute : FormDestination

@Serializable
data object AnatomyRoute : FormDestination

@Serializable
data object ProfileRoute : FormDestination

val FORM_MAIN_TABS: List<FormNavTabItem<FormDestination>> = listOf(
    FormNavTabItem(
        route = OverviewRoute,
        label = "Обзор",
        icon = Icons.Rounded.CalendarToday,
    ),
    FormNavTabItem(
        route = WorkoutsRoute,
        label = "Тренировки",
        icon = Icons.Rounded.FitnessCenter,
    ),
    FormNavTabItem(
        route = AnatomyRoute,
        label = "Анатомия",
        icon = Icons.Rounded.ShowChart,
    ),
    FormNavTabItem(
        route = ProfileRoute,
        label = "Профиль",
        icon = Icons.Rounded.Person,
    ),
)
