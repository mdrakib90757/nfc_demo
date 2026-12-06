package com.cardify.hcedemo

import android.content.Context
import android.nfc.NdefMessage
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
class UiAndPersistenceFlowTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(CardifyPrefs.PREFS_NAME, Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun saveCustomUrl_updatesPrefsAndHceServiceImmediately() {
        val customUrl = "https://cardify.app/u/custom-user"
        composeRule.onNodeWithTag("url_input").performTextReplacement(customUrl)
        composeRule.onNodeWithTag("save_activate_button").performClick()

        composeRule.onNodeWithTag("payload_preview_text").assertIsDisplayed()

        val prefs = CardifyPrefs(context)
        assertEquals(NfcMode.URL, prefs.getMode())
        assertEquals(customUrl, prefs.getUrl())

        val service = Robolectric.setupService(CardifyHceService::class.java)
        val ndefFile = service.buildNdefFileBytes()
        val message = NdefMessage(ndefFile.copyOfRange(2, ndefFile.size))
        assertEquals(customUrl, message.records[0].toUri().toString())
    }

    @Test
    fun switchToVCard_saveAndActivate_updatesHceServiceImmediately() {
        composeRule.onNodeWithTag("mode_vcard_chip").performClick()
        composeRule.onNodeWithTag("vcard_name_input").performTextReplacement("Jane Doe")
        composeRule.onNodeWithTag("save_activate_button").performScrollTo().performClick()

        val prefs = CardifyPrefs(context)
        assertEquals(NfcMode.VCARD, prefs.getMode())
        assertEquals("Jane Doe", prefs.getVCardProfile().name)

        val service = Robolectric.setupService(CardifyHceService::class.java)
        val ndefFile = service.buildNdefFileBytes()
        val message = NdefMessage(ndefFile.copyOfRange(2, ndefFile.size))
        val vcardPayload = String(message.records[0].payload, StandardCharsets.UTF_8)
        assertTrue(vcardPayload.contains("FN:Jane Doe"))
    }
}
