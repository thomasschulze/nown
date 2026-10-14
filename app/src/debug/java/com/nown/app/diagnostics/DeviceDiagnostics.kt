package com.nown.app.diagnostics

import android.os.SystemClock
import android.util.Log

/** Local Logcat only. No files, network, UI, or additional foreground queries. */
object DeviceDiagnostics {
    private const val TAG = "NownDiagnostics"
    private val signals = DiagnosticSignals()

    fun signal(source: String, packageName: String?) {
        if (signals.changed(source, packageName)) {
            event(source, packageName ?: "<none>")
        }
    }

    fun event(name: String, detail: String) {
        // Diagnostics must not interrupt session or overlay operations.
        runCatching {
            Log.d(TAG, "elapsedMs=${SystemClock.elapsedRealtime()} event=$name $detail")
        }
    }
}

/** Retains only the latest value per fixed signal source, never an event history. */
internal class DiagnosticSignals {
    private val latest = mutableMapOf<String, String?>()

    @Synchronized
    fun changed(source: String, value: String?): Boolean {
        if (latest.containsKey(source) && latest[source] == value) return false
        latest[source] = value
        return true
    }
}
