package com.nown.app.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.nfc.NfcAdapter
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import com.nown.app.core.ui.NownTheme
import com.nown.app.core.util.NownActions
import com.nown.app.device.HyperOsSettingsNavigator
import com.nown.app.device.appDetailsIntent
import com.nown.app.device.openSettingsPage
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.feature.onboarding.NownSplash
import com.nown.app.nfc.EnrollResult
import com.nown.app.nfc.NfcAvailability
import com.nown.app.nfc.NfcTagDispatchGuard
import com.nown.app.nfc.PuckEnrollment
import com.nown.app.nfc.vibratePuckSuccess
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    private val enrollment = PuckEnrollment()
    private val pendingUiAction = mutableStateOf<PendingUiAction?>(null)
    private var nfcAdapter: NfcAdapter? = null
    private var isResumedForUi = false

    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                val adapter = NfcAdapter.getDefaultAdapter(this@MainActivity)
                nfcAdapter = adapter
                val enabled = adapter?.isEnabled == true
                if (!enabled && enrollment.onNfcTurnedOff()) {
                    disableNfcReaderMode()
                }
                container.nownAppController.refreshSystem()
            }
        }
    }

    private val unusedAppSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        container.unusedAppRestrictionsMonitor.refresh()
        container.nownAppController.refreshSystem()
    }

    private fun openUnusedAppSettings() {
        val target = runCatching {
            IntentCompat.createManageUnusedAppRestrictionsIntent(this, packageName)
        }.getOrElse { appDetailsIntent() }
        openSettingsPage(target) { unusedAppSettingsLauncher.launch(it) }
    }

    private val container get() = (application as NownApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        captureUiAction(intent)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = true

        setContent {
            var showSplash by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) {
                delay(900.milliseconds)
                showSplash = false
            }

            NownTheme {
                if (showSplash) {
                    // The short splash has no previous page; don't close the app on Back.
                    BackHandler { }
                    NownSplash()
                } else {
                    nfcAdapter = NfcAdapter.getDefaultAdapter(this)
                    val enrollmentStatus by enrollment.status.collectAsState()
                    NownApp(
                        controller = container.nownAppController,
                        enrollment = enrollmentStatus,
                        onEnrollTag = ::beginEnrollment,
                        onCancelEnrollment = ::cancelEnrollment,
                        onOpenUnusedAppSettings = ::openUnusedAppSettings,
                        onOpenNotificationSettings = {
                            openSettingsPage(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                            )
                        },
                        onOpenNfcSettings = { openSettingsPage(Intent(Settings.ACTION_NFC_SETTINGS)) },
                        onOpenAccessibilitySettings = {
                            openSettingsPage(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        },
                        onOpenUsageAccessSettings = { openSettingsPage(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        pendingUiAction = pendingUiAction.value,
                        onPendingUiActionConsume = { pendingUiAction.value = null },
                        onOpenAppSettings = {
                            openSettingsPage(HyperOsSettingsNavigator.batteryIntent(this))
                        },
                        onOpenAutostartSettings = {
                            openSettingsPage(HyperOsSettingsNavigator.autostartIntent(this))
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureUiAction(intent)
        container.nownAppController.refreshSystem()
    }

    private fun captureUiAction(sourceIntent: Intent?) {
        val raw = sourceIntent?.getStringExtra(NownActions.EXTRA_UI_ACTION) ?: return
        pendingUiAction.value = runCatching { PendingUiAction.valueOf(raw) }.getOrNull()
        sourceIntent.removeExtra(NownActions.EXTRA_UI_ACTION)
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        // Permissions, NFC and battery settings may have changed in the system meanwhile.
        container.nownAppController.refreshSystem()
        runCatching {
            ContextCompat.registerReceiver(
                this,
                nfcStateReceiver,
                IntentFilter(NfcAdapter.ACTION_ADAPTER_STATE_CHANGED),
                ContextCompat.RECEIVER_EXPORTED,
            )
        }
        container.unusedAppRestrictionsMonitor.refresh()
        container.sessionRuntimeCoordinator.syncServiceState()
        if (enrollment.isListening) enableNfcReaderMode()
        isResumedForUi = true
        publishUiVisibility(!isInMultiWindowMode)
    }

    override fun onMultiWindowModeChanged(isInMultiWindowMode: Boolean, newConfig: Configuration) {
        super.onMultiWindowModeChanged(isInMultiWindowMode, newConfig)
        publishUiVisibility(isResumedForUi && !isInMultiWindowMode)
    }

    override fun onPause() {
        isResumedForUi = false
        publishUiVisibility(false)
        disableNfcReaderMode()
        runCatching { unregisterReceiver(nfcStateReceiver) }
        super.onPause()
    }

    /**
     * Tells the blocking service whether Nown fills the screen, so its overlay never
     * hides Nown, e.g. the end-session dialog after a puck tap on a blocked app.
     * In split screen a blocked app can be visible next to Nown, so Nown only
     * claims the screen outside multi-window mode.
     */
    private fun publishUiVisibility(visible: Boolean) {
        sendBroadcast(
            Intent(NownActions.ACTION_NOWN_UI_VISIBILITY)
                .setPackage(packageName)
                .putExtra(NownActions.EXTRA_VISIBLE, visible),
        )
    }

    private fun beginEnrollment() {
        val adapter = NfcAdapter.getDefaultAdapter(this) ?: nfcAdapter
        val nfc = when {
            adapter == null -> NfcAvailability.MISSING
            !adapter.isEnabled -> NfcAvailability.OFF
            else -> NfcAvailability.ON
        }
        if (enrollment.begin(nfc)) enableNfcReaderMode()
    }

    private fun cancelEnrollment() {
        enrollment.cancel()
        disableNfcReaderMode()
    }

    private fun enableNfcReaderMode() {
        val adapter = nfcAdapter ?: return
        if (!enrollment.isListening) return

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NFC_BARCODE

        adapter.enableReaderMode(
            this,
            { tag ->
                if (!enrollment.claimTag()) return@enableReaderMode
                val result = container.nfcRepository.enroll(tag)
                // Keep the freshly written puck from being read as a start tap
                // while it is still held against the phone.
                if (result is EnrollResult.Success) {
                    NfcTagDispatchGuard.suppressUntilRemoved(nfcAdapter ?: NfcAdapter.getDefaultAdapter(this), tag)
                }
                runOnUiThread {
                    if (result is EnrollResult.Success) vibratePuckSuccess()
                    // The pairing write itself updates the shown puck.
                    enrollment.finish(result)
                    disableNfcReaderMode()
                }
            },
            flags,
            null,
        )
    }

    private fun disableNfcReaderMode() {
        runCatching { nfcAdapter?.disableReaderMode(this) }
    }
}
