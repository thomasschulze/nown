package com.nown.app.core.ui

import android.content.res.Resources
import com.nown.app.R

// Durations as user-facing text. The arithmetic stays here; the wording and the
// unit symbols come from strings.xml, so they can be translated. Extensions on
// Resources so Compose (LocalResources.current) and native Views share them.

/** A duration chosen in whole minutes: "45 min", "2 h", "1h 30m". */
fun Resources.minutesText(minutes: Int): String = when {
    minutes < MINUTES_PER_HOUR -> getString(R.string.duration_minutes_fmt, minutes)
    minutes % MINUTES_PER_HOUR == 0 -> getString(R.string.duration_hours_fmt, minutes / MINUTES_PER_HOUR)
    else -> getString(R.string.duration_hours_minutes_fmt, minutes / MINUTES_PER_HOUR, minutes % MINUTES_PER_HOUR)
}

/** Total focus time, compact for the dashboard: "45m", "1.5h", "12h". */
fun Resources.focusTotalText(millis: Long): String {
    val totalMinutes = millis / MILLIS_PER_MINUTE
    return when {
        totalMinutes < MINUTES_PER_HOUR -> getString(R.string.focus_total_minutes_fmt, totalMinutes)
        totalMinutes < SHOW_TENTHS_BELOW_MINUTES -> getString(R.string.focus_total_tenths_fmt, totalMinutes / 60.0)
        else -> getString(R.string.focus_total_hours_fmt, totalMinutes / MINUTES_PER_HOUR)
    }
}

/** Remaining time as a clock, rounded down to the second: "04:59", "01:00:00", "6d 23:59:59". */
fun Resources.clockText(millis: Long): String {
    val totalSeconds = (millis / MILLIS_PER_SECOND).coerceAtLeast(0L)
    val days = totalSeconds / SECONDS_PER_DAY
    val hours = (totalSeconds % SECONDS_PER_DAY) / SECONDS_PER_HOUR
    val minutes = (totalSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return when {
        days > 0 -> getString(R.string.clock_days_fmt, days, hours, minutes, seconds)
        hours > 0 -> getString(R.string.clock_hours_fmt, hours, minutes, seconds)
        else -> getString(R.string.clock_minutes_fmt, minutes, seconds)
    }
}

private const val MINUTES_PER_HOUR = 60
private const val SHOW_TENTHS_BELOW_MINUTES = 600L
private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_MINUTE = 60_000L
private const val SECONDS_PER_MINUTE = 60L
private const val SECONDS_PER_HOUR = 3_600L
private const val SECONDS_PER_DAY = 86_400L
