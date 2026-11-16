package com.nown.app.testing

import com.nown.app.app.NownAppController
import com.nown.app.data.PreferencesDataSource
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.data.StatsRepository
import com.nown.app.device.DeviceProfile
import com.nown.app.device.ReliabilityProfile
import com.nown.app.device.UnusedAppRestrictionsMonitor
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.session.SessionRuntimeCoordinator
import com.nown.app.session.SessionServiceController
import org.robolectric.RuntimeEnvironment

/**
 * [NownAppController] wired like AppContainer, on Robolectric's real
 * SharedPreferences. Android queries are fakes that tests change through the
 * public vars.
 */
class NownAppHarness {
    val dataSource = PreferencesDataSource(RuntimeEnvironment.getApplication())
    val settings = SettingsRepository(dataSource)
    val stats = StatsRepository(dataSource)
    val sessions = SessionRepository(
        dataSource = dataSource,
        settingsRepository = settings,
        onSessionChanged = {},
    )

    /** Whether the session anchor (foreground service) would be running. */
    var anchorRunning = false
        private set

    var protection: ProtectionStatus = protectionStatus()
    var startDestination = StartSessionDestination.CONFIRM
    var installedPackages = emptySet<String>()
    var protectedPackages = emptySet<String>()
    var unusedAppChecks = 0
        private set

    val controller = NownAppController(
        settingsRepository = settings,
        sessionRepository = sessions,
        statsRepository = stats,
        sessionRuntimeCoordinator = SessionRuntimeCoordinator(
            sessionStore = sessions,
            serviceController = object : SessionServiceController {
                override fun start() {
                    anchorRunning = sessions.isActive()
                }

                override fun stop() {
                    anchorRunning = false
                }
            },
            recordFocusedSession = stats::recordSession,
        ),
        readProtection = { protection },
        readStartDestination = { startDestination },
        pairedPuckDisplayId = { PUCK_ID },
        launchablePackageNames = { installedPackages },
        launchableApps = { emptyList() },
        isBlockablePackage = { it !in protectedPackages },
        unusedAppRestrictionsMonitor = UnusedAppRestrictionsMonitor { onResult ->
            unusedAppChecks++
            onResult(UnusedAppRestrictionsState.DISABLED)
        },
        deviceProfile = DeviceProfile("Xiaomi", "Redmi", "Note", ReliabilityProfile.HYPER_OS),
    )

    companion object {
        const val PUCK_ID = "NW-0001-0002"
    }
}
