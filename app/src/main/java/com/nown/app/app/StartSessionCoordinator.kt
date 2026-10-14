package com.nown.app.app

import android.content.Context
import android.nfc.NfcAdapter
import android.os.PowerManager
import com.nown.app.core.util.isNownAccessibilityEnabled
import com.nown.app.core.util.isNownUsageAccessGranted
import com.nown.app.data.SettingsRepository
import com.nown.app.device.UnusedAppRestrictionsMonitor
import com.nown.app.device.DeviceProfile
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.resolveStartSessionDestination
import com.nown.app.nfc.NfcRepository

/**
 * Reads the current prerequisites for starting a session.
 *
 * Dashboard and NFC entry points use the same checks. A recognized puck tap may
 * explicitly prove NFC readiness for that one request.
 */
class StartSessionCoordinator(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val nfcRepository: NfcRepository,
    private val deviceProfile: DeviceProfile,
    private val unusedAppRestrictionsMonitor: UnusedAppRestrictionsMonitor,
) {
    private val appContext = context.applicationContext

    suspend fun freshDestination(nfcReadyOverride: Boolean? = null): StartSessionDestination {
        val freshState = unusedAppRestrictionsMonitor.freshState()
        return currentDestination(nfcReadyOverride, freshState.isReady)
    }

    fun currentDestination(
        nfcReadyOverride: Boolean? = null,
        unusedAppRestrictionsReady: Boolean = unusedAppRestrictionsMonitor.state.value.isReady,
    ): StartSessionDestination {
        val nfcReady = nfcReadyOverride ?: run {
            val adapter = NfcAdapter.getDefaultAdapter(appContext)
            adapter?.isEnabled == true && nfcRepository.hasPairedPuck()
        }

        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryReady = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) ?: true

        return resolveStartSessionDestination(
            hasSelectedApps = settingsRepository.selectedPackages().isNotEmpty(),
            accessibilityEnabled = isNownAccessibilityEnabled(appContext),
            usageAccessGranted = isNownUsageAccessGranted(appContext),
            nfcReady = nfcReady,
            unusedAppRestrictionsReady = unusedAppRestrictionsReady,
            hyperosReady = !deviceProfile.isXiaomiFamily ||
                (batteryReady && settingsRepository.hyperOsAutostartConfirmed()),
        )
    }
}
