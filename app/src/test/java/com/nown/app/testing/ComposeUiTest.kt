package com.nown.app.testing

import androidx.activity.ComponentActivity
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.nown.app.core.ui.NownTheme
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Base for Compose UI tests that run on the JVM with Robolectric. A tall phone
 * screen keeps every item of the scrolling screens composed, so tests can click
 * them without scrolling.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h1200dp")
abstract class ComposeUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    protected fun str(@StringRes id: Int, vararg args: Any): String =
        compose.activity.getString(id, *args)

    protected fun plural(@PluralsRes id: Int, count: Int): String =
        compose.activity.resources.getQuantityString(id, count, count)

    protected fun setNownContent(content: @Composable () -> Unit) {
        compose.setContent { NownTheme { content() } }
    }
}
