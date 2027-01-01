package com.nown.app.data

import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The apps that can never be paused: Nown itself, a fixed list and what the
 * system names as essential ([systemQueries]).
 *
 * The user can change a default app at any time, and Android offers no signal that
 * covers every kind of default. The blocker asks on its main thread at every poll,
 * so it gets the last answer at once; an old answer is renewed on [refreshExecutor]
 * for a later poll. Only the first question in a process waits for the system.
 */
class ProtectedPackages(
    private val ownPackage: String,
    /** Each asks for one kind of app. Null or an exception means no answer, which keeps the query's last one. */
    private val systemQueries: List<() -> Set<String>?>,
    private val refreshExecutor: Executor,
    private val elapsedRealtime: () -> Long,
) {
    private class Answer(val perQuery: List<Set<String>>, val readAt: Long) {
        val packages = perQuery.flatten().toSet()
    }

    @Volatile
    private var lastAnswer: Answer? = null
    private val refreshing = AtomicBoolean(false)

    operator fun contains(packageName: String): Boolean =
        packageName == ownPackage || isKnownEssential(packageName) || packageName in systemAnswer().packages

    /** Asks the system now, on the calling thread. */
    fun refresh() {
        ask()
    }

    // Synchronized so that a slow, older answer never replaces a newer one.
    @Synchronized
    private fun ask(): Answer {
        val readAt = elapsedRealtime()
        val previous = lastAnswer?.perQuery
        val perQuery = systemQueries.mapIndexed { index, query ->
            runCatching(query).getOrNull() ?: previous?.get(index).orEmpty()
        }
        return Answer(perQuery, readAt).also { lastAnswer = it }
    }

    @Synchronized
    private fun firstAnswer(): Answer = lastAnswer ?: ask()

    private fun systemAnswer(): Answer {
        val answer = lastAnswer ?: return firstAnswer()
        if (elapsedRealtime() - answer.readAt >= REFRESH_AFTER_MS) refreshInBackground()
        return answer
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
        /** Limits the work while a paused app stays in front; not a blocking delay. */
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
