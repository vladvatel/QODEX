package com.example

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.qodex.model.AppLanguage
import com.example.qodex.ui.modals.DeveloperProfilesModal
import com.example.ui.theme.QodexTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditFixesPart8NetlifyAndBannersTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun netlifyCardDisplaysUrlAndLaunchesExternalBrowserIntent() {
        var hostContext: Context? = null

        composeTestRule.setContent {
            hostContext = LocalContext.current
            QodexTheme(appLanguage = AppLanguage.RO) {
                DeveloperProfilesModal(onDismiss = {})
            }
        }

        composeTestRule.onNodeWithTag("profile_netlify_card").performScrollTo()
        composeTestRule.onNodeWithText("vladvatel.netlify.app").assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_netlify_card").performClick()

        val startedIntent = findLastStartedIntent(hostContext)
        assertNotNull("Expected ACTION_VIEW intent to be launched for Netlify", startedIntent)
        assertEquals(Intent.ACTION_VIEW, startedIntent?.action)
        assertEquals("https://vladvatel.netlify.app", startedIntent?.dataString)
    }

    private fun findLastStartedIntent(context: Context?): Intent? {
        var current = context
        while (current is ContextWrapper) {
            if (current is Activity) {
                return shadowOf(current).nextStartedActivity
            }
            current = current.baseContext
        }
        val app = context?.applicationContext as? Application
        return app?.let { shadowOf(it).nextStartedActivity }
    }
}
