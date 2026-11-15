package com.nown.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nown.app.R
import com.nown.app.core.ui.NownBackButton
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownWarmAmber
import com.nown.app.device.DeviceProfile
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.domain.model.UnusedAppRestrictionsState

@Composable
fun SettingsScreen(
    unusedAppRestrictionsState: UnusedAppRestrictionsState,
    onOpenUnusedAppSettings: () -> Unit,
    onRetryUnusedAppCheck: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    protection: ProtectionStatus,
    tagDisplayId: String?,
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
    modifier: Modifier = Modifier,
) {
    Scaffold(modifier = modifier, containerColor = NownBackground) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(20.dp, 18.dp, 20.dp, 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    NownBackButton(
                        onClick = onBack,
                        contentDescription = stringResource(R.string.back_to_dashboard_description),
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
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
                        !protection.nfcAvailable -> stringResource(R.string.nfc_unavailable)

                        !protection.nfcEnabled -> stringResource(R.string.nfc_disabled)

                        protection.hasPairedPuck -> stringResource(
                            R.string.puck_paired_fmt,
                            tagDisplayId ?: stringResource(R.string.puck_ready),
                        )

                        else -> stringResource(R.string.puck_not_paired)
                    },
                    good = protection.puckReady,
                    supporting = when {
                        !protection.nfcEnabled && protection.nfcAvailable -> stringResource(
                            R.string.puck_supporting_nfc_off,
                        )

                        protection.hasPairedPuck -> stringResource(R.string.puck_supporting_paired, tagDisplayId ?: "")

                        else -> stringResource(R.string.puck_supporting_unpaired)
                    },
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (protection.nfcAvailable && !protection.nfcEnabled) {
                            Button(
                                onClick = onOpenNfcSettings,
                            ) {
                                Text(stringResource(R.string.enable_nfc_button))
                            }
                        } else {
                            Button(
                                onClick = onEnrollTag,
                                enabled = protection.nfcAvailable && !enrolling,
                            ) {
                                Text(
                                    if (protection.hasPairedPuck) {
                                        stringResource(
                                            R.string.repair_puck_button,
                                        )
                                    } else {
                                        stringResource(R.string.activate_puck_button)
                                    },
                                )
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
                    status = if (protection.accessibilityEnabled) {
                        stringResource(
                            R.string.permission_enabled,
                        )
                    } else {
                        stringResource(R.string.action_needed)
                    },
                    good = protection.accessibilityEnabled,
                    supporting = stringResource(R.string.presence_guard_settings_desc),
                ) {
                    OutlinedButton(onClick = onOpenAccessibilitySettings) {
                        Text(
                            if (protection.accessibilityEnabled) {
                                stringResource(
                                    R.string.open_accessibility_settings,
                                )
                            } else {
                                stringResource(R.string.enable_presence_guard)
                            },
                        )
                    }
                }
            }
            item {
                SetupStatusCard(
                    title = stringResource(R.string.usage_access_title),
                    status = if (protection.usageAccessGranted) {
                        stringResource(
                            R.string.permission_enabled,
                        )
                    } else {
                        stringResource(R.string.action_needed)
                    },
                    good = protection.usageAccessGranted,
                    supporting = stringResource(R.string.usage_access_supporting),
                ) {
                    OutlinedButton(onClick = onOpenUsageAccessSettings) {
                        Text(
                            if (protection.usageAccessGranted) {
                                stringResource(
                                    R.string.open_usage_access_settings,
                                )
                            } else {
                                stringResource(R.string.enable_usage_access)
                            },
                        )
                    }
                }
            }
            item {
                val hyperosGood = protection.hyperOsReady
                SetupStatusCard(
                    title = stringResource(R.string.device_reliability_title),
                    status = when {
                        !protection.requiresHyperOsSetup -> stringResource(R.string.device_family_android)
                        hyperosGood -> stringResource(R.string.permission_enabled)
                        else -> stringResource(R.string.action_needed)
                    },
                    good = hyperosGood,
                    supporting = if (protection.requiresHyperOsSetup) {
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
                    if (protection.requiresHyperOsSetup) {
                        Text(
                            stringResource(
                                R.string.device_battery_status_fmt,
                                stringResource(
                                    if (protection.batteryUnrestricted) {
                                        R.string.device_status_verified
                                    } else {
                                        R.string.action_needed
                                    },
                                ),
                            ),
                            color = if (protection.batteryUnrestricted) NownMuted else NownOrange,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = onOpenAppSettings) {
                            Text(stringResource(R.string.open_battery_settings))
                        }
                        Text(
                            stringResource(
                                R.string.device_autostart_status_fmt,
                                stringResource(
                                    if (protection.hyperOsAutostartConfirmed) {
                                        R.string.device_status_confirmed
                                    } else {
                                        R.string.action_needed
                                    },
                                ),
                            ),
                            color = if (protection.hyperOsAutostartConfirmed) NownMuted else NownOrange,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        OutlinedButton(onClick = onOpenAutostartSettings) {
                            Text(stringResource(R.string.open_autostart_settings))
                        }
                        if (!protection.hyperOsAutostartConfirmed) {
                            Button(
                                onClick = onConfirmAutostart,
                            ) {
                                Text(stringResource(R.string.device_confirm_autostart))
                            }
                        }
                    }
                }
            }
            item {
                NotificationsCard(
                    notificationsAllowed = protection.notificationsAllowed,
                    onOpenSettings = onOpenNotificationSettings,
                )
            }
            item {
                UnusedAppRestrictionsCard(unusedAppRestrictionsState, onOpenUnusedAppSettings, onRetryUnusedAppCheck)
            }
            item { ProFeaturesCard() }
        }
    }
}
