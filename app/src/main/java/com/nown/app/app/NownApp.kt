package com.nown.app.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nown.app.R
import com.nown.app.blocking.service.SessionForegroundService
import com.nown.app.core.util.formatMinutes
import com.nown.app.core.util.isNownAccessibilityEnabled
import com.nown.app.core.util.isNownUsageAccessGranted
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.onboardingScreen
import com.nown.app.domain.usecase.resolveStartSessionDestination
import com.nown.app.feature.apppicker.AppPickerScreen
import com.nown.app.feature.dashboard.DashboardScreen
import com.nown.app.feature.dashboard.DashboardUiState
import com.nown.app.feature.onboarding.NownOnboardingScreen
import com.nown.app.feature.session.ActiveSessionScreen
import com.nown.app.feature.settings.SettingsScreen
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@Composable
fun NownApp(
    refresh: Int,
    nfcAvailable: Boolean,
    nfcEnabled: Boolean,
    enrolling: Boolean,
    enrollmentMessage: String?,
    pendingUiAction: PendingUiAction?,
    onPendingUiActionConsumed: () -> Unit,
    onEnrollTag: () -> Unit,
    onCancelEnrollment: () -> Unit,
    onOpenNfcSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenUsageAccessSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAutostartSettings: () -> Unit,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val container = remember { (context.applicationContext as NownApplication).container }
    val sessionRepository = container.sessionRepository
    val settingsRepository = container.settingsRepository
    val statsRepository = container.statsRepository
    val nfcRepository = container.nfcRepository
    val deviceProfile = container.deviceProfile
    val appRepository = container.appRepository

    var selected by remember(refresh) { mutableStateOf(settingsRepository.selectedPackages()) }
    var durationMinutes by remember(refresh) { mutableStateOf(settingsRepository.defaultDurationMinutes()) }
    var screen by rememberSaveable {
        mutableStateOf(
            if (settingsRepository.onboardingCompleted()) NownScreen.DASHBOARD else NownScreen.ONBOARDING,
        )
    }
    var dialog by remember { mutableStateOf<NownDialog?>(null) }
    var onboardingStartScreen by rememberSaveable { mutableStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val availablePackageNames = remember(refresh) { appRepository.loadLaunchablePackageNames() }

    LaunchedEffect(refresh, availablePackageNames) {
        val cleaned = selected
            .filterTo(mutableSetOf()) { it in availablePackageNames && appRepository.isBlockablePackage(it) }
        if (cleaned != selected) {
            selected = cleaned
            settingsRepository.setSelectedPackages(cleaned)
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1.seconds)
        }
    }

    val accessibilityEnabled = remember(refresh) { isNownAccessibilityEnabled(context) }
    val usageAccessGranted = remember(refresh) { isNownUsageAccessGranted(context) }
    val hasNfcTag = nfcRepository.hasPairedPuck()
    val isIgnoringBattery = remember(refresh) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
    }
    val hyperOsAutostartConfirmed = remember(refresh) {
        settingsRepository.hyperOsAutostartConfirmed()
    }

    fun currentStartDestination(): StartSessionDestination = resolveStartSessionDestination(
        hasSelectedApps = settingsRepository.selectedPackages().isNotEmpty(),
        accessibilityEnabled = isNownAccessibilityEnabled(context),
        usageAccessGranted = isNownUsageAccessGranted(context),
        nfcReady = nfcAvailable && (android.nfc.NfcAdapter.getDefaultAdapter(context)?.isEnabled == true) && nfcRepository.hasPairedPuck(),
        hyperosReady = !deviceProfile.isXiaomiFamily || run {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
            val batteryReady = powerManager?.isIgnoringBatteryOptimizations(context.packageName) ?: true
            batteryReady && settingsRepository.hyperOsAutostartConfirmed()
        },
    )

    fun openAutostartSettingsForReview() {
        // HyperOS does not expose a trustworthy read API for this OEM setting.
        // Opening the screen invalidates the previous confirmation so the user
        // explicitly reconfirms the state after returning to Nown.
        settingsRepository.setHyperOsAutostartConfirmed(false)
        onRefresh()
        onOpenAutostartSettings()
    }

    fun routeStartDestination(destination: StartSessionDestination) {
        dialog = null
        when (destination) {
            StartSessionDestination.APP_PICKER -> screen = NownScreen.APP_PICKER
            StartSessionDestination.CONFIRM -> dialog = NownDialog.START_CONFIRM
            else -> destination.onboardingScreen()?.let { onboardingScreen ->
                onboardingStartScreen = onboardingScreen
                screen = NownScreen.ONBOARDING
            }
        }
    }

    fun consumePendingAction(action: PendingUiAction) {
        when (action) {
            PendingUiAction.APP_PICKER -> screen = NownScreen.APP_PICKER
            PendingUiAction.START_CONFIRM -> {
                screen = NownScreen.DASHBOARD
                routeStartDestination(currentStartDestination())
            }
            PendingUiAction.END_CONFIRM -> {
                if (sessionRepository.isActive()) {
                    screen = NownScreen.DASHBOARD
                    dialog = NownDialog.END_CONFIRM
                }
            }
            PendingUiAction.ONBOARDING_PUCK -> {
                onboardingStartScreen = 1
                screen = NownScreen.ONBOARDING
            }
            PendingUiAction.ONBOARDING_GUARD -> {
                onboardingStartScreen = 2
                screen = NownScreen.ONBOARDING
            }
            PendingUiAction.ONBOARDING_ACTIVITY -> {
                onboardingStartScreen = 3
                screen = NownScreen.ONBOARDING
            }
            PendingUiAction.ONBOARDING_HYPEROS -> {
                onboardingStartScreen = 4
                screen = NownScreen.ONBOARDING
            }
        }
    }

    // External entry points (currently NFC) deliver one typed, non-persistent UI request.
    // Keeping this out of SharedPreferences prevents stale commands from replaying after process death.
    LaunchedEffect(refresh, pendingUiAction) {
        pendingUiAction?.let { action ->
            consumePendingAction(action)
            onPendingUiActionConsumed()
        }
    }

    val session = sessionRepository.activeSession()
    val active = sessionRepository.isActive(now)

    LaunchedEffect(active) {
        when {
            active && dialog == NownDialog.START_CONFIRM -> dialog = null
            !active && dialog == NownDialog.END_CONFIRM -> dialog = null
        }
    }

    LaunchedEffect(active, now) {
        if (!active && sessionRepository.activeSession() != null && sessionRepository.finishExpired(now)) {
            SessionForegroundService.stop(context)
            onRefresh()
        }
    }

    BackHandler(enabled = screen != NownScreen.ONBOARDING && dialog == null) {
        if (screen != NownScreen.DASHBOARD) screen = NownScreen.DASHBOARD
    }

    when (dialog) {
        NownDialog.END_CONFIRM -> if (active) {
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.end_session_confirm_title)) },
                text = { Text(stringResource(R.string.end_session_confirm_text)) },
                confirmButton = {
                    Button(
                        onClick = {
                            sessionRepository.finish()
                            SessionForegroundService.stop(context)
                            dialog = null
                            onRefresh()
                        },
                    ) {
                        Text(stringResource(R.string.end_session_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialog = null }) {
                        Text(stringResource(R.string.keep_session_action))
                    }
                },
            )
        }

        NownDialog.START_CONFIRM -> if (!active) {
            AlertDialog(
                onDismissRequest = { dialog = null },
                title = { Text(stringResource(R.string.start_presence_title)) },
                text = {
                    Text(
                        stringResource(
                            R.string.start_presence_confirm,
                            formatMinutes(settingsRepository.defaultDurationMinutes()),
                        ),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            // Revalidate at the moment of commitment. Permissions, NFC or selected
                            // apps may have changed while the confirmation dialog was visible.
                            val destination = currentStartDestination()
                            if (destination != StartSessionDestination.CONFIRM) {
                                routeStartDestination(destination)
                            } else {
                                sessionRepository.start(settingsRepository.defaultDurationMinutes())
                                SessionForegroundService.start(context)
                                dialog = null
                                screen = NownScreen.DASHBOARD
                                onRefresh()
                            }
                        },
                    ) {
                        Text(stringResource(R.string.start_session_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { dialog = null }) {
                        Text(stringResource(R.string.not_yet_button))
                    }
                },
            )
        }

        null -> Unit
    }

    if (screen == NownScreen.ONBOARDING) {
        NownOnboardingScreen(
            initialScreen = onboardingStartScreen,
            isXiaomiFamily = deviceProfile.isXiaomiFamily,
            isIgnoringBattery = isIgnoringBattery,
            hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
            nfcAvailable = nfcAvailable,
            nfcEnabled = nfcEnabled,
            hasNfcTag = hasNfcTag,
            accessibilityEnabled = accessibilityEnabled,
            usageAccessGranted = usageAccessGranted,
            enrolling = enrolling,
            enrollmentMessage = enrollmentMessage,
            onEnrollTag = onEnrollTag,
            onCancelEnrollment = onCancelEnrollment,
            onOpenNfcSettings = onOpenNfcSettings,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenUsageAccessSettings = onOpenUsageAccessSettings,
            onOpenAppSettings = onOpenAppSettings,
            onOpenAutostartSettings = ::openAutostartSettingsForReview,
            onConfirmAutostart = {
                settingsRepository.setHyperOsAutostartConfirmed(true)
                onRefresh()
            },
            onComplete = {
                settingsRepository.setOnboardingCompleted(true)
                onboardingStartScreen = 0
                screen = NownScreen.DASHBOARD
            },
            onBackAtStart = {
                settingsRepository.setOnboardingCompleted(true)
                onboardingStartScreen = 0
                screen = NownScreen.DASHBOARD
            },
        )
        return
    }

    if (screen == NownScreen.SETTINGS) {
        SettingsScreen(
            nfcAvailable = nfcAvailable,
            nfcEnabled = nfcEnabled,
            hasNfcTag = hasNfcTag,
            tagDisplayId = nfcRepository.displayId(),
            accessibilityEnabled = accessibilityEnabled,
            usageAccessGranted = usageAccessGranted,
            isIgnoringBattery = isIgnoringBattery,
            hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
            deviceProfile = deviceProfile,
            enrolling = enrolling,
            enrollmentMessage = enrollmentMessage,
            onEnrollTag = onEnrollTag,
            onOpenNfcSettings = onOpenNfcSettings,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenUsageAccessSettings = onOpenUsageAccessSettings,
            onOpenAppSettings = onOpenAppSettings,
            onOpenAutostartSettings = ::openAutostartSettingsForReview,
            onConfirmAutostart = {
                settingsRepository.setHyperOsAutostartConfirmed(true)
                onRefresh()
            },
            onBack = { screen = NownScreen.DASHBOARD },
        )
        return
    }

    if (screen == NownScreen.APP_PICKER) {
        // Loading icons is relatively expensive; only do it while the picker is actually visible.
        val apps = remember(refresh) { appRepository.loadLaunchableApps() }
        AppPickerScreen(
            apps = apps,
            initialSelected = selected,
            onBack = { screen = NownScreen.DASHBOARD },
            onSelectionChanged = {
                selected = it
                settingsRepository.setSelectedPackages(it)
            },
        )
        return
    }

    if (active && session != null) {
        ActiveSessionScreen(
            remainingMillis = sessionRepository.remainingMillis(now),
            session = session,
            selectedCount = settingsRepository.selectedPackages().size,
            tagId = nfcRepository.displayId(),
            accessibilityEnabled = accessibilityEnabled,
            usageAccessGranted = usageAccessGranted,
            nfcAvailable = nfcAvailable,
            nfcEnabled = nfcEnabled,
            isXiaomiFamily = deviceProfile.isXiaomiFamily,
            isIgnoringBattery = isIgnoringBattery,
            hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenUsageAccessSettings = onOpenUsageAccessSettings,
            onOpenNfcSettings = onOpenNfcSettings,
            onOpenAppSettings = onOpenAppSettings,
            onOpenAutostartSettings = ::openAutostartSettingsForReview,
            onEmergencyExit = {
                sessionRepository.emergencyUnlock()
                SessionForegroundService.stop(context)
                onRefresh()
            },
        )
        return
    }

    DashboardScreen(
        state = DashboardUiState(
            durationMinutes = durationMinutes,
            selectedCount = selected.size,
            hasNfcTag = hasNfcTag,
            tagDisplayId = nfcRepository.displayId(),
            nfcEnabled = nfcEnabled,
            accessibilityEnabled = accessibilityEnabled,
            usageAccessGranted = usageAccessGranted,
            isXiaomiFamily = deviceProfile.isXiaomiFamily,
            isIgnoringBattery = isIgnoringBattery,
            hyperOsAutostartConfirmed = hyperOsAutostartConfirmed,
            stats = statsRepository.stats(),
            appVersion = remember(context) {
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName
                }.getOrNull().orEmpty()
            },
        ),
        onOpenSettings = { screen = NownScreen.SETTINGS },
        onDurationChanged = {
            durationMinutes = it
            settingsRepository.setDefaultDurationMinutes(it)
        },
        onChooseApps = { screen = NownScreen.APP_PICKER },
        onStartFocus = { routeStartDestination(currentStartDestination()) },
    )
}
