package com.nown.app.feature.dashboard

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import com.nown.app.domain.model.FocusStats
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.testing.ComposeUiTest
import com.nown.app.testing.protectionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class DashboardScreenTest : ComposeUiTest() {
    private var started = 0
    private var openedSettings = 0
    private var choseApps = 0
    private var duration: Int? = null
    private val presets = listOf(
        R.string.preset_15_min,
        R.string.preset_45_min,
        R.string.preset_1_hour,
        R.string.preset_2_hours,
        R.string.preset_8_hours,
    )

    private fun showDashboard(protection: ProtectionStatus = protectionStatus(), minutes: Int = 60) = setNownContent {
        DashboardScreen(
            state = DashboardUiState(
                durationMinutes = minutes,
                selectedCount = 2,
                protection = protection,
                tagDisplayId = null,
                stats = FocusStats(sessions = 4, totalFocusMillis = 3 * 60 * 60_000L, blockedAttempts = 7),
                appVersion = "1.18",
            ),
            onOpenSettings = { openedSettings++ },
            onDurationChange = { duration = it },
            onChooseApps = { choseApps++ },
            onStartFocus = { started++ },
        )
    }

    @Test
    fun `start, settings and app picker actions reach their callbacks`() {
        showDashboard()

        compose.onNodeWithText(str(R.string.start_focus_fmt)).performClick()
        compose.onNodeWithContentDescription(str(R.string.settings_button)).performClick()
        compose.onNodeWithText(str(R.string.choose_apps_button)).performClick()

        assertEquals(1, started)
        assertEquals(1, openedSettings)
        assertEquals(1, choseApps)
    }

    @Test
    fun `duration preset reports its minutes`() {
        showDashboard()

        compose.onNodeWithText(str(R.string.preset_15_min)).performClick()

        assertEquals(15, duration)
    }

    @Test
    fun `only the chosen preset is announced as selected`() {
        showDashboard(minutes = 45)

        presets.filter { it != R.string.preset_45_min }
            .forEach { compose.onNodeWithText(str(it)).assertIsNotSelected() }
        compose.onNodeWithText(str(R.string.preset_45_min)).assertIsSelected()
    }

    @Test
    fun `a custom time selects no preset`() {
        showDashboard(minutes = 50)

        presets.forEach { compose.onNodeWithText(str(it)).assertIsNotSelected() }
    }

    @Test
    fun `status rows show ready when protected and action needed for missing permissions`() {
        showDashboard()
        compose.onAllNodesWithText(str(R.string.detection_ready)).assertCountEquals(2)
        compose.onAllNodesWithText(str(R.string.action_needed)).assertCountEquals(0)
    }

    @Test
    fun `missing usage access marks only the permissions row`() {
        showDashboard(protectionStatus(usageAccessGranted = false))

        compose.onAllNodesWithText(str(R.string.action_needed)).assertCountEquals(1)
        compose.onAllNodesWithText(str(R.string.detection_ready)).assertCountEquals(1)
    }
}
