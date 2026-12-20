package com.formcore.feature.workouts

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.model.ActiveDirection
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h780dp")
class WorkoutsUiFixesTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun workoutsHeader_removesCatalogCount_andKeepsActionPillsFullOnNarrowLargeFont() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = 1.5f,
                ),
            ) {
                FormTheme {
                    Box(modifier = Modifier.width(360.dp).padding(16.dp)) {
                        WorkoutsHeaderRow(
                            selectedEquipmentCount = 12,
                            onOpenEquipmentSheet = {},
                            onOpenParametersSheet = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("workouts_header_title")
            .assertIsDisplayed()
            .assertTextEquals("Тренировки")

        composeRule.onNodeWithTag("workouts_header_subtitle")
            .assertIsDisplayed()
            .assertTextEquals("Программы, генератор и каталог")

        composeRule.onNodeWithTag("workouts_header_equipment_pill")
            .assertIsDisplayed()
            .assertTextEquals("Инвентарь (12)")

        composeRule.onNodeWithTag("workouts_header_params_pill")
            .assertIsDisplayed()
            .assertTextEquals("Параметры")
    }

    @Test
    fun quickCreationToolsRow_displaysAllThreeTilesWithoutTruncationOnNarrowLargeFont() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density = baseDensity.density,
                    fontScale = 1.5f,
                ),
            ) {
                FormTheme {
                    Box(modifier = Modifier.width(360.dp).padding(16.dp)) {
                        QuickCreationToolsRow(
                            onOpenDirections = {},
                            onOpenGenerator = {},
                            onOpenCreateProgram = {},
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("quick_tool_directions")
            .assertIsDisplayed()
            .assertTextEquals("Направления", "15 готовых")
        composeRule.onNodeWithTag("quick_tool_generator")
            .assertIsDisplayed()
            .assertTextEquals("Генератор", "Авто-сплит")
        composeRule.onNodeWithTag("quick_tool_create")
            .assertIsDisplayed()
            .assertTextEquals("Создать", "Вручную")
    }

    @Test
    fun directionsCatalogSheet_scrollsSummaryCardWithList_whileKeepingHeaderAndSwitcherPinned() {
        composeRule.setContent {
            FormTheme {
                DirectionsCatalogSheet(
                    initialDirection = ActiveDirection.PROGRAMS,
                    preferredDays = listOf("Пн", "Ср", "Пт"),
                    onAdoptProgram = { _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
                composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
            }.isSuccess
        }

        composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
        composeRule.onNodeWithTag("directions_switcher").assertIsDisplayed()
        composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()

        // Scroll past the direction summary card into the bottom programs
        composeRule.onNodeWithTag("directions_lazy_list").performScrollToIndex(6)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
        composeRule.onNodeWithTag("directions_switcher").assertIsDisplayed()
        val summaryNode = composeRule.onNodeWithTag("direction_summary_card")
        runCatching { summaryNode.assertIsNotDisplayed() }.onFailure {
            // Item may be fully detached from composition once scrolled off-screen in LazyColumn
            assertFalse(runCatching { summaryNode.assertIsDisplayed() }.isSuccess)
        }

        // Switching to MOBILITY resets scroll to top and displays MOBILITY summary card
        composeRule.onNodeWithTag("direction_tab_MOBILITY")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithTag("direction_tab_MOBILITY").assertIsSelected()
            }.isSuccess
        }
        composeRule.onNodeWithTag("direction_tab_MOBILITY").assertIsSelected()
        composeRule.onNodeWithTag("direction_tab_PROGRAMS").assertIsNotSelected()

        var lastFailure: Throwable? = null
        runCatching {
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                val check = runCatching {
                    composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
                    composeRule.onNodeWithText("Подвижность, осанка и здоровье суставов").assertIsDisplayed()
                }
                lastFailure = check.exceptionOrNull()
                check.isSuccess
            }
        }.onFailure { timeout ->
            val reason = lastFailure?.message?.replace('\n', ' ') ?: timeout.message
            throw AssertionError(
                "MOBILITY summary card check failed: $reason",
                lastFailure ?: timeout,
            )
        }

        composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("Подвижность, осанка и здоровье суставов").assertIsDisplayed()
    }

    @Test
    fun directionsCatalogSheet_showsHeaderSwitcherAndSummaryOnOpen() {
        composeRule.setContent {
            FormTheme {
                DirectionsCatalogSheet(
                    initialDirection = ActiveDirection.PROGRAMS,
                    preferredDays = listOf("Пн", "Ср", "Пт"),
                    onAdoptProgram = { _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
                composeRule.onNodeWithTag("directions_switcher").assertIsDisplayed()
                composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
            }.isSuccess
        }

        composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
        composeRule.onNodeWithTag("directions_switcher").assertIsDisplayed()
        composeRule.onNodeWithTag("direction_tab_PROGRAMS").assertIsSelected()
        composeRule.onNodeWithTag("direction_tab_MOBILITY").assertIsNotSelected()
        composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
    }

    @Test
    fun directionsCatalogSheet_scrollsSummaryCardAway_whileHeaderAndSwitcherStayPinned() {
        composeRule.setContent {
            FormTheme {
                DirectionsCatalogSheet(
                    initialDirection = ActiveDirection.PROGRAMS,
                    preferredDays = listOf("Пн", "Ср", "Пт"),
                    onAdoptProgram = { _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
            }.isSuccess
        }

        composeRule.onNodeWithTag("directions_lazy_list").performScrollToIndex(6)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
        composeRule.onNodeWithTag("directions_switcher").assertIsDisplayed()
        val summaryNode = composeRule.onNodeWithTag("direction_summary_card")
        runCatching { summaryNode.assertIsNotDisplayed() }.onFailure {
            // Item may be fully detached from composition once scrolled off-screen in LazyColumn
            assertFalse(runCatching { summaryNode.assertIsDisplayed() }.isSuccess)
        }
    }

    @Test
    fun directionsCatalogSheet_switchingToMobilityTab_updatesSelectionAndResetsToSummary() {
        composeRule.setContent {
            FormTheme {
                DirectionsCatalogSheet(
                    initialDirection = ActiveDirection.PROGRAMS,
                    preferredDays = listOf("Пн", "Ср", "Пт"),
                    onAdoptProgram = { _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
            }.isSuccess
        }

        composeRule.onNodeWithTag("directions_lazy_list").performScrollToIndex(6)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("direction_tab_MOBILITY")
            .performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.waitUntil(timeoutMillis = 5_000L) {
            runCatching {
                composeRule.onNodeWithTag("direction_tab_MOBILITY").assertIsSelected()
            }.isSuccess
        }

        composeRule.onNodeWithTag("direction_tab_MOBILITY").assertIsSelected()
        composeRule.onNodeWithTag("direction_tab_PROGRAMS").assertIsNotSelected()
        composeRule.onNodeWithText("Каталог направлений").assertIsDisplayed()
        composeRule.onNodeWithTag("directions_switcher").assertIsDisplayed()
        composeRule.onNodeWithTag("direction_summary_card").assertIsDisplayed()
        composeRule.onNodeWithText("Подвижность, осанка и здоровье суставов").assertIsDisplayed()
    }
}
