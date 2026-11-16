package com.nown.app.core.ui

import android.content.res.Resources
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Durations from the app's real string resources. The expectations are the texts
 * the old hard-coded formatters produced, so moving the wording into
 * `strings.xml` changed nothing visible.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "en-rUS")
class DurationTextTest {
    private val resources: Resources get() = RuntimeEnvironment.getApplication().resources

    @Test
    fun `minutes below an hour, whole hours and mixed durations`() {
        assertEquals("1 min", resources.minutesText(1))
        assertEquals("45 min", resources.minutesText(45))
        assertEquals("59 min", resources.minutesText(59))
        assertEquals("1 h", resources.minutesText(60))
        assertEquals("1h 30m", resources.minutesText(90))
        assertEquals("2 h", resources.minutesText(120))
        assertEquals("168 h", resources.minutesText(7 * 24 * 60))
    }

    @Test
    fun `focus total in minutes, tenths of an hour and whole hours`() {
        assertEquals("0m", resources.focusTotalText(0))
        assertEquals("59m", resources.focusTotalText(59 * MINUTE))
        assertEquals("1.0h", resources.focusTotalText(60 * MINUTE))
        assertEquals("1.5h", resources.focusTotalText(90 * MINUTE))
        // Rounds to one decimal: just under ten hours already reads 10.0h.
        assertEquals("10.0h", resources.focusTotalText(599 * MINUTE))
        assertEquals("10h", resources.focusTotalText(600 * MINUTE))
        assertEquals("125h", resources.focusTotalText(125 * 60 * MINUTE))
    }

    @Test
    fun `remaining time as a clock, with days for long sessions`() {
        assertEquals("00:00", resources.clockText(0))
        assertEquals("00:00", resources.clockText(-5_000))
        assertEquals("00:59", resources.clockText(59_999))
        assertEquals("59:59", resources.clockText(60 * MINUTE - 1))
        assertEquals("01:00:00", resources.clockText(60 * MINUTE))
        assertEquals("23:59:59", resources.clockText(DAY - 1))
        assertEquals("1d 00:00:00", resources.clockText(DAY))
        assertEquals("6d 23:59:59", resources.clockText(7 * DAY - 1))
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun `the decimal separator follows the app language`() {
        assertEquals("1,5h", resources.focusTotalText(90 * MINUTE))
    }

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 24 * 60 * MINUTE
    }
}
