package com.formcore.app.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.outlined.AccessibilityNew
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShowChart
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
data object StatisticsRoute : FormDestination

@Serializable
data object ProfileRoute : FormDestination

@Serializable
data class ProgramsRoute(val programId: String? = null) : FormDestination

val FORM_MAIN_TABS: List<FormNavTabItem<FormDestination>> = listOf(
    FormNavTabItem(
        route = OverviewRoute,
        label = "Обзор",
        icon = Icons.Outlined.CalendarToday,
        selectedIcon = Icons.Filled.CalendarToday,
    ),
    FormNavTabItem(
        route = WorkoutsRoute,
        label = "Тренировки",
        icon = Icons.Outlined.FitnessCenter,
        selectedIcon = Icons.Filled.FitnessCenter,
    ),
    FormNavTabItem(
        route = AnatomyRoute,
        label = "Анатомия",
        icon = Icons.Outlined.AccessibilityNew,
        selectedIcon = Icons.Filled.AccessibilityNew,
    ),
    FormNavTabItem(
        route = StatisticsRoute,
        label = "Статистика",
        icon = Icons.Outlined.ShowChart,
        selectedIcon = Icons.Filled.ShowChart,
    ),
    FormNavTabItem(
        route = ProfileRoute,
        label = "Профиль",
        icon = Icons.Outlined.Person,
        selectedIcon = Icons.Filled.Person,
    ),
)
