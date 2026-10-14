package com.nown.app.feature.onboarding

import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.nown.app.R
import com.nown.app.core.ui.NownOrange
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.feature.dashboard.SetupStatusCard

fun unusedAppRestrictionsStatusText(state: UnusedAppRestrictionsState): Int = when (state) {
    UnusedAppRestrictionsState.CHECKING -> R.string.unused_app_checking
    UnusedAppRestrictionsState.SYSTEM_EXEMPT -> R.string.unused_app_system_exempt
    UnusedAppRestrictionsState.DISABLED -> R.string.unused_app_ready
    UnusedAppRestrictionsState.UNAVAILABLE -> R.string.unused_app_unavailable
    UnusedAppRestrictionsState.ENABLED -> R.string.unused_app_enabled
    UnusedAppRestrictionsState.ERROR -> R.string.unused_app_error
}

@Composable
fun UnusedAppRestrictionsCard(
    state: UnusedAppRestrictionsState,
    onOpenSettings: () -> Unit,
    onRetry: () -> Unit,
) {
    if (state == UnusedAppRestrictionsState.UNAVAILABLE) return
    SetupStatusCard(
        title = stringResource(R.string.unused_app_title),
        status = stringResource(unusedAppRestrictionsStatusText(state)),
        good = state.isReady,
        supporting = stringResource(if (state == UnusedAppRestrictionsState.SYSTEM_EXEMPT) R.string.unused_app_exempt_body else R.string.unused_app_body),
    ) {
        Button(
            onClick = if (state == UnusedAppRestrictionsState.ERROR) onRetry else onOpenSettings,
            enabled = state != UnusedAppRestrictionsState.CHECKING,
            colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
        ) {
            Text(stringResource(if (state == UnusedAppRestrictionsState.ERROR) R.string.unused_app_retry else R.string.unused_app_open_settings))
        }
    }
}

