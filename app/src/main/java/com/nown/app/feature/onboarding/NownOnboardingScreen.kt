package com.nown.app.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.R
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownBorder
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownSpacing
import com.nown.app.core.ui.NownSuccess
import com.nown.app.core.ui.NownSurface

/**
 * Purposeful, one-action-at-a-time onboarding — no horizontal pager, tour slides,
 * step counter, or progress dots. Required setup steps never auto-advance or offer
 * a skip action; the user explicitly continues after each requirement is ready.
 */
@Composable
fun NownOnboardingScreen(
    unusedAppRestrictionsState: UnusedAppRestrictionsState,
    onOpenUnusedAppSettings: () -> Unit,
    onRetryUnusedAppCheck: () -> Unit,
    initialScreen: Int = 0,
    isXiaomiFamily: Boolean = false,
    isIgnoringBattery: Boolean = false,
    hyperOsAutostartConfirmed: Boolean = false,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    hasNfcTag: Boolean,
    accessibilityEnabled: Boolean,
    usageAccessGranted: Boolean,
    enrolling: Boolean,
    enrollmentMessage: String?,
    onEnrollTag: () -> Unit,
    onCancelEnrollment: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenAppSettings: () -> Unit = {},
    onOpenAutostartSettings: () -> Unit = {},
    onConfirmAutostart: () -> Unit = {},
    onComplete: () -> Unit,
    onBackAtStart: () -> Unit,
) {
    val puckScreenIndex = 1
    val guardScreenIndex = 2
    val activityScreenIndex = 3
    val hyperosScreenIndex = if (isXiaomiFamily) 4 else -1
    val unusedAppsScreenIndex = 5
    val hasUnusedAppsStep = unusedAppRestrictionsState != UnusedAppRestrictionsState.UNAVAILABLE
    val maxScreen = if (hasUnusedAppsStep) unusedAppsScreenIndex else if (isXiaomiFamily) 4 else 3
    val hyperOsReady = isIgnoringBattery && hyperOsAutostartConfirmed

    var screen by rememberSaveable(initialScreen) { mutableIntStateOf(initialScreen.coerceIn(0, maxScreen)) }
    LaunchedEffect(initialScreen) {
        screen = initialScreen.coerceIn(0, maxScreen)
    }

    LaunchedEffect(maxScreen) {
        if (screen > maxScreen) screen = maxScreen
    }

    val goBack: () -> Unit = {
        if (screen == puckScreenIndex && enrolling) onCancelEnrollment()
        if (screen == unusedAppsScreenIndex) screen = if (isXiaomiFamily) 4 else 3
        else if (screen > 0) screen-- else onBackAtStart()
    }
    BackHandler { goBack() }

    val title = when (screen) {
        0 -> R.string.dashboard_headline
        puckScreenIndex -> R.string.onboarding_puck_title
        guardScreenIndex -> R.string.onboarding_guard_title
        activityScreenIndex -> R.string.onboarding_activity_title
        hyperosScreenIndex -> R.string.onboarding_hyperos_title
        unusedAppsScreenIndex -> R.string.unused_app_title
        else -> R.string.onboarding_puck_title
    }
    val description = when (screen) {
        0 -> R.string.onboarding_intro_body
        puckScreenIndex -> R.string.onboarding_puck_body
        guardScreenIndex -> R.string.onboarding_guard_body
        activityScreenIndex -> R.string.onboarding_activity_body
        hyperosScreenIndex -> R.string.onboarding_hyperos_body
        unusedAppsScreenIndex -> if (unusedAppRestrictionsState == UnusedAppRestrictionsState.SYSTEM_EXEMPT) R.string.unused_app_exempt_body else R.string.unused_app_body
        else -> R.string.onboarding_puck_body
    }
    val primaryLabel = when (screen) {
        0 -> R.string.onboarding_intro_action
        puckScreenIndex -> when {
            !nfcAvailable -> R.string.onboarding_continue
            !nfcEnabled -> R.string.onboarding_nfc_action
            hasNfcTag -> R.string.onboarding_continue
            enrolling -> R.string.onboarding_puck_waiting
            else -> R.string.onboarding_puck_action
        }
        guardScreenIndex -> if (accessibilityEnabled) R.string.onboarding_continue else R.string.onboarding_guard_action
        activityScreenIndex -> if (usageAccessGranted) {
            if (isXiaomiFamily || hasUnusedAppsStep) R.string.onboarding_continue else R.string.onboarding_finish_action
        } else {
            R.string.onboarding_activity_action
        }
        hyperosScreenIndex -> if (hasUnusedAppsStep) R.string.onboarding_continue else R.string.onboarding_finish_action
        unusedAppsScreenIndex -> when (unusedAppRestrictionsState) {
            UnusedAppRestrictionsState.CHECKING -> R.string.unused_app_checking
            UnusedAppRestrictionsState.ENABLED -> R.string.unused_app_open_settings
            UnusedAppRestrictionsState.ERROR -> R.string.unused_app_retry
            else -> R.string.onboarding_finish_action
        }
        else -> R.string.onboarding_finish_action
    }

    val primaryClick: () -> Unit = {
        when (screen) {
            0 -> screen = 1
            puckScreenIndex -> when {
                !nfcAvailable -> screen = 2
                !nfcEnabled -> onOpenNfcSettings()
                hasNfcTag -> screen = 2
                !enrolling -> onEnrollTag()
            }
            guardScreenIndex -> if (accessibilityEnabled) screen = 3 else onOpenAccessibilitySettings()
            activityScreenIndex -> if (usageAccessGranted) {
                if (isXiaomiFamily) screen = 4
                else if (hasUnusedAppsStep) screen = unusedAppsScreenIndex
                else onComplete()
            } else {
                onOpenUsageAccessSettings()
            }
            hyperosScreenIndex -> {
                if (hyperOsReady) {
                    if (hasUnusedAppsStep) screen = unusedAppsScreenIndex else onComplete()
                }
            }
            unusedAppsScreenIndex -> when (unusedAppRestrictionsState) {
                UnusedAppRestrictionsState.CHECKING -> Unit
                UnusedAppRestrictionsState.ENABLED -> onOpenUnusedAppSettings()
                UnusedAppRestrictionsState.ERROR -> onRetryUnusedAppCheck()
                else -> onComplete()
            }
            else -> onComplete()
        }
    }

    // Only the intro can be skipped. Once setup begins, every requirement is mandatory.
    // While a puck write is active, Cancel remains available as an operation control.
    val showSecondary = screen == 0 || (screen == puckScreenIndex && enrolling)

    Scaffold(containerColor = NownBackground) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(68.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(R.drawable.nown_logo),
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        modifier = Modifier.padding(start = 9.dp),
                        style = MaterialTheme.typography.titleMedium,
                        color = NownInk,
                    )
                }
                if (screen > 0) {
                    IconButton(onClick = goBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_nown_arrow_back),
                            contentDescription = stringResource(R.string.back_button),
                            tint = NownInk,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start,
            ) {
                if (screen == 0) {
                    Image(
                        painter = painterResource(R.drawable.nown_logo),
                        contentDescription = null,
                        modifier = Modifier.size(100.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.height(36.dp))
                } else {
                    Spacer(
                        Modifier
                            .size(width = 38.dp, height = 3.dp)
                            .background(NownOrange, RoundedCornerShape(2.dp)),
                    )
                    Spacer(Modifier.height(28.dp))
                }

                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.displayMedium,
                    color = NownInk,
                )
                Spacer(Modifier.height(NownSpacing.HeadingToBody))
                Text(
                    text = stringResource(description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = NownMuted,
                )

                when (screen) {
                    puckScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        when {
                            !nfcAvailable -> SupportingNote(R.string.onboarding_nfc_unavailable)
                            !nfcEnabled -> SupportingNote(R.string.onboarding_nfc_off)
                            hasNfcTag -> SupportingNote(R.string.onboarding_puck_connected, good = true)
                            enrolling -> SupportingNote(R.string.onboarding_puck_waiting_note)
                            else -> SupportingNote(R.string.onboarding_puck_write_note)
                        }
                        if (!hasNfcTag && !enrolling && !enrollmentMessage.isNullOrBlank()) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = enrollmentMessage,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    guardScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            if (accessibilityEnabled) R.string.onboarding_access_ready
                            else R.string.onboarding_guard_note,
                            good = accessibilityEnabled,
                        )
                    }
                    activityScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            if (usageAccessGranted) R.string.onboarding_access_ready
                            else R.string.onboarding_activity_note,
                            good = usageAccessGranted,
                        )
                    }
                    unusedAppsScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            unusedAppRestrictionsStatusText(unusedAppRestrictionsState),
                            good = unusedAppRestrictionsState.isReady,
                        )
                    }
                    hyperosScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        HyperOsRequirementCard(
                            title = stringResource(R.string.onboarding_hyperos_battery_title),
                            body = stringResource(R.string.onboarding_hyperos_battery_body),
                            ready = isIgnoringBattery,
                            readyText = stringResource(R.string.onboarding_hyperos_battery_ready),
                            actionText = stringResource(R.string.onboarding_hyperos_battery_action),
                            onAction = onOpenAppSettings,
                        )
                        Spacer(Modifier.height(14.dp))
                        HyperOsRequirementCard(
                            title = stringResource(R.string.onboarding_hyperos_autostart_title),
                            body = stringResource(R.string.onboarding_hyperos_autostart_body),
                            ready = hyperOsAutostartConfirmed,
                            readyText = stringResource(R.string.onboarding_hyperos_autostart_confirmed),
                            actionText = stringResource(R.string.onboarding_hyperos_autostart_action),
                            onAction = onOpenAutostartSettings,
                            confirmText = if (hyperOsAutostartConfirmed) null
                            else stringResource(R.string.onboarding_hyperos_autostart_confirm_action),
                            onConfirm = onConfirmAutostart,
                        )
                        Spacer(Modifier.height(14.dp))
                        SupportingNote(
                            if (hyperOsReady) R.string.onboarding_hyperos_ready_note
                            else R.string.onboarding_hyperos_note,
                            good = hyperOsReady,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Button(
                    onClick = primaryClick,
                    enabled = when {
                        screen == puckScreenIndex && enrolling && !hasNfcTag -> false
                        screen == hyperosScreenIndex -> hyperOsReady
                        screen == unusedAppsScreenIndex -> unusedAppRestrictionsState != UnusedAppRestrictionsState.CHECKING
                        else -> true
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                ) {
                    Text(
                        text = stringResource(primaryLabel),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (showSecondary) {
                    TextButton(
                        onClick = {
                            if (screen == 0) onComplete() else onCancelEnrollment()
                        },
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (screen == 0) R.string.onboarding_skip else R.string.cancel_button,
                            ),
                            color = NownMuted,
                        )
                    }
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }
        }
    }
}

@Composable
private fun HyperOsRequirementCard(
    title: String,
    body: String,
    ready: Boolean,
    readyText: String,
    actionText: String,
    onAction: () -> Unit,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = NownSurface),
        border = BorderStroke(1.dp, NownBorder),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = NownInk)
            Text(body, style = MaterialTheme.typography.bodySmall, color = NownMuted)
            SupportingNote(
                if (ready) readyText else stringResource(R.string.action_needed),
                good = ready,
            )
            OutlinedButton(onClick = onAction, modifier = Modifier.fillMaxWidth()) {
                Text(actionText)
            }
            if (confirmText != null) {
                Button(
                    onClick = onConfirm,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = NownOrange),
                ) {
                    Text(confirmText)
                }
            }
        }
    }
}

@Composable
private fun SupportingNote(resourceId: Int, good: Boolean = false) {
    SupportingNote(stringResource(resourceId), good)
}

@Composable
private fun SupportingNote(text: String, good: Boolean = false) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (good) NownSuccess else NownMuted,
    )
}
