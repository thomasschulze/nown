package com.nown.app.blocking.detector

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.nown.app.diagnostics.DeviceDiagnostics
import com.nown.app.core.util.isNownUsageAccessGranted

data class DetectedPackage(
    val packageName: String,
    val timestamp: Long,
)

class UsageStatsDetector(
    private val context: Context,
) {
    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun latestForeground(lookbackMs: Long): DetectedPackage? {
        if (!isNownUsageAccessGranted(context)) {
            DeviceDiagnostics.signal("usage.foreground", null)
            return null
        }
        val now = System.currentTimeMillis()
        val events = runCatching {
            usageStatsManager.queryEvents(now - lookbackMs, now + 1L)
        }.getOrNull() ?: return null.also { DeviceDiagnostics.signal("usage.foreground", null) }

        val event = UsageEvents.Event()
        var newest: DetectedPackage? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                val pkg = event.packageName
                if (!pkg.isNullOrBlank() && (newest == null || event.timeStamp >= newest.timestamp)) {
                    newest = DetectedPackage(pkg, event.timeStamp)
                }
            }
        }
        DeviceDiagnostics.signal("usage.foreground", newest?.packageName)
        return newest
    }
}
