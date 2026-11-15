package com.nown.app.feature.settings

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import com.nown.app.R
import com.nown.app.core.ui.NownComponentPreviews
import com.nown.app.core.ui.NownPreviewSurface
import com.nown.app.domain.model.UnusedAppRestrictionsState

private fun unusedAppRestrictionsStatusText(state: UnusedAppRestrictionsState): Int = when (state) {
    UnusedAppRestrictionsState.CHECKING -> R.string.unused_app_checking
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
    modifier: Modifier = Modifier,
) {
    if (state == UnusedAppRestrictionsState.UNAVAILABLE) return
    SetupStatusCard(
        title = stringResource(R.string.unused_app_title),
        status = stringResource(unusedAppRestrictionsStatusText(state)),
        good = state == UnusedAppRestrictionsState.DISABLED,
        supporting = stringResource(R.string.unused_app_body),
        modifier = modifier,
    ) {
        Button(
            onClick = if (state == UnusedAppRestrictionsState.ERROR) onRetry else onOpenSettings,
            enabled = state != UnusedAppRestrictionsState.CHECKING,
        ) {
            Text(
                stringResource(
                    if (state ==
                        UnusedAppRestrictionsState.ERROR
                    ) {
                        R.string.unused_app_retry
                    } else {
                        R.string.unused_app_open_settings
                    },
                ),
            )
        }
    }
}

private class UnusedAppRestrictionsStatePreviewProvider : PreviewParameterProvider<UnusedAppRestrictionsState> {
    // UNAVAILABLE renders nothing and is left out.
    override val values = UnusedAppRestrictionsState.entries
        .filter { it != UnusedAppRestrictionsState.UNAVAILABLE }
        .asSequence()
}

@NownComponentPreviews
@Composable
private fun UnusedAppRestrictionsCardPreview(
    @PreviewParameter(UnusedAppRestrictionsStatePreviewProvider::class) state: UnusedAppRestrictionsState,
) {
    NownPreviewSurface {
        UnusedAppRestrictionsCard(state = state, onOpenSettings = {}, onRetry = {})
    }
}
