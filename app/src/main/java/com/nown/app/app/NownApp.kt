package com.nown.app.app

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.DisposableEffect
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
import com.nown.app.core.util.formatMinutes
import com.nown.app.core.util.isNownAccessibilityEnabled
import com.nown.app.core.util.isNownUsageAccessGranted
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.feature.apppicker.AppPickerScreen
import com.nown.app.feature.dashboard.DashboardScreen
import com.nown.app.feature.dashboard.DashboardUiState
import com.nown.app.feature.onboarding.NownOnboardingScreen
import com.nown.app.feature.session.ActiveSessionScreen
import com.nown.app.feature.settings.SettingsScreen
import kotlinx.coroutines.launch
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
    onOpenUnusedAppSettings: () -> Unit,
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
    val sessionRuntimeCoordinator = container.sessionRuntimeCoordinator
    val startSessionCoordinator = container.startSessionCoordinator
    val settingsRepository = container.settingsRepository
    val statsRepository = container.statsRepository
    val nfcRepository = container.nfcRepository
    val deviceProfile = container.deviceProfile
    val appRepository = container.appRepository
    val unusedAppRestrictionsMonitor = container.unusedAppRestrictionsMonitor
    val unusedAppRestrictionsState by unusedAppRestrictionsMonitor.state.collectAsState()
    val scope = rememberCoroutineScope()
    var resolvingStart by remember { mutableStateOf(false) }

    var selected by remember(refresh) { mutableStateOf(settingsRepository.selectedPackages()) }
    var durationMinutes by remember(refresh) { mutableStateOf(settingsRepository.defaultDurationMinutes()) }
    val uiState = rememberSaveable(saver = NownUiState.Saver) {
        NownUiState(
            initialScreen = if (settingsRepository.onboardingCompleted()) {
                NownScreen.DASHBOARD
            } else {
                NownScreen.ONBOARDING
            },
        )
    }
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

    fun requestStartDestination(onResolved: (StartSessionDestination) -> Unit) {
        if (resolvingStart) return
        resolvingStart = true
        scope.launch {
            try {
                val destination = startSessionCoordinator.freshDestination()
                if (sessionRepository.isActive()) {
                    uiState.reconcileDialogWithSession(sessionActive = true)
                    onRefresh()
                } else {
                    onResolved(destination)
                }
            } finally {
                resolvingStart = false
            }
        }
    }

    fun openAutostartSettingsForReview() {
        // HyperOS does not expose a trustworthy read API for this OEM setting.
        // Opening the screen invalidates the previous confirmation so the user
        // explicitly reconfirms the state after returning to Nown.
        settingsRepository.setHyperOsAutostartConfirmed(false)
        onRefresh()
        onOpenAutostartSettings()
    }

    // External entry points (currently NFC) deliver one typed, non-persistent UI request.
    // Keeping this out of SharedPreferences prevents stale commands from replaying after process death.
    LaunchedEffect(refresh, pendingUiAction) {
        pendingUiAction?.let { action ->
            val wasActive = sessionRepository.isActive()
            // End requests never wait for a start prerequisite check.
            val destination = if (action == PendingUiAction.END_CONFIRM || wasActive) {
                StartSessionDestination.CONFIRM
            } else {
                startSessionCoordinator.freshDestination()
            }
            uiState.consumePendingAction(
                action = action,
                sessionActive = wasActive || sessionRepository.isActive(),
                currentStartDestination = { destination },
            )
            onPendingUiActionConsumed()
        }
    }

    val session = sessionRepository.activeSession()
    val active = sessionRepository.isActive(now)

    LaunchedEffect(active) {
        uiState.reconcileDialogWithSession(active)
    }

    LaunchedEffect(active, now) {
        if (!active && sessionRepository.activeSession() != null && sessionRuntimeCoordinator.finishExpired(now)) {
            onRefresh()
        }
    }

    BackHandler(enabled = uiState.screen != NownScreen.ONBOARDING && uiState.dialog == null) {
        if (uiState.screen != NownScreen.DASHBOARD) uiState.showDashboard()
    }

    when (uiState.dialog) {
        NownDialog.END_CONFIRM -> if (active) {
            AlertDialog(
                onDismissRequest = { uiState.dismissDialog() },
                title = { Text(stringResource(R.string.end_session_confirm_title)) },
                text = { Text(stringResource(R.string.end_session_confirm_text)) },
                confirmButton = {
                    Button(
                        onClick = {
                            sessionRuntimeCoordinator.finish()
                            uiState.dismissDialog()
                            onRefresh()
                        },
                    ) {
                        Text(stringResource(R.string.end_session_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { uiState.dismissDialog() }) {
                        Text(stringResource(R.string.keep_session_action))
                    }
                },
            )
        }

        NownDialog.START_CONFIRM -> if (!active) {
            AlertDialog(
                onDismissRequest = { uiState.dismissDialog() },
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
                        enabled = !resolvingStart,
                        onClick = {
                            // Revalidate at the moment of commitment. Permissions, NFC or selected
                            // apps may have changed while the confirmation dialog was visible.
                            val confirmationRevision = uiState.dialogRevision
                            requestStartDestination { destination ->
                                // Cancel/dismiss during the asynchronous check must still cancel start.
                                if (uiState.isCurrentStartConfirmation(confirmationRevision)) {
                                    if (destination != StartSessionDestination.CONFIRM) {
                                        uiState.routeStartDestination(destination)
                                    } else {
                                        // Reader mode must not consume the next puck tap as enrollment.
                                        onCancelEnrollment()
                                        sessionRuntimeCoordinator.start(settingsRepository.defaultDurationMinutes())
                                        uiState.dismissDialog()
                                        uiState.showDashboard()
                                        onRefresh()
                                    }
                                }
                            }
                        },
                    ) {
                        Text(stringResource(R.string.start_session_confirm_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { uiState.dismissDialog() }) {
                        Text(stringResource(R.string.not_yet_button))
                    }
                },
            )
        }

        null -> Unit
    }

    if (uiState.screen == NownScreen.ONBOARDING) {
        NownOnboardingScreen(
            initialScreen = uiState.onboardingStartScreen,
            unusedAppRestrictionsState = unusedAppRestrictionsState,
            onOpenUnusedAppSettings = onOpenUnusedAppSettings,
            onRetryUnusedAppCheck = { unusedAppRestrictionsMonitor.refresh() },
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
                uiState.finishOnboarding()
            },
            onBackAtStart = {
                settingsRepository.setOnboardingCompleted(true)
                uiState.finishOnboarding()
            },
        )
        return
    }

    if (uiState.screen == NownScreen.SETTINGS) {
        // Enrollment belongs to this screen. Dispose on toolbar/system Back,
        // external navigation, or Activity recreation without clearing the paired puck.
        DisposableEffect(Unit) {
            onDispose { onCancelEnrollment() }
        }
        SettingsScreen(
            unusedAppRestrictionsState = unusedAppRestrictionsState,
            onOpenUnusedAppSettings = onOpenUnusedAppSettings,
            onRetryUnusedAppCheck = { unusedAppRestrictionsMonitor.refresh() },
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
            onBack = uiState::showDashboard,
        )
        return
    }

    if (uiState.screen == NownScreen.APP_PICKER) {
        // Loading icons is relatively expensive; only do it while the picker is actually visible.
        val apps = remember(refresh) { appRepository.loadLaunchableApps() }
        AppPickerScreen(
            apps = apps,
            initialSelected = selected,
            onBack = uiState::showDashboard,
            onSelectionChanged = {
                selected = it
                settingsRepository.setSelectedPackages(it)
            },
        )
        return
    }

    if (active && session != null) {
        ActiveSessionScreen(
            unusedAppRestrictionsState = unusedAppRestrictionsState,
            onOpenUnusedAppSettings = onOpenUnusedAppSettings,
            onRetryUnusedAppCheck = { unusedAppRestrictionsMonitor.refresh() },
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
                sessionRuntimeCoordinator.emergencyUnlock()
                onRefresh()
            },
        )
        return
    }

    DashboardScreen(
        state = DashboardUiState(
            unusedAppRestrictionsReady = unusedAppRestrictionsState.isReady,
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
        onOpenSettings = uiState::openSettings,
        onDurationChanged = {
            durationMinutes = it
            settingsRepository.setDefaultDurationMinutes(it)
        },
        onChooseApps = uiState::openAppPicker,
        startPending = resolvingStart,
        onStartFocus = {
            requestStartDestination { destination ->
                if (uiState.screen == NownScreen.DASHBOARD && uiState.dialog == null) {
                    uiState.routeStartDestination(destination)
                }
            }
        },
    )
}
