package com.nown.app.feature.settings

import com.nown.app.feature.dashboard.SetupStatusCard
import com.nown.app.feature.dashboard.ProFeaturesCard
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nown.app.device.DeviceProfile
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownWarmAmber
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.feature.onboarding.UnusedAppRestrictionsCard
import com.nown.app.R

@Composable
fun SettingsScreen(
    unusedAppRestrictionsState: UnusedAppRestrictionsState,
    onOpenUnusedAppSettings: () -> Unit,
    onRetryUnusedAppCheck: () -> Unit,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    hasNfcTag: Boolean,
    tagDisplayId: String?,
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    isIgnoringBattery: Boolean = true,
    hyperOsAutostartConfirmed: Boolean = false,
    deviceProfile: DeviceProfile,
    enrolling: Boolean,
    enrollmentMessage: String?,
    onEnrollTag: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAutostartSettings: () -> Unit,
    onConfirmAutostart: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(containerColor = NownBackground) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp, 18.dp, 20.dp, 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    IconButton(onClick = onBack, modifier = Modifier.align(Alignment.CenterStart)) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nown_arrow_back),
                            contentDescription = stringResource(R.string.back_to_dashboard_description),
                            tint = NownInk,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Text(
                        stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            }
            item {
                SetupStatusCard(
                    title = stringResource(R.string.nown_puck_title),
                    status = when {
                        !nfcAvailable -> stringResource(R.string.nfc_unavailable)
                        !nfcEnabled -> stringResource(R.string.nfc_disabled)
                        hasNfcTag -> stringResource(R.string.puck_paired_fmt, tagDisplayId ?: stringResource(R.string.puck_ready))
                        else -> stringResource(R.string.puck_not_paired)
                    },
                    good = hasNfcTag && nfcEnabled,
                    supporting = when {
                        !nfcEnabled && nfcAvailable -> stringResource(R.string.puck_supporting_nfc_off)
                        hasNfcTag -> stringResource(R.string.puck_supporting_paired, tagDisplayId ?: "")
                        else -> stringResource(R.string.puck_supporting_unpaired)
                    },
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (nfcAvailable && !nfcEnabled) {
                            Button(
                                onClick = onOpenNfcSettings,
                                colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                            ) {
                                Text(stringResource(R.string.enable_nfc_button))
                            }
                        } else {
                            Button(
                                onClick = onEnrollTag,
                                enabled = nfcAvailable && !enrolling,
                                colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                            ) {
                                Text(if (hasNfcTag) stringResource(R.string.repair_puck_button) else stringResource(R.string.activate_puck_button))
                            }
                        }
                    }
                    if (enrolling) Text(stringResource(R.string.nfc_enrolling_ready), color = NownWarmAmber)
                    enrollmentMessage?.let { Text(it, color = NownMuted, style = MaterialTheme.typography.bodySmall) }
                }
            }
            item {
                SetupStatusCard(
                    title = stringResource(R.string.app_detection_title),
                    status = if (accessibilityEnabled) stringResource(R.string.permission_enabled) else stringResource(R.string.action_needed),
                    good = accessibilityEnabled,
                    supporting = stringResource(R.string.presence_guard_settings_desc),
                ) {
                    OutlinedButton(onClick = onOpenAccessibilitySettings) {
                        Text(if (accessibilityEnabled) stringResource(R.string.open_accessibility_settings) else stringResource(R.string.enable_presence_guard))
                    }
                }
            }
            item {
                SetupStatusCard(
                    title = stringResource(R.string.usage_access_title),
                    status = if (usageAccessGranted) stringResource(R.string.permission_enabled) else stringResource(R.string.action_needed),
                    good = usageAccessGranted,
                    supporting = stringResource(R.string.usage_access_supporting),
                ) {
                    OutlinedButton(onClick = onOpenUsageAccessSettings) {
                        Text(if (usageAccessGranted) stringResource(R.string.open_usage_access_settings) else stringResource(R.string.enable_usage_access))
                    }
                }
            }
            item {
                val hyperosGood = !deviceProfile.isXiaomiFamily ||
                    (isIgnoringBattery && hyperOsAutostartConfirmed)
                SetupStatusCard(
                    title = stringResource(R.string.device_reliability_title),
                    status = when {
                        !deviceProfile.isXiaomiFamily -> stringResource(R.string.device_family_android)
                        hyperosGood -> stringResource(R.string.permission_enabled)
                        else -> stringResource(R.string.action_needed)
                    },
                    good = hyperosGood,
                    supporting = if (deviceProfile.isXiaomiFamily) {
                        stringResource(R.string.device_hyperos_supporting)
                    } else {
                        stringResource(R.string.device_standard_supporting)
                    },
                ) {
                    Text(
                        stringResource(R.string.device_detected_fmt, deviceProfile.displayName),
                        color = NownMuted,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (deviceProfile.isXiaomiFamily) {
                        Text(
                            stringResource(
                                R.string.device_battery_status_fmt,
                                stringResource(
                                    if (isIgnoringBattery) R.string.device_status_verified
                                    else R.string.action_needed,
                                ),
                            ),
                            color = if (isIgnoringBattery) NownMuted else NownOrange,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = onOpenAppSettings) {
                            Text(stringResource(R.string.open_battery_settings))
                        }
                        Text(
                            stringResource(
                                R.string.device_autostart_status_fmt,
                                stringResource(
                                    if (hyperOsAutostartConfirmed) R.string.device_status_confirmed
                                    else R.string.action_needed,
                                ),
                            ),
                            color = if (hyperOsAutostartConfirmed) NownMuted else NownOrange,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = onOpenAutostartSettings) {
                            Text(stringResource(R.string.open_autostart_settings))
                        }
                        if (!hyperOsAutostartConfirmed) {
                            Button(
                                onClick = onConfirmAutostart,
                                colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                            ) {
                                Text(stringResource(R.string.device_confirm_autostart))
                            }
                        }
                    }
                }
            }
            item {
                UnusedAppRestrictionsCard(unusedAppRestrictionsState, onOpenUnusedAppSettings, onRetryUnusedAppCheck)
            }
            item { ProFeaturesCard() }
        }
    }
}
