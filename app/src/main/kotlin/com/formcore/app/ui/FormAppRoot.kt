package com.formcore.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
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
import com.formcore.core.designsystem.FormNavigationRail
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalFormUseNavigationRail
import com.formcore.core.designsystem.rememberEffectiveReducedMotion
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
    val effectiveReduced = rememberEffectiveReducedMotion()
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { FORM_MAIN_TABS.size },
    )
    val overlayState by workoutsViewModel.rootOverlayState.collectAsStateWithLifecycle()
    val isSwipeBlockedByOverlay = overlayState.isPlayerOpen || overlayState.isCompletionDialogOpen

    var nextExternalRequestId by remember { mutableLongStateOf(1L) }
    var pendingWorkoutsRequest by remember { mutableStateOf<WorkoutsExternalRequest?>(null) }
    var pendingStatisticsSubTab by remember { mutableStateOf<StatisticsSubTab?>(null) }

    val currentTab: FormDestination by remember(pagerState) {
        derivedStateOf { routeForTabIndex(pagerState.currentPage) }
    }
    val isAnatomyPageCurrent by remember(pagerState) {
        derivedStateOf { routeForTabIndex(pagerState.currentPage) == AnatomyRoute }
    }
    val isAnatomyPageVisible = isAnatomyPageCurrent && !isSwipeBlockedByOverlay
    val pageSnapSpec = remember(effectiveReduced) {
        FormMotion.springOrSnap(effectiveReduced, FormMotion.SpringPager)
    }
    val pagerFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        snapAnimationSpec = pageSnapSpec,
    )

    fun navigateToTab(route: FormDestination) {
        val targetPage = tabIndexForRoute(route)
        if (pagerState.currentPage == targetPage &&
            pagerState.currentPageOffsetFraction == 0f &&
            !pagerState.isScrollInProgress
        ) {
            return
        }
        coroutineScope.launch {
            if (effectiveReduced) {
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvasBg),
    ) {
        val useNavRail = maxWidth >= 840.dp || (maxWidth >= 600.dp && maxWidth > maxHeight)

        CompositionLocalProvider(LocalFormUseNavigationRail provides useNavRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    AnimatedVisibility(
                        visible = !isSwipeBlockedByOverlay,
                        enter = if (effectiveReduced) {
                            EnterTransition.None
                        } else {
                            slideInHorizontally(
                                animationSpec = FormMotion.SpringSheetOffset,
                                initialOffsetX = { -it },
                            ) + fadeIn(animationSpec = FormMotion.SpringSheet)
                        },
                        exit = if (effectiveReduced) {
                            ExitTransition.None
                        } else {
                            slideOutHorizontally(
                                animationSpec = FormMotion.SpringSheetOffset,
                                targetOffsetX = { -it },
                            ) + fadeOut(animationSpec = FormMotion.SpringSheet)
                        },
                    ) {
                        FormNavigationRail(
                            tabs = FORM_MAIN_TABS,
                            currentRoute = currentTab,
                            onSelectTab = ::navigateToTab,
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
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
                                AnatomyScreen(isPageVisible = isAnatomyPageVisible)
                            }

                            StatisticsRoute -> {
                                StatisticsScreen(
                                    requestedSubTab = pendingStatisticsSubTab,
                                    onConsumeRequestedSubTab = { pendingStatisticsSubTab = null },
                                    onRepeatWorkout = { session ->
                                        workoutsViewModel.onRepeatWorkout(session)
                                        navigateToTab(WorkoutsRoute)
                                    },
                                )
                            }

                            ProfileRoute -> {
                                ProfileScreen()
                            }
                        }
                    }

                    if (!useNavRail) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = !isSwipeBlockedByOverlay,
                            enter = if (effectiveReduced) {
                                EnterTransition.None
                            } else {
                                slideInVertically(
                                    animationSpec = FormMotion.SpringSheetOffset,
                                    initialOffsetY = { it },
                                ) + fadeIn(animationSpec = FormMotion.SpringSheet)
                            },
                            exit = if (effectiveReduced) {
                                ExitTransition.None
                            } else {
                                slideOutVertically(
                                    animationSpec = FormMotion.SpringSheetOffset,
                                    targetOffsetY = { it },
                                ) + fadeOut(animationSpec = FormMotion.SpringSheet)
                            },
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            FormBottomNavigationBar(
                                tabs = FORM_MAIN_TABS,
                                currentRoute = currentTab,
                                onSelectTab = ::navigateToTab,
                                pagerPositionProvider = {
                                    pagerState.currentPage + pagerState.currentPageOffsetFraction
                                },
                            )
                        }
                    }
                }
            }
        }

        ActiveWorkoutPlayerOverlay(
            viewModel = workoutsViewModel,
            modifier = Modifier.fillMaxSize(),
        )
    }
}


