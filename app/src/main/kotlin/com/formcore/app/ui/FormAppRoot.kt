package com.formcore.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.formcore.app.navigation.AnatomyRoute
import com.formcore.app.navigation.FORM_MAIN_TABS
import com.formcore.app.navigation.FormDestination
import com.formcore.app.navigation.OverviewRoute
import com.formcore.app.navigation.ProfileRoute
import com.formcore.app.navigation.StatisticsRoute
import com.formcore.app.navigation.WorkoutsRoute
import com.formcore.app.navigation.routeForTabIndex
import com.formcore.app.navigation.tabIndexForRoute
import com.formcore.core.designsystem.FormBottomNavigationBar
import com.formcore.core.designsystem.FormMotion
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalReducedMotion
import com.formcore.feature.anatomy.AnatomyScreen
import com.formcore.feature.overview.OverviewScreen
import com.formcore.feature.profile.ProfileScreen
import com.formcore.feature.statistics.StatisticsScreen
import com.formcore.feature.statistics.StatisticsSubTab
import com.formcore.feature.workouts.ActiveWorkoutPlayerOverlay
import com.formcore.feature.workouts.WorkoutsExternalRequest
import com.formcore.feature.workouts.WorkoutsScreen
import com.formcore.feature.workouts.WorkoutsViewModel
import kotlinx.coroutines.launch

@Composable
fun FormAppRoot(
    modifier: Modifier = Modifier,
    workoutsViewModel: WorkoutsViewModel = hiltViewModel(),
) {
    val colors = FormTheme.colors
    val reducedMotion = LocalReducedMotion.current
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { FORM_MAIN_TABS.size },
    )
    val workoutsState by workoutsViewModel.uiState.collectAsStateWithLifecycle()
    val isWorkoutPlayerOpen = workoutsState.isPlayerOpen && workoutsState.activePlayerState != null
    val isCompletionDialogOpen = workoutsState.completedSummarySession != null
    val isSwipeBlockedByOverlay = isWorkoutPlayerOpen || isCompletionDialogOpen

    var nextExternalRequestId by remember { mutableLongStateOf(1L) }
    var pendingWorkoutsRequest by remember { mutableStateOf<WorkoutsExternalRequest?>(null) }
    var pendingStatisticsSubTab by remember { mutableStateOf<StatisticsSubTab?>(null) }

    val settledTab: FormDestination = routeForTabIndex(pagerState.settledPage)
    val pageSnapSpec = remember(reducedMotion) {
        if (reducedMotion) {
            tween<Float>(durationMillis = 0)
        } else {
            FormMotion.enterTween(durationMs = 180)
        }
    }
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = pageSnapSpec,
    )

    fun navigateToTab(route: FormDestination) {
        val targetPage = tabIndexForRoute(route)
        if (pagerState.currentPage == targetPage && pagerState.settledPage == targetPage) return
        coroutineScope.launch {
            if (reducedMotion) {
                pagerState.scrollToPage(targetPage)
            } else {
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = pageSnapSpec,
                )
            }
        }
    }

    BackHandler(enabled = pagerState.currentPage != 0 && !isSwipeBlockedByOverlay) {
        navigateToTab(OverviewRoute)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
    ) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            userScrollEnabled = !isSwipeBlockedByOverlay,
            flingBehavior = pagerFlingBehavior,
            key = { pageIndex -> FORM_MAIN_TABS[pageIndex].route::class.qualifiedName ?: pageIndex },
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            when (FORM_MAIN_TABS[pageIndex].route) {
                OverviewRoute -> {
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

                WorkoutsRoute -> {
                    WorkoutsScreen(
                        showPlayerInline = false,
                        externalRequest = pendingWorkoutsRequest,
                        onConsumeExternalRequest = { pendingWorkoutsRequest = null },
                        onGoToHistory = {
                            pendingStatisticsSubTab = StatisticsSubTab.HISTORY
                            navigateToTab(StatisticsRoute)
                        },
                        viewModel = workoutsViewModel,
                    )
                }

                AnatomyRoute -> {
                    AnatomyScreen()
                }

                StatisticsRoute -> {
                    StatisticsScreen(
                        requestedSubTab = pendingStatisticsSubTab,
                        onConsumeRequestedSubTab = { pendingStatisticsSubTab = null },
                    )
                }

                ProfileRoute -> {
                    ProfileScreen()
                }
            }
        }

        if (!isSwipeBlockedByOverlay) {
            FormBottomNavigationBar(
                tabs = FORM_MAIN_TABS,
                currentRoute = settledTab,
                onSelectTab = ::navigateToTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        ActiveWorkoutPlayerOverlay(
            viewModel = workoutsViewModel,
            modifier = Modifier.fillMaxSize(),
        )
    }
}


