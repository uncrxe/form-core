package com.formcore.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
import com.formcore.core.designsystem.FormTheme
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FormNavigationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun bottomNavigationBar_switchesAcrossAllFiveMainTabs() {
        var settledRoute: FormDestination = OverviewRoute
        val visited = mutableListOf<FormDestination>()

        composeRule.setContent {
            val coroutineScope = rememberCoroutineScope()
            val pagerState = rememberPagerState(
                initialPage = 0,
                pageCount = { FORM_MAIN_TABS.size },
            )
            val currentTab = routeForTabIndex(pagerState.settledPage)
            settledRoute = currentTab

            FormTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                    ) { pageIndex ->
                        val route = FORM_MAIN_TABS[pageIndex].route
                        val screenTag = when (route) {
                            OverviewRoute -> "screen_overview"
                            WorkoutsRoute -> "screen_workouts"
                            AnatomyRoute -> "screen_anatomy"
                            StatisticsRoute -> "screen_statistics"
                            ProfileRoute -> "screen_profile"
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(screenTag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(text = "Экран: ${FORM_MAIN_TABS[pageIndex].label}")
                        }
                    }

                    FormBottomNavigationBar(
                        tabs = FORM_MAIN_TABS,
                        currentRoute = currentTab,
                        onSelectTab = { route ->
                            visited.add(route)
                            coroutineScope.launch {
                                pagerState.scrollToPage(tabIndexForRoute(route))
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        // Starts on Обзор
        composeRule.onNodeWithTag("screen_overview").assertIsDisplayed()
        assertEquals(OverviewRoute, settledRoute)

        // Verify all 5 tabs are rendered and navigate through each
        val transitions = listOf(
            "Тренировки" to (WorkoutsRoute to "screen_workouts"),
            "Анатомия" to (AnatomyRoute to "screen_anatomy"),
            "Статистика" to (StatisticsRoute to "screen_statistics"),
            "Профиль" to (ProfileRoute to "screen_profile"),
            "Обзор" to (OverviewRoute to "screen_overview"),
        )

        transitions.forEach { (tabLabel, expected) ->
            val (expectedRoute, expectedScreenTag) = expected
            composeRule.onNodeWithTag("nav_tab_$tabLabel").assertIsDisplayed().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(expectedScreenTag).assertIsDisplayed()
            composeRule.onNodeWithText("Экран: $tabLabel").assertIsDisplayed()
            assertEquals(expectedRoute, settledRoute)
        }

        assertEquals(
            listOf(WorkoutsRoute, AnatomyRoute, StatisticsRoute, ProfileRoute, OverviewRoute),
            visited,
        )
    }
}
