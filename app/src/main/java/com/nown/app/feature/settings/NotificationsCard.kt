package com.nown.app.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.nown.app.R
import com.nown.app.core.ui.NownComponentPreviews
import com.nown.app.core.ui.NownPreviewSurface

/**
 * Optional notification setting. The button always opens Android's notification
 * settings for Nown: after a denial Android often stops showing the permission
 * dialog, while the settings page works on every version and on HyperOS.
 */
@Composable
fun NotificationsCard(
    notificationsAllowed: Boolean,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SetupStatusCard(
        title = stringResource(R.string.notifications_title),
        status = stringResource(
            if (notificationsAllowed) R.string.permission_enabled else R.string.notifications_status_off,
        ),
        good = notificationsAllowed,
        supporting = stringResource(R.string.notifications_body),
        modifier = modifier,
    ) {
        OutlinedButton(onClick = onOpenSettings) {
            Text(stringResource(R.string.notifications_open_settings))
        }
    }
}

@NownComponentPreviews
@Composable
private fun NotificationsCardPreview() {
    NownPreviewSurface {
        NotificationsCard(notificationsAllowed = true, onOpenSettings = {}, modifier = Modifier.fillMaxWidth())
        NotificationsCard(notificationsAllowed = false, onOpenSettings = {}, modifier = Modifier.fillMaxWidth())
    }
}
