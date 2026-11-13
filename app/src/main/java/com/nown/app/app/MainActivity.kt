package com.nown.app.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.nfc.NfcAdapter
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.nown.app.device.HyperOsSettingsNavigator
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.IntentCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.nown.app.R
import com.nown.app.core.ui.NownTheme
import com.nown.app.core.util.NownActions
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.feature.onboarding.NownSplash
import com.nown.app.nfc.NfcTagDispatchGuard
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.time.Duration.Companion.milliseconds

class MainActivity : ComponentActivity() {
    private val refreshTick = mutableIntStateOf(0)
    private val enrollingUi = mutableStateOf(false)
    private val enrollmentMessage = mutableStateOf<String?>(null)
    private val enrollmentArmed = AtomicBoolean(false)
    private val pendingUiAction = mutableStateOf<PendingUiAction?>(null)
    private var nfcAdapter: NfcAdapter? = null
    private var isResumedForUi = false

    private val nfcStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == NfcAdapter.ACTION_ADAPTER_STATE_CHANGED) {
                val adapter = NfcAdapter.getDefaultAdapter(this@MainActivity)
                nfcAdapter = adapter
                val enabled = adapter?.isEnabled == true
                if (!enabled && enrollmentArmed.get()) {
                    cancelEnrollment()
                }
                refreshTick.intValue++
            }
        }
    }

    private val unusedAppSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) {
        container.unusedAppRestrictionsMonitor.refresh()
        refreshTick.intValue++
    }

    private fun openUnusedAppSettings() {
        val target = runCatching {
            IntentCompat.createManageUnusedAppRestrictionsIntent(this, packageName)
        }.getOrElse {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        }
        unusedAppSettingsLauncher.launch(target)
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
                    NownApp(
                        refresh = refreshTick.intValue,
                        enrolling = enrollingUi.value,
                        enrollmentMessage = enrollmentMessage.value,
                        onEnrollTag = ::beginEnrollment,
                        onCancelEnrollment = ::cancelEnrollment,
                        onOpenUnusedAppSettings = ::openUnusedAppSettings,
                        onOpenNotificationSettings = {
                            startActivity(
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
                            )
                        },
                        onOpenNfcSettings = { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) },
                        onOpenAccessibilitySettings = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onOpenUsageAccessSettings = { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                        pendingUiAction = pendingUiAction.value,
                        onPendingUiActionConsumed = { pendingUiAction.value = null },
                        onOpenAppSettings = {
                            startActivity(HyperOsSettingsNavigator.batteryIntent(this))
                        },
                        onOpenAutostartSettings = {
                            startActivity(HyperOsSettingsNavigator.autostartIntent(this))
                        },
                        onRefresh = { refreshTick.intValue++ },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureUiAction(intent)
        refreshTick.intValue++
    }

    private fun captureUiAction(sourceIntent: Intent?) {
        val raw = sourceIntent?.getStringExtra(NownActions.EXTRA_UI_ACTION) ?: return
        pendingUiAction.value = runCatching { PendingUiAction.valueOf(raw) }.getOrNull()
        sourceIntent.removeExtra(NownActions.EXTRA_UI_ACTION)
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        refreshTick.intValue++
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
        if (enrollmentArmed.get()) enableNfcReaderMode()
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
        if (adapter == null) {
            enrollmentMessage.value = getString(R.string.msg_no_nfc_hardware)
            return
        }
        if (!adapter.isEnabled) {
            enrollmentMessage.value = getString(R.string.msg_turn_on_nfc)
            return
        }

        enrollmentArmed.set(true)
        enrollingUi.value = true
        enrollmentMessage.value = getString(R.string.msg_hold_nfc_puck)
        enableNfcReaderMode()
    }

    private fun cancelEnrollment() {
        enrollmentArmed.set(false)
        enrollingUi.value = false
        enrollmentMessage.value = null
        disableNfcReaderMode()
    }

    private fun enableNfcReaderMode() {
        val adapter = nfcAdapter ?: return
        if (!enrollmentArmed.get()) return

        val flags = NfcAdapter.FLAG_READER_NFC_A or
            NfcAdapter.FLAG_READER_NFC_B or
            NfcAdapter.FLAG_READER_NFC_F or
            NfcAdapter.FLAG_READER_NFC_V or
            NfcAdapter.FLAG_READER_NFC_BARCODE

        adapter.enableReaderMode(
            this,
            { tag ->
                if (!enrollmentArmed.compareAndSet(true, false)) return@enableReaderMode
                val result = container.nfcRepository.enroll(tag)
                if (result.success) suppressEnrolledTagUntilRemoved(tag)
                runOnUiThread {
                    if (result.success) vibrateSuccess()
                    enrollingUi.value = false
                    enrollmentMessage.value = result.message
                    refreshTick.intValue++
                    disableNfcReaderMode()
                }
            },
            flags,
            null,
        )
    }


    private fun suppressEnrolledTagUntilRemoved(tag: android.nfc.Tag) {
        val id = NfcTagDispatchGuard.suppress(tag, ENROLLMENT_DUPLICATE_GUARD_MS) ?: return
        val adapter = nfcAdapter ?: NfcAdapter.getDefaultAdapter(this) ?: return
        runCatching {
            adapter.ignore(
                tag,
                ENROLLMENT_TAG_REMOVAL_DEBOUNCE_MS,
                { NfcTagDispatchGuard.release(id) },
                Handler(Looper.getMainLooper()),
            )
        }
        // The shared process-local guard remains active even if an OEM ignores the
        // platform suppression call, preventing enrollment from becoming a start tap.
    }

    private fun vibrateSuccess() {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
                vibratorManager.defaultVibrator.vibrate(
                    android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_CLICK),
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(VIBRATOR_SERVICE) as android.os.Vibrator
                vibrator.vibrate(
                    android.os.VibrationEffect.createOneShot(
                        120L,
                        android.os.VibrationEffect.DEFAULT_AMPLITUDE,
                    ),
                )
            }
        }
    }

    private fun disableNfcReaderMode() {
        runCatching { nfcAdapter?.disableReaderMode(this) }
    }

    companion object {
        private const val ENROLLMENT_TAG_REMOVAL_DEBOUNCE_MS = 650
        private const val ENROLLMENT_DUPLICATE_GUARD_MS = 3_000L
    }

}
