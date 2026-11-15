package com.nown.app.feature.session

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import com.nown.app.domain.model.FocusSession
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ActiveSessionScreenTest : ComposeUiTest() {
    private var openedNfc = 0
    private var openedAccessibility = 0
    private var openedBattery = 0

    private fun showSession(protection: ProtectionStatus, selectedCount: Int = 3) = setNownContent {
        ActiveSessionScreen(
            remainingMillis = 20 * 60_000L,
            session = FocusSession(startMillis = 0L, endMillis = 30 * 60_000L),
            selectedCount = selectedCount,
            tagId = "A1B2",
            protection = protection,
            onOpenAccessibilitySettings = { openedAccessibility++ },
            onOpenUsageAccessSettings = {},
            onOpenNfcSettings = { openedNfc++ },
            onOpenAppSettings = { openedBattery++ },
            onOpenAutostartSettings = {},
            onEmergencyExit = {},
        )
    }

    @Test
    fun `fully protected session shows no warning`() {
        showSession(protectionStatus())

        compose.onNodeWithText(str(R.string.session_permission_warning_title)).assertDoesNotExist()
        compose.onNodeWithText(str(R.string.session_permission_warning_nfc_title)).assertDoesNotExist()
        compose.onNodeWithText(str(R.string.emergency_exit_link)).assertIsDisplayed()
    }

    @Test
    fun `paused app count uses singular for one app`() {
        showSession(protectionStatus(), selectedCount = 1)

        compose.onNodeWithText(plural(R.plurals.apps_unavailable_desc, 1)).assertIsDisplayed()
        assertNotEquals(plural(R.plurals.apps_unavailable_desc, 1), plural(R.plurals.apps_unavailable_desc, 3))
    }

    @Test
    fun `paused app count uses plural for several apps`() {
        showSession(protectionStatus(), selectedCount = 3)

        compose.onNodeWithText(plural(R.plurals.apps_unavailable_desc, 3)).assertIsDisplayed()
    }

    @Test
    fun `nfc warning opens nfc settings`() {
        showSession(protectionStatus(nfcEnabled = false))

        compose.onNodeWithText(str(R.string.session_permission_warning_nfc_title)).assertIsDisplayed()
        compose.onNodeWithText(str(R.string.enable_nfc_button)).performClick()

        assertEquals(1, openedNfc)
    }

    @Test
    fun `missing presence guard wins over nfc and opens accessibility settings`() {
        showSession(protectionStatus(accessibilityEnabled = false, nfcEnabled = false))

        compose.onNodeWithText(str(R.string.session_permission_warning_title)).assertIsDisplayed()
        compose.onNodeWithText(str(R.string.open_accessibility_settings)).performClick()

        assertEquals(1, openedAccessibility)
        assertEquals(0, openedNfc)
    }

    @Test
    fun `device without nfc gets the hyperos battery warning instead of an nfc warning`() {
        showSession(
            protectionStatus(
                nfcAvailable = false,
                nfcEnabled = false,
                requiresHyperOsSetup = true,
                batteryUnrestricted = false,
            ),
        )

        compose.onNodeWithText(str(R.string.session_permission_warning_nfc_title)).assertDoesNotExist()
        compose.onNodeWithText(str(R.string.session_permission_warning_hyperos_title)).assertIsDisplayed()
        compose.onNodeWithText(str(R.string.open_battery_settings)).performClick()

        assertEquals(1, openedBattery)
    }
}
