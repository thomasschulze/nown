package com.nown.app.device

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.nown.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
class SettingsPagesTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val launched = mutableListOf<String?>()

    /** Opens the NFC page on a phone that answers each listed action with its exception. */
    private fun openNfcPage(vararg failures: Pair<String, RuntimeException>) =
        context.openSettingsPage(Intent(Settings.ACTION_NFC_SETTINGS)) { intent ->
            launched += intent.action
            failures.toMap()[intent.action]?.let { throw it }
        }

    @Test
    fun `an available page opens without fallback or message`() {
        openNfcPage()

        assertEquals(listOf(Settings.ACTION_NFC_SETTINGS), launched)
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun `a missing page falls back to the app details`() {
        openNfcPage(Settings.ACTION_NFC_SETTINGS to ActivityNotFoundException())

        assertEquals(
            listOf(Settings.ACTION_NFC_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            launched,
        )
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun `a blocked page falls back to the app details`() {
        openNfcPage(Settings.ACTION_NFC_SETTINGS to SecurityException())

        assertEquals(
            listOf(Settings.ACTION_NFC_SETTINGS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            launched,
        )
        assertNull(ShadowToast.getLatestToast())
    }

    @Test
    fun `a message appears when the app details cannot be opened either`() {
        openNfcPage(
            Settings.ACTION_NFC_SETTINGS to ActivityNotFoundException(),
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS to SecurityException(),
        )

        assertEquals(context.getString(R.string.toast_settings_page_unavailable), ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun `other errors are not hidden`() {
        assertThrows(IllegalStateException::class.java) {
            openNfcPage(Settings.ACTION_NFC_SETTINGS to IllegalStateException())
        }
    }

    @Test
    fun `the app details page is Nown's own`() {
        assertEquals("package:${context.packageName}", context.appDetailsIntent().dataString)
    }
}
