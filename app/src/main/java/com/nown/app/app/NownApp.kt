package com.nown.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.nown.app.R
import com.nown.app.core.util.formatMinutes
import com.nown.app.domain.model.LaunchableApp
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.feature.apppicker.AppPickerScreen
import com.nown.app.feature.dashboard.DashboardScreen
import com.nown.app.feature.dashboard.DashboardUiState
import com.nown.app.feature.onboarding.NownOnboardingScreen
import com.nown.app.feature.session.ActiveSessionScreen
import com.nown.app.feature.settings.SettingsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun NownApp(
    refresh: Int,
    enrolling: Boolean,
    enrollmentMessage: String?,
    pendingUiAction: PendingUiAction?,
    onPendingUiActionConsume: () -> Unit,
    onEnrollTag: () -> Unit,
    onCancelEnrollment: () -> Unit,
    onOpenUnusedAppSettings: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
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

    var selected by remember(refresh) { mutableStateOf(settingsRepository.selectedPackages()) }
    var durationMinutes by remember(refresh) { mutableIntStateOf(settingsRepository.defaultDurationMinutes()) }
    val uiState = rememberSaveable(saver = NownUiState.Saver) {
        NownUiState(
            initialScreen = if (settingsRepository.onboardingCompleted()) {
                NownScreen.DASHBOARD
            } else {
                NownScreen.ONBOARDING
            },
        )
    }

    // Drop selected apps that were uninstalled or became protected. Querying the
    // package manager (and resolving labels for protected apps) is slow, so it runs
    // off the main thread; the result is applied only if the selection did not
    // change in the meantime.
    LaunchedEffect(refresh) {
        val snapshot = selected
        val cleaned = withContext(Dispatchers.IO) {
            val installed = appRepository.loadLaunchablePackageNames()
            snapshot.filterTo(mutableSetOf()) { it in installed && appRepository.isBlockablePackage(it) }
        }
        if (cleaned != snapshot && selected == snapshot) {
            selected = cleaned
            settingsRepository.setSelectedPackages(cleaned)
        }
    }

    // Every change to these inputs (permissions, NFC, puck pairing, HyperOS
    // confirmation) is followed by a refresh, so one read per refresh suffices.
    val protection = remember(refresh) { container.protectionStatusReader.read() }

    fun currentStartDestination(): StartSessionDestination = startSessionCoordinator.currentDestination()

    fun openAutostartSettingsForReview() {
        // HyperOS does not expose a trustworthy read API for this OEM setting.
        // Opening the screen invalidates the previous confirmation so the user
        // explicitly reconfirms the state after returning to Nown.
        settingsRepository.setHyperOsAutostartConfirmed(false)
        onRefresh()
        onOpenAutostartSettings()
    }

    // Effects below restart only when their keys change. They call the latest
    // callbacks, not the ones captured when they started.
    val currentOnPendingUiActionConsume by rememberUpdatedState(onPendingUiActionConsume)
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentOnCancelEnrollment by rememberUpdatedState(onCancelEnrollment)

    // External entry points (currently NFC) deliver one typed, non-persistent UI request.
    // Keeping this out of SharedPreferences prevents stale commands from replaying after process death.
    LaunchedEffect(refresh, pendingUiAction) {
        pendingUiAction?.let { action ->
            uiState.consumePendingAction(
                action = action,
                sessionActive = sessionRepository.isActive(),
                currentStartDestination = ::currentStartDestination,
            )
            currentOnPendingUiActionConsume()
        }
    }

    // The stored session includes one that expired but is not finished yet, so the
    // ticker keeps running until the expiry below has finished it.
    val storedSession = sessionRepository.storedSession()
    // Recompose once per second only while a session exists (countdown, expiry).
    // Without a session the idle dashboard no longer recomposes every second; the
    // clock is still read fresh on every recomposition, so it is never stale.
    // Each tick lands where the remaining whole seconds change, so the shown value
    // is never up to a second behind and expiry is handled on time.
    val secondTick by produceState(initialValue = 0, key1 = storedSession) {
        val session = storedSession ?: return@produceState
        while (true) {
            delay(session.millisUntilNextSecondAt(System.currentTimeMillis()))
            value++
        }
    }
    val now = currentTimeMillis(secondTick)
    val activeSession = sessionRepository.activeSession(now)
    val active = activeSession != null

    LaunchedEffect(active) {
        uiState.reconcileDialogWithSession(active)
    }

    LaunchedEffect(active, now) {
        if (!active && storedSession != null && sessionRuntimeCoordinator.finishExpired(now)) {
            currentOnRefresh()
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
                        onClick = {
                            // Revalidate at the moment of commitment. Permissions, NFC or selected
                            // apps may have changed while the confirmation dialog was visible.
                            val destination = currentStartDestination()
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
            initialStep = uiState.onboardingStartStep,
            protection = protection,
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
            onNotificationPermissionResult = onRefresh,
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
            onDispose { currentOnCancelEnrollment() }
        }
        val unusedAppRestrictionsState by container.unusedAppRestrictionsMonitor.state.collectAsState()
        SettingsScreen(
            unusedAppRestrictionsState = unusedAppRestrictionsState,
            onOpenUnusedAppSettings = onOpenUnusedAppSettings,
            onRetryUnusedAppCheck = { container.unusedAppRestrictionsMonitor.refresh() },
            onOpenNotificationSettings = onOpenNotificationSettings,
            protection = protection,
            tagDisplayId = nfcRepository.displayId(),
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
        // Loading labels and icons is expensive: do it off the main thread and only
        // while the picker is visible. A reload on resume keeps showing the previous list.
        val apps by produceState<List<LaunchableApp>?>(initialValue = null, key1 = refresh) {
            value = withContext(Dispatchers.IO) { appRepository.loadLaunchableApps() }
        }
        AppPickerScreen(
            apps = apps,
            initialSelected = selected,
            onBack = uiState::showDashboard,
            onSelectionChange = {
                selected = it
                settingsRepository.setSelectedPackages(it)
            },
        )
        return
    }

    if (activeSession != null) {
        ActiveSessionScreen(
            remainingMillis = sessionRepository.remainingMillis(now),
            session = activeSession,
            selectedCount = settingsRepository.selectedPackages().size,
            tagId = nfcRepository.displayId(),
            protection = protection,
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
            durationMinutes = durationMinutes,
            selectedCount = selected.size,
            protection = protection,
            tagDisplayId = nfcRepository.displayId(),
            stats = statsRepository.stats(),
            appVersion = remember(context) {
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName
                }.getOrNull().orEmpty()
            },
        ),
        onOpenSettings = uiState::openSettings,
        onDurationChange = {
            durationMinutes = it
            settingsRepository.setDefaultDurationMinutes(it)
        },
        onChooseApps = uiState::openAppPicker,
        onStartFocus = { uiState.routeStartDestination(currentStartDestination()) },
    )
}

/** Current wall-clock time. Passing [tick] makes the caller recompose whenever it changes. */
@Suppress("UNUSED_PARAMETER")
private fun currentTimeMillis(tick: Int): Long = System.currentTimeMillis()
