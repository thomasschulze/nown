package com.nown.app.feature.session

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.feature.onboarding.UnusedAppRestrictionsCard
import com.nown.app.R
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownBorder
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownSuccess
import com.nown.app.core.ui.NownSurface
import com.nown.app.core.ui.NownSpacing
import com.nown.app.core.ui.view.SessionTimeProgressView
import com.nown.app.feature.dashboard.BrandHeader
import com.nown.app.domain.model.FocusSession
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@Composable
fun ActiveSessionScreen(
    unusedAppRestrictionsState: UnusedAppRestrictionsState,
    onOpenUnusedAppSettings: () -> Unit,
    onRetryUnusedAppCheck: () -> Unit,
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
    var showEmergencyDialog by remember { mutableStateOf(false) }
    var emergencySecondsRemaining by remember { mutableIntStateOf(60) }

    LaunchedEffect(showEmergencyDialog) {
        if (showEmergencyDialog) {
            emergencySecondsRemaining = 60
            while (emergencySecondsRemaining > 0) {
                delay(1.seconds)
                emergencySecondsRemaining--
            }
        }
    }

    if (showEmergencyDialog) {
        AlertDialog(
            onDismissRequest = { showEmergencyDialog = false },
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
                            text = if (emergencySecondsRemaining > 0)
                                stringResource(R.string.emergency_wait_timer, emergencySecondsRemaining)
                            else stringResource(R.string.emergency_unlocked_msg),
                            fontWeight = FontWeight.SemiBold,
                            color = if (emergencySecondsRemaining > 0) NownOrange else NownSuccess,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEmergencyDialog = false
                        onEmergencyExit()
                    },
                    enabled = emergencySecondsRemaining == 0,
                    colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                ) { Text(stringResource(R.string.confirm_emergency_unlock)) }
            },
            dismissButton = {
                TextButton(onClick = { showEmergencyDialog = false }) {
                    Text(stringResource(R.string.cancel_button))
                }
            },
        )
    }

    Scaffold(containerColor = NownBackground) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The old header filled a Row and squeezed its adjacent status chip.
            BrandHeader()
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

            if (!unusedAppRestrictionsState.isReady &&
                unusedAppRestrictionsState != UnusedAppRestrictionsState.CHECKING
            ) {
                UnusedAppRestrictionsCard(unusedAppRestrictionsState, onOpenUnusedAppSettings, onRetryUnusedAppCheck)
                Spacer(Modifier.height(16.dp))
            }

            val showWarning = !accessibilityEnabled || !usageAccessGranted ||
                (nfcAvailable && !nfcEnabled) ||
                (isXiaomiFamily && (!isIgnoringBattery || !hyperOsAutostartConfirmed))
            if (showWarning) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NownOrange),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(NownSpacing.HeadingToBody),
                    ) {
                        Text(
                            text = stringResource(
                                when {
                                    !accessibilityEnabled || !usageAccessGranted -> R.string.session_permission_warning_title
                                    !nfcEnabled -> R.string.session_permission_warning_nfc_title
                                    else -> R.string.session_permission_warning_hyperos_title
                                },
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = NownOrange,
                        )
                        Text(
                            text = stringResource(
                                when {
                                    !accessibilityEnabled -> R.string.session_permission_warning_accessibility
                                    !usageAccessGranted -> R.string.session_permission_warning_usage
                                    !nfcEnabled -> R.string.session_permission_warning_nfc
                                    else -> R.string.session_permission_warning_hyperos
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = NownInk,
                        )
                        Button(
                            onClick = when {
                                !accessibilityEnabled -> onOpenAccessibilitySettings
                                !usageAccessGranted -> onOpenUsageAccessSettings
                                !nfcEnabled -> onOpenNfcSettings
                                isXiaomiFamily && !isIgnoringBattery -> onOpenAppSettings
                                else -> onOpenAutostartSettings
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                        ) {
                            Text(
                                stringResource(
                                    when {
                                        !accessibilityEnabled -> R.string.open_accessibility_settings
                                        !usageAccessGranted -> R.string.open_usage_access_settings
                                        !nfcEnabled -> R.string.enable_nfc_button
                                        isXiaomiFamily && !isIgnoringBattery -> R.string.open_battery_settings
                                        else -> R.string.open_autostart_settings
                                    },
                                ),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = NownSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, NownBorder),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(NownSpacing.HeadingToBody)) {
                    Text(stringResource(R.string.need_stop_early), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.tap_puck_instruction, tagId?.let { " ($it)" } ?: ""),
                        color = NownMuted,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(
                        onClick = { showEmergencyDialog = true },
                        modifier = Modifier.align(Alignment.End),
                    ) {
                        Text(stringResource(R.string.emergency_exit_link), color = NownOrange, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
