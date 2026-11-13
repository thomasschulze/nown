package com.nown.app.feature.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.ui.unit.dp
import com.nown.app.R
import com.nown.app.core.ui.NownBackButton
import com.nown.app.core.ui.NownBackground
import com.nown.app.core.ui.NownBrandHeader
import com.nown.app.core.ui.NownCard
import com.nown.app.core.ui.NownComponentPreviews
import com.nown.app.core.ui.NownInk
import com.nown.app.core.ui.NownMuted
import com.nown.app.core.ui.NownOrange
import com.nown.app.core.ui.NownPreviewSurface
import com.nown.app.core.ui.NownPrimaryButton
import com.nown.app.core.ui.NownShapes
import com.nown.app.core.ui.NownSpacing
import com.nown.app.core.ui.NownSuccess
import com.nown.app.domain.model.ProtectionStatus

/**
 * Purposeful, one-action-at-a-time onboarding — no horizontal pager, tour slides,
 * step counter, or progress dots. Required setup steps never auto-advance or offer
 * a skip action; the user explicitly continues after each requirement is ready.
 */
@Composable
fun NownOnboardingScreen(
    initialScreen: Int = 0,
    protection: ProtectionStatus,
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
    val hyperosScreenIndex = if (protection.requiresHyperOsSetup) 4 else -1
    val maxScreen = if (protection.requiresHyperOsSetup) 4 else 3
    val hyperOsReady = protection.hyperOsReady

    var screen by rememberSaveable(initialScreen) { mutableIntStateOf(initialScreen.coerceIn(0, maxScreen)) }
    LaunchedEffect(initialScreen) {
        screen = initialScreen.coerceIn(0, maxScreen)
    }

    val goBack: () -> Unit = {
        if (screen == puckScreenIndex && enrolling) onCancelEnrollment()
        if (screen > 0) screen-- else onBackAtStart()
    }
    BackHandler { goBack() }

    val title = when (screen) {
        0 -> R.string.dashboard_headline
        puckScreenIndex -> R.string.onboarding_puck_title
        guardScreenIndex -> R.string.onboarding_guard_title
        activityScreenIndex -> R.string.onboarding_activity_title
        hyperosScreenIndex -> R.string.onboarding_hyperos_title
        else -> R.string.onboarding_puck_title
    }
    val description = when (screen) {
        0 -> R.string.onboarding_intro_body
        puckScreenIndex -> R.string.onboarding_puck_body
        guardScreenIndex -> R.string.onboarding_guard_body
        activityScreenIndex -> R.string.onboarding_activity_body
        hyperosScreenIndex -> R.string.onboarding_hyperos_body
        else -> R.string.onboarding_puck_body
    }
    val primaryLabel = when (screen) {
        0 -> R.string.onboarding_intro_action
        puckScreenIndex -> when {
            !protection.nfcAvailable -> R.string.onboarding_continue
            !protection.nfcEnabled -> R.string.onboarding_nfc_action
            protection.hasPairedPuck -> R.string.onboarding_continue
            enrolling -> R.string.onboarding_puck_waiting
            else -> R.string.onboarding_puck_action
        }
        guardScreenIndex -> if (protection.accessibilityEnabled) R.string.onboarding_continue else R.string.onboarding_guard_action
        activityScreenIndex -> if (protection.usageAccessGranted) {
            if (protection.requiresHyperOsSetup) R.string.onboarding_continue else R.string.onboarding_finish_action
        } else {
            R.string.onboarding_activity_action
        }
        hyperosScreenIndex -> R.string.onboarding_finish_action
        else -> R.string.onboarding_finish_action
    }

    val primaryClick: () -> Unit = {
        when (screen) {
            0 -> screen = 1
            puckScreenIndex -> when {
                !protection.nfcAvailable -> screen = 2
                !protection.nfcEnabled -> onOpenNfcSettings()
                protection.hasPairedPuck -> screen = 2
                !enrolling -> onEnrollTag()
            }
            guardScreenIndex -> if (protection.accessibilityEnabled) screen = 3 else onOpenAccessibilitySettings()
            activityScreenIndex -> if (protection.usageAccessGranted) {
                if (protection.requiresHyperOsSetup) screen = 4 else onComplete()
            } else {
                onOpenUsageAccessSettings()
            }
            hyperosScreenIndex -> {
                if (hyperOsReady) {
                    onComplete()
                }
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
            NownBrandHeader(
                modifier = Modifier.fillMaxWidth().height(68.dp),
                navigationIcon = {
                    if (screen > 0) {
                        NownBackButton(onClick = goBack, contentDescription = stringResource(R.string.back_button))
                    }
                },
            )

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
                            .background(NownOrange, NownShapes.Accent),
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
                            !protection.nfcAvailable -> SupportingNote(R.string.onboarding_nfc_unavailable)
                            !protection.nfcEnabled -> SupportingNote(R.string.onboarding_nfc_off)
                            protection.hasPairedPuck -> SupportingNote(R.string.onboarding_puck_connected, good = true)
                            enrolling -> SupportingNote(R.string.onboarding_puck_waiting_note)
                            else -> SupportingNote(R.string.onboarding_puck_write_note)
                        }
                        if (!protection.hasPairedPuck && !enrolling && !enrollmentMessage.isNullOrBlank()) {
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
                            if (protection.accessibilityEnabled) R.string.onboarding_access_ready
                            else R.string.onboarding_guard_note,
                            good = protection.accessibilityEnabled,
                        )
                    }
                    activityScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            if (protection.usageAccessGranted) R.string.onboarding_access_ready
                            else R.string.onboarding_activity_note,
                            good = protection.usageAccessGranted,
                        )
                    }
                    hyperosScreenIndex -> {
                        Spacer(Modifier.height(22.dp))
                        HyperOsRequirementCard(
                            title = stringResource(R.string.onboarding_hyperos_battery_title),
                            body = stringResource(R.string.onboarding_hyperos_battery_body),
                            ready = protection.batteryUnrestricted,
                            readyText = stringResource(R.string.onboarding_hyperos_battery_ready),
                            actionText = stringResource(R.string.onboarding_hyperos_battery_action),
                            onAction = onOpenAppSettings,
                        )
                        Spacer(Modifier.height(14.dp))
                        HyperOsRequirementCard(
                            title = stringResource(R.string.onboarding_hyperos_autostart_title),
                            body = stringResource(R.string.onboarding_hyperos_autostart_body),
                            ready = protection.hyperOsAutostartConfirmed,
                            readyText = stringResource(R.string.onboarding_hyperos_autostart_confirmed),
                            actionText = stringResource(R.string.onboarding_hyperos_autostart_action),
                            onAction = onOpenAutostartSettings,
                            confirmText = if (protection.hyperOsAutostartConfirmed) null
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
                NownPrimaryButton(
                    text = stringResource(primaryLabel),
                    onClick = primaryClick,
                    enabled = when {
                        screen == puckScreenIndex && enrolling && !protection.hasPairedPuck -> false
                        screen == hyperosScreenIndex -> hyperOsReady
                        else -> true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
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
    NownCard(modifier = Modifier.fillMaxWidth()) {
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
            ) {
                Text(confirmText)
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

@NownComponentPreviews
@Composable
private fun HyperOsRequirementCardPreview() {
    NownPreviewSurface {
        HyperOsRequirementCard(
            title = stringResource(R.string.onboarding_hyperos_battery_title),
            body = stringResource(R.string.onboarding_hyperos_battery_body),
            ready = true,
            readyText = stringResource(R.string.onboarding_hyperos_battery_ready),
            actionText = stringResource(R.string.onboarding_hyperos_battery_action),
            onAction = {},
        )
        HyperOsRequirementCard(
            title = stringResource(R.string.onboarding_hyperos_autostart_title),
            body = stringResource(R.string.onboarding_hyperos_autostart_body),
            ready = false,
            readyText = stringResource(R.string.onboarding_hyperos_autostart_confirmed),
            actionText = stringResource(R.string.onboarding_hyperos_autostart_action),
            onAction = {},
            confirmText = stringResource(R.string.onboarding_hyperos_autostart_confirm_action),
        )
    }
}
