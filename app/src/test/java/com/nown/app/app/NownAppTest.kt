package com.nown.app.app

import androidx.compose.runtime.mutableIntStateOf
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
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.NownAppHarness
import java.util.concurrent.CountDownLatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** The start flow through NownApp and its controller: dashboard, confirmation, session or rerouting. */
class NownAppTest : ComposeUiTest() {
    private val harness = NownAppHarness()
    private val refresh = mutableIntStateOf(0)
    private var enrollmentCancels = 0

    @Before
    fun setUp() {
        harness.controller.completeOnboarding()
        harness.controller.setSelectedPackages(setOf("com.example.chat"))
        setNownContent {
            NownApp(
                controller = harness.controller,
                refresh = refresh.intValue,
                enrolling = false,
                enrollmentMessage = null,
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
                onRefresh = { refresh.intValue++ },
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

    private fun confirmStart() {
        // The dashboard button behind the dialog has the same text.
        compose.onNode(hasText(str(R.string.start_session_confirm_action)) and hasAnyAncestor(isDialog()))
            .performClick()
    }
}
