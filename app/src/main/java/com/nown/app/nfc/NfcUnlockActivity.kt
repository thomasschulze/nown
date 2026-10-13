package com.nown.app.nfc

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.widget.Toast
import com.nown.app.R
import com.nown.app.app.MainActivity
import com.nown.app.app.NownApplication
import com.nown.app.core.util.NownActions
import com.nown.app.core.util.isNownAccessibilityEnabled
import com.nown.app.core.util.isNownUsageAccessGranted
import com.nown.app.domain.model.PendingUiAction
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.pendingUiAction
import com.nown.app.domain.usecase.resolveStartSessionDestination

class NfcUnlockActivity : Activity() {
    private val container get() = (application as NownApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNfcIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNfcIntent(intent)
    }

    private fun handleNfcIntent(intent: Intent) {
        val tag = tagFromIntent(intent)
        if (NfcTagDispatchGuard.isSuppressed(tag)) {
            finish()
            return
        }

        val valid = container.nfcRepository.intentContainsValidToken(intent)

        // A phone can rediscover the same physical NFC tag several times while it
        // remains against the antenna. Ask Android to suppress that tag until it
        // has actually left the NFC field. This prevents one long tap from being
        // interpreted as start -> end -> start.
        suppressUntilTagRemoved(tag)

        val sessionRepository = container.sessionRepository
        val settingsRepository = container.settingsRepository

        when {
            !valid -> toast(getString(R.string.toast_unrecognized_puck))

            sessionRepository.isActive() -> {
                vibrateSuccess()
                // NFC never ends a session directly. It only asks Nown to show a
                // confirmation dialog. The session stays active until confirmed.
                openMainApp(PendingUiAction.END_CONFIRM)
            }

            else -> {
                val powerManager = getSystemService(POWER_SERVICE) as? android.os.PowerManager
                val isIgnoringBattery = powerManager?.isIgnoringBatteryOptimizations(packageName) ?: true
                val destination = resolveStartSessionDestination(
                    hasSelectedApps = settingsRepository.selectedPackages().isNotEmpty(),
                    accessibilityEnabled = isNownAccessibilityEnabled(this),
                    usageAccessGranted = isNownUsageAccessGranted(this),
                    // A valid puck was just read, so NFC + pairing are proven ready here.
                    nfcReady = true,
                    hyperosReady = !container.deviceProfile.isXiaomiFamily ||
                        (isIgnoringBattery && settingsRepository.hyperOsAutostartConfirmed()),
                )

                if (destination == StartSessionDestination.CONFIRM) {
                    vibrateSuccess()
                }
                openMainApp(destination.pendingUiAction())
            }
        }

        finish()
    }

    @Suppress("DEPRECATION")
    private fun tagFromIntent(intent: Intent): Tag? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }

    private fun suppressUntilTagRemoved(tag: Tag?) {
        tag ?: return
        val id = NfcTagDispatchGuard.suppress(tag, FALLBACK_DUPLICATE_GUARD_MS) ?: return

        val adapter = NfcAdapter.getDefaultAdapter(this) ?: return
        val handler = Handler(Looper.getMainLooper())
        runCatching {
            adapter.ignore(
                tag,
                TAG_REMOVAL_DEBOUNCE_MS,
                { NfcTagDispatchGuard.release(id) },
                handler,
            )
        }
        // If an OEM does not honor NfcAdapter.ignore(), the process-local fallback
        // above still absorbs duplicate dispatches for a few seconds.
    }

    private fun vibrateSuccess() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vibratorManager.defaultVibrator.vibrate(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK),
                )
            } else {
                @Suppress("DEPRECATION")
                val vibrator = getSystemService(VIBRATOR_SERVICE) as Vibrator
                vibrator.vibrate(VibrationEffect.createOneShot(120L, VibrationEffect.DEFAULT_AMPLITUDE))
            }
        }
    }

    private fun openMainApp(action: PendingUiAction) {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                )
                .putExtra(NownActions.EXTRA_UI_ACTION, action.name),
        )
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val TAG_REMOVAL_DEBOUNCE_MS = 650
        private const val FALLBACK_DUPLICATE_GUARD_MS = 3_000L

    }
}
