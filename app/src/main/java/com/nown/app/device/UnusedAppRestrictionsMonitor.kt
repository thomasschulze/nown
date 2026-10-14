package com.nown.app.device

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.UnusedAppRestrictionsConstants
import com.nown.app.diagnostics.DeviceDiagnostics
import com.nown.app.domain.model.UnusedAppRestrictionsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** On-demand setup check only. Never polls or persists an assumed permission. */
class UnusedAppRestrictionsMonitor(
    private val readStatus: ((UnusedAppRestrictionsState) -> Unit) -> Unit,
) {
    constructor(context: Context) : this({ onResult ->
        val appContext = context.applicationContext
        val future = PackageManagerCompat.getUnusedAppRestrictionsStatus(appContext)
        future.addListener(
            {
                onResult(
                    kotlin.runCatching {
                        val platformStatus = future.get()
                        fromPlatformStatus(platformStatus).also { result ->
                            DeviceDiagnostics.event(
                                "unused_app.result",
                                "platformStatus=$platformStatus state=$result",
                            )
                        }
                    }.getOrElse { error ->
                        DeviceDiagnostics.event("unused_app.query_failed", error.javaClass.simpleName)
                        UnusedAppRestrictionsState.ERROR
                    },
                )
            },
            ContextCompat.getMainExecutor(appContext),
        )
    })

    private val mutableState = MutableStateFlow(UnusedAppRestrictionsState.CHECKING)
    val state = mutableState.asStateFlow()
    private var generation = 0L

    // Called from Android's main thread; completion from the platform is also on main.
    fun refresh() {
        val request = ++generation
        mutableState.value = UnusedAppRestrictionsState.CHECKING
        var completed = false
        val complete: (UnusedAppRestrictionsState) -> Unit = { result ->
            if (!completed) {
                completed = true
                // An older backport response must not replace a newer resume check.
                if (request == generation) mutableState.value = result
            }
        }
        try {
            readStatus(complete)
        } catch (error: Exception) {
            DeviceDiagnostics.event("unused_app.query_failed", error.javaClass.simpleName)
            complete(UnusedAppRestrictionsState.ERROR)
        }
    }

    suspend fun freshState(): UnusedAppRestrictionsState {
        refresh()
        while (true) {
            // Await shared current state, not a callback from a superseded query.
            state.first { it != UnusedAppRestrictionsState.CHECKING }
            // Another refresh may have started while this coroutine was queued.
            // All callers and platform completions run on the main thread.
            val current = state.value
            if (current != UnusedAppRestrictionsState.CHECKING) return current
        }
    }

    companion object {
        fun fromPlatformStatus(status: Int): UnusedAppRestrictionsState = when (status) {
            UnusedAppRestrictionsConstants.DISABLED -> UnusedAppRestrictionsState.DISABLED
            UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE -> UnusedAppRestrictionsState.UNAVAILABLE
            UnusedAppRestrictionsConstants.API_30_BACKPORT,
            UnusedAppRestrictionsConstants.API_30,
            UnusedAppRestrictionsConstants.API_31 -> UnusedAppRestrictionsState.ENABLED
            else -> UnusedAppRestrictionsState.ERROR
        }
    }
}

