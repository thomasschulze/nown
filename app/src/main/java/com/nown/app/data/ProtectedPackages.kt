package com.nown.app.data

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The apps that can never be paused: Nown itself, a fixed list and what the
 * system names as essential ([readFromSystem]).
 *
 * The user can change a default app at any time, and Android does not tell other
 * apps. The blocker asks on its main thread at every poll, so it gets the last
 * answer at once; an old answer is renewed on [refreshExecutor] for the next poll.
 */
class ProtectedPackages(
    private val ownPackage: String,
    private val readFromSystem: () -> Set<String>,
    private val refreshExecutor: Executor,
    private val elapsedRealtime: () -> Long,
) {
    private class Answer(val packages: Set<String>, val readAt: Long)

    @Volatile
    private var lastAnswer: Answer? = null
    private val refreshing = AtomicBoolean(false)

    operator fun contains(packageName: String): Boolean =
        packageName == ownPackage || isKnownEssential(packageName) || packageName in systemPackages()

    /** Asks the system now, on the calling thread. Synchronized so that a slow, older answer never wins. */
    @Synchronized
    fun refresh(): Set<String> {
        val readAt = elapsedRealtime()
        return readFromSystem().also { lastAnswer = Answer(it, readAt) }
    }

    private fun systemPackages(): Set<String> {
        val answer = lastAnswer ?: return refresh()
        if (elapsedRealtime() - answer.readAt >= REFRESH_AFTER_MS) refreshInBackground()
        return answer.packages
    }

    private fun refreshInBackground() {
        if (!refreshing.compareAndSet(false, true)) return
        refreshExecutor.execute {
            try {
                refresh()
            } finally {
                refreshing.set(false)
            }
        }
    }

    companion object {
        /** Limits the work while a paused app stays in front; no blocking decision waits for it. */
        const val REFRESH_AFTER_MS = 5_000L

        /** The fallback for when the system names no app or another one. */
        private fun isKnownEssential(packageName: String): Boolean {
            val lowerName = packageName.lowercase()
            return packageName in ESSENTIAL_PACKAGES || "dialer" in lowerName || "telecom" in lowerName
        }

        private val ESSENTIAL_PACKAGES = setOf(
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.android.phone",
            "com.google.android.apps.messaging",
            "com.android.mms",
            "com.samsung.android.messaging",
            "com.google.android.apps.maps",
            "com.google.android.deskclock",
            "com.android.deskclock",
            "com.sec.android.app.clockpackage",
            "com.android.settings",
            "com.android.camera",
            "com.google.android.GoogleCamera",
            "com.sec.android.app.camera",
        )
    }
}
