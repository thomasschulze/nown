package com.nown.app.nfc

import android.app.Activity
import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import com.nown.app.R
import com.nown.app.app.NownApplication
import com.nown.app.core.util.NownActions
import com.nown.app.core.util.mainScreenIntent
import com.nown.app.domain.model.PendingUiAction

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

        val recognized = container.nfcRepository.intentContainsValidToken(intent)

        // A phone can rediscover the same physical NFC tag several times while it
        // remains against the antenna. Suppressing it until it has left the field
        // prevents one long tap from being interpreted as start -> end -> start.
        NfcTagDispatchGuard.suppressUntilRemoved(NfcAdapter.getDefaultAdapter(this), tag)

        when (
            val result = container.puckTapHandler.handle(
                PuckTapped(recognized = recognized),
            )
        ) {
            PuckTapResult.InvalidPuck -> {
                toast(getString(R.string.toast_unrecognized_puck))
            }

            PuckTapResult.OpenSetup -> openMainApp(action = null)

            is PuckTapResult.OpenUi -> {
                if (result.acknowledge) {
                    vibratePuckSuccess()
                }
                openMainApp(result.action)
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

    private fun openMainApp(action: PendingUiAction?) {
        val intent = mainScreenIntent()
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
        action?.let { intent.putExtra(NownActions.EXTRA_UI_ACTION, it.name) }
        startActivity(intent)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
