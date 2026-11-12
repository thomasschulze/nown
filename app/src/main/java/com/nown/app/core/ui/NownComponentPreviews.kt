package com.nown.app.core.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.nown.app.R

// Previews of the shared building blocks. Feature components keep their own
// previews next to their implementation.

@NownComponentPreviews
@Composable
private fun NownCardPreview() {
    NownPreviewSurface {
        NownCard(modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.app_detection_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.presence_guard_settings_desc), color = NownMuted)
            OutlinedButton(onClick = {}) {
                Text(stringResource(R.string.open_accessibility_settings))
            }
        }
        NownCard(
            modifier = Modifier.fillMaxWidth(),
            colors = NownCardDefaults.warningColors(),
        ) {
            Text(
                stringResource(R.string.session_permission_warning_nfc_title),
                style = MaterialTheme.typography.titleMedium,
                color = NownOrange,
            )
            Text(stringResource(R.string.session_permission_warning_nfc))
        }
    }
}

@NownComponentPreviews
@Composable
private fun NownBrandHeaderPreview() {
    NownPreviewSurface {
        NownBrandHeader(modifier = Modifier.fillMaxWidth())
        NownBrandHeader(
            modifier = Modifier.fillMaxWidth(),
            navigationIcon = {
                NownBackButton(onClick = {}, contentDescription = stringResource(R.string.back_button))
            },
        )
        NownBrandHeader(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = {}) {
                Icon(
                    painter = painterResource(R.drawable.ic_nown_settings),
                    contentDescription = stringResource(R.string.settings_button),
                    tint = NownInk,
                )
            }
        }
    }
}

@NownComponentPreviews
@Composable
private fun NownPrimaryButtonPreview() {
    NownPreviewSurface {
        NownPrimaryButton(
            text = stringResource(R.string.start_focus_fmt),
            onClick = {},
            modifier = Modifier.fillMaxWidth(),
        )
        NownPrimaryButton(
            text = stringResource(R.string.onboarding_puck_waiting),
            onClick = {},
            enabled = false,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
