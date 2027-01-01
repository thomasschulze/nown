package com.nown.app.app

import com.nown.app.data.InstalledApp
import com.nown.app.data.SessionRepository
import com.nown.app.data.SettingsRepository
import com.nown.app.data.StatsRepository
import com.nown.app.device.UnusedAppRestrictionsMonitor
import com.nown.app.domain.model.FocusSession
import com.nown.app.domain.model.FocusStats
import com.nown.app.domain.model.ProtectionStatus
import com.nown.app.domain.model.UnusedAppRestrictionsState
import com.nown.app.domain.usecase.StartSessionDestination
import com.nown.app.session.SessionRuntimeCoordinator
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.update

/** Outcome of confirming the start dialog. */
sealed interface StartConfirmation {
    /** A prerequisite changed while the dialog was open: route there instead of starting. */
    data class Reroute(val destination: StartSessionDestination) : StartConfirmation

    data class Started(val session: FocusSession) : StartConfirmation
}

/**
 * What the main UI shows from storage and the system, read together.
 *
 * [systemRevision] counts [NownAppController.refreshSystem] calls. Work that
 * depends on the system but is not part of this state (dropping uninstalled
 * apps from the selection, reloading the app list, a pending puck request) is
 * keyed on it.
 */
data class NownAppState(
    val selectedPackages: Set<String>,
    val defaultDurationMinutes: Int,
    val protection: ProtectionStatus,
    /** Also an expired session that is not finished yet; keeps the countdown alive until expiry is handled. */
    val storedSession: FocusSession?,
    val stats: FocusStats,
    val pairedPuckId: String?,
    val systemRevision: Long,
)

/**
 * Application actions behind Nown's main UI.
 *
 * `NownApp` renders and navigates; every read of Nown's state and every change
 * it requests goes through this class, so the decisions behind the screens are
 * plain Kotlin and unit-testable. Navigation stays in [NownUiState]: methods
 * return typed results and the UI decides where to go.
 */
class NownAppController(
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository,
    private val statsRepository: StatsRepository,
    private val sessionRuntimeCoordinator: SessionRuntimeCoordinator,
    private val readProtection: () -> ProtectionStatus,
    private val readStartDestination: () -> StartSessionDestination,
    private val pairedPuckDisplayId: () -> String?,
    private val launchablePackageNames: () -> Set<String>,
    private val launchableApps: () -> List<InstalledApp>,
    private val isBlockablePackage: (String) -> Boolean,
    private val unusedAppRestrictionsMonitor: UnusedAppRestrictionsMonitor,
    /** The phone's name for Settings, e.g. "Redmi Note 13". */
    val deviceName: String,
    /** Raised by every committed write to Nown's storage, from any thread. */
    dataRevision: StateFlow<Long>,
    /** Where [state] reads; protection queries system services. */
    readDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val systemRevision = MutableStateFlow(0L)

    /**
     * Nown's state, read again after every stored change (from the UI, the
     * services or pairing) and every [refreshSystem]. Reads run on
     * [readDispatcher] and only while someone collects.
     */
    val state: Flow<NownAppState> = combine(dataRevision, systemRevision) { _, system -> readState(system) }
        .distinctUntilChanged()
        .flowOn(readDispatcher)

    /**
     * Reads [state] on the calling thread, as the value to show before the first
     * emission arrives, so no screen starts with an empty status.
     */
    fun currentState(): NownAppState = readState(systemRevision.value)

    /**
     * Permissions, NFC, battery settings and installed apps change without
     * telling Nown. Call this whenever they may have changed, e.g. on resume or
     * after a system dialog returns.
     */
    fun refreshSystem() {
        systemRevision.update { it + 1 }
    }

    private fun readState(system: Long) = NownAppState(
        selectedPackages = settingsRepository.selectedPackages(),
        defaultDurationMinutes = settingsRepository.defaultDurationMinutes(),
        protection = readProtection(),
        storedSession = sessionRepository.storedSession(),
        stats = statsRepository.stats(),
        pairedPuckId = pairedPuckDisplayId(),
        systemRevision = system,
    )

    /** Optional Settings recommendation; never gates a session (CLAUDE.md hard rule 3). */
    val unusedAppRestrictions: StateFlow<UnusedAppRestrictionsState> get() = unusedAppRestrictionsMonitor.state

    fun initialScreen(): NownScreen =
        if (settingsRepository.onboardingCompleted()) NownScreen.DASHBOARD else NownScreen.ONBOARDING

    fun startDestination(): StartSessionDestination = readStartDestination()

    fun isSessionActive(): Boolean = sessionRepository.isActive()

    /**
     * Revalidates the prerequisites at the moment of commitment: permissions,
     * NFC or the selected apps may have changed while the dialog was visible.
     */
    fun confirmStart(): StartConfirmation {
        val destination = readStartDestination()
        if (destination != StartSessionDestination.CONFIRM) return StartConfirmation.Reroute(destination)
        return StartConfirmation.Started(sessionRuntimeCoordinator.start(settingsRepository.defaultDurationMinutes()))
    }

    fun endSession() {
        sessionRuntimeCoordinator.finish()
    }

    fun emergencyUnlock() {
        sessionRuntimeCoordinator.emergencyUnlock()
    }

    /** Finishes a session whose end has passed; true when one was finished. */
    fun finishExpiredSession(nowMillis: Long): Boolean = sessionRuntimeCoordinator.finishExpired(nowMillis)

    fun setSelectedPackages(packages: Set<String>) {
        settingsRepository.setSelectedPackages(packages)
    }

    /**
     * [selected] without apps that were uninstalled or became protected.
     * Queries the package manager: call it off the main thread.
     */
    fun cleanSelection(selected: Set<String>): Set<String> {
        val installed = launchablePackageNames()
        return selected.filterTo(mutableSetOf()) { it in installed && isBlockablePackage(it) }
    }

    /** Loads labels and icons: call it off the main thread. */
    fun loadLaunchableApps(): List<InstalledApp> = launchableApps()

    fun setDefaultDurationMinutes(minutes: Int) {
        settingsRepository.setDefaultDurationMinutes(minutes)
    }

    /**
     * Call before opening the HyperOS autostart screen. HyperOS has no
     * trustworthy read API for it, so opening the screen invalidates the previous
     * confirmation and the user reconfirms after returning (CLAUDE.md hard rule 4).
     */
    fun reviewAutostart() {
        settingsRepository.setHyperOsAutostartConfirmed(false)
    }

    fun confirmAutostart() {
        settingsRepository.setHyperOsAutostartConfirmed(true)
    }

    fun completeOnboarding() {
        settingsRepository.setOnboardingCompleted(true)
    }

    fun refreshUnusedAppRestrictions() {
        unusedAppRestrictionsMonitor.refresh()
    }
}
