package com.cardify.hcedemo

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DeepLinkRoutingTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun incomingActionViewIntent_routesToMainActivityAndParsesProfileId() {
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://cardify.app/u/rakib-sordar"),
            ApplicationProvider.getApplicationContext(),
            MainActivity::class.java
        )

        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.onNodeWithTag("deep_link_card").assertIsDisplayed()
            composeRule.onNodeWithTag("deep_link_profile_id").assertTextEquals("Profile ID: rakib-sordar")
        }
    }
}
