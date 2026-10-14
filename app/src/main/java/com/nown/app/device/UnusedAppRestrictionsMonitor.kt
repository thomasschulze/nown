package com.nown.app.device

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.UnusedAppRestrictionsConstants
import com.nown.app.domain.model.UnusedAppRestrictionsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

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
                    runCatching { fromPlatformStatus(future.get()) }
                        .getOrDefault(UnusedAppRestrictionsState.ERROR),
                )
            },
            ContextCompat.getMainExecutor(appContext),
        )
    })

    private val mutableState = MutableStateFlow(UnusedAppRestrictionsState.CHECKING)
    val state = mutableState.asStateFlow()
    private var generation = 0L

    // Called from Android's main thread; completion from the platform is also on main.
    fun refresh(onResult: (UnusedAppRestrictionsState) -> Unit = {}) {
        val request = ++generation
        mutableState.value = UnusedAppRestrictionsState.CHECKING
        var completed = false
        val complete: (UnusedAppRestrictionsState) -> Unit = { result ->
            if (!completed) {
                completed = true
                // An older backport response must not replace a newer resume check.
                val isCurrent = request == generation
                if (isCurrent) mutableState.value = result
                onResult(if (isCurrent) result else UnusedAppRestrictionsState.CHECKING)
            }
        }
        try {
            readStatus(complete)
        } catch (_: Exception) {
            complete(UnusedAppRestrictionsState.ERROR)
        }
    }

    suspend fun freshState(): UnusedAppRestrictionsState {
        val result = suspendCancellableCoroutine<UnusedAppRestrictionsState> { continuation ->
            refresh { result ->
                if (continuation.isActive) continuation.resume(result)
            }
        }
        return if (result == UnusedAppRestrictionsState.CHECKING) {
            state.first { it != UnusedAppRestrictionsState.CHECKING }
        } else {
            result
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

