package com.formcore.app

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormCompactDialog
import com.formcore.core.designsystem.FormModalBottomSheet
import com.formcore.core.designsystem.FormOverlayBlurController
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormTheme
import com.formcore.core.designsystem.LocalFormOverlayBlurController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class OverlayBlurIntegrationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(sdk = [34])
    fun nestedSheetAndDialog_referenceCountTracksLifecycleCleanlyOnApi34() {
        var showSheet by mutableStateOf(false)
        var showNestedDialog by mutableStateOf(false)
        var capturedController: FormOverlayBlurController? = null

        composeRule.setContent {
            FormTheme {
                capturedController = LocalFormOverlayBlurController.current
                Text("Главный экран")

                if (showSheet) {
                    FormCardSheet(
                        onDismissRequest = { showSheet = false },
                        title = "Параметры",
                        size = FormCardSheetSize.MEDIUM,
                    ) {
                        Text("Содержимое карточки")
                    }
                }

                if (showNestedDialog) {
                    FormCompactDialog(
                        onDismissRequest = { showNestedDialog = false },
                        title = "Подтверждение",
                        buttons = {
                            FormPrimaryMintButton(
                                onClick = { showNestedDialog = false },
                            ) {
                                Text("Ок")
                            }
                        },
                    ) {
                        Text("Удалить запись?")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val controller = capturedController
        assertNotNull(controller)
        assertFalse(controller!!.isBlurred)
        assertEquals(0, controller.activeCount)

        showSheet = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Содержимое карточки").assertIsDisplayed()
        assertTrue(controller.isBlurred)
        assertEquals(1, controller.activeCount)

        showNestedDialog = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Удалить запись?").assertIsDisplayed()
        assertTrue(controller.isBlurred)
        assertEquals(2, controller.activeCount)

        // Closing nested dialog keeps blur active for outer sheet
        showNestedDialog = false
        composeRule.waitForIdle()
        assertTrue(controller.isBlurred)
        assertEquals(1, controller.activeCount)

        // Closing outer sheet restores unblurred state
        showSheet = false
        composeRule.waitForIdle()
        assertFalse(controller.isBlurred)
        assertEquals(0, controller.activeCount)
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Test
    @Config(sdk = [28])
    fun modalBottomSheetAndDialog_workWithFallbackScrimOnApi28() {
        var showBottomSheet by mutableStateOf(true)
        var capturedController: FormOverlayBlurController? = null

        composeRule.setContent {
            FormTheme {
                capturedController = LocalFormOverlayBlurController.current
                Text("Фон")
                if (showBottomSheet) {
                    FormModalBottomSheet(onDismissRequest = { showBottomSheet = false }) {
                        Text("Лист калькулятора")
                    }
                }
            }
        }

        composeRule.waitForIdle()
        val controller = capturedController!!
        composeRule.onNodeWithText("Лист калькулятора").assertIsDisplayed()
        assertTrue(controller.isBlurred)
        assertEquals(1, controller.activeCount)

        showBottomSheet = false
        composeRule.waitForIdle()
        assertFalse(controller.isBlurred)
        assertEquals(0, controller.activeCount)
    }
}
