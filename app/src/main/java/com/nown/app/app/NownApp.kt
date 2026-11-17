package com.nown.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nown.app.R
import com.nown.app.core.ui.minutesText
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.feature.apppicker.AppPickerItem
import com.nown.app.feature.apppicker.AppPickerScreen
import com.nown.app.feature.dashboard.DashboardScreen
import com.nown.app.feature.dashboard.DashboardUiState
import com.nown.app.feature.onboarding.NownOnboardingScreen
import com.nown.app.feature.session.ActiveSessionScreen
import com.nown.app.feature.settings.SettingsScreen
import com.nown.app.nfc.EnrollResult
import com.nown.app.nfc.EnrollmentStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun NownApp(
    controller: NownAppController,
    enrollment: EnrollmentStatus,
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
) {
    val context = LocalContext.current
    val enrolling = enrollment == EnrollmentStatus.Waiting
    val enrollmentMessage = enrollmentMessage(enrollment)

    // Read again after every stored change, whoever made it (this UI, the blocker,
    // session expiry, pairing), and after every controller.refreshSystem(). The
    // first value is read here so no screen starts empty; later reads run off the
    // main thread. Collection pauses while Nown is in the background, so writes
    // made there (blocked attempts) cost no reads; returning reads once.
    val initialState = remember(controller) { controller.currentState() }
    val state by controller.state.collectAsStateWithLifecycle(initialValue = initialState)

    // Local copies answer the user's input at once; each stored value replaces them.
    var selected by remember(state.selectedPackages) { mutableStateOf(state.selectedPackages) }
    var durationMinutes by remember(state.defaultDurationMinutes) { mutableIntStateOf(state.defaultDurationMinutes) }
    val uiState = rememberSaveable(saver = NownUiState.Saver) {
        NownUiState(initialScreen = controller.initialScreen())
    }

    // Drop selected apps that were uninstalled or became protected. Querying the
    // package manager (and resolving labels for protected apps) is slow, so it runs
    // off the main thread; the result is applied only if the selection did not
    // change in the meantime.
    LaunchedEffect(state.systemRevision) {
        val snapshot = selected
        val cleaned = withContext(Dispatchers.IO) { controller.cleanSelection(snapshot) }
        if (cleaned != snapshot && selected == snapshot) {
            selected = cleaned
            controller.setSelectedPackages(cleaned)
        }
    }

    // The app list lives here, above the picker branch, so it survives leaving the
    // picker and coming back; the picker shows it at once and reloads quietly. It is
    // held by the Activity's composition, not the process-wide container, so the
    // icons are not kept in memory while a session runs in the background.
    var launchableApps by remember { mutableStateOf<List<AppPickerItem>?>(null) }

    val protection = state.protection

    fun openAutostartSettingsForReview() {
        controller.reviewAutostart()
        onOpenAutostartSettings()
    }

    fun completeOnboarding() {
        controller.completeOnboarding()
        uiState.finishOnboarding()
    }

    // Effects below restart only when their keys change. They call the latest
    // callbacks, not the ones captured when they started.
    val currentOnPendingUiActionConsume by rememberUpdatedState(onPendingUiActionConsume)
    val currentOnCancelEnrollment by rememberUpdatedState(onCancelEnrollment)

    // External entry points (currently NFC) deliver one typed, non-persistent UI request.
    // Keeping this out of SharedPreferences prevents stale commands from replaying after process death.
    LaunchedEffect(state.systemRevision, pendingUiAction) {
        pendingUiAction?.let { action ->
            uiState.consumePendingAction(
                action = action,
                sessionActive = controller.isSessionActive(),
                currentStartDestination = controller::startDestination,
            )
            currentOnPendingUiActionConsume()
        }
    }

    // The stored session includes one that expired but is not finished yet, so the
    // ticker keeps running until the expiry below has finished it.
    val storedSession = state.storedSession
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
    val activeSession = storedSession?.takeIf { it.isActiveAt(now) }
    val active = activeSession != null

    LaunchedEffect(active) {
        uiState.reconcileDialogWithSession(active)
    }

    LaunchedEffect(active, now) {
        if (!active && storedSession != null) controller.finishExpiredSession(now)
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
                            controller.endSession()
                            uiState.dismissDialog()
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
                            LocalResources.current.minutesText(durationMinutes),
                        ),
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            when (val confirmation = controller.confirmStart()) {
                                is StartConfirmation.Reroute -> uiState.routeStartDestination(confirmation.destination)

                                is StartConfirmation.Started -> {
                                    // Reader mode must not consume the next puck tap as enrollment.
                                    onCancelEnrollment()
                                    uiState.dismissDialog()
                                    uiState.showDashboard()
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
            onConfirmAutostart = controller::confirmAutostart,
            // Notification permission has no change signal.
            onNotificationPermissionResult = controller::refreshSystem,
            onComplete = ::completeOnboarding,
            onBackAtStart = ::completeOnboarding,
        )
        return
    }

    if (uiState.screen == NownScreen.SETTINGS) {
        // Enrollment belongs to this screen. Dispose on toolbar/system Back,
        // external navigation, or Activity recreation without clearing the paired puck.
        DisposableEffect(Unit) {
            onDispose { currentOnCancelEnrollment() }
        }
        val unusedAppRestrictionsState by controller.unusedAppRestrictions.collectAsState()
        SettingsScreen(
            unusedAppRestrictionsState = unusedAppRestrictionsState,
            onOpenUnusedAppSettings = onOpenUnusedAppSettings,
            onRetryUnusedAppCheck = controller::refreshUnusedAppRestrictions,
            onOpenNotificationSettings = onOpenNotificationSettings,
            protection = protection,
            tagDisplayId = state.pairedPuckId,
            deviceName = controller.deviceName,
            enrolling = enrolling,
            enrollmentMessage = enrollmentMessage,
            onEnrollTag = onEnrollTag,
            onOpenNfcSettings = onOpenNfcSettings,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenUsageAccessSettings = onOpenUsageAccessSettings,
            onOpenAppSettings = onOpenAppSettings,
            onOpenAutostartSettings = ::openAutostartSettingsForReview,
            onConfirmAutostart = controller::confirmAutostart,
            onBack = uiState::showDashboard,
        )
        return
    }

    if (uiState.screen == NownScreen.APP_PICKER) {
        // Loading labels and icons is expensive: do it off the main thread and only
        // while the picker is visible. Opening the picker and resuming both reload,
        // while the previous list stays visible.
        LaunchedEffect(state.systemRevision) {
            launchableApps = withContext(Dispatchers.IO) {
                controller.loadLaunchableApps().map { AppPickerItem(it.app, it.icon?.asImageBitmap()) }
            }
        }
        AppPickerScreen(
            apps = launchableApps,
            initialSelected = selected,
            onBack = uiState::showDashboard,
            onSelectionChange = {
                selected = it
                controller.setSelectedPackages(it)
            },
        )
        return
    }

    if (activeSession != null) {
        ActiveSessionScreen(
            remainingMillis = activeSession.remainingMillisAt(now),
            session = activeSession,
            selectedCount = state.selectedPackages.size,
            tagId = state.pairedPuckId,
            protection = protection,
            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
            onOpenUsageAccessSettings = onOpenUsageAccessSettings,
            onOpenNfcSettings = onOpenNfcSettings,
            onOpenAppSettings = onOpenAppSettings,
            onOpenAutostartSettings = ::openAutostartSettingsForReview,
            onEmergencyExit = controller::emergencyUnlock,
        )
        return
    }

    DashboardScreen(
        state = DashboardUiState(
            durationMinutes = durationMinutes,
            selectedCount = selected.size,
            protection = protection,
            tagDisplayId = state.pairedPuckId,
            stats = state.stats,
            appVersion = remember(context) {
                runCatching {
                    context.packageManager.getPackageInfo(context.packageName, 0).versionName
                }.getOrNull().orEmpty()
            },
        ),
        onOpenSettings = uiState::openSettings,
        onDurationChange = {
            durationMinutes = it
            controller.setDefaultDurationMinutes(it)
        },
        onChooseApps = uiState::openAppPicker,
        onStartFocus = { uiState.routeStartDestination(controller.startDestination()) },
    )
}

/** Current wall-clock time. Passing [tick] makes the caller recompose whenever it changes. */
@Suppress("UNUSED_PARAMETER")
private fun currentTimeMillis(tick: Int): Long = System.currentTimeMillis()

/** What the puck pairing shows under its button; null while nothing is going on. */
@Composable
@ReadOnlyComposable
private fun enrollmentMessage(status: EnrollmentStatus): String? = when (status) {
    EnrollmentStatus.Idle -> null

    EnrollmentStatus.NoNfcHardware -> stringResource(R.string.msg_no_nfc_hardware)

    EnrollmentStatus.NfcOff -> stringResource(R.string.msg_turn_on_nfc)

    EnrollmentStatus.Waiting -> stringResource(R.string.msg_hold_nfc_puck)

    is EnrollmentStatus.Finished -> when (val result = status.result) {
        is EnrollResult.Success -> stringResource(R.string.msg_puck_connected_success, result.displayId)
        EnrollResult.WriteProtected -> stringResource(R.string.msg_nfc_write_protected)
        EnrollResult.InsufficientStorage -> stringResource(R.string.msg_nfc_insufficient_storage)
        EnrollResult.NotSupported -> stringResource(R.string.msg_nfc_not_supported)
        is EnrollResult.Failed -> stringResource(R.string.msg_puck_write_failed, result.reason)
    }
}
