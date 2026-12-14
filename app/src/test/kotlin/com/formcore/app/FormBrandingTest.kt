package com.formcore.app

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import com.formcore.core.designsystem.FormBrandLogo
import com.formcore.core.designsystem.FormTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FormBrandingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun manifestAndStrings_exposeFormCoreBrandAndLauncherIcons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appInfo = context.applicationInfo

        assertEquals("form core", context.getString(R.string.app_name))
        assertEquals(R.mipmap.ic_launcher, appInfo.icon)
        assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher))
        assertNotNull(ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round))
    }

    @Test
    fun brandLogoComposable_rendersInsideAppTheme() {
        composeRule.setContent {
            FormTheme {
                FormBrandLogo()
            }
        }

        composeRule.onNodeWithContentDescription("form core").assertIsDisplayed()
    }
}
