package com.nown.app.feature.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.mutableStateOf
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
import com.nown.app.domain.model.OnboardingStep
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.domain.model.coerce
import com.nown.app.domain.model.next
import com.nown.app.domain.model.nextPending
import com.nown.app.domain.model.previous

/**
 * Purposeful, one-action-at-a-time onboarding — no horizontal pager, tour slides,
 * step counter, or progress dots. Required setup steps never auto-advance or offer
 * a skip action; the user explicitly continues after each requirement is ready.
 */
@Composable
fun NownOnboardingScreen(
    protection: ProtectionStatus,
    enrolling: Boolean,
    enrollmentMessage: String?,
    onEnrollTag: () -> Unit,
    onCancelEnrollment: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onComplete: () -> Unit,
    onBackAtStart: () -> Unit,
    modifier: Modifier = Modifier,
    initialStep: OnboardingStep = OnboardingStep.INTRO,
    onOpenAppSettings: () -> Unit = {},
    onOpenAutostartSettings: () -> Unit = {},
    onConfirmAutostart: () -> Unit = {},
    onNotificationPermissionResult: () -> Unit = {},
) {
    // Ask for notifications only during first-run onboarding on Android 13+, and
    // only if they are not allowed yet. Decided once per onboarding entry so the
    // step does not disappear while the user is on it.
    val asksForNotifications = rememberSaveable(initialStep) {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            initialStep == OnboardingStep.INTRO &&
            !protection.notificationsAllowed
    }
    val steps = OnboardingStep.sequence(protection.requiresHyperOsSetup, asksForNotifications)
    val hyperOsReady = protection.hyperOsReady

    var screen by rememberSaveable(initialStep) { mutableStateOf(steps.coerce(initialStep)) }
    LaunchedEffect(initialStep) {
        screen = steps.coerce(initialStep)
    }

    val goBack: () -> Unit = {
        if (screen == OnboardingStep.PUCK && enrolling) onCancelEnrollment()
        steps.previous(screen)?.let { screen = it } ?: onBackAtStart()
    }
    BackHandler { goBack() }

    // First-run setup shows every step. Setup entered from a start request
    // continues only with steps that still need the user.
    val nextStep = if (initialStep == OnboardingStep.INTRO) {
        steps.next(screen)
    } else {
        steps.nextPending(screen) { step ->
            when (step) {
                OnboardingStep.INTRO -> true
                OnboardingStep.PUCK -> protection.puckReady
                OnboardingStep.HYPEROS -> hyperOsReady
                OnboardingStep.GUARD -> protection.accessibilityEnabled
                OnboardingStep.ACTIVITY -> protection.usageAccessGranted
                OnboardingStep.NOTIFICATIONS -> true
            }
        }
    }
    val isLastStep = nextStep == null
    val advance: () -> Unit = {
        nextStep?.let { screen = it } ?: onComplete()
    }
    // Allowing or declining both move on: notifications are optional.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        onNotificationPermissionResult()
        advance()
    }
    val continueLabel = if (isLastStep) R.string.onboarding_finish_action else R.string.onboarding_continue

    val title = when (screen) {
        OnboardingStep.INTRO -> R.string.dashboard_headline
        OnboardingStep.PUCK -> R.string.onboarding_puck_title
        OnboardingStep.GUARD -> R.string.onboarding_guard_title
        OnboardingStep.ACTIVITY -> R.string.onboarding_activity_title
        OnboardingStep.HYPEROS -> R.string.onboarding_hyperos_title
        OnboardingStep.NOTIFICATIONS -> R.string.onboarding_notifications_title
    }
    val description = when (screen) {
        OnboardingStep.INTRO -> R.string.onboarding_intro_body
        OnboardingStep.PUCK -> R.string.onboarding_puck_body
        OnboardingStep.GUARD -> R.string.onboarding_guard_body
        OnboardingStep.ACTIVITY -> R.string.onboarding_activity_body
        OnboardingStep.HYPEROS -> R.string.onboarding_hyperos_body
        OnboardingStep.NOTIFICATIONS -> R.string.onboarding_notifications_body
    }
    val primaryLabel = when (screen) {
        OnboardingStep.INTRO -> R.string.onboarding_intro_action

        OnboardingStep.PUCK -> when {
            !protection.nfcAvailable -> continueLabel
            !protection.nfcEnabled -> R.string.onboarding_nfc_action
            protection.hasPairedPuck -> continueLabel
            enrolling -> R.string.onboarding_puck_waiting
            else -> R.string.onboarding_puck_action
        }

        OnboardingStep.GUARD -> if (protection.accessibilityEnabled) continueLabel else R.string.onboarding_guard_action

        OnboardingStep.ACTIVITY ->
            if (protection.usageAccessGranted) continueLabel else R.string.onboarding_activity_action

        OnboardingStep.HYPEROS -> continueLabel

        OnboardingStep.NOTIFICATIONS ->
            if (protection.notificationsAllowed) continueLabel else R.string.onboarding_notifications_action
    }

    val primaryClick: () -> Unit = {
        when (screen) {
            OnboardingStep.INTRO -> advance()

            OnboardingStep.PUCK -> when {
                !protection.nfcAvailable -> advance()
                !protection.nfcEnabled -> onOpenNfcSettings()
                protection.hasPairedPuck -> advance()
                !enrolling -> onEnrollTag()
            }

            OnboardingStep.GUARD -> if (protection.accessibilityEnabled) advance() else onOpenAccessibilitySettings()

            OnboardingStep.ACTIVITY -> if (protection.usageAccessGranted) advance() else onOpenUsageAccessSettings()

            OnboardingStep.HYPEROS -> {
                if (hyperOsReady) {
                    advance()
                }
            }

            OnboardingStep.NOTIFICATIONS -> when {
                protection.notificationsAllowed -> advance()

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

                else -> advance()
            }
        }
    }

    // Only the intro and the optional notifications step can be skipped. Every
    // other requirement is mandatory. While a puck write is active, Cancel
    // remains available as an operation control.
    val showSecondary = screen == OnboardingStep.INTRO ||
        (screen == OnboardingStep.PUCK && enrolling) ||
        (screen == OnboardingStep.NOTIFICATIONS && !protection.notificationsAllowed)

    Scaffold(modifier = modifier, containerColor = NownBackground) { insets ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(insets)
                .padding(horizontal = 28.dp),
        ) {
            NownBrandHeader(
                modifier = Modifier.fillMaxWidth().height(68.dp),
                navigationIcon = {
                    if (screen != OnboardingStep.INTRO) {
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
                if (screen == OnboardingStep.INTRO) {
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
                    // The intro has no supporting content below its text.
                    OnboardingStep.INTRO -> Unit

                    OnboardingStep.PUCK -> {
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

                    OnboardingStep.GUARD -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            if (protection.accessibilityEnabled) {
                                R.string.onboarding_access_ready
                            } else {
                                R.string.onboarding_guard_note
                            },
                            good = protection.accessibilityEnabled,
                        )
                    }

                    OnboardingStep.ACTIVITY -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            if (protection.usageAccessGranted) {
                                R.string.onboarding_access_ready
                            } else {
                                R.string.onboarding_activity_note
                            },
                            good = protection.usageAccessGranted,
                        )
                    }

                    OnboardingStep.HYPEROS -> {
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
                            confirmText = if (protection.hyperOsAutostartConfirmed) {
                                null
                            } else {
                                stringResource(R.string.onboarding_hyperos_autostart_confirm_action)
                            },
                            onConfirm = onConfirmAutostart,
                        )
                        Spacer(Modifier.height(14.dp))
                        SupportingNote(
                            if (hyperOsReady) {
                                R.string.onboarding_hyperos_ready_note
                            } else {
                                R.string.onboarding_hyperos_note
                            },
                            good = hyperOsReady,
                        )
                    }

                    OnboardingStep.NOTIFICATIONS -> {
                        Spacer(Modifier.height(22.dp))
                        SupportingNote(
                            if (protection.notificationsAllowed) {
                                R.string.onboarding_notifications_ready
                            } else {
                                R.string.onboarding_notifications_note
                            },
                            good = protection.notificationsAllowed,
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
                        screen == OnboardingStep.PUCK && enrolling && !protection.hasPairedPuck -> false
                        screen == OnboardingStep.HYPEROS -> hyperOsReady
                        else -> true
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (showSecondary) {
                    TextButton(
                        onClick = {
                            when (screen) {
                                OnboardingStep.INTRO -> onComplete()
                                OnboardingStep.NOTIFICATIONS -> advance()
                                else -> onCancelEnrollment()
                            }
                        },
                        modifier = Modifier.padding(top = 6.dp),
                    ) {
                        Text(
                            text = stringResource(
                                when (screen) {
                                    OnboardingStep.INTRO -> R.string.onboarding_skip
                                    OnboardingStep.NOTIFICATIONS -> R.string.onboarding_not_now
                                    else -> R.string.cancel_button
                                },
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
