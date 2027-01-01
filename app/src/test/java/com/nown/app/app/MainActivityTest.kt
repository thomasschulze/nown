package com.nown.app.app

import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.ContextThemeWrapper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.nown.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1200dp")
class MainActivityTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun `the first screen shows without a wait, also after recreation`() {
        // With a stopped clock, a splash that waits would stay on screen.
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText(str(R.string.onboarding_intro_action)).assertIsDisplayed()

        compose.activityRule.scenario.recreate()
        compose.mainClock.advanceTimeByFrame()

        compose.onNodeWithText(str(R.string.onboarding_intro_action)).assertIsDisplayed()
    }

    @Test
    @Config(sdk = [30])
    fun `before Android 12 the logo shows while starting and not behind the UI`() = assertStartingLogoReplaced()

    @Test
    @Config(sdk = [30], qualifiers = "+night")
    fun `before Android 12 the logo also shows in dark mode`() = assertStartingLogoReplaced()

    @Test
    fun `the system splash screen is styled in light mode`() = assertSplashScreenStyled()

    @Test
    @Config(qualifiers = "+night")
    fun `the system splash screen is styled in dark mode`() = assertSplashScreenStyled()

    @Test
    fun `a phone without the settings pages shows a message instead of crashing`() {
        // Makes startActivity throw ActivityNotFoundException like a real device.
        shadowOf(compose.activity.application).checkActivities(true)

        compose.onNodeWithText(str(R.string.onboarding_intro_action)).performClick()
        // Robolectric has no NFC, so the puck step only continues to Presence Guard.
        compose.onNodeWithText(str(R.string.onboarding_continue)).performClick()
        compose.onNodeWithText(str(R.string.onboarding_guard_action)).performClick()

        assertEquals(str(R.string.toast_settings_page_unavailable), ShadowToast.getTextOfLatestToast())
    }

    private fun assertStartingLogoReplaced() {
        assertEquals(R.drawable.splash_window, startingTheme().themeResource(android.R.attr.windowBackground))

        val background = compose.activity.window.decorView.background
        assertTrue("$background", background is ColorDrawable)
        assertEquals(compose.activity.getColor(R.color.ic_launcher_background), (background as ColorDrawable).color)
    }

    private fun assertSplashScreenStyled() {
        val starting = startingTheme()

        assertEquals(
            R.color.ic_launcher_background,
            starting.themeResource(android.R.attr.windowSplashScreenBackground),
        )
        assertEquals(
            R.drawable.ic_launcher_foreground,
            starting.themeResource(android.R.attr.windowSplashScreenAnimatedIcon),
        )
    }

    /** The theme the manifest gives MainActivity, which Android uses before the activity runs. */
    private fun startingTheme(): Context {
        val activity = compose.activity
        val theme = activity.packageManager.getActivityInfo(activity.componentName, 0).themeResource
        return ContextThemeWrapper(activity.applicationContext, theme)
    }

    private fun Context.themeResource(attribute: Int): Int =
        TypedValue().also { theme.resolveAttribute(attribute, it, true) }.resourceId

    private fun str(id: Int): String = compose.activity.getString(id)
}
