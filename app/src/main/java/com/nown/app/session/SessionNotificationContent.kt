package com.nown.app.session

import com.nown.app.domain.model.SessionWarning

/**
 * What the ongoing session notification says, without UI text. The foreground
 * service turns it into strings; keeping the decision here makes it testable.
 */
sealed interface SessionNotificationContent {
    /** Everything is fine: show the remaining time and the reliability profile. */
    data class Running(val remaining: RemainingTime, val hyperOsProfile: Boolean) : SessionNotificationContent

    /**
     * Protection is degraded. Follows [com.nown.app.domain.model.ProtectionStatus.sessionWarning],
     * but merges the two detection permissions into one text.
     */
    data class ActionNeeded(val reason: Reason) : SessionNotificationContent

    enum class Reason {
        DETECTION,
        NFC,
        HYPEROS,
    }

    sealed interface RemainingTime {
        /** An hour or more: "h:mm h remaining". */
        data class Hours(val hours: Long, val minutes: Long) : RemainingTime

        /** Under an hour: "m:ss remaining". */
        data class Minutes(val minutes: Long, val seconds: Long) : RemainingTime
    }

    companion object {
        fun of(remainingMillis: Long, warning: SessionWarning?, hyperOsProfile: Boolean): SessionNotificationContent =
            when (warning) {
                SessionWarning.ACCESSIBILITY,
                SessionWarning.USAGE_ACCESS,
                -> ActionNeeded(Reason.DETECTION)

                SessionWarning.NFC_DISABLED -> ActionNeeded(Reason.NFC)

                SessionWarning.HYPEROS_BATTERY,
                SessionWarning.HYPEROS_AUTOSTART,
                -> ActionNeeded(Reason.HYPEROS)

                null -> Running(remainingTime(remainingMillis), hyperOsProfile)
            }

        private fun remainingTime(remainingMillis: Long): RemainingTime {
            val totalSeconds = remainingMillis.coerceAtLeast(0L) / MILLIS_PER_SECOND
            val minutes = totalSeconds / SECONDS_PER_MINUTE
            return if (minutes >= MINUTES_PER_HOUR) {
                RemainingTime.Hours(hours = minutes / MINUTES_PER_HOUR, minutes = minutes % MINUTES_PER_HOUR)
            } else {
                RemainingTime.Minutes(minutes = minutes, seconds = totalSeconds % SECONDS_PER_MINUTE)
            }
        }

        private const val MILLIS_PER_SECOND = 1_000L
        private const val SECONDS_PER_MINUTE = 60L
        private const val MINUTES_PER_HOUR = 60L
    }
}
