package com.nown.app.domain.model

import kotlin.math.min

/**
 * A focus session from its start to its planned end, in wall-clock millis.
 *
 * Holds the session rules, so persistence and the lifecycle coordinator only
 * store and sequence sessions.
 */
data class FocusSession(val startMillis: Long, val endMillis: Long) {
    val durationMillis: Long get() = (endMillis - startMillis).coerceAtLeast(1L)

    fun isActiveAt(nowMillis: Long): Boolean = nowMillis < endMillis

    fun remainingMillisAt(nowMillis: Long): Long = (endMillis - nowMillis).coerceAtLeast(0L)

    /**
     * Focus time up to [nowMillis]. Never more than the planned duration and
     * never negative, also when the wall clock jumped backwards meanwhile.
     */
    fun focusedMillisAt(nowMillis: Long): Long = (min(nowMillis, endMillis) - startMillis).coerceAtLeast(0L)

    /**
     * Time until the remaining whole seconds change, so a countdown ticks exactly
     * when the value it shows changes instead of on its own one-second phase.
     * Countdowns show the remaining time rounded down (`millis / 1000`), so the
     * value changes 1 ms after each full second. Once the session has ended, a
     * full second.
     */
    fun millisUntilNextSecondAt(nowMillis: Long): Long {
        val remaining = endMillis - nowMillis
        return if (remaining > 0) remaining % MILLIS_PER_SECOND + 1 else MILLIS_PER_SECOND
    }

    companion object {
        const val MIN_DURATION_MINUTES = 1
        const val MAX_DURATION_MINUTES = 7 * 24 * 60

        fun start(nowMillis: Long, durationMinutes: Int): FocusSession {
            val minutes = durationMinutes.coerceIn(MIN_DURATION_MINUTES, MAX_DURATION_MINUTES)
            return FocusSession(startMillis = nowMillis, endMillis = nowMillis + minutes * MILLIS_PER_MINUTE)
        }

        /**
         * The session described by persisted values, or null without an end.
         * A missing or inconsistent start (written by an older version, or lost)
         * is rebuilt from [fallbackDurationMinutes], because the end alone
         * decides whether apps stay paused.
         */
        fun restore(startMillis: Long, endMillis: Long, fallbackDurationMinutes: Int): FocusSession? {
            if (endMillis <= 0L) return null
            val start = if (startMillis in 1..<endMillis) {
                startMillis
            } else {
                endMillis - fallbackDurationMinutes.coerceAtLeast(MIN_DURATION_MINUTES) * MILLIS_PER_MINUTE
            }
            return FocusSession(start, endMillis)
        }

        private const val MILLIS_PER_SECOND = 1_000L
        private const val MILLIS_PER_MINUTE = 60_000L
    }
}
