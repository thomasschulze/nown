package com.nown.app.device

import android.content.ComponentName
import android.content.Context
import android.nfc.NfcAdapter
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.nown.app.core.util.isAccessibilityServiceEnabled
import com.nown.app.core.util.isNownUsageAccessGranted
import com.nown.app.data.SettingsRepository
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.nfc.NfcRepository

/** Reads the current [ProtectionStatus] from Android and Nown's settings. */
class ProtectionStatusReader(
    context: Context,
    /** Nown's accessibility service, provided by the app so this reader does not depend on it. */
    private val accessibilityService: ComponentName,
    private val settingsRepository: SettingsRepository,
    private val nfcRepository: NfcRepository,
    private val deviceProfile: DeviceProfile,
) {
    private val appContext = context.applicationContext

    fun read(): ProtectionStatus {
        val nfcAdapter = NfcAdapter.getDefaultAdapter(appContext)
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return ProtectionStatus(
            accessibilityEnabled = isAccessibilityServiceEnabled(appContext, accessibilityService),
            usageAccessGranted = isNownUsageAccessGranted(appContext),
            nfcAvailable = nfcAdapter != null,
            nfcEnabled = nfcAdapter?.isEnabled == true,
            hasPairedPuck = nfcRepository.hasPairedPuck(),
            requiresHyperOsSetup = deviceProfile.isXiaomiFamily,
            // Without a PowerManager there is nothing to restrict.
            batteryUnrestricted = powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) ?: true,
            hyperOsAutostartConfirmed = settingsRepository.hyperOsAutostartConfirmed(),
            // False when the Android 13+ permission is missing or the user turned
            // Nown's notifications off; true on older Android by default.
            notificationsAllowed = NotificationManagerCompat.from(appContext).areNotificationsEnabled(),
        )
    }
}
