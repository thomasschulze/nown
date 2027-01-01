package com.nown.app.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import com.nown.app.domain.model.LaunchableApp
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.nfc.EnrollResult
import com.nown.app.nfc.EnrollmentStatus
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.NownAppHarness
import com.nown.app.testing.protectionStatus
import java.util.concurrent.CountDownLatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The start flow through NownApp and its controller: dashboard, confirmation, session or rerouting. */
class NownAppTest : ComposeUiTest() {
    private val harness = NownAppHarness()
    private val enrollment = mutableStateOf<EnrollmentStatus>(EnrollmentStatus.Idle)
    private var enrollmentCancels = 0

    @Before
    fun setUp() {
        harness.controller.completeOnboarding()
        harness.controller.setSelectedPackages(setOf("com.example.chat"))
        setNownContent {
            NownApp(
                controller = harness.controller,
                enrollment = enrollment.value,
                pendingUiAction = null,
                onPendingUiActionConsume = {},
                onEnrollTag = {},
                onCancelEnrollment = { enrollmentCancels++ },
                onOpenUnusedAppSettings = {},
                onOpenNotificationSettings = {},
                onOpenNfcSettings = {},
                onOpenAccessibilitySettings = {},
                onOpenUsageAccessSettings = {},
                onOpenAppSettings = {},
                onOpenAutostartSettings = {},
            )
        }
    }

    @Test
    fun `confirming the start shows the running session`() {
        compose.onNodeWithText(str(R.string.start_focus_fmt)).performClick()
        compose.onNodeWithText(str(R.string.start_presence_title)).assertExists()

        confirmStart()

        compose.onNodeWithText(str(R.string.focus_locked_in)).assertExists()
        assertTrue(harness.controller.isSessionActive())
        assertEquals(1, enrollmentCancels)
    }

    @Test
    fun `a prerequisite lost while the confirmation is open reroutes instead of starting`() {
        compose.onNodeWithText(str(R.string.start_focus_fmt)).performClick()
        harness.startDestination = StartSessionDestination.ONBOARDING_GUARD

        confirmStart()

        compose.onNodeWithText(str(R.string.onboarding_guard_title)).assertExists()
        assertFalse(harness.controller.isSessionActive())
        assertEquals(0, enrollmentCancels)
    }

    @Test
    fun `a session finished outside the UI leaves the session screen`() {
        compose.onNodeWithText(str(R.string.start_focus_fmt)).performClick()
        confirmStart()
        compose.onNodeWithText(str(R.string.focus_locked_in)).assertExists()

        // A puck tap or the service's expiry check, while Nown stays open.
        harness.coordinator.finish()

        compose.onNodeWithText(str(R.string.focus_locked_in)).assertDoesNotExist()
        compose.onNodeWithText(str(R.string.start_focus_fmt)).assertExists()
    }

    @Test
    fun `blocked attempts recorded by the blocker show on the dashboard`() {
        compose.onNodeWithText("7").assertDoesNotExist()

        repeat(7) { harness.stats.incrementBlockedAttempt() }

        compose.onNodeWithText("7").assertExists()
    }

    @Test
    fun `a system change shows after a system refresh`() {
        // NFC switched off in the system: Nown is not told until it refreshes.
        harness.protection = protectionStatus(nfcEnabled = false)
        compose.onNodeWithText(str(R.string.nfc_disabled)).assertDoesNotExist()

        harness.controller.refreshSystem()

        compose.onNodeWithText(str(R.string.nfc_disabled)).assertExists()
    }

    @Test
    fun `the app list stays visible when the picker is opened again`() {
        harness.apps = listOf(LaunchableApp(label = "Chat", packageName = "com.example.chat"))
        compose.onNodeWithText(str(R.string.choose_apps_button)).performClick()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("Chat").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription(str(R.string.done_button)).performClick()

        // Hold the reload back: the list must already be there, not a spinner.
        val gate = CountDownLatch(1)
        harness.appLoadGate = gate
        compose.onNodeWithText(str(R.string.choose_apps_button)).performClick()

        compose.onNodeWithText("Chat").assertExists()
        gate.countDown()
        compose.waitUntil(5_000) { harness.appLoads == 2 }
    }

    @Test
    fun `every pairing state shows its text in Settings`() {
        compose.onNodeWithContentDescription(str(R.string.settings_button)).performClick()
        val expected = listOf(
            EnrollmentStatus.NoNfcHardware to str(R.string.msg_no_nfc_hardware),
            EnrollmentStatus.NfcOff to str(R.string.msg_turn_on_nfc),
            EnrollmentStatus.Waiting to str(R.string.msg_hold_nfc_puck),
            EnrollmentStatus.Finished(EnrollResult.Success("NW-1A2B-3C4D")) to
                str(R.string.msg_puck_connected_success, "NW-1A2B-3C4D"),
            EnrollmentStatus.Finished(EnrollResult.WriteProtected) to str(R.string.msg_nfc_write_protected),
            EnrollmentStatus.Finished(EnrollResult.InsufficientStorage) to str(R.string.msg_nfc_insufficient_storage),
            EnrollmentStatus.Finished(EnrollResult.NotSupported) to str(R.string.msg_nfc_not_supported),
            EnrollmentStatus.Finished(EnrollResult.Failed("Tag lost")) to
                str(R.string.msg_puck_write_failed, "Tag lost"),
        )

        for ((status, text) in expected) {
            enrollment.value = status
            compose.onNodeWithText(text).assertExists()
        }

        enrollment.value = EnrollmentStatus.Idle
        expected.forEach { (_, text) -> compose.onNodeWithText(text).assertDoesNotExist() }
    }

    private fun confirmStart() {
        // The dashboard button behind the dialog has the same text.
        compose.onNode(hasText(str(R.string.start_session_confirm_action)) and hasAnyAncestor(isDialog()))
            .performClick()
    }
}
