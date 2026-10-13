package com.nown.app.core.util

fun formatDuration(millis: Long): String {
    val totalSeconds = (millis / 1_000L).coerceAtLeast(0L)
    val days = totalSeconds / 86_400L
    val hours = (totalSeconds % 86_400L) / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return when {
        days > 0 -> "%dd %02d:%02d:%02d".format(days, hours, minutes, seconds)
        hours > 0 -> "%02d:%02d:%02d".format(hours, minutes, seconds)
        else -> "%02d:%02d".format(minutes, seconds)
    }
}

fun formatMinutes(minutes: Int): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0 -> "${minutes / 60} h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

fun formatFocusTotal(millis: Long): String {
    val totalMinutes = millis / 60_000L
    return when {
        totalMinutes < 60 -> "${totalMinutes}m"
        totalMinutes < 600 -> "%.1fh".format(totalMinutes / 60.0)
        else -> "${totalMinutes / 60}h"
    }
}
