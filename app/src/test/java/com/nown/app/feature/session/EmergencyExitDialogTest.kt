package com.nown.app.feature.session

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import com.nown.app.core.ui.NownTheme
import com.nown.app.domain.model.FocusSession
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/**
 * The emergency exit ends a session without the puck, so it must stay deliberate:
 * a fixed wait before confirming, Cancel never ends the session, and a rotation
 * neither restarts nor skips the wait. EmergencyCountdownTest covers the rounding.
 */
class EmergencyExitDialogTest : ComposeUiTest() {
    private var emergencyExits = 0

    @Composable
    private fun Session() {
        ActiveSessionScreen(
            remainingMillis = 20 * 60_000L,
            session = FocusSession(startMillis = 0L, endMillis = 30 * 60_000L),
            selectedCount = 3,
            tagId = "A1B2",
            protection = protectionStatus(),
            onOpenAccessibilitySettings = {},
            onOpenUsageAccessSettings = {},
            onEmergencyExit = { emergencyExits++ },
        )
    }

    private fun openDialog() {
        compose.onNodeWithText(str(R.string.emergency_exit_link)).performClick()
        // The dialog takes its deadline when it first composes; let that happen
        // before any clock moves.
        compose.waitForIdle()
    }

    // The dialog reads the deadline from SystemClock.elapsedRealtime() and wakes up
    // through a coroutine delay, so both clocks have to move together.
    private fun advanceSeconds(seconds: Long) {
        ShadowSystemClock.advanceBy(Duration.ofSeconds(seconds))
        compose.mainClock.advanceTimeBy(seconds * 1_000)
    }

    private fun confirmButton() = compose.onNodeWithText(str(R.string.confirm_emergency_unlock))

    @Test
    fun `dialog opens locked with the full wait`() {
        setNownContent { Session() }
        openDialog()

        compose.onNodeWithText(str(R.string.emergency_exit_dialog_title)).assertIsDisplayed()
        compose.onNodeWithText(str(R.string.emergency_wait_timer, 60)).assertIsDisplayed()
        confirmButton().assertIsNotEnabled()
    }

    @Test
    fun `countdown runs down and confirm stays locked until the end`() {
        setNownContent { Session() }
        openDialog()

        advanceSeconds(45)
        compose.onNodeWithText(str(R.string.emergency_wait_timer, 15)).assertIsDisplayed()
        confirmButton().assertIsNotEnabled()

        advanceSeconds(14)
        compose.onNodeWithText(str(R.string.emergency_wait_timer, 1)).assertIsDisplayed()
        confirmButton().assertIsNotEnabled()
    }

    @Test
    fun `cancel closes the dialog without ending the session`() {
        setNownContent { Session() }
        openDialog()

        compose.onNodeWithText(str(R.string.cancel_button)).performClick()

        compose.onNodeWithText(str(R.string.emergency_exit_dialog_title)).assertDoesNotExist()
        assertEquals(0, emergencyExits)
    }

    @Test
    fun `confirm ends the session once the wait is over`() {
        setNownContent { Session() }
        openDialog()

        advanceSeconds(60)
        compose.onNodeWithText(str(R.string.emergency_unlocked_msg)).assertIsDisplayed()
        confirmButton().assertIsEnabled().performClick()

        assertEquals(1, emergencyExits)
        compose.onNodeWithText(str(R.string.emergency_exit_dialog_title)).assertDoesNotExist()
    }

    @Test
    fun `rotation keeps the dialog open and the remaining wait`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent { NownTheme { Session() } }
        openDialog()
        advanceSeconds(20)

        restoration.emulateSavedInstanceStateRestore()

        compose.onNodeWithText(str(R.string.emergency_wait_timer, 40)).assertIsDisplayed()
        confirmButton().assertIsNotEnabled()
        assertEquals(0, emergencyExits)
    }
}
