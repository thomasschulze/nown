package com.nown.app.feature.session

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.nown.app.R
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownBrandHeader
import com.nown.app.core.ui.NownCard
import com.nown.app.core.ui.NownCardDefaults
import com.nown.app.core.ui.NownComponentPreviews
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownPreviewSurface
import com.nown.app.core.ui.NownSpacing
import com.nown.app.core.ui.NownSuccess
import com.nown.app.core.ui.view.SessionTimeProgressView
import com.nown.app.domain.model.FocusSession
import kotlinx.coroutines.delay

@Composable
fun ActiveSessionScreen(
    remainingMillis: Long,
    session: FocusSession,
    selectedCount: Int,
    tagId: String?,
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    nfcAvailable: Boolean = true,
    nfcEnabled: Boolean = true,
    isXiaomiFamily: Boolean = false,
    isIgnoringBattery: Boolean = true,
    hyperOsAutostartConfirmed: Boolean = false,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenNfcSettings: () -> Unit = {},
    onOpenAppSettings: () -> Unit = {},
    onOpenAutostartSettings: () -> Unit = {},
    onEmergencyExit: () -> Unit,
) {
    // Saveable so a rotation or other configuration change keeps the dialog open.
    var showEmergencyDialog by rememberSaveable { mutableStateOf(false) }
    val warning = sessionWarning(
        accessibilityEnabled = accessibilityEnabled,
        usageAccessGranted = usageAccessGranted,
        nfcAvailable = nfcAvailable,
        nfcEnabled = nfcEnabled,
        isXiaomiFamily = isXiaomiFamily,
        isIgnoringBattery = isIgnoringBattery,
        hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
    )

    if (showEmergencyDialog) {
        EmergencyExitDialog(
            onConfirm = {
                showEmergencyDialog = false
                onEmergencyExit()
            },
            onDismiss = { showEmergencyDialog = false },
        )
    }

    Scaffold(containerColor = NownBackground) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            NownBrandHeader(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(28.dp))
            Text(
                stringResource(R.string.focus_locked_in),
                style = MaterialTheme.typography.headlineLarge,
                color = NownInk,
            )
            Spacer(Modifier.height(NownSpacing.HeadingToBody))
            Text(
                stringResource(R.string.apps_unavailable_desc, selectedCount),
                color = NownMuted,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(24.dp))
            AndroidView(
                factory = { SessionTimeProgressView(it) },
                update = { it.bind(remainingMillis, session.durationMillis) },
                modifier = Modifier.size(248.dp),
            )
            Spacer(Modifier.height(24.dp))

            if (warning != null) {
                SessionWarningCard(
                    warning = warning,
                    onAction = when (warning) {
                        SessionWarning.ACCESSIBILITY -> onOpenAccessibilitySettings
                        SessionWarning.USAGE_ACCESS -> onOpenUsageAccessSettings
                        SessionWarning.NFC_DISABLED -> onOpenNfcSettings
                        SessionWarning.HYPEROS_BATTERY -> onOpenAppSettings
                        SessionWarning.HYPEROS_AUTOSTART -> onOpenAutostartSettings
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(16.dp))
            }

            EarlyStopCard(
                tagId = tagId,
                onEmergencyExit = { showEmergencyDialog = true },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SessionWarningCard(
    warning: SessionWarning,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = when (warning) {
        SessionWarning.ACCESSIBILITY, SessionWarning.USAGE_ACCESS -> R.string.session_permission_warning_title
        SessionWarning.NFC_DISABLED -> R.string.session_permission_warning_nfc_title
        SessionWarning.HYPEROS_BATTERY, SessionWarning.HYPEROS_AUTOSTART -> R.string.session_permission_warning_hyperos_title
    }
    val body = when (warning) {
        SessionWarning.ACCESSIBILITY -> R.string.session_permission_warning_accessibility
        SessionWarning.USAGE_ACCESS -> R.string.session_permission_warning_usage
        SessionWarning.NFC_DISABLED -> R.string.session_permission_warning_nfc
        SessionWarning.HYPEROS_BATTERY, SessionWarning.HYPEROS_AUTOSTART -> R.string.session_permission_warning_hyperos
    }
    val actionLabel = when (warning) {
        SessionWarning.ACCESSIBILITY -> R.string.open_accessibility_settings
        SessionWarning.USAGE_ACCESS -> R.string.open_usage_access_settings
        SessionWarning.NFC_DISABLED -> R.string.enable_nfc_button
        SessionWarning.HYPEROS_BATTERY -> R.string.open_battery_settings
        SessionWarning.HYPEROS_AUTOSTART -> R.string.open_autostart_settings
    }
    NownCard(modifier = modifier, colors = NownCardDefaults.warningColors()) {
        Text(
            text = stringResource(title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = NownOrange,
        )
        Text(text = stringResource(body), style = MaterialTheme.typography.bodySmall)
        Button(onClick = onAction) {
            Text(stringResource(actionLabel))
        }
    }
}

@Composable
private fun EarlyStopCard(
    tagId: String?,
    onEmergencyExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    NownCard(modifier = modifier) {
        Text(stringResource(R.string.need_stop_early), style = MaterialTheme.typography.titleMedium)
        Text(
            if (tagId != null) stringResource(R.string.tap_puck_instruction_with_id, tagId)
            else stringResource(R.string.tap_puck_instruction),
            color = NownMuted,
            style = MaterialTheme.typography.bodyMedium,
        )
        TextButton(
            onClick = onEmergencyExit,
            modifier = Modifier.align(Alignment.End),
        ) {
            Text(stringResource(R.string.emergency_exit_link), color = NownOrange, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Confirmation that unlocks only after a fixed wait, so leaving a session stays deliberate. */
@Composable
private fun EmergencyExitDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // The unlock time is saved, not the countdown, so a rotation neither restarts
    // the wait nor loses the time spent recreating the activity.
    val unlockAtElapsed = rememberSaveable { SystemClock.elapsedRealtime() + EMERGENCY_WAIT_MS }
    var secondsRemaining by remember {
        mutableIntStateOf(emergencySecondsRemaining(unlockAtElapsed, SystemClock.elapsedRealtime()))
    }
    LaunchedEffect(unlockAtElapsed) {
        while (true) {
            val now = SystemClock.elapsedRealtime()
            secondsRemaining = emergencySecondsRemaining(unlockAtElapsed, now)
            val remainingMs = unlockAtElapsed - now
            if (remainingMs <= 0) break
            // Wake up exactly when the displayed second changes.
            delay((remainingMs - 1) % 1_000 + 1)
        }
    }
    val unlocked = secondsRemaining == 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.emergency_exit_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.emergency_exit_dialog_desc),
                    color = NownMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = if (unlocked) stringResource(R.string.emergency_unlocked_msg)
                        else stringResource(R.string.emergency_wait_timer, secondsRemaining),
                        fontWeight = FontWeight.SemiBold,
                        color = if (unlocked) NownSuccess else NownOrange,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = onConfirm, enabled = unlocked) {
                Text(stringResource(R.string.confirm_emergency_unlock))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_button))
            }
        },
    )
}

private const val EMERGENCY_WAIT_MS = 60_000L

/** Whole seconds left until [unlockAtMillis], rounded up so the dialog never shows 0 too early. */
internal fun emergencySecondsRemaining(unlockAtMillis: Long, nowMillis: Long): Int =
    ((unlockAtMillis - nowMillis).coerceAtLeast(0L) + 999L).div(1_000L).toInt()

private class SessionWarningPreviewProvider : PreviewParameterProvider<SessionWarning> {
    override val values = SessionWarning.entries.asSequence()
}

@NownComponentPreviews
@Composable
private fun SessionWarningCardPreview(
    @PreviewParameter(SessionWarningPreviewProvider::class) warning: SessionWarning,
) {
    NownPreviewSurface {
        SessionWarningCard(warning = warning, onAction = {}, modifier = Modifier.fillMaxWidth())
    }
}

@NownComponentPreviews
@Composable
private fun EarlyStopCardPreview() {
    NownPreviewSurface {
        EarlyStopCard(tagId = "A1B2", onEmergencyExit = {}, modifier = Modifier.fillMaxWidth())
        EarlyStopCard(tagId = null, onEmergencyExit = {}, modifier = Modifier.fillMaxWidth())
    }
}

@NownComponentPreviews
@Composable
private fun EmergencyExitDialogPreview() {
    NownPreviewSurface {
        EmergencyExitDialog(onConfirm = {}, onDismiss = {})
    }
}
