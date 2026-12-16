package com.formcore.app

import androidx.compose.foundation.Indication
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.formcore.core.designsystem.FormCardSheet
import com.formcore.core.designsystem.FormCardSheetSize
import com.formcore.core.designsystem.FormChoiceChip
import com.formcore.core.designsystem.FormPrimaryMintButton
import com.formcore.core.designsystem.FormSurfaceCard
import com.formcore.core.designsystem.FormTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FormPressIndicationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun formTheme_disablesRippleAndMintIndication_whilePreservingClickAndSelectedStates() {
        var rootRippleConfig: RippleConfiguration? = RippleConfiguration()
        var rootIndication: Indication? = null
        var sheetRippleConfig: RippleConfiguration? = RippleConfiguration()
        var sheetIndication: Indication? = null
        var cardClicks = 0
        var surfaceClicks = 0
        var buttonClicks = 0
        var textButtonClicks = 0
        var selectedSegment by mutableStateOf(true)
        var showSheet by mutableStateOf(true)

        composeRule.setContent {
            FormTheme {
                rootRippleConfig = LocalRippleConfiguration.current
                rootIndication = LocalIndication.current

                Column {
                    FormSurfaceCard(
                        modifier = Modifier
                            .testTag("test_clickable_card")
                            .clickable { cardClicks++ },
                    ) {
                        Text("Карточка")
                    }

                    Surface(
                        onClick = { surfaceClicks++ },
                        modifier = Modifier.testTag("test_clickable_surface"),
                    ) {
                        Text("Калькулятор прогресса")
                    }

                    FormPrimaryMintButton(
                        onClick = { buttonClicks++ },
                        modifier = Modifier.testTag("test_primary_btn"),
                    ) {
                        Text("Продолжить")
                    }

                    TextButton(
                        onClick = { textButtonClicks++ },
                        modifier = Modifier.testTag("test_text_btn"),
                    ) {
                        Text("Пропустить")
                    }

                    FormChoiceChip(
                        label = "Жим",
                        selected = selectedSegment,
                        onClick = { selectedSegment = !selectedSegment },
                        modifier = Modifier.testTag("test_choice_chip"),
                    )
                }

                if (showSheet) {
                    FormCardSheet(
                        onDismissRequest = { showSheet = false },
                        title = "Лист",
                        size = FormCardSheetSize.SMALL,
                    ) {
                        sheetRippleConfig = LocalRippleConfiguration.current
                        sheetIndication = LocalIndication.current
                        Text("Контент листа")
                    }
                }
            }
        }

        composeRule.waitForIdle()

        assertNull(rootRippleConfig)
        assertNull(sheetRippleConfig)
        assertNotNull(rootIndication)
        assertSame(rootIndication, sheetIndication)
        assertFalse(rootIndication!!::class.java.name.contains("Ripple", ignoreCase = true))

        showSheet = false
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_clickable_card").assertHasClickAction().performClick()
        composeRule.onNodeWithTag("test_clickable_surface").assertHasClickAction().performClick()
        composeRule.onNodeWithTag("test_primary_btn").assertHasClickAction().performClick()
        composeRule.onNodeWithTag("test_text_btn").assertHasClickAction().performClick()
        composeRule.onNodeWithTag("test_choice_chip").assertHasClickAction().performClick()
        composeRule.waitForIdle()

        assertEquals(1, cardClicks)
        assertEquals(1, surfaceClicks)
        assertEquals(1, buttonClicks)
        assertEquals(1, textButtonClicks)
        assertFalse(selectedSegment)

        composeRule.onNodeWithTag("test_choice_chip").performClick()
        composeRule.waitForIdle()
        assertEquals(true, selectedSegment)
    }
}
