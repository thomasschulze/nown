package com.nown.app.app

import com.nown.app.data.SettingsRepository
import com.nown.app.device.ProtectionStatusReader
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.domain.usecase.resolveStartSessionDestination

/**
 * Reads the current prerequisites for starting a session.
 *
 * Dashboard and NFC entry points use the same checks. A recognized puck tap
 * proves NFC readiness for that one request.
 */
class StartSessionCoordinator(
    private val settingsRepository: SettingsRepository,
    private val protectionStatusReader: ProtectionStatusReader,
) {
    fun currentDestination(puckJustTapped: Boolean = false): StartSessionDestination {
        val protection = protectionStatusReader.read()
        return resolveStartSessionDestination(
            hasSelectedApps = settingsRepository.selectedPackages().isNotEmpty(),
            accessibilityEnabled = protection.accessibilityEnabled,
            usageAccessGranted = protection.usageAccessGranted,
            nfcReady = puckJustTapped || protection.puckReady,
            hyperosReady = protection.hyperOsReady,
        )
    }
}
