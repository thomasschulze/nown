package com.nown.app.feature.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsScreenTest : ComposeUiTest() {
    private var openedAccessibility = 0
    private var openedNfc = 0
    private var enrolled = 0
    private var wentBack = 0
    private var openedNotifications = 0

    private fun showSettings(protection: ProtectionStatus = protectionStatus()) = setNownContent {
        SettingsScreen(
            unusedAppRestrictionsState = UnusedAppRestrictionsState.DISABLED,
            onOpenUnusedAppSettings = {},
            onRetryUnusedAppCheck = {},
            onOpenNotificationSettings = { openedNotifications++ },
            protection = protection,
            tagDisplayId = "A1B2",
            deviceName = "Pixel 9",
            enrolling = false,
            enrollmentMessage = null,
            onEnrollTag = { enrolled++ },
            onOpenNfcSettings = { openedNfc++ },
            onOpenAccessibilitySettings = { openedAccessibility++ },
            onOpenUsageAccessSettings = {},
            onOpenAppSettings = {},
            onOpenAutostartSettings = {},
            onConfirmAutostart = {},
            onBack = { wentBack++ },
        )
    }

    @Test
    fun `the detected device is named`() {
        showSettings()

        compose.onNodeWithText(str(R.string.device_detected_fmt, "Pixel 9")).assertExists()
    }

    @Test
    fun `missing presence guard offers to enable it`() {
        showSettings(protectionStatus(accessibilityEnabled = false))

        compose.onNodeWithText(str(R.string.enable_presence_guard)).performClick()

        assertEquals(1, openedAccessibility)
    }

    @Test
    fun `nfc off replaces the puck action with enable nfc`() {
        showSettings(protectionStatus(nfcEnabled = false))

        compose.onNodeWithText(str(R.string.repair_puck_button)).assertDoesNotExist()
        compose.onNodeWithText(str(R.string.enable_nfc_button)).performClick()

        assertEquals(1, openedNfc)
    }

    @Test
    fun `paired puck can be re-paired and back returns`() {
        showSettings()

        compose.onNodeWithText(str(R.string.repair_puck_button)).assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription(str(R.string.back_to_dashboard_description)).performClick()

        assertEquals(1, enrolled)
        assertEquals(1, wentBack)
    }

    @Test
    fun `notifications card shows off and opens notification settings`() {
        showSettings(protectionStatus(notificationsAllowed = false))

        compose.onNodeWithText(str(R.string.notifications_status_off)).assertIsDisplayed()
        compose.onNodeWithText(str(R.string.notifications_open_settings)).performClick()

        assertEquals(1, openedNotifications)
    }
}
