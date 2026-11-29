package com.formcore.app.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.formcore.app.navigation.AnatomyRoute
import com.formcore.app.navigation.FORM_MAIN_TABS
import com.formcore.app.navigation.FormDestination
import com.formcore.app.navigation.OverviewRoute
import com.formcore.app.navigation.ProfileRoute
import com.formcore.app.navigation.WorkoutsRoute
import com.formcore.core.designsystem.FormBottomNavigationBar
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import com.formcore.feature.anatomy.AnatomyScreen
import com.formcore.feature.overview.OverviewScreen
import com.formcore.feature.workouts.WorkoutsExternalRequest
import com.formcore.feature.workouts.WorkoutsScreen

@Composable
fun FormAppRoot(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val colors = FormTheme.colors
    var isWorkoutPlayerOpen by remember { mutableStateOf(false) }
    var nextExternalRequestId by remember { mutableLongStateOf(1L) }
    var pendingWorkoutsRequest by remember { mutableStateOf<WorkoutsExternalRequest?>(null) }

    val activeTab: FormDestination = when {
        currentDestination?.hasRoute<WorkoutsRoute>() == true -> WorkoutsRoute
        currentDestination?.hasRoute<AnatomyRoute>() == true -> AnatomyRoute
        currentDestination?.hasRoute<ProfileRoute>() == true -> ProfileRoute
        else -> OverviewRoute
    }

    fun navigateToTab(route: FormDestination) {
        val navOptions: androidx.navigation.NavOptionsBuilder.() -> Unit = {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
        when (route) {
            OverviewRoute -> navController.navigate(OverviewRoute, navOptions)
            WorkoutsRoute -> navController.navigate(WorkoutsRoute, navOptions)
            AnatomyRoute -> navController.navigate(AnatomyRoute, navOptions)
            ProfileRoute -> navController.navigate(ProfileRoute, navOptions)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
    ) {
        NavHost(
            navController = navController,
            startDestination = OverviewRoute,
            modifier = Modifier.fillMaxSize(),
            enterTransition = { fadeIn(FormMotion.enterTween(190)) },
            exitTransition = { fadeOut(FormMotion.exitTween(110)) },
        ) {
            composable<OverviewRoute> {
                OverviewScreen(
                    onCreateProgram = {
                        val reqId = nextExternalRequestId++
                        pendingWorkoutsRequest = WorkoutsExternalRequest.CreateProgram(requestId = reqId)
                        navigateToTab(WorkoutsRoute)
                    },
                    onQuickStartWorkout = { dateIso ->
                        val reqId = nextExternalRequestId++
                        pendingWorkoutsRequest = WorkoutsExternalRequest.QuickStart(
                            requestId = reqId,
                            dateIso = dateIso,
                        )
                        navigateToTab(WorkoutsRoute)
                    },
                    onStartPlannedWorkout = { programId, dayId, dateIso ->
                        val reqId = nextExternalRequestId++
                        pendingWorkoutsRequest = WorkoutsExternalRequest.StartPlannedWorkout(
                            requestId = reqId,
                            programId = programId,
                            dayId = dayId,
                            dateIso = dateIso,
                        )
                        navigateToTab(WorkoutsRoute)
                    },
                )
            }
            composable<WorkoutsRoute> {
                WorkoutsScreen(
                    onPlayerVisibilityChanged = { open -> isWorkoutPlayerOpen = open },
                    externalRequest = pendingWorkoutsRequest,
                    onConsumeExternalRequest = { pendingWorkoutsRequest = null },
                )
            }
            composable<AnatomyRoute> {
                AnatomyScreen()
            }
            composable<ProfileRoute> {
                StageModuleDestinationScreen(
                    title = "Профиль",
                    stageName = "Этап 6 миграции",
                    summary = "Параметры атлета, инвентарь, чек-ины самочувствия, история тренировок, личные рекорды и настройки приложения.",
                )
            }
        }

        if (!(activeTab == WorkoutsRoute && isWorkoutPlayerOpen)) {
            FormBottomNavigationBar(
                tabs = FORM_MAIN_TABS,
                currentRoute = activeTab,
                onSelectTab = ::navigateToTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun StageModuleDestinationScreen(
    title: String,
    stageName: String,
    summary: String,
) {
    val colors = FormTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBg)
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = title,
            color = colors.textPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.Black,
        )

        FormSurfaceCard(contentPadding = 20.dp) {
            Text(
                text = stageName.uppercase(),
                color = colors.mintPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = summary,
                color = colors.textSecondary,
                fontSize = 14.sp,
                lineHeight = 20.sp,
            )
        }
    }
}
