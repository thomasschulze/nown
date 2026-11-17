package com.nown.app.testing

import com.nown.app.app.NownAppController
import com.nown.app.data.InstalledApp
import com.nown.app.data.PreferencesDataSource
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.data.StatsRepository
import com.nown.app.device.UnusedAppRestrictionsMonitor
import com.nown.app.domain.model.LaunchableApp
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.session.SessionRuntimeCoordinator
import com.nown.app.session.SessionServiceController
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import org.robolectric.RuntimeEnvironment

/**
 * [NownAppController] wired like AppContainer, on Robolectric's real
 * SharedPreferences. Android queries are fakes that tests change through the
 * public vars. [readDispatcher] defaults to running state reads where they are
 * collected, so a UI test sees each change in the same frame.
 */
class NownAppHarness(readDispatcher: CoroutineDispatcher = Dispatchers.Unconfined) {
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

    /** How often the controller read the protection status. */
    var protectionReads = 0
        private set
    var protection: ProtectionStatus = protectionStatus()
    var startDestination = StartSessionDestination.CONFIRM
    var installedPackages = emptySet<String>()
    var protectedPackages = emptySet<String>()
    var apps = emptyList<LaunchableApp>()

    /** While set, loading the app list waits for it, so a test can look at the UI mid-load. */
    var appLoadGate: CountDownLatch? = null
    var appLoads = 0
        private set
    var unusedAppChecks = 0
        private set

    /** The coordinator the services share with the UI, for changes made outside it. */
    val coordinator = SessionRuntimeCoordinator(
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
    )

    val controller = NownAppController(
        settingsRepository = settings,
        sessionRepository = sessions,
        statsRepository = stats,
        sessionRuntimeCoordinator = coordinator,
        readProtection = {
            protectionReads++
            protection
        },
        readStartDestination = { startDestination },
        pairedPuckDisplayId = { PUCK_ID },
        launchablePackageNames = { installedPackages },
        launchableApps = {
            appLoads++
            appLoadGate?.await(5, TimeUnit.SECONDS)
            apps.map { InstalledApp(it, icon = null) }
        },
        isBlockablePackage = { it !in protectedPackages },
        unusedAppRestrictionsMonitor = UnusedAppRestrictionsMonitor { onResult ->
            unusedAppChecks++
            onResult(UnusedAppRestrictionsState.DISABLED)
        },
        deviceName = DEVICE_NAME,
        dataRevision = dataSource.revision,
        readDispatcher = readDispatcher,
    )

    companion object {
        const val PUCK_ID = "NW-0001-0002"
        const val DEVICE_NAME = "Redmi Note 13"
    }
}
