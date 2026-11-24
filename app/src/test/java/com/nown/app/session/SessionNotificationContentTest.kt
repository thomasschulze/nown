package com.nown.app.session

import com.nown.app.domain.model.SessionWarning
import com.nown.app.session.SessionNotificationContent.ActionNeeded
import com.nown.app.session.SessionNotificationContent.Reason
import com.nown.app.session.SessionNotificationContent.RemainingTime
import com.nown.app.session.SessionNotificationContent.Running
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionNotificationContentTest {
    @Test
    fun `under an hour shows minutes and seconds`() {
        assertEquals(
            Running(RemainingTime.Minutes(minutes = 12, seconds = 5), hyperOsProfile = false),
            SessionNotificationContent.of(12 * MINUTE + 5 * SECOND, warning = null, hyperOsProfile = false),
        )
        assertEquals(
            RemainingTime.Minutes(minutes = 59, seconds = 59),
            running(60 * MINUTE - 1).remaining,
        )
    }

    @Test
    fun `an hour or more shows hours and minutes, dropping seconds`() {
        assertEquals(RemainingTime.Hours(hours = 1, minutes = 0), running(60 * MINUTE).remaining)
        assertEquals(RemainingTime.Hours(hours = 2, minutes = 5), running(125 * MINUTE + 59 * SECOND).remaining)
        assertEquals(RemainingTime.Hours(hours = 168, minutes = 0), running(7 * 24 * 60 * MINUTE).remaining)
    }

    @Test
    fun `partial seconds round down and nothing goes below zero`() {
        assertEquals(RemainingTime.Minutes(minutes = 0, seconds = 0), running(999).remaining)
        assertEquals(RemainingTime.Minutes(minutes = 0, seconds = 0), running(0).remaining)
        assertEquals(RemainingTime.Minutes(minutes = 0, seconds = 0), running(-5 * SECOND).remaining)
    }

    @Test
    fun `the reliability profile is passed through`() {
        assertEquals(
            true,
            (SessionNotificationContent.of(MINUTE, null, hyperOsProfile = true) as Running).hyperOsProfile,
        )
    }

    @Test
    fun `both detection permissions share one action text`() {
        assertEquals(ActionNeeded(Reason.DETECTION), actionFor(SessionWarning.ACCESSIBILITY))
        assertEquals(ActionNeeded(Reason.DETECTION), actionFor(SessionWarning.USAGE_ACCESS))
    }

    @Test
    fun `NFC and both HyperOS requirements map to their own texts`() {
        assertEquals(ActionNeeded(Reason.NFC), actionFor(SessionWarning.NFC_DISABLED))
        assertEquals(ActionNeeded(Reason.HYPEROS), actionFor(SessionWarning.HYPEROS_BATTERY))
        assertEquals(ActionNeeded(Reason.HYPEROS), actionFor(SessionWarning.HYPEROS_AUTOSTART))
    }

    private fun running(remainingMillis: Long) =
        SessionNotificationContent.of(remainingMillis, warning = null, hyperOsProfile = false) as Running

    private fun actionFor(warning: SessionWarning) =
        SessionNotificationContent.of(30 * MINUTE, warning, hyperOsProfile = true)

    private companion object {
        const val SECOND = 1_000L
        const val MINUTE = 60 * SECOND
    }
}
