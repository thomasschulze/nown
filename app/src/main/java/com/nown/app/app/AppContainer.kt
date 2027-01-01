package com.nown.app.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.nown.app.blocking.service.NownAccessibilityService
import com.nown.app.blocking.service.SessionForegroundService
import com.nown.app.core.util.NownActions
import com.nown.app.data.AppRepository
import com.nown.app.data.PreferencesDataSource
import com.nown.app.data.PuckPairingRepository
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.data.StatsRepository
import com.nown.app.device.DeviceProfile
import com.nown.app.device.ProtectionStatusReader
import com.nown.app.device.UnusedAppRestrictionsMonitor
import com.nown.app.domain.usecase.ShouldBlockApp
import com.nown.app.nfc.NfcRepository
import com.nown.app.nfc.PuckTapHandler
import com.nown.app.session.SessionRuntimeCoordinator

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferencesDataSource = PreferencesDataSource(appContext)
    val settingsRepository = SettingsRepository(preferencesDataSource)
    val statsRepository = StatsRepository(preferencesDataSource)
    val sessionRepository = SessionRepository(
        dataSource = preferencesDataSource,
        settingsRepository = settingsRepository,
        onSessionChanged = {
            appContext.sendBroadcast(
                Intent(NownActions.ACTION_SESSION_CHANGED).setPackage(appContext.packageName),
            )
        },
    )
    val sessionRuntimeCoordinator = SessionRuntimeCoordinator(
        sessionStore = sessionRepository,
        serviceController = SessionForegroundService.controller(
            context = appContext,
            isSessionActive = sessionRepository::isActive,
        ),
        recordFocusedSession = statsRepository::recordSession,
    )
    val appRepository = AppRepository(appContext)
    val puckPairingRepository = PuckPairingRepository(preferencesDataSource)
    val nfcRepository = NfcRepository(appContext, puckPairingRepository)
    val deviceProfile: DeviceProfile = DeviceProfile.current()
    val unusedAppRestrictionsMonitor = UnusedAppRestrictionsMonitor(appContext)
    val protectionStatusReader = ProtectionStatusReader(
        context = appContext,
        accessibilityService = ComponentName(appContext, NownAccessibilityService::class.java),
        settingsRepository = settingsRepository,
        hasPairedPuck = puckPairingRepository::hasPairedPuck,
        deviceProfile = deviceProfile,
    )
    val startSessionCoordinator = StartSessionCoordinator(
        settingsRepository = settingsRepository,
        protectionStatusReader = protectionStatusReader,
    )
    val puckTapHandler = PuckTapHandler(
        isSessionActive = sessionRepository::isActive,
        isOnboardingCompleted = settingsRepository::onboardingCompleted,
        currentStartDestination = {
            startSessionCoordinator.currentDestination(puckJustTapped = true)
        },
    )
    val nownAppController = NownAppController(
        settingsRepository = settingsRepository,
        sessionRepository = sessionRepository,
        statsRepository = statsRepository,
        sessionRuntimeCoordinator = sessionRuntimeCoordinator,
        readProtection = protectionStatusReader::read,
        readStartDestination = { startSessionCoordinator.currentDestination() },
        pairedPuckDisplayId = puckPairingRepository::displayId,
        launchablePackageNames = appRepository::loadLaunchablePackageNames,
        launchableApps = appRepository::loadLaunchableApps,
        isBlockablePackage = appRepository::isBlockablePackage,
        unusedAppRestrictionsMonitor = unusedAppRestrictionsMonitor,
        deviceName = deviceProfile.displayName,
        dataRevision = preferencesDataSource.revision,
    )
    val shouldBlockApp = ShouldBlockApp(
        isSessionActive = sessionRepository::isActive,
        selectedPackages = settingsRepository::selectedPackages,
        isPackageBlockable = appRepository::isBlockablePackage,
    )
}
